package com.tserp.pda.data.offline

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface OfflineTaskDao {

    @Insert
    suspend fun insert(task: OfflineTask)

    /** FIFO：按创建时间取 */
    @Query("SELECT * FROM offline_task ORDER BY createdAt ASC")
    suspend fun listAll(): List<OfflineTask>

    @Query("SELECT COUNT(*) FROM offline_task")
    fun pendingCount(): Flow<Int>

    @Query("DELETE FROM offline_task WHERE uuid = :uuid")
    suspend fun delete(uuid: String)

    @Update
    suspend fun update(task: OfflineTask)
}
