package com.toolbox.allinone.life

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import com.toolbox.allinone.ui.theme.QfButton as Button
import com.toolbox.allinone.ui.theme.QfCircularProgressIndicator as CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.basic.MochiTextField


private const val INGREDIENT_SAMPLE = "水、白砂糖、浓缩苹果汁、柠檬酸、维生素C、山梨酸钾"
private const val INCI_SAMPLE = "透明质酸钠\n烟酰胺\n甘油\n水"

private fun fmtPenalty(v: Double): String = String.format(Locale.US, "%.1f", v)

@Composable
fun IngredientScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val engine = remember(context) { IngredientEngine(context) }
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(0) }
    var input by remember { mutableStateOf(INGREDIENT_SAMPLE) }
    var query by remember { mutableStateOf("") }
    var products by remember { mutableStateOf<List<ProductSeed>>(emptyList()) }
    var result by remember { mutableStateOf<IngredientResult?>(null) }
    var inciResults by remember { mutableStateOf<List<InciMatch>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun runAnalyze(text: String) {
        if (text.trim().isEmpty()) {
            error = "请先粘贴配料表"
            return
        }
        loading = true
        error = null
        scope.launch {
            val attempt = runCatching { withContext(Dispatchers.IO) { engine.analyze(text) } }
            loading = false
            attempt.onSuccess {
                result = it
                mode = 0
            }.onFailure {
                error = "分析失败：${it.message ?: "未知错误"}"
            }
        }
    }

    fun runProductSearch() {
        val q = query.trim()
        if (q.isEmpty()) return
        loading = true
        scope.launch {
            val attempt = runCatching { withContext(Dispatchers.IO) { engine.lookupProduct(q) } }
            loading = false
            attempt.onSuccess {
                products = it
                if (it.isEmpty()) error = "种子库未收录「$q」；可直接粘贴包装配料表分析"
            }.onFailure { error = "查库失败：${it.message ?: "未知错误"}" }
        }
    }

    fun runInci() {
        if (input.trim().isEmpty()) {
            error = "请输入中文原料名或 INCI 名"
            return
        }
        error = null
        scope.launch {
            val attempt = runCatching { withContext(Dispatchers.IO) { engine.analyzeInci(input) } }
            attempt.onSuccess { inciResults = it }.onFailure { error = "查询失败：${it.message ?: "未知错误"}" }
        }
    }

    LaunchedEffect(Unit) { runAnalyze(INGREDIENT_SAMPLE) }

    LifePage("配料成分分析", "开源移植 · FoodGuard 种子库 + opencosmetics INCI", onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                LifeCard {
                    LifeRow {
                        LifeChip("食品配料", mode == 0, onClick = { mode = 0; error = null })
                        LifeChip("化妆品 INCI", mode == 1, onClick = { mode = 1; error = null })
                    }
                    if (mode == 0) {
                        LifeRow {
                            MochiTextField(
                                value = query,
                                onValueChange = { query = it },
                                modifier = Modifier.weight(1f),
                                placeholder = "条码 / 产品名（可选）",
                                singleLine = true,
                            )
                            Button(onClick = { runProductSearch() }, enabled = !loading) { Text("查库") }
                        }
                        products.forEach { p ->
                            Button(
                                onClick = {
                                    input = p.ingredients
                                    products = emptyList()
                                    runAnalyze(p.ingredients)
                                },
                                enabled = p.ingredients.isNotBlank() && !loading,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("${p.brand} ${p.name}".trim() + if (p.barcode.isNotBlank()) " · ${p.barcode}" else "")
                            }
                        }
                        MochiTextField(
                            value = input,
                            onValueChange = { input = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = "例：水、白砂糖、浓缩苹果汁、柠檬酸…",
                            singleLine = false,
                            maxLines = 8,
                        )
                        LifeRow {
                            Button(onClick = { runAnalyze(input) }, enabled = !loading, modifier = Modifier.weight(1f)) {
                                if (loading) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text(if (loading) "分析中…" else "分析配料")
                            }
                            Button(onClick = { input = INGREDIENT_SAMPLE; runAnalyze(INGREDIENT_SAMPLE) }, enabled = !loading, modifier = Modifier.weight(0.7f)) {
                                Text("示例")
                            }
                        }
                    } else {
                        MochiTextField(
                            value = input,
                            onValueChange = { input = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = "例：透明质酸钠 / NIACINAMIDE / 烟酰胺",
                            singleLine = false,
                            maxLines = 10,
                        )
                        LifeRow {
                            Button(onClick = { runInci() }, modifier = Modifier.weight(1f)) { Text("解析 INCI") }
                            Button(onClick = { input = INCI_SAMPLE; runInci() }, modifier = Modifier.weight(0.7f)) { Text("示例") }
                        }
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            }

            if (mode == 1) {
                items(inciResults.size) { i ->
                    val m = inciResults[i]
                    LifeCard {
                        Text(m.input, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(m.output, fontWeight = FontWeight.SemiBold)
                        Text(m.direction, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (inciResults.isNotEmpty()) {
                    item {
                        Text("INCI 对照来自 opencosmetics（MIT）的《已使用化妆品原料目录》中文映射；未收录条目保持原文。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                return@LazyColumn
            }

            val data = result
            if (data != null) {
                item {
                    LifeCard {
                        Text("${data.score} 分 · ${data.gradeLabel}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        LifeKeyValue(
                            "扣分明细",
                            "添加剂 ${fmtPenalty(data.additivePenalty)} + 加工度 ${fmtPenalty(data.processingPenalty)}（NOVA ${data.novaGroup}）" +
                                if (data.ruleAdjust > 0) " + 规则兜底 ${fmtPenalty(data.ruleAdjust)}" else "",
                        )
                        LifeKeyValue("识别结果", "添加剂 ${data.additives.size} 种 · 配料共 ${data.items.size} 项 · 未收录 ${data.unknown.size} 项")
                        data.highlights.forEach { h ->
                            Text("• $h", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            "评分仅基于配料表与添加剂/加工度模型，未含营养成分表、食品类别合规或个体健康评估；知识库自标为 SEED 种子数据，仅供筛查参考。",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (data.additives.isNotEmpty()) {
                    item { Text("添加剂明细（按扣分从高到低）", fontWeight = FontWeight.SemiBold) }
                    items(data.additives.size) { i ->
                        val s = data.additives[i]
                        val a = s.additive
                        LifeCard {
                            LifeRow {
                                Text(a.nameZh, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                LifeChip("风险 ${a.riskLevel} · ${a.riskLevelText}", a.riskLevel >= 4, onClick = {})
                            }
                            LifeKeyValue("功能 / 编号", "${a.functionClass.ifBlank { "未分类" }}${if (a.insCode.isBlank()) "" else " · INS ${a.insCode}"}")
                            LifeKeyValue("位置 / 扣分", "第 ${s.order} 位${if (s.depth > 0) "（复合展开 L${s.depth}）" else ""} · ${fmtPenalty(s.penalty)} 分（位置系数 ${fmtPenalty(s.positionFactor)}）")
                            if (a.riskReason.isNotBlank()) Text(a.riskReason, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (data.allergens.isNotEmpty()) {
                    item {
                        LifeCard {
                            Text("检出过敏原", fontWeight = FontWeight.SemiBold)
                            data.allergens.forEach { h ->
                                Text("• ${h.nameZh}：${h.matchedText}", style = MaterialTheme.typography.bodySmall)
                            }
                            Text("仅关键词筛查，可能受加工方式、交叉污染与标签表述影响；过敏人群请以包装原文和医嘱为准。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item { Text("配料逐项识别", fontWeight = FontWeight.SemiBold) }
                items(data.items.size) { i ->
                    val item = data.items[i]
                    LifeCard {
                        LifeRow {
                            Text("${item.order}. ${item.rawText}", fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            LifeChip(item.kind.label, item.kind == IngredientKind.ADDITIVE, onClick = {})
                        }
                        val detail = buildString {
                            if (item.additive != null) append("命中 ${item.additive.nameZh} · ")
                            if (!item.materialCategory.isNullOrBlank()) append("类别 ${item.materialCategory} · ")
                            append("${item.matchMethod} ${(item.confidence * 100).toInt()}%")
                            if (item.depth > 0) append(" · 复合展开 L${item.depth}")
                            if (item.percent != null) append(" · ${item.percent}%")
                        }
                        Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                item {
                    Text(
                        "知识库 ${data.dbVersion} · ${data.dataQuality}｜FoodGuard (MIT) / opencosmetics (MIT) / Open Food Facts (ODbL) 来源见第三方声明。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}