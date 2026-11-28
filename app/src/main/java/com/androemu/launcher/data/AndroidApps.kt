package com.androemu.launcher.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.util.LruCache
import androidx.core.graphics.drawable.toBitmap
import com.androemu.launcher.model.ANDROID_SYSTEM_ID
import com.androemu.launcher.model.Game

data class InstalledApp(val packageName: String, val label: String, val isGame: Boolean)

/** Lista las apps instaladas con icono de lanzador y las convierte en "juegos" del sistema Android. */
class AndroidAppsSource(private val context: Context) {
    private val pm: PackageManager = context.packageManager
    private val iconCache = LruCache<String, Bitmap>(200)

    fun installedApps(): List<InstalledApp> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val leanback = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        val infos = pm.queryIntentActivities(intent, 0) + pm.queryIntentActivities(leanback, 0)
        return infos
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != context.packageName }
            .map { ai -> InstalledApp(ai.packageName, pm.getApplicationLabel(ai).toString(), isGame(ai)) }
            .sortedBy { it.label.lowercase() }
    }

    @Suppress("DEPRECATION")
    private fun isGame(ai: ApplicationInfo): Boolean =
        ai.category == ApplicationInfo.CATEGORY_GAME || (ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0

    fun buildGames(settings: AppSettings): List<Game> = installedApps()
        .filter { app ->
            app.packageName !in settings.hiddenApps && when (settings.androidAppsMode) {
                AndroidAppsMode.GAMES_ONLY -> app.isGame || app.packageName in settings.selectedApps
                AndroidAppsMode.ALL -> true
                AndroidAppsMode.SELECTED -> app.packageName in settings.selectedApps
            }
        }
        .map { app ->
            Game(
                id = "app:${app.packageName}",
                systemId = ANDROID_SYSTEM_ID,
                path = app.packageName,
                fileName = app.packageName,
                name = app.label,
                packageName = app.packageName,
                genre = if (app.isGame) "Juego" else "App",
            )
        }

    fun icon(packageName: String): Bitmap? {
        iconCache.get(packageName)?.let { return it }
        return runCatching { pm.getApplicationIcon(packageName).toBitmap(192, 192) }
            .getOrNull()
            ?.also { iconCache.put(packageName, it) }
    }

    fun isInstalled(packageName: String): Boolean = runCatching {
        pm.getPackageInfo(packageName, 0); true
    }.getOrDefault(false)
}
