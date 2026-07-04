package com.tserp.pda.data.offline

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 离线操作队列（04 文档 B4）：写操作断网时入队，网络恢复 FIFO 重放。
 * uuid 即业务 requestId，服务端幂等去重的依据。
 */
@Entity(tableName = "offline_task")
data class OfflineTask(
    /** requestId，重放时原样携带保证服务端幂等 */
    @PrimaryKey val uuid: String,
    /** 目标接口路径，如 /api/pda/inbound */
    val api: String,
    /** 请求体 JSON */
    val bodyJson: String,
    val createdAt: Long,
    val retryCount: Int = 0,
)
