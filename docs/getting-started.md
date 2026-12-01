# Getting started

## Prerequisites

- JDK 21 or higher
- Android Studio, with the Android SDK, for the Android app
- macOS Tahoe 26.6 or later with [XcodeGen](https://github.com/yonaskolb/XcodeGen) (`brew install xcodegen`) and an
  Xcode with the iOS 27.1 SDK or newer, Xcode 27.1 at the least, for the iOS, iPadOS and macOS app. That SDK has the
  iPhone Duo APIs (`reservedRegions(kind: .division)`), which the app uses behind `#available(iOS 27.1, *)` while
  still running on iOS 26, and its Xcode the iPhone Duo simulator
- For the Apple Watch app (the `BoraRachar-watchOS` scheme, and the iOS scheme of a project generated with
  `--watch`, which embeds it): Xcode's watchOS platform (Xcode › Settings › Components, or
  `xcodebuild -downloadPlatform watchOS`), whose simulator a watch paired to an iPhone simulator runs it on
- Node.js 24.12 or newer with npm, for the web app (the `firebase` package needs it)

## Local configuration

`local.properties` stays out of the repository. It only needs the Android SDK path, which Android Studio writes on
the first sync; from the terminal, create it yourself:

```properties
sdk.dir=/Users/<you>/Library/Android/sdk
```

### Supabase

The shared code talks to the hosted Supabase project **Blitz Split** out of the box: its URL and publishable key
are defaults in `core/provider/supabase/build.gradle.kts`. The publishable key is public by design (it ships in
every client) and Row Level Security protects the data.

BuildKonfig compiles three settings into `SupabaseConfig`. Each one can be overridden by a Gradle property (`-P`,
or `~/.gradle/gradle.properties`) or an environment variable of the same name, for instance to point a build at a
local `supabase start`:

| Setting | Default |
| --- | --- |
| `SUPABASE_URL` | the hosted project |
| `SUPABASE_PUBLISHABLE_KEY` | the hosted project's publishable key |
| `SUPABASE_GOOGLE_WEB_CLIENT_ID` | empty |

`SUPABASE_GOOGLE_WEB_CLIENT_ID` is the Google OAuth **web** client id that Credential Manager asks Google to sign the
ID token for. While it is empty the app builds and runs, but the native Google sign in on Android fails; set it to
use that path:

```properties
# ~/.gradle/gradle.properties
SUPABASE_GOOGLE_WEB_CLIENT_ID=<web client id>.apps.googleusercontent.com
```

`:shared` also compiles the checked-out git branch into `SharedConfig.TASK_BRANCH` (none on `main`, a detached HEAD,
in CI, in a release build or in the macOS app), and each anonymous account a build signs in carries
it (`user_metadata.task`): the `finish-task` skill deletes a task's accounts, and the server expires a tagged account
after one idle day instead of 30. So an install built from a branch is a test install: don't keep real data in it.

Some Supabase settings are not in migrations and are set once, by hand, in the project's dashboard: anonymous
sign ins, the Google and Apple providers with their authorized client ids, the redirect URL
`borarachar://auth-callback` and the site URL of the web app. The list is in `docs/auth.md` of the
`blitz-split-api` repository; a sign in that fails right after a fresh setup is usually one of them.

### Push notifications

Every build runs without them. Android gets them only once the Firebase project's `google-services.json` is in
`androidApp/` and the web once `VITE_VAPID_PUBLIC_KEY` is set; the Apple app needs nothing here. The server's side and
the rest are in [push-notifications.md](push-notifications.md).

### Crash reporting

Every build runs without it too. Android reports to Crashlytics once `androidApp/google-services.json` is there, the
Apple app once `iosApp/Resources/GoogleService-Info.plist` is, and only release builds; the web reports to Sentry in a
production build with `VITE_SENTRY_DSN`: see [crash-reporting.md](crash-reporting.md). Analytics reads the same files, and on the web the `VITE_FIREBASE_*` settings
of a production build: see [analytics/README.md](analytics/README.md).

## Build and run the Android app

Run the `androidApp` module from Android Studio, or build it from the terminal:

```shell
./gradlew :androidApp:assembleDebug
```

A group's invite link (`blitzsplit.com/g/<code>`) opens the app once Android verifies it against blitzsplit.com's
`assetlinks.json`, which lists only the store's signing keys. A debug build is signed with your machine's
`~/.android/debug.keystore`, so its verification fails and the link opens in the browser. Don't add your debug key to
the file: a debug keystore is unencrypted with a well-known password, and whoever copied it could sign an app that
receives the invites. On Android 12 or later, approve the domain for your build instead, again after each fresh
install:

```shell
adb shell pm set-app-links-user-selection --user cur --package com.quare.blitzsplit true blitzsplit.com
```

`adb shell pm get-app-links --user cur com.quare.blitzsplit` then lists blitzsplit.com under "Enabled" (the domain's
own state stays `none` or a failure such as `legacy_failure`). Android 8 to 11 asks which app opens the link instead.
To trust a new store signing key, edit `public/.well-known/assetlinks.json` in `blitz-split-site`, whose pushes to
`main` deploy blitzsplit.com and which is the copy Android reads, and keep `webApp/public/.well-known` the same.
Android reads it through Google's Digital Asset Links API, which caches it for up to an hour.

## Build and run the Apple app

The Xcode project is generated, not versioned. Generate it, then open it:

```shell
./iosApp/generate-project.sh
open iosApp/BoraRachar.xcodeproj
```

Run the `BoraRachar-iOS` scheme on an iPhone, iPad or iPhone Duo simulator or the `BoraRachar-macOS` scheme on the
Mac. A
pre-build phase runs `./gradlew :shared:embedAndSignAppleFrameworkForXcode`, so the first build also compiles the
Kotlin framework and takes a while. Rerun `generate-project.sh` after adding or removing Swift files, or after
changing `iosApp/project.yml` or `version.properties`.

The iPhone app is meant to ship with the Apple Watch app inside (the releases leave it out for now,
[release-process.md](release-process.md#the-apple-watch-app)), but the project generated on a Mac leaves it out:
embedded, every build of the iPhone app builds the watch app too and links a second `Shared` framework for it, about
50 seconds after any Kotlin change, for an app the iPhone's simulator never opens. Run the `BoraRachar-watchOS` scheme
to work on the watch app, or generate the project with `./iosApp/generate-project.sh --watch` to have the iPhone app
carry it, as CI's pull request builds do. The choice stays until `--no-watch`: with no flag, a project that had the
watch app keeps it. An archive of a project without it stops at its first phase unless `BLITZSPLIT_SHIPS_WITHOUT_WATCH=YES` (the releases set it), so none ships the iPhone
app alone by mistake.

The project signs automatically with the team in `project.yml`; Sign in with Apple and the `webcredentials`
associated domain need a team that holds those capabilities for `com.quare.blitzsplit`.

A group's invite link opens the app through the `applinks` associated domain, once the system has downloaded
blitzsplit.com's `apple-app-site-association` after the install: a link opened in the first seconds still goes to
Safari. The system reads that file through Apple's CDN, which can take hours to pick up a change pushed to the site,
and the file only lists the app id of the team in `project.yml`, so a build signed by another team never opens the
links. Test it with `xcrun simctl openurl <udid> https://blitzsplit.com/g/<code>`, or by tapping the link in Notes
or Messages; a link typed into Safari's address bar always stays in Safari.

## Build and run the web app

The web app consumes the shared Kotlin as the npm package `blitzsplit-shared`, a local dependency on
`shared/build/dist/js/productionLibrary`. Build it once before installing:

```shell
./gradlew :shared:jsBrowserProductionLibraryDistribution
npm --prefix webApp install
```

Then run the dev server, or build `webApp/dist`:

```shell
npm --prefix webApp run dev
npm --prefix webApp run build
```

Both rebuild the shared library first (the `predev` and `prebuild` scripts). Vite serves on
http://localhost:5173.

While writing a Kotlin change the web shows, `npm --prefix webApp run dev:fast` starts sooner: it serves the shared
library's development build (`shared/build/dist/js/developmentLibrary`), which Gradle links again in about 3 seconds
after a Kotlin change, where the production build takes 17. Nothing is removed nor renamed in that build, so it is not
what ships: look at a finished change with `run dev`. Its types are still the installed production build's, as old
as the last `npm --prefix webApp run shared`.

The local database lives in the browser's OPFS storage for that origin, and only one tab can
hold it at a time: a second tab says the app is open in another tab and opens once the first closes, as soon as
it's visible. Clear the database from DevTools → Application → Storage → Clear site data to start over.

## Check your change

```shell
./gradlew jvmTest            # the unit tests
./gradlew :koverVerifyCi     # 80% line coverage of core and feature
./gradlew assertModuleGraph  # the module dependency rules
./scripts/ktlint.sh          # Kotlin style (--format to autocorrect)
./scripts/cpd.sh             # no new copied code in Kotlin, Swift and TypeScript
```

## Next steps

- [Architecture guide](ai_agents.md): the conventions every module follows, and the checklist a new feature goes
  through.
- [Code style](architecture/code-style.md): the ktlint rules, and the Swift and TypeScript conventions.
- [Testing](testing/README.md): what is tested, and how.
