package com.androemu.launcher.input

import android.view.KeyEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Acciones lógicas del front end; cada una se puede asignar a uno o varios botones. */
enum class InputAction(val label: String) {
    ACCEPT("Aceptar / lanzar"),
    BACK("Atrás"),
    MENU("Menú principal"),
    OPTIONS("Opciones del juego / lista"),
    FAVORITE("Marcar favorito"),
    RANDOM("Juego aleatorio"),
    SEARCH("Buscar"),
    PAGE_UP("Página / sistema anterior"),
    PAGE_DOWN("Página / sistema siguiente"),
    LETTER_UP("Letra anterior"),
    LETTER_DOWN("Letra siguiente"),
}

object InputDefaults {
    val map: Map<InputAction, List<Int>> = mapOf(
        InputAction.ACCEPT to listOf(KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER),
        InputAction.BACK to listOf(KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE),
        InputAction.MENU to listOf(KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_F1),
        InputAction.OPTIONS to listOf(KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_F2),
        InputAction.FAVORITE to listOf(KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_F),
        InputAction.SEARCH to listOf(KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_SEARCH, KeyEvent.KEYCODE_S),
        InputAction.RANDOM to listOf(KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_R),
        InputAction.PAGE_UP to listOf(KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_PAGE_UP),
        InputAction.PAGE_DOWN to listOf(KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_PAGE_DOWN),
        InputAction.LETTER_UP to listOf(KeyEvent.KEYCODE_BUTTON_L2),
        InputAction.LETTER_DOWN to listOf(KeyEvent.KEYCODE_BUTTON_R2),
    )

    fun keyName(code: Int): String = KeyEvent.keyCodeToString(code)
        .removePrefix("KEYCODE_")
        .removePrefix("BUTTON_")
        .replace('_', ' ')
}

/**
 * Traduce botones físicos a [InputAction] según el mapeo configurado y
 * publica las acciones para que la pantalla visible reaccione.
 */
class InputMapper {
    private val _actions = MutableSharedFlow<InputAction>(extraBufferCapacity = 16)
    val actions: SharedFlow<InputAction> = _actions.asSharedFlow()

    /** Si no es null, la próxima tecla pulsada se entrega aquí (pantalla de reasignación). */
    @Volatile
    var capture: ((Int) -> Unit)? = null

    /** Si no es null, recibe TODAS las teclas sin traducir (asistente de mapeo). */
    @Volatile
    var raw: ((android.view.KeyEvent) -> Unit)? = null

    private var lookup: Map<Int, InputAction> = buildLookup(emptyMap(), false)

    fun configure(custom: Map<InputAction, List<Int>>, swapAcceptBack: Boolean) {
        lookup = buildLookup(custom, swapAcceptBack)
    }

    fun actionFor(keyCode: Int): InputAction? = lookup[keyCode]

    fun emit(action: InputAction) {
        _actions.tryEmit(action)
    }

    companion object {
        fun effectiveMap(custom: Map<InputAction, List<Int>>): Map<InputAction, List<Int>> =
            InputAction.entries.associateWith { custom[it] ?: InputDefaults.map[it].orEmpty() }

        private fun buildLookup(custom: Map<InputAction, List<Int>>, swap: Boolean): Map<Int, InputAction> {
            val out = HashMap<Int, InputAction>()
            effectiveMap(custom).forEach { (action, codes) ->
                codes.forEach { code -> out.putIfAbsent(code, action) }
            }
            if (swap) {
                // Distribución "Nintendo": intercambia los botones A y B del mando.
                val a = out[KeyEvent.KEYCODE_BUTTON_A]
                val b = out[KeyEvent.KEYCODE_BUTTON_B]
                if (a != null && b != null) {
                    out[KeyEvent.KEYCODE_BUTTON_A] = b
                    out[KeyEvent.KEYCODE_BUTTON_B] = a
                }
            }
            return out
        }
    }
}
