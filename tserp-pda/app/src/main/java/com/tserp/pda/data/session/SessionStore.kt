package com.tserp.pda.data.session

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tserp.pda.scanner.ScannerPreset
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "tserp_session")

/**
 * 会话与设置持久化：token(登录持久化)、服务器地址、扫描头预设
 */
@Singleton
class SessionStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    companion object {
        /** 模拟器访问宿主机 8080 的默认地址，真机部署时在设置页改为服务器 IP */
        const val DEFAULT_SERVER_URL = "http://10.0.2.2:8080"

        private val KEY_TOKEN = stringPreferencesKey("token")
        private val KEY_USERNAME = stringPreferencesKey("username")
        private val KEY_REAL_NAME = stringPreferencesKey("realName")
        private val KEY_SERVER_URL = stringPreferencesKey("serverUrl")
        private val KEY_SCANNER_PRESET = stringPreferencesKey("scannerPreset")
    }

    val token: Flow<String> = context.dataStore.data.map { it[KEY_TOKEN] ?: "" }
    val username: Flow<String> = context.dataStore.data.map { it[KEY_USERNAME] ?: "" }
    val realName: Flow<String> = context.dataStore.data.map { it[KEY_REAL_NAME] ?: "" }
    val serverUrl: Flow<String> = context.dataStore.data.map { it[KEY_SERVER_URL] ?: DEFAULT_SERVER_URL }
    val scannerPreset: Flow<ScannerPreset> =
        context.dataStore.data.map { ScannerPreset.of(it[KEY_SCANNER_PRESET]) }

    suspend fun saveLogin(token: String, username: String, realName: String) {
        context.dataStore.edit {
            it[KEY_TOKEN] = token
            it[KEY_USERNAME] = username
            it[KEY_REAL_NAME] = realName
        }
    }

    suspend fun clearLogin() {
        context.dataStore.edit {
            it.remove(KEY_TOKEN)
            it.remove(KEY_USERNAME)
            it.remove(KEY_REAL_NAME)
        }
    }

    suspend fun saveServerUrl(url: String) {
        context.dataStore.edit { it[KEY_SERVER_URL] = url.trimEnd('/') }
    }

    suspend fun saveScannerPreset(preset: ScannerPreset) {
        context.dataStore.edit { it[KEY_SCANNER_PRESET] = preset.name }
    }
}
