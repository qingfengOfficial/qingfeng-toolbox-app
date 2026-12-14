> **历史文档，已被 Round106 取代。** YunX 已作为 `:feature-yunx` Android Library 嵌入清风工具箱同一 APK，不再需要单独安装或使用此单向外部应用交接方式。

# YunX companion handoff

清风工具箱的“网盘解析”页面通过 Android VIEW 深链将用户主动提交的分享文本交给独立安装的 YunX：

`yunx://resolve?url=<URL-encoded share text>&pwd=<optional code>`

目标包名：`com.yunx.app`

本目录不包含 YunX 的 AGPL-3.0 源码，也不重新打包 YunX。请使用用户提供的 YunX 源码或其官方发布版本，核对来源和许可证后单独安装。若要将来增加回调结果、目录浏览或下载任务 API，需要先在 YunX 侧设计稳定 IPC/API，再分别验证包签名、调用方身份、跨进程数据协议和版本兼容；不能只依赖启动 Activity 的返回值判断解析成功。
