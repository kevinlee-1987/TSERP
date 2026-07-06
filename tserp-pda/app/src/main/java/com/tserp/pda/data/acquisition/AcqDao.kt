package com.tserp.pda.data.acquisition

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface AcqDao {

    // ---- 索引 ----

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIndex(rows: List<AcqIndexEntity>)

    @Query("SELECT * FROM acq_index WHERE isbn13 = :isbn13")
    suspend fun findIndex(isbn13: String): AcqIndexEntity?

    /** 增量同步游标：本地已存最大快照时间；空库返回 0（全量拉取起点） */
    @Query("SELECT COALESCE(MAX(capturedAtMillis), 0) FROM acq_index")
    suspend fun maxCursor(): Long

    @Query("SELECT COUNT(*) FROM acq_index")
    suspend fun indexCount(): Int

    // ---- 规则 ----

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRules(rules: List<AcqRuleEntity>)

    @Query("SELECT * FROM acq_rule")
    suspend fun allRules(): List<AcqRuleEntity>
}
