package com.tserp.pda.data.offline

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.tserp.pda.data.acquisition.AcqDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DbModule {

    /** v1→v2：新增收书离线索引表 acq_index 与规则缓存表 acq_rule（不动 offline_task 已有队列） */
    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS acq_index (" +
                    "isbn13 TEXT NOT NULL PRIMARY KEY, title TEXT, medianPrice REAL, " +
                    "onSaleCount INTEGER, inStock INTEGER, blacklist INTEGER, origPrice REAL, " +
                    "capturedAtMillis INTEGER)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS acq_rule (" +
                    "id INTEGER NOT NULL PRIMARY KEY, scope TEXT, scopeValue TEXT, " +
                    "gradeFactorsJson TEXT, buyFactor REAL, floorPrice REAL, rareOnsaleThreshold INTEGER)"
            )
        }
    }

    @Provides
    @Singleton
    fun database(@ApplicationContext ctx: Context): PdaDatabase =
        Room.databaseBuilder(ctx, PdaDatabase::class.java, "tserp_pda.db")
            .addMigrations(MIGRATION_1_2)
            .build()

    @Provides
    fun offlineTaskDao(db: PdaDatabase): OfflineTaskDao = db.offlineTaskDao()

    @Provides
    fun acqDao(db: PdaDatabase): AcqDao = db.acqDao()
}
