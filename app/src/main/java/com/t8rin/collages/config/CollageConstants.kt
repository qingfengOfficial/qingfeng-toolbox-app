/*
 * ImageToolbox is an image editor for android
 * Copyright (c) 2026 T8RIN (Malik Mukhametzyanov)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 *
 * 清风工具箱 R74 适配：去掉 coil3 依赖，仅保留上游的 Application 上下文持有。
 * 上游源码：T8RIN/ImageToolbox lib/collages（Apache-2.0）。
 */
package com.t8rin.collages.config

import android.app.Application

object CollageConstants {
    const val MAX_IMAGE_COUNT: Int = 100

    internal var context: Application? = null

    fun init(context: Application) {
        this.context = context
    }
}
