# 清风工具箱音乐模块 Round 3

本轮不升级 Gradle/Kotlin/Compose/Media3 依赖，保持现有镜像配置。

## 核心整改
- 播放器音频页压缩垂直空间，减少必须滚动才能看到控制项的问题。
- 音质切换改为替换当前媒体源，保留播放队列、当前位置、收藏信息和 Mini Player 状态。
- 播放队列持久化保存 coverUrl，恢复队列时同步歌手/封面。
- 在线播放队列统一保留歌曲封面信息。
- 音乐总容器新增全局 Mini Player，并为内容区预留空间。
- Mini Player 增加真实封面和播放进度条。
- 新增下载任务状态流：等待、下载中、完成、失败。
- 新增“下载管理”页面及“我的 → 下载管理”入口。
- 下载任务状态更新使用 StateFlow 原子更新，避免并发下载时状态丢失。
- HTTP 非 2xx 下载请求会明确标记失败。

## 编译验证
尝试使用项目原有 Gradle 8.11.1 wrapper 编译：
`java -cp gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain --no-daemon :app:compileDebugKotlin`

执行环境无法解析项目原有镜像域名 `mirrors.cloud.tencent.com`，因此本轮未得到 Gradle 编译结果；未修改镜像源。
