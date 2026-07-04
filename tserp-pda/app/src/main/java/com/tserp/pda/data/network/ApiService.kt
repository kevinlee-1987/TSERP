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

    @POST("/api/pda/scan")
    suspend fun scan(@Body req: ScanRequest): ApiResult<ScanVO>

    @POST("/api/pda/inbound")
    suspend fun inbound(@Body req: InboundRequest): ApiResult<InboundVO>

    @POST("/api/pda/bind-location")
    suspend fun bindLocation(@Body req: BindLocationRequest): ApiResult<Unit>

    @POST("/api/pda/inbound/code-segment")
    suspend fun codeSegment(@retrofit2.http.Query("count") count: Int = 100): ApiResult<List<String>>

    @POST("/api/pda/move")
    suspend fun move(@Body req: MoveRequest): ApiResult<Unit>

    @retrofit2.http.GET("/api/pda/item/{itemCode}")
    suspend fun itemDetail(@retrofit2.http.Path("itemCode") itemCode: String): ApiResult<ItemDetailVO>
}
