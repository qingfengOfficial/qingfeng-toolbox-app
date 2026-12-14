# 清风工具箱 v2.2 — Round88 局域网发现与协议安全整改报告

日期：2026-11-07  
基线：用户提供的清风工具箱 Round87 源码包  
参考源码：用户上传的 `localsend-main.zip`

## 本轮范围

本轮聚焦传输底层第一阶段：LocalSend v2.2 发现报文、多网卡组播监听与发送、网络变化后组播成员刷新、发现服务可重复启动，以及对端 HTTPS 协议识别和防止明文降级。没有宣称本轮已经解决全部局域网快传缺陷，也没有宣称已达到 90 MB/s。

## 实际修改

1. 将发现报文中的协议版本从 `2.0` 修正为 `2.2`。
2. 将发现接口选择从单个 Wi-Fi 接口扩展为当前可用的 Wi-Fi / Ethernet 接口集合，过滤未启动、回环和无 IPv4 LAN 地址的接口。
3. 组播 UDP Socket 在绑定 `53317` 端口前启用地址复用，并针对 `224.0.0.167` 在每个可用 LAN 接口加入组播组。
4. 发送发现公告时逐接口设置 `networkInterface`，并周期刷新组播成员，适应 Wi-Fi / 手机热点 / Ethernet 网络接口变化。
5. 修复显式停止发现后 `started` 状态不复位、导致再次扫描无法启动的问题；通过 generation 标记避免旧 Job 退出时覆盖新 Job 状态。
6. 解析并展示 Peer 声明的 `http` / `https` 协议。对明确声明 HTTPS 的对端，不尝试 HTTP 注册、文件发送、远端应用列表或 APK 下载，避免明文降级。
7. 在设备列表中按非空设备 fingerprint 合并不同 IP 端点，降低多接口重复公告造成的重复设备项。
8. 在公告、README、SECURITY 与审计文档中明确限制；保留 LocalSend 上游许可证副本及来源说明。

## LocalSend 对照与许可证

- 提供的 LocalSend 根目录 `LICENSE` 是 **Apache License 2.0**，不是 GPL-3.0。本轮实际以该文件核对，未把其标注为 GPL。
- 参考上游协议模型：LocalSend v2 的协议版本 `2.2`、IPv4 组播地址 `224.0.0.167`、默认端口 `53317`、发现报文关键字段，以及各网络接口的组播处理方式。
- LocalSend HTTPS 依赖证书指纹固定和双向 TLS，并非将 HTTP URL 简单改为 HTTPS。清风目前没有完整实现证书生成、信任绑定、客户端证书与 mTLS，所以本轮只识别 HTTPS 节点并拒绝明文发送。
- 本轮**没有复制** LocalSend 的 Dart、Rust 或 Android app 源文件；修改以现有 Kotlin 服务和 Compose UI 为基础实现。

## 测试结果

### 本轮专项回归

| 检查项 | 结果 |
|---|---:|
| Round88 多接口发现 / 协议安全断言 | 14/14 通过 |
| Round87 文件传输回归断言 | 27/27 通过 |
| Round87 音乐队列回归断言 | 8/8 通过 |
| Round62 转换与安全回归断言 | 17/17 通过 |
| Round54 公告与 Bug 审计回归断言 | 7/7 通过 |
| Android XML 解析（质量门禁输出） | 151/151 通过 |
| Kotlin 源码静态扫描 | 389 个文件 |
| Compose destination 重复路由 | 0 |
| Android 资源未解析引用 | 0 |
| 质量门禁错误 / 警告 | 0 / 0 |

此前针对全项目的 53 个 Python `test_*.py` 回归脚本已逐个执行通过。当前交付前再次进行全量并发复跑时，工具执行达到 300 秒上限而中止；上表列出的四组专项测试和静态质量门禁随后重新执行，结果全部通过。因此，本报告不把中止的那次批量复跑记成完整测试通过。

### Android 编译 / 设备验证

- 执行命令：`./gradlew :app:compileDebugKotlin --no-daemon`
- 结果：**未能开始 Kotlin 编译**。Gradle Wrapper 下载 Gradle 8.11.1 时，DNS 无法解析项目既有地址 `mirrors.cloud.tencent.com`（`UnknownHostException`）。
- `ANDROID_HOME` 与 `ANDROID_SDK_ROOT` 均未配置，当前环境无可用 Android SDK。
- 未生成 APK；未执行两台真实 Android 设备、热点、同 Wi-Fi、网络切换、后台运行和跨应用 HTTPS 互通测试。
- 项目原 Gradle 镜像 URL 保持不变。

## 尚未完成 / 下一轮建议

1. 实现 LocalSend 兼容的证书生成、证书指纹确认/固定、客户端证书和完整 mTLS，完成后才开放 HTTPS 传输。
2. 增加 IPv6 组播发现与多子网发现；当前发现仍以 IPv4 为主，HTTP `/24` 回退扫描不是完整多网段方案。
3. 在真实设备上验证 Wi-Fi + 热点 + Ethernet 多接口发现、设备离线重连和扫描反复启停。
4. 进行同 Wi-Fi / 热点场景下的大文件、小文件、目录批量传输基准测试；依据实测瓶颈调整缓冲、分块和并发，不能以静态断言推定 90 MB/s。
5. 继续验证 SAF 目录结构、时间戳保留能力、APK split bundle、文本消息及多设备任务的真实端到端行为。

## 交付边界

本轮交付的是 Round88 完整源码归档、SHA-256 校验文件和本报告。静态回归通过不等同于 Android 编译通过或设备验收通过。未能构建 APK 的环境原因如上所述。
