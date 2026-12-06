package com.androemu.launcher.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.widget.Toast
import java.io.File

/**
 * Abre una carpeta en el navegador de archivos de Android (el de "Archivos"/DocumentsUI), para
 * ver dónde está y pegar ahí cosas (por ejemplo los DAT). Si la caja no tiene uno que acepte
 * abrir carpetas, muestra la ruta y la copia al portapapeles.
 */
object FolderOpener {
    private const val EXT_AUTHORITY = "com.android.externalstorage.documents"

    fun open(context: Context, dir: File) {
        runCatching { dir.mkdirs() }
        val doc = documentUri(context, dir)
        val tries = buildList {
            if (doc != null) {
                for (pkg in listOf("com.google.android.documentsui", "com.android.documentsui")) {
                    add(Intent(Intent.ACTION_VIEW).setDataAndType(doc, DocumentsContract.Document.MIME_TYPE_DIR).setPackage(pkg))
                }
                add(Intent(Intent.ACTION_VIEW).setDataAndType(doc, DocumentsContract.Document.MIME_TYPE_DIR))
                add(Intent(Intent.ACTION_VIEW, doc))
                // Último intento: el selector de carpetas del sistema, abierto justo en esa carpeta.
                add(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).putExtra(DocumentsContract.EXTRA_INITIAL_URI, doc))
            }
        }
        for (i in tries) {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (runCatching { context.startActivity(i) }.isSuccess) {
                Toast.makeText(context, "Carpeta: ${dir.absolutePath}", Toast.LENGTH_LONG).show()
                return
            }
        }
        runCatching {
            context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Carpeta", dir.absolutePath))
        }
        Toast.makeText(context, "No hay navegador de archivos que abra carpetas. La ruta es ${dir.absolutePath} (copiada).", Toast.LENGTH_LONG).show()
    }

    /** content://…externalstorage…/document/primary:Andro-EMU/dats (o <volumen>:… en un disco USB). */
    fun documentUri(context: Context, dir: File): Uri? = runCatching {
        val sm = context.getSystemService(StorageManager::class.java)
        val vol = sm.getStorageVolume(dir) ?: return null
        val root: File = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && vol.directory != null -> vol.directory!!
            vol.isPrimary -> Environment.getExternalStorageDirectory()
            else -> File("/storage/${vol.uuid ?: return null}")
        }
        val id = if (vol.isPrimary) "primary" else vol.uuid ?: return null
        val rel = dir.absolutePath.removePrefix(root.absolutePath).trim('/')
        DocumentsContract.buildDocumentUri(EXT_AUTHORITY, "$id:$rel")
    }.getOrNull()
}
