# Round264 · Qf 组件层：按钮与筛选片主题化

日期：2026-12-13
范围：Button / OutlinedButton / TextButton / FilledTonalButton / FilterChip 的共享包装与全量调用点接入
结论：**按钮和筛选片不再固定为 Material3 默认胶囊/8dp；四套主题现在在按钮轮廓、筛选片轮廓上也产生结构差异。**
状态：静态审计通过；按用户要求未跑 Gradle 全量编译，未打包 APK。

## 1. 为什么“组件不行”这个判断是对的

Round263 已经把卡片、顶栏、章节标题、背景和弹窗接入主题 token，但按钮和筛选片仍绕过了主题：

| 组件 | 调用数量 | 之前的行为 |
|---|---:|---|
| `Button` | 141 | Material3 固定胶囊，`ButtonDefaults.shape` 不读主题 |
| `OutlinedButton` | 160 | 同上，固定胶囊 |
| `TextButton` | 413 | 同上，固定胶囊 |
| `FilledTonalButton` | 17 | 同上，固定胶囊 |
| `FilterChip` | 142 | 固定 8dp 小圆角，不读主题 |
| `OutlinedTextField` | 197 | 固定 4dp，不读主题（本轮未做） |
| `Card` / `ElevatedCard` | 70 / 43 | 只跟随 `MaterialTheme.shapes`，不读 `QfCardDefaults` 的描边/阴影/表面（本轮未做） |

根因不是主题色不行，而是 **Material3 的按钮、筛选片、输入框在组件内部写死了自己的 token 形状**，`MaterialTheme.shapes` 改不到它们。没有 Qf 包装层，调用点再多也只会换颜色。

## 2. 组件层改动

新增 `ui/theme/QfButtons.kt`：

- `QfButton`
- `QfOutlinedButton`
- `QfTextButton`
- `QfFilledTonalButton`
- `QfFilterChip`
- `QfButtonDefaults`

包装只覆盖 `shape`，其余 `onClick`、`enabled`、`colors`、`elevation`、`border`、`contentPadding`、`interactionSource`、`content` 全部原样透传。因此现有按钮的颜色、尺寸、点击逻辑不变，只有轮廓跟随主题。

### 2.1 主题形状映射

| 主题 | Button / OutlinedButton / FilledTonalButton / FilterChip | TextButton |
|---|---:|---:|
| 原生 NATIVE | 12dp 小圆角 | 12dp |
| 液态玻璃 GLASS | 胶囊 | 胶囊 |
| iOS | 22dp 大圆角 | 18dp |
| 暖纸 VOYAGE | 6dp 锐角 | 10dp |

这些值来自 `QfShape`，所以用户在主题工作室选择“大圆角 / 小圆角”时，按钮和筛选片也会一起变。

### 2.2 调用点接入

没有手改 800 多处调用，而是用 import alias 统一指向 Qf 包装：

```kotlin
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import com.toolbox.allinone.ui.theme.QfFilledTonalButton as FilledTonalButton
import com.toolbox.allinone.ui.theme.QfFilterChip as FilterChip
```

覆盖结果：

- `Button`：64 个调用文件，64 个已接入。
- `OutlinedButton`：57 个调用文件，57 个已接入。
- `TextButton`：76 个调用文件，76 个已接入。
- `FilterChip`：49 个调用文件，49 个已接入。
- `FilledTonalButton`：7 个调用文件，7 个已接入。
- 屏幕层直接导入 Material3 上述组件的文件：0。
- `ui/theme` 内部的权限说明弹窗、产品空态按钮、成熟度提示按钮也已改为 Qf 组件。

## 3. 主要文件

- `app/src/main/java/com/toolbox/allinone/ui/theme/QfButtons.kt` — 新增 Qf 按钮/筛选片包装与主题形状默认值。
- `app/src/main/java/com/toolbox/allinone/**/*.kt` — 104 + 9 个业务文件的 import alias 迁移。
- `app/src/main/java/com/toolbox/allinone/ui/theme/PermissionExplainDialog.kt` — 权限弹窗按钮改为 QfButton/QfTextButton。
- `app/src/main/java/com/toolbox/allinone/ui/theme/QfProductUi.kt` — 空态重试/主操作改为 QfOutlinedButton/QfFilledTonalButton。
- `app/src/main/java/com/toolbox/allinone/ui/theme/QfFeatureMaturity.kt` — 成熟度提示按钮改为 QfTextButton。
- `tools/audit_component_theme.py` — 新增组件层静态审计。

## 4. 验证

```bash
cd /home/user/Doubao/chats/38458298403296514/src
python3 tools/audit_component_theme.py
```

结果：退出码 0。

```text
通过：Qf 按钮/筛选片包装已定义，四套主题形状分支齐全。
通过：屏幕层不再直接导入 Material3 Button/OutlinedButton/TextButton/FilterChip/FilledTonalButton。
统计：Button 64/64，OutlinedButton 57/57，TextButton 76/76，FilterChip 49/49，FilledTonalButton 7/7
```

```bash
python3 tools/audit_theme_language.py
python3 tools/audit_popup_shapes.py
```

结果：均退出码 0，Round262 弹窗规范与 Round263 主题语言无回归。

```bash
grep -rn "import androidx.compose.material3.Button$..." app/src/main/java/com/toolbox/allinone --include=*.kt | grep -v "ui/theme/QfButtons.kt" | wc -l
```

结果：0。

补充：QfButtons.kt 的参数签名逐项对照了 `material3:1.5.0-alpha18` 源码中的 `Button`、`OutlinedButton`、`TextButton`、`FilledTonalButton`、`FilterChip` 签名；未跑 Gradle，因此这不等于编译通过。

## 5. 未做与风险

- `OutlinedTextField` 197 处仍是 Material3 4dp 默认形状，没有 Qf 输入框包装。
- `Card` 70 处、`ElevatedCard` 43 处仍直接使用 Material 卡片；它们只跟随 `MaterialTheme.shapes`，不读 `QfCardDefaults` 的描边/阴影/半透明表面。
- `IconButton` 353 处仍是 Material 默认圆形；图标按钮本身通常就是圆形，暂不强行改。
- 个别特殊控件显式传了 `shape`（如遥控器圆形键），会保留显式值，这是有意覆盖。
- 没有 Gradle 编译、没有 APK、没有真机逐页截图。最大风险是 Kotlin 类型解析或 Material3 版本差异导致的编译错误；当前静态审计只能证明导入和调用覆盖，不能替代编译器。
- 建议用户允许时补一次 `:app:compileDebugKotlin`，只跑一次增量编译确认。
