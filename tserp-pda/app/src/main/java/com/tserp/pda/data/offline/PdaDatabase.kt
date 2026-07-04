package com.tserp.pda.data.offline

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [OfflineTask::class], version = 1, exportSchema = false)
abstract class PdaDatabase : RoomDatabase() {
    abstract fun offlineTaskDao(): OfflineTaskDao
}
