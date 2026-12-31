# GitHub Actions 构建 arm64-v8a Release APK

本工程只产出 **arm64-v8a 单 64 位 Release APK**。本地 4GB 容器编译大工程容易因内存/时限中断，日常构建与验收使用 GitHub Actions。

- 仓库：`https://github.com/qingfengOfficial/qingfeng-toolbox-app`
- 工作流：`.github/workflows/android-build.yml`
- 产物名：`qingfeng-toolbox-v2.6-arm64-v8a-release`
- 产物文件：`qingfeng-toolbox-v2.6-arm64-v8a-release.apk`、`SHA256SUMS.txt`
- 构建入口：`:app:assembleRelease`（`app/build.gradle.kts` 中的 `reuseDebugKotlinForRelease` 会先编译 debug Kotlin，再把 class 复用到 release）

## 1. 触发方式

- 推送到 `main`，且改动命中 `app/**`、`gradle/**`、`*.gradle.kts`、`gradle.properties`、`.github/workflows/android-build.yml` 时自动触发。
- 手动触发（推荐发版前）：

```bash
export GH_TOKEN=$(cat /home/user/.github-token)
gh workflow run android-build.yml -R qingfengOfficial/qingfeng-toolbox-app --ref main
gh run list -R qingfengOfficial/qingfeng-toolbox-app --limit 5
gh run watch <RUN_ID> -R qingfengOfficial/qingfeng-toolbox-app
```

- 同一分支并发构建会取消上一次未完成的运行（`concurrency.cancel-in-progress: true`）。只改 `README.md` / `THIRD_PARTY_NOTICES.md` 不会触发构建；改 `app/**` 下的 Kotlin 注释也会触发。

## 2. 仓库 Secrets

必须先在仓库 Actions Secrets 配置以下 4 项（与本地 `src/local.properties` 的 release 签名一致，**不要提交到仓库**）：

| Secret | 内容 |
| --- | --- |
| `RELEASE_STORE_BASE64` | `/home/user/.android/qf-release.keystore` 的 Base64（`base64 -w0`，单行） |
| `RELEASE_STORE_PASSWORD` | `RELEASE_STORE_PASSWORD` |
| `RELEASE_KEY_ALIAS` | `RELEASE_KEY_ALIAS`（当前为 `toolbox`） |
| `RELEASE_KEY_PASSWORD` | `RELEASE_KEY_PASSWORD` |

配置/更新（本机从 `src/local.properties` 读取，不打印密码）：

```bash
cd /home/user/Doubao/chats/38458298403296514/src
export GH_TOKEN=$(cat /home/user/.github-token)
gh secret set RELEASE_STORE_BASE64 -R qingfengOfficial/qingfeng-toolbox-app \
  < <(base64 -w0 /home/user/.android/qf-release.keystore)
# 其余 3 项用同样方式从 local.properties 取值后通过 stdin 传给 gh secret set
gh secret list -R qingfengOfficial/qingfeng-toolbox-app
```

> 令牌要求：GitHub OAuth 令牌必须含 `repo` + `workflow` 权限（`.github/workflows/` 默认会被 `.gitignore` 忽略，只有带 `workflow` scope 才能提交工作流）。

## 3. 工作流步骤与关键配置

1. `actions/checkout@v4` 拉源码。
2. `actions/setup-java@v4` 安装 Temurin JDK 17。
3. **Android SDK**：直接使用 `ubuntu-latest` runner 预装的 SDK（`/usr/local/lib/android/sdk`），通过 `find` 定位 `cmdline-tools/*/bin/sdkmanager`，安装 `platforms;android-36` 与 `build-tools;36.0.0`。
4. `gradle/actions/setup-gradle@v4`：`gradle-version: '9.0.0'` + `validate-wrappers: false`，命令直接调用 `gradle`，不走仓库里指向腾讯镜像的 `gradle-wrapper.properties`。
5. **签名准备**：把 `RELEASE_STORE_BASE64` 解码到 `$RUNNER_TEMP/signing/qf-release.keystore`，在仓库根写 `local.properties` 的 `RELEASE_STORE_FILE=$RUNNER_TEMP/signing/qf-release.keystore`；密码/别名通过同名环境变量传入。
6. **构建**：
   ```bash
   gradle :app:assembleRelease --no-daemon --console=plain --stacktrace \
     -Dorg.gradle.jvmargs="-Xmx4g -XX:MaxMetaspaceSize=1g -XX:ReservedCodeCacheSize=256m -Dfile.encoding=UTF-8"
   ```
   `ubuntu-latest` 自带 `/usr/bin/python3` 3.12，满足 `app/build.gradle.kts` 的 Chaquopy `buildPython("/usr/bin/python3")`；无需另装 Python。
7. **校验**：`apksigner verify --print-certs` 校验签名；检查 APK 内 `lib/` 只包含 `arm64-v8a`，出现 `x86`/`x86_64`/`armeabi-v7a` 直接失败；计算 `SHA256SUMS.txt`。
8. `actions/upload-artifact@v4` 上传 APK 与 SHA256（保留 30 天）。

## 4. 下载构建产物

```bash
export GH_TOKEN=$(cat /home/user/.github-token)
gh run download <RUN_ID> -R qingfengOfficial/qingfeng-toolbox-app \
  -n qingfeng-toolbox-v2.6-arm64-v8a-release \
  -D /home/user/Doubao/chats/38458298403296514/github_dist
cd /home/user/Doubao/chats/38458298403296514/github_dist
sha256sum -c SHA256SUMS.txt
ls -lh
```

也可以通过 GitHub 页面 Actions → Build Release APK → 对应运行 → Artifacts 下载（公开仓库下载 artifact 需登录 GitHub；用 API/gh CLI 可用令牌直接下载）。

## 5. 已验证记录与踩坑

- **首次成功**：run `52915953391`（2026-12-31，main）全部步骤 success；产物 `qingfeng-toolbox-v2.6-arm64-v8a-release`，签名校验通过，仅 `lib/arm64-v8a/`。
- **最新成功**：run `52918706109`（2026-12-31，commit `654db61`）`BUILD SUCCESSFUL in 9m 37s`；APK SHA-256 `af515c006ab2807477b183193c1b82726bab19d78a4d90190429abfb458a8f8d`（约 265 MB 显示值），`SHA256SUMS.txt` 已改为相对文件名，解压 artifact 后可直接 `sha256sum -c SHA256SUMS.txt`。
- **踩坑 1：`android-actions/setup-android@v3` 失败**。cmdline-tools 16 移除了 `tools` 包，Action 报 `Warning: Failed to find package 'tools'` 后退出。改用 runner 预装 SDK + 自己定位 `sdkmanager` 安装 platform 36/build-tools 36.0.0。
- **踩坑 2：`gradle/actions/setup-gradle@v4` 报 Wrapper 校验失败** `At least one Gradle Wrapper Jar failed validation`（本地 wrapper jar 非官方标准哈希）。设置 `validate-wrappers: false` 并指定 `gradle-version: '9.0.0'`，命令用 `gradle` 而非 `./gradlew`。
- **踩坑 3：签名配置读取来源**。`app/build.gradle.kts` 的 `RELEASE_STORE_FILE` 只从 `local.properties` 或默认 `release.keystore` 读取，不看同名环境变量；CI 必须写 `local.properties`。密码/别名可来自 `local.properties` 或环境变量。
- **踩坑 4：本地 4GB 容器长时间编译被杀**。本地可临时用 `--no-daemon` + `-Dorg.gradle.jvmargs="-Xmx2560m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=128m"` 跑 `:app:compileDebugKotlin` 做快速静态验证（约 4 分钟）；完整打包交给 GitHub Actions。

## 6. 相关文件

- 工作流：`.github/workflows/android-build.yml`
- 构建脚本：`app/build.gradle.kts`（versionName 2.6 / versionCode 26、`reuseDebugKotlinForRelease`）
- 打包规则：项目根目录 `清风工具箱-打包规则.md`
- 本地构建说明：`BUILD.md`
