package com.toolbox.allinone.life

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiTextField


private val kinshipSteps = listOf(
    "F" to "爸爸", "M" to "妈妈", "H" to "丈夫", "W" to "妻子",
    "OB" to "哥哥", "YB" to "弟弟", "OS" to "姐姐", "YS" to "妹妹",
    "S" to "儿子", "D" to "女儿",
)

private val kinshipTable = mapOf(
    "F" to "爸爸 / 父亲", "M" to "妈妈 / 母亲", "H" to "丈夫", "W" to "妻子",
    "S" to "儿子", "D" to "女儿", "OB" to "哥哥", "YB" to "弟弟", "OS" to "姐姐", "YS" to "妹妹",
    "F-F" to "爷爷 / 祖父", "F-M" to "奶奶 / 祖母", "M-F" to "外公 / 外祖父", "M-M" to "外婆 / 外祖母",
    "F-OB" to "伯父 / 大伯", "F-YB" to "叔叔", "F-OS" to "姑妈", "F-YS" to "姑姑",
    "M-OB" to "舅舅", "M-YB" to "舅舅", "M-OS" to "姨妈", "M-YS" to "小姨",
    "F-OB-S" to "堂兄弟", "F-OB-D" to "堂姐妹", "F-YB-S" to "堂兄弟", "F-YB-D" to "堂姐妹",
    "F-OS-S" to "表兄弟", "F-OS-D" to "表姐妹", "F-YS-S" to "表兄弟", "F-YS-D" to "表姐妹",
    "M-OB-S" to "表兄弟", "M-OB-D" to "表姐妹", "M-YB-S" to "表兄弟", "M-YB-D" to "表姐妹",
    "M-OS-S" to "表兄弟", "M-OS-D" to "表姐妹", "M-YS-S" to "表兄弟", "M-YS-D" to "表姐妹",
    "S-S" to "孙子", "S-D" to "孙女", "D-S" to "外孙", "D-D" to "外孙女",
    "S-W" to "儿媳", "D-H" to "女婿", "H-F" to "公公", "H-M" to "婆婆", "W-F" to "岳父", "W-M" to "岳母",
    "OB-W" to "嫂子", "YB-W" to "弟媳", "OS-H" to "姐夫", "YS-H" to "妹夫",
    "OB-S" to "侄子", "YB-S" to "侄子", "OB-D" to "侄女", "YB-D" to "侄女",
    "OS-S" to "外甥", "YS-S" to "外甥", "OS-D" to "外甥女", "YS-D" to "外甥女",
    "H-OB" to "大伯子", "H-YB" to "小叔子", "H-OS" to "大姑子", "H-YS" to "小姑子",
    "W-OB" to "大舅子", "W-YB" to "小舅子", "W-OS" to "大姨子", "W-YS" to "小姨子",
    "F-F-F" to "曾祖父 / 太爷爷", "F-F-M" to "曾祖母 / 太奶奶", "F-M-F" to "曾外祖父",
    "M-F-F" to "外曾祖父", "M-M-M" to "外曾祖母",
)

private val kinshipDirectory = listOf(
    "爷爷" to "爸爸的爸爸", "奶奶" to "爸爸的妈妈", "外公" to "妈妈的爸爸", "外婆" to "妈妈的妈妈",
    "伯父" to "爸爸的哥哥", "叔叔" to "爸爸的弟弟", "姑妈" to "爸爸的姐姐", "姑姑" to "爸爸的妹妹",
    "舅舅" to "妈妈的兄弟", "姨妈" to "妈妈的姐妹", "堂兄弟" to "伯父/叔叔的儿子", "表兄弟" to "姑姑/舅舅/姨妈的儿子",
    "堂姐妹" to "伯父/叔叔的女儿", "表姐妹" to "姑姑/舅舅/姨妈的女儿", "嫂子" to "哥哥的妻子",
    "弟媳" to "弟弟的妻子", "姐夫" to "姐姐的丈夫", "妹夫" to "妹妹的丈夫", "侄子" to "兄弟的儿子",
    "侄女" to "兄弟的女儿", "外甥" to "姐妹的儿子", "外甥女" to "姐妹的女儿", "孙子" to "儿子的儿子",
    "孙女" to "儿子的女儿", "外孙" to "女儿的儿子", "外孙女" to "女儿的女儿", "儿媳" to "儿子的妻子",
    "女婿" to "女儿的丈夫", "公公" to "丈夫的爸爸", "婆婆" to "丈夫的妈妈", "岳父" to "妻子的爸爸",
    "岳母" to "妻子的妈妈", "大伯子" to "丈夫的哥哥", "小叔子" to "丈夫的弟弟", "大姑子" to "丈夫的姐姐",
    "小姑子" to "丈夫的妹妹", "大舅子" to "妻子的哥哥", "小舅子" to "妻子的弟弟", "大姨子" to "妻子的姐姐",
    "小姨子" to "妻子的妹妹", "曾祖父" to "爷爷的爸爸", "曾祖母" to "爷爷的妈妈", "外曾祖父" to "外公的爸爸",
)

private fun kinshipLabel(chain: List<String>): String {
    if (chain.isEmpty()) return "我自己"
    val key = chain.joinToString("-")
    kinshipTable[key]?.let { return it }
    // 简化归约：兄弟姐妹的孩子合并，堂/表兄弟姐妹的孩子归为侄辈
    val last = chain.last()
    val parent = chain.dropLast(1)
    val prefix = parent.joinToString("-")
    kinshipTable[prefix + "-" + last]?.let { return it }
    val readable = chain.joinToString("的") { token -> kinshipSteps.firstOrNull { it.first == token }?.second ?: token }
    return "（简化称谓）$readable 的亲属"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KinshipScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { lifePrefs(context) }
    val savedChain = remember {
        (lifeGetJson(prefs, "kinship_chain")?.optJSONArray("chain")?.let { arr ->
            (0 until arr.length()).map { arr.optString(it) }
        } ?: emptyList())
    }
    val chain = remember { mutableStateListOf<String>().apply { addAll(savedChain) } }
    var query by remember { mutableStateOf("") }
    val result = kinshipLabel(chain)
    val readable = if (chain.isEmpty()) "我" else "我 → " + chain.joinToString(" → ") { token -> kinshipSteps.firstOrNull { it.first == token }?.second ?: token }

    fun persist() {
        val arr = org.json.JSONArray(); chain.forEach { arr.put(it) }
        lifePutJson(prefs, "kinship_chain", org.json.JSONObject().put("chain", arr))
    }

    LifePage("亲戚称谓", "关系链推算与常见称谓词典", onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LifeCard {
                    Text("选择关系链（从“我”出发）", fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        kinshipSteps.forEach { (code, label) ->
                            LifeChip(label, selected = false, onClick = {
                                chain.add(code); persist()
                            })
                        }
                    }
                    Text(readable, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(result, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    LifeRow {
                        TextButton(onClick = { if (chain.isNotEmpty()) { chain.removeAt(chain.lastIndex); persist() } }, enabled = chain.isNotEmpty()) { Text("撤销一步") }
                        OutlinedButton(onClick = { chain.clear(); persist() }) { Text("清空") }
                    }
                    Text("说明：称谓随地域、排行和年龄不同而变化（例如爸爸的哥哥在不同地区可叫伯父/大伯），结果给出普通话常用称呼。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                LifeCard {
                    Text("常见关系速查", fontWeight = FontWeight.SemiBold)
                    MochiTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "搜索称谓或关系，如 舅舅 / 妈妈的哥哥",
                        singleLine = true,
                    )
                }
            }
            val filtered = kinshipDirectory.filter { query.isBlank() || it.first.contains(query.trim()) || it.second.contains(query.trim()) }
            items(filtered.size) { index ->
                val (title, relation) = filtered[index]
                LifeCard {
                    LifeRow {
                        Text(title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(relation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (filtered.isEmpty()) {
                item { Text("没有找到“$query”对应称谓，可尝试缩短关键词。", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}