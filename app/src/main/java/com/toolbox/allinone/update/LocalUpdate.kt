package com.toolbox.allinone.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** 本地更新包的来源，用于在列表里说明「这个 APK 是从哪找来的」。 */
enum class LocalUpdateOrigin(val label: String) {
    UPDATE_CACHE("应用更新缓存"),
    EXTERNAL_FOLDER("手机目录 qingfeng-updates"),
    PICKED_FILE("手动选择"),
}

/** 与已安装版本的关系。 */
enum class LocalUpdateRelation { NEWER, SAME, OLDER, FOREIGN }

/**
 * 一个本地可安装的更新包。
 * [file] 为空表示它来自外部 content:// 且还没复制进应用目录（例如刚选的 SAF 文件）。
 */
data class LocalUpdatePackage(
    val uri: Uri,
    val file: File?,
    val displayName: String,
    val versionName: String,
    val versionCode: Long,
    val sizeBytes: Long,
    val modifiedAt: Long,
    val origin: LocalUpdateOrigin,
    val relation: LocalUpdateRelation,
    val signatureMatches: Boolean = true,
) {
    val installable: Boolean get() = relation != LocalUpdateRelation.FOREIGN && signatureMatches
}

/**
 * 本地更新（R110）：网站/GitHub 更新作为附属渠道，本机已有的 APK 才是第一优先。
 *
 * 设计取舍：
 * - 扫描三处：应用自己的更新缓存（下载完没装成功的）、外部 `qingfeng-updates` 目录（可手动拷入/网盘同步）、
 *   以及用户手动挑的任意 APK；都不需要新增存储权限——外部目录走的是 `getExternalFilesDir`，
 *   想扫系统 Download 目录则在用户授予 MANAGE_EXTERNAL_STORAGE 的老路径上额外尝试，失败静默跳过。
 * - 只认「同一个 applicationId + 同一签名」，别的包一律标 FOREIGN 且不给安装按钮，避免被引导装错包。
 * - 安装仍走系统包安装器（FileProvider + ACTION_VIEW），不申请静默安装，也不做后台自动替换。
 */
object LocalUpdate {

    /** 用户可把 APK 丢进这个目录（外部私有目录，卸载应用会一起清掉）。 */
    const val FOLDER_NAME = "qingfeng-updates"

    private const val MAX_SCAN_FILES = 40

    fun folders(context: Context): List<File> = buildList {
        add(File(context.filesDir, "updates"))
        add(File(context.filesDir, "local_updates"))
        context.getExternalFilesDir(null)?.let { add(File(it, FOLDER_NAME)) }
        // 用户主动放进「下载」目录的情况：有无 MANAGE_EXTERNAL_STORAGE 都先试，读不到就跳过。
        runCatching {
            @Suppress("DEPRECATION")
            val download = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            // 统一布局：Download/清风工具箱/update；旧 qingfeng-updates 继续兼容扫描。
            add(File(download, "清风工具箱/update"))
            add(File(download, FOLDER_NAME))
        }
    }.distinctBy { it.absolutePath }

    /** 扫描本机可用的更新包，按「能否装 + 版本号 + 修改时间」排序。 */
    suspend fun scan(context: Context): List<LocalUpdatePackage> = withContext(Dispatchers.IO) {
        val found = mutableListOf<LocalUpdatePackage>()
        folders(context).forEach { dir ->
            val files = runCatching {
                dir.listFiles { file -> file.isFile && file.name.endsWith(".apk", ignoreCase = true) }
                    ?.sortedByDescending { it.lastModified() }
                    ?.take(MAX_SCAN_FILES)
            }.getOrNull().orEmpty()
            files.forEach { file ->
                val origin = if (dir.absolutePath.startsWith(File(context.filesDir, "updates").absolutePath)) {
                    LocalUpdateOrigin.UPDATE_CACHE
                } else {
                    LocalUpdateOrigin.EXTERNAL_FOLDER
                }
                inspectFile(context, file, origin)?.let { found += it }
            }
        }
        found
            .distinctBy { it.file?.absolutePath ?: it.uri.toString() }
            .sortedWith(
                compareByDescending<LocalUpdatePackage> { it.installable && it.relation == LocalUpdateRelation.NEWER }
                    .thenByDescending { it.versionCode }
                    .thenByDescending { it.modifiedAt }
            )
    }

    /** 解析单个文件；不是本应用的包或解析失败返回 null。 */
    fun inspectFile(context: Context, file: File, origin: LocalUpdateOrigin): LocalUpdatePackage? {
        if (!file.exists() || !file.isFile) return null
        val info = archiveInfo(context, file.absolutePath) ?: return null
        if (info.packageName != context.packageName) return null
        return LocalUpdatePackage(
            uri = runCatching {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            }.getOrElse { Uri.fromFile(file) },
            file = file,
            displayName = file.name,
            versionName = info.versionName ?: "未知",
            versionCode = versionCodeOf(info),
            sizeBytes = file.length(),
            modifiedAt = file.lastModified(),
            origin = origin,
            relation = classify(context, versionCodeOf(info)),
            signatureMatches = signatureMatches(context, info),
        )
    }

    /**
     * 把用户挑的外部 APK 复制进应用私有目录再解析（content:// 不能直接给 PackageManager 读）。
     * 复制失败或不是本应用包时返回 null，调用方给「不是清风工具箱的安装包」提示。
     */
    suspend fun importUri(context: Context, uri: Uri, displayName: String? = null): LocalUpdatePackage? =
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "local_updates").apply { if (!exists()) mkdirs() }
            val safeName = (displayName ?: "picked-${System.currentTimeMillis()}.apk")
                .substringAfterLast('/')
                .take(80)
                .ifBlank { "picked-${System.currentTimeMillis()}.apk" }
            val target = File(dir, if (safeName.endsWith(".apk", true)) safeName else "$safeName.apk")
            val copied = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                } ?: return@withContext null
            }.isSuccess
            if (!copied) {
                runCatching { target.delete() }
                return@withContext null
            }
            inspectFile(context, target, LocalUpdateOrigin.PICKED_FILE)
        }

    fun classify(context: Context, remoteVersionCode: Long): LocalUpdateRelation {
        val current = currentVersionCode(context)
        return when {
            remoteVersionCode > current -> LocalUpdateRelation.NEWER
            remoteVersionCode == current -> LocalUpdateRelation.SAME
            else -> LocalUpdateRelation.OLDER
        }
    }

    fun currentVersionCode(context: Context): Long =
        runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            versionCodeOf(info)
        }.getOrDefault(0L)

    fun statusLabel(pkg: LocalUpdatePackage): String = when {
        !pkg.installable -> if (pkg.relation == LocalUpdateRelation.FOREIGN) "不是本应用安装包" else "签名不一致，无法覆盖安装"
        pkg.relation == LocalUpdateRelation.NEWER -> "可更新 v${pkg.versionName}"
        pkg.relation == LocalUpdateRelation.SAME -> "与当前版本相同，可重装"
        else -> "旧于当前版本（v${pkg.versionName}）"
    }

    /** 交给系统包安装器；返回失败时把原因给 UI。 */
    fun install(context: Context, pkg: LocalUpdatePackage): Result<Unit> = runCatching {
        val file = pkg.file ?: error("安装包文件已不存在，请重新选择")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    /** 需要用户先去系统设置允许「安装未知应用」。 */
    fun needsInstallPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(context: Context) {
        runCatching {
            context.startActivity(
                Intent(
                    android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    private fun archiveInfo(context: Context, path: String): PackageInfo? = runCatching {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        context.packageManager.getPackageArchiveInfo(path, flags)?.also { info ->
            info.applicationInfo?.sourceDir = path
        }
    }.getOrNull()

    private fun versionCodeOf(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }

    /** 覆盖安装要求签名一致；解析不出签名时按「一致」放行，交给系统安装器最终判定。 */
    private fun signatureMatches(context: Context, archive: PackageInfo): Boolean = runCatching {
        val installed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
        }
        val left = signaturesOf(installed) ?: return true
        val right = signaturesOf(archive) ?: return true
        left.contentEquals(right)
    }.getOrDefault(true)

    private fun signaturesOf(info: PackageInfo): ByteArray? {
        val certs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        } ?: return null
        return certs.firstOrNull()?.toByteArray()
    }
}
