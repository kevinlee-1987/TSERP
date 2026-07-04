package com.tserp.pda.data.network

/** 后端统一返回体（tserp-common Result），code=0 成功 */
data class ApiResult<T>(
    val code: Int,
    val msg: String?,
    val data: T?,
) {
    val isSuccess get() = code == 0
}

data class LoginRequest(
    val username: String,
    val password: String,
)

data class LoginVO(
    val token: String,
    val userId: Long,
    val username: String,
    val realName: String?,
    val roles: List<String>,
)
