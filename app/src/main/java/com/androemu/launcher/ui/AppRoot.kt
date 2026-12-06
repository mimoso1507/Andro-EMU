package com.androemu.launcher.ui

import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.androemu.launcher.ActivityEvents
import com.androemu.launcher.AndroEmuApp
import com.androemu.launcher.data.Collections
import com.androemu.launcher.data.StartupView
import com.androemu.launcher.data.TransitionStyle
import com.androemu.launcher.input.InputAction
import com.androemu.launcher.model.ANDROID_SYSTEM_ID
import com.androemu.launcher.ui.components.LocalApp
import com.androemu.launcher.ui.components.LocalSettings
import com.androemu.launcher.ui.screens.BluetoothScreen
import com.androemu.launcher.ui.screens.ControllerScreen
import com.androemu.launcher.ui.screens.RemapWizardScreen
import com.androemu.launcher.ui.screens.GameEditScreen
import com.androemu.launcher.ui.screens.GamesScreen
import com.androemu.launcher.ui.screens.Screensaver
import com.androemu.launcher.ui.screens.ScraperScreen
import com.androemu.launcher.ui.screens.SettingsScreen
import com.androemu.launcher.ui.screens.SystemsScreen
import com.androemu.launcher.ui.theme.AndroEmuTheme
import com.androemu.launcher.ui.theme.LocalLook
import com.androemu.launcher.ui.theme.UiLook
import com.androemu.launcher.ui.theme.family

object Routes {
    const val SYSTEMS = "systems"
    fun games(id: String) = "games/${Uri.encode(id)}"
    fun settings(page: String) = "settings/$page"
    const val SCRAPER = "scraper"
    fun scraper(systemId: String) = "scraper?system=${Uri.encode(systemId)}"
    const val CONTROLLER = "controller"
    const val BLUETOOTH = "bluetooth"
    const val MANUAL = "manual"
    fun edit(gameId: String) = "edit/${Uri.encode(gameId)}"
}

fun NavHostController.goHome() {
    popBackStack(Routes.SYSTEMS, inclusive = false)
}

@Composable
fun AndroEmuRoot(app: AndroEmuApp) {
    val settings by app.settings.state.collectAsStateWithLifecycle()
    val look = remember(
        settings.themeId, settings.themePack, settings.accentOverride, settings.cornerRadius, settings.fontScale, settings.configDir,
        settings.customColors, settings.uiFont, settings.carouselSize, settings.listWidth, settings.mediaSize,
    ) {
        val pack = app.themes.load(settings)
        UiLook(
            palette = app.themes.palette(settings, pack),
            pack = pack,
            corner = pack?.pack?.cornerRadius ?: settings.cornerRadius,
            fontScale = pack?.pack?.fontScale ?: settings.fontScale,
            font = settings.uiFont.family(),
            carouselSize = settings.carouselSize.coerceIn(180, 520),
            listWidth = settings.listWidth.coerceIn(0.25f, 0.7f),
            mediaSize = settings.mediaSize.coerceIn(0.3f, 0.85f),
        )
    }
    CompositionLocalProvider(LocalApp provides app, LocalSettings provides settings, LocalLook provides look) {
        AndroEmuTheme(look) {
            val nav = rememberNavController()
            LaunchedEffect(Unit) { ActivityEvents.homePressed.collect { nav.goHome() } }
            AppNavHost(nav)
            Screensaver()
        }
    }
}

@Composable
private fun AppNavHost(nav: NavHostController) {
    val s = LocalSettings.current
    val dur = (300 / s.animationSpeed.coerceIn(0.25f, 4f)).toInt()
    val style = if (!s.animations) TransitionStyle.NONE else s.transitionStyle
    val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        when (style) {
            TransitionStyle.SLIDE -> slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(dur)) + fadeIn(tween(dur))
            TransitionStyle.FADE -> fadeIn(tween(dur))
            TransitionStyle.SCALE -> scaleIn(tween(dur), initialScale = 0.92f) + fadeIn(tween(dur))
            TransitionStyle.NONE -> EnterTransition.None
        }
    }
    val exit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        when (style) {
            TransitionStyle.SLIDE -> slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(dur)) + fadeOut(tween(dur))
            TransitionStyle.FADE -> fadeOut(tween(dur))
            TransitionStyle.SCALE -> scaleOut(tween(dur), targetScale = 1.05f) + fadeOut(tween(dur))
            TransitionStyle.NONE -> ExitTransition.None
        }
    }
    val popEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        if (style == TransitionStyle.SLIDE) slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(dur)) + fadeIn(tween(dur)) else enter(this)
    }
    val popExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        if (style == TransitionStyle.SLIDE) slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(dur)) + fadeOut(tween(dur)) else exit(this)
    }

    val startArg = remember {
        when (s.startupView) {
            StartupView.SYSTEMS -> null
            StartupView.LAST_SYSTEM -> s.lastSystem.ifBlank { null }
            StartupView.FAVORITES -> Collections.FAVORITES
            StartupView.ALL_GAMES -> Collections.ALL
            StartupView.ANDROID -> ANDROID_SYSTEM_ID
        }
    }

    val startHandled = rememberSaveable { mutableStateOf(false) }

    NavHost(nav, startDestination = Routes.SYSTEMS, enterTransition = enter, exitTransition = exit, popEnterTransition = popEnter, popExitTransition = popExit) {
        composable(Routes.SYSTEMS) {
            LaunchedEffect(Unit) {
                if (!startHandled.value) {
                    startHandled.value = true
                    startArg?.let { nav.navigate(Routes.games(it)) }
                }
            }
            SystemsScreen(nav)
        }
        composable("games/{id}") { e -> GamesScreen(nav, Uri.decode(e.arguments?.getString("id") ?: "")) }
        composable("settings/{page}") { e -> SettingsScreen(nav, e.arguments?.getString("page") ?: "root") }
        composable(
            "scraper?system={system}",
            arguments = listOf(navArgument("system") { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) { e -> ScraperScreen(nav, e.arguments?.getString("system")?.let(Uri::decode)) }
        composable(Routes.CONTROLLER) { ControllerScreen(nav) }
        composable("remapWizard/{player}") { e -> RemapWizardScreen(nav, e.arguments?.getString("player")?.toIntOrNull() ?: 1) }
        composable(Routes.BLUETOOTH) { BluetoothScreen(nav) }
        composable(Routes.MANUAL) { com.androemu.launcher.ui.screens.ManualScreen(nav) }
        composable("edit/{id}") { e -> GameEditScreen(nav, Uri.decode(e.arguments?.getString("id") ?: "")) }
    }
}

/** Recoge las acciones del mando mientras la pantalla está en composición. */
@Composable
fun OnInputAction(enabled: Boolean = true, handler: (InputAction) -> Unit) {
    val app = LocalApp.current
    val current by rememberUpdatedState(handler)
    val on by rememberUpdatedState(enabled)
    LaunchedEffect(Unit) { app.input.actions.collect { if (on) current(it) } }
}
