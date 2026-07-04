package com.tserp.pda.data.offline

import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 离线队列框架（T0.3 仅框架，重放逻辑 T2.3 实现）。
 * 用法：业务写请求网络失败(网络类异常)时 enqueue；网络恢复后 replayAll。
 */
@Singleton
class OfflineQueue @Inject constructor(
    private val dao: OfflineTaskDao,
) {
    /** UI 顶栏"待同步 N 条"角标数据源 */
    val pendingCount: Flow<Int> = dao.pendingCount()

    suspend fun enqueue(api: String, bodyJson: String, requestId: String = UUID.randomUUID().toString()) {
        dao.insert(
            OfflineTask(
                uuid = requestId,
                api = api,
                bodyJson = bodyJson,
                createdAt = System.currentTimeMillis(),
            )
        )
    }

    /**
     * FIFO 重放。T0.3 框架空实现：仅遍历，不真正发请求。
     * T2.3 接入：按 task.api 反射路由到 Retrofit 调用，成功 delete、失败 retryCount+1 指数退避。
     */
    suspend fun replayAll(send: suspend (OfflineTask) -> Boolean = { false }) {
        dao.listAll().forEach { task ->
            val ok = send(task)
            if (ok) {
                dao.delete(task.uuid)
            } else {
                dao.update(task.copy(retryCount = task.retryCount + 1))
            }
        }
    }
}
