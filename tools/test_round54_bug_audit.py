#!/usr/bin/env python3
"""Regression checks for the Round54 announcement/state consistency audit."""
from collections import Counter
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
app_version = (ROOT / "app/src/main/java/com/toolbox/allinone/core/AppVersion.kt").read_text(encoding="utf-8")
home = (ROOT / "app/src/main/java/com/toolbox/allinone/ui/HomeScreen.kt").read_text(encoding="utf-8")
settings = (ROOT / "app/src/main/java/com/toolbox/allinone/ui/screens/SettingsScreen.kt").read_text(encoding="utf-8")

checks = []
def check(name: str, passed: bool) -> None:
    checks.append((name, bool(passed)))

entries = re.findall(
    r'Announcement\(\s*id\s*=\s*"([^"]+)"\s*,\s*title\s*=\s*"([^"]+)"\s*,\s*date\s*=\s*"(\d{4}-\d{2}-\d{2})"',
    app_version,
)
ids = [entry[0] for entry in entries]
dates = [entry[2] for entry in entries]
check("announcement IDs are unique", len(ids) > 0 and len(ids) == len(set(ids)))
ordered_entries = sorted(entries, key=lambda entry: entry[2], reverse=True)  # Python sort is stable for same-day entries.
check("announcement history sorts newest date first", ").sortedByDescending { it.date }" in app_version and [entry[2] for entry in ordered_entries] == sorted(dates, reverse=True) and ordered_entries[0][0] == ids[0] and dates[0] == max(dates))
check("latest Round88 announcement is first for the current date", ids and ids[0] == "v2_2_round88_lan_discovery_2026_11_07")
check("shared seen-state helper updates version and latest announcement ID", all(token in app_version for token in ["fun markLatestAnnouncementSeen", "putInt(PREF_LAST_SEEN_ANNOUNCEMENT_CODE, CODE)", "ANNOUNCEMENTS.firstOrNull()?.id?.let { editor.putBoolean(it, true) }"]))
check("home dismissal uses shared seen-state helper", "AppVersion.markLatestAnnouncementSeen(prefs)" in home)
check("settings dismissal uses shared seen-state helper", "AppVersion.markLatestAnnouncementSeen(prefs)" in settings)
check("round announcement accurately states build verification limitation", "APK 编译和真机验收尚未完成" in app_version)

failed = [name for name, passed in checks if not passed]
for name, passed in checks:
    print(f"{'PASS' if passed else 'FAIL'}  {name}")
print(f"Round54 bug-audit assertions: {len(checks) - len(failed)}/{len(checks)} passed")
if failed:
    sys.exit(1)
