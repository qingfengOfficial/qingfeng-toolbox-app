#!/usr/bin/env python3
"""Static regression checks for the weather first-entry/location permission flow."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SCREEN = ROOT / "app/src/main/java/com/toolbox/allinone/ui/screens/WeatherScreenV3.kt"
RESOLVER = ROOT / "app/src/main/java/com/toolbox/allinone/weather/PreciseLocationResolver.kt"

screen = SCREEN.read_text(encoding="utf-8")
resolver = RESOLVER.read_text(encoding="utf-8")

checks = {
    "weather route re-checks on every resume": "Lifecycle.Event.ON_RESUME" in screen,
    "first composition covered when owner already resumed": "currentState.isAtLeast(Lifecycle.State.RESUMED)" in screen,
    "permission check accepts precise or approximate location": (
        "ACCESS_FINE_LOCATION" in screen and "ACCESS_COARSE_LOCATION" in screen
        and "fun hasWeatherLocationPermission()" in screen
    ),
    "system-wide location toggle checked separately": "fun isSystemLocationEnabled()" in screen,
    "permission result starts the same refresh flow": "checkWeatherLocationOnEntry(force = true)" in screen,
    "opening system location settings forces a re-check": (
        "fun openSystemLocationSettings()" in screen
        and "lastLocationEntryCheckAt = 0L" in screen
    ),
    "opening app permission settings forces a re-check": "fun openWeatherAppSettings()" in screen,
    "denied permission can continue with manual city selection": "手动选择城市" in screen,
    "location failure falls back to selected or cached city": (
        "val fallbackCity = city.takeIf(::hasUsableCity) ?: cachedCity?.takeIf(::hasUsableCity)" in screen
    ),
    "first-entry fix gets an in-flow retry": "entry location retry failed" in screen,
    "providers are requested concurrently rather than sequential timeout loops": (
        "requestBestUpdate(manager, providers)" in resolver
        and "private suspend fun requestBestUpdate" in resolver
        and "requestSingleUpdate(manager, provider)" not in resolver
    ),
    "location callbacks are cleaned up": "manager.removeUpdates(this)" in resolver
        and "continuation.invokeOnCancellation" in resolver,
    "weather network requests are single-flight": (
        "var weatherRefreshInFlight by remember" in screen
        and "if (weatherRefreshInFlight) return@launch" in screen
        and "weatherRefreshInFlight = false" in screen
    ),
}

failed = [name for name, ok in checks.items() if not ok]
for name, ok in checks.items():
    print(f"{'PASS' if ok else 'FAIL'}  {name}")
if failed:
    raise SystemExit(f"{len(failed)} weather location regression check(s) failed")
print(f"All {len(checks)} weather location regression checks passed.")
