package com.tserp.pda.data.offline

import android.util.Log
import com.google.gson.Gson
import com.tserp.pda.data.network.HostSelectionInterceptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 离线队列真实重放（04 文档 B4）：FIFO 逐条按原 api 路径 POST 原 body，
 * requestId 在 body 内原样保留 → 服务端幂等，重放不产生重复记录。
 *
 * 结果处理：
 *  - HTTP 成功且业务 code=0 → 删除任务
 *  - 业务 code≠0（确定性失败，重试也不会好）→ retryCount+1，≥5 次丢弃告警
 *  - 网络异常 → 保留任务并中断本轮（仍离线）
 */
@Singleton
class OfflineReplayer @Inject constructor(
    private val queue: OfflineQueue,
    private val okHttpClient: OkHttpClient,
    private val hostInterceptor: HostSelectionInterceptor,
) {
    companion object {
        private const val TAG = "OfflineReplayer"
        private const val MAX_RETRY = 5
        private val JSON = "application/json; charset=utf-8".toMediaType()
    }

    private val gson = Gson()
    private val mutex = Mutex()

    /** @return 本轮成功同步条数 */
    suspend fun replay(): Int = mutex.withLock {
        withContext(Dispatchers.IO) {
            var synced = 0
            queue.replayAll { task ->
                try {
                    val url = hostInterceptor.serverUrl.value.trimEnd('/') + task.api
                    val request = Request.Builder()
                        .url(url)
                        .post(task.bodyJson.toRequestBody(JSON))
                        .build()
                    okHttpClient.newCall(request).execute().use { response ->
                        if (!response.isSuccessful && response.code >= 500) {
                            // 服务端故障按网络类处理：保留重试
                            return@replayAll false
                        }
                        val body = response.body?.string() ?: return@replayAll false
                        val code = gson.fromJson(body, Map::class.java)["code"]
                        val isOk = (code as? Double)?.toInt() == 0
                        if (isOk) {
                            synced++
                            true
                        } else {
                            Log.w(TAG, "任务业务失败 api=${task.api} code=$code retry=${task.retryCount}")
                            // 确定性业务失败：达到上限由 replayAll 的 retryCount 递增后下轮丢弃
                            task.retryCount + 1 >= MAX_RETRY
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "重放网络异常, 保留任务: ${e.message}")
                    false
                }
            }
            synced
        }
    }
}
