package com.androemu.launcher.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.androemu.launcher.ui.components.FocusCard
import com.androemu.launcher.ui.components.MenuEntry
import com.androemu.launcher.ui.components.OverlayMenu
import com.androemu.launcher.ui.components.ScreenBackground
import com.androemu.launcher.ui.components.StatusCluster
import com.androemu.launcher.ui.theme.LocalLook
import kotlin.math.roundToInt

/** Elementos declarativos de una página de ajustes. */
sealed interface SettingItem {
    data class Header(val title: String) : SettingItem
    data class Toggle(val title: String, val value: Boolean, val desc: String? = null, val onChange: (Boolean) -> Unit) : SettingItem
    data class Choice<T>(
        val title: String, val value: T, val options: List<Pair<T, String>>, val desc: String? = null, val onChange: (T) -> Unit,
    ) : SettingItem
    data class Slider(
        val title: String, val value: Float, val min: Float, val max: Float, val step: Float,
        val format: (Float) -> String = { if (step >= 1f) it.roundToInt().toString() else "%.2f".format(it) },
        val desc: String? = null, val onChange: (Float) -> Unit,
    ) : SettingItem
    data class TextValue(
        val title: String, val value: String, val desc: String? = null, val password: Boolean = false,
        val numeric: Boolean = false, val onChange: (String) -> Unit,
    ) : SettingItem
    data class Action(val title: String, val desc: String? = null, val icon: ImageVector? = null, val detail: String? = null, val onClick: () -> Unit) : SettingItem
    data class Info(val title: String, val value: String) : SettingItem
}

private sealed interface EditState {
    data class Text(val item: SettingItem.TextValue) : EditState
    data class Pick(val item: SettingItem.Choice<Any?>) : EditState
}

@Suppress("UNCHECKED_CAST")
@Composable
fun SettingsList(title: String, items: List<SettingItem>, onBack: () -> Unit, subtitle: String? = null) {
    val p = LocalLook.current.palette
    var edit by remember { mutableStateOf<EditState?>(null) }
    val firstFocusable = items.indexOfFirst { it !is SettingItem.Header && it !is SettingItem.Info }
    // Recuerda la opción enfocada y el desplazamiento de cada página (también al volver de un
    // submenú o tras cambiar un ajuste), para no saltar al inicio de la lista.
    val listState = rememberLazyListState()
    var focusedIdx by rememberSaveable { mutableIntStateOf(firstFocusable) }
    val requesters = remember { mutableMapOf<Int, FocusRequester>() }
    fun reqFor(i: Int) = requesters.getOrPut(i) { FocusRequester() }
    suspend fun restoreFocus() {
        val target = focusedIdx.takeIf { it in items.indices && items[it] !is SettingItem.Header && items[it] !is SettingItem.Info } ?: firstFocusable
        if (target < 0) return
        if (listState.layoutInfo.visibleItemsInfo.none { it.index == target }) listState.scrollToItem((target - 2).coerceAtLeast(0))
        repeat(5) { if (runCatching { reqFor(target).requestFocus() }.isSuccess) return; kotlinx.coroutines.delay(16) }
    }

    ScreenBackground {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Atrás", tint = p.text) }
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.headlineSmall, color = p.text, fontWeight = FontWeight.Bold)
                    if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.labelLarge, color = p.textDim)
                }
                StatusCluster()
            }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    Modifier.widthIn(max = 900.dp).fillMaxWidth(),
                    state = listState,
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 40.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    itemsIndexed(items) { i, item ->
                        val fr = reqFor(i)
                        val onFocus = { focusedIdx = i }
                        when (item) {
                            is SettingItem.Header -> Text(
                                item.title.uppercase(), color = p.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 18.dp, bottom = 4.dp, start = 8.dp),
                            )
                            is SettingItem.Info -> Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                                Text(item.title, color = p.textDim, modifier = Modifier.weight(1f))
                                Text(item.value, color = p.text)
                            }
                            is SettingItem.Toggle -> SettingRow(item.title, item.desc, fr, onFocus = onFocus, onClick = { item.onChange(!item.value) },
                                onLeftRight = { item.onChange(!item.value) }) {
                                Switch(
                                    checked = item.value, onCheckedChange = null,
                                    colors = SwitchDefaults.colors(checkedTrackColor = p.primary, checkedThumbColor = Color.White),
                                )
                            }
                            is SettingItem.Choice<*> -> {
                                val c = item as SettingItem.Choice<Any?>
                                val label = c.options.firstOrNull { it.first == c.value }?.second ?: c.value?.toString() ?: "—"
                                SettingRow(c.title, c.desc, fr, onFocus = onFocus, onClick = { edit = EditState.Pick(c) }, onLeftRight = { dir ->
                                    if (c.options.isNotEmpty()) {
                                        val idx = c.options.indexOfFirst { it.first == c.value }
                                        val next = (idx + dir + c.options.size) % c.options.size
                                        c.onChange(c.options[next].first)
                                    }
                                }) { ValueText("‹ $label ›") }
                            }
                            is SettingItem.Slider -> SettingRow(item.title, item.desc, fr, onFocus = onFocus, onClick = {
                                val n = item.value + item.step
                                item.onChange(if (n > item.max + 1e-4f) item.min else n)
                            }, onLeftRight = { dir ->
                                item.onChange((item.value + dir * item.step).coerceIn(item.min, item.max))
                            }) { ValueText("‹ ${item.format(item.value)} ›") }
                            is SettingItem.TextValue -> SettingRow(item.title, item.desc, fr, onFocus = onFocus, onClick = { edit = EditState.Text(item) }) {
                                ValueText(if (item.password && item.value.isNotEmpty()) "••••••" else item.value.ifBlank { "—" })
                            }
                            is SettingItem.Action -> SettingRow(item.title, item.desc, fr, onFocus = onFocus, onClick = item.onClick, icon = item.icon) {
                                if (item.detail != null) ValueText(item.detail)
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = p.textDim)
                            }
                        }
                    }
                }
            }
        }
    }
    // Al entrar (o volver de un submenú) y al cerrar una lista de opciones o un cuadro de texto, el foco vuelve a la misma opción.
    LaunchedEffect(edit) { if (edit == null) restoreFocus() }

    when (val e = edit) {
        null -> Unit
        is EditState.Pick -> OverlayMenu(e.item.title, e.item.options.map { (v, l) ->
            MenuEntry(l, if (v == e.item.value) "●" else null) { e.item.onChange(v); edit = null }
        }, onDismiss = { edit = null })
        is EditState.Text -> SettingsTextPrompt(e.item, onDismiss = { edit = null })
    }
}

@Composable
private fun ValueText(text: String) {
    val p = LocalLook.current.palette
    Text(text, color = p.secondary, style = MaterialTheme.typography.bodyLarge, maxLines = 1, modifier = Modifier.widthIn(max = 320.dp))
}

@Composable
private fun SettingRow(
    title: String, desc: String?, focusRequester: FocusRequester?, onClick: () -> Unit,
    onLeftRight: ((Int) -> Unit)? = null, icon: ImageVector? = null, onFocus: (() -> Unit)? = null, trailing: @Composable () -> Unit,
) {
    val p = LocalLook.current.palette
    FocusCard(
        Modifier.fillMaxWidth().onPreviewKeyEvent { ev ->
            if (onLeftRight == null || ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (ev.key) {
                Key.DirectionLeft -> { onLeftRight(-1); true }
                Key.DirectionRight -> { onLeftRight(1); true }
                else -> false
            }
        },
        onClick = onClick, onFocus = onFocus, focusRequester = focusRequester, background = p.surface.copy(alpha = 0.7f),
        shapeRadius = (LocalLook.current.corner * 0.7f).toInt(),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) { Icon(icon, null, tint = p.primary, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(12.dp)) }
            Column(Modifier.weight(1f)) {
                Text(title, color = p.text, style = MaterialTheme.typography.bodyLarge)
                if (desc != null) Text(desc, color = p.textDim, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

@Composable
fun SettingsTextPrompt(item: SettingItem.TextValue, onDismiss: () -> Unit) {
    val p = LocalLook.current.palette
    var text by remember { mutableStateOf(item.value) }
    val fr = remember { FocusRequester() }
    BackHandler(onBack = onDismiss)
    fun save() { item.onChange(text.trim()); onDismiss() }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 620.dp).fillMaxWidth(0.92f).clip(RoundedCornerShape(16.dp)).background(p.surface).padding(18.dp)) {
            Text(item.title, color = p.text, style = MaterialTheme.typography.titleLarge)
            if (item.desc != null) Text(item.desc, color = p.textDim, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.size(10.dp))
            OutlinedTextField(
                value = text, onValueChange = { text = it }, singleLine = true,
                modifier = Modifier.fillMaxWidth().focusRequester(fr),
                visualTransformation = if (item.password) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Done,
                    keyboardType = when { item.numeric -> KeyboardType.Number; item.password -> KeyboardType.Password; else -> KeyboardType.Text },
                ),
                keyboardActions = KeyboardActions(onDone = { save() }),
            )
            Spacer(Modifier.size(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = ::save) { Text("Guardar") }
                OutlinedButton(onClick = onDismiss) { Text("Cancelar") }
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
}
