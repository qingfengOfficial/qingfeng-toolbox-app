# Round110 阅读器手势验证

本目录包含 Round110 的独立验证源文件，不属于 App 运行时依赖。

- `CurlPanGestureSmoke.kt`：用实际 Legado CurlPan 验证方向、边界、pointer ID、斜向手势门控和取消状态。
- `ComposeRuntimeStubs.kt` / `ReaderTurnDirectionStub.kt`：仅用于没有 Android/Compose SDK 的容器中编译 `IosCurlTurn` 适配类；不是应用运行时代码。

独立核心测试示例：

```bash
kotlinc \
  app/src/main/java/io/legado/app/feature/reader/core/transition/ioscurl/model/CurlModel.kt \
  app/src/main/java/io/legado/app/feature/reader/core/transition/ioscurl/gesture/CurlNavigation.kt \
  app/src/main/java/io/legado/app/feature/reader/core/transition/ioscurl/gesture/CurlPan.kt \
  app/src/main/java/com/toolbox/allinone/reader/ReaderCurlTouchGate.kt \
  tools/round110/CurlPanGestureSmoke.kt \
  -include-runtime -d /tmp/curl-pan-smoke.jar
java -jar /tmp/curl-pan-smoke.jar
```

`test_round110_reader_touch_curl.py` 是清风侧的静态接线回归。完整 Android/Compose 类型编译仍应使用项目 Gradle 构建。
