#!/usr/bin/env python3
"""Offline static regression checks for Round52 life-system persistence and interaction flows."""
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parents[1]
ui = (ROOT / "app/src/main/java/com/toolbox/allinone/ui/screens/LifeToolsScreen.kt").read_text(encoding="utf-8")
route = (ROOT / "app/src/main/java/com/toolbox/allinone/ui/QfRoutes.kt").read_text(encoding="utf-8")
main = (ROOT / "app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt").read_text(encoding="utf-8")
catalog = (ROOT / "app/src/main/java/com/toolbox/allinone/lifetools/LifeToolCatalog.kt").read_text(encoding="utf-8")
score = (ROOT / "app/src/main/java/com/toolbox/allinone/lifetools/DecisionScoring.kt").read_text(encoding="utf-8")
checks = []
def check(name: str, passed: bool) -> None:
    checks.append((name, bool(passed)))

check("knowledge base has a dedicated route constant", 'const val LIFE_KNOWLEDGE_BASE = "life_knowledge_base"' in route)
check("knowledge base is reachable from the navigation graph", 'composable(QfRoutes.LIFE_KNOWLEDGE_BASE) { KnowledgeBaseScreen(navController) }' in main)
check("knowledge base is in the life-tool catalog as an implemented feature", 'LifeToolDefinition("knowledge_base"' in catalog and '"life_knowledge_base"' in catalog and 'fun KnowledgeBaseScreen' in ui)
check("knowledge notes persist through the local Room repository", 'LifeToolRepository(context)' in ui and 'repository.byTool(TOOL_KNOWLEDGE)' in ui and 'repository.save(TOOL_KNOWLEDGE' in ui)
check("knowledge payload is versioned and stores body plus tags", all(token in ui for token in ['put("schemaVersion", 1)', 'put("content", draftContent.trim())', 'put("tags", draftTags']))
check("legacy raw-text knowledge records remain readable", 'raw to ""' in ui)
check("knowledge search covers title, body and tags and supports favorite-only filtering", all(token in ui for token in ['record.title.contains(query, true)', 'data.first.contains(query, true)', 'data.second.contains(query, true)', '(!favoritesOnly || record.favorite)']))
check("knowledge cards support edit, favorite toggle and delete confirmation", all(token in ui for token in ['repository.update(existing.copy(title = draftTitle.trim(), payload = payload))', 'favorite = !record.favorite', 'repository.delete(record.id)', 'AlertDialog(', '删除知识卡片？']))
check("time capsule stores encrypted body rather than plaintext", 'withContext(Dispatchers.IO) { LocalSecretBox.encrypt(message.trim()) }' in ui and 'repository.save(TOOL_WISH, title.trim(), encrypted' in ui)
check("locked capsule card does not render decrypted body before unlock", 'if (unlocked) scope.launch' in ui and 'runCatching { LocalSecretBox.decrypt(record.payload) }' in ui and 'withContext(Dispatchers.IO)' in ui)
check("open capsule screen refreshes near unlock time", 'val nextUnlock = records.mapNotNull { it.lockedUntil }.filter { it > now }.minOrNull()' in ui and 'delay(waitMillis)' in ui)
check("capsule refuses blank values and non-future unlock time", 'title.isBlank() -> validationError' in ui and 'message.isBlank() -> validationError' in ui and 'unlockAt <= System.currentTimeMillis()' in ui)
check("DatePicker UTC millis are converted to a local-calendar date", 'private fun localMillisToPickerDate' in ui and 'private fun pickerDateToLocalUnlock' in ui and 'TimeZone.getTimeZone("UTC")' in ui and 'Calendar.DAY_OF_MONTH' in ui)
check("decision scoring normalizes each score to a 0–10 range", 'scoreA.coerceIn(0f, 10f)' in score and 'scoreB.coerceIn(0f, 10f)' in score)
check("decision weights add to one and score inverse cost plus preference", all(token in score for token in ['ba * 0.50f', '(10f - ca) * 0.25f', 'preference * 0.25f', '(10f - preference) * 0.25f']))
check("decision tie handling and non-prescriptive guidance are explicit", 'kotlin.math.abs(difference) < 0.25f' in score and '不替你作决定' in score and '不预测结果' in score)
check("decision history saves and restores complete parameter JSON", 'repository.save(TOOL_DECISION, "${value.optionA} / ${value.optionB}", value.toJson())' in ui and 'DecisionScoreSnapshot.fromJson(record.payload)' in ui and 'aBenefit = restored.benefitA' in ui)
check("timeline order follows event date rather than record creation order", 'events.sortedBy { record -> runCatching { JSONObject(record.payload).optLong("date", record.createdAt) }' in ui)

failed = [name for name, passed in checks if not passed]
for name, passed in checks:
    print(f"{'PASS' if passed else 'FAIL'}  {name}")
print(f"\n{len(checks) - len(failed)}/{len(checks)} Round52 assertions passed.")
if failed:
    sys.exit(1)
print("Static assertions only; Kotlin compilation and device behavior still require an Android build/runtime test.")
