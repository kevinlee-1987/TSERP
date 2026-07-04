package com.tserp.pda.data.network

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface ApiService {

    @POST("/api/pda/auth/login")
    suspend fun login(@Body req: LoginRequest): ApiResult<LoginVO>

    @GET("/api/pda/auth/me")
    suspend fun me(): ApiResult<LoginVO>

    @POST("/api/pda/auth/logout")
    suspend fun logout(): ApiResult<Unit>
}
