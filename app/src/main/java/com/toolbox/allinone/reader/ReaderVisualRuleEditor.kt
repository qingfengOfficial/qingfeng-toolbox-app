package com.toolbox.allinone.reader

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject

private data class RuleEditorField(val key: String, val title: String, val hint: String = "")
private data class RuleEditorGroup(val id: String, val title: String, val fields: List<RuleEditorField>)

/** Visual Legado rule editor. Raw JSON stays lossless and is still available in the advanced tab. */
@Composable
fun ReaderVisualRuleEditor(
    rawJson: String,
    onRawJsonChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val groups = remember {
        listOf(
            RuleEditorGroup("base", "基本", listOf(
                RuleEditorField("bookSourceName", "书源名称"),
                RuleEditorField("searchUrl", "搜索 URL", "支持 searchUrl / @js / 请求选项"),
                RuleEditorField("exploreUrl", "发现 URL"),
                RuleEditorField("header", "请求头", "JSON 字符串或脚本规则"),
            )),
            RuleEditorGroup("ruleSearch", "搜索", listOf(
                RuleEditorField("bookList", "结果列表规则", "CSS / XPath / JSONPath / @js"),
                RuleEditorField("name", "书名规则"), RuleEditorField("author", "作者规则"),
                RuleEditorField("bookUrl", "书籍地址规则"), RuleEditorField("coverUrl", "封面规则"),
            )),
            RuleEditorGroup("ruleBookInfo", "详情", listOf(
                RuleEditorField("name", "书名规则"), RuleEditorField("author", "作者规则"),
                RuleEditorField("intro", "简介规则"), RuleEditorField("coverUrl", "封面规则"),
                RuleEditorField("tocUrl", "目录页 URL 规则"),
            )),
            RuleEditorGroup("ruleToc", "目录", listOf(
                RuleEditorField("chapterList", "章节列表规则"), RuleEditorField("chapterName", "章节标题规则"),
                RuleEditorField("chapterUrl", "章节地址规则"),
            )),
            RuleEditorGroup("ruleContent", "正文", listOf(
                RuleEditorField("content", "正文内容规则"), RuleEditorField("nextContentUrl", "下一页 URL 规则"),
                RuleEditorField("webJs", "正文脚本规则"),
            )),
            RuleEditorGroup("ruleExplore", "发现", listOf(
                RuleEditorField("bookList", "发现结果列表规则"), RuleEditorField("name", "书名规则"),
                RuleEditorField("author", "作者规则"), RuleEditorField("bookUrl", "书籍地址规则"),
            )),
            RuleEditorGroup("login", "登录", listOf(
                RuleEditorField("loginUrl", "登录脚本 / URL", "支持 @js: / <js>，也支持带 {{字段名}} 的 URL"),
                RuleEditorField("loginCheckJs", "登录状态检查脚本", "返回 true / false 或可识别的状态值"),
                RuleEditorField("loginUi", "登录表单定义", "JSON 数组：text / password / select / toggle / button"),
            )),
        )
    }
    var selectedGroup by remember { mutableStateOf("base") }
    val selected = groups.firstOrNull { it.id == selectedGroup } ?: groups.first()
    val parsed = remember(rawJson) { runCatching { JSONObject(rawJson) }.getOrNull() }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            groups.forEach { group ->
                val active = selectedGroup == group.id
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                ) {
                    TextButton(onClick = { selectedGroup = group.id }) {
                        Text(group.title, color = if (active) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Text(selected.title + "规则", style = MaterialTheme.typography.titleSmall)
        if (parsed == null) {
            Text("当前 JSON 无法解析，请切换到高级 JSON 模式修复语法。", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        } else {
            selected.fields.forEach { field ->
                val value = readField(parsed, selected.id, field.key)
                OutlinedTextField(
                    value = value,
                    onValueChange = { next ->
                        val updated = runCatching { JSONObject(rawJson) }.getOrElse { JSONObject() }
                        writeField(updated, selected.id, field.key, next)
                        onRawJsonChange(updated.toString(2))
                    },
                    label = { Text(field.title) },
                    placeholder = { if (field.hint.isNotBlank()) Text(field.hint) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                    minLines = if (field.key in setOf("loginUi", "header", "webJs", "content") || value.length > 80) 2 else 1,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                )
                if (field.hint.isNotBlank()) Text(field.hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp))
            }
        }
        Text("编辑器保留未识别字段；规则值由书源解析器执行。保存不会自动访问书源网站。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun readField(root: JSONObject, group: String, key: String): String = when (group) {
    "base" -> root.optString(key).takeUnless { it == "null" }.orEmpty()
    "login" -> root.opt(key)?.let { if (it is String) it else it.toString() }.orEmpty()
    else -> root.optJSONObject(group)?.optString(key).takeUnless { it == "null" }.orEmpty()
}

private fun writeField(root: JSONObject, group: String, key: String, value: String) {
    when (group) {
        "base" -> root.put(key, value)
        "login" -> root.put(key, value)
        else -> {
            val child = root.optJSONObject(group) ?: JSONObject().also { root.put(group, it) }
            child.put(key, value)
        }
    }
}
