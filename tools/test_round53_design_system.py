#!/usr/bin/env python3
"""Static regression checks for Round53 theme-token and rendering performance changes."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
theme = (ROOT / "app/src/main/java/com/toolbox/allinone/ui/theme/Theme.kt").read_text(encoding="utf-8")
glass = (ROOT / "app/src/main/java/com/toolbox/allinone/ui/theme/LiquidGlassIntegration.kt").read_text(encoding="utf-8")
main = (ROOT / "app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt").read_text(encoding="utf-8")

checks = {
    "shared background URI CompositionLocal": "LocalThemeBackgroundUri = staticCompositionLocalOf { \"\" }" in theme,
    "shared background alpha CompositionLocal": "LocalThemeBackgroundAlpha = staticCompositionLocalOf { 0.55f }" in theme,
    "shared glass strength CompositionLocal": "LocalGlassStrength = staticCompositionLocalOf { 1f }" in theme,
    "wallpaper reads reactive tokens": "val uriString = LocalThemeBackgroundUri.current" in theme and "val alpha = LocalThemeBackgroundAlpha.current" in theme,
    "wallpaper no longer keeps stale non-keyed preference values": 'remember { themePrefs(context).getString(ThemeKeys.BACKGROUND_URI' not in theme,
    "glass backdrop no longer keeps stale non-keyed strength": 'remember { themePrefs(context).getFloat(ThemeKeys.GLASS_STRENGTH' not in theme,
    "glass backdrop reads reactive wallpaper tokens": "val backgroundUri = LocalThemeBackgroundUri.current" in theme and "val backgroundAlpha = LocalThemeBackgroundAlpha.current" in theme,
    "global theme filters unrelated preference changes": "if (key == null || key in themePreferenceKeys) preferenceRevision++" in theme,
    "theme invalidation includes wallpaper and glass keys": all(k in theme for k in ("ThemeKeys.BACKGROUND_URI", "ThemeKeys.BACKGROUND_ALPHA", "ThemeKeys.GLASS_STRENGTH")),
    "system animator scale respected": "android.animation.ValueAnimator.areAnimatorsEnabled()" in theme,
    "color scheme memoized": "remember(style, resolvedDark, seed, amoled)" in theme,
    "shape tokens memoized": "remember(storedShape, style)" in theme,
    "typography allocation memoized": "val appTypography = remember {" in theme,
    "glass config uses central strength token": "val strength = LocalGlassStrength.current" in glass,
    "no per-frame full-screen gradient blur": "blur(config.blurRadius * 9)" not in theme and "blur(config.blurRadius * 6)" not in theme,
    "wallpaper blur radius reduced": "Modifier.blur(config.blurRadius * 1.5f)" in theme,
    "motion preference still controls navigation": "val motionEnabled = LocalMotionEnabled.current" in main,
    "native, glass and iOS theme profiles remain distinct": all(x in theme for x in ("ThemeStyle.GLASS", "ThemeStyle.IOS", "ThemeStyle.NATIVE")),
}

failed = [name for name, passed in checks.items() if not passed]
for name, passed in checks.items():
    print(("PASS" if passed else "FAIL") + " - " + name)
print(f"Round53 design-system assertions: {len(checks) - len(failed)}/{len(checks)} passed")
raise SystemExit(1 if failed else 0)
