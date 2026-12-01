import { setAppForeground, startBlitzSplit, startBlitzSplitForStoreScreenshots } from 'blitzsplit-shared'
import { storeScreenshotsRun } from '@/bridge/storeScreenshots'
import { uiTag } from '@/lib/currency'

const DATABASE_LOCK = 'borarachar-database'
// Why: a tab that waited across a deploy may ask for an old hashed worker script; reload once to pick up the new one.
const WORKER_RELOAD_KEY = 'borarachar.workerReloaded'
const WORKER_RETRY_DELAYS_MS = [500, 1500]
// Why: well above worker.js's 5s opfs-sahpool retry window so a stalled WASM fetch still times out and retries.
const WORKER_START_TIMEOUT_MS = 20_000

/*
 * Held until the tab closes or navigates away; the browser then releases the lock on its own. A page
 * kept in the back/forward cache isn't gone, though, so it lets go itself (see releaseOnPageCache).
 */
let releaseLock = () => {}
const untilTheTabCloses = new Promise<void>((resolve) => {
  releaseLock = resolve
})

let activeWorker: Worker | null = null
let pageCacheBound = false
let pageCached = false
let starting: Promise<boolean> | null = null

/**
 * Starts the shared Kotlin code once, handing it the SQLite Web Worker that keeps Room's database
 * in the browser (OPFS). Vite bundles the worker because the app creates it here. Resolves to `true`
 * once the shared code has started, or `false` if the worker could not load or open local storage.
 *
 * Why the lock: the database's OPFS files take exclusive handles, so only one tab of the app can
 * open it. The first tab keeps the lock while it's open; any other calls `onWaiting` and starts as
 * soon as that tab closes.
 */
export function startShared(onWaiting: () => void, onResuming?: () => void): Promise<boolean> {
  starting ??= start(onWaiting, onResuming)
  return starting
}

async function start(onWaiting: () => void, onResuming?: () => void): Promise<boolean> {
  // Browsers without Web Locks also predate the OPFS handles the worker needs; let the worker report it
  if (navigator.locks) {
    // A tab opening in the background (session restore, a link opened in a new tab) would otherwise
    // take the lock in the moment the tab in use reloads or comes back from a sign in
    await untilVisible()
    if (!(await takeLockIfFree())) {
      onWaiting()
      await waitForLockWhileVisible()
      onResuming?.()
    }
  }
  bindPageCacheRelease()
  const worker = await startWorkerWithRetries()
  if (!worker) {
    releaseLock()
    return false
  }
  const screenshots = storeScreenshotsRun()
  if (screenshots) {
    await startBlitzSplitForStoreScreenshots(
      worker,
      screenshots.language,
      screenshots.isDark,
      screenshots.screen,
      screenshots.photos,
    )
  } else {
    startBlitzSplit(worker, uiTag)
  }
  followVisibility()
  return true
}

type WorkerInitResult = { ok: true; worker: Worker } | { ok: false; retryable: boolean }

/**
 * Loads the SQLite Web Worker and waits for its `ready` handshake before handing it to Kotlin/Room, so a failed
 * script/WASM fetch or unavailable OPFS never surfaces as an uncaught `WebWorkerException`. Retries transient load
 * failures and reloads the page once in case a deploy replaced the hashed worker chunk while this tab was waiting.
 */
async function startWorkerWithRetries(): Promise<Worker | null> {
  for (let attempt = 0; attempt <= WORKER_RETRY_DELAYS_MS.length; attempt++) {
    if (pageCached) return new Promise(() => {})
    if (attempt > 0) await delay(WORKER_RETRY_DELAYS_MS[attempt - 1])
    if (pageCached) return new Promise(() => {})
    const result = await tryStartWorker()
    if (result.ok) {
      clearWorkerReloadFlag()
      return result.worker
    }
    if (!result.retryable) return null
  }
  if (pageCached) return new Promise(() => {})
  if (markWorkerReloadIfFirst()) {
    window.location.reload()
    return new Promise(() => {})
  }
  return null
}

function tryStartWorker(): Promise<WorkerInitResult> {
  let worker: Worker
  try {
    worker = new Worker(new URL('../sqlite/worker.js', import.meta.url), { type: 'module' })
  } catch {
    return Promise.resolve({ ok: false, retryable: false })
  }
  activeWorker = worker
  return new Promise((resolve) => {
    let settled = false
    const timer = window.setTimeout(() => fail(true), WORKER_START_TIMEOUT_MS)
    const cleanup = () => {
      window.clearTimeout(timer)
      worker.removeEventListener('message', onMessage)
      worker.removeEventListener('error', onError)
      worker.removeEventListener('messageerror', onMessageError)
    }
    const fail = (retryable: boolean) => {
      if (settled) return
      settled = true
      cleanup()
      worker.terminate()
      if (activeWorker === worker) activeWorker = null
      resolve({ ok: false, retryable })
    }
    const onMessage = (event: MessageEvent<{ type?: string; retryable?: boolean }>) => {
      if (event.data?.type === 'ready') {
        if (settled) return
        settled = true
        cleanup()
        resolve({ ok: true, worker })
      } else if (event.data?.type === 'init-error') {
        fail(Boolean(event.data.retryable))
      }
    }
    const onError = (event: Event) => {
      // Why: handled here (retried or shown on the error screen); prevents an unhandled global error in Sentry.
      event.preventDefault()
      fail(true)
    }
    const onMessageError = () => fail(true)
    worker.addEventListener('message', onMessage)
    worker.addEventListener('error', onError)
    worker.addEventListener('messageerror', onMessageError)
  })
}

function delay(ms: number): Promise<void> {
  return new Promise((resolve) => window.setTimeout(resolve, ms))
}

function markWorkerReloadIfFirst(): boolean {
  try {
    if (window.sessionStorage.getItem(WORKER_RELOAD_KEY) === '1') return false
    window.sessionStorage.setItem(WORKER_RELOAD_KEY, '1')
    return true
  } catch {
    // Storage blocked (e.g. strict private browsing): avoid an unbounded reload loop.
    return false
  }
}

function clearWorkerReloadFlag() {
  try {
    window.sessionStorage.removeItem(WORKER_RELOAD_KEY)
  } catch {
    // Storage blocked; nothing to clear.
  }
}

/**
 * Why: the other devices' changes reach this page in real time only while it is visible, as the apps listen only in
 * front; a page shown again catches up on what it missed.
 */
function followVisibility() {
  const report = () => setAppForeground(document.visibilityState === 'visible')
  document.addEventListener('visibilitychange', report)
  report()
}

function untilVisible(): Promise<void> {
  if (document.visibilityState === 'visible') return Promise.resolve()
  return new Promise((resolve) => {
    const onVisibilityChange = () => {
      if (document.visibilityState !== 'visible') return
      document.removeEventListener('visibilitychange', onVisibilityChange)
      resolve()
    }
    document.addEventListener('visibilitychange', onVisibilityChange)
  })
}

/**
 * Why: a browser that keeps this page in its back/forward cache (leaving for a sign in, say) would
 * keep the lock and the worker's file handles too, and the page the sign in returns to would wait
 * for itself. So the page ends the worker and frees the lock when cached, and starts over if it's
 * brought back.
 */
function bindPageCacheRelease() {
  if (pageCacheBound) return
  pageCacheBound = true
  window.addEventListener('pagehide', (event) => {
    if (!event.persisted) return
    pageCached = true
    activeWorker?.terminate()
    activeWorker = null
    releaseLock()
  })
  window.addEventListener('pageshow', (event) => {
    if (event.persisted) window.location.reload()
  })
}

function takeLockIfFree(): Promise<boolean> {
  return new Promise((resolve) => {
    navigator.locks
      .request(DATABASE_LOCK, { ifAvailable: true }, (lock) => {
        resolve(lock !== null)
        return lock ? untilTheTabCloses : undefined
      })
      // Web Locks refused (a sandboxed or opaque origin): start without it, as when the browser has none
      .catch(() => resolve(true))
  })
}

/**
 * Why only while visible: a reload, or a sign in through the browser, releases the lock of the tab
 * in use for a moment. A tab queued in the background would take it then, and the tab the person is
 * looking at would come back to the waiting screen.
 */
function waitForLockWhileVisible(): Promise<void> {
  return new Promise((resolve) => {
    let request: AbortController | null = null
    const onVisibilityChange = () => {
      if (document.visibilityState === 'hidden') {
        request?.abort()
        request = null
        return
      }
      if (request) return
      request = new AbortController()
      navigator.locks
        .request(DATABASE_LOCK, { signal: request.signal }, () => {
          document.removeEventListener('visibilitychange', onVisibilityChange)
          resolve()
          return untilTheTabCloses
        })
        .catch((error: unknown) => {
          // An AbortError when the tab was hidden before its turn; it queues again once visible
          if (error instanceof DOMException && error.name === 'AbortError') return
          // Web Locks refused: start without it rather than wait forever
          document.removeEventListener('visibilitychange', onVisibilityChange)
          resolve()
        })
    }
    document.addEventListener('visibilitychange', onVisibilityChange)
    onVisibilityChange()
  })
}
