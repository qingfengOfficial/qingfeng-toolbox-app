package com.toolbox.allinone.core

data class Announcement(
    val id: String,
    val title: String,
    val date: String,
    val body: String,
)

object AppVersion {
    const val NAME = "2.8"
    const val CODE = 98
    /** 记录"用户上次查看公告时的版本代码"，用于版本更新后只自动弹一次公告 */
    const val PREF_LAST_SEEN_ANNOUNCEMENT_CODE = "last_seen_announcement_code"
    private const val ANNOUNCEMENT_BODY_2026_12_12 = "【界面】\n" +
        "· 首页与默认导航完成四主题深化：原生、液态玻璃、iOS、暖纸；iOS 导航改为分组卡，主界面悬浮任务条跟随主题。\n" +
        "· 四主题动效语言覆盖导航、工具网格、播放器封面、阅读器切页、文件列表与歌单货架。\n" +
        "【清理】\n" +
        "· 垃圾清理新增共享存储已用/可用、扫描覆盖与耗时、安全/复核金额、重点文件、分类占比。\n" +
        "· 新增清理报告预览、复制到剪贴板与系统分享；修复安全/风险 Tab 不过滤分类。\n" +
        "【音乐】\n" +
        "· 音乐平台按 API 隔离内容，补咪咕搜索；热歌、新歌、歌单、榜单与每日推荐扩容。\n" +
        "· 榜单、歌单与歌曲信息展示补足，歌单货架与播放器动效统一到当前主题。\n" +
        "【阅读与视频】\n" +
        "· 阅读器继续补书源兼容、聚合搜索与正文加载稳定性。\n" +
        "· 在线影视与视频播放器合并入口，补视频接口模板与播放进度恢复。\n" +
        "【文件与工具】\n" +
        "· 文件管理器补双窗口浏览、修改时间、文件类型与目录统计。\n" +
        "· 文件快传底层完成迁移；清理页、工具页补空态、错误提示与触控区域。\n" +
        "【修复】\n" +
        "· 修复 iOS 主题导航仍使用玻璃材质、扫描失败无提示、清理报告入口无结果时仍可点。\n" +
        "· 保留 12-09 及更早历史公告，版本号仍为 2.3，详细改动见设置-关于-更新公告。"
    private const val ANNOUNCEMENT_BODY_2026_12_13 = "【iOS】\n" +
        "· iOS 主题改成真正的分组式界面：F2F2F7 分组底、白色 12dp 卡片、0.5dp 发丝线、0dp 阴影。\n" +
        "· 首页改为 34sp 大标题 + 日期 + 工具/收藏/最近三列统计白卡，不再是 Android 渐变 Hero。\n" +
        "· 分类 chip 改为灰色轨道 + 白色选中滑块的 iOS 分段控件；底部导航去掉选中色块，改为系统蓝图标/文字。\n" +
        "· iOS 按钮从 22dp 胶囊改为 14dp 圆角矩形，弹窗 14dp，TextButton 8dp。\n" +
        "【音乐】\n" +
        "· 排行榜改为一次拉 100 首、首屏先显示 20 首、滚到底自动追加 20 首，末尾显示“已到榜尾”。\n" +
        "· 重做排行榜：渐变榜头、平台胶囊、四段分类条、2/1/3 前三领奖台、紧凑歌曲行与音质标。\n" +
        "· 官方榜目录与歌手榜改为横滑卡片，并移到歌曲列表之后，主榜先出现。\n" +
        "【网盘】\n" +
        "· 网盘解析页顶栏移除公告图标，公告入口收拢到主界面与设置，解析页只保留返回、收藏与排序。\n" +
        "【验证】\n" +
        "· 新增 iOS 首页与音乐排行榜两张真实 Compose 截图，截图总数 6 张；:app:updateDebugScreenshotTest 通过。\n" +
        "· 版本号仍为 2.3 / versionCode 93，保留 12-12 及更早历史公告；详细改动见设置-关于-更新公告。"
    const val ANNOUNCEMENT_ID = "v2_8_image_viewer_2026_12_14"
    const val ANNOUNCEMENT_TITLE = "v2.8 全屏看图器"
    private const val ANNOUNCEMENT_BODY_2026_12_14_V28 = "【图片查看】\n" +
        "· 图片预览从卡片内缩略图升级为独立全屏看图页：黑底、单击隐藏工具栏、双指缩放、双击放大、边界回弹。\n" +
        "· 同目录图片可左右切换：底部缩略条点选、两侧箭头翻页，切换时自动重置缩放；单图入口自动退回单图模式。\n" +
        "· 新增旋转 90°、图片信息（像素尺寸、比例、百万像素、格式、大小、长图/全景判定）与「存到相册」。\n" +
        "· 存相册写入 Pictures/清风工具箱，重名自动加 -1、-2，不覆盖已有文件；失败保留原图并明确提示。\n" +
        "· 解码失败不再是空白卡：直接说明「无法解码」，给出系统打开入口；加载中显示进度。\n" +
        "· 文件浏览的图片条目改为真实缩略图，目录里不再是一排相同图标。\n" +
        "· 接入 Coil SVG 解码与系统 ImageDecoder，SVG、GIF/动态 WebP、HEIC/AVIF 按设备能力解码。\n" +
        "【说明】\n" +
        "· 全部在本机完成，不联网、不上传；文件预览、阅读器、PDF 分支的原有行为不变。\n" +
        "· 版本号升到 2.8 / 98，2.7 及更早公告保留。"
    private const val ANNOUNCEMENT_BODY_2026_12_13_V27 = "【加密与哈希】\n" +
        "· 新增「加密与哈希」工具：AES-256-GCM（默认）、AES-256-CBC、3DES、DES、Blowfish 文本加解密，PBKDF2-HMAC-SHA256 12 万次迭代 + 16 字节随机盐，口令用完即清。\n" +
        "· 密文改为自描述信封 QFC1.算法.迭代.salt.iv.密文，解密只凭密文即可还原参数；口令错或密文被改统一提示「口令不正确或密文已损坏」。\n" +
        "· 新增 MD5 / SHA-1 / SHA-256 / SHA-512 / HMAC-SHA256、Base64（标准与 URL-safe）与 Hex 互转，以及选文件的流式四路摘要，大文件不整包读入内存。\n" +
        "· 新增哈希类型识别：按十六进制位长、Base64 解码字节数、bcrypt / Argon2 / \$6\$ / \$1\$ 前缀判断算法，只按格式猜测，不联网反查，也不能证明来源。\n" +
        "· 新增文件加密与解密：QFF1 容器按 256 KB 分块 AES-256-GCM，每块独立随机 IV 与认证标签，流式读写并显示进度；失败会尝试删除写了一半的目标文件。\n" +
        "【阅读】\n" +
        "· 新增本地 CBZ 漫画阅读：只解图片到私有缓存，条目 2000 / 页数 1200 / 单图 24 MB / 总解压 512 MB 四道上限，拦截压缩包路径穿越，损坏包明确报错。\n" +
        "· CBZ 按自然排序（第 2 话排在 第 10 话前）一图一页，复用现有阅读器的翻页、进度与书签；阅读中心显示 CBZ 封面，文件预览只为 .cbz 露出阅读入口。\n" +
        "【图片】\n" +
        "· 图片工具箱接入离线 OCR（Tesseract4Android，不联网）与 12 个 GPUImage 滤镜，图片 EXIF 信息可写入保存。\n" +
        "【说明】\n" +
        "· 版本号由 2.3 升到 2.7，2.4–2.6 的改动在此一并公告，历史公告保留。\n" +
        "· 加密、哈希与漫画阅读全部在本机完成，不做云同步、WebDAV 或任何需要服务器的功能。"
    private const val ANNOUNCEMENT_BODY = "【修复】\n" +
        "· 修复部分桌面尺寸下小组件内容被裁切、文字重叠，强调色不生效。\n" +
        "· 修复文件传输页空状态提示不统一、网盘分享入口跳转异常。\n" +
        "· 修复在线影视片库加载失败无重试、播放器退出后进度丢失。\n" +
        "· 修复首页搜索结果计数错误、空结果无法快速清除筛选。\n" +
        "· 修复歌词匹配后误把歌词平台写成音频音源、歌曲信息被覆盖的问题。\n" +
        "· 修复本地歌曲补封面时误把在线平台写成音源/音质的问题。\n" +
        "【更新】\n" +
        "· 新增 iOS 风格小组件：4×4 大尺寸、按实例强调色、玻璃质感背景。\n" +
        "· 新增播放器画中画、长按 2 倍速、睡眠定时与续播。\n" +
        "· 新增 PDF、Excel、图片工具箱能力，适配文件传输网盘分享。\n" +
        "· 完善音乐歌曲信息：四分区面板、本地音频参数与标签、歌词来源及偏移校准。\n" +
        "· 新增本地音乐信息编辑：标题、歌手、专辑、标签与自定义封面，只改本机显示。\n" +
        "· 关于页改用清风图标；在线影视并入视频播放器，新增视频接口模板批量导入。\n" +
        "· 文件管理器补全修改时间、文件类型与目录统计，列表/网格信息更完整。\n" +
        "· 音乐 API 节点补全能力说明，搜索结果增加详情、平台与音质标签。\n" +
        "· 阅读器兼容旧版扁平书源字段（ruleSearchList / ruleBookInfoIntro 等）。\n" +
        "· 恢复 2.1 / 2.2 历史公告，公告页不再只剩当前版本。\n" +
        "· 优化首页、公告与设置触控区域，统一空态视觉。"
    const val ANNOUNCEMENT = ANNOUNCEMENT_BODY_2026_12_14_V28

    /**
     * Mark the latest notice as seen consistently from both Home and Settings.
     * Keep the app version code and the announcement ID in sync so dismissing
     * the same sheet from different entry points does not re-trigger it.
     */
    fun markLatestAnnouncementSeen(prefs: android.content.SharedPreferences) {
        val editor = prefs.edit().putInt(PREF_LAST_SEEN_ANNOUNCEMENT_CODE, CODE)
        ANNOUNCEMENTS.firstOrNull()?.id?.let { editor.putBoolean(it, true) }
        editor.apply()
    }

    /** 公告历史按日期倒序展示；同一天保持源码中“新公告在前”的稳定顺序。 */
    val ANNOUNCEMENTS = listOf(
        Announcement(
            id = "v2_8_image_viewer_2026_12_14",
            title = "v2.8 全屏看图器",
            date = "2026-12-14",
            body = ANNOUNCEMENT_BODY_2026_12_14_V28,
        ),
        Announcement(
            id = "v2_7_crypto_local_2026_12_13",
            title = "v2.7 本地加密、文件加解密与 CBZ 阅读",
            date = "2026-12-13",
            body = ANNOUNCEMENT_BODY_2026_12_13_V27,
        ),
        Announcement(
            id = "v2_3_ios_music_2026_12_13",
            title = "v2.3 iOS 与音乐榜更新",
            date = "2026-12-13",
            body = ANNOUNCEMENT_BODY_2026_12_13,
        ),
        Announcement(
            id = "v2_3_experience_2026_12_12",
            title = "v2.3 体验增强更新",
            date = "2026-12-12",
            body = ANNOUNCEMENT_BODY_2026_12_12,
        ),
        Announcement(
            id = "v2_3_release_2026_12_09",
            title = "v2.3 修复与功能更新",
            date = "2026-12-09",
            body = ANNOUNCEMENT_BODY,
        ),
        Announcement(
            id = "v2_2_lan_reader_2026_11_12",
            title = "v2.2 阅读与局域网快传",
            date = "2026-11-12",
            body = "【更新】\n" +
                "· 阅读翻页支持点击左右区域、左右滑动和纯滚动三种模式，并按书籍记忆设置。\n" +
                "· 搜索、发现、目录和正文改为独立规则上下文，修复字段脚本丢失来源配置。\n" +
                "· 云枢网盘改为局域网手机共享，同一 Wi-Fi 下可浏览、预览和下载目录。\n" +
                "· 清风快传接入局域网快传协议，保留标准端点与设备审批流程。\n" +
                "【修复】\n" +
                "· 修复长章节页锚点、阅读进度恢复和书签跳转的边界问题。"
        ),
        Announcement(
            id = "v2_2_lan_resume_2026_11_08",
            title = "v2.2 局域网快传与断点续传",
            date = "2026-11-08",
            body = "【更新】\n" +
                "· 双方支持清风扩展且完成证书指纹信任时，启用分块断点续传。\n" +
                "· 单块最大 4 MiB，提交前做完整 SHA-256 校验，目标文件不覆盖。\n" +
                "· 续传 token 通过请求头传递，不写入 URL；会话绑定客户端证书与来源 IP。\n" +
                "· 快传协议 v2.2 标准上传端点保持原语义，不支持扩展的设备继续完整传输。"
        ),
        Announcement(
            id = "v2_2_music_books_2026_10_23",
            title = "v2.2 音乐榜单与书源封面",
            date = "2026-10-23",
            body = "【更新】\n" +
                "· 音乐中心补充排行榜、歌单入口与批量下载。\n" +
                "· 书源封面、分类和详情页字段做兼容增强，改善部分来源缺图与字段错位。\n" +
                "· 统一阅读器与视频中心的加载态、空态和错误提示。"
        ),
        Announcement(
            id = "v2_1_book_source_import_2026_10_18",
            title = "v2.1 书源导入与搜索兼容",
            date = "2026-10-18",
            body = "【更新】\n" +
                "· 支持宽松导入书源 JSON，保留原始字段和未知配置。\n" +
                "· 搜索、目录、正文规则支持常见书源字段映射与 JS 规则。\n" +
                "· 修复部分书源搜索 URL 编码、重定向和空结果处理。\n" +
                "【修复】\n" +
                "· 修复书源分组标签导致的来源筛选错误。"
        ),
    ).sortedByDescending { it.date }
}
