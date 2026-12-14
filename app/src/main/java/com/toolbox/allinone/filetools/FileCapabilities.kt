package com.toolbox.allinone.filetools


/** Central capability table so the UI and conversion engine do not drift apart. */
data class FileConversionOption(
    val extension: String,
    val title: String,
    val description: String,
    val localOnly: Boolean = true,
    val requiresFfmpeg: Boolean = false
)

object FileCapabilities {
    fun conversionOptions(file: FileDescriptor): List<FileConversionOption> = when (file.kind) {
        FileKind.IMAGE -> buildList {
            add(FileConversionOption("jpg", "JPEG", "兼容性高，适合照片"))
            add(FileConversionOption("png", "PNG", "无损，适合图标与截图"))
            add(FileConversionOption("webp", "WebP", "体积更小，适合应用与网页"))
            add(FileConversionOption("pdf", "PDF", "生成单页 PDF"))
        }
        FileKind.PDF -> listOf(
            FileConversionOption("png", "PNG", "导出第一页为图片"),
            FileConversionOption("jpg", "JPEG", "导出第一页为图片"),
            FileConversionOption("zip", "ZIP", "逐页导出 PNG 后打包"),
            FileConversionOption("txt", "TXT", "提取可识别文本")
        )
        FileKind.TEXT, FileKind.HTML, FileKind.MARKDOWN, FileKind.XML -> listOf(
            FileConversionOption("txt", "TXT", "标准化为纯文本"),
            FileConversionOption("pdf", "PDF", "排版为便携文档")
        )
        FileKind.JSON -> listOf(
            FileConversionOption("csv", "CSV", "将对象数组导出为表格"),
            FileConversionOption("txt", "TXT", "标准化为纯文本"),
            FileConversionOption("pdf", "PDF", "排版为便携文档")
        )
        FileKind.CSV -> listOf(
            FileConversionOption("json", "JSON", "导出为对象数组"),
            FileConversionOption("txt", "TXT", "标准化为纯文本"),
            FileConversionOption("pdf", "PDF", "排版为便携文档")
        )
        FileKind.OFFICE -> listOf(
            FileConversionOption("txt", "TXT", "提取文档主要文字"),
            FileConversionOption("pdf", "PDF", "将可提取文字排版为 PDF；复杂版式与图片不保证保留"),
            FileConversionOption("zip", "ZIP", "以 Office 原始压缩包形式保存")
        )
        FileKind.AUDIO -> listOf(
            FileConversionOption("mp3", "MP3", "通用有损音频", requiresFfmpeg = true),
            FileConversionOption("m4a", "M4A", "AAC 音频容器", requiresFfmpeg = true),
            FileConversionOption("wav", "WAV", "PCM 无压缩", requiresFfmpeg = true),
            FileConversionOption("aac", "AAC", "高兼容音频", requiresFfmpeg = true),
            FileConversionOption("flac", "FLAC", "无损音频", requiresFfmpeg = true),
            FileConversionOption("ogg", "OGG", "开放音频容器", requiresFfmpeg = true)
        )
        FileKind.VIDEO -> listOf(
            FileConversionOption("mp4", "MP4", "通用视频容器", requiresFfmpeg = true),
            FileConversionOption("mkv", "MKV", "多轨道容器", requiresFfmpeg = true),
            FileConversionOption("webm", "WebM", "网页视频", requiresFfmpeg = true),
            FileConversionOption("mov", "MOV", "常用剪辑容器", requiresFfmpeg = true),
            FileConversionOption("3gp", "3GP", "兼容部分旧设备", requiresFfmpeg = true),
            FileConversionOption("mp3", "MP3", "提取音轨，兼容性高", requiresFfmpeg = true),
            FileConversionOption("m4a", "M4A", "提取为 AAC 音频容器", requiresFfmpeg = true),
            FileConversionOption("wav", "WAV", "提取为 PCM 无压缩音频", requiresFfmpeg = true),
            FileConversionOption("aac", "AAC", "提取为 AAC 音频流", requiresFfmpeg = true),
            FileConversionOption("flac", "FLAC", "提取为无损音频", requiresFfmpeg = true),
            FileConversionOption("ogg", "OGG", "提取为开放音频格式", requiresFfmpeg = true),
            FileConversionOption("gif", "GIF", "生成低帧率循环动图，建议选取短片段", requiresFfmpeg = true)
        )
        else -> if (file.kind != FileKind.UNKNOWN) {
            listOf(
                FileConversionOption("zip", "ZIP", "将文件打包保存"),
                FileConversionOption("tar", "TAR", "生成标准归档文件")
            )
        } else emptyList()
    }
}
