package com.androemu.launcher.data

import android.os.Environment
import java.io.File

/**
 * Aplica los ajustes recomendados para la X5 Pro al ppsspp.ini de PPSSPP. PPSSPP guarda su
 * configuración en almacenamiento compartido (PSP/SYSTEM), así que Andro-EMU puede escribirla
 * directamente. Se mezclan las claves (el resto del archivo se conserva) y se guarda una copia
 * del original como ppsspp.ini.bak la primera vez.
 */
object PpssppConfig {
    /** Igual que config-pack/ppsspp/ppsspp.ini. */
    val recommended: Map<String, Map<String, String>> = linkedMapOf(
        "Graphics" to linkedMapOf(
            "GraphicsBackend" to "3 (VULKAN)", "InternalResolution" to "3", "FrameSkip" to "0",
            "AutoFrameSkip" to "False", "TextureScalingLevel" to "1", "TextureFiltering" to "1",
            "VSyncInterval" to "True", "HardwareTransform" to "True", "SoftwareSkinning" to "True",
            "TextureBackoffCache" to "False",
        ),
        "General" to linkedMapOf("NumWorkerThreads" to "4", "FirstRun" to "False"),
        "Control" to linkedMapOf("ShowTouchControls" to "False"),
        "SystemParam" to linkedMapOf("Language" to "3"),
    )

    /** Carpetas PSP/SYSTEM posibles, en orden de preferencia. */
    fun candidates(): List<File> {
        @Suppress("DEPRECATION")
        val root = Environment.getExternalStorageDirectory()
        return listOf(File(root, "PSP/SYSTEM"), File(root, "Android/data/org.ppsspp.ppsspp/files/PSP/SYSTEM"))
    }

    /** Devuelve la ruta escrita o lanza una excepción con un mensaje para el usuario. */
    fun apply(): File {
        val dir = candidates().firstOrNull { it.isDirectory && it.canWrite() }
            ?: candidates().first().takeIf { it.parentFile?.isDirectory == true && (it.isDirectory || it.mkdirs()) }
            ?: error("No encontré la carpeta PSP de PPSSPP. Abre PPSSPP una vez y elige la carpeta PSP del almacenamiento interno.")
        val ini = File(dir, "ppsspp.ini")
        if (ini.isFile) File(dir, "ppsspp.ini.bak").takeIf { !it.exists() }?.let { ini.copyTo(it) }
        ini.writeText(merge(if (ini.isFile) ini.readText() else "", recommended))
        return ini
    }

    /** Mezcla [values] en un texto INI: reemplaza claves existentes y añade las que falten. */
    fun merge(text: String, values: Map<String, Map<String, String>>): String {
        val lines = text.lines().filter { it.isNotEmpty() || text.isNotEmpty() }.toMutableList()
        values.forEach { (section, kv) ->
            var start = lines.indexOfFirst { it.trim().equals("[$section]", ignoreCase = true) }
            if (start < 0) {
                if (lines.isNotEmpty() && lines.last().isNotBlank()) lines += ""
                lines += "[$section]"
                start = lines.size - 1
            }
            kv.forEach { (k, v) ->
                var end = start + 1
                while (end < lines.size && !lines[end].trim().startsWith("[")) end++
                val i = (start + 1 until end).firstOrNull { lines[it].substringBefore('=').trim().equals(k, ignoreCase = true) }
                if (i != null) lines[i] = "$k = $v" else lines.add(end, "$k = $v")
            }
        }
        return lines.joinToString("\n").trimEnd() + "\n"
    }
}
