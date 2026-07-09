package com.tserp.pda.data.offline

import androidx.room.Database
import androidx.room.RoomDatabase
import com.tserp.pda.data.acquisition.AcqDao
import com.tserp.pda.data.acquisition.AcqIndexEntity
import com.tserp.pda.data.acquisition.AcqRuleEntity

@Database(
    entities = [OfflineTask::class, AcqIndexEntity::class, AcqRuleEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class PdaDatabase : RoomDatabase() {
    abstract fun offlineTaskDao(): OfflineTaskDao
    abstract fun acqDao(): AcqDao
}
