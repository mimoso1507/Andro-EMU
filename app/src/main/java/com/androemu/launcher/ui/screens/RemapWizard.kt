package com.androemu.launcher.ui.screens

import android.view.InputDevice
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.androemu.launcher.data.RaCatalog
import com.androemu.launcher.ui.components.LocalApp
import com.androemu.launcher.ui.components.ScreenBackground
import com.androemu.launcher.ui.theme.LocalLook
import kotlinx.coroutines.delay

private const val IDENTIFY_MS = 4000L
private const val SKIP_MS = 2000L

private fun keyToRa(code: Int): String = when (code) {
    KeyEvent.KEYCODE_DPAD_UP -> "h0up"
    KeyEvent.KEYCODE_DPAD_DOWN -> "h0down"
    KeyEvent.KEYCODE_DPAD_LEFT -> "h0left"
    KeyEvent.KEYCODE_DPAD_RIGHT -> "h0right"
    else -> code.toString()
}

private fun keyName(code: Int): String =
    RaCatalog.buttons.firstOrNull { it.first == keyToRa(code) }?.second
        ?: KeyEvent.keyCodeToString(code).removePrefix("KEYCODE_").replace('_', ' ')

/**
 * Asistente de mapeo estilo consola:
 * 1) mantener cualquier botón 4 s en el mando que se quiere configurar;
 * 2) pulsar el botón para cada función; mantener 2 s cualquier botón para saltarla;
 * 3) resumen y guardar.
 */
@Composable
fun RemapWizardScreen(nav: NavHostController, player: Int) {
    val app = LocalApp.current
    val p = LocalLook.current.palette
    val steps = RaCatalog.retroPad

    var deviceId by remember { mutableIntStateOf(-1) }
    var deviceName by remember { mutableStateOf("") }
    var step by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    val result = remember { mutableStateMapOf<String, String>() }
    val names = remember { mutableStateMapOf<String, String>() }
    // Botón mantenido ahora mismo: código, dispositivo, desde cuándo.
    var heldCode by remember { mutableIntStateOf(-1) }
    var heldDevice by remember { mutableIntStateOf(-1) }
    var heldSince by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(0L) }
    val done = deviceId >= 0 && step >= steps.size
    var confirmAccept by remember { mutableStateOf(false) }

    fun save() {
        val map = result.toMap()
        app.settings.update { st -> st.copy(padRemap = if (map.isEmpty()) st.padRemap - player else st.padRemap + (player to map)) }
        nav.popBackStack()
    }

    fun advance() { step++; message = null }

    DisposableEffect(done, confirmAccept) {
        if (!done && !confirmAccept) app.input.raw = { e ->
            val fromOther = deviceId >= 0 && e.deviceId != deviceId
            // Atrás desde otro mando o el control remoto de la TV = cancelar.
            if (e.keyCode == KeyEvent.KEYCODE_BACK && e.action == KeyEvent.ACTION_UP &&
                (deviceId < 0 && e.eventTime - e.downTime < 1000 || fromOther)
            ) nav.popBackStack()
            // OK / Menú desde el control remoto = aceptar lo mapeado hasta ahora (pide confirmación).
            else if (fromOther && e.action == KeyEvent.ACTION_UP && e.keyCode in setOf(
                    KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_MENU)
            ) confirmAccept = true
            else if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) {
                if (deviceId < 0 || e.deviceId == deviceId) {
                    heldCode = e.keyCode; heldDevice = e.deviceId; heldSince = e.eventTime
                }
            } else if (e.action == KeyEvent.ACTION_UP && e.keyCode == heldCode && e.deviceId == heldDevice) {
                val dur = e.eventTime - heldSince
                heldCode = -1
                if (deviceId >= 0 && step < steps.size && heldSince > 0) {
                    if (dur < SKIP_MS) {
                        val value = keyToRa(e.keyCode)
                        val usedBy = result.entries.firstOrNull { it.value == value }?.key
                        if (usedBy != null) {
                            message = "${keyName(e.keyCode)} ya está en ${steps.first { it.first == usedBy }.second}. Pulsa otro o mantén 2 s para saltar."
                        } else {
                            result[steps[step].first] = value
                            names[steps[step].first] = keyName(e.keyCode)
                            advance()
                        }
                    }
                }
                heldSince = 0
            }
        } else app.input.raw = null
        onDispose { app.input.raw = null }
    }

    // Reloj para las barras de "mantener pulsado".
    LaunchedEffect(Unit) {
        while (true) {
            now = android.os.SystemClock.uptimeMillis()
            if (heldCode >= 0 && heldSince > 0) {
                val held = now - heldSince
                if (deviceId < 0 && held >= IDENTIFY_MS) {
                    deviceId = heldDevice
                    deviceName = InputDevice.getDevice(heldDevice)?.name ?: "Mando"
                    heldSince = 0 // la suelta no cuenta
                } else if (deviceId >= 0 && step < steps.size && held >= SKIP_MS) {
                    heldSince = 0
                    advance()
                }
            }
            delay(50)
        }
    }

    BackHandler(enabled = done) { nav.popBackStack() }

    ScreenBackground(accent = p.primary) {
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Mapear mando · Jugador $player", style = MaterialTheme.typography.headlineSmall, color = p.text, fontWeight = FontWeight.Bold)
            if (deviceName.isNotBlank()) Text(deviceName, color = p.secondary, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(24.dp))
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when {
                    deviceId < 0 -> {
                        val held = if (heldCode >= 0 && heldSince > 0) (now - heldSince).coerceAtLeast(0) else 0L
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Mantén pulsado cualquier botón del mando\nque quieres configurar durante 4 segundos",
                                color = p.text, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(24.dp))
                            CircularProgressIndicator(progress = { held / IDENTIFY_MS.toFloat() }, modifier = Modifier.size(96.dp), color = p.primary, strokeWidth = 8.dp)
                        }
                    }
                    !done -> {
                        val (_, label) = steps[step]
                        val skipping = if (heldCode >= 0 && heldSince > 0) ((now - heldSince) / SKIP_MS.toFloat()).coerceIn(0f, 1f) else 0f
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(max = 640.dp)) {
                            Text("${step + 1} / ${steps.size}", color = p.textDim)
                            Spacer(Modifier.height(8.dp))
                            Text("Pulsa el botón para", color = p.text, style = MaterialTheme.typography.titleMedium)
                            Text(label, color = p.primary, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black)
                            Spacer(Modifier.height(16.dp))
                            message?.let { Text(it, color = p.secondary, textAlign = TextAlign.Center) }
                            if (skipping > 0.15f) {
                                Spacer(Modifier.height(12.dp))
                                Text("Saltando…", color = p.textDim)
                                LinearProgressIndicator(progress = { skipping }, modifier = Modifier.fillMaxWidth(0.5f), color = p.secondary)
                            }
                        }
                    }
                    else -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(max = 640.dp)) {
                            Text("Listo. Revisa y guarda:", color = p.text, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                items(steps) { (id, label) ->
                                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(p.surface).padding(horizontal = 14.dp, vertical = 6.dp)) {
                                        Text(label, color = p.text, modifier = Modifier.weight(1f))
                                        Text(names[id] ?: "Por defecto (saltado)", color = if (id in result) p.secondary else p.textDim)
                                    }
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Button(onClick = { save() }) { Text("Guardar") }
                                OutlinedButton(onClick = { result.clear(); names.clear(); step = 0; message = null }) { Text("Repetir") }
                                OutlinedButton(onClick = { nav.popBackStack() }) { Text("Cancelar") }
                            }
                        }
                    }
                }
            }
            // Barra inferior: cómo saltar y cancelar.
            if (!done) Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.surfaceHigh).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (deviceId < 0) "Solo se escuchará el mando que mantengas pulsado. Atrás (pulsación corta) = cancelar."
                    else "Saltar: mantén cualquier botón 2 s · Control remoto: OK = aceptar, Atrás = cancelar" + if (step < steps.size) "  ·  Ahora salta: ${steps[step].second}" else "",
                    color = p.text, modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                if (deviceId >= 0) {
                    Button(onClick = { confirmAccept = true }) { Text("Aceptar") }
                    Spacer(Modifier.width(8.dp))
                }
                OutlinedButton(onClick = { nav.popBackStack() }) { Text("Cancelar") }
            }
        }
        if (confirmAccept) {
            val first = remember { androidx.compose.ui.focus.FocusRequester() }
            LaunchedEffect(Unit) { delay(50); runCatching { first.requestFocus() } }
            BackHandler { confirmAccept = false }
            Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.65f)), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.widthIn(max = 520.dp).clip(RoundedCornerShape(16.dp)).background(p.surface).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("¿Guardar el mapeo ahora?", color = p.text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("Se guardan ${result.size} de ${steps.size} botones. Los que falten quedan \"Por defecto\".",
                        color = p.textDim, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = { save() }, modifier = Modifier.focusRequester(first)) { Text("Sí, guardar") }
                        OutlinedButton(onClick = { confirmAccept = false }) { Text("Seguir mapeando") }
                    }
                }
            }
        }
    }
}
