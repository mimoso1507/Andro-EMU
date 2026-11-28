package com.androemu.launcher.ui.screens

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.androemu.launcher.input.BluetoothControllers
import com.androemu.launcher.ui.Routes

@Composable
fun BluetoothScreen(nav: NavHostController) {
    val context = LocalContext.current
    val bt = remember { BluetoothControllers(context.applicationContext) }
    val st by bt.state.collectAsStateWithLifecycle()
    var showAll by rememberSaveable { mutableStateOf(false) }
    var scanAfterGrant by remember { mutableStateOf(false) }

    val enableBt = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        bt.refresh()
        if (scanAfterGrant && bt.state.value.enabled) bt.startScan()
        scanAfterGrant = false
    }
    val askPerms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        bt.start()
        if (res.values.all { it }) {
            if (!bt.state.value.enabled) runCatching { enableBt.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
            else if (scanAfterGrant) { bt.startScan(); scanAfterGrant = false }
        } else {
            scanAfterGrant = false
            Toast.makeText(context, "Sin permiso de Bluetooth solo se pueden ver los mandos ya conectados.", Toast.LENGTH_LONG).show()
        }
    }

    fun search() {
        when {
            !bt.hasPermissions() -> { scanAfterGrant = true; askPerms.launch(bt.requiredPermissions()) }
            !st.enabled -> { scanAfterGrant = true; runCatching { enableBt.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) } }
            else -> bt.startScan()
        }
    }

    DisposableEffect(Unit) {
        bt.start()
        onDispose { bt.stop() }
    }
    LaunchedEffect(Unit) { if (!bt.hasPermissions()) askPerms.launch(bt.requiredPermissions()) }

    val openSettings = {
        runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        Unit
    }

    val items = buildList {
        if (!st.supported) {
            add(SettingItem.Info("Este dispositivo no tiene Bluetooth", ""))
        } else {
            if (st.message.isNotBlank()) add(SettingItem.Info(st.message, ""))
            if (!st.hasPermission) add(SettingItem.Action("Dar permiso de Bluetooth", "Necesario para buscar y emparejar mandos", Icons.Filled.Bluetooth) {
                askPerms.launch(bt.requiredPermissions())
            })
            else if (!st.enabled) add(SettingItem.Action("Activar Bluetooth", icon = Icons.Filled.Bluetooth) {
                runCatching { enableBt.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
            })

            if (st.scanning) add(SettingItem.Action("Detener búsqueda", "Buscando…", Icons.Filled.Stop) { bt.stopScan() })
            else add(SettingItem.Action("Buscar mandos", "Pon el mando en modo emparejamiento antes", Icons.Filled.BluetoothSearching) { search() })
            add(SettingItem.Toggle("Mostrar todos los dispositivos", showAll, "Por defecto solo se muestran los que parecen mandos") { showAll = it })
        }

        add(SettingItem.Header("Mandos conectados (${st.controllers.size})"))
        if (st.controllers.isEmpty()) add(SettingItem.Info("Ninguno", ""))
        st.controllers.forEachIndexed { i, c ->
            add(SettingItem.Info("Jugador ${i + 1}", c.name + if (!c.external) " (integrado)" else ""))
        }

        if (st.supported && st.hasPermission) {
            val found = st.found.filter { showAll || it.likelyController }
            add(SettingItem.Header("Encontrados (${found.size})"))
            if (found.isEmpty()) add(SettingItem.Info(if (st.scanning) "Buscando…" else "Pulsa \"Buscar mandos\"", ""))
            found.forEach { d ->
                add(SettingItem.Action(d.name, d.address, Icons.Filled.Gamepad, detail = if (d.bonding) "Emparejando…" else "Emparejar") { bt.pair(d.address) })
            }

            val bonded = st.bonded.filter { showAll || it.likelyController }
            add(SettingItem.Header("Emparejados (${bonded.size})"))
            bonded.forEach { d ->
                val connected = st.controllers.any { it.name.equals(d.name, ignoreCase = true) }
                add(SettingItem.Action(d.name, d.address, Icons.Filled.BluetoothConnected, detail = if (connected) "Conectado" else "Conectar") {
                    if (!connected) bt.connect(d.address)
                })
                add(SettingItem.Action("Olvidar ${d.name}", icon = Icons.Filled.Delete) { bt.forget(d.address) })
            }
        }

        add(SettingItem.Header("Más"))
        add(SettingItem.Action("Ajustes de Bluetooth de Android", "Por si algún mando no se empareja desde aquí", Icons.Filled.Settings, onClick = openSettings))
        add(SettingItem.Action("Reasignar botones", icon = Icons.Filled.Gamepad) { nav.navigate(Routes.CONTROLLER) })
    }
    SettingsList("Mandos Bluetooth", items, onBack = { nav.popBackStack() })
}
