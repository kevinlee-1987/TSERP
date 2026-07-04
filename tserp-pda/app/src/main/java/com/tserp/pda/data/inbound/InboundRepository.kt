package com.tserp.pda.data.inbound

import com.google.gson.Gson
import com.tserp.pda.data.network.ApiService
import com.tserp.pda.data.network.BindLocationRequest
import com.tserp.pda.data.network.BizException
import com.tserp.pda.data.network.InboundRequest
import com.tserp.pda.data.network.InboundVO
import com.tserp.pda.data.network.ScanRequest
import com.tserp.pda.data.network.ScanVO
import com.tserp.pda.data.network.unwrap
import com.tserp.pda.data.offline.OfflineQueue
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 分拣入库数据层：在线直连；网络异常走离线队列（盲收用预取号段）。
 * 业务异常(BizException)不入队——重试也不会成功，直接反馈分拣员。
 */
@Singleton
class InboundRepository @Inject constructor(
    private val api: ApiService,
    private val offlineQueue: OfflineQueue,
    private val codePool: CodePool,
) {
    private val gson = Gson()

    /** 查询类不入队（04 文档 B4）；离线时抛 IOException 由上层转盲收模式 */
    suspend fun scan(code: String): ScanVO? = api.scan(ScanRequest(code)).unwrap()

    sealed class InboundOutcome {
        /** 在线成功 */
        data class Online(val vo: InboundVO) : InboundOutcome()

        /** 离线盲收：已入队, itemCode 来自预取号段 */
        data class Offline(val itemCode: String) : InboundOutcome()
    }

    suspend fun inbound(
        isbn13: String,
        grade: String,
        defectTags: List<String>,
        batchId: Long?,
    ): InboundOutcome {
        val requestId = UUID.randomUUID().toString()
        val req = InboundRequest(
            requestId = requestId,
            isbn13 = isbn13,
            conditionGrade = grade,
            defectTags = defectTags.ifEmpty { null },
            batchId = batchId,
        )
        return try {
            val vo = api.inbound(req).unwrap()!!
            codePool.refillIfNeeded()
            InboundOutcome.Online(vo)
        } catch (e: IOException) {
            // 离线盲收：取预取号段作为实例码, 带 presetItemCode 入队重放
            val preset = codePool.take()
                ?: throw BizException(-1, "离线且号段已用尽，请恢复网络后再作业")
            val offlineReq = req.copy(presetItemCode = preset)
            offlineQueue.enqueue("/api/pda/inbound", gson.toJson(offlineReq), requestId)
            InboundOutcome.Offline(preset)
        }
    }

    /** @return true 在线成功, false 已入离线队列 */
    suspend fun bindLocation(itemCode: String, locationCode: String): Boolean {
        val requestId = UUID.randomUUID().toString()
        val req = BindLocationRequest(requestId, itemCode, locationCode)
        return try {
            api.bindLocation(req).unwrap()
            true
        } catch (e: IOException) {
            offlineQueue.enqueue("/api/pda/bind-location", gson.toJson(req), requestId)
            false
        }
    }

    /** @return true 在线成功, false 已入离线队列 */
    suspend fun move(itemCode: String, toLocationCode: String): Boolean {
        val requestId = UUID.randomUUID().toString()
        val req = com.tserp.pda.data.network.MoveRequest(requestId, itemCode, toLocationCode)
        return try {
            api.move(req).unwrap()
            true
        } catch (e: IOException) {
            offlineQueue.enqueue("/api/pda/move", gson.toJson(req), requestId)
            false
        }
    }

    /** 单册查询（不入队） */
    suspend fun itemDetail(itemCode: String) = api.itemDetail(itemCode).unwrap()
}
