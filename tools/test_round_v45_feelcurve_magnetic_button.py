#!/usr/bin/env python3
"""v45 静态验收：FeelCurve `magnetic-button` 磁吸按钮接入阅读中心主操作。"""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "app/src/main/java/com/toolbox/allinone"
ok = 0
fail = 0


def check(name, cond):
    global ok, fail
    if cond:
        ok += 1
        print(f"  PASS {name}")
    else:
        fail += 1
        print(f"  FAIL {name}")


def read(path):
    return (APP / path).read_text()


comp_path = APP / "feel/FeelCurveMagneticButton.kt"
check("新增 FeelCurveMagneticButton 组件文件", comp_path.exists())
src = comp_path.read_text() if comp_path.exists() else ""

check("导出 QfMagneticButton", "fun QfMagneticButton(" in src)
check("props 含 onClick/enabled/radius/pull/stiffness/damping/hoverScale/glow",
      all(k in src for k in [
          "onClick: () -> Unit", "enabled: Boolean = true", "radius: Dp = 140.dp",
          "pull: Dp = 16.dp", "stiffness: Float = 260f", "damping: Float = 20f",
          "hoverScale: Float = 1.03f", "glow: Boolean = true",
      ]))
check("官方按钮默认 56dp 高 / 32dp 横向内边距 / 999dp 圆角",
      "height: Dp = 56.dp" in src and "PaddingValues(horizontal = 32.dp)" in src
      and "RoundedCornerShape(999.dp)" in src)
check("官方配色常量保留可覆盖", "Color(0xFFF2F0E9)" in src and "Color(0xFF0B0C0E)" in src
      and "Color(0x57C9F45A)" in src and "Color(0xFFC9F45A)" in src)
check("参数夹取 80..220dp / 0..36dp / 60..600 / 6..40 / 1..1.1",
      "radius.coerceIn(80.dp, 220.dp)" in src and "pull.coerceIn(0.dp, 36.dp)" in src
      and "stiffness.coerceIn(60f, 600f)" in src and "damping.coerceIn(6f, 40f)" in src
      and "hoverScale.coerceIn(1f, 1.1f)" in src)
check("吸附曲线含 peakScale = 4/3 * 4^(1/3) 与 falloff 3",
      "val peakScale = 4f / 3f * 4f.pow(1f / 3f)" in src and "ratio.pow(3f)" in src
      and "if (distance >= radius) return MagneticOffset(0f, 0f, 1f)" in src)
check("文字视差比例 0.35", "translationX = x.value * 0.35f" in src and "translationY = y.value * 0.35f" in src)
check("按压缩放 0.98", "pressed -> 0.98f" in src)
check("参数化弹簧按质量 1 换算阻尼比", "stiffnessClamped * 1f" in src and "sqrt(360f * 1f)" in src and "sqrt(320f * 1f)" in src)
check("悬停弹簧 360/24 与光晕弹簧 320/28", "stiffness = 360f" in src and "stiffness = 320f" in src)
check("光晕 220dp 径向渐变 65% 透明并带字段透明度 0.55",
      ".size(220.dp)" in src and "0.65f to Color.Transparent" in src and "0.55f * (1f - offset.ratio)" in src)
check("光晕坐标按 (pointer - x) / scale 反算", "(pointerX - x.value) / scaleAnim.value" in src and "(pointerY - y.value) / scaleAnim.value" in src)
check("位移/缩放/光晕/视差均在 graphicsLayer 或绘制阶段读取",
      "translationX = x.value" in src and "scaleX = scaleAnim.value" in src and "alpha = glowAlpha.value" in src)
check("触屏跳过吸附与光晕但保留按压缩放", "val isTouch = change.type == PointerType.Touch" in src and "if (!isTouch)" in src)
check("离开/失焦/取消结束按压并复位", "PointerEventType.Exit ->" in src and "resetField()" in src and "pressed = false" in src)
check("键盘 Space/Enter 按下不拦截原生 click", "Key.Spacebar || event.key == Key.Enter" in src and "onPreviewKeyEvent" in src and "                false\n            }\n            .semantics" in src)
check("保留 focus-visible 2dp 焦点环", "Modifier.border(2.dp, focusColor, shape)" in src)
check("关闭动效时吸附/缩放/光晕全部归零", "if (!enabled || !motionEnabled)" in src and "x.snapTo(0f)" in src and "scaleAnim.snapTo(1f)" in src and "glowAlpha.snapTo(0f)" in src)
check("无 TODO / console / any", not any(x in src for x in ["TODO", "console.", ": any"]))
check("未引入外部动画库", "motion/react" not in src and "GSAP" not in src)

hub = read("reader/ReaderHubScreen.kt")
check("阅读中心引入 QfMagneticButton", "import com.toolbox.allinone.feel.QfMagneticButton" in hub)
check("书架主操作替换为磁吸按钮", "QfMagneticButton(" in hub and "onClick = { if (continueBook != null) onContinue(continueBook) else onImport() }" in hub)
check("主操作保留继续阅读/导入第一本文案与图标", 'if (continueBook != null) "继续阅读" else "导入第一本"' in hub and "Icons.Default.PlayArrow else Icons.Default.Add" in hub)
check("主操作使用主题主色与 0.34 光晕", "containerColor = MaterialTheme.colorScheme.primary" in hub and "contentColor = MaterialTheme.colorScheme.onPrimary" in hub and "copy(alpha = 0.34f)" in hub)
check("主操作保持 44dp 触控高度与 16dp 横向内边距", "height = 44.dp" in hub and "PaddingValues(horizontal = 16.dp)" in hub)
check("阅读中心仍保留发现新书入口", "发现新书" in hub)
check("未修改文件浏览器", "QfMagneticButton" not in read("filetools/MtFileBrowserUi.kt"))
check("未引入第三方品牌名", not any(b in src + hub for b in ["Voyage", "voyages", "MeloX", "Moodist"]))

print(f"\n{ok}/{ok + fail} passed")
sys.exit(0 if fail == 0 else 1)
