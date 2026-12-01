import { AlertCircle } from 'lucide-react'
import { BrandMark } from '@/components/common'
import { Button } from '@/components/ui/button'
import { t } from '@/i18n'

/**
 * Shown when the SQLite Web Worker could not load or open OPFS storage after retries and a reload,
 * so the page offers a way to try again instead of staying on the skeleton or crashing in Room.
 */
export function StartFailedScreen({ onRetry }: { onRetry: () => void }) {
  return (
    <main className="flex min-h-dvh items-center justify-center bg-muted/40 p-4 sm:p-8">
      <div className="flex w-full max-w-md flex-col gap-6 rounded-xl border bg-card p-6 shadow-sm sm:p-8">
        <BrandMark />
        <div className="flex flex-col gap-1.5">
          <AlertCircle aria-hidden className="mb-2 size-8 text-muted-foreground" />
          <h1 className="text-2xl font-semibold tracking-tight">{t('startFailed_title')}</h1>
          <p className="text-sm text-muted-foreground">{t('startFailed_body')}</p>
        </div>
        <div>
          <Button onClick={onRetry}>{t('groups_tryAgain')}</Button>
        </div>
      </div>
    </main>
  )
}
