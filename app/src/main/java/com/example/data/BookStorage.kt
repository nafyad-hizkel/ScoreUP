package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.Locale

sealed class BookError {
    data object InvalidUrl : BookError()
    data class HttpError(val code: Int) : BookError()
    data object NotAPdf : BookError()
    data object DriveAccessDenied : BookError()
    data object Offline : BookError()
    data class NetworkError(val detail: String) : BookError()
    data object CorruptedOrProtected : BookError()
    data object InvalidLocalFile : BookError()
}

class BookOperationException(
    val error: BookError,
    cause: Throwable? = null
) : Exception(error.toString(), cause)

data class LocalBookInfo(
    val file: File,
    val sizeBytes: Long,
    val isLocalOnly: Boolean,
    val localTitle: String,
    val downloadedUrl: String,
    val lastPage: Int,
    val isBundled: Boolean = false
)

data class NormalizedRect(
    val x: Double,
    val y: Double,
    val width: Double,
    val height: Double
)

object BookAnnotationGeometry {
    const val MIN_HIGHLIGHT_SIDE = 0.01

    fun clamp01(value: Double): Double = when {
        value.isNaN() -> 0.0
        value < 0.0 -> 0.0
        value > 1.0 -> 1.0
        else -> value
    }

    /**
     * Converts raw drag coordinates in container pixels into a normalized [0..1] rectangle
     * with positive width/height, clamped strictly inside the page bounds so x + width <= 1
     * and y + height <= 1. Returns null if the drag is too tiny to form a valid highlight.
     */
    fun normalizedRect(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        containerWidth: Float,
        containerHeight: Float
    ): NormalizedRect? {
        if (containerWidth <= 1f || containerHeight <= 1f) return null
        val x1 = clamp01((startX / containerWidth).toDouble())
        val y1 = clamp01((startY / containerHeight).toDouble())
        val x2 = clamp01((endX / containerWidth).toDouble())
        val y2 = clamp01((endY / containerHeight).toDouble())
        val left = minOf(x1, x2)
        val top = minOf(y1, y2)
        val width = maxOf(x1, x2) - left
        val height = maxOf(y1, y2) - top
        if (width < MIN_HIGHLIGHT_SIDE || height < MIN_HIGHLIGHT_SIDE) return null
        return NormalizedRect(
            x = left,
            y = top,
            width = width.coerceAtMost(1.0 - left),
            height = height.coerceAtMost(1.0 - top)
        )
    }

    fun normalizedPoint(
        px: Float,
        py: Float,
        containerWidth: Float,
        containerHeight: Float
    ): Pair<Double, Double>? {
        if (containerWidth <= 1f || containerHeight <= 1f) return null
        return clamp01((px / containerWidth).toDouble()) to clamp01((py / containerHeight).toDouble())
    }

    fun hitTestHighlight(
        nx: Double,
        ny: Double,
        x: Double,
        y: Double,
        width: Double,
        height: Double,
        padding: Double = 0.015
    ): Boolean {
        val left = (x - padding).coerceAtLeast(0.0)
        val top = (y - padding).coerceAtLeast(0.0)
        val right = (x + width + padding).coerceAtMost(1.0)
        val bottom = (y + height + padding).coerceAtMost(1.0)
        return nx in left..right && ny in top..bottom
    }
}

object BookLinkParser {
    private val driveFilePathRegex = Regex("/file/d/([a-zA-Z0-9_-]{10,})")
    private val driveQueryIdRegex = Regex("[?&]id=([a-zA-Z0-9_-]{10,})")
    private val formActionRegex = Regex(
        """<form[^>]*action\s*=\s*["']([^"']+)["'][^>]*>([\s\S]*?)</form>""",
        setOf(RegexOption.IGNORE_CASE)
    )
    private val hiddenInputRegex = Regex(
        """<input[^>]*type\s*=\s*["']hidden["'][^>]*>""",
        setOf(RegexOption.IGNORE_CASE)
    )
    private val attrNameRegex = Regex("""name\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val attrValueRegex = Regex("""value\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)
    private val ucHrefRegex = Regex(
        """href\s*=\s*["']((?:https://drive\.google\.com)?/uc\?[^"']*confirm=[^"']+)["']""",
        RegexOption.IGNORE_CASE
    )
    private val confirmTokenRegex = Regex("""confirm=([0-9A-Za-z_-]+)""")
    private val pdfMagic = byteArrayOf(0x25, 0x50, 0x44, 0x46, 0x2D) // %PDF-

    fun isValidHttpUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return false
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }

    fun extractGoogleDriveFileId(raw: String): String? {
        val trimmed = raw.trim()
        if (!isValidHttpUrl(trimmed)) return null
        val host = try {
            URI(trimmed).host?.lowercase(Locale.ROOT) ?: return null
        } catch (_: Exception) {
            return null
        }
        val isGoogleDriveHost = host == "drive.google.com" ||
            host == "docs.google.com" ||
            host == "drive.usercontent.google.com" ||
            host.endsWith(".drive.google.com")
        if (!isGoogleDriveHost) return null

        driveFilePathRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
        driveQueryIdRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
        return null
    }

    fun normalizeDownloadUrl(raw: String): String {
        val trimmed = raw.trim()
        val fileId = extractGoogleDriveFileId(trimmed)
        return if (fileId != null) {
            "https://drive.google.com/uc?export=download&id=$fileId"
        } else {
            trimmed
        }
    }

    fun isPdfMagicHeader(bytes: ByteArray, length: Int = bytes.size): Boolean {
        if (length < pdfMagic.size || bytes.size < pdfMagic.size) return false
        for (i in pdfMagic.indices) {
            if (bytes[i] != pdfMagic[i]) return false
        }
        return true
    }

    fun isDriveAccessDeniedPage(html: String): Boolean {
        val lower = html.lowercase(Locale.ROOT)
        return lower.contains("accounts.google.com/servicelogin") ||
            lower.contains("you need access") ||
            lower.contains("request access") ||
            lower.contains("sign in - google accounts") ||
            lower.contains("you don't have access") ||
            lower.contains("permission denied")
    }

    fun extractDriveConfirmUrl(html: String, fileId: String?): String? {
        // Primary modern Drive warning page: <form id="download-form" action="https://drive.usercontent.google.com/download" method="get">
        formActionRegex.findAll(html).forEach { match ->
            val rawAction = unescapeHtml(match.groupValues[1].trim())
            val body = match.groupValues[2]
            if (rawAction.contains("download", ignoreCase = true) ||
                rawAction.contains("/uc", ignoreCase = true)
            ) {
                val resolvedAction = when {
                    rawAction.startsWith("http://", ignoreCase = true) ||
                        rawAction.startsWith("https://", ignoreCase = true) -> rawAction
                    rawAction.startsWith("/") -> "https://drive.google.com$rawAction"
                    else -> return@forEach
                }
                val params = mutableListOf<String>()
                hiddenInputRegex.findAll(body).forEach { inputMatch ->
                    val tag = inputMatch.value
                    val name = attrNameRegex.find(tag)?.groupValues?.getOrNull(1) ?: return@forEach
                    val value = attrValueRegex.find(tag)?.groupValues?.getOrNull(1) ?: ""
                    val encodedName = URLEncoder.encode(unescapeHtml(name), "UTF-8")
                    val encodedValue = URLEncoder.encode(unescapeHtml(value), "UTF-8")
                    params.add("$encodedName=$encodedValue")
                }
                if (params.isNotEmpty() && isValidHttpUrl(resolvedAction)) {
                    val separator = if (resolvedAction.contains("?")) "&" else "?"
                    return "$resolvedAction$separator${params.joinToString("&")}"
                }
            }
        }

        // Legacy Drive warning link: <a href="/uc?export=download&confirm=xxxx&id=...">
        ucHrefRegex.find(html)?.groupValues?.getOrNull(1)?.let { rawHref ->
            val unescaped = unescapeHtml(rawHref)
            val full = if (unescaped.startsWith("/")) "https://drive.google.com$unescaped" else unescaped
            if (isValidHttpUrl(full)) return full
        }

        // Fallback confirm token extraction
        if (!fileId.isNullOrBlank()) {
            val token = confirmTokenRegex.find(html)?.groupValues?.getOrNull(1)
            if (!token.isNullOrBlank()) {
                return "https://drive.google.com/uc?export=download&confirm=$token&id=$fileId"
            }
        }
        return null
    }

    private fun unescapeHtml(text: String): String {
        return text
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 0L) return "0 B"
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun parseContentRangeTotal(header: String?): Long? {
        if (header.isNullOrBlank()) return null
        val slashIndex = header.lastIndexOf('/')
        if (slashIndex < 0 || slashIndex >= header.length - 1) return null
        val totalPart = header.substring(slashIndex + 1).trim()
        if (totalPart == "*") return null
        return totalPart.toLongOrNull()?.takeIf { it > 0L }
    }

    fun decodeFileNameFromDisposition(disposition: String?): String? {
        if (disposition.isNullOrBlank()) return null
        val utf8Match = Regex("""filename\*\s*=\s*UTF-8''([^;]+)""", RegexOption.IGNORE_CASE)
            .find(disposition)?.groupValues?.getOrNull(1)
        if (!utf8Match.isNullOrBlank()) {
            return try {
                URLDecoder.decode(utf8Match.trim().trim('"'), "UTF-8")
            } catch (_: Exception) {
                null
            }
        }
        return Regex("""filename\s*=\s*["']?([^"';]+)["']?""", RegexOption.IGNORE_CASE)
            .find(disposition)?.groupValues?.getOrNull(1)?.trim()
    }
}

object BookPageMapper {
    fun printedToPdfPage(printedPage: Int, offset: Int, pageCount: Int): Int {
        val safeCount = pageCount.coerceAtLeast(1)
        return (printedPage + offset).coerceIn(1, safeCount)
    }

    fun pdfToPrintedPage(pdfPage: Int, offset: Int): Int {
        return pdfPage - offset
    }
}

class SubjectBookStorage(private val context: Context) {
    private val booksDir = File(context.filesDir, "books")
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun safeId(subjectId: String): String {
        return subjectId.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "book" }
    }

    fun bookFile(subjectId: String): File {
        if (!booksDir.exists()) booksDir.mkdirs()
        return File(booksDir, "${safeId(subjectId)}.pdf")
    }

    fun bundledBookFile(subjectId: String): File {
        if (!booksDir.exists()) booksDir.mkdirs()
        return File(booksDir, "bundled_${safeId(subjectId)}.pdf")
    }

    private fun bundledAssetPath(subjectId: String): String? {
        return BUNDLED_ASSET_PATHS[subjectId.trim().lowercase(Locale.ROOT)]
    }

    fun hasBundledAsset(subjectId: String): Boolean {
        val path = bundledAssetPath(subjectId) ?: return false
        return try {
            context.assets.open(path).use { true }
        } catch (_: Exception) {
            false
        }
    }

    fun getBundledAssetSize(subjectId: String): Long? {
        val path = bundledAssetPath(subjectId) ?: return null
        return try {
            context.assets.openFd(path).use { it.length.takeIf { len -> len > 0L } }
        } catch (_: Exception) {
            // Asset may be compressed inside APK; count bytes via stream as fallback.
            try {
                context.assets.open(path).use { stream ->
                    var total = 0L
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = stream.read(buf)
                        if (n < 0) break
                        total += n
                    }
                    total.takeIf { it > 0L }
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    suspend fun ensureBundledAssetCopied(subjectId: String): LocalBookInfo? = withContext(Dispatchers.IO) {
        val path = bundledAssetPath(subjectId) ?: return@withContext null
        val key = safeId(subjectId)
        val targetFile = bundledBookFile(subjectId)
        val expectedSize = getBundledAssetSize(subjectId) ?: -1L
        val needsCopy = !targetFile.exists() ||
            targetFile.length() <= 0L ||
            (expectedSize > 0L && targetFile.length() != expectedSize)
        if (needsCopy) {
            val tmpFile = File(booksDir, "bundled_$key.pdf.tmp")
            try {
                context.assets.open(path).use { input ->
                    val header = ByteArray(8192)
                    var headerRead = 0
                    while (headerRead < 5) {
                        val n = input.read(header, headerRead, header.size - headerRead)
                        if (n < 0) break
                        headerRead += n
                    }
                    if (!BookLinkParser.isPdfMagicHeader(header, headerRead)) {
                        return@withContext null
                    }
                    FileOutputStream(tmpFile).use { output ->
                        output.write(header, 0, headerRead)
                        val buffer = ByteArray(32 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                        }
                        output.flush()
                    }
                }
                if (targetFile.exists()) targetFile.delete()
                if (!tmpFile.renameTo(targetFile)) {
                    tmpFile.copyTo(targetFile, overwrite = true)
                    tmpFile.delete()
                }
            } catch (ce: CancellationException) {
                tmpFile.delete()
                throw ce
            } catch (_: Exception) {
                tmpFile.delete()
                return@withContext null
            }
        }
        LocalBookInfo(
            file = targetFile,
            sizeBytes = targetFile.length(),
            isLocalOnly = false,
            localTitle = "",
            downloadedUrl = "",
            lastPage = prefs.getInt("last_page_$key", 1).coerceAtLeast(1),
            isBundled = true
        )
    }

    fun getLocalBookInfo(subjectId: String): LocalBookInfo? {
        val file = bookFile(subjectId)
        if (!file.exists() || file.length() <= 0L) return null
        val key = safeId(subjectId)
        return LocalBookInfo(
            file = file,
            sizeBytes = file.length(),
            isLocalOnly = prefs.getBoolean("local_only_$key", false),
            localTitle = prefs.getString("local_title_$key", "") ?: "",
            downloadedUrl = prefs.getString("downloaded_url_$key", "") ?: "",
            lastPage = prefs.getInt("last_page_$key", 1).coerceAtLeast(1),
            isBundled = false
        )
    }

    fun getLastPage(subjectId: String): Int {
        val key = safeId(subjectId)
        return prefs.getInt("last_page_$key", 1).coerceAtLeast(1)
    }

    fun saveLastPage(subjectId: String, page: Int) {
        val key = safeId(subjectId)
        prefs.edit().putInt("last_page_$key", page.coerceAtLeast(1)).apply()
    }

    fun getCachedRemoteSize(subjectId: String, url: String): Long? {
        val key = safeId(subjectId)
        val cachedUrl = prefs.getString("remote_size_url_$key", "") ?: ""
        if (cachedUrl != url.trim()) return null
        val size = prefs.getLong("remote_size_$key", -1L)
        return size.takeIf { it > 0L }
    }

    fun saveCachedRemoteSize(subjectId: String, url: String, sizeBytes: Long) {
        if (sizeBytes <= 0L) return
        val key = safeId(subjectId)
        prefs.edit()
            .putString("remote_size_url_$key", url.trim())
            .putLong("remote_size_$key", sizeBytes)
            .apply()
    }

    fun deleteBookFile(subjectId: String) {
        val key = safeId(subjectId)
        val file = bookFile(subjectId)
        if (file.exists()) file.delete()
        val tmp = File(booksDir, "$key.pdf.tmp")
        if (tmp.exists()) tmp.delete()
        prefs.edit()
            .remove("last_page_$key")
            .remove("local_only_$key")
            .remove("local_title_$key")
            .remove("downloaded_url_$key")
            .apply()
    }

    fun resolveDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun probeRemoteFileSize(rawUrl: String): Long? = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        if (!BookLinkParser.isValidHttpUrl(trimmed)) return@withContext null
        val startUrl = BookLinkParser.normalizeDownloadUrl(trimmed)

        // Try HEAD first
        try {
            val headResult = openFollowingRedirects(startUrl, method = "HEAD", rangeHeader = null)
            headResult.use { conn ->
                val contentType = conn.contentType?.lowercase(Locale.ROOT) ?: ""
                val len = conn.contentLengthLong
                if (conn.responseCode in 200..299 && len > 0L && !contentType.contains("text/html")) {
                    return@withContext len
                }
            }
        } catch (_: Exception) {
            // Fall through to Range GET
        }

        // Fall back to Range GET bytes=0-0 (works on many servers & Google Drive)
        try {
            val rangeResult = openFollowingRedirects(startUrl, method = "GET", rangeHeader = "bytes=0-0")
            rangeResult.use { conn ->
                val contentType = conn.contentType?.lowercase(Locale.ROOT) ?: ""
                if (conn.responseCode == HttpURLConnection.HTTP_PARTIAL || conn.responseCode == HttpURLConnection.HTTP_OK) {
                    val fromRange = BookLinkParser.parseContentRangeTotal(conn.getHeaderField("Content-Range"))
                    if (fromRange != null) return@withContext fromRange
                    val len = conn.contentLengthLong
                    if (len > 0L && !contentType.contains("text/html")) {
                        return@withContext len
                    }
                }
            }
        } catch (_: Exception) {
            // Unknown file size
        }
        null
    }

    suspend fun downloadPdf(
        rawUrl: String,
        subjectId: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<LocalBookInfo> = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        if (!BookLinkParser.isValidHttpUrl(trimmed)) {
            return@withContext Result.failure(BookOperationException(BookError.InvalidUrl))
        }
        val fileId = BookLinkParser.extractGoogleDriveFileId(trimmed)
        val normalizedUrl = BookLinkParser.normalizeDownloadUrl(trimmed)
        val key = safeId(subjectId)
        if (!booksDir.exists()) booksDir.mkdirs()
        val tmpFile = File(booksDir, "$key.pdf.tmp")
        val targetFile = bookFile(subjectId)

        try {
            val result = performDownloadWithDriveConfirm(
                url = normalizedUrl,
                fileId = fileId,
                tmpFile = tmpFile,
                onProgress = onProgress,
                allowDriveRetry = true
            )
            if (tmpFile.length() <= 0L) {
                tmpFile.delete()
                return@withContext Result.failure(BookOperationException(BookError.NotAPdf))
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tmpFile.renameTo(targetFile)) {
                tmpFile.copyTo(targetFile, overwrite = true)
                tmpFile.delete()
            }
            val previousUrl = prefs.getString("downloaded_url_$key", "") ?: ""
            val preservedPage = if (previousUrl == trimmed) {
                prefs.getInt("last_page_$key", 1).coerceAtLeast(1)
            } else {
                1
            }
            prefs.edit()
                .putBoolean("local_only_$key", false)
                .putString("local_title_$key", "")
                .putString("downloaded_url_$key", trimmed)
                .putLong("remote_size_$key", targetFile.length())
                .putString("remote_size_url_$key", trimmed)
                .putInt("last_page_$key", preservedPage)
                .apply()

            Result.success(
                LocalBookInfo(
                    file = targetFile,
                    sizeBytes = targetFile.length(),
                    isLocalOnly = false,
                    localTitle = "",
                    downloadedUrl = trimmed,
                    lastPage = preservedPage
                )
            )
        } catch (ce: CancellationException) {
            tmpFile.delete()
            throw ce
        } catch (e: BookOperationException) {
            tmpFile.delete()
            Result.failure(e)
        } catch (e: UnknownHostException) {
            tmpFile.delete()
            Result.failure(BookOperationException(BookError.Offline, e))
        } catch (e: Exception) {
            tmpFile.delete()
            Result.failure(BookOperationException(BookError.NetworkError(e.message ?: ""), e))
        }
    }

    private suspend fun performDownloadWithDriveConfirm(
        url: String,
        fileId: String?,
        tmpFile: File,
        onProgress: (Long, Long) -> Unit,
        allowDriveRetry: Boolean
    ) {
        val conn = openFollowingRedirects(url, method = "GET", rangeHeader = null)
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw BookOperationException(BookError.HttpError(code))
            }
            val totalBytes = conn.contentLengthLong
            val contentType = conn.contentType?.lowercase(Locale.ROOT) ?: ""

            conn.inputStream.use { input ->
                val headerBuf = ByteArray(8192)
                var headerRead = 0
                while (headerRead < 5) {
                    val n = input.read(headerBuf, headerRead, headerBuf.size - headerRead)
                    if (n < 0) break
                    headerRead += n
                }

                if (!BookLinkParser.isPdfMagicHeader(headerBuf, headerRead)) {
                    // Read snippet to detect Google Drive confirm / access denied HTML pages
                    val snippetBuilder = StringBuilder()
                    if (headerRead > 0) {
                        snippetBuilder.append(String(headerBuf, 0, headerRead, Charsets.UTF_8))
                    }
                    val extra = ByteArray(8192)
                    while (snippetBuilder.length < 131_072) {
                        currentCoroutineContext().ensureActive()
                        val n = input.read(extra)
                        if (n <= 0) break
                        snippetBuilder.append(String(extra, 0, n, Charsets.UTF_8))
                    }
                    val html = snippetBuilder.toString()
                    if (allowDriveRetry && (fileId != null || contentType.contains("text/html"))) {
                        val confirmUrl = BookLinkParser.extractDriveConfirmUrl(html, fileId)
                        if (confirmUrl != null) {
                            conn.disconnect()
                            performDownloadWithDriveConfirm(
                                url = confirmUrl,
                                fileId = fileId,
                                tmpFile = tmpFile,
                                onProgress = onProgress,
                                allowDriveRetry = false
                            )
                            return
                        }
                    }
                    if (BookLinkParser.isDriveAccessDeniedPage(html)) {
                        throw BookOperationException(BookError.DriveAccessDenied)
                    }
                    throw BookOperationException(BookError.NotAPdf)
                }

                FileOutputStream(tmpFile).use { output ->
                    output.write(headerBuf, 0, headerRead)
                    var downloaded = headerRead.toLong()
                    onProgress(downloaded, totalBytes)
                    val buffer = ByteArray(16 * 1024)
                    var lastEmit = System.currentTimeMillis()
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 120L || (totalBytes > 0L && downloaded >= totalBytes)) {
                            onProgress(downloaded, totalBytes)
                            lastEmit = now
                        }
                    }
                    output.flush()
                    onProgress(downloaded, totalBytes)
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun openFollowingRedirects(
        startUrl: String,
        method: String,
        rangeHeader: String?,
        maxRedirects: Int = 6
    ): HttpURLConnection {
        var currentUrl = startUrl
        var redirects = 0
        var cookies: String? = null
        while (redirects <= maxRedirects) {
            if (!BookLinkParser.isValidHttpUrl(currentUrl)) {
                throw BookOperationException(BookError.InvalidUrl)
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = method
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "ScoreUP-Android/1.0")
                if (!rangeHeader.isNullOrBlank()) {
                    setRequestProperty("Range", rangeHeader)
                }
                if (!cookies.isNullOrBlank()) {
                    setRequestProperty("Cookie", cookies)
                }
            }
            val code = conn.responseCode
            val setCookies = conn.headerFields["Set-Cookie"]
            if (!setCookies.isNullOrEmpty()) {
                val joined = setCookies.mapNotNull { it.substringBefore(';').trim().takeIf(String::isNotEmpty) }
                if (joined.isNotEmpty()) {
                    cookies = joined.joinToString("; ")
                }
            }
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw BookOperationException(BookError.HttpError(code))
                }
                val resolved = try {
                    URI(currentUrl).resolve(location).toString()
                } catch (_: Exception) {
                    throw BookOperationException(BookError.InvalidUrl)
                }
                currentUrl = resolved
                redirects++
                continue
            }
            return conn
        }
        throw BookOperationException(BookError.NetworkError("Too many redirects"))
    }

    suspend fun importLocalPdf(
        uri: Uri,
        subjectId: String,
        displayName: String?
    ): Result<LocalBookInfo> = withContext(Dispatchers.IO) {
        val key = safeId(subjectId)
        if (!booksDir.exists()) booksDir.mkdirs()
        val tmpFile = File(booksDir, "$key.pdf.tmp")
        val targetFile = bookFile(subjectId)
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext Result.failure(BookOperationException(BookError.InvalidLocalFile))

            stream.use { input ->
                val header = ByteArray(8192)
                var headerRead = 0
                while (headerRead < 5) {
                    val n = input.read(header, headerRead, header.size - headerRead)
                    if (n < 0) break
                    headerRead += n
                }
                if (!BookLinkParser.isPdfMagicHeader(header, headerRead)) {
                    tmpFile.delete()
                    return@withContext Result.failure(BookOperationException(BookError.NotAPdf))
                }
                FileOutputStream(tmpFile).use { output ->
                    output.write(header, 0, headerRead)
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tmpFile.renameTo(targetFile)) {
                tmpFile.copyTo(targetFile, overwrite = true)
                tmpFile.delete()
            }
            val cleanTitle = displayName
                ?.removeSuffix(".pdf")
                ?.removeSuffix(".PDF")
                ?.trim()
                .orEmpty()
            prefs.edit()
                .putBoolean("local_only_$key", true)
                .putString("local_title_$key", cleanTitle)
                .putString("downloaded_url_$key", "")
                .putInt("last_page_$key", 1)
                .apply()

            Result.success(
                LocalBookInfo(
                    file = targetFile,
                    sizeBytes = targetFile.length(),
                    isLocalOnly = true,
                    localTitle = cleanTitle,
                    downloadedUrl = "",
                    lastPage = 1
                )
            )
        } catch (ce: CancellationException) {
            tmpFile.delete()
            throw ce
        } catch (e: BookOperationException) {
            tmpFile.delete()
            Result.failure(e)
        } catch (e: Exception) {
            tmpFile.delete()
            Result.failure(BookOperationException(BookError.InvalidLocalFile, e))
        }
    }

    companion object {
        private const val PREFS_NAME = "scoreup_books_prefs"
        private val BUNDLED_ASSET_PATHS = mapOf(
            "english" to "books/english.pdf"
        )
    }
}

private inline fun <R> HttpURLConnection.use(block: (HttpURLConnection) -> R): R {
    return try {
        block(this)
    } finally {
        disconnect()
    }
}
