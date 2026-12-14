package com.toolbox.allinone.filetools

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import jp.co.cyberagent.android.gpuimage.GPUImage
import jp.co.cyberagent.android.gpuimage.filter.GPUImageBrightnessFilter
import jp.co.cyberagent.android.gpuimage.filter.GPUImageContrastFilter
import jp.co.cyberagent.android.gpuimage.filter.GPUImageEmbossFilter
import jp.co.cyberagent.android.gpuimage.filter.GPUImageFilter
import jp.co.cyberagent.android.gpuimage.filter.GPUImageGrayscaleFilter
import jp.co.cyberagent.android.gpuimage.filter.GPUImagePixelationFilter
import jp.co.cyberagent.android.gpuimage.filter.GPUImageSaturationFilter
import jp.co.cyberagent.android.gpuimage.filter.GPUImageSepiaToneFilter
import jp.co.cyberagent.android.gpuimage.filter.GPUImageSharpenFilter
import jp.co.cyberagent.android.gpuimage.filter.GPUImageSketchFilter
import jp.co.cyberagent.android.gpuimage.filter.GPUImageToonFilter
import jp.co.cyberagent.android.gpuimage.filter.GPUImageVignetteFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStream

/**
 * 图片滤镜模式：底层复用 cats-oss/android-gpuimage（Apache-2.0），
 * 不在这里手写 shader。GPUImage 是 View/GL 体系，渲染必须放到 IO 线程，
 * 结果用 getBitmapWithFilterApplied() 取回，再交回 ImageToolbox 编码。
 */
object ImageFilterEngine {
    enum class Preset(val label: String, val note: String) {
        ORIGINAL("原图", "不套滤镜，只重新编码"),
        GRAYSCALE("黑白", "灰度，适合文字与纪实"),
        SEPIA("怀旧", "暖褐色调"),
        CONTRAST("高对比", "压暗阴影、提亮高光"),
        BRIGHTNESS("提亮", "整体提高亮度"),
        SATURATION("鲜艳", "提高色彩饱和度"),
        VIGNETTE("暗角", "四周压暗，中心突出"),
        SKETCH("素描", "黑白线稿"),
        TOON("卡通", "色块化，适合头像"),
        PIXEL("像素", "马赛克像素化"),
        EMBOSS("浮雕", "灰度浮雕纹理"),
        SHARPEN("锐化", "增强边缘细节"),
    }

    data class Result(val width: Int, val height: Int, val bytes: Long)

    suspend fun process(
        context: Context,
        resolver: ContentResolver,
        uri: Uri,
        preset: Preset,
        format: ImageToolbox.Format,
        quality: Int,
        output: OutputStream,
    ): Result = withContext(Dispatchers.IO) {
        val source = ImageToolbox.loadForEdit(resolver, uri)
        var filtered: Bitmap? = null
        try {
            filtered = apply(context, source, preset)
            val bytes = ImageToolbox.encodeBitmap(filtered, format, quality, output)
            Result(filtered.width, filtered.height, bytes)
        } finally {
            if (filtered != null && filtered !== source) filtered.recycle()
            source.recycle()
        }
    }

    private fun apply(context: Context, source: Bitmap, preset: Preset): Bitmap {
        if (preset == Preset.ORIGINAL) return source
        val gpuImage = GPUImage(context)
        return try {
            gpuImage.setFilter(filterFor(preset))
            gpuImage.setImage(source)
            gpuImage.getBitmapWithFilterApplied(source, false)
                ?: error("滤镜渲染失败，设备可能不支持 OpenGL ES 2.0")
        } finally {
            gpuImage.deleteImage()
        }
    }

    private fun filterFor(preset: Preset): GPUImageFilter = when (preset) {
        Preset.ORIGINAL -> GPUImageFilter()
        Preset.GRAYSCALE -> GPUImageGrayscaleFilter()
        Preset.SEPIA -> GPUImageSepiaToneFilter()
        Preset.CONTRAST -> GPUImageContrastFilter(1.35f)
        Preset.BRIGHTNESS -> GPUImageBrightnessFilter(0.10f)
        Preset.SATURATION -> GPUImageSaturationFilter(1.45f)
        Preset.VIGNETTE -> GPUImageVignetteFilter()
        Preset.SKETCH -> GPUImageSketchFilter()
        Preset.TOON -> GPUImageToonFilter()
        Preset.PIXEL -> GPUImagePixelationFilter()
        Preset.EMBOSS -> GPUImageEmbossFilter()
        Preset.SHARPEN -> GPUImageSharpenFilter(0.35f)
    }
}
