package com.androemu.launcher.ui.components

import android.net.Uri
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import java.io.File

/**
 * Vídeo del juego en bucle. Empieza tras [delayMs] para no cargar vídeos al pasar rápido por la lista,
 * y se pausa cuando Andro-EMU pasa a segundo plano (al lanzar un juego).
 * Devuelve false mientras no se está mostrando, para que se pueda dibujar la captura debajo.
 */
@OptIn(UnstableApi::class)
@Composable
fun GameVideo(path: String, modifier: Modifier, muted: Boolean, delayMs: Int, onPlaying: (Boolean) -> Unit = {}) {
    val context = LocalContext.current
    var show by remember(path) { mutableStateOf(false) }
    LaunchedEffect(path) {
        show = false; onPlaying(false)
        delay(delayMs.toLong())
        show = File(path).isFile
    }
    if (!show) return
    val player = remember(path) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(path))))
            repeatMode = Player.REPEAT_MODE_ALL
            volume = if (muted) 0f else 1f
            addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) { onPlaying(isPlaying) }
            })
            prepare()
            playWhenReady = true
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(player, lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_PAUSE -> player.pause()
                Lifecycle.Event.ON_RESUME -> player.play()
                else -> Unit
            }
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs); player.release(); onPlaying(false) }
    }
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                isFocusable = false
                this.player = player
            }
        },
        update = { it.player = player },
        modifier = modifier,
    )
}
