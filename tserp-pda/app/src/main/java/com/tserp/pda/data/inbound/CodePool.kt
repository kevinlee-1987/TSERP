package com.tserp.pda.data.inbound

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tserp.pda.data.network.ApiService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.codePoolStore by preferencesDataStore(name = "tserp_code_pool")

/**
 * 预取号段池（04 文档 B4）：登录/进入分拣时向服务端申请号段，
 * 离线盲收时从池中取号打印，保证断网也能贴码作业。
 */
@Singleton
class CodePool @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: ApiService,
) {
    companion object {
        private val KEY_CODES = stringPreferencesKey("codes")
        private const val REFILL_THRESHOLD = 20
        private const val SEGMENT_SIZE = 100
    }

    val remaining = context.codePoolStore.data.map { prefs ->
        prefs[KEY_CODES]?.split(',')?.count { it.isNotBlank() } ?: 0
    }

    /** 取一个预取码；池空返回 null（离线且无号段时上层提示） */
    suspend fun take(): String? {
        var taken: String? = null
        context.codePoolStore.edit { prefs ->
            val codes = prefs[KEY_CODES]?.split(',')?.filter { it.isNotBlank() }?.toMutableList()
                ?: mutableListOf()
            taken = codes.removeFirstOrNull()
            prefs[KEY_CODES] = codes.joinToString(",")
        }
        return taken
    }

    /** 在线时补充号段（低于阈值才请求，静默失败） */
    suspend fun refillIfNeeded() {
        runCatching {
            val current = remaining.first()
            if (current >= REFILL_THRESHOLD) return
            val fetched = api.codeSegment(SEGMENT_SIZE).data ?: return
            context.codePoolStore.edit { prefs ->
                val codes = prefs[KEY_CODES]?.split(',')?.filter { it.isNotBlank() } ?: emptyList()
                prefs[KEY_CODES] = (codes + fetched).joinToString(",")
            }
        }
    }
}
