package com.toolbox.allinone.filetools

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotation
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationMarkup
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationText
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget
import com.tom_roush.pdfbox.pdmodel.interactive.digitalsignature.PDSignature
import com.tom_roush.pdfbox.pdmodel.interactive.digitalsignature.SignatureInterface
import com.tom_roush.pdfbox.pdmodel.interactive.digitalsignature.SignatureOptions
import com.tom_roush.pdfbox.pdmodel.interactive.digitalsignature.visible.PDVisibleSigProperties
import com.tom_roush.pdfbox.pdmodel.interactive.digitalsignature.visible.PDVisibleSignDesigner
import com.tom_roush.pdfbox.rendering.ImageType
import com.tom_roush.pdfbox.rendering.PDFRenderer
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.util.Matrix
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.bouncycastle.asn1.ASN1ObjectIdentifier
import org.bouncycastle.asn1.cms.CMSObjectIdentifiers
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.cms.CMSSignedDataGenerator
import org.bouncycastle.cms.CMSTypedData
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder
import org.bouncycastle.cert.jcajce.JcaCertStore
import org.bouncycastle.asn1.x500.X500Name
import java.io.FilterOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.Security
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.LinkedHashSet
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * 本地 PDF 工具箱，能力结构参考 Voyage 的 PdfToolsEngine：
 * 合并、页面提取/删除、页序调整、旋转、裁剪、图片转 PDF、PDF 转图片、
 * 拆分打包、提取内嵌图片、移除批注、页码、水印、整页重绘、文档信息、
 * 加密、解除密码。
 *
 * 全部处理在 IO 线程完成，只读写用户通过 SAF 选择的文件，不联网、不产生中间文件。
 * PDFBox 负责结构解析；中文页码/水印先由 Android Canvas 栅格化再嵌入，避免缺字体。
 */
object PdfToolbox {

    data class Result(val pageCount: Int, val bytes: Long, val files: Int = 0)

    data class DocumentInfo(
        val title: String,
        val author: String,
        val subject: String,
        val keywords: String,
        val creator: String,
        val producer: String,
        val created: String,
        val modified: String,
        val pages: Int,
        val bytes: Long,
        val encrypted: Boolean,
    )

    suspend fun merge(
        resolver: ContentResolver,
        inputs: List<Uri>,
        output: OutputStream,
    ): Result = withContext(Dispatchers.IO) {
        require(inputs.size >= 2) { "合并至少需要 2 个 PDF" }
        val merged = PDDocument()
        try {
            inputs.forEachIndexed { index, uri ->
                openDocument(resolver, uri, "第 ${index + 1} 个 PDF").use { source ->
                    require(source.numberOfPages > 0) { "第 ${index + 1} 个 PDF 没有页面" }
                    source.pages.forEach { page -> merged.importPage(page) }
                }
            }
            require(merged.numberOfPages > 0) { "合并结果没有页面" }
            write(merged, output)
        } finally {
            merged.close()
        }
    }

    suspend fun extract(
        resolver: ContentResolver,
        input: Uri,
        output: OutputStream,
        pageRange: String,
        keepSelected: Boolean,
        password: String = "",
    ): Result = withContext(Dispatchers.IO) {
        openDocument(resolver, input, "PDF", password).use { source ->
            val selected = parsePageSelection(pageRange, source.numberOfPages)
            val pages = if (keepSelected) {
                selected
            } else {
                (1..source.numberOfPages).filterNot(selected::contains)
            }
            require(pages.isNotEmpty()) { if (keepSelected) "没有选中任何页面" else "不能删除全部页面" }
            val target = PDDocument()
            try {
                pages.forEach { number -> target.importPage(source.getPage(number - 1)) }
                write(target, output)
            } finally {
                target.close()
            }
        }
    }

    suspend fun rotate(
        resolver: ContentResolver,
        input: Uri,
        output: OutputStream,
        pageRange: String,
        degrees: Int,
        password: String = "",
    ): Result = withContext(Dispatchers.IO) {
        require(degrees == 90 || degrees == 180 || degrees == 270) { "旋转角度只支持 90 / 180 / 270 度" }
        openDocument(resolver, input, "PDF", password).use { source ->
            val selected = parsePageSelection(pageRange, source.numberOfPages).toSet()
            source.pages.forEachIndexed { index, page ->
                if ((index + 1) in selected) {
                    page.rotation = ((page.rotation + degrees) % 360 + 360) % 360
                }
            }
            write(source, output)
        }
    }

    /** 按自定义顺序重建页面；未写进顺序串的页面会被丢弃。 */
    suspend fun rearrange(
        resolver: ContentResolver,
        input: Uri,
        output: OutputStream,
        order: String,
        password: String = "",
    ): Result = withContext(Dispatchers.IO) {
        openDocument(resolver, input, "PDF", password).use { source ->
            val pages = parsePageSelection(order, source.numberOfPages)
            val target = PDDocument()
            try {
                pages.forEach { number -> target.importPage(source.getPage(number - 1)) }
                write(target, output)
            } finally {
                target.close()
            }
        }
    }

    /** 以毫米为单位裁掉四边；只改 CropBox，不破坏原页面内容。 */
    suspend fun crop(
        resolver: ContentResolver,
        input: Uri,
        output: OutputStream,
        topMm: Float,
        bottomMm: Float,
        leftMm: Float,
        rightMm: Float,
        password: String = "",
    ): Result = withContext(Dispatchers.IO) {
        require(listOf(topMm, bottomMm, leftMm, rightMm).all { it >= 0f }) { "裁剪边距不能为负数" }
        openDocument(resolver, input, "PDF", password).use { source ->
            val left = mmToPoint(leftMm)
            val right = mmToPoint(rightMm)
            val top = mmToPoint(topMm)
            val bottom = mmToPoint(bottomMm)
            source.pages.forEachIndexed { index, page ->
                val box = page.cropBox
                val width = box.width - left - right
                val height = box.height - top - bottom
                require(width > 36f && height > 36f) {
                    "第 ${index + 1} 页裁剪后只剩 ${width.toInt()}×${height.toInt()} pt，边距过大"
                }
                page.cropBox = PDRectangle(
                    box.lowerLeftX + left,
                    box.lowerLeftY + bottom,
                    width,
                    height,
                )
            }
            write(source, output)
        }
    }

    suspend fun imagesToPdf(
        resolver: ContentResolver,
        images: List<Uri>,
        output: OutputStream,
        paper: String,
        fit: String,
    ): Result = withContext(Dispatchers.IO) {
        require(images.isNotEmpty()) { "至少选择 1 张图片" }
        val document = PDDocument()
        try {
            images.forEach { uri ->
                val bitmap = decodeBitmap(resolver, uri)
                val page = PDPage(pageSize(paper, bitmap))
                document.addPage(page)
                val image = LosslessFactory.createFromImage(document, bitmap)
                PDPageContentStream(document, page).use { content ->
                    val pageWidth = page.mediaBox.width
                    val pageHeight = page.mediaBox.height
                    val imageWidth = image.width.toFloat()
                    val imageHeight = image.height.toFloat()
                    when (fit) {
                        "STRETCH" -> content.drawImage(image, 0f, 0f, pageWidth, pageHeight)
                        "COVER" -> {
                            val scale = max(pageWidth / imageWidth, pageHeight / imageHeight)
                            val width = imageWidth * scale
                            val height = imageHeight * scale
                            content.saveGraphicsState()
                            content.addRect(0f, 0f, pageWidth, pageHeight)
                            content.clip()
                            content.drawImage(image, (pageWidth - width) / 2f, (pageHeight - height) / 2f, width, height)
                            content.restoreGraphicsState()
                        }
                        else -> {
                            val scale = min(pageWidth / imageWidth, pageHeight / imageHeight)
                            val width = imageWidth * scale
                            val height = imageHeight * scale
                            content.drawImage(image, (pageWidth - width) / 2f, (pageHeight - height) / 2f, width, height)
                        }
                    }
                }
            }
            require(document.numberOfPages > 0) { "没有生成任何页面" }
            write(document, output)
        } finally {
            document.close()
        }
    }

    suspend fun addPageNumbers(
        resolver: ContentResolver,
        input: Uri,
        output: OutputStream,
        pageRange: String,
        position: String,
        startNumber: Int,
        fontSize: Float,
        format: String,
        password: String = "",
    ): Result = withContext(Dispatchers.IO) {
        require(fontSize in 6f..36f) { "页码字号建议在 6–36 pt 之间" }
        require(format.isNotBlank()) { "页码格式不能为空" }
        openDocument(resolver, input, "PDF", password).use { source ->
            val selected = parsePageSelection(pageRange, source.numberOfPages)
            selected.forEachIndexed { index, pageNumber ->
                val page = source.getPage(pageNumber - 1)
                val text = format
                    .replace("{n}", (startNumber + index).toString())
                    .replace("{total}", source.numberOfPages.toString())
                val bitmap = textBitmap(text, 72f)
                val image = LosslessFactory.createFromImage(source, bitmap)
                val scale = fontSize / 72f
                val width = image.width * scale
                val height = image.height * scale
                val (x, y) = positionFor(position, page.mediaBox.width, page.mediaBox.height, width, height, 24f)
                PDPageContentStream(source, page, PDPageContentStream.AppendMode.APPEND, true, true).use { content ->
                    drawBitmap(content, image, x, y, scale, 0f)
                }
            }
            write(source, output)
        }
    }

    suspend fun addWatermark(
        resolver: ContentResolver,
        input: Uri,
        output: OutputStream,
        text: String,
        opacity: Float,
        fontSize: Float,
        rotation: Float,
        tile: Boolean,
        pageRange: String,
        password: String = "",
    ): Result = withContext(Dispatchers.IO) {
        require(text.isNotBlank()) { "水印文字不能为空" }
        require(opacity in 0.03f..0.8f) { "水印不透明度建议在 0.03–0.8 之间" }
        require(fontSize in 10f..120f) { "水印字号建议在 10–120 pt 之间" }
        openDocument(resolver, input, "PDF", password).use { source ->
            val selected = parsePageSelection(pageRange, source.numberOfPages)
            val bitmap = textBitmap(text, 96f)
            val image = LosslessFactory.createFromImage(source, bitmap)
            val scale = fontSize / 96f
            val width = image.width * scale
            val height = image.height * scale
            val state = PDExtendedGraphicsState().apply {
                nonStrokingAlphaConstant = opacity
            }
            selected.forEach { pageNumber ->
                val page = source.getPage(pageNumber - 1)
                val pageWidth = page.mediaBox.width
                val pageHeight = page.mediaBox.height
                PDPageContentStream(source, page, PDPageContentStream.AppendMode.APPEND, true, true).use { content ->
                    content.saveGraphicsState()
                    content.setGraphicsStateParameters(state)
                    if (tile) {
                        val stepX = width * 1.45f
                        val stepY = height * 2.1f
                        var y = 36f
                        while (y < pageHeight) {
                            var x = 12f
                            while (x < pageWidth) {
                                drawBitmap(content, image, x, y, scale, rotation)
                                x += stepX
                            }
                            y += stepY
                        }
                    } else {
                        drawBitmap(
                            content,
                            image,
                            (pageWidth - width) / 2f,
                            (pageHeight - height) / 2f,
                            scale,
                            rotation,
                        )
                    }
                    content.restoreGraphicsState()
                }
            }
            write(source, output)
        }
    }

    /**
     * 整页重绘：把每页渲染成位图后重建 PDF。
     * GRAYSCALE 去色，FLATTEN 把表单/批注/文字压成图片，COMPRESS 以 JPEG 重新编码。
     * 适合扫描件；纯文字 PDF 重绘后不能再选中文字。
     */
    suspend fun rasterize(
        resolver: ContentResolver,
        input: Uri,
        output: OutputStream,
        style: String,
        dpi: Int,
        quality: Float,
        password: String = "",
    ): Result = withContext(Dispatchers.IO) {
        require(dpi in 72..300) { "重绘 DPI 建议在 72–300 之间" }
        require(quality in 0.3f..1f) { "JPEG 质量建议在 0.3–1.0 之间" }
        openDocument(resolver, input, "PDF", password).use { source ->
            require(source.numberOfPages > 0) { "PDF 没有页面" }
            val renderer = PDFRenderer(source).apply { isSubsamplingAllowed = true }
            val imageType = if (style == "GRAYSCALE") ImageType.GRAY else ImageType.RGB
            val target = PDDocument()
            try {
                repeat(source.numberOfPages) { index ->
                    val sourcePage = source.getPage(index)
                    val rotation = sourcePage.rotation
                    val box = sourcePage.mediaBox
                    val displayWidth = if (rotation == 90 || rotation == 270) box.height else box.width
                    val displayHeight = if (rotation == 90 || rotation == 270) box.width else box.height
                    val bitmap = renderer.renderImageWithDPI(index, dpi.toFloat(), imageType)
                    try {
                        val page = PDPage(PDRectangle(displayWidth, displayHeight))
                        target.addPage(page)
                        val image = if (style == "FLATTEN") {
                            LosslessFactory.createFromImage(target, bitmap)
                        } else {
                            JPEGFactory.createFromImage(target, bitmap, quality)
                        }
                        PDPageContentStream(target, page).use { content ->
                            content.drawImage(image, 0f, 0f, displayWidth, displayHeight)
                        }
                    } finally {
                        bitmap.recycle()
                    }
                }
                write(target, output)
            } finally {
                target.close()
            }
        }
    }

    /** 把选中页面渲染成图片并写入 ZIP；不经过相册，不申请存储权限。 */
    suspend fun pdfToImages(
        resolver: ContentResolver,
        input: Uri,
        output: OutputStream,
        format: String,
        dpi: Int,
        quality: Int,
        pageRange: String,
        password: String = "",
    ): Result = withContext(Dispatchers.IO) {
        require(dpi in 72..300) { "导出 DPI 建议在 72–300 之间" }
        require(quality in 30..100) { "图片质量建议在 30–100 之间" }
        openDocument(resolver, input, "PDF", password).use { source ->
            require(source.numberOfPages > 0) { "PDF 没有页面" }
            val renderer = PDFRenderer(source).apply { isSubsamplingAllowed = true }
            val pages = parsePageSelection(pageRange, source.numberOfPages)
            val extension = when (format) {
                "JPEG" -> "jpg"
                "WEBP" -> "webp"
                else -> "png"
            }
            val compressFormat = when (format) {
                "JPEG" -> Bitmap.CompressFormat.JPEG
                "WEBP" -> Bitmap.CompressFormat.WEBP
                else -> Bitmap.CompressFormat.PNG
            }
            val counter = CountingOutputStream(output)
            ZipOutputStream(counter).use { zip ->
                pages.forEachIndexed { index, pageNumber ->
                    val bitmap = renderer.renderImageWithDPI(pageNumber - 1, dpi.toFloat(), ImageType.RGB)
                    try {
                        zip.putNextEntry(ZipEntry("page_%03d.%s".format(Locale.US, index + 1, extension)))
                        bitmap.compress(compressFormat, quality, zip)
                        zip.closeEntry()
                    } finally {
                        bitmap.recycle()
                    }
                }
            }
            Result(source.numberOfPages, counter.count, pages.size)
        }
    }

    /**
     * 把 PDF 拆成多份并写入一个 ZIP。
     * EVERY_N 按固定页数分卷；RANGES 用分号分隔每份的页码，例如 `1-3;4-8;9`。
     */
    suspend fun splitToZip(
        resolver: ContentResolver,
        input: Uri,
        output: OutputStream,
        splitMode: String,
        pagesPerFile: Int,
        ranges: String,
        password: String = "",
    ): Result = withContext(Dispatchers.IO) {
        openDocument(resolver, input, "PDF", password).use { source ->
            require(source.numberOfPages > 0) { "PDF 没有页面" }
            val groups: List<List<Int>> = if (splitMode == "EVERY_N") {
                require(pagesPerFile in 1..500) { "每份页数建议在 1–500 之间" }
                (1..source.numberOfPages).chunked(pagesPerFile)
            } else {
                ranges.split(Regex("[;；\\n]+"))
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .map { parsePageSelection(it, source.numberOfPages) }
                    .also { require(it.isNotEmpty()) { "请输入拆分范围，例如 1-3;4-8;9" } }
            }
            val counter = CountingOutputStream(output)
            ZipOutputStream(counter).use { zip ->
                groups.forEachIndexed { index, pages ->
                    val part = PDDocument()
                    try {
                        pages.forEach { pageNumber -> part.importPage(source.getPage(pageNumber - 1)) }
                        zip.putNextEntry(ZipEntry("part_%02d.pdf".format(Locale.US, index + 1)))
                        part.save(zip)
                        zip.closeEntry()
                    } finally {
                        part.close()
                    }
                }
            }
            Result(source.numberOfPages, counter.count, groups.size)
        }
    }

    /** 提取文字层并写成 UTF-8 TXT；每页带分隔标题，扫描件没有文字层时结果为空。 */
    suspend fun extractText(
        resolver: ContentResolver,
        input: Uri,
        output: OutputStream,
        pageRange: String,
        password: String = "",
    ): Result = withContext(Dispatchers.IO) {
        openDocument(resolver, input, password).use { document ->
            val pages = parsePageSelection(pageRange, document.numberOfPages)
            val counter = CountingOutputStream(output)
            counter.bufferedWriter(Charsets.UTF_8).use { writer ->
                pages.forEach { pageNumber ->
                    val stripper = PDFTextStripper().apply {
                        startPage = pageNumber
                        endPage = pageNumber
                        sortByPosition = true
                    }
                    writer.write("===== 第 $pageNumber 页 =====\n")
                    writer.write(stripper.getText(document).trimEnd())
                    writer.write("\n\n")
                }
            }
            Result(document.numberOfPages, counter.count)
        }
    }

    /** 在指定页添加可点击的文本批注（黄色便签图标），不改变页面内容。 */
    suspend fun addTextAnnotation(
        resolver: ContentResolver,
        input: Uri,
        output: OutputStream,
        pageNumber: Int,
        xPercent: Float,
        yPercent: Float,
        note: String,
        password: String = "",
    ): Result = withContext(Dispatchers.IO) {
        require(note.isNotBlank()) { "批注内容不能为空" }
        require(note.length <= 4000) { "批注内容过长" }
        openDocument(resolver, input, password).use { document ->
            require(pageNumber in 1..document.numberOfPages) { "页码需在 1–${document.numberOfPages} 之间" }
            val page = document.getPage(pageNumber - 1)
            val box = page.cropBox
            val x = box.lowerLeftX + xPercent.coerceIn(0f, 1f) * box.width
            val y = box.lowerLeftY + (1f - yPercent.coerceIn(0f, 1f)) * box.height
            val annotation = PDAnnotationText().apply {
                rectangle = PDRectangle(x, y, 26f, 26f)
                contents = note
                annotationName = "Note"
                isPrinted = true
            }
            page.annotations.add(annotation)
            val counter = CountingOutputStream(output)
            document.save(counter)
            Result(document.numberOfPages, counter.count)
        }
    }

    /** 数字签名：生成一次性自签名证书，写入可见签名域，并对增量保存后的文档做 PKCS#7 签名。 */
    suspend fun signDocument(
        resolver: ContentResolver,
        input: Uri,
        output: OutputStream,
        signerName: String,
        reason: String,
        location: String,
        pageNumber: Int,
        password: String = "",
    ): Result = withContext(Dispatchers.IO) {
        require(signerName.isNotBlank()) { "签名人不能为空" }
        require(pageNumber >= 1) { "签名页码无效" }
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(BouncyCastleProvider())
        }
        openDocument(resolver, input, password).use { document ->
            require(pageNumber <= document.numberOfPages) { "页码需在 1–${document.numberOfPages} 之间" }
            val keyPair = KeyPairGenerator.getInstance("RSA", BouncyCastleProvider.PROVIDER_NAME)
                .apply { initialize(2048) }
                .generateKeyPair()
            val now = Date()
            val subject = X500Name("CN=Qingfeng Toolbox Self-Signed, O=Qingfeng Toolbox, C=CN")
            val certificate = JcaX509CertificateConverter()
                .setProvider(BouncyCastleProvider.PROVIDER_NAME)
                .getCertificate(
                    JcaX509v3CertificateBuilder(
                        subject,
                        BigInteger.valueOf(System.currentTimeMillis()),
                        now,
                        Date(now.time + 3650L * 24 * 60 * 60 * 1000),
                        subject,
                        keyPair.public,
                    ).build(
                        JcaContentSignerBuilder("SHA256withRSA")
                            .setProvider(BouncyCastleProvider.PROVIDER_NAME)
                            .build(keyPair.private)
                    )
                )
            val contentSigner = JcaContentSignerBuilder("SHA256withRSA")
                .setProvider(BouncyCastleProvider.PROVIDER_NAME)
                .build(keyPair.private)
            val signature = PDSignature().apply {
                setFilter(PDSignature.FILTER_ADOBE_PPKLITE)
                setSubFilter(PDSignature.SUBFILTER_ADBE_PKCS7_DETACHED)
                setName(signerName.trim().take(80))
                setLocation(location.trim().take(120))
                setReason(reason.trim().take(120))
                setSignDate(Calendar.getInstance())
            }
            val bitmap = createSignatureBitmap(signerName.trim(), reason.trim(), location.trim())
            val designer = PDVisibleSignDesigner(document, bitmap, pageNumber).apply {
                xAxis(36f)
                yAxis(36f)
                width(180f)
                height(60f)
                signatureFieldName("Signature_${System.currentTimeMillis()}")
                signatureText(signerName.trim())
            }
            val properties = PDVisibleSigProperties().apply {
                signerName(signerName.trim())
                signerLocation(location.trim())
                signatureReason(reason.trim())
                page(pageNumber)
                visualSignEnabled(true)
                setPdVisibleSignature(designer)
            }
            properties.buildSignature()
            val options = SignatureOptions().apply {
                setPage(pageNumber)
                setVisualSignature(properties)
            }
            document.addSignature(
                signature,
                SignatureInterface { content ->
                    val generator = CMSSignedDataGenerator()
                    generator.addSignerInfoGenerator(
                        JcaSignerInfoGeneratorBuilder(
                            JcaDigestCalculatorProviderBuilder()
                                .setProvider(BouncyCastleProvider.PROVIDER_NAME)
                                .build()
                        ).build(contentSigner, certificate)
                    )
                    generator.addCertificates(JcaCertStore(listOf(certificate)))
                    generator.generate(CMSProcessableInputStream(content), false).encoded
                },
                options,
            )
            val counter = CountingOutputStream(output)
            document.saveIncremental(counter)
            options.close()
            bitmap.recycle()
            Result(document.numberOfPages, counter.count)
        }
    }

    private fun createSignatureBitmap(name: String, reason: String, location: String): Bitmap {
        val width = 720
        val height = 240
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(52, 120, 246)
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        canvas.drawRoundRect(RectF(2f, 2f, width - 2f, height - 2f), 18f, 18f, fill)
        canvas.drawRoundRect(RectF(2f, 2f, width - 2f, height - 2f), 18f, 18f, border)
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(52, 120, 246)
            textSize = 28f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(32, 36, 42)
            textSize = 30f
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        val meta = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(110, 116, 126)
            textSize = 22f
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }
        canvas.drawText("数字签名 · 自签名证书", 28f, 52f, title)
        canvas.drawText(name.take(24), 28f, 108f, body)
        canvas.drawText(
            (if (reason.isBlank()) "用途：文件完整性确认" else "用途：${reason.take(28)}"),
            28f,
            154f,
            meta,
        )
        canvas.drawText(
            (if (location.isBlank()) "位置：本机" else "位置：${location.take(30)}") +
                "  ·  " + SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(Date()),
            28f,
            196f,
            meta,
        )
        return bitmap
    }

    private class CMSProcessableInputStream(private val input: InputStream) : CMSTypedData {
        override fun getContentType(): ASN1ObjectIdentifier = CMSObjectIdentifiers.data
        override fun getContent(): Any = input
        override fun write(out: OutputStream) {
            input.copyTo(out)
        }
    }

    /** 提取页面资源里的位图并写入 ZIP；矢量图形不会被提取。 */
    suspend fun extractImages(
        resolver: ContentResolver,
        input: Uri,
        output: OutputStream,
        minWidth: Int,
        password: String = "",
    ): Result = withContext(Dispatchers.IO) {
        require(minWidth in 1..4096) { "最小宽度超出范围" }
        openDocument(resolver, input, "PDF", password).use { source ->
            require(source.numberOfPages > 0) { "PDF 没有页面" }
            val seen = HashSet<Int>()
            var extracted = 0
            val counter = CountingOutputStream(output)
            ZipOutputStream(counter).use { zip ->
                source.pages.forEachIndexed { pageIndex, page ->
                    val resources = page.resources ?: return@forEachIndexed
                    resources.xObjectNames.forEach { name ->
                        val objectImage = runCatching { resources.getXObject(name) }.getOrNull()
                        if (objectImage !is PDImageXObject) return@forEach
                        if (objectImage.width < minWidth || objectImage.height < minWidth) return@forEach
                        val key = System.identityHashCode(objectImage.cosObject)
                        if (!seen.add(key)) return@forEach
                        val bitmap = runCatching { objectImage.image }.getOrNull() ?: return@forEach
                        try {
                            val alpha = bitmap.hasAlpha()
                            val extension = if (alpha) "png" else "jpg"
                            zip.putNextEntry(
                                ZipEntry("images/p%03d_%02d.%s".format(Locale.US, pageIndex + 1, extracted + 1, extension))
                            )
                            bitmap.compress(
                                if (alpha) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG,
                                if (alpha) 100 else 92,
                                zip,
                            )
                            zip.closeEntry()
                            extracted++
                        } finally {
                            bitmap.recycle()
                        }
                    }
                }
            }
            require(extracted > 0) { "没有找到可提取的位图；矢量图形不会被提取" }
            Result(source.numberOfPages, counter.count, extracted)
        }
    }

    /** 按范围移除批注、链接或表单控件，保存新的 PDF。 */
    suspend fun removeAnnotations(
        resolver: ContentResolver,
        input: Uri,
        output: OutputStream,
        scope: String,
        password: String = "",
    ): Result = withContext(Dispatchers.IO) {
        openDocument(resolver, input, "PDF", password).use { document ->
            document.pages.forEach { page ->
                val annotations = page.annotations
                if (annotations.isNotEmpty()) {
                    page.annotations = annotations.filterNot { annotation ->
                        when (scope) {
                            "LINKS" -> annotation is PDAnnotationLink
                            "MARKUP" -> annotation is PDAnnotationMarkup
                            "WIDGETS" -> annotation is PDAnnotationWidget
                            else -> true
                        }
                    }
                }
            }
            write(document, output)
        }
    }

    suspend fun readMetadata(
        resolver: ContentResolver,
        input: Uri,
        password: String = "",
    ): DocumentInfo = withContext(Dispatchers.IO) {
        openDocument(resolver, input, "PDF", password).use { document ->
            val info = document.documentInformation
            val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
            DocumentInfo(
                title = info.title.orEmpty(),
                author = info.author.orEmpty(),
                subject = info.subject.orEmpty(),
                keywords = info.keywords.orEmpty(),
                creator = info.creator.orEmpty(),
                producer = info.producer.orEmpty(),
                created = formatDate(info.creationDate, formatter),
                modified = formatDate(info.modificationDate, formatter),
                pages = document.numberOfPages,
                bytes = querySize(resolver, input),
                encrypted = document.isEncrypted,
            )
        }
    }

    suspend fun updateMetadata(
        resolver: ContentResolver,
        input: Uri,
        output: OutputStream,
        title: String,
        author: String,
        subject: String,
        keywords: String,
        password: String = "",
    ): Result = withContext(Dispatchers.IO) {
        openDocument(resolver, input, "PDF", password).use { document ->
            document.documentInformation.apply {
                this.title = title.ifBlank { null }
                this.author = author.ifBlank { null }
                this.subject = subject.ifBlank { null }
                this.keywords = keywords.ifBlank { null }
            }
            write(document, output)
        }
    }

    suspend fun encrypt(
        resolver: ContentResolver,
        input: Uri,
        output: OutputStream,
        ownerPassword: String,
        userPassword: String,
        allowPrint: Boolean = true,
        allowCopy: Boolean = true,
        allowModify: Boolean = false,
    ): Result = withContext(Dispatchers.IO) {
        require(ownerPassword.isNotBlank()) { "权限密码不能为空" }
        require(ownerPassword.length >= 4) { "权限密码至少 4 位" }
        openDocument(resolver, input, "PDF").use { source ->
            val permission = AccessPermission().apply {
                setCanPrint(allowPrint)
                setCanExtractContent(allowCopy)
                setCanModify(allowModify)
                setCanModifyAnnotations(false)
                setCanFillInForm(false)
                setCanAssembleDocument(false)
            }
            val policy = StandardProtectionPolicy(ownerPassword, userPassword, permission).apply {
                encryptionKeyLength = 128
            }
            source.protect(policy)
            write(source, output)
        }
    }

    /** 去掉打开密码与权限限制，保存为无保护副本。 */
    suspend fun unlock(
        resolver: ContentResolver,
        input: Uri,
        output: OutputStream,
        password: String,
    ): Result = withContext(Dispatchers.IO) {
        require(password.isNotBlank()) { "请输入原 PDF 的打开密码" }
        openDocument(resolver, input, "PDF", password).use { document ->
            require(document.isEncrypted) { "该 PDF 未加密，不需要解除密码" }
            document.setAllSecurityToBeRemoved(true)
            write(document, output)
        }
    }

    /** 1-based 页码解析；支持 `1-3,5,8-`，重复页码去重并保持输入顺序。 */
    fun parsePageSelection(raw: String, pageCount: Int): List<Int> {
        require(pageCount > 0) { "PDF 没有页面" }
        val tokens = raw.trim()
            .split(Regex("[,，、\\s]+"))
            .filter { it.isNotBlank() }
        require(tokens.isNotEmpty()) { "请输入页码或范围，例如 1-3,5" }
        val pages = LinkedHashSet<Int>()
        tokens.forEach { token ->
            when {
                token.matches(Regex("\\d+")) -> pages += token.toInt()
                token.matches(Regex("\\d*-\\d*")) -> {
                    val parts = token.split("-", limit = 2)
                    val start = parts[0].toIntOrNull() ?: 1
                    val end = parts[1].toIntOrNull() ?: pageCount
                    require(start in 1..pageCount && end in 1..pageCount) {
                        "页码超出范围：$token（共 $pageCount 页）"
                    }
                    require(start <= end) { "页码范围起点不能大于终点：$token" }
                    for (page in start..end) pages += page
                }
                else -> throw IllegalArgumentException("页码格式无效：$token")
            }
        }
        require(pages.isNotEmpty()) { "没有有效页码" }
        pages.forEach { require(it in 1..pageCount) { "页码超出范围：$it（共 $pageCount 页）" } }
        return pages.toList()
    }

    private fun openDocument(
        resolver: ContentResolver,
        uri: Uri,
        label: String,
        password: String = "",
    ): PDDocument {
        val stream = resolver.openInputStream(uri) ?: error("无法读取$label")
        return stream.use {
            runCatching {
                if (password.isBlank()) PDDocument.load(it) else PDDocument.load(it, password)
            }.getOrElse { failure ->
                val message = failure.message.orEmpty()
                throw IllegalArgumentException(
                    if (message.contains("password", ignoreCase = true) ||
                        message.contains("encrypt", ignoreCase = true) ||
                        message.contains("decrypt", ignoreCase = true)
                    ) "$label 已加密或密码错误，请输入正确的打开密码"
                    else "$label 无法解析：${message.ifBlank { "文件损坏或格式不支持" }}",
                    failure,
                )
            }
        }
    }

    private fun write(document: PDDocument, output: OutputStream): Result {
        val counted = CountingOutputStream(output)
        document.save(counted)
        counted.flush()
        return Result(document.numberOfPages, counted.count)
    }

    private fun querySize(resolver: ContentResolver, uri: Uri): Long = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else 0L
        }
    }.getOrNull() ?: 0L

    private fun formatDate(calendar: Calendar?, formatter: SimpleDateFormat): String =
        if (calendar == null) "" else formatter.format(calendar.time)

    private fun mmToPoint(mm: Float): Float = mm * 72f / 25.4f

    private fun pageSize(paper: String, bitmap: Bitmap): PDRectangle = when (paper) {
        "LETTER" -> PDRectangle(612f, 792f)
        "ORIGINAL" -> {
            val longSide = max(bitmap.width, bitmap.height).toFloat().coerceAtLeast(1f)
            val scale = 1440f / longSide
            PDRectangle(bitmap.width * scale, bitmap.height * scale)
        }
        else -> PDRectangle(595.28f, 841.89f)
    }

    private fun decodeBitmap(resolver: ContentResolver, uri: Uri): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val longSide = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (longSide / sample > 2800) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: error("无法读取图片：$uri")
    }

    private fun textBitmap(text: String, textSize: Float): Bitmap {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            this.textSize = textSize
            typeface = Typeface.DEFAULT
        }
        val metrics = paint.fontMetrics
        val width = ceil(paint.measureText(text)).toInt().coerceAtLeast(1)
        val height = ceil(metrics.descent - metrics.ascent).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawText(text, 0f, -metrics.ascent, paint)
        return bitmap
    }

    private fun drawBitmap(
        content: PDPageContentStream,
        image: PDImageXObject,
        x: Float,
        y: Float,
        scale: Float,
        rotation: Float,
    ) {
        val matrix = Matrix()
        matrix.translate(x, y)
        if (rotation != 0f) matrix.rotate(Math.toRadians(rotation.toDouble()))
        matrix.scale(scale, scale)
        content.drawImage(image, matrix)
    }

    private fun positionFor(
        position: String,
        pageWidth: Float,
        pageHeight: Float,
        width: Float,
        height: Float,
        margin: Float,
    ): Pair<Float, Float> = when (position) {
        "TOP_LEFT" -> margin to pageHeight - margin - height
        "TOP_CENTER" -> (pageWidth - width) / 2f to pageHeight - margin - height
        "TOP_RIGHT" -> pageWidth - margin - width to pageHeight - margin - height
        "BOTTOM_LEFT" -> margin to margin
        "BOTTOM_RIGHT" -> pageWidth - margin - width to margin
        "CENTER" -> (pageWidth - width) / 2f to (pageHeight - height) / 2f
        else -> (pageWidth - width) / 2f to margin
    }

    private class CountingOutputStream(delegate: OutputStream) : FilterOutputStream(delegate) {
        var count: Long = 0L
            private set

        override fun write(b: Int) {
            out.write(b)
            count++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            out.write(b, off, len)
            count += len
        }
    }
}
