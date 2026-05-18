package org.canalweb.ollamaapp.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.ByteArrayOutputStream
import java.util.Base64

object FileUtils {

    private const val MAX_FILE_SIZE = 10L * 1024 * 1024 // 10 Mo

    fun uriToBase64(context: Context, uri: Uri): Result<String> {
        return runCatching {
            val size = getFileSize(context, uri)
            if (size > MAX_FILE_SIZE) {
                throw IllegalArgumentException(
                    context.getString(org.canalweb.ollamaapp.R.string.error_file_too_large)
                        .format(size / (1024.0 * 1024.0))
                )
            }

            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                val outputStream = ByteArrayOutputStream()
                inputStream.copyTo(outputStream)
                Base64.getEncoder().encodeToString(outputStream.toByteArray())
            } ?: throw IllegalStateException(context.getString(org.canalweb.ollamaapp.R.string.error_cannot_read_file))
        }
    }

    fun getMimeType(context: Context, uri: Uri): String? {
        return context.contentResolver.getType(uri)
    }

    fun getFileName(context: Context, uri: Uri): String? {
        var result: String? = null
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) {
                        result = cursor.getString(index)
                    }
                }
            }
        }
        if (result == null) {
            result = uri.path
            val cut = result?.lastIndexOf('/') ?: -1
            if (cut != -1) {
                result = result?.substring(cut + 1)
            }
        }
        return result
    }

    fun resizeBitmapToMax(bytes: ByteArray, maxDimension: Int = 1024): ByteArray {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        val w = opts.outWidth
        val h = opts.outHeight
        if (w <= 0 || h <= 0) return bytes
        if (w <= maxDimension && h <= maxDimension) return bytes

        val scale = minOf(maxDimension.toFloat() / w, maxDimension.toFloat() / h)
        val newW = (w * scale).toInt()
        val newH = (h * scale).toInt()
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return bytes
        val resized = Bitmap.createScaledBitmap(bitmap, newW, newH, true)
        if (resized != bitmap) bitmap.recycle()

        val out = ByteArrayOutputStream()
        resized.compress(Bitmap.CompressFormat.JPEG, 85, out)
        resized.recycle()
        return out.toByteArray()
    }

    private var pdfBoxInitialized = false

    fun extractPdfText(context: Context, uri: Uri): String? {
        return try {
            if (getFileSize(context, uri) > MAX_FILE_SIZE) return null
            if (!pdfBoxInitialized) {
                synchronized(this) {
                    if (!pdfBoxInitialized) {
                        PDFBoxResourceLoader.init(context.applicationContext)
                        pdfBoxInitialized = true
                    }
                }
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                PDDocument.load(stream).use { doc ->
                    PDFTextStripper().getText(doc).takeIf { it.isNotBlank() }?.take(8000)
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("FileUtils", "Erreur extraction PDF: ${e.message}")
            null
        }
    }

    fun extractTextContent(context: Context, uri: Uri): String? {
        return try {
            if (getFileSize(context, uri) > MAX_FILE_SIZE) return null
            context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader().use { reader ->
                    val buf = CharArray(8000)
                    val n = reader.read(buf, 0, 8000)
                    if (n > 0) String(buf, 0, n).takeIf { it.isNotBlank() } else null
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("FileUtils", "Erreur extraction texte: ${e.message}")
            null
        }
    }

    private fun getFileSize(context: Context, uri: Uri): Long {
        var size = 0L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (index >= 0) {
                    size = cursor.getLong(index)
                }
            }
        }
        return size
    }
}
