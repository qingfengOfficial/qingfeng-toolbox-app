package com.toolbox.allinone.core

import android.os.Build

/**
 * Centralized OS-dependent visual/capability decisions.
 *
 * Android 10/11: conservative surfaces, no RenderEffect blur.
 * Android 12-14: translucent glass layers and RenderEffect-capable paths.
 * Android 15+: edge-to-edge is the default contract for targetSdk 35, so the
 * app keeps content and system-bar colors transparent/controlled explicitly.
 */
data class AndroidUiProfile(
    val api: Int,
    val hasDynamicColor: Boolean,
    val hasBlurRenderEffect: Boolean,
    val useLegacySystemBars: Boolean,
    val edgeToEdgeRecommended: Boolean,
    val supportsTransparentSystemBars: Boolean,
    val prefersOpaqueGlassFallback: Boolean,
    val prefersDenseSpacing: Boolean,
    val supportsPredictiveBack: Boolean,
    val supportsMaterialYou: Boolean,
    val supportsEdgeToEdgeEnforced: Boolean
)

fun androidUiProfile(): AndroidUiProfile {
    val api = Build.VERSION.SDK_INT
    return AndroidUiProfile(
        api = api,
        hasDynamicColor = api >= Build.VERSION_CODES.S,
        hasBlurRenderEffect = api >= Build.VERSION_CODES.S,
        useLegacySystemBars = api < Build.VERSION_CODES.R,
        edgeToEdgeRecommended = api >= Build.VERSION_CODES.R,
        supportsTransparentSystemBars = api >= Build.VERSION_CODES.Q,
        prefersOpaqueGlassFallback = api < Build.VERSION_CODES.S,
        prefersDenseSpacing = api < Build.VERSION_CODES.S,
        supportsPredictiveBack = api >= Build.VERSION_CODES.TIRAMISU,
        supportsMaterialYou = api >= Build.VERSION_CODES.S,
        supportsEdgeToEdgeEnforced = api >= 35
    )
}
