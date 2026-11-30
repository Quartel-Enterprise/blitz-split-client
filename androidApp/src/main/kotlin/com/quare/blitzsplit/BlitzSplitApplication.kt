package com.quare.blitzsplit

import android.app.Application
import android.content.Context
import androidx.lifecycle.ProcessLifecycleOwner
import com.quare.blitzsplit.core.inappupdate.CurrentActivityProvider
import com.quare.blitzsplit.core.provider.analytics.AnalyticsHub
import com.quare.blitzsplit.core.provider.analytics.FirebaseAnalyticsService
import com.quare.blitzsplit.core.provider.crashlytics.startCrashReporting
import com.quare.blitzsplit.push.PushSetup
import com.quare.blitzsplit.shared.di.startBlitzSplitKoin
import com.quare.blitzsplit.shared.settings.LegacyAppLocale
import com.quare.blitzsplit.shared.storescreenshots.startBlitzSplitForStoreVideoIfAsked
import com.quare.blitzsplit.watch.WatchSignOutRelay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext

class BlitzSplitApplication : Application() {
    // Why: what follows the account for the app's whole life, as SyncCoordinator's own scope.
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /*
     * Why: before Android 13 the application's own strings (the notification channels' names) follow Profile ›
     * Language's pick from the next start of the app.
     */
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LegacyAppLocale.wrapApplication(base))
    }

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.HAS_FIREBASE) startCrashReporting(isDebug = BuildConfig.DEBUG)
        val startedForStoreVideo =
            BuildConfig.DEBUG &&
                startBlitzSplitForStoreVideoIfAsked(this) { androidContext(this@BlitzSplitApplication) }
        if (!startedForStoreVideo) startBlitzSplitKoin { androidContext(this@BlitzSplitApplication) }
        if (BuildConfig.HAS_FIREBASE && BuildConfig.COLLECTS_ANALYTICS && !BuildConfig.DEBUG) {
            get<AnalyticsHub>().attach(FirebaseAnalyticsService(this))
        } else if (BuildConfig.HAS_FIREBASE) {
            /*
             * Why: the SDK keeps the runtime setting over the manifest's, so a release build that turned it on before
             * (a debug build installed over it, or the kill switch shipped in an update) would keep collecting.
             */
            FirebaseAnalyticsService(this).setCollectionEnabled(false)
        }
        PushSetup.start(this, setPushDevice = get())
        WatchSignOutRelay.start(
            context = this,
            observeAccountSignOuts = get(),
            scope = appScope,
        )
        // Why: Google Play's update flow starts from the Activity in front, whichever screen asked for it.
        registerActivityLifecycleCallbacks(get<CurrentActivityProvider>())
        ProcessLifecycleOwner.get().lifecycle.addObserver(AppForegroundObserver(reportAppForeground = get()))
    }
}
