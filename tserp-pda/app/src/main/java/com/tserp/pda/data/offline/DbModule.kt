package com.tserp.pda.data.offline

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DbModule {

    @Provides
    @Singleton
    fun database(@ApplicationContext ctx: Context): PdaDatabase =
        Room.databaseBuilder(ctx, PdaDatabase::class.java, "tserp_pda.db").build()

    @Provides
    fun offlineTaskDao(db: PdaDatabase): OfflineTaskDao = db.offlineTaskDao()
}
