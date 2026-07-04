package com.tserp.pda.data.auth

import com.tserp.pda.data.network.ApiService
import com.tserp.pda.data.network.AuthInterceptor
import com.tserp.pda.data.network.HostSelectionInterceptor
import com.tserp.pda.data.network.LoginRequest
import com.tserp.pda.data.network.LoginVO
import com.tserp.pda.data.network.unwrap
import com.tserp.pda.data.session.SessionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 登录/会话：DataStore 持久化 token（登录持久化 AC），
 * 并把 token / 服务器地址 同步进 OkHttp 拦截器。
 */
@Singleton
class AuthRepository @Inject constructor(
    private val api: ApiService,
    private val sessionStore: SessionStore,
    private val authInterceptor: AuthInterceptor,
    private val hostInterceptor: HostSelectionInterceptor,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        // 启动即把持久化的 token / serverUrl 注入拦截器，保证冷启动后请求带会话
        scope.launch { sessionStore.token.collect { authInterceptor.token.value = it } }
        scope.launch { sessionStore.serverUrl.collect { hostInterceptor.serverUrl.value = it } }
    }

    suspend fun login(username: String, password: String): LoginVO {
        val vo = api.login(LoginRequest(username, password)).unwrap()!!
        sessionStore.saveLogin(vo.token, vo.username, vo.realName ?: vo.username)
        return vo
    }

    suspend fun logout() {
        runCatching { api.logout() }
        sessionStore.clearLogin()
    }
}
