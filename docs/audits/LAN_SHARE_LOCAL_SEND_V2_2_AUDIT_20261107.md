# 局域网快传 / LocalSend v2.2 对照审计（Round88）

日期：2026-11-07  
基线：用户上传的 `localsend-main.zip` 与清风工具箱 Round87 源码包。

## 1. 许可证核对

用户上传的 LocalSend 根目录 `LICENSE` 声明 Apache License 2.0，并非 GPL-3.0。本轮仅对照其协议模型、发现与接口处理方式，没有复制 LocalSend 的 Dart、Rust 或 Android 应用源码；同时在 `third_party/LocalSend-reference/LICENSE` 保留上游许可证文本及来源说明。

## 2. 协议核对结果

- LocalSend 源码中的 `PROTOCOL_VERSION_V2` 为 `2.2`。
- IPv4 组播地址为 `224.0.0.167`，默认 UDP/TCP 端口为 `53317`。
- 发现消息包含 `alias`、`version`、`deviceModel`、`deviceType`、`fingerprint`、`port`、`protocol`、`download`。
- 对端收到组播公告后，以 HTTP(S) `POST /api/localsend/v2/register` 回应；同设备的多网络接口需要分别处理组播。
- LocalSend 的 HTTPS 模式不是“把 URL 换成 https”这么简单：上游客户端将服务端证书 SHA-256 指纹固定，并使用客户端证书进行双向 TLS。清风当前服务仍是 HTTP，因此本轮绝不把 HTTPS 节点降级为明文 HTTP。

## 3. 本轮实际修改

1. 将清风发现报文协议版本从 `2.0` 更正为 `2.2`。
2. 局域网接口枚举从“选择单个 Wi-Fi 接口”扩展为当前可用的 Wi-Fi / Ethernet 接口集合。
3. 组播 Socket 在 bind 前启用 `SO_REUSEADDR`，再加入各 LAN 接口的 `224.0.0.167` 组播组。
4. 公告按每个已加入的接口分别发送；后台周期刷新接口成员关系，适应 Wi-Fi、手机热点及 Ethernet 的切换。
5. 修复 `stopDiscovery()` 不重置启动状态导致后续手动发现失效的问题，并用 generation 防止旧 Job 退出时误清除新 Job 的状态。
6. Peer 记录并展示对端声明的 HTTP / HTTPS 协议。HTTPS 对端可被识别，但当前清风客户端尚未实现证书生成、证书指纹固定与 mTLS，因此发送/应用列表/下载调用会明确拒绝，不进行明文降级。
7. 同一 fingerprint 的多个接口公告在 UI 中合并为一个设备条目，避免用户误选同一设备多次。

## 4. 明确未完成的能力

- 尚未实现 HTTPS 服务端、客户端证书、mTLS 认证和证书轮换。
- 自身接收服务仍使用 HTTP 明文；PIN 是请求鉴权，不是内容加密。
- 当前发现接收仍以 IPv4 为主，未完成 LocalSend 的 IPv6 组播扩展。
- 当前 HTTP 子网扫描回退仅扫描一个 IPv4 `/24`，不覆盖任意子网掩码、多网段和 IPv6。
- 尚未做两台真实 Android 设备、不同路由器、手机热点和网络切换场景测试。

## 5. 验收说明

本轮可执行的是源码静态回归与 XML 解析。设备发现成功率、重连时间、吞吐量、mTLS 互通和后台存活需要真机验证。任何静态断言通过都不等同于 Android 编译通过或设备验收通过。


## 追加状态（Round103，2026-11-20）

当前产品入口已按用户后续要求收敛为一个原生“局域网传输中心”：旧云枢浏览器目录分享不再出现在主导航，历史 cloud_lan_share 路由只作为兼容入口并映射到统一中心；LocalSend 的浏览器链接分享选项在宿主嵌入 UI 中隐藏，实际应用内互传仍待 Flutter AAR 构建与双设备验收。旧 Kotlin 引擎源文件暂留用于迁移审计，不再作为用户入口或静默回退。
