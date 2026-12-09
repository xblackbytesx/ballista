package com.xblackbytesx.ballista

import com.xblackbytesx.ballista.notifications.NoticeStore
import android.app.Application
import android.content.Context
import com.xblackbytesx.ballista.apps.AppActions
import com.xblackbytesx.ballista.apps.AppRepository
import com.xblackbytesx.ballista.calendar.Agenda
import com.xblackbytesx.ballista.haptics.Haptics
import com.xblackbytesx.ballista.icons.IconLoader
import com.xblackbytesx.ballista.icons.IconPacks
import com.xblackbytesx.ballista.settings.SettingsStore
import com.xblackbytesx.ballista.system.Wallpaper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The few long-lived objects, built once per process (decision 4: no DI
 * framework; nothing here is big enough to need one). The launcher runs as
 * Home, so the process usually lives for days and cold starts are rare;
 * what does happen at start is the settings read and one app-list query.
 */
class BallistaApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    lateinit var settings: SettingsStore
        private set
    lateinit var apps: AppRepository
        private set
    lateinit var iconPacks: IconPacks
        private set
    lateinit var icons: IconLoader
        private set
    lateinit var actions: AppActions
        private set
    lateinit var haptics: Haptics
        private set
    lateinit var agenda: Agenda
        private set
    lateinit var wallpaper: Wallpaper
        private set
    lateinit var notices: NoticeStore
        private set

    override fun onCreate() {
        super.onCreate()
        settings = SettingsStore(this, scope)
        apps = AppRepository(this, scope, settings.settings)
        iconPacks = IconPacks(this)
        icons = IconLoader(this, iconPacks, apps::info)
        actions = AppActions(this)
        haptics = Haptics(this)
        agenda = Agenda(this)
        wallpaper = Wallpaper(this)
        notices = NoticeStore(this)
        apps.start()
        wallpaper.start()
        scope.launch {
            settings.settings.map { it.haptics }.distinctUntilChanged().collect { haptics.settings = it }
        }
        scope.launch { Seeding.seedOnce(this@BallistaApp) }
    }
}

val Context.ballista: BallistaApp get() = applicationContext as BallistaApp
