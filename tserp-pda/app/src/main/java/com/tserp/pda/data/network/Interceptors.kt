package com.tserp.pda.data.network

import com.tserp.pda.data.session.SessionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 动态服务器地址：设置页修改后无需重建 Retrofit。
 * baseUrl 占位 http://placeholder/，实际 scheme/host/port 在此改写。
 */
@Singleton
class HostSelectionInterceptor @Inject constructor() {

    val serverUrl = MutableStateFlow(SessionStore.DEFAULT_SERVER_URL)

    val interceptor = Interceptor { chain ->
        val target = serverUrl.value.toHttpUrlOrNull()
        val request = if (target != null) {
            val newUrl = chain.request().url.newBuilder()
                .scheme(target.scheme)
                .host(target.host)
                .port(target.port)
                .build()
            chain.request().newBuilder().url(newUrl).build()
        } else {
            chain.request()
        }
        chain.proceed(request)
    }
}

/**
 * 统一请求头：tserp-token（Sa-Token 会话）+ X-Request-Id（链路排查）。
 * 业务级幂等 requestId 由各写接口在 body 内携带（后端契约），T2.x 实现。
 */
@Singleton
class AuthInterceptor @Inject constructor() {

    val token = MutableStateFlow("")

    val interceptor = Interceptor { chain ->
        val builder = chain.request().newBuilder()
            .header("X-Request-Id", UUID.randomUUID().toString())
        if (token.value.isNotEmpty()) {
            builder.header("tserp-token", token.value)
        }
        chain.proceed(builder.build())
    }
}

/**
 * 401 兜底：任一接口返回 HTTP 401（登录态失效/token 被清）→ 清本地会话（内存 token + DataStore），
 * MainActivity 观察到 token 变空即跳登录页。排除登录接口自身，避免误清与循环。
 */
@Singleton
class UnauthorizedInterceptor @Inject constructor(
    private val sessionStore: SessionStore,
    private val authInterceptor: AuthInterceptor,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val interceptor = Interceptor { chain ->
        val request = chain.request()
        val response = chain.proceed(request)
        if (response.code == 401 && !request.url.encodedPath.endsWith("/auth/login")) {
            authInterceptor.token.value = ""
            scope.launch { sessionStore.clearLogin() }
        }
        response
    }
}

/** 返回体判码；失败抛业务异常，由调用方转为 UI 提示 */
class BizException(val code: Int, message: String) : RuntimeException(message)

fun <T> ApiResult<T>.unwrap(): T? {
    if (!isSuccess) throw BizException(code, msg ?: "请求失败($code)")
    return data
}
