# Round153 · 四档排版方案与设置分组

- 版本：2.5.8 / versionCode 26（未编译）
- 日期：2026-12-05
- 范围：`ReaderModels.kt`、`ReaderScreen.kt`（排版面板）；未执行 Gradle 构建。

## 1. 依据

技能：`html`（设计对照页规范）。

参考站点：

- Readori（墨读）官网与阅读设置截图——设置页把字号、缩进、字距、行间距、段间距做成同一组滑块，并给出「紧凑 / 标准 / 舒适 / 宽松」档位；界面皮肤与正文分栏。
  <https://readori.com/zh/>
- Readest 自定义文档——线距 1.0–3.0（0.1 步进，中日韩默认 1.6）、段距、字距、首行缩进、两端对齐可开关；手机底部工具栏只放「字体与排版 / 颜色」两个快控。
  <https://readest.com/docs/customization>
- 番茄小说排版说明——官方只给行距档位（小/标准/大/超大）与字号，证明“档位化”比纯滑块更符合普通读者。
  <https://m.oppozhijia.com/wz/914919.html>
- QQ 浏览器阅读模式——行距四档命名为紧凑 1.0 / 舒适 1.2 / 宽松 1.5 / 极宽 2.0。
  <https://product.pconline.com.cn/itbk/top/qa/1995/19953027.html>

结论：专业阅读器把“连续滑块”和“成组档位”并存——先给一个能直接用的档位，再允许手动微调；这也正好解决本项目排版面板“十来个滑块、不知道从哪调”的问题。

## 2. 代码改动

### 2.1 `ReaderLayoutPreset`

`app/src/main/java/com/toolbox/allinone/reader/ReaderModels.kt`

```kotlin
enum class ReaderLayoutPreset(label, fontSizeSp, lineSpacing, paragraphSpacing, horizontalMarginDp) {
    COMPACT("紧凑", 15f, 1.35f, 0.25f, 16f),
    STANDARD("标准", 17f, 1.55f, 0.45f, 22f),
    AIRY("舒适", 18f, 1.80f, 0.55f, 24f),
    LOOSE("宽松", 19f, 2.05f, 0.70f, 26f);
    fun applyTo(preferences: ReaderPreferences): ReaderPreferences
    fun matches(preferences: ReaderPreferences): Boolean   // 0.01 容差
}
```

### 2.2 排版面板

`ReaderScreen.kt` `ReaderSettingsSheet`

- 头部下方新增「排版方案」：四枚等宽胶囊（`Surface` + `weight(1f)`），
  命中项用 `primary` 反色 + 半粗；未命中时下方提示「已手动微调，未套用任何方案」。
- 点击胶囊走 `onChanged(preset.applyTo(preferences))`，一次写入四个字段；
  字号/行距/边距变化已在 `layoutChanged` 判断内，会记下 `restoreReadOffset` 后重排。
- 新增 `ReaderSectionHeader(text)`：3dp 强调条 + 12sp 半粗标题，
  插在「字号与间距」「翻页与交互」「其他」「字体」四处，把原先一长串 `ReaderSettingLabel` 分段。
- 原「字体族」纯文字标题改用 `ReaderSectionHeader("字体")`。

## 3. 验证

- 静态：`ReaderScreen.kt` / `ReaderModels.kt` 括号配平 0/0/0。
- 设计稿：`reports/reference/reader_round153_typography_mock.png`
  （3 屏 @2x：紧凑页 / 宽松页 / 设置面板，含四档方案与分组）。
- 未编译、未打包 APK。

## 4. 后续可做

- 预设记忆到全局默认（`ReaderDefaultPreferencesStore` 已有字段，无需新表）。
- 「导入字体文件」在在线章节仍不生效，需把字体文件缓存成 `Typeface` 后传入 `OnlineChapterPager`。
- 若要更接近 Readori，可在面板底部加「更多设置」二级页，把翻页动画/朗读速度挪进去。

## 5. 追加：面板顺序与设计稿对齐（2.5.9）

- 代码顺序改为「排版方案 → 主题 → 字号与间距 → 版心与对齐 → 字体 → 翻页与交互 → 其他」，
  与 `reader_round153_typography_mock.png` 的第三屏一致；此前「字体」段落在面板末尾。
- 补上「版心与对齐」分组标题，把左右页边距、对齐、段首缩进、页眉页脚归入同一段。
- 对齐由 TextButton 改为胶囊（选中 `primary` 反色 + `onPrimary` 文字），与预设/字体族同一套控件语言。
- 目录面板标题在在线书场景下只保留书名（去掉「· 章节名」）。
