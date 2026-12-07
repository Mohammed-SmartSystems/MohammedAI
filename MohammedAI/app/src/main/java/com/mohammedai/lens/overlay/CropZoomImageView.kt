package com.mohammedai.lens.overlay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.appcompat.widget.AppCompatImageView
import kotlin.math.max
import kotlin.math.min

/**
 * Supports pinch-to-zoom and optional drag-to-select-region ("تحديد جزء") inside the Smart Lens overlay.
 */
class CropZoomImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : AppCompatImageView(context, attrs) {

    var isCropMode: Boolean = false
        set(value) {
            field = value
            if (!value) selectionRect.setEmpty()
            invalidate()
        }

    var onRegionSelected: ((Bitmap) -> Unit)? = null

    private var sourceBitmap: Bitmap? = null
    private var zoomScale = 1f
    private val selectionRect = RectF()
    private var startX = 0f
    private var startY = 0f

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#10B981")
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#3310B981")
        style = Paint.Style.FILL
    }

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                if (isCropMode) return false
                zoomScale = (zoomScale * detector.scaleFactor).coerceIn(1f, 3.5f)
                scaleX = zoomScale
                scaleY = zoomScale
                return true
            }
        }
    )

    fun setCapturedBitmap(bitmap: Bitmap) {
        sourceBitmap = bitmap
        zoomScale = 1f
        scaleX = 1f
        scaleY = 1f
        selectionRect.setEmpty()
        setImageBitmap(bitmap)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isCropMode) {
            scaleDetector.onTouchEvent(event)
            return true
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = event.x.coerceIn(0f, width.toFloat())
                startY = event.y.coerceIn(0f, height.toFloat())
                selectionRect.set(startX, startY, startX, startY)
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                val curX = event.x.coerceIn(0f, width.toFloat())
                val curY = event.y.coerceIn(0f, height.toFloat())
                selectionRect.set(
                    min(startX, curX),
                    min(startY, curY),
                    max(startX, curX),
                    max(startY, curY)
                )
                invalidate()
            }
            MotionEvent.ACTION_UP -> {
                if (selectionRect.width() > 30f && selectionRect.height() > 30f) {
                    cropSelectedRegion()?.let { cropped ->
                        isCropMode = false
                        onRegionSelected?.invoke(cropped)
                    }
                }
            }
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (isCropMode && !selectionRect.isEmpty) {
            canvas.drawRect(selectionRect, fillPaint)
            canvas.drawRect(selectionRect, borderPaint)
        }
    }

    private fun cropSelectedRegion(): Bitmap? {
        val bmp = sourceBitmap ?: return null
        if (width <= 0 || height <= 0) return null

        val scaleX = bmp.width.toFloat() / width.toFloat()
        val scaleY = bmp.height.toFloat() / height.toFloat()

        val left = (selectionRect.left * scaleX).toInt().coerceIn(0, bmp.width - 1)
        val top = (selectionRect.top * scaleY).toInt().coerceIn(0, bmp.height - 1)
        val cropW = (selectionRect.width() * scaleX).toInt().coerceIn(1, bmp.width - left)
        val cropH = (selectionRect.height() * scaleY).toInt().coerceIn(1, bmp.height - top)

        return Bitmap.createBitmap(bmp, left, top, cropW, cropH)
    }
}
