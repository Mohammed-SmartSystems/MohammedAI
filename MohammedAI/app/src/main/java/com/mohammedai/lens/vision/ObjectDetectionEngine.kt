package com.mohammedai.lens.vision

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import kotlinx.coroutines.tasks.await

data class LocalVisionResult(
    val labels: List<String>,
    val objectCount: Int
)

/**
 * On-device ML Kit Image Labeling + Object Detection for fast offline scene/object recognition.
 */
class ObjectDetectionEngine {
    private val labeler by lazy {
        ImageLabeling.getClient(
            ImageLabelerOptions.Builder()
                .setConfidenceThreshold(0.60f)
                .build()
        )
    }

    private val detector by lazy {
        ObjectDetection.getClient(
            ObjectDetectorOptions.Builder()
                .setDetectorMode(ObjectDetectorOptions.SINGLE_IMAGE_MODE)
                .enableMultipleObjects()
                .enableClassification()
                .build()
        )
    }

    suspend fun analyze(bitmap: Bitmap): LocalVisionResult {
        return try {
            val image = InputImage.fromBitmap(bitmap, 0)
            val labels = labeler.process(image).await()
                .sortedByDescending { it.confidence }
                .map { it.text }
                .distinct()
                .take(6)

            val objects = detector.process(image).await()
            LocalVisionResult(
                labels = labels,
                objectCount = objects.size
            )
        } catch (_: Exception) {
            LocalVisionResult(emptyList(), 0)
        }
    }
}
