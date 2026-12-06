package com.androemu.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.androemu.launcher.data.StorageVolumes
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import android.content.pm.ActivityInfo
import android.media.AudioManager
import com.androemu.launcher.ui.components.UiSounds
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.androemu.launcher.data.AppSettings
import com.androemu.launcher.input.InputAction
import com.androemu.launcher.ui.AndroEmuRoot
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Estado compartido de la actividad que leen las pantallas (salvapantallas, botón Home). */
object ActivityEvents {
    val lastInteraction = MutableStateFlow(System.currentTimeMillis())
    val homePressed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    /** Pantalla de salvapantallas visible: la próxima tecla solo la cierra. */
    @Volatile var screensaverActive = false
    /** La pantalla visible quiere distinguir "mantener Aceptar" (submenú del juego) de una pulsación corta. */
    @Volatile var longAcceptEnabled = false
    val longAccept = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
}

class MainActivity : ComponentActivity() {
    private var fastScrollJob: Job? = null
    private var acceptJob: Job? = null
    private var acceptDown: KeyEvent? = null
    private var acceptLongFired = false

    // Si se pierde el foco (se abre un emulador, un diálogo…) sin soltar L1/R1, se detiene el recorrido.
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) {
            fastScrollJob?.cancel(); fastScrollJob = null
            acceptJob?.cancel(); acceptJob = null; acceptDown = null; acceptLongFired = false
        }
    }

    private val app get() = application as AndroEmuApp
    @Volatile private var navVolume = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Callback de menor prioridad: como launcher, "Atrás" en la pantalla raíz no cierra la app.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (isDefaultHome()) return
                isEnabled = false
                onBackPressedDispatcher.onBackPressed()
                isEnabled = true
            }
        })
        setContent { AndroEmuRoot(app) }

        val mountFilter = IntentFilter().apply {
            addAction(Intent.ACTION_MEDIA_MOUNTED)
            addAction(Intent.ACTION_MEDIA_UNMOUNTED)
            addAction(Intent.ACTION_MEDIA_REMOVED)
            addAction(Intent.ACTION_MEDIA_EJECT)
            addAction(Intent.ACTION_MEDIA_BAD_REMOVAL)
            addDataScheme("file")
        }
        ContextCompat.registerReceiver(this, mountReceiver, mountFilter, ContextCompat.RECEIVER_EXPORTED)
        lastVolumes = StorageVolumes.mounted(this).map { it.path }.toSet()

        lifecycleScope.launch {
            app.library.loadCached()
            if (app.settings.current.scanOnStartup || app.library.state.value.games.isEmpty()) app.library.rescan()
        }
        lifecycleScope.launch {
            app.settings.state.collect { s ->
                app.input.configure(s.keyMap, s.swapAcceptBack)
                applyWindowSettings(s)
            }
        }
        lifecycleScope.launch {
            app.settings.state.map { it.navSounds to it.navSoundVolume }.distinctUntilChanged().collect { (on, vol) ->
                navVolume = if (on) vol.coerceIn(0, 100) else 0
            }
        }
    }

    private fun applyWindowSettings(s: AppSettings) {
        if (s.keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (s.immersiveMode) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else controller.show(WindowInsetsCompat.Type.systemBars())
        // Andro-EMU solo funciona en horizontal (gira 180° con el sensor, nunca a vertical).
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

    override fun onResume() {
        super.onResume()
        ActivityEvents.lastInteraction.value = System.currentTimeMillis()
        lifecycleScope.launch { app.library.refreshApps() }
        // Por si se conectó o quitó una unidad mientras Andro-EMU estaba en segundo plano.
        val now = StorageVolumes.mounted(this).map { it.path }.toSet()
        if (lastVolumes.isNotEmpty() && now != lastVolumes) scheduleVolumeRescan(now.size > lastVolumes.size)
        lastVolumes = now
        applyWindowSettings(app.settings.current)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) ActivityEvents.homePressed.tryEmit(Unit)
    }

    private val swallowed = HashSet<Int>()
    private var mountJob: Job? = null
    private var lastVolumes: Set<String> = emptySet()

    /** Pendrive, SD o disco conectado/quitado: reescanea (con un pequeño retraso para que termine de montarse). */
    private val mountReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) = scheduleVolumeRescan(intent.action == Intent.ACTION_MEDIA_MOUNTED)
    }

    private fun scheduleVolumeRescan(mounted: Boolean) {
        if (!app.settings.current.rescanOnMount) return
        mountJob?.cancel()
        mountJob = lifecycleScope.launch {
            delay(2500)
            lastVolumes = StorageVolumes.mounted(this@MainActivity).map { it.path }.toSet()
            app.library.rescan()
            val msg = (if (mounted) "Unidad conectada. " else "Unidad desconectada. ") + app.library.state.value.lastScanMessage
            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val wasSaver = ActivityEvents.screensaverActive
        ActivityEvents.lastInteraction.value = System.currentTimeMillis()
        if (wasSaver) {
            ActivityEvents.screensaverActive = false
            return true
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        ActivityEvents.lastInteraction.value = System.currentTimeMillis()
        val code = event.keyCode
        // Las teclas de volumen y similares siempre las gestiona el sistema.
        if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN || code == KeyEvent.KEYCODE_VOLUME_MUTE ||
            code == KeyEvent.KEYCODE_HOME || code == KeyEvent.KEYCODE_POWER
        ) return super.dispatchKeyEvent(event)

        if (ActivityEvents.screensaverActive && event.action == KeyEvent.ACTION_DOWN) {
            ActivityEvents.screensaverActive = false
            swallowed += code
            return true
        }
        if (code in swallowed) {
            if (event.action == KeyEvent.ACTION_UP) swallowed -= code
            return true
        }

        app.input.raw?.let { cb ->
            cb(event)
            return true
        }
        app.input.capture?.let { cb ->
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                app.input.capture = null
                cb(code)
            }
            return true
        }

        val action = app.input.actionFor(code)
        if (event.action == KeyEvent.ACTION_DOWN && isNavKey(code)) UiSounds.nav(navVolume)
        return when (action) {
            null -> super.dispatchKeyEvent(event)
            InputAction.ACCEPT -> {
                if (ActivityEvents.longAcceptEnabled || acceptDown != null) {
                    // Pulsación corta = jugar (se entrega al soltar); mantener ~0,6 s = submenú del juego.
                    when (event.action) {
                        KeyEvent.ACTION_DOWN -> if (event.repeatCount == 0) {
                            acceptDown = event; acceptLongFired = false
                            acceptJob?.cancel()
                            acceptJob = lifecycleScope.launch {
                                delay(600)
                                acceptLongFired = true
                                UiSounds.jump(navVolume)
                                ActivityEvents.longAccept.tryEmit(Unit)
                            }
                        }
                        KeyEvent.ACTION_UP -> {
                            acceptJob?.cancel(); acceptJob = null
                            val down = acceptDown
                            acceptDown = null
                            if (!acceptLongFired && down != null && !event.isCanceled) {
                                UiSounds.accept(navVolume)
                                fun center(src: KeyEvent, act: Int) = KeyEvent(src.downTime, src.eventTime, act, KeyEvent.KEYCODE_DPAD_CENTER, 0,
                                    src.metaState, src.deviceId, src.scanCode, src.flags, src.source)
                                super.dispatchKeyEvent(center(down, KeyEvent.ACTION_DOWN))
                                super.dispatchKeyEvent(center(event, KeyEvent.ACTION_UP))
                            }
                            acceptLongFired = false
                        }
                    }
                    return true
                }
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) UiSounds.accept(navVolume)
                if (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER || code == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                    super.dispatchKeyEvent(event)
                } else {
                    // Botón A (u otro) -> se traduce a "centro de la cruceta" para que lo entienda Compose.
                    super.dispatchKeyEvent(
                        KeyEvent(event.downTime, event.eventTime, event.action, KeyEvent.KEYCODE_DPAD_CENTER, event.repeatCount,
                            event.metaState, event.deviceId, event.scanCode, event.flags, event.source)
                    )
                }
            }
            InputAction.BACK -> {
                if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) {
                    UiSounds.back(navVolume)
                    onBackPressedDispatcher.onBackPressed()
                }
                true
            }
            else -> {
                val st = app.settings.current
                val isPage = action == InputAction.PAGE_UP || action == InputAction.PAGE_DOWN
                if (isPage && st.fastScrollOneByOne) {
                    // Mantener L1/R1: avanza de uno en uno a ritmo fijo (más rápido que la repetición
                    // de las flechas) hasta soltar el botón. Se ignoran las repeticiones del sistema.
                    if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                        fastScrollJob?.cancel()
                        fastScrollJob = lifecycleScope.launch {
                            app.input.emit(action); UiSounds.jump(navVolume)
                            delay(260)
                            var lastSound = 0L
                            while (true) {
                                app.input.emit(action)
                                val now = System.currentTimeMillis()
                                if (now - lastSound > 90) { UiSounds.nav(navVolume); lastSound = now }
                                delay(app.settings.current.fastScrollIntervalMs.coerceIn(10, 500).toLong())
                            }
                        }
                    } else if (event.action == KeyEvent.ACTION_UP) {
                        fastScrollJob?.cancel(); fastScrollJob = null
                    }
                    return true
                }
                if (event.action == KeyEvent.ACTION_DOWN && (event.repeatCount == 0 || action.repeats())) {
                    if (action.repeats()) UiSounds.jump(navVolume)
                    app.input.emit(action)
                }
                true
            }
        }
    }

    private fun InputAction.repeats() = this == InputAction.PAGE_UP || this == InputAction.PAGE_DOWN ||
        this == InputAction.LETTER_UP || this == InputAction.LETTER_DOWN

    private fun isNavKey(code: Int) = code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN ||
        code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT

    fun isDefaultHome(): Boolean {
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val res = packageManager.resolveActivity(i, 0)
        return res?.activityInfo?.packageName == packageName
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(mountReceiver) }
        super.onDestroy()
    }
}
