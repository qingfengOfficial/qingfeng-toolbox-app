# Round149：重做应用图标

版本 2.5.3 / versionCode 21（含 Round148 的翻页与主题修复）

## 设计

旧图标是「青底 + 三条白弧 + 一个白方块」，属于拼贴：风线是装饰，白块不表达任何东西，缩小到 48dp 只剩一团模糊。

新图标只讲一件事：**这是一只工具箱**。

- **底**：青绿线性渐变 `#00C2B6 → #00A6B4 → #007080`，与 App 主色同族。背景压了两道极淡的白色风带（Alpha 12–16，高斯模糊 80px），避免整块纯色发闷，远看仍是干净的单色底。
- **主体**：白色工具箱剪影。提手是拱形（内孔挖穿）、箱盖与箱体之间留一条青缝、缝上一枚锁扣、箱体一条抽屉线。全部是同一色白，靠负形分结构，不用描边。
- **比例**：画心占画布 54%，四周留白均匀；工具栏图标在 48dp 下仍能看出「提手 + 箱体 + 锁扣」三层关系。

为什么不做「风 + 工具」的组合：两张语义叠在一张小图上，两边都不清楚，上一版就是这么糊掉的。

## 资源

| 文件 | 用途 |
| --- | --- |
| `mipmap-anydpi-v26/ic_launcher.xml`、`ic_launcher_round.xml` | 自适应图标（背景 + 前景） |
| `mipmap-anydpi-v33/…` | 同上，追加 `<monochrome>`，支持 Android 13 主题图标 |
| `mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png` | 传统方形图标 48/72/96/144/192 |
| 同目录 `ic_launcher_round.png` | 传统圆形图标 |
| `drawable/ic_qf_background.xml` | 自适应背景（渐变 shape） |
| `drawable-nodpi/ic_qf_foreground.png` | 自适应前景 432×432，画心压进 66% 安全区 |
| `drawable-nodpi/ic_qf_monochrome.png` | 主题图标单色层 |
| `drawable-nodpi/ic_qf_logo.png` | 启动页 Logo 512×512 |

清单里 `android:icon` 与 `android:roundIcon` 从原来那个单张 `@drawable/ic_qf_launcher` 改成 `@mipmap/ic_launcher` / `@mipmap/ic_launcher_round`。旧的 `ic_qf_launcher.png`、`ic_launcher_fg.png` 已删除；`MainActivity` 启动页改用 `ic_qf_logo`。

## 关于桌面还是机器人图标

这次不再依赖单张 PNG。自适应图标是系统按当前启动器的形状（圆、方、水滴）实时裁的，前景/背景分层，缓存键随资源变化，多数「桌面不刷新」的情况会被系统自己纠正。

如果装完仍显示机器人，说明是启动器的图标缓存没失效，按顺序试：

1. 设置 → 应用 → 清风工具箱 → 存储 → 清除缓存（不是清除数据）；
2. 桌面长按图标 → 编辑/更换图标；
3. 换一次桌面主题或重启桌面进程；
4. 重启手机。

## 验证

- `:app:assembleDebug` 通过，单测 65 个全过
- APK 内已确认包含 `res/mipmap-anydpi-v26/ic_launcher.xml`、`mipmap-anydpi-v33`、五档密度 PNG、`ic_qf_foreground/monochrome/logo`
- 产物：
  - arm64 176,217,215 字节，SHA-256 `52458ca75fc6128c07008ad77ce951e2ebb0c840f6268f81363a323443b93f1a`
  - universal 216,946,053 字节，SHA-256 `f1075b087e081df7b8bf4b84e601cc93a2f2dd00a6cdb837336bda9dbfb4075b`
  - x86_64 182,980,560 字节，SHA-256 `ae8fda8fd6407d641e657779299f75ccc7987510bb786d7ee0093b1822315027`

## 附件

- `src/reports/reference/icon_2_5_3_master.png`：1024 母版
- `src/reports/reference/icon_2_5_3_preview.png`：浅色/深色桌面、圆角/圆形/全幅、48–320px 多尺寸对照