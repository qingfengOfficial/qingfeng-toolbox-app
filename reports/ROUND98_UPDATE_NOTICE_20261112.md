# 清风工具箱 v2.2 · Round98 更新公告

**本轮重点：音乐与阅读脚本取链彻底分离。**

1. 音乐取链继续使用音乐模块自己的 QuickJS 音源执行链，未改动音乐播放取链业务。
2. 阅读书源 JS 迁移到 Legado Rhino 运行时，每个书源单独创建 JS 引擎与会话。
3. 搜索 URL、Legado 字段规则、目录/章节规则和旧式 JS 规则统一注入阅读引擎，不再调用音乐 QuickJS wrapper。
4. `AnalyzeRule` / `AnalyzeUrl` 增加脚本求值注入接口；阅读业务显式注入，其他兼容调用保留默认路径。
5. 修正阅读器的运行时说明：不再错误宣称 JS 无网络或具备已验证的硬超时中断。

**验证说明：** 静态检查和 Rhino JVM smoke test 结果见 `reports/history/root-legacy/ROUND98_VALIDATION_LOG_20261112.txt`。Android Gradle 编译/设备测试结果以当轮日志为准；未通过的验证不会标记为成功。
