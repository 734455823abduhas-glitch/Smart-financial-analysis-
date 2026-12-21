package com.example.io

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.provider.OpenableColumns
import android.webkit.WebView
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

sealed class IoResult<out T> {
    data class Success<T>(val value: T) : IoResult<T>()
    data class Failure(val message: String, val cause: Throwable? = null) : IoResult<Nothing>()
}

data class ExportedFile(
    val fileName: String,
    val mimeType: String,
    val contentUri: Uri,
    val sizeBytes: Long,
    val bytes: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ExportedFile) return false
        return fileName == other.fileName &&
            mimeType == other.mimeType &&
            contentUri == other.contentUri &&
            sizeBytes == other.sizeBytes
    }

    override fun hashCode(): Int {
        var result = fileName.hashCode()
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + contentUri.hashCode()
        result = 31 * result + sizeBytes.hashCode()
        return result
    }
}

/**
 * Safe document I/O helper for XLSX/XLS/XLSM import, Excel/PDF export, FileProvider sharing,
 * and Android PrintManager printing. Explicitly verifies OutputStream != null before reporting success.
 */
object DocumentIoHelper {
    val ALLOWED_EXCEL_EXTENSIONS: Set<String> = setOf("xlsx", "xls", "xlsm")

    val EXCEL_PICKER_MIME_TYPES: Array<String> = arrayOf(
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/vnd.ms-excel",
        "application/vnd.ms-excel.sheet.macroEnabled.12",
        "application/octet-stream"
    )

    const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    const val MIME_XLS = "application/vnd.ms-excel"
    const val MIME_XLSM = "application/vnd.ms-excel.sheet.macroEnabled.12"
    const val MIME_PDF = "application/pdf"

    fun isAllowedExcelFileName(fileName: String?): Boolean {
        if (fileName.isNullOrBlank()) return false
        val ext = fileName.substringAfterLast('.', missingDelimiterValue = "").lowercase(Locale.ROOT)
        return ext in ALLOWED_EXCEL_EXTENSIONS
    }

    fun resolveExcelMimeType(fileName: String): String {
        return when (fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
            "xls" -> MIME_XLS
            "xlsm" -> MIME_XLSM
            else -> MIME_XLSX
        }
    }

    fun sanitizeFileName(rawName: String, fallbackExt: String = "bin"): String {
        val cleaned = rawName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[^\\p{L}\\p{N}._-]+"), "_")
            .trim('.', '_', ' ')
        val base = if (cleaned.isBlank()) "BM_Report.$fallbackExt" else cleaned
        return base.take(120)
    }

    fun resolveDisplayName(context: Context, uri: Uri): String {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                } ?: uri.lastPathSegment.orEmpty().substringAfterLast('/')
        } catch (_: Exception) {
            uri.lastPathSegment.orEmpty().substringAfterLast('/')
        }
    }

    /**
     * Writes bytes to a user-selected SAF URI and strictly verifies `OutputStream != null`.
     */
    fun writeBytesToUri(context: Context, uri: Uri, bytes: ByteArray): IoResult<Unit> {
        if (bytes.isEmpty()) {
            return IoResult.Failure("الملف المصدَّر فارغ.")
        }
        return try {
            val outputStream = context.contentResolver.openOutputStream(uri, "wt")
                ?: return IoResult.Failure("تعذر فتح مجرى الكتابة (OutputStream == null) لحفظ الملف.")
            outputStream.use { stream ->
                stream.write(bytes)
                stream.flush()
            }
            IoResult.Success(Unit)
        } catch (e: Exception) {
            IoResult.Failure(
                message = "فشل حفظ الملف على الجهاز: ${e.message ?: "خطأ غير معروف"}",
                cause = e
            )
        }
    }

    fun stageCacheFileForSharing(
        context: Context,
        rawFileName: String,
        mimeType: String,
        bytes: ByteArray
    ): IoResult<ExportedFile> {
        if (bytes.isEmpty()) {
            return IoResult.Failure("بيانات التصدير فارغة.")
        }
        return try {
            val defaultExt = if (mimeType == MIME_PDF) "pdf" else "xlsx"
            val safeName = sanitizeFileName(rawFileName, defaultExt)
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val canonicalDir = exportDir.canonicalFile
            val target = File(canonicalDir, safeName).canonicalFile
            if (!target.path.startsWith(canonicalDir.path + File.separator)) {
                return IoResult.Failure("مسار الملف غير مسموح به.")
            }
            FileOutputStream(target).use { fos ->
                fos.write(bytes)
                fos.flush()
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                target
            )
            IoResult.Success(
                ExportedFile(
                    fileName = safeName,
                    mimeType = mimeType,
                    contentUri = uri,
                    sizeBytes = bytes.size.toLong(),
                    bytes = bytes
                )
            )
        } catch (e: Exception) {
            IoResult.Failure(
                message = "تعذر تجهيز ملف التصدير: ${e.message ?: "خطأ غير معروف"}",
                cause = e
            )
        }
    }

    fun shareExportedFile(context: Context, exportedFile: ExportedFile): IoResult<Unit> {
        return try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = exportedFile.mimeType
                putExtra(Intent.EXTRA_STREAM, exportedFile.contentUri)
                putExtra(Intent.EXTRA_SUBJECT, exportedFile.fileName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, exportedFile.fileName)
            if (context !is Activity) {
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            IoResult.Success(Unit)
        } catch (e: Exception) {
            IoResult.Failure("تعذر مشاركة الملف: ${e.message ?: "خطأ غير معروف"}", e)
        }
    }

    fun printWebView(activity: Activity, webView: WebView, jobName: String): IoResult<Unit> {
        return try {
            val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                ?: return IoResult.Failure("خدمة الطباعة (PrintManager) غير متاحة على هذا الجهاز.")
            val safeJob = sanitizeFileName(jobName, "pdf").removeSuffix(".pdf")
            val adapter = webView.createPrintDocumentAdapter(safeJob)
            val attrs = PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4.asLandscape())
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .build()
            printManager.print(safeJob, adapter, attrs)
            IoResult.Success(Unit)
        } catch (e: Exception) {
            IoResult.Failure("تعذر تشغيل الطباعة: ${e.message ?: "خطأ غير معروف"}", e)
        }
    }
}
