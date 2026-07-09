package com.tserp.pda.data.acquisition

import com.google.gson.Gson
import com.tserp.pda.data.network.AcqIndexRow
import com.tserp.pda.data.network.AcqLogReq
import com.tserp.pda.data.network.AcqScanItem
import com.tserp.pda.data.network.ApiService
import com.tserp.pda.data.network.PricingRuleVO
import com.tserp.pda.data.network.unwrap
import com.tserp.pda.data.offline.OfflineQueue
import javax.inject.Inject
import javax.inject.Singleton

/** 本地命中：索引行 + 端上算出的建议 */
data class AcqLookup(val row: AcqIndexEntity, val verdict: AcqVerdict)

data class SyncResult(val pulled: Int, val total: Int)

/**
 * 收书评估仓库（A4）：
 *  - sync()   联网增量拉 /index + /rules 到本地 Room（离线用）
 *  - lookup() 扫码本地查 + 端上按规则+品相算 收/不收/建议价
 *  - record() 收/不收记录入离线队列（/api/pda/acquisition/log，requestId 幂等），网络恢复自动上传
 */
@Singleton
class AcquisitionRepository @Inject constructor(
    private val api: ApiService,
    private val dao: AcqDao,
    private val offlineQueue: OfflineQueue,
) {
    private val gson = Gson()

    companion object {
        private const val PAGE = 1000
    }

    suspend fun lookup(isbn13: String, grade: String): AcqLookup? {
        val row = dao.findIndex(isbn13) ?: return null
        return AcqLookup(row, AcqEvaluator.evaluate(row, grade, dao.allRules()))
    }

    suspend fun localCount(): Int = dao.indexCount()

    /**
     * 联网同步规则 + 索引。需在线。
     * @param full true=全量（游标从 0 重拉，刷新所有价快照，供每周全量）；false=增量（游标=本地最大快照时间，供每日）
     */
    suspend fun sync(full: Boolean = false): SyncResult {
        val rules = api.acquisitionRules().unwrap().orEmpty()
        if (rules.isNotEmpty()) dao.upsertRules(rules.map { it.toEntity() })

        var cursor = if (full) 0L else dao.maxCursor()
        var pulled = 0
        while (true) {
            val batch = api.acquisitionIndex(cursor, PAGE).unwrap().orEmpty()
            if (batch.isEmpty()) break
            dao.upsertIndex(batch.map { it.toEntity() })
            pulled += batch.size
            val maxInBatch = batch.mapNotNull { it.capturedAtMillis }.maxOrNull()
            // 游标未前进（同秒撞批边界）或未满页 → 结束，避免死循环
            if (maxInBatch == null || maxInBatch <= cursor || batch.size < PAGE) break
            cursor = maxInBatch
        }
        return SyncResult(pulled, dao.indexCount())
    }

    suspend fun record(item: AcqScanItem) {
        offlineQueue.enqueue(
            api = "/api/pda/acquisition/log",
            bodyJson = gson.toJson(AcqLogReq(listOf(item))),
            requestId = item.requestId,
        )
    }

    private fun PricingRuleVO.toEntity() = AcqRuleEntity(
        id = id ?: 0L,
        scope = scope,
        scopeValue = scopeValue,
        gradeFactorsJson = gson.toJson(gradeFactors ?: emptyMap<String, Double>()),
        buyFactor = buyFactor,
        floorPrice = floorPrice,
        rareOnsaleThreshold = rareOnsaleThreshold,
    )

    private fun AcqIndexRow.toEntity() = AcqIndexEntity(
        isbn13 = isbn13,
        title = title,
        medianPrice = medianPrice,
        onSaleCount = onSaleCount,
        inStock = inStock,
        blacklist = blacklist,
        origPrice = origPrice,
        capturedAtMillis = capturedAtMillis,
    )
}
