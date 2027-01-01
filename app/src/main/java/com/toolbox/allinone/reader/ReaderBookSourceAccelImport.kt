package com.toolbox.allinone.reader

import com.toolbox.allinone.update.GithubAccel
import com.toolbox.allinone.update.GithubAccelProbeCancelledException
import com.toolbox.allinone.update.GithubAccelProbeHub

/** 用户在加速探活弹窗中点了「取消」；与网络失败区分，避免被当成导入失败提示。 */
internal class ReaderBookSourceImportCancelledException : RuntimeException("已取消导入书源")

/** GitHub 文件页（/blob/ 或 /raw/）转成 raw 内容地址；其它地址保持原样，供仓库继续走原地址与镜像回退。 */
internal fun normalizeReaderBookSourceGithubUrl(address: String): String {
    val target = address.trim()
    val match = Regex("^https://github\\.com/([^/]+)/([^/]+)/(?:blob|raw)/([^/]+)/(.+)$", RegexOption.IGNORE_CASE)
        .find(target) ?: return target
    val path = match.groupValues[4].substringBefore('?').substringBefore('#')
    return "https://raw.githubusercontent.com/${match.groupValues[1]}/${match.groupValues[2]}/${match.groupValues[3]}/$path"
}

/**
 * 从远程地址读取书源 JSON。GitHub 地址先弹加速探活弹窗展示各线路延迟并自动选最快线路，
 * 再把排序后的线路交给仓库依次尝试；非 GitHub 地址直接走仓库的原地址 + 镜像回退。
 */
internal suspend fun fetchBookSourceTextFromUrlWithAccel(
    repository: ReaderBookSourceRepository,
    rawUrl: String,
    title: String = "书源加速线路",
    subtitle: String = "导入书源前先探测各加速地址延迟，自动选择最低延迟线路",
): String {
    val target = normalizeReaderBookSourceGithubUrl(rawUrl)
    val preferred = if (GithubAccel.isAccelerable(target)) {
        try {
            GithubAccelProbeHub.probeWithDialog(
                rawUrl = target,
                title = title,
                subtitle = subtitle,
                actionHint = "即将开始导入书源；如需中止请点右侧「取消」。",
            ).map { it.url }
        } catch (cancelled: GithubAccelProbeCancelledException) {
            throw ReaderBookSourceImportCancelledException()
        }
    } else {
        emptyList()
    }
    return repository.fetchImportTextFromUrl(target, preferredUrls = preferred)
}
