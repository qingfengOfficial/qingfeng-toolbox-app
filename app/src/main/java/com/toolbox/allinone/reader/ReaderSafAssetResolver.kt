package com.toolbox.allinone.reader

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import org.jsoup.Jsoup
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Locale

/**
 * Resolves relative image references in a SAF-opened HTML/XHTML document only inside a folder
 * explicitly granted by the user. Assets are copied into an app-private cache so Coil can read
 * them consistently across document providers.
 */
internal object ReaderSafAssetResolver {
    data class Prepared(val html: String, val trustedAssetRoot: String, val copiedImages: Int)

    fun prepare(
        context: Context,
        sourceUri: Uri,
        treeUriRaw: String?,
        html: String,
    ): Prepared? {
        if (treeUriRaw.isNullOrBlank() || sourceUri.scheme != "content") return null
        val treeUri = runCatching { Uri.parse(treeUriRaw) }.getOrNull() ?: return null
        if (treeUri.scheme != "content" || treeUri.authority != sourceUri.authority) return null
        val hasPersistedReadGrant = context.contentResolver.persistedUriPermissions.any {
            it.uri == treeUri && it.isReadPermission
        }
        if (!hasPersistedReadGrant) return null
        val rootDocument = DocumentFile.fromTreeUri(context, treeUri)?.takeIf { it.isDirectory } ?: return null
        val rootId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return null
        val sourceId = runCatching { DocumentsContract.getDocumentId(sourceUri) }.getOrNull() ?: return null
        if (!ReaderSafAssetPath.isWithinTree(rootId, sourceId)) return null
        val relativeSource = sourceId.removePrefix(rootId.trimEnd('/') + "/").replace('\\', '/')
        val sourceSegments = relativeSource.split('/').filter(String::isNotBlank)
        if (sourceSegments.isEmpty() || sourceSegments.any { it == "." || it == ".." }) return null
        val baseSegments = sourceSegments.dropLast(1)
        val cacheRoot = File(context.cacheDir, "reader_saf_assets/${sha256(sourceUri.toString()).take(24)}")
            .apply { if (!exists() && !mkdirs()) return null }
            .canonicalFile

        val document = Jsoup.parse(html, sourceUri.toString())
        var copiedCount = 0
        var totalCopied = 0L
        document.select("img").take(MAX_IMAGES).forEach { image ->
            val raw = sequenceOf("src", "data-src", "data-original", "data-lazy-src", "data-echo", "data-url")
                .map { image.attr(it).trim() }.firstOrNull(String::isNotBlank).orEmpty()
            val relativePath = resolveRelativePath(baseSegments, raw) ?: return@forEach
            val targetDocument = findDocument(rootDocument, relativePath) ?: return@forEach
            if (!targetDocument.isFile) return@forEach
            val extension = relativePath.substringAfterLast('.', "").lowercase(Locale.ROOT)
            if (extension !in IMAGE_EXTENSIONS) return@forEach
            val outputName = sha256(relativePath.toByteArray(StandardCharsets.UTF_8)).take(20) + ".$extension"
            val output = File(cacheRoot, outputName).canonicalFile
            if (!output.path.startsWith(cacheRoot.path + File.separator)) return@forEach
            if (!output.isFile || output.length() <= 0L) {
                val temp = File(cacheRoot, "$outputName.tmp")
                var copied = 0L
                try {
                    val input = targetDocument.uri.let(context.contentResolver::openInputStream) ?: return@forEach
                    input.use { stream ->
                        FileOutputStream(temp).use { sink ->
                            val buffer = ByteArray(8192)
                            while (true) {
                                val read = stream.read(buffer)
                                if (read < 0) break
                                copied += read
                                if (copied > MAX_IMAGE_BYTES || totalCopied + copied > MAX_TOTAL_BYTES) {
                                    throw IllegalArgumentException("本地图片超过读取上限")
                                }
                                sink.write(buffer, 0, read)
                            }
                            sink.fd.sync()
                        }
                    }
                    if (copied <= 0L || !temp.renameTo(output)) {
                        temp.delete()
                        return@forEach
                    }
                    totalCopied += copied
                } catch (_: Exception) {
                    temp.delete()
                    return@forEach
                }
            } else {
                totalCopied += output.length()
                if (totalCopied > MAX_TOTAL_BYTES) return@forEach
            }
            image.attr("src", output.toURI().toString())
            listOf("data-src", "data-original", "data-lazy-src", "data-echo", "data-url", "srcset").forEach(image::removeAttr)
            copiedCount++
        }
        return Prepared(document.body().html(), cacheRoot.absolutePath, copiedCount)
    }

    internal fun resolveRelativePath(baseSegments: List<String>, reference: String): String? =
        ReaderSafAssetPath.resolveRelativePath(baseSegments, reference)

    private fun findDocument(root: DocumentFile, relativePath: String): DocumentFile? {
        var current = root
        for (segment in relativePath.split('/')) {
            current = current.findFile(segment) ?: return null
        }
        return current
    }

    private fun sha256(value: String): String = sha256(value.toByteArray(StandardCharsets.UTF_8))
    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "avif")
    private const val MAX_IMAGES = 40
    private const val MAX_IMAGE_BYTES = 6L * 1024L * 1024L
    private const val MAX_TOTAL_BYTES = 24L * 1024L * 1024L
}
