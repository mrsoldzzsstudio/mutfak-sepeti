package com.mutfaksepeti.feature.receipt

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * 100% on-device OCR & e-Arşiv PDF text extraction (ADR-0005).
 *
 * Raw images and PDFs are read transiently from system-granted content URIs (Document Scanner,
 * Photo Picker, SAF OpenDocument), processed entirely on-device, and never stored or uploaded.
 */
interface ReceiptOcrEngine {
    suspend fun extractFromImageUris(context: Context, uris: List<Uri>): String
    suspend fun extractFromPdfUri(context: Context, uri: Uri): String
}

@Singleton
class MlKitReceiptOcrEngine @Inject constructor() : ReceiptOcrEngine {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    override suspend fun extractFromImageUris(context: Context, uris: List<Uri>): String =
        withContext(Dispatchers.IO) {
            val pages = mutableListOf<String>()
            for (uri in uris) {
                val image = InputImage.fromFilePath(context, uri)
                val text = recognizer.process(image).await()
                pages += reconstructVisualRows(text)
            }
            pages.joinToString("\n")
        }

    override suspend fun extractFromPdfUri(context: Context, uri: Uri): String =
        withContext(Dispatchers.IO) {
            val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: throw IllegalStateException("PDF açılamadı")
            val pages = mutableListOf<String>()
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val pageCount = renderer.pageCount.coerceAtMost(MAX_PDF_PAGES)
                    for (i in 0 until pageCount) {
                        renderer.openPage(i).use { page ->
                            val scale = (TARGET_PDF_WIDTH_PX.toFloat() / page.width.coerceAtLeast(1)).coerceIn(1f, 3f)
                            val w = (page.width * scale).toInt().coerceAtLeast(1)
                            val h = (page.height * scale).toInt().coerceAtLeast(1)
                            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            try {
                                val canvas = Canvas(bitmap)
                                canvas.drawColor(Color.WHITE)
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val image = InputImage.fromBitmap(bitmap, 0)
                                val text = recognizer.process(image).await()
                                pages += reconstructVisualRows(text)
                            } finally {
                                bitmap.recycle()
                            }
                        }
                    }
                }
            }
            pages.joinToString("\n")
        }

    /**
     * Thermal receipts put item names on the left and prices on the right, which ML Kit often splits
     * into separate blocks. Grouping lines by vertical overlap restores `"ITEM NAME %01 *49,90"` rows.
     */
    private fun reconstructVisualRows(result: Text): String {
        val boxes = result.textBlocks.flatMap { block ->
            block.lines.mapNotNull { line ->
                val rect = line.boundingBox ?: return@mapNotNull null
                PositionedLine(
                    text = line.text.trim(),
                    left = rect.left,
                    top = rect.top,
                    bottom = rect.bottom,
                )
            }
        }
        if (boxes.isEmpty()) return result.text
        return groupVisualRows(boxes)
    }

    companion object {
        private const val MAX_PDF_PAGES = 3
        private const val TARGET_PDF_WIDTH_PX = 1600
    }
}

internal data class PositionedLine(
    val text: String,
    val left: Int,
    val top: Int,
    val bottom: Int,
) {
    val centerY: Int get() = (top + bottom) / 2
    val height: Int get() = (bottom - top).coerceAtLeast(1)
}

internal fun groupVisualRows(lines: List<PositionedLine>): String {
    val sorted = lines.sortedWith(compareBy<PositionedLine> { it.centerY }.thenBy { it.left })
    val rows = mutableListOf<MutableList<PositionedLine>>()
    for (line in sorted) {
        val targetRow = rows.lastOrNull { row ->
            val anchor = row.first()
            val tolerance = maxOf(anchor.height, line.height) * 0.65
            kotlin.math.abs(line.centerY - anchor.centerY) <= tolerance
        }
        if (targetRow != null) {
            targetRow += line
        } else {
            rows += mutableListOf(line)
        }
    }
    return rows.joinToString("\n") { row ->
        row.sortedBy { it.left }.joinToString(" ") { it.text }
    }
}
