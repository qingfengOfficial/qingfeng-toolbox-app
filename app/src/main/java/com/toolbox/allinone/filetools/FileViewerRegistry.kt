package com.toolbox.allinone.filetools

enum class FileViewerMode { IMAGE, PDF, MEDIA, TEXT, OFFICE, ARCHIVE, BINARY }

data class FileViewerSpec(
    val mode: FileViewerMode,
    val title: String,
    val actionLabel: String,
    val description: String,
    val searchable: Boolean = false,
    val copyable: Boolean = false,
    val fullscreenPreferred: Boolean = false
)

object FileViewerRegistry {
    fun spec(kind: FileKind): FileViewerSpec = when (kind) {
        FileKind.IMAGE -> FileViewerSpec(FileViewerMode.IMAGE, "图片预览", "查看图片", "支持常见图片格式的本地预览", fullscreenPreferred = true)
        FileKind.PDF -> FileViewerSpec(FileViewerMode.PDF, "PDF 阅读器", "阅读 PDF", "逐页阅读、页码切换和分享", searchable = false)
        FileKind.AUDIO -> FileViewerSpec(FileViewerMode.MEDIA, "音频播放器", "播放音频", "本地播放、进度控制和播放速度")
        FileKind.VIDEO -> FileViewerSpec(FileViewerMode.MEDIA, "视频播放器", "播放视频", "本地播放、缓冲提示和系统级媒体控制", fullscreenPreferred = true)
        FileKind.TEXT, FileKind.JSON, FileKind.CSV, FileKind.XML, FileKind.HTML, FileKind.MARKDOWN ->
            FileViewerSpec(FileViewerMode.TEXT, "文本阅读器", "阅读文本", "显示编码并支持选择、复制与长文本滚动", searchable = true, copyable = true)
        FileKind.OFFICE -> FileViewerSpec(FileViewerMode.OFFICE, "Office 文档", "预览文档", "优先提取正文，同时保留系统 Office 打开入口", searchable = true, copyable = true)
        FileKind.ZIP, FileKind.ARCHIVE ->
            FileViewerSpec(FileViewerMode.ARCHIVE, "归档查看器", "查看归档", "显示归档条目、目录和文件大小")
        FileKind.GZIP -> FileViewerSpec(FileViewerMode.BINARY, "压缩文件", "查看文件", "显示压缩文件基础信息和二进制摘要")
        else -> FileViewerSpec(FileViewerMode.BINARY, "文件预览", "查看文件", "显示文件基础信息和安全的二进制摘要", copyable = true)
    }

    fun spec(file: FileDescriptor): FileViewerSpec {
        if (file.kind == FileKind.OFFICE) {
            return when (file.extension.lowercase()) {
                "docx" -> FileViewerSpec(FileViewerMode.OFFICE, "DOCX 阅读器", "阅读 DOCX", "离线提取正文与基础表格文本，复杂版式保留系统 Office 打开入口", searchable = true, copyable = true)
                "odt" -> FileViewerSpec(FileViewerMode.OFFICE, "ODT 阅读器", "阅读 ODT", "离线提取正文，复杂版式保留系统应用打开入口", searchable = true, copyable = true)
                "xlsx", "pptx", "ods", "odp" -> FileViewerSpec(FileViewerMode.OFFICE, "Office 文档", "预览文档", "优先提取文本内容，同时保留系统 Office 打开入口", searchable = true, copyable = true)
                else -> FileViewerSpec(FileViewerMode.BINARY, "系统打开", "系统打开", "旧版 Office 二进制格式不内置解析，请交给系统文档应用处理")
            }
        }
        return spec(file.kind)
    }

    fun mode(kind: FileKind): FileViewerMode = spec(kind).mode
}
