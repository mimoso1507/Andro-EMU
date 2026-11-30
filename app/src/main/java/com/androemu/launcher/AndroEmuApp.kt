package com.androemu.launcher

import android.app.Application
import com.androemu.launcher.data.AndroidAppsSource
import com.androemu.launcher.data.LibraryRepository
import com.androemu.launcher.data.SettingsRepository
import com.androemu.launcher.input.InputMapper
import com.androemu.launcher.launch.GameLauncher
import com.androemu.launcher.scrape.ScrapeManager
import com.androemu.launcher.ui.theme.ThemeRepository

class AndroEmuApp : Application() {
    lateinit var settings: SettingsRepository; private set
    lateinit var apps: AndroidAppsSource; private set
    lateinit var library: LibraryRepository; private set
    lateinit var launcher: GameLauncher; private set
    lateinit var scraper: ScrapeManager; private set
    lateinit var themes: ThemeRepository; private set
    val input = InputMapper()

    override fun onCreate() {
        super.onCreate()
        settings = SettingsRepository(this)
        apps = AndroidAppsSource(this)
        library = LibraryRepository(this, settings, apps)
        launcher = GameLauncher(this)
        scraper = ScrapeManager(this, settings, library)
        themes = ThemeRepository()
        input.configure(settings.current.keyMap, settings.current.swapAcceptBack)
    }
}
