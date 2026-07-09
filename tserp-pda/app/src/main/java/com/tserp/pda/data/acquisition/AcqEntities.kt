package com.tserp.pda.data.acquisition

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 收书离线评估索引本地表（A4）：服务端 /index 增量下发，扫码离线查。
 */
@Entity(tableName = "acq_index")
data class AcqIndexEntity(
    @PrimaryKey val isbn13: String,
    val title: String?,
    val medianPrice: Double?,
    val onSaleCount: Int?,
    val inStock: Int?,
    val blacklist: Boolean?,
    val origPrice: Double?,
    /** 快照 epoch 毫秒，增量同步游标 */
    val capturedAtMillis: Long?,
)

/**
 * 定价规则本地缓存（A4）：/rules 下发，端上按此 + 现场品相算 收/不收/建议价。
 * gradeFactors 存 JSON 串（如 {"NEW":1.2,"P9":1.0}）。
 */
@Entity(tableName = "acq_rule")
data class AcqRuleEntity(
    @PrimaryKey val id: Long,
    val scope: String?,
    val scopeValue: String?,
    val gradeFactorsJson: String?,
    val buyFactor: Double?,
    val floorPrice: Double?,
    val rareOnsaleThreshold: Int?,
)
