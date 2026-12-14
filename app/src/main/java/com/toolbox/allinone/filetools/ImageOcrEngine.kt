package com.toolbox.allinone.filetools

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/**
 * 离线 OCR：底层复用 adaptech-cz/Tesseract4Android（Apache-2.0）。
 *
 * 模型放在 assets/tessdata，首次识别时解压到 filesDir/tesseract/tessdata。
 * 只做静态图片识别，不接相机流，也不上传图片。
 */
object ImageOcrEngine {
    private const val MAX_OCR_EDGE = 3000
    private const val MODEL_ROOT = "tesseract"

    enum class Language(
        val label: String,
        val code: String,
        val modelFiles: List<String>,
    ) {
        CHINESE("中文", "chi_sim", listOf("chi_sim.traineddata")),
        ENGLISH("英文", "eng", listOf("eng.traineddata")),
        CHINESE_ENGLISH("中英混合", "chi_sim+eng", listOf("chi_sim.traineddata", "eng.traineddata")),
    }

    data class Result(
        val text: String,
        val confidence: Int,
        val language: Language,
    )

    suspend fun recognize(
        context: Context,
        resolver: ContentResolver,
        uri: Uri,
        language: Language,
    ): Result = withContext(Dispatchers.IO) {
        val dataPath = ensureModels(context, language)
        var bitmap: Bitmap? = null
        val tess = TessBaseAPI()
        try {
            check(tess.init(dataPath.absolutePath, language.code)) {
                "OCR 模型初始化失败，请确认 tessdata 已正确解压"
            }
            bitmap = ImageToolbox.loadForEdit(resolver, uri)
            val longest = max(bitmap.width, bitmap.height)
            if (longest > MAX_OCR_EDGE) {
                val scale = MAX_OCR_EDGE.toFloat() / longest
                val scaled = Bitmap.createScaledBitmap(
                    bitmap,
                    (bitmap.width * scale).toInt().coerceAtLeast(1),
                    (bitmap.height * scale).toInt().coerceAtLeast(1),
                    true,
                )
                if (scaled !== bitmap) bitmap.recycle()
                bitmap = scaled
            }
            tess.setImage(bitmap)
            val text = tess.getUTF8Text()?.trim().orEmpty()
            Result(
                text = text,
                confidence = if (text.isEmpty()) 0 else tess.meanConfidence().coerceIn(0, 100),
                language = language,
            )
        } finally {
            runCatching { tess.recycle() }
            bitmap?.recycle()
        }
    }

    /**
     * 返回包含 tessdata 子目录的私有路径。模型只解压一次；
     * 之后即使离线也能识别。文件损坏或为空时重新复制。
     */
    private fun ensureModels(context: Context, language: Language): File {
        val root = File(context.filesDir, MODEL_ROOT)
        val tessdata = File(root, "tessdata")
        check(tessdata.exists() || tessdata.mkdirs()) { "无法创建 OCR 模型目录" }
        language.modelFiles.forEach { name ->
            val target = File(tessdata, name)
            if (!target.exists() || target.length() < 1024L) {
                context.assets.open("tessdata/$name").use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
            }
        }
        return root
    }
}
