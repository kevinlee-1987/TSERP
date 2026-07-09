package com.tserp.pda.data.network

/** 后端统一返回体（tserp-common Result），code=0 成功 */
data class ApiResult<T>(
    val code: Int,
    val msg: String?,
    val data: T?,
) {
    val isSuccess get() = code == 0
}

data class LoginRequest(
    val username: String,
    val password: String,
)

data class LoginVO(
    val token: String,
    val userId: Long,
    val username: String,
    val realName: String?,
    val roles: List<String>,
)

// ---- 扫码（03 文档 5.1 契约） ----

data class ScanRequest(
    val code: String,
    val type: String = "ISBN",
)

data class CatalogVO(
    val id: Long?,
    val isbn13: String?,
    val title: String?,
    val author: String?,
    val publisher: String?,
    val pubYear: Int?,
    val origPrice: Double?,
    val coverUrl: String?,
    val status: String?,
)

data class PriceInfoVO(
    val minPrice: Double?,
    val medianPrice: Double?,
    val onSaleCount: Int?,
    val capturedAt: String?,
    val stale: Boolean?,
)

data class ScanVO(
    val catalog: CatalogVO?,
    val priceInfo: PriceInfoVO?,
    val refPrice: Double?,
    val buyPrice: Double?,
    val suggestion: String?,
    val inStockCount: Map<String, Int>?,
)

// ---- 入库/绑位 ----

data class InboundRequest(
    val requestId: String,
    val isbn13: String,
    val conditionGrade: String,
    val defectTags: List<String>? = null,
    val batchId: Long? = null,
    val decision: String = "IN",
    val presetItemCode: String? = null,
)

data class InboundVO(
    val itemCode: String?,
    val printPayload: String?,
    val refPrice: Double?,
    val buyPrice: Double?,
)

data class BindLocationRequest(
    val requestId: String,
    val itemCode: String,
    val locationCode: String,
)

data class MoveRequest(
    val requestId: String,
    val itemCode: String,
    val toLocationCode: String,
)

data class ItemDetailVO(
    val itemCode: String?,
    val isbn13: String?,
    val title: String?,
    val conditionGrade: String?,
    val defectTags: List<String>?,
    val status: String?,
    val locationCode: String?,
    val refPrice: Double?,
    val listPrice: Double?,
    val inboundAt: String?,
    val logs: List<StockLogVO>?,
)

data class StockLogVO(
    val action: String?,
    val fromLocationCode: String?,
    val toLocationCode: String?,
    val createdAt: String?,
)

// ---- 拣货 ----

data class WaveVO(
    val id: Long,
    val waveNo: String?,
    val status: String?,
    val totalTasks: Long?,
    val pickedTasks: Long?,
    val lackTasks: Long?,
)

data class PickTaskVO(
    val id: Long,
    val waveId: Long?,
    val seq: Int?,
    val locationCode: String?,
    val title: String?,
    val conditionGrade: String?,
    val itemCode: String?,
    val itemCodeSuffix: String?,
    val status: String?,
    val remaining: Long?,
)

// ---- 收书现场评估（A4） ----

/** 离线评估索引行（服务端下发原料，端上按规则本地算价） */
data class AcqIndexRow(
    val isbn13: String,
    val title: String?,
    val medianPrice: Double?,
    val onSaleCount: Int?,
    val inStock: Int?,
    val blacklist: Boolean?,
    val origPrice: Double?,
    val capturedAtMillis: Long?,
)

/** 定价规则（端上离线算 收/不收/建议价） */
data class PricingRuleVO(
    val id: Long?,
    val scope: String?,
    val scopeValue: String?,
    val gradeFactors: Map<String, Double>?,
    val buyFactor: Double?,
    val floorPrice: Double?,
    val rareOnsaleThreshold: Int?,
)

/** 单次收书扫码记录（离线队列上传，requestId 幂等） */
data class AcqScanItem(
    val requestId: String,
    val isbn13: String,
    val grade: String?,
    val suggestion: String?,
    val suggestBuyPrice: Double?,
    val actualBuyPrice: Double?,
    val decision: String,
    val refPrice: Double?,
    val medianPrice: Double?,
    val device: String?,
    val scannedAt: String?,
)

data class AcqLogReq(val items: List<AcqScanItem>)

// ---- 采购批次（分拣归集：供应商/批次估值） ----

data class SupplierVO(
    val id: Long,
    val name: String?,
)

data class PurchaseBatchVO(
    val id: Long,
    val batchNo: String?,
    val supplierId: Long?,
    val supplierName: String?,
    val actualQty: Int?,
    val status: String?,
)

data class BatchCreateReq(
    val supplierId: Long,
    val totalWeight: Double? = null,
    val expectQty: Int? = null,
    val totalCost: Double? = null,
)
