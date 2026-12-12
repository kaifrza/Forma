package com.formastudio.poster.engine

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.formastudio.poster.model.ExportFormat
import com.formastudio.poster.model.ExportOptions
import com.formastudio.poster.model.PosterDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ExportResult(
    val success: Boolean,
    val message: String,
    val fileName: String = ""
)

object PosterExporter {

    private fun renderExportBitmap(
        context: Context,
        doc: PosterDocument,
        options: ExportOptions
    ): Bitmap {
        val contentW = options.resolvedWidth(doc)
        val contentH = options.resolvedHeight(doc)

        // Guard against extreme bitmap allocations on low-RAM devices (max ~36 MP)
        val totalPixels = contentW.toLong() * contentH.toLong()
        if (totalPixels > 36_000_000L) {
            error("Requested resolution ($contentW × $contentH px) exceeds 36 MP memory limit. Please lower width or height.")
        }

        val scaleX = contentW.toFloat() / doc.width.toFloat().coerceAtLeast(1f)
        val scaleY = contentH.toFloat() / doc.height.toFloat().coerceAtLeast(1f)
        val marginScale = maxOf(scaleX, scaleY)
        val margin = if (options.includeCropMarks) (48f * marginScale).toInt().coerceIn(24, 220) else 0

        val outBmp = Bitmap.createBitmap(
            contentW + margin * 2,
            contentH + margin * 2,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(outBmp)
        if (options.includeCropMarks) {
            canvas.drawColor(Color.WHITE)
        }

        canvas.save()
        canvas.translate(margin.toFloat(), margin.toFloat())
        canvas.scale(scaleX, scaleY)
        PosterRenderer.drawDocument(
            context = context,
            canvas = canvas,
            doc = doc,
            forExport = true,
            maxExportDim = maxOf(contentW, contentH).coerceIn(1280, 4096)
        )
        canvas.restore()

        if (options.includeCropMarks) {
            PosterRenderer.drawPrintCropMarks(
                canvas = canvas,
                contentWidth = contentW.toFloat(),
                contentHeight = contentH.toFloat(),
                margin = margin.toFloat()
            )
        }
        return outBmp
    }

    private fun compressFormat(format: ExportFormat): Bitmap.CompressFormat = when (format) {
        ExportFormat.PNG -> Bitmap.CompressFormat.PNG
        ExportFormat.JPEG -> Bitmap.CompressFormat.JPEG
        ExportFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
    }

    private fun buildFileName(doc: PosterDocument, options: ExportOptions): String {
        val slug = doc.title.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifBlank { "forma-poster" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val sizeTag = "${options.resolvedWidth(doc)}x${options.resolvedHeight(doc)}"
        return "${slug}_${sizeTag}_${stamp}.${options.format.ext}"
    }

    suspend fun saveToGallery(
        context: Context,
        doc: PosterDocument,
        options: ExportOptions
    ): ExportResult = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = renderExportBitmap(context, doc, options)
            val fileName = buildFileName(doc, options)
            val format = compressFormat(options.format)
            val quality = if (options.format == ExportFormat.PNG) 100 else options.quality.coerceIn(60, 100)

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, options.format.mimeType)
                        put(
                            MediaStore.Images.Media.RELATIVE_PATH,
                            "${Environment.DIRECTORY_PICTURES}/FormaStudio"
                        )
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: error("Could not create MediaStore entry")

                    resolver.openOutputStream(uri)?.use { out ->
                        bmp.compress(format, quality, out)
                    } ?: error("Could not open MediaStore output stream")

                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } else {
                    val picturesDir = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                        "FormaStudio"
                    )
                    if (!picturesDir.exists()) picturesDir.mkdirs()
                    val file = File(picturesDir, fileName)
                    FileOutputStream(file).use { out ->
                        bmp.compress(format, quality, out)
                    }
                }
            } finally {
                bmp.recycle()
            }

            ExportResult(
                success = true,
                message = "Saved ${options.resolvedWidth(doc)}×${options.resolvedHeight(doc)} px to Gallery/FormaStudio",
                fileName = fileName
            )
        }.getOrElse { err ->
            ExportResult(
                success = false,
                message = err.localizedMessage ?: "Export failed"
            )
        }
    }

    suspend fun sharePoster(
        context: Context,
        doc: PosterDocument,
        options: ExportOptions
    ): ExportResult = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = renderExportBitmap(context, doc, options)
            val fileName = buildFileName(doc, options)
            val format = compressFormat(options.format)
            val quality = if (options.format == ExportFormat.PNG) 100 else options.quality.coerceIn(60, 100)

            val exportDir = File(context.cacheDir, "exports").apply {
                if (!exists()) mkdirs()
            }
            val file = File(exportDir, fileName)
            try {
                FileOutputStream(file).use { out ->
                    bmp.compress(format, quality, out)
                }
            } finally {
                bmp.recycle()
            }

            val shareUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            withContext(Dispatchers.Main) {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = options.format.mimeType
                    putExtra(Intent.EXTRA_STREAM, shareUri)
                    putExtra(Intent.EXTRA_SUBJECT, "${doc.title} — Forma Studio")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(shareIntent, "Share Poster").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }

            ExportResult(
                success = true,
                message = "Opened native share sheet",
                fileName = fileName
            )
        }.getOrElse { err ->
            ExportResult(
                success = false,
                message = err.localizedMessage ?: "Share failed"
            )
        }
    }
}
