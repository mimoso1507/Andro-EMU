package com.androemu.launcher.launch

import com.androemu.launcher.data.retroarchAllowed
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.androemu.launcher.data.AppSettings
import com.androemu.launcher.data.BuiltInEmulators
import com.androemu.launcher.data.LibraryState
import com.androemu.launcher.data.RetroArchConfig
import com.androemu.launcher.model.EmulatorDef
import com.androemu.launcher.model.Game
import com.androemu.launcher.model.LaunchAction
import java.io.File

class GameLauncher(private val context: Context) {

    fun emulatorsFor(game: Game, lib: LibraryState, useRetroArch: Boolean = true): List<EmulatorDef> {
        val system = lib.system(game.systemId) ?: return emptyList()
        val ext = File(game.path).extension.lowercase()
        return BuiltInEmulators.forSystem(system, lib.customEmulators, useRetroArch)
            .filter { it.onlyExtensions.isEmpty() || ext in it.onlyExtensions }
    }

    fun isInstalled(emu: EmulatorDef, settings: AppSettings): Boolean {
        if (emu.spec.chooser) return true
        return resolvePackage(emu, settings) != null
    }

    private fun resolvePackage(emu: EmulatorDef, settings: AppSettings): String? {
        val main = emu.spec.packageName.replace("%RAPKG%", settings.retroarchPackage)
        val candidates = listOf(main) + emu.altPackages +
            if (emu.spec.packageName == "%RAPKG%") BuiltInEmulators.retroarchPackages else emptyList()
        return candidates.firstOrNull { pkg ->
            pkg.isNotBlank() && runCatching { context.packageManager.getPackageInfo(pkg, 0); true }.getOrDefault(false)
        }
    }

    /** Emulador que se usará: override del juego > elección del sistema > primer suelto instalado > RetroArch > primero de la lista. */
    fun chooseEmulator(game: Game, lib: LibraryState, settings: AppSettings): EmulatorDef? {
        val options = emulatorsFor(game, lib, settings.retroarchAllowed(game.systemId))
        if (options.isEmpty()) return null
        val wanted = game.emulatorOverride ?: settings.systemEmulator[game.systemId]
        wanted?.let { id -> options.firstOrNull { it.id == id }?.let { return it } }
        return options.firstOrNull { !it.spec.chooser && isInstalled(it, settings) } ?: options.first()
    }

    /** Devuelve null si se lanzó bien, o un mensaje de error para mostrar al usuario. */
    fun launch(game: Game, lib: LibraryState, settings: AppSettings, forced: EmulatorDef? = null, extraCfg: Map<String, String> = emptyMap()): String? {
        if (game.isAndroidApp) {
            val intent = context.packageManager.getLaunchIntentForPackage(game.packageName!!)
                ?: context.packageManager.getLeanbackLaunchIntentForPackage(game.packageName)
                ?: return "La app ${game.name} ya no está instalada"
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return start(intent, game.name)
        }
        if (game.offline || !File(game.path).exists()) return "${game.name} está en una unidad que no está conectada"
        val emu = forced ?: chooseEmulator(game, lib, settings) ?: return "No hay emuladores definidos para este sistema"
        val pkg = if (emu.spec.chooser) "" else resolvePackage(emu, settings)
            ?: return "${emu.name} no está instalado (${emu.spec.packageName.replace("%RAPKG%", settings.retroarchPackage)})"
        var cfgPath: String? = null
        if (emu.core != null && settings.raGenerateConfig) {
            val system = lib.system(game.systemId)
            if (system != null) {
                val r = runCatching { RetroArchConfig.write(settings, system, game, emu.core, pkg, extraCfg).absolutePath }
                cfgPath = r.getOrNull()
                if (r.isFailure && extraCfg.isNotEmpty()) return "No se pudo escribir la configuración de RetroArch: ${r.exceptionOrNull()?.message}"
            }
        }
        val intent = buildIntent(emu, pkg, game, settings, cfgPath)
        if (usesTree(emu) && treeUriFor(File(game.path), pkg) == null) {
            val folder = File(game.path).parentFile?.name ?: "de juegos"
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                android.widget.Toast.makeText(
                    context,
                    "Si ${emu.name} dice que el juego no existe: añada una vez la carpeta \"$folder\" del disco dentro de ${emu.name} (Lista de juegos › Añadir carpeta)",
                    android.widget.Toast.LENGTH_LONG,
                ).show()
            }
        }
        val err = start(intent, emu.name)
        // Si Android rechaza el enlace de almacenamiento (el emulador no tiene permiso sobre ese
        // documento), se reintenta con el enlace propio de Andro-EMU, que sí podemos compartir.
        if (err != null && err.startsWith("Android bloqueó") && settings.romUriViaSaf) {
            val retry = buildIntent(emu, pkg, game, settings.copy(romUriViaSaf = false), cfgPath)
            if (start(retry, emu.name) == null) return null
        }
        return err
    }

    private fun start(intent: Intent, what: String): String? = try {
        context.startActivity(intent)
        null
    } catch (e: ActivityNotFoundException) {
        "No se pudo abrir $what: actividad no encontrada"
    } catch (e: SecurityException) {
        "Android bloqueó el lanzamiento de $what: ${e.message}"
    } catch (e: Exception) {
        "Error al lanzar $what: ${e.message}"
    }

    fun buildIntent(emu: EmulatorDef, pkg: String, game: Game, settings: AppSettings, configFile: String? = null): Intent {
        val spec = emu.spec
        val file = File(game.path)
        val providerUri: Uri? = runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        }.getOrNull()
        val romSaf = (if (settings.romUriViaSaf) safUriFor(file) else null) ?: providerUri?.toString() ?: safUriFor(file) ?: safUri(file.absolutePath)
        val vars = mapOf(
            "%ROM%" to file.absolutePath,
            "%ROMURI%" to (providerUri?.toString() ?: Uri.fromFile(file).toString()),
            "%ROMSAF%" to romSaf,
            "%ROMTREE%" to ((if (usesTree(emu)) treeUriFor(file, pkg) else null) ?: romSaf),
            "%ROMFILE%" to Uri.fromFile(file).toString(),
            "%BASENAME%" to file.nameWithoutExtension,
            "%FILENAME%" to file.name,
            "%ROMDIR%" to (file.parent ?: ""),
            "%CORE%" to (emu.core ?: ""),
            "%RAPKG%" to pkg.ifEmpty { settings.retroarchPackage },
        )
        fun expand(t: String) = vars.entries.fold(t) { acc, (k, v) -> acc.replace(k, v) }

        val intent = Intent(spec.action.intentAction)
        spec.categories.forEach { intent.addCategory(it) }
        if (!spec.chooser) {
            if (spec.activity != null) intent.component = ComponentName(pkg, expand(spec.activity))
            else intent.setPackage(pkg)
        }
        spec.data?.let { d ->
            val uri = Uri.parse(expand(d))
            val mime = spec.mimeType ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase())
            if (mime != null && spec.action == LaunchAction.VIEW) intent.setDataAndType(uri, mime) else intent.data = uri
        }
        spec.extras.forEach { (k, v) -> intent.putExtra(k, if (k == "CONFIGFILE" && configFile != null) configFile else expand(v)) }
        spec.boolExtras.forEach { (k, v) -> intent.putExtra(k, v) }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (spec.clearTask) intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
        // Solo se pueden ceder permisos sobre URIs propias (FileProvider). Ceder permisos sobre un
        // documento de com.android.externalstorage.documents lanza SecurityException.
        val dataIsForeign = intent.data?.let { it.scheme == "content" && it.authority != "${context.packageName}.files" } == true
        if (spec.grantUri && !dataIsForeign) {
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            if (providerUri != null && !spec.chooser) {
                runCatching { context.grantUriPermission(pkg, providerUri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            }
        }
        return if (spec.chooser) Intent.createChooser(intent, "Abrir ${game.name} con…").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) else intent
    }

    private fun usesTree(emu: EmulatorDef) =
        emu.spec.extras.values.any { "%ROMTREE%" in it } || emu.spec.data?.contains("%ROMTREE%") == true

    /**
     * Enlace del juego "dentro de la carpeta" que el emulador ya tiene permitida (la que se añadió en
     * su propia lista de juegos), igual que el que usa el emulador al abrir el juego desde su lista:
     * content://com.android.externalstorage.documents/tree/<carpeta>/document/<juego>.
     * NetherSX2 abre bien los juegos desde su propia lista, pero con el enlace de Andro-EMU dice
     * "does not exist". Se busca, subiendo desde la carpeta del juego hasta la raíz del disco, una
     * carpeta sobre la que Android diga que el emulador tiene permiso. null si no hay ninguna.
     */
    private fun treeUriFor(file: File, pkg: String): String? = runCatching {
        val uid = context.packageManager.getApplicationInfo(pkg, 0).uid
        val auth = "com.android.externalstorage.documents"
        val path = file.absolutePath
        // (identificador del volumen, raíz del volumen en el sistema de archivos)
        val roots = buildList {
            runCatching {
                val sm = context.getSystemService(android.os.storage.StorageManager::class.java)
                val vol = sm?.getStorageVolume(file)
                if (vol != null) {
                    val dir = if (android.os.Build.VERSION.SDK_INT >= 30) vol.directory?.absolutePath else null
                    val id = if (vol.isPrimary) "primary" else vol.uuid
                    if (id != null && dir != null) add(id to dir)
                }
            }
            when {
                path.startsWith("/storage/emulated/0/") -> add("primary" to "/storage/emulated/0")
                path.startsWith("/sdcard/") -> add("primary" to "/sdcard")
                path.startsWith("/storage/") -> {
                    val id = path.removePrefix("/storage/").substringBefore('/')
                    add(id to "/storage/$id")
                    add(id.uppercase() to "/storage/$id")
                }
                path.startsWith("/mnt/media_rw/") -> {
                    val id = path.removePrefix("/mnt/media_rw/").substringBefore('/')
                    add(id to "/mnt/media_rw/$id")
                }
            }
        }.distinct()
        for ((id, root) in roots) {
            if (!path.startsWith("$root/")) continue
            val rel = path.removePrefix("$root/")
            val docId = "$id:$rel"
            var dir = rel.substringBeforeLast('/', "")
            while (true) {
                val tree = android.provider.DocumentsContract.buildTreeDocumentUri(auth, "$id:$dir")
                val granted = context.checkUriPermission(tree, -1, uid, Intent.FLAG_GRANT_READ_URI_PERMISSION) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED
                if (granted) return@runCatching android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, docId).toString()
                if (dir.isEmpty()) break
                dir = dir.substringBeforeLast('/', "")
            }
        }
        null
    }.getOrNull()

    /**
     * URI de documento SAF con el identificador real de la unidad según Android (StorageVolume.uuid).
     * Devuelve null si Android no anuncia la unidad (algunas cajas montan discos USB/SATA en
     * /storage/<id> sin registrarlos): en ese caso el proveedor de documentos no la conoce y se usa
     * el FileProvider de Andro-EMU, que sí puede leerla.
     */
    private fun safUriFor(file: File): String? = runCatching {
        val sm = context.getSystemService(android.os.storage.StorageManager::class.java) ?: return null
        val vol = sm.getStorageVolume(file) ?: return null
        val id = if (vol.isPrimary) "primary" else vol.uuid ?: return null
        val root = if (android.os.Build.VERSION.SDK_INT >= 30) vol.directory?.absolutePath else null
        val rel = when {
            root != null && file.absolutePath.startsWith("$root/") -> file.absolutePath.removePrefix("$root/")
            vol.isPrimary -> return safUri(file.absolutePath).takeIf { it.startsWith("content://") }
            file.absolutePath.startsWith("/storage/$id/") -> file.absolutePath.removePrefix("/storage/$id/")
            else -> return null
        }
        "content://com.android.externalstorage.documents/document/" + Uri.encode("$id:$rel")
    }.getOrNull()

    companion object {
        /** /storage/emulated/0/ROMs/x.iso -> content://com.android.externalstorage.documents/document/primary%3AROMs%2Fx.iso */
        fun safUri(path: String): String {
            val (volume, rel) = when {
                path.startsWith("/storage/emulated/0/") -> "primary" to path.removePrefix("/storage/emulated/0/")
                path.startsWith("/sdcard/") -> "primary" to path.removePrefix("/sdcard/")
                path.startsWith("/storage/") -> {
                    val rest = path.removePrefix("/storage/")
                    rest.substringBefore('/') to rest.substringAfter('/', "")
                }
                else -> return Uri.fromFile(File(path)).toString()
            }
            return "content://com.android.externalstorage.documents/document/" + Uri.encode("$volume:$rel")
        }
    }
}
