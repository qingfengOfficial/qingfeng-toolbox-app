from pathlib import Path
root = Path(__file__).resolve().parents[1]
manager = (root / 'app/src/main/java/com/toolbox/allinone/data/backup/BackupRestoreManager.kt').read_text()
ui = (root / 'app/src/main/java/com/toolbox/allinone/ui/screens/BackupRestoreScreen.kt').read_text()
checks = {
    'database restore uses Room transaction': 'db.withTransaction {' in manager,
    'all collection bounds checked before database writes': manager.index('require(cityArray.length() <= 500)') < manager.index('db.withTransaction {'),
    'older supported backup versions are explicitly bounded': 'version in 1..VERSION' in manager,
    'unknown preference files are skipped': 'else -> continue' in manager,
    'note conflicts preserve local when backup is not newer': 'incoming.modifiedAt > local.modifiedAt' in manager,
    'life record conflicts preserve local when backup is not newer': 'incoming.updatedAt > local.updatedAt' in manager,
    'step conflicts merge by higher step count': 'incoming.steps > local.steps' in manager,
    'existing city records are not overwritten': 'it.adcode !in currentCities' in manager,
    'restored alarms are always disabled and get fresh IDs': 'imported.copy(id = safeId, enabled = false)' in manager,
    'preferences staged before DB writes': manager.index('safePreferenceImports += Triple') < manager.index('db.withTransaction {'),
    'preferences imported only after DB transaction': manager.index('safePreferenceImports.forEach') > manager.index('db.withTransaction {'),
    'UI explains conflict policy': '保留本机冲突记录' in ui and '计步取较高值' in ui,
}
for name, ok in checks.items():
    print(('PASS' if ok else 'FAIL') + '  ' + name)
print(f'{sum(checks.values())}/{len(checks)} Round49 static assertions passed')
raise SystemExit(0 if all(checks.values()) else 1)
