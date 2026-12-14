# 清风工具箱 v2.2 · Round98 更新公告

**本轮主题：音乐取链与阅读书源取链彻底分离。**

1. 音乐继续使用音乐模块 `LxJsEngine` + QuickJS 执行音源脚本；本轮没有修改音乐播放取链业务代码。
2. 阅读书源迁移至 Legado Rhino 运行时，使用 `ReaderRhinoEngine`；每个书源独立持有 JS 引擎实例与 `java.put/get` 会话。
3. 搜索 URL、Legado `AnalyzeRule` / `AnalyzeUrl` 普通 JS、嵌套 URL 规则及旧式 JS selector 显式注入阅读引擎。
4. 阅读网络请求由阅读自己的受限 AJAX 桥处理，不调用音乐请求层。
5. 同一书源操作串行，不同书源之间隔离 Rhino 实例、会话和请求状态。

**回归与限制：**本轮 12 组针对性静态回归 202 项通过；Rhino JVM 冒烟 6/6 通过。Android Gradle 编译因指定镜像 DNS 失败未执行到编译阶段，未生成 APK、未做真机验收。Rhino 当前无已验证的任意脚本硬超时中断；具体书源闪退仍需结合设备 Logcat 定位。
