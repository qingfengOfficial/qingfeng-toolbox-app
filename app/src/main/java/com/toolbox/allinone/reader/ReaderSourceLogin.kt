package com.toolbox.allinone.reader

import org.json.JSONArray
import org.json.JSONObject

/** Common Legado loginUi control description, accepting array/object and older field aliases. */
data class ReaderLoginField(
    val name: String,
    val label: String,
    val type: Type,
    val defaultValue: String = "",
    val placeholder: String = "",
    val required: Boolean = false,
    val options: List<String> = emptyList(),
    val action: String = "",
) {
    enum class Type { TEXT, PASSWORD, SELECT, TOGGLE, BUTTON }
}

object ReaderSourceLoginParser {
    fun parse(raw: String?): List<ReaderLoginField> {
        if (raw.isNullOrBlank()) return emptyList()
        val value = runCatching { org.json.JSONTokener(raw).nextValue() }.getOrNull() ?: return emptyList()
        val array = when (value) {
            is JSONArray -> value
            is JSONObject -> value.optJSONArray("fields") ?: value.optJSONArray("items") ?: value.optJSONArray("loginUi")
                ?: JSONArray().also { fields ->
                    value.keys().forEach { key ->
                        val field = value.optJSONObject(key)
                        if (field != null) {
                            val copy = JSONObject(field.toString()).put("name", key)
                            fields.put(copy)
                        }
                    }
                }
            else -> null
        } ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val name = first(item, "name", "key", "id", "value").ifBlank { "field_$index" }.take(80)
                val typeName = first(item, "type", "inputType", "control").lowercase()
                val type = when {
                    typeName.contains("password") || typeName == "pwd" -> ReaderLoginField.Type.PASSWORD
                    typeName.contains("select") || typeName.contains("spinner") -> ReaderLoginField.Type.SELECT
                    typeName.contains("switch") || typeName.contains("toggle") || typeName.contains("checkbox") -> ReaderLoginField.Type.TOGGLE
                    typeName.contains("button") || typeName == "action" -> ReaderLoginField.Type.BUTTON
                    else -> ReaderLoginField.Type.TEXT
                }
                val options = (item.optJSONArray("options") ?: item.optJSONArray("values"))?.let { options ->
                    (0 until options.length()).mapNotNull { i -> options.opt(i)?.toString()?.take(120) }
                }.orEmpty()
                add(ReaderLoginField(
                    name = name,
                    label = first(item, "title", "label", "text", "name").ifBlank { name }.take(120),
                    type = type,
                    defaultValue = first(item, "defaultValue", "value", "default").take(2048),
                    placeholder = first(item, "hint", "placeholder").take(160),
                    required = item.optBoolean("required", false),
                    options = options,
                    action = first(item, "action", "click", "script", "js").take(32 * 1024),
                ))
            }
        }.take(32)
    }

    private fun first(json: JSONObject, vararg keys: String): String =
        keys.firstNotNullOfOrNull { key -> json.opt(key)?.takeUnless { it == JSONObject.NULL }?.toString()?.takeIf(String::isNotBlank) }.orEmpty()
}

/** Structured, serializable summary for each online diagnostic stage. */
data class ReaderSourceDiagnosticStage(
    val name: String,
    val passed: Boolean,
    val detail: String,
)


data class ReaderSourceLoginResult(
    val success: Boolean,
    val message: String,
    val cookieCount: Int,
    val autoRefreshed: Boolean = false,
)
