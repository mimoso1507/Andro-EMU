package com.androemu.launcher.input

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.input.InputManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class BtDevice(
    val address: String,
    val name: String,
    val bonded: Boolean,
    val bonding: Boolean,
    val likelyController: Boolean,
)

data class ConnectedController(val id: Int, val name: String, val descriptor: String, val external: Boolean)

data class BtState(
    val supported: Boolean = true,
    val enabled: Boolean = false,
    val hasPermission: Boolean = false,
    val scanning: Boolean = false,
    val found: List<BtDevice> = emptyList(),
    val bonded: List<BtDevice> = emptyList(),
    val controllers: List<ConnectedController> = emptyList(),
    val message: String = "",
)

/**
 * Búsqueda y emparejamiento de mandos Bluetooth sin salir del front end,
 * más la lista de mandos conectados (cualquier InputDevice tipo gamepad/joystick).
 */
@SuppressLint("MissingPermission")
class BluetoothControllers(private val context: Context) {
    private val manager = context.getSystemService(BluetoothManager::class.java)
    private val adapter: BluetoothAdapter? = manager?.adapter
    private val inputManager = context.getSystemService(InputManager::class.java)
    private val _state = MutableStateFlow(BtState(supported = adapter != null))
    val state: StateFlow<BtState> = _state.asStateFlow()
    private val found = LinkedHashMap<String, BluetoothDevice>()
    private var registered = false
    private var hidProxy: BluetoothProfile? = null

    fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)

    fun hasPermissions(): Boolean = requiredPermissions().all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
            when (intent.action) {
                BluetoothDevice.ACTION_FOUND -> {
                    val d = deviceExtra(intent) ?: return
                    found[d.address] = d
                    refresh()
                }
                BluetoothAdapter.ACTION_DISCOVERY_STARTED -> _state.update { it.copy(scanning = true) }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> { _state.update { it.copy(scanning = false) }; refresh() }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    val d = deviceExtra(intent)
                    val st = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.BOND_NONE)
                    if (d != null && st == BluetoothDevice.BOND_BONDED) {
                        _state.update { it.copy(message = "Emparejado: ${safeName(d)}") }
                        connect(d.address)
                    }
                    refresh()
                }
                BluetoothAdapter.ACTION_STATE_CHANGED -> refresh()
            }
        }
    }

    private val inputListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = refresh()
        override fun onInputDeviceRemoved(deviceId: Int) = refresh()
        override fun onInputDeviceChanged(deviceId: Int) = refresh()
    }

    @Suppress("DEPRECATION")
    private fun deviceExtra(intent: Intent): BluetoothDevice? =
        if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        else intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)

    /** Llamar al abrir la pantalla. */
    fun start() {
        if (!registered) {
            val f = IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_FOUND)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
                addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
                addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            }
            ContextCompat.registerReceiver(context, receiver, f, ContextCompat.RECEIVER_EXPORTED)
            inputManager?.registerInputDeviceListener(inputListener, Handler(Looper.getMainLooper()))
            registered = true
        }
        if (hidProxy == null && adapter != null && hasPermissions()) {
            runCatching {
                // 4 = BluetoothProfile.HID_HOST (constante oculta); permite reconectar mandos ya emparejados.
                adapter?.getProfileProxy(context, object : BluetoothProfile.ServiceListener {
                    override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) { hidProxy = proxy; refresh() }
                    override fun onServiceDisconnected(profile: Int) { hidProxy = null }
                }, 4)
            }
        }
        refresh()
    }

    /** Llamar al salir de la pantalla. */
    fun stop() {
        stopScan()
        if (registered) {
            runCatching { context.unregisterReceiver(receiver) }
            inputManager?.unregisterInputDeviceListener(inputListener)
            registered = false
        }
    }

    fun startScan() {
        val a = adapter ?: return
        if (!hasPermissions()) { _state.update { it.copy(message = "Falta el permiso de Bluetooth") }; return }
        if (!a.isEnabled) { _state.update { it.copy(message = "Activa el Bluetooth primero") }; return }
        found.clear()
        runCatching {
            if (a.isDiscovering) a.cancelDiscovery()
            val ok = a.startDiscovery()
            _state.update {
                it.copy(scanning = ok, message = if (ok) "Pon el mando en modo emparejamiento (p. ej. mantén Share + PS, Xbox + botón de sincronizar, o el botón de sync)." else "No se pudo iniciar la búsqueda")
            }
        }.onFailure { e -> _state.update { it.copy(message = "Error: ${e.message}") } }
        refresh()
    }

    fun stopScan() {
        runCatching { if (hasPermissions()) adapter?.cancelDiscovery() }
        _state.update { it.copy(scanning = false) }
    }

    fun pair(address: String) {
        val d = found[address] ?: runCatching { adapter?.getRemoteDevice(address) }.getOrNull() ?: return
        runCatching { adapter?.cancelDiscovery() }
        val ok = runCatching { d.createBond() }.getOrDefault(false)
        _state.update { it.copy(message = if (ok) "Emparejando con ${safeName(d)}…" else "No se pudo emparejar con ${safeName(d)}") }
        refresh()
    }

    /** Reconecta un mando ya emparejado (API oculta; si falla, usar los ajustes de Android). */
    fun connect(address: String): Boolean {
        val d = runCatching { adapter?.getRemoteDevice(address) }.getOrNull() ?: return false
        val proxy = hidProxy ?: return false
        val ok = runCatching { proxy.javaClass.getMethod("connect", BluetoothDevice::class.java).invoke(proxy, d) as? Boolean ?: false }
            .getOrDefault(false)
        if (!ok) _state.update { it.copy(message = "Android no permitió conectar ${safeName(d)} desde aquí. Enciende el mando o conéctalo desde los ajustes de Bluetooth.") }
        return ok
    }

    fun forget(address: String) {
        val d = runCatching { adapter?.getRemoteDevice(address) }.getOrNull() ?: return
        val ok = runCatching { d.javaClass.getMethod("removeBond").invoke(d) as? Boolean ?: false }.getOrDefault(false)
        _state.update { it.copy(message = if (ok) "Olvidado: ${safeName(d)}" else "No se pudo olvidar ${safeName(d)}; hazlo desde los ajustes de Android.") }
        refresh()
    }

    private fun safeName(d: BluetoothDevice): String = runCatching { d.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: d.address

    private fun isLikelyController(d: BluetoothDevice): Boolean {
        val cls = runCatching { d.bluetoothClass }.getOrNull()
        if (cls?.majorDeviceClass == BluetoothClass.Device.Major.PERIPHERAL) {
            // Subclase de periférico: 0x08 joystick, 0x04 gamepad (bits 2-5 de la clase menor)
            val minor = cls.deviceClass and 0x3C
            if (minor == 0x04 || minor == 0x08) return true
        }
        val n = safeName(d).lowercase()
        return listOf("controller", "gamepad", "joystick", "xbox", "dualsense", "dualshock", "wireless controller", "8bitdo",
            "pro controller", "joy-con", "stadia", "gamesir", "ipega", "moga", "shield", "razer", "flydigi", "backbone").any { it in n }
    }

    private fun toDevice(d: BluetoothDevice): BtDevice {
        val bond = runCatching { d.bondState }.getOrDefault(BluetoothDevice.BOND_NONE)
        return BtDevice(d.address, safeName(d), bond == BluetoothDevice.BOND_BONDED, bond == BluetoothDevice.BOND_BONDING, isLikelyController(d))
    }

    fun refresh() {
        val perm = hasPermissions()
        val bonded = if (perm) runCatching { adapter?.bondedDevices?.map(::toDevice) }.getOrNull().orEmpty() else emptyList()
        val bondedAddr = bonded.map { it.address }.toSet()
        _state.update {
            it.copy(
                supported = adapter != null,
                enabled = runCatching { adapter?.isEnabled == true }.getOrDefault(false),
                hasPermission = perm,
                found = found.values.map(::toDevice).filter { d -> d.address !in bondedAddr || d.bonding },
                bonded = bonded.sortedByDescending { d -> d.likelyController },
                controllers = connectedControllers(),
            )
        }
    }

    companion object {
        fun connectedControllers(): List<ConnectedController> = InputDevice.getDeviceIds().toList().mapNotNull { id ->
            val dev = InputDevice.getDevice(id) ?: return@mapNotNull null
            val s = dev.sources
            val isPad = (s and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (s and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            if (!isPad || dev.isVirtual) null
            else ConnectedController(id, dev.name, dev.descriptor, if (Build.VERSION.SDK_INT >= 29) dev.isExternal else true)
        }.distinctBy { it.descriptor }
    }
}
