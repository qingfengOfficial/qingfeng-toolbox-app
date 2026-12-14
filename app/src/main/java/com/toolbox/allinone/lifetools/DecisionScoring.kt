package com.toolbox.allinone.lifetools

import org.json.JSONObject
import java.util.Locale

/** Pure, repeatable scoring for the local decision simulator. It structures trade-offs rather than choosing for the user. */
data class DecisionScoreSnapshot(
    val optionA: String,
    val optionB: String,
    val benefitA: Float,
    val benefitB: Float,
    val costA: Float,
    val costB: Float,
    /** 0 means leaning fully toward B; 10 means leaning fully toward A. */
    val preferenceA: Float,
    val scoreA: Float,
    val scoreB: Float
) {
    val difference: Float get() = scoreA - scoreB
    val comparison: String get() = when {
        kotlin.math.abs(difference) < 0.25f -> "两项参考分接近，可以优先比较不可妥协条件与长期影响。"
        difference > 0f -> "按当前输入，A 的参考分较高；请检查代价与前提是否遗漏。"
        else -> "按当前输入，B 的参考分较高；请检查代价与前提是否遗漏。"
    }

    fun toJson(): String = JSONObject()
        .put("schemaVersion", 1)
        .put("optionA", optionA)
        .put("optionB", optionB)
        .put("benefitA", benefitA.toDouble())
        .put("benefitB", benefitB.toDouble())
        .put("costA", costA.toDouble())
        .put("costB", costB.toDouble())
        .put("preferenceA", preferenceA.toDouble())
        .put("scoreA", scoreA.toDouble())
        .put("scoreB", scoreB.toDouble())
        .toString()

    fun summary(): String = buildString {
        append("A「${optionA.ifBlank { "选项 A" }}」参考分 ${format(scoreA)} / 10\n")
        append("B「${optionB.ifBlank { "选项 B" }}」参考分 ${format(scoreB)} / 10\n")
        append(comparison)
        append("\n\n评分口径：收益 50%、代价反向分 25%、个人偏好 25%。分数只反映当前输入，不预测结果，也不替你作决定。")
    }

    private fun format(value: Float): String = String.format(Locale.US, "%.1f", value)

    companion object {
        fun fromJson(raw: String): DecisionScoreSnapshot? = runCatching {
            val json = JSONObject(raw)
            DecisionScoreSnapshot(
                optionA = json.optString("optionA", "选项 A"),
                optionB = json.optString("optionB", "选项 B"),
                benefitA = json.optDouble("benefitA", 5.0).toFloat().coerceIn(0f, 10f),
                benefitB = json.optDouble("benefitB", 5.0).toFloat().coerceIn(0f, 10f),
                costA = json.optDouble("costA", 5.0).toFloat().coerceIn(0f, 10f),
                costB = json.optDouble("costB", 5.0).toFloat().coerceIn(0f, 10f),
                preferenceA = json.optDouble("preferenceA", 5.0).toFloat().coerceIn(0f, 10f),
                scoreA = json.optDouble("scoreA", 0.0).toFloat().coerceIn(0f, 10f),
                scoreB = json.optDouble("scoreB", 0.0).toFloat().coerceIn(0f, 10f)
            )
        }.getOrNull()

        fun calculate(
            optionA: String,
            optionB: String,
            benefitA: Float,
            benefitB: Float,
            costA: Float,
            costB: Float,
            preferenceA: Float
        ): DecisionScoreSnapshot {
            val ba = benefitA.coerceIn(0f, 10f)
            val bb = benefitB.coerceIn(0f, 10f)
            val ca = costA.coerceIn(0f, 10f)
            val cb = costB.coerceIn(0f, 10f)
            val preference = preferenceA.coerceIn(0f, 10f)
            val scoreA = ba * 0.50f + (10f - ca) * 0.25f + preference * 0.25f
            val scoreB = bb * 0.50f + (10f - cb) * 0.25f + (10f - preference) * 0.25f
            return DecisionScoreSnapshot(
                optionA = optionA.trim().ifBlank { "选项 A" },
                optionB = optionB.trim().ifBlank { "选项 B" },
                benefitA = ba,
                benefitB = bb,
                costA = ca,
                costB = cb,
                preferenceA = preference,
                scoreA = scoreA.coerceIn(0f, 10f),
                scoreB = scoreB.coerceIn(0f, 10f)
            )
        }
    }
}
