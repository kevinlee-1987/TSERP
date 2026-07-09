package com.tserp.pda.data.purchase

import com.tserp.pda.data.network.ApiService
import com.tserp.pda.data.network.BatchCreateReq
import com.tserp.pda.data.network.PurchaseBatchVO
import com.tserp.pda.data.network.SupplierVO
import com.tserp.pda.data.network.unwrap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 采购批次（分拣归集）：分拣开工前选/建批次，之后入库带 batchId。
 * 需在线（选批次是分拣前的准备动作，离线盲收不归批）。
 *
 * @author tserp
 */
@Singleton
class PurchaseRepository @Inject constructor(
    private val api: ApiService,
) {
    suspend fun suppliers(): List<SupplierVO> = api.suppliers().unwrap().orEmpty()

    suspend fun openBatches(): List<PurchaseBatchVO> = api.openBatches().unwrap().orEmpty()

    suspend fun createBatch(
        supplierId: Long,
        totalWeight: Double?,
        expectQty: Int?,
        totalCost: Double?,
    ): PurchaseBatchVO? =
        api.createBatch(BatchCreateReq(supplierId, totalWeight, expectQty, totalCost)).unwrap()
}
