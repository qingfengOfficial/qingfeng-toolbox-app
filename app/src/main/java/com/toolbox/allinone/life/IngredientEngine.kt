package com.toolbox.allinone.life

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import org.json.JSONObject

enum class IngredientKind(val label: String) {
    ADDITIVE("食品添加剂"),
    RAW("普通原料"),
    UNKNOWN("未收录"),
}

data class AdditiveRecord(
    val id: Int,
    val nameZh: String,
    val insCode: String,
    val functionClass: String,
    val riskLevel: Int,
    val defaultPenalty: Double,
    val riskReason: String,
    val populationFlags: String,
    val isIllegal: Boolean,
) {
    val riskLevelText: String
        get() = when (riskLevel) {
            1 -> "极低"
            2 -> "低"
            3 -> "中"
            4 -> "较高"
            else -> "高"
        }
}

data class IngredientItem(
    val order: Int,
    val rawText: String,
    val normalized: String,
    val kind: IngredientKind,
    val additive: AdditiveRecord? = null,
    val materialCategory: String? = null,
    val allergenCode: String? = null,
    val matchMethod: String = "M7",
    val confidence: Double = 0.0,
    val depth: Int = 0,
    val percent: Double? = null,
)

data class AllergenHit(
    val code: String,
    val nameZh: String,
    val matchedText: String,
    val matchedWord: String,
)

data class ScoredAdditive(
    val additive: AdditiveRecord,
    val rawText: String,
    val order: Int,
    val depth: Int,
    val positionFactor: Double,
    val penalty: Double,
)

data class IngredientResult(
    val score: Int,
    val grade: String,
    val gradeLabel: String,
    val additivePenalty: Double,
    val processingPenalty: Double,
    val ruleAdjust: Double = 0.0,
    val additives: List<ScoredAdditive>,
    val items: List<IngredientItem>,
    val allergens: List<AllergenHit>,
    val novaGroup: Int,
    val novaMarkers: List<String>,
    val unknown: List<String>,
    val classOnly: List<String>,
    val highlights: List<String>,
    val dbVersion: String,
    val dataQuality: String,
)

data class ProductSeed(
    val barcode: String,
    val name: String,
    val brand: String,
    val ingredients: String,
    val novaGroup: Int,
)

data class InciMatch(
    val input: String,
    val output: String,
    val direction: String,
)

/**
 * R79：直接使用 qjngbac/FoodGuard 1.0.8+9（MIT，仓库 qjngbac/FoodGuard）打包的离线知识库，并移植其核心配料解析、
 * 添加剂匹配、AP 扣分、NOVA 分类与过敏原检测逻辑（Kotlin 版），同时接入
 * AndyZhuang/opencosmetics（MIT）的《已使用化妆品原料目录》中文名↔INCI 映射。
 *
 * 边界：FoodGuard 1.0.8 数据库自标为 SEED 种子数据，未逐条与 GB 2760-2024 / JECFA / IARC
 * 官方原文核对；本页输出仅作配料筛查参考，不构成食品安全或医疗结论。
 */
class IngredientEngine(context: Context) {
    private val appContext = context.applicationContext
    @Volatile private var loaded: Loaded? = null
    @Volatile private var inciZhToEn: Map<String, String>? = null
    @Volatile private var inciEnToZh: Map<String, String>? = null

    private data class RawMaterial(val keyword: String, val category: String, val allergenCode: String?)
    private data class AllergenDef(val code: String, val nameZh: String, val aliases: List<String>)
    private data class NovaMarker(val keyword: String, val weight: Double)

    private data class Loaded(
        val additives: List<AdditiveRecord>,
        val additivesById: Map<Int, AdditiveRecord>,
        val nameIndex: Map<String, AdditiveRecord>,
        val aliasIndex: Map<String, AdditiveRecord>,
        val saltIndex: Map<String, AdditiveRecord>,
        val rawMaterials: List<RawMaterial>,
        val allergens: List<AllergenDef>,
        val novaMarkers: List<NovaMarker>,
        val dbVersion: String,
        val dataQuality: String,
    )

    private fun ensureLoaded(): Loaded {
        loaded?.let { return it }
        synchronized(this) {
            loaded?.let { return it }
            val dbFile = File(appContext.filesDir, "foodguard_r79_20261001_2.db")
            if (!dbFile.exists() || dbFile.length() == 0L) {
                appContext.assets.open("life/foodguard.db").use { input ->
                    FileOutputStream(dbFile).use { output -> input.copyTo(output) }
                }
            }
            val db = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
            val additives = ArrayList<AdditiveRecord>()
            val rawMaterials = ArrayList<RawMaterial>()
            val allergens = ArrayList<AllergenDef>()
            val novaMarkers = ArrayList<NovaMarker>()
            // 别名表要在 try 外使用（加载后建 aliasIndex），提前到这里声明
            val aliases = ArrayList<Pair<Int, String>>()
            var version = "20261001-2"
            var quality = "SEED（种子数据，未经官方原文逐条核对）"
            try {
                db.rawQuery("SELECT key, value FROM knowledge_meta", null).use { c ->
                    while (c.moveToNext()) {
                        when (c.getString(0)) {
                            "knowledge_version" -> version = c.getString(1) ?: version
                            "data_quality" -> quality = c.getString(1) ?: quality
                        }
                    }
                }
                db.rawQuery(
                    "SELECT id, ins_code, name_zh, function_class, risk_level, default_penalty, risk_reason_zh, population_flags, is_illegal FROM additive ORDER BY id",
                    null,
                ).use { c ->
                    while (c.moveToNext()) {
                        additives.add(
                            AdditiveRecord(
                                id = c.getInt(0),
                                insCode = if (c.isNull(1)) "" else c.getString(1),
                                nameZh = c.getString(2).orEmpty(),
                                functionClass = if (c.isNull(3)) "" else c.getString(3),
                                riskLevel = c.getInt(4),
                                defaultPenalty = c.getDouble(5),
                                riskReason = if (c.isNull(6)) "" else c.getString(6),
                                populationFlags = if (c.isNull(7)) "" else c.getString(7),
                                isIllegal = c.getInt(8) != 0,
                            ),
                        )
                    }
                }
                db.rawQuery("SELECT additive_id, alias FROM additive_alias", null).use { c ->
                    while (c.moveToNext()) aliases.add(c.getInt(0) to (c.getString(1) ?: ""))
                }
                db.rawQuery("SELECT keyword, category, allergen_code FROM raw_material", null).use { c ->
                    while (c.moveToNext()) {
                        rawMaterials.add(
                            RawMaterial(
                                keyword = c.getString(0).orEmpty(),
                                category = c.getString(1).orEmpty(),
                                allergenCode = if (c.isNull(2)) null else c.getString(2),
                            ),
                        )
                    }
                }
                db.rawQuery("SELECT code, name_zh, aliases FROM allergen", null).use { c ->
                    while (c.moveToNext()) {
                        allergens.add(
                            AllergenDef(
                                code = c.getString(0).orEmpty(),
                                nameZh = c.getString(1).orEmpty(),
                                aliases = (c.getString(2) ?: "").split(',').map { it.trim() }.filter { it.isNotEmpty() },
                            ),
                        )
                    }
                }
                db.rawQuery("SELECT keyword, weight FROM nova_marker", null).use { c ->
                    while (c.moveToNext()) novaMarkers.add(NovaMarker(c.getString(0).orEmpty(), c.getDouble(1)))
                }
            } finally {
                db.close()
            }

            val byId = additives.associateBy { it.id }
            val nameIndex = HashMap<String, AdditiveRecord>()
            val aliasIndex = HashMap<String, AdditiveRecord>()
            val saltIndex = HashMap<String, AdditiveRecord>()
            for (a in additives) {
                val nk = normalizeKey(a.nameZh)
                if (nk.isNotEmpty()) nameIndex.putIfAbsent(nk, a)
                for (salt in listOf("酸钠", "酸钾", "酸钙", "酸镁", "酸铵", "酸锌")) {
                    if (a.nameZh.endsWith(salt) && a.nameZh.length > salt.length) {
                        saltIndex.putIfAbsent(normalizeKey(a.nameZh.dropLast(2) + "酸"), a)
                    }
                }
            }
            for ((id, alias) in aliases) {
                val a = byId[id] ?: continue
                val k = normalizeKey(alias)
                if (k.isNotEmpty()) aliasIndex.putIfAbsent(k, a)
            }
            val result = Loaded(
                additives = additives,
                additivesById = byId,
                nameIndex = nameIndex,
                aliasIndex = aliasIndex,
                saltIndex = saltIndex,
                rawMaterials = rawMaterials,
                allergens = allergens,
                novaMarkers = novaMarkers,
                dbVersion = version,
                dataQuality = quality,
            )
            loaded = result
            return result
        }
    }

    fun analyze(rawInput: String): IngredientResult {
        val data = ensureLoaded()
        val cleaned = cleanIngredientsText(rawInput)
        val parsed = parseIngredients(cleaned)
        val items = parsed.map { matchIngredient(it, data) }

        val additives = items.filter { it.kind == IngredientKind.ADDITIVE && it.additive != null }
        val classOnly = classOnlyNames(items)
        var itemSum = 0.0
        val scored = ArrayList<ScoredAdditive>()
        for (item in additives) {
            val a = item.additive ?: continue
            val factor = positionFactor(item)
            val p = a.defaultPenalty * factor
            itemSum += p
            scored.add(ScoredAdditive(a, item.rawText, item.order, item.depth, factor, p))
        }
        scored.sortByDescending { it.penalty }
        val distinctIds = additives.mapNotNull { it.additive?.id }.toSet()
        val n = distinctIds.size
        val scaled = itemSum * countFactor(n)
        val stacking = stackingPenalty(additives)
        val mixed = hasMixedSweeteners(additives)
        var shared = (scaled - itemSum) + stacking + (if (mixed) 2.0 else 0.0) + classOnly.size * 2.0
        var ap = itemSum + shared
        if (ap > 70.0) {
            shared -= (ap - 70.0)
            ap = 70.0
        }
        if (shared < 0.0) shared = 0.0
        val risk4 = additives.filter { (it.additive?.riskLevel ?: 0) == 4 }
        val risk5 = additives.filter { (it.additive?.riskLevel ?: 0) == 5 }
        val risk4Count = risk4.size
        val risk5Count = risk5.size
        val risk4InTop = risk4.any { it.order <= 5 }

        val nova = classifyNova(items, data)
        var pp = when (nova.first) {
            1 -> 0.0
            2 -> 2.0
            3 -> 6.0
            else -> 12.0
        }
        if (items.size >= 20) pp += 3.0
        if (pp > 15.0) pp = 15.0

        val rawScore = (100.0 - (ap + pp)).roundToInt().coerceIn(0, 100)
        var score = rawScore
        val hasRisk3Plus = additives.any { (it.additive?.riskLevel ?: 0) >= 3 }
        var grade = when {
            score < 40 -> "D"
            score < 60 -> "C"
            score < 75 -> "B-"
            score >= 90 && ap <= 3.0 && !hasRisk3Plus && nova.first <= 2 -> "A"
            else -> "B"
        }
        if (risk5Count > 0) {
            grade = "D"
        } else if (ap >= 25.0 || risk4InTop || risk4Count >= 2) {
            grade = worseOf(grade, "C")
        } else if (risk4Count >= 1 || bMinusTrigger(items)) {
            grade = worseOf(grade, "B-")
        }
        // 硬规则降档后把分数压进同档，避免“D 级却显示 77 分”的自相矛盾（沿用 FoodGuard 兜底逻辑）。
        if (grade == "D" && score >= 40) score = 35
        if (grade == "C" && score >= 60) score = 55
        if (grade == "B-" && score >= 75) score = 74
        val ruleAdjust = (rawScore - score).coerceAtLeast(0).toDouble()

        val allergens = detectAllergens(items, data)
        val unknown = items.filter { it.kind == IngredientKind.UNKNOWN }.map { it.rawText }
        val highlights = buildList {
            if (risk5Count > 0) add("检出 ${risk5Count} 种高风险/禁用关注物质，不建议食用。")
            if (risk4Count > 0) add("检出 ${risk4Count} 种较高关注度添加剂；国标限范围内使用，儿童、孕妇及慢病人群建议控制频次。")
            if (allergens.isNotEmpty()) add("检出常见过敏原：${allergens.joinToString("、") { it.nameZh }}。")
            if (nova.first == 4) add("NOVA 4：属于超加工食品，添加剂或深加工原料较多。")
            if (classOnly.isNotEmpty()) add("配料表只标功能类别（${classOnly.joinToString("、")}），无法核对具体品种，已保守计分。")
            if (mixed) add("同时使用多种甜味剂，GB 2760-2024 对混合使用有总量控制要求。")
            if (isEmpty()) add(if (score >= 85) "配料较简单，未检出高风险添加剂。" else "未检出高风险添加剂；请结合营养成分与个人情况判断。")
        }
        val gradeLabel = when (grade) {
            "A" -> "A · 配料较简单"
            "B" -> "B · 少量添加剂"
            "B-" -> "B- · 需留意"
            "C" -> "C · 添加剂负担较高"
            else -> "D · 高风险关注"
        }
        return IngredientResult(
            score = score,
            grade = grade,
            gradeLabel = gradeLabel,
            additivePenalty = ap,
            processingPenalty = pp,
            ruleAdjust = ruleAdjust,
            additives = scored,
            items = items,
            allergens = allergens,
            novaGroup = nova.first,
            novaMarkers = nova.second,
            unknown = unknown,
            classOnly = classOnly,
            highlights = highlights,
            dbVersion = data.dbVersion,
            dataQuality = data.dataQuality,
        )
    }

    fun lookupProduct(query: String, limit: Int = 6): List<ProductSeed> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        ensureLoaded()
        val dbFile = File(appContext.filesDir, "foodguard_r79_20261001_2.db")
        if (!dbFile.exists()) return emptyList()
        val out = ArrayList<ProductSeed>()
        val db = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        try {
            db.rawQuery(
                "SELECT barcode, name_zh, brand, ingredients_text, nova_group FROM food_product_seed " +
                    "WHERE barcode = ? OR name_zh LIKE ? ORDER BY CASE WHEN barcode = ? THEN 0 ELSE 1 END, barcode LIMIT ?",
                arrayOf(q, "%$q%", q, limit.toString()),
            ).use { c ->
                while (c.moveToNext()) {
                    out.add(
                        ProductSeed(
                            barcode = c.getString(0).orEmpty(),
                            name = c.getString(1).orEmpty(),
                            brand = if (c.isNull(2)) "" else c.getString(2),
                            ingredients = c.getString(3).orEmpty(),
                            novaGroup = c.getInt(4),
                        ),
                    )
                }
            }
        } finally {
            db.close()
        }
        return out
    }

    fun analyzeInci(raw: String): List<InciMatch> {
        val map = ensureInci()
        val tokens = raw.split(Regex("[\\n,，、;；]+")).map { it.trim() }.filter { it.isNotEmpty() }
        return tokens.map { token ->
            val clean = token.replace(Regex("""[（(【\[][^）)】\]]*[）)】\]]"""), "").trim()
            val zh = map.first[clean]
            if (zh != null) return@map InciMatch(token, zh, "中文名 → INCI")
            val en = map.second[clean.uppercase()]
            if (en != null) return@map InciMatch(token, en, "INCI → 中文名")
            InciMatch(token, "未收录", "未命中")
        }
    }

    private fun ensureInci(): Pair<Map<String, String>, Map<String, String>> {
        inciZhToEn?.let { return it to (inciEnToZh ?: emptyMap()) }
        synchronized(this) {
            inciZhToEn?.let { return it to (inciEnToZh ?: emptyMap()) }
            val zhToEn = HashMap<String, String>()
            val enToZh = HashMap<String, String>()
            runCatching {
                val text = appContext.assets.open("life/inci_zh_map.json")
                    .bufferedReader(Charsets.UTF_8).use { it.readText() }
                val obj = JSONObject(text)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optString(k).trim()
                    if (k.isNotBlank() && v.isNotBlank()) {
                        zhToEn.putIfAbsent(k.trim(), v)
                        enToZh.putIfAbsent(v.uppercase(), k.trim())
                    }
                }
            }
            inciZhToEn = zhToEn
            inciEnToZh = enToZh
            return zhToEn to enToZh
        }
    }

    private data class ParsedItem(val order: Int, val rawText: String, val depth: Int, val percent: Double?)

    private fun parseIngredients(body: String): List<ParsedItem> {
        val top = splitTopLevelSeparator(body)
        if (top.isEmpty()) return emptyList()
        val out = ArrayList<ParsedItem>()
        var order = 0
        fun handle(raw: String, depth: Int, forcedOrder: Int?) {
            val text = raw.trim()
            if (text.isEmpty()) return
            val myOrder = forcedOrder ?: (++order)
            val percent = extractPercent(text)
            val bracket = matchBracket(text)
            if (bracket == null || depth >= 3) {
                out.add(ParsedItem(myOrder, text, depth, percent))
                return
            }
            val head = text.substring(0, bracket.start).trim()
            val inner = text.substring(bracket.innerStart, bracket.innerEnd).trim()
            val suffix = stripLeadPunct(text.substring(bracket.end + 1))
            val isHeader = isPureContainerHeader(head)
            val isContainer = isHeader || isContainer(head)
            if (!isContainer && suffix.isNotEmpty() && !hasListSeparator(inner) && !hasListSeparator(suffix)) {
                out.add(ParsedItem(myOrder, text, depth, percent))
                return
            }
            if (head.isNotEmpty() && !isHeader) out.add(ParsedItem(myOrder, head, depth, percent))
            if (inner.isNotEmpty()) {
                for (sub in splitTopLevelSeparator(inner)) {
                    val s = sub.trim()
                    if (s.isEmpty() || isAnnotation(s)) continue
                    handle(s, if (isContainer) depth else depth + 1, if (isContainer) null else myOrder)
                }
            }
            if (suffix.isNotEmpty()) {
                for (s in splitTopLevelSeparator(suffix)) {
                    val t = stripLeadPunct(s)
                    if (t.isNotEmpty()) handle(t, depth, null)
                }
            }
        }
        for (raw in top) handle(raw, 0, null)
        return out
    }

    private data class BracketMatch(val start: Int, val end: Int, val innerStart: Int, val innerEnd: Int)

    private fun matchBracket(text: String): BracketMatch? {
        var depth = 0
        var start = -1
        for (i in text.indices) {
            val ch = text[i]
            if (ch in "（(【[") {
                if (depth == 0) start = i
                depth++
            } else if (ch in "）)】]") {
                if (depth > 0) {
                    depth--
                    if (depth == 0 && start >= 0) return BracketMatch(start, i, start + 1, i)
                }
            }
        }
        return null
    }

    private fun splitTopLevelSeparator(text: String): List<String> {
        val out = ArrayList<String>()
        val buf = StringBuilder()
        var depth = 0
        for (ch in text) {
            if (ch in "（(【[") {
                depth++
            } else if (ch in "）)】]") {
                if (depth > 0) depth--
            } else if (depth == 0 && isSeparator(ch)) {
                if (buf.toString().trim().isNotEmpty()) out.add(buf.toString().trim())
                buf.clear()
                continue
            }
            buf.append(ch)
        }
        if (buf.toString().trim().isNotEmpty()) out.add(buf.toString().trim())
        return out
    }

    private fun isSeparator(ch: Char): Boolean = "、,，;；:：/|＋+&".contains(ch)
    private fun hasListSeparator(s: String): Boolean = Regex("[、,，;；:：/|&]").containsMatchIn(s)
    private fun stripLeadPunct(s: String): String = s.replace(Regex("^[\\s:：,，、;；。+＋]+"), "").trim()

    private fun isPureContainerHeader(name: String): Boolean {
        val clean = name.replace(Regex("[:：\\s]"), "")
        return clean == "食品添加剂" || clean.startsWith("复配食品添加剂") || clean.startsWith("复配") ||
            clean == "食品工业用加工助剂"
    }

    private fun isContainer(parentName: String): Boolean {
        if (parentName.isEmpty()) return false
        return listOf("食品添加剂", "复配", "食用香精", "食用香料", "香精", "香料").any { parentName.startsWith(it) }
    }

    private fun isAnnotation(s: String): Boolean {
        val t = s.trim()
        if (t.isEmpty()) return true
        if (Regex("^\\d+(\\.\\d+)?\\s*%$").matches(t)) return true
        if (Regex("^含.{0,10}$").matches(t)) return true
        val funcNames = setOf(
            "甜味剂", "着色剂", "防腐剂", "增稠剂", "乳化剂", "酸度调节剂", "抗氧化剂", "膨松剂",
            "水分保持剂", "稳定剂", "抗结剂", "消泡剂", "被膜剂", "营养强化剂", "保湿剂", "调味剂",
            "食品用香料", "食用香料", "香精", "香料",
        )
        if (t in funcNames) return true
        if (Regex("^[a-zA-Z0-9\\s\\-_.,:/()&]{3,}$").matches(t)) return true
        return false
    }

    private fun cleanIngredientsText(raw: String): String {
        if (raw.trim().isEmpty()) return ""
        var t = toHalfWidth(raw).trim()
        t = fixOcrTypos(t)
        t = t.replace(
            Regex("^[\\s·\\-*#【\\[\\(（]*(?:配料清单|配料表|配料|原料与辅料|原辅料|原料清单|主要配料|主要成分|成分表|成分|物料清单|原料)[】\\]\\)）\\s]*[:：\\s]?\\s*"),
            "",
        )
        t = t.replace(Regex("^[:：\\s·\\-—]+"), "")
        t = t.replace(Regex("[（(][^）)]*?(?:保质期|生产日期|密闭保存|常温保存|见喷码|开封后|贮存|执行标准)[^）)]*?[）)]"), "")
        val tail = Regex("(?:保质期|生产日期|贮存条件|贮存方法|贮藏条件|保存方法|食用方法|生产商|生产厂家|制造商|委托方|受委托方|受托方|总经销商|销售商|地址|产地|分装商|净含量|净重|规格|食品生产许可|产品标准代号|产品标准号|执行标准|企业标准|执行代号|生产批号|保质期至|此日期前最佳|温馨提示|致敏原提示|致敏物质|过敏原|本生产线|含有)(?:[:：\\s\\S]*)$").find(t)
        if (tail != null && tail.range.first > 0) t = t.substring(0, tail.range.first)
        t = t.replace(Regex("[\\s,，、;；。.·\\-（(\\[【]+$"), "")
        t = t.replace(Regex("^[\\s,，、;；。.·\\-）)\\]】]+"), "")
        return t.trim()
    }

    private val ocrTypos = mapOf(
        "山犁酸" to "山梨酸", "笨甲酸" to "苯甲酸", "脱氢醋酸" to "脱氢乙酸",
        "羧甲基纤维素纳" to "羧甲基纤维素钠", "碳酸氢纳" to "碳酸氢钠", "苯甲酸纳" to "苯甲酸钠",
        "山梨酸甲" to "山梨酸钾", "柠檬酸纳" to "柠檬酸钠", "甘早" to "甘草", "白砂溏" to "白砂糖",
        "麦芽楜精" to "麦芽糊精", "脱脂奶扮" to "脱脂奶粉", "脱氢已酸" to "脱氢乙酸", "安赛密" to "安赛蜜",
        "赤藓精醇" to "赤藓糖醇", "三氯蔗溏" to "三氯蔗糖", "焦磷酸纳" to "焦磷酸钠", "阿斯巴甜 " to "阿斯巴甜",
    )

    private fun fixOcrTypos(s: String): String {
        var t = s
        for ((k, v) in ocrTypos) t = t.replace(k, v)
        return t.replace(Regex("单[、,，]双甘油脂肪酸酯"), "单双甘油脂肪酸酯")
    }

    private fun toHalfWidth(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s) {
            sb.append(
                when {
                    ch.code in 0xFF01..0xFF5E -> (ch.code - 0xFEE0).toChar()
                    ch == '\u3000' -> ' '
                    else -> ch
                },
            )
        }
        return sb.toString()
    }

    private fun normalizeKey(s: String): String {
        var t = toHalfWidth(s)
        t = t.replace(Regex("[\\s\\u3000]"), "")
        t = t.replace(Regex("[（(【\\[][^）)】\\]]*[）)】\\]]"), "")
        t = t.replace(Regex("[0-9]+\\.?[0-9]*\\s*%"), "")
        t = t.replace("含苯丙氨酸", "")
        t = t.replace(Regex("(食用级|食品级|食品|食用)$"), "")
        t = t.replace(Regex("[、,，;；:：/|＋+&]"), "")
        return t.lowercase().trim()
    }

    private fun extractPercent(text: String): Double? {
        val m = Regex("([0-9]+\\.?[0-9]*)\\s*%").find(toHalfWidth(text)) ?: return null
        val v = m.groupValues[1].toDoubleOrNull() ?: return null
        return if (v > 100) null else v
    }

    private fun matchIngredient(it: ParsedItem, data: Loaded): IngredientItem {
        val key = normalizeKey(it.rawText)
        if (key.isEmpty()) return IngredientItem(it.order, it.rawText, key, IngredientKind.UNKNOWN, depth = it.depth, percent = it.percent)
        val additiveMatch = matchAdditive(key, data)
        if (additiveMatch != null) {
            val (a, method, conf) = additiveMatch
            return IngredientItem(it.order, it.rawText, key, IngredientKind.ADDITIVE, additive = a, matchMethod = method, confidence = conf, depth = it.depth, percent = it.percent)
        }
        val rm = matchRawMaterial(key, data)
        if (rm != null) {
            val exactKey = normalizeKey(rm.keyword)
            val fuzzy = exactKey != key && !key.contains(exactKey)
            return IngredientItem(
                order = it.order, rawText = it.rawText, normalized = key, kind = IngredientKind.RAW,
                materialCategory = rm.category, allergenCode = rm.allergenCode,
                matchMethod = if (fuzzy) "MR_FUZZY" else "MR", confidence = if (fuzzy) 0.85 else 0.9,
                depth = it.depth, percent = it.percent,
            )
        }
        return IngredientItem(it.order, it.rawText, key, IngredientKind.UNKNOWN, depth = it.depth, percent = it.percent)
    }

    private fun matchAdditive(key: String, data: Loaded): Triple<AdditiveRecord, String, Double>? {
        data.nameIndex[key]?.let { return Triple(it, "M1", 1.0) }
        data.aliasIndex[key]?.let { return Triple(it, "M2", 0.95) }
        data.saltIndex[key]?.let { return Triple(it, "M3", 0.90) }
        val saltSuffixes = listOf("酸钠", "酸钾", "酸钙", "酸镁", "酸铵", "酸锌", "钠", "钾", "钙", "镁", "铵", "锌")
        for (s in saltSuffixes) {
            if (key.endsWith(s) && key.length > s.length + 1) {
                val base = if (s.startsWith("酸")) key.dropLast(s.length) + "酸" else key.dropLast(s.length)
                val found = data.nameIndex[base] ?: data.saltIndex[base] ?: data.aliasIndex[base]
                if (found != null) return Triple(found, "M3", 0.90)
            }
        }
        val corrected = fixOcrTypos(key)
        if (corrected != key) {
            data.nameIndex[corrected]?.let { return Triple(it, "M6", 0.90) }
            data.aliasIndex[corrected]?.let { return Triple(it, "M5", 0.88) }
        }
        if (!isDangerousKeyword(key)) {
            for (a in data.additives) {
                val n = normalizeKey(a.nameZh)
                if (n.length < 4 || a.riskLevel >= 4) continue
                if (key.contains(n) && n.length.toDouble() / key.length >= 0.6) return Triple(a, "M5", 0.75)
            }
        }
        if (key.length >= 3 && !isDangerousKeyword(key)) {
            var best: AdditiveRecord? = null
            var bestDist = 2
            for (a in data.additives) {
                val n = normalizeKey(a.nameZh)
                if (abs(n.length - key.length) > 1 || a.riskLevel >= 4) continue
                val d = levenshtein(key, n)
                if (d < bestDist) {
                    bestDist = d
                    best = a
                }
            }
            if (best != null) return Triple(best, "M6", 0.70)
        }
        return null
    }

    private fun matchRawMaterial(key: String, data: Loaded): RawMaterial? {
        var best: RawMaterial? = null
        var bestLen = 0
        for (rm in data.rawMaterials) {
            val k = normalizeKey(rm.keyword)
            if (k.isEmpty()) continue
            if (k == key) return rm
            if (key.contains(k) && k.length > bestLen) {
                best = rm
                bestLen = k.length
            }
        }
        val containBest = best
        if (containBest != null) return containBest
        // 果蔬汁/原浆/提取物等派生识别（沿用 FoodGuard：水果/蔬菜 + 汁/浆/泥/粉…）
        val juice = Regex("(?:原汁|浓缩汁|清汁|浊汁|果汁|果原浆|原浆|果浆|果肉|果泥|果干|果粉|浓缩液|提取液|提取物|汁|浆|泥|丁|粉)$")
        val suffixMatch = juice.find(key)
        if (suffixMatch != null) {
            var stem = key.substring(0, suffixMatch.range.first)
            stem = stem.replaceFirst(Regex("^(?:浓缩|冷冻|鲜|纯)"), "")
            if (stem.isNotEmpty()) {
                for (rm in data.rawMaterials) {
                    val k = normalizeKey(rm.keyword)
                    if (k.isEmpty()) continue
                    if (k == stem || stem.contains(k) || (stem.length >= 2 && k.contains(stem))) {
                        return RawMaterial(key, rm.category.ifEmpty { "FRUIT" }, rm.allergenCode)
                    }
                }
            }
        }
        val corrected = fixOcrTypos(key)
        if (corrected != key) {
            for (rm in data.rawMaterials) {
                val k = normalizeKey(rm.keyword)
                if (k == corrected || corrected.contains(k)) return rm
            }
        }
        if (key.length >= 3) {
            for (rm in data.rawMaterials) {
                val k = normalizeKey(rm.keyword)
                if (k.length >= 3 && abs(k.length - key.length) <= 1 && levenshtein(key, k) <= 1) return rm
            }
        }
        return null
    }

    private fun isDangerousKeyword(key: String): Boolean =
        key.contains("亚硝") || key.contains("硝酸") || key.contains("苯") || key.contains("偶氮")

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = min(min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            prev = cur
        }
        return prev[b.length]
    }

    private fun positionFactor(item: IngredientItem): Double {
        val byOrder = when {
            item.order <= 1 -> 1.40
            item.order <= 3 -> 1.30
            item.order <= 8 -> 1.00
            item.order <= 15 -> 0.80
            else -> 0.60
        }
        val p = item.percent
        if (p != null) {
            val byPercent = (0.6 + p / 25.0).coerceIn(0.6, 1.4)
            return maxOf(byPercent, byOrder)
        }
        return if (item.depth > 0) byOrder * 0.9 else byOrder
    }

    private fun countFactor(n: Int): Double = when {
        n <= 2 -> 1.00
        n <= 4 -> 1.05
        n <= 7 -> 1.15
        else -> 1.25
    }

    private fun functionCode(functionClassZh: String): String = when (functionClassZh) {
        "防腐剂" -> "PRESERVATIVE"
        "抗氧化剂" -> "ANTIOXIDANT"
        "着色剂" -> "COLORANT"
        "甜味剂" -> "SWEETENER"
        "增稠剂" -> "THICKENER"
        "乳化剂" -> "EMULSIFIER"
        "酸度调节剂" -> "ACIDITY_REGULATOR"
        "膨松剂" -> "LEAVENING"
        "增味剂" -> "FLAVOR_ENHANCER"
        "水分保持剂" -> "HUMECTANT"
        "抗结剂" -> "ANTICAKING"
        "稳定剂和凝固剂" -> "STABILIZER"
        "被膜剂" -> "COATING"
        "面粉处理剂" -> "FLOUR_TREATMENT"
        "护色剂" -> "COLOR_RETENTION"
        "食品用香料" -> "FLAVORING"
        "营养强化剂" -> "NUTRITION"
        "非法添加物" -> "ILLEGAL"
        "加工助剂" -> "PROCESSING_AID"
        "其他" -> "OTHER"
        "消泡剂" -> "ANTIFOAMING"
        "漂白剂" -> "BLEACHING"
        "胶基糖果中基础剂物质" -> "GUM_BASE"
        "酶制剂" -> "ENZYME"
        else -> "OTHER"
    }

    private fun stackingPenalty(items: List<IngredientItem>): Double {
        val groups = HashMap<String, HashSet<Int>>()
        for (i in items) {
            val a = i.additive ?: continue
            groups.getOrPut(functionCode(a.functionClass)) { HashSet() }.add(a.id)
        }
        var sum = 0.0
        for ((code, ids) in groups) {
            val k = ids.size
            if (k < 2) continue
            sum += when (code) {
                "SWEETENER", "COLORANT", "PRESERVATIVE" -> when (k) { 2 -> 1.5; 3 -> 4.0; else -> 6.0 }
                "ANTIOXIDANT" -> when (k) { 2 -> 1.0; 3 -> 3.0; else -> 5.0 }
                else -> when (k) { 2 -> 0.0; 3 -> 1.0; else -> 2.0 }
            }
        }
        return sum
    }

    private fun hasMixedSweeteners(items: List<IngredientItem>): Boolean {
        val names = items.mapNotNull { it.additive }
            .filter { functionCode(it.functionClass) == "SWEETENER" }
            .map { it.nameZh }.toSet()
        val hasAspartame = names.any { it.contains("阿斯巴甜") }
        val hasAceK = names.any { it.contains("安赛蜜") }
        val hasSalt = names.any { it.contains("天门冬酰") }
        return (hasAspartame && hasAceK) || (hasSalt && (hasAspartame || hasAceK))
    }

    private fun classOnlyNames(items: List<IngredientItem>): List<String> {
        val names = setOf(
            "防腐剂", "抗氧化剂", "着色剂", "甜味剂", "增稠剂", "乳化剂", "酸度调节剂", "膨松剂",
            "增味剂", "水分保持剂", "抗结剂", "稳定剂", "凝固剂", "被膜剂", "面粉处理剂", "护色剂",
            "漂白剂", "消泡剂", "胶基", "酶制剂", "营养强化剂", "食品用香料", "食用香料", "香精", "香料",
        )
        val out = ArrayList<String>()
        for (i in items) {
            if (i.kind == IngredientKind.ADDITIVE) continue
            val t = i.normalized
            if (t in names && !out.contains(i.rawText.trim())) out.add(i.rawText.trim())
        }
        return out
    }

    private fun bMinusTrigger(items: List<IngredientItem>): Boolean {
        val keys = listOf("咖啡因", "咖啡碱", "柠檬黄", "日落黄", "胭脂红", "诱惑红", "亮蓝", "赤藓红", "靛蓝", "二氧化钛")
        return items.any { i -> keys.any { k -> i.rawText.contains(k) || (i.additive?.nameZh?.contains(k) == true) } }
    }

    private fun classifyNova(items: List<IngredientItem>, data: Loaded): Pair<Int, List<String>> {
        if (items.isEmpty()) return 3 to emptyList()
        val strong = ArrayList<String>()
        val weak = ArrayList<String>()
        for (i in items) {
            for (m in data.novaMarkers) {
                if (i.rawText.contains(m.keyword) || i.normalized.contains(m.keyword)) {
                    if (m.weight >= 1.0) {
                        if (!strong.contains(m.keyword)) strong.add(m.keyword)
                    } else if (!weak.contains(m.keyword)) weak.add(m.keyword)
                }
            }
        }
        val unprocessed = setOf(
            "水", "牛奶", "牛乳", "生牛乳", "鲜牛奶", "鸡蛋", "蛋液", "牛肉", "猪肉", "鸡肉", "羊肉", "鸭肉",
            "鱼", "鱼肉", "虾", "虾仁", "苹果", "番茄", "橙", "橙汁", "大米", "小麦", "玉米", "土豆",
            "马铃薯", "燕麦",
        )
        val cooking = setOf(
            "食用盐", "盐", "白砂糖", "绵白糖", "冰糖", "红糖", "植物油", "菜籽油", "花生油", "大豆油",
            "玉米油", "葵花籽油", "橄榄油", "黄油", "猪油", "醋", "淀粉", "蜂蜜", "酵母", "香辛料",
        )
        val groupOne = setOf("WATER", "MEAT", "FRUIT", "SEAFOOD", "GRAIN", "MILK", "EGG", "NUT", "SOY", "SALT")
        fun isUnprocessed(i: IngredientItem): Boolean {
            if (i.depth > 0) return false
            val t = i.rawText.trim()
            return t in unprocessed || (i.materialCategory != null && i.materialCategory in groupOne)
        }
        fun isCooking(i: IngredientItem): Boolean =
            i.rawText.trim() in cooking || i.materialCategory == "SUGAR" || i.materialCategory == "FAT"
        val allUnprocessed = items.all { isUnprocessed(it) }
        val usesCookingOnly = items.all { isUnprocessed(it) || isCooking(it) }
        val hasAdditive = items.any { it.kind == IngredientKind.ADDITIVE }
        val group = when {
            strong.size >= 2 || (strong.isNotEmpty() && items.size >= 5) || (strong.isNotEmpty() && weak.size >= 2) -> 4
            strong.isNotEmpty() -> 3
            allUnprocessed && items.size <= 3 -> 1
            usesCookingOnly -> 2
            !hasAdditive && weak.isEmpty() && items.size <= 6 -> 2
            else -> 3
        }
        return group to (strong + weak).take(6)
    }

    private fun detectAllergens(items: List<IngredientItem>, data: Loaded): List<AllergenHit> {
        val falseFriends = mapOf(
            "CRUSTACEAN" to listOf("虾青素", "磷虾油胶囊"),
            "FISH" to listOf("鱼胶原蛋白", "鱼子酱提取物"),
            "MILK" to listOf("植物", "植脂", "人造", "椰奶"),
            "SOY" to listOf("豌豆", "绿豆", "红豆", "鹰嘴豆"),
        )
        val hits = LinkedHashMap<String, AllergenHit>()
        fun add(h: AllergenHit) { if (!hits.containsKey(h.code)) hits[h.code] = h }
        for (item in items) {
            for (a in data.allergens) {
                if (falseFriends[a.code]?.any { item.rawText.contains(it) } == true) continue
                val alias = a.aliases.firstOrNull { it.isNotEmpty() && (item.rawText.contains(it) || item.normalized.contains(it)) }
                if (alias != null) {
                    add(AllergenHit(a.code, a.nameZh, "${item.rawText}（含 $alias）", item.rawText))
                    continue
                }
                val code = item.allergenCode
                if (!code.isNullOrEmpty() && falseFriends[code]?.any { item.rawText.contains(it) } != true) {
                    data.allergens.firstOrNull { it.code == code }?.let { def ->
                        add(AllergenHit(def.code, def.nameZh, item.rawText, item.rawText))
                    }
                }
            }
        }
        return hits.values.sortedBy { it.code }
    }

    private fun worseOf(a: String, b: String): String {
        val rank = mapOf("D" to 0, "C" to 1, "B-" to 2, "B" to 3, "A" to 4)
        return if ((rank[a] ?: 0) <= (rank[b] ?: 0)) a else b
    }
}