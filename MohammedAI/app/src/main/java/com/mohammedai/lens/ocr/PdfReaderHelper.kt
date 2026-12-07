package com.mohammedai.lens.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor

/**
 * Renders PDF pages into Bitmaps so the Smart Lens OCR & Vision engines can analyze PDF documents.
 */
class PdfReaderHelper {
    fun renderFirstPage(context: Context, pdfUri: Uri): Bitmap? {
        return try {
            val fd: ParcelFileDescriptor =
                context.contentResolver.openFileDescriptor(pdfUri, "r") ?: return null
            fd.use {
                PdfRenderer(it).use { renderer ->
                    if (renderer.pageCount == 0) return null
                    renderer.openPage(0).use { page ->
                        val bitmap = Bitmap.createBitmap(
                            page.width * 2,
                            page.height * 2,
                            Bitmap.Config.ARGB_8888
                        )
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        } catch (_: Exception) {
            null
        }
    }
}
