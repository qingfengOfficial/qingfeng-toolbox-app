package com.toolbox.allinone.filetools

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap

/** 已接收/已发送文件的系统动作：打开、分享给其它应用、复制保存位置。 */
internal object TransferFileActions {
    fun resolveMime(name: String, provided: String = ""): String {
        val clean = provided.trim()
        val weak = clean.isBlank() || clean == "*/*" || clean == "application/octet-stream"
        if (!weak) return clean
        val extension = name.substringAfterLast('.', "").lowercase()
        val guessed = if (extension.isBlank()) "" else
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension).orEmpty()
        return guessed.ifBlank { clean.ifBlank { "*/*" } }
    }

    fun open(context: Context, uriString: String, mimeType: String, name: String): Result<Unit> {
        if (uriString.isBlank()) return Result.failure(IllegalStateException("文件尚未保存，无法打开"))
        val uri = runCatching { Uri.parse(uriString) }.getOrNull()
            ?: return Result.failure(IllegalStateException("文件地址无效，无法打开"))
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, resolveMime(name, mimeType))
                clipData = ClipData.newUri(context.contentResolver, name.ifBlank { "文件" }, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.recoverCatching { error ->
            throw when (error) {
                is ActivityNotFoundException -> IllegalStateException("没有可打开此文件的应用")
                is SecurityException -> IllegalStateException("没有权限访问该文件，可能已被移动或删除")
                else -> error
            }
        }.map { }
    }

    fun share(context: Context, uriString: String, mimeType: String, name: String): Result<Unit> {
        if (uriString.isBlank()) return Result.failure(IllegalStateException("文件尚未保存，无法分享"))
        val uri = runCatching { Uri.parse(uriString) }.getOrNull()
            ?: return Result.failure(IllegalStateException("文件地址无效，无法分享"))
        val label = name.ifBlank { "文件" }
        return runCatching {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = resolveMime(name, mimeType)
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newUri(context.contentResolver, label, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(send, "分享 $label").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }.recoverCatching { error ->
            throw if (error is SecurityException) IllegalStateException("没有权限访问该文件，可能已被移动或删除") else error
        }.map { }
    }
}