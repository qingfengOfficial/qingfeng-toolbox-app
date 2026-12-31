package com.toolbox.allinone.life

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import ui.feice.mochi.basic.MochiTextField


private data class OfflineRecipe(
    val title: String,
    val category: String,
    val desc: String,
    val difficulty: Int,
    val calories: Int,
    val ingredients: List<String>,
    val steps: List<String>,
)

private fun loadRecipes(context: android.content.Context): List<OfflineRecipe> {
    val text = context.assets.open("life/howtocook_recipes.json").bufferedReader().use { it.readText() }
    val arr = JSONArray(text)
    val result = ArrayList<OfflineRecipe>(arr.length())
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        result.add(
            OfflineRecipe(
                title = o.optString("title"),
                category = o.optString("category"),
                desc = o.optString("desc"),
                difficulty = o.optInt("difficulty"),
                calories = o.optInt("calories"),
                ingredients = o.optJSONArray("ingredients")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
                steps = o.optJSONArray("steps")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
            )
        )
    }
    return result
}

@Composable
fun RecipeScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val recipes by produceState<List<OfflineRecipe>?>(initialValue = null, context.applicationContext) {
        value = withContext(Dispatchers.IO) { runCatching { loadRecipes(context.applicationContext) }.getOrDefault(emptyList()) }
    }
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("全部") }
    var expanded by remember { mutableStateOf<String?>(null) }
    val categories = remember(recipes) {
        listOf("全部") + (recipes.orEmpty().map { it.category }.filter { it.isNotBlank() }.distinct().sorted())
    }
    val filtered = remember(recipes, query, category) {
        recipes.orEmpty().filter { r ->
            (category == "全部" || r.category == category) &&
                (query.isBlank() || r.title.contains(query.trim(), ignoreCase = true) || r.ingredients.any { it.contains(query.trim(), ignoreCase = true) })
        }
    }

    LifePage("菜谱大全", "内置 HowToCook 离线菜谱", onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LifeCard {
                    MochiTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "搜菜名或食材，如 鸡蛋 / 土豆",
                        singleLine = true,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        categories.forEach { c ->
                            LifeChip(c, selected = category == c, onClick = { category = c })
                        }
                    }
                    Text("离线收录 ${recipes?.size ?: 0} 道菜谱 · 数据来自 Anduin2017/HowToCook（Unlicense）", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (recipes == null) {
                item {
                    LifeCard {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator()
                            Text("正在读取离线菜谱…")
                        }
                    }
                }
            } else if (filtered.isEmpty()) {
                item { Text("没有找到“$query”相关菜谱，换个关键词或分类试试。", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                items(filtered.size) { index ->
                    val r = filtered[index]
                    val isOpen = expanded == r.title
                    LifeCard {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                                Text(r.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${r.category} · 难度 ${"★".repeat(r.difficulty.coerceIn(1, 5))}${"☆".repeat(5 - r.difficulty.coerceIn(1, 5))} · 约 ${r.calories} 千卡", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { expanded = if (isOpen) null else r.title }) { Text(if (isOpen) "收起" else "做法") }
                        }
                        Text(r.desc, style = MaterialTheme.typography.bodySmall, maxLines = if (isOpen) 10 else 3, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (isOpen) {
                            Text("原料", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                            r.ingredients.forEach { Text("· $it", style = MaterialTheme.typography.bodySmall) }
                            Text("步骤", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                            r.steps.forEachIndexed { i, step -> Text("${i + 1}. $step", style = MaterialTheme.typography.bodyMedium) }
                        }
                    }
                }
            }
        }
    }
}