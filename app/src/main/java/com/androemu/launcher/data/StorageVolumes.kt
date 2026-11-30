package com.androemu.launcher.data

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import java.io.File

/** Una unidad montada: almacenamiento interno, tarjeta SD, pendrive o disco USB/SATA. */
data class Volume(val path: String, val label: String, val removable: Boolean, val primary: Boolean)

object StorageVolumes {

    /** Unidades montadas en este momento. */
    fun mounted(context: Context): List<Volume> {
        val out = LinkedHashMap<String, Volume>()
        val sm = context.getSystemService(StorageManager::class.java)
        runCatching {
            sm?.storageVolumes?.forEach { v ->
                if (v.state != Environment.MEDIA_MOUNTED && v.state != Environment.MEDIA_MOUNTED_READ_ONLY) return@forEach
                val dir = volumeDir(v) ?: return@forEach
                out[dir.absolutePath] = Volume(
                    path = dir.absolutePath,
                    label = runCatching { v.getDescription(context) }.getOrNull() ?: dir.name,
                    removable = v.isRemovable,
                    primary = v.isPrimary,
                )
            }
        }
        // Respaldo: algunas cajas Android TV montan discos USB/SATA en /storage/<UUID>
        // sin anunciarlos bien en StorageManager.
        listOf(File("/storage")).forEach { base ->
            base.listFiles()?.forEach { d ->
                if (d.isDirectory && d.canRead() && d.name != "emulated" && d.name != "self" && d.absolutePath !in out) {
                    out[d.absolutePath] = Volume(d.absolutePath, d.name, removable = true, primary = false)
                }
            }
        }
        if (out.values.none { it.primary }) {
            @Suppress("DEPRECATION")
            val p = Environment.getExternalStorageDirectory().absolutePath
            out[p] = Volume(p, "Almacenamiento interno", removable = false, primary = true)
        }
        return out.values.toList()
    }

    private fun volumeDir(v: android.os.storage.StorageVolume): File? {
        if (Build.VERSION.SDK_INT >= 30) return v.directory
        return runCatching { v.javaClass.getMethod("getPathFile").invoke(v) as? File }.getOrNull()
            ?: runCatching { (v.javaClass.getMethod("getPath").invoke(v) as? String)?.let(::File) }.getOrNull()
    }

    /**
     * Carpetas donde buscar ROMs en las unidades externas: `<unidad>/ROMs` (o el nombre configurado)
     * y, si se permite, la raíz de la unidad cuando contiene directamente carpetas de sistemas.
     */
    fun externalRomRoots(context: Context, s: AppSettings): List<String> {
        if (!s.autoDetectExternal) return emptyList()
        return mounted(context).filter { !it.primary || s.scanInternalAuto }.flatMap { v ->
            val base = File(v.path)
            val named = s.externalRomFolderNames.map { File(base, it) }.filter { it.isDirectory }
            val list = named.map { it.absolutePath }.toMutableList()
            if (s.scanExternalRoot && !v.primary) list += base.absolutePath
            list
        }.distinct()
    }

    /** True si la ruta está en una unidad que ahora mismo no está montada. */
    fun isOnMissingVolume(path: String, mountedVolumes: List<Volume>): Boolean {
        if (mountedVolumes.any { path.startsWith(it.path + "/") }) return false
        // Volúmenes típicos /storage/<UUID>/…
        val parts = path.split('/').filter { it.isNotEmpty() }
        return parts.size >= 2 && (parts[0] == "storage" || parts[0] == "mnt") && !File("/" + parts.take(2).joinToString("/")).exists()
    }
}
