/*
 * FastShare v1 protocol portions adapted from XNova-FastShare
 * (https://github.com/XNova65/XNova-FastShare), Copyright (c) 2026 XNova65.
 * Licensed under the MIT License; see app/src/main/assets/licenses/FASTSHARE_MIT.txt.
 */
package com.toolbox.allinone.filetools.direct

import java.io.InputStream

internal data class DirectFileSpec(
    val id: String,
    val name: String,
    val size: Long,
    val mimeType: String,
    val folder: String? = null,
    val open: () -> InputStream,
)

internal data class DirectOfferFile(
    val id: String,
    val name: String,
    val size: Long,
    val mimeType: String,
    val folder: String? = null,
)

internal data class DirectOffer(
    val senderName: String,
    val senderFingerprint: String?,
    val files: List<DirectOfferFile>,
)

internal data class DirectPeer(
    val deviceId: String,
    val name: String,
    val address: String,
    val port: Int,
    val sessionId: String,
    val certificateFingerprint: String,
    val platform: String? = null,
)

internal data class DirectSession(
    val address: String,
    val port: Int,
    val sessionId: String,
    val certificateFingerprint: String,
    val deviceId: String,
    val displayName: String,
)

internal data class DirectSendResult(
    val success: Boolean,
    val fileCount: Int,
    val bytes: Long,
    val message: String,
)
