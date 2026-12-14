# 云枢 E32 接入核对（Round94）

清风客户端使用独立 `CloudDriveRepository`，不改变 `LanShare` / QF mTLS / QF Resume 的传输协议。

## 地址约束

客户端设置 E32 反向代理的 HTTPS 根地址，例如 `https://drive.example.com`。当前版本不支持服务子路径，也不接受自签或系统不信任证书。公网部署按 E32 README 要求设置精确 Origin，并关闭公开页面 token 注入。

## 鉴权约束

- 客户端使用邮箱+密码登录 `POST /auth/login`，服务器返回 `HttpOnly; SameSite=Lax; Secure` 的 `yunshu_sid`。
- 客户端不读取/保存邮箱密码，只对 Cookie 做 Keystore AES-GCM 加密持久化。
- 写请求明确提供同源 `Origin`，并保持 OkHttp 标准 TLS 证书验证。
- E32 网页端负责注册验证码、人机验证、一次性登录验证码和密码找回；移动端通过外部浏览器打开网页端，不自行伪造 Turnstile token。

## 文件接口映射

- 列表：`GET /files`，响应是文件条目数组。
- 建目录：`POST /files`。
- 改名/移动：`PATCH /files/:id`，客户端发送 `If-Match: <etag>`，遇到 409 时提示刷新并保留服务端冲突保护。
- 删除：`DELETE /files/:id`，服务端永久删除并递归处理目录，前端二次确认。
- 上传：先创建元数据，再 `POST /files/:id/uploads`，按返回的 `uploadId` 调用 `PUT /uploads/:id/parts/:n`，最后 `POST /uploads/:id/complete`。
- 去重：`POST /uploads/check`，仅在当前个人空间中按 SHA-256 命中。
- 下载：`POST /downloads` 建任务；轮询 `GET /downloads/:id`；对 `GET /downloads/:id/content` 使用 Range；每个分段写入私有暂存文件、执行 `FileDescriptor.sync()` 后才 `PATCH /downloads/:id {action:"ack",token}`。

## 与服务端实现的注意事项

`/files` 的普通 GET 返回数组，增量 GET 才返回对象。当前客户端使用完整快照，避免未持久化 revision 游标而漏掉更新。E32 `uploadId` 当前等于文件 ID。E30 文件夹下载会生成 ZIP 快照。服务端 ACK 的 pending token 有有效期，客户端发生异常时不伪造 ACK；重试时重新查询服务端范围。
