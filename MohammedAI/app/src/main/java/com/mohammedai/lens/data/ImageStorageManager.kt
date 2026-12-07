package com.mohammedai.lens.data

import android.content.Context
import android.graphics.Bitmap
import java.io.File
import java.io.FileOutputStream

class ImageStorageManager(private val context: Context) {

    fun saveCapture(bitmap: Bitmap): String {
        val dir = File(context.filesDir, "captures").apply { mkdirs() }
        val file = File(dir, "lens_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 92, out)
        }
        return file.absolutePath
    }

    fun deleteCapture(path: String) {
        if (path.isBlank()) return
        runCatching { File(path).delete() }
    }
}
