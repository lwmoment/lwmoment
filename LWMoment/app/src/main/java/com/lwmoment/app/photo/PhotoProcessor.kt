package com.lwmoment.app.photo

import android.content.Context
import android.graphics.*
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Handles all photo processing:
 * - Apply filters (color matrix)
 * - Compose 3 photos vertically
 * - Apply frame overlay
 * - Add LW Moment watermark
 * - Save final image
 */
object PhotoProcessor {

    private const val TAG = "PhotoProcessor"

    // Final output size: portrait strip
    private const val STRIP_WIDTH = 1080
    private const val PHOTO_HEIGHT = 720  // each photo height
    private const val GAP = 20
    private const val PADDING = 40
    private const val WATERMARK_HEIGHT = 80

    suspend fun composeFinalImage(
        context: Context,
        photos: List<Bitmap>,
        filter: PhotoFilter?,
        frame: PhotoFrame?,
        outputPath: String
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val totalHeight = PADDING +
                    (PHOTO_HEIGHT * 3) +
                    (GAP * 2) +
                    WATERMARK_HEIGHT +
                    PADDING

            val finalBitmap = Bitmap.createBitmap(STRIP_WIDTH, totalHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(finalBitmap)

            // Background gradient
            val bgPaint = Paint()
            val bgGradient = LinearGradient(
                0f, 0f, STRIP_WIDTH.toFloat(), totalHeight.toFloat(),
                intArrayOf(
                    Color.parseColor("#DCE8FF"),
                    Color.parseColor("#E8D8FF"),
                    Color.parseColor("#D0E4FF")
                ),
                null,
                Shader.TileMode.CLAMP
            )
            bgPaint.shader = bgGradient
            canvas.drawRect(0f, 0f, STRIP_WIDTH.toFloat(), totalHeight.toFloat(), bgPaint)

            // Draw each photo
            photos.forEachIndexed { index, photo ->
                val filteredPhoto = applyFilter(photo, filter)
                val scaledPhoto = scaleBitmap(filteredPhoto, STRIP_WIDTH - (PADDING * 2), PHOTO_HEIGHT)

                val left = PADDING.toFloat()
                val top = (PADDING + index * (PHOTO_HEIGHT + GAP)).toFloat()

                // Photo shadow
                val shadowPaint = Paint().apply {
                    color = Color.parseColor("#30000000")
                    maskFilter = BlurMaskFilter(12f, BlurMaskFilter.Blur.NORMAL)
                }
                canvas.drawRoundRect(
                    left + 4, top + 4,
                    left + scaledPhoto.width + 4,
                    top + scaledPhoto.height + 4,
                    16f, 16f, shadowPaint
                )

                // Photo with rounded corners
                val photoRect = RectF(left, top, left + scaledPhoto.width, top + scaledPhoto.height)
                val photoPath = Path().apply { addRoundRect(photoRect, 16f, 16f, Path.Direction.CW) }
                canvas.save()
                canvas.clipPath(photoPath)
                canvas.drawBitmap(scaledPhoto, left, top, null)
                canvas.restore()

                if (!filteredPhoto.isRecycled) filteredPhoto.recycle()
                if (!scaledPhoto.isRecycled) scaledPhoto.recycle()
            }

            // Apply frame overlay
            frame?.let { applyFrame(context, canvas, it, STRIP_WIDTH, totalHeight) }

            // Watermark
            drawWatermark(canvas, STRIP_WIDTH, totalHeight)

            // Save
            val file = File(outputPath)
            file.parentFile?.mkdirs()
            FileOutputStream(file).use { fos ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 95, fos)
            }
            finalBitmap.recycle()
            Log.d(TAG, "Final image saved: $outputPath")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error composing image", e)
            false
        }
    }

    fun applyFilter(src: Bitmap, filter: PhotoFilter?): Bitmap {
        if (filter == null || filter.type == PhotoFilter.FilterType.NONE) return src.copy(src.config, true)
        val result = Bitmap.createBitmap(src.width, src.height, src.config)
        val canvas = Canvas(result)
        val paint = Paint().apply {
            colorFilter = ColorMatrixColorFilter(filter.getColorMatrix())
        }
        canvas.drawBitmap(src, 0f, 0f, paint)
        return result
    }

    private fun applyFrame(context: Context, canvas: Canvas, frame: PhotoFrame, w: Int, h: Int) {
        try {
            val frameBitmap = if (frame.isBuiltIn && frame.builtInRes != 0) {
                BitmapFactory.decodeResource(context.resources, frame.builtInRes)
            } else if (frame.framePath.isNotEmpty()) {
                BitmapFactory.decodeFile(frame.framePath)
            } else null

            frameBitmap?.let {
                val scaled = Bitmap.createScaledBitmap(it, w, h, true)
                canvas.drawBitmap(scaled, 0f, 0f, null)
                scaled.recycle()
                it.recycle()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Frame apply failed", e)
        }
    }

    private fun drawWatermark(canvas: Canvas, w: Int, h: Int) {
        // LW Moment branding at bottom
        val y = (h - PADDING - 10).toFloat()

        // Brand name
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8B5CF6")
            textSize = 38f
            typeface = Typeface.create("serif", Typeface.BOLD_ITALIC)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("✦ LW Moment ✦", w / 2f, y, textPaint)

        // Divider line
        val linePaint = Paint().apply {
            color = Color.parseColor("#40B98DF5")
            strokeWidth = 1.5f
        }
        val lineY = y - 52f
        canvas.drawLine(PADDING.toFloat(), lineY, (w - PADDING).toFloat(), lineY, linePaint)
    }

    private fun scaleBitmap(src: Bitmap, targetW: Int, targetH: Int): Bitmap {
        val srcRatio = src.width.toFloat() / src.height
        val targetRatio = targetW.toFloat() / targetH

        val (cropW, cropH) = if (srcRatio > targetRatio) {
            Pair((src.height * targetRatio).toInt(), src.height)
        } else {
            Pair(src.width, (src.width / targetRatio).toInt())
        }

        val x = (src.width - cropW) / 2
        val y = (src.height - cropH) / 2

        val cropped = Bitmap.createBitmap(src, x, y, cropW, cropH)
        val scaled = Bitmap.createScaledBitmap(cropped, targetW, targetH, true)
        if (cropped != src) cropped.recycle()
        return scaled
    }

    fun byteArrayToBitmap(data: ByteArray): Bitmap? {
        return try {
            BitmapFactory.decodeByteArray(data, 0, data.size)
        } catch (e: Exception) {
            null
        }
    }
}
