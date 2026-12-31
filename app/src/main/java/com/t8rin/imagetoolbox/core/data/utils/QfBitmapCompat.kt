package com.t8rin.imagetoolbox.core.data.utils

import android.graphics.Bitmap
import android.os.Build

/**
 * 清风工具箱 R73 兼容工具：对应 ImageToolbox 上游 BitmapUtils 中 getSuitableConfig()/safeConfig 语义，
 * 去掉 coil3 等上游依赖。HARDWARE 位图不可读像素/绘制，这里统一回退 ARGB_8888。
 */
fun getSuitableConfig(): Bitmap.Config = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    Bitmap.Config.ARGB_8888
} else {
    Bitmap.Config.ARGB_8888
}

val Bitmap.safeConfig: Bitmap.Config
    get() = config?.takeIf { it != Bitmap.Config.HARDWARE } ?: Bitmap.Config.ARGB_8888
