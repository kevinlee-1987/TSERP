package com.tserp.pda.data.acquisition

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlin.math.round

/** 评估结果：与后端 ScanSuggestion 对齐 BUY/REJECT/RARE/MANUAL */
data class AcqVerdict(
    val suggestion: String,
    val refPrice: Double?,
    val buyPrice: Double?,
)

/**
 * 收书判定公式（端上离线版，移植自后端 PricingEngine，03 文档 6.1）：
 *   refPrice = 孔网中位价 × 品相系数（低于保底价取保底价）
 *   buyPrice = refPrice × 收购系数
 *   优先级: 黑名单REJECT > 保底价REJECT > 稀缺RARE > BUY；无价 → MANUAL
 */
object AcqEvaluator {

    private val gson = Gson()
    private val mapType = object : TypeToken<Map<String, Double>>() {}.type

    fun evaluate(row: AcqIndexEntity, grade: String, rules: List<AcqRuleEntity>): AcqVerdict {
        val blacklist = row.blacklist == true
        val median = row.medianPrice
        if (median == null) {
            return AcqVerdict(if (blacklist) "REJECT" else "MANUAL", null, null)
        }
        val rule = matchRule(row.isbn13, rules) ?: return AcqVerdict("MANUAL", null, null)

        val factor = gradeFactor(rule, grade)
        val rawRef = round2(median * factor)
        val floor = rule.floorPrice ?: 0.0
        val refPrice = maxOf(rawRef, floor)
        val buyPrice = round2(refPrice * (rule.buyFactor ?: 0.0))

        val suggestion = when {
            blacklist -> "REJECT"
            rawRef <= floor -> "REJECT"
            isRare(rule, row) -> "RARE"
            else -> "BUY"
        }
        return AcqVerdict(suggestion, refPrice, buyPrice)
    }

    /** isbn 规则优先，否则全局规则 */
    private fun matchRule(isbn13: String, rules: List<AcqRuleEntity>): AcqRuleEntity? =
        rules.firstOrNull { it.scope == "isbn" && it.scopeValue == isbn13 }
            ?: rules.firstOrNull { it.scope == "global" }

    private fun gradeFactor(rule: AcqRuleEntity, grade: String): Double {
        val factors: Map<String, Double> = runCatching {
            gson.fromJson<Map<String, Double>>(rule.gradeFactorsJson ?: "{}", mapType)
        }.getOrNull() ?: emptyMap()
        return factors[grade] ?: 1.0
    }

    private fun isRare(rule: AcqRuleEntity, row: AcqIndexEntity): Boolean {
        val fewOnSale = rule.rareOnsaleThreshold != null && row.onSaleCount != null &&
            row.onSaleCount < rule.rareOnsaleThreshold
        val aboveOrig = row.origPrice != null && row.origPrice > 0 &&
            row.medianPrice != null && row.medianPrice > row.origPrice
        return fewOnSale || aboveOrig
    }

    private fun round2(v: Double): Double = round(v * 100) / 100
}
