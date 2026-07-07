package com.tserp.pda.data.network

import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Query

interface ApiService {

    /** 实拍图上传（一书一拍）：multipart；itemCode+requestId 走 query，files 走 part */
    @Multipart
    @POST("/api/pda/item/photos")
    suspend fun uploadItemPhotos(
        @Query("itemCode") itemCode: String,
        @Query("requestId") requestId: String,
        @Part files: List<MultipartBody.Part>,
    ): ApiResult<Unit>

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

    @retrofit2.http.GET("/api/pda/pick/waves")
    suspend fun pickWaves(): ApiResult<List<WaveVO>>

    @POST("/api/pda/pick/claim/{waveId}")
    suspend fun pickClaim(@retrofit2.http.Path("waveId") waveId: Long): ApiResult<WaveVO>

    @POST("/api/pda/pick/next")
    suspend fun pickNext(@retrofit2.http.Query("waveId") waveId: Long): ApiResult<PickTaskVO?>

    @POST("/api/pda/pick/confirm")
    suspend fun pickConfirm(
        @retrofit2.http.Query("requestId") requestId: String,
        @retrofit2.http.Query("taskId") taskId: Long,
        @retrofit2.http.Query("itemCode") itemCode: String,
    ): ApiResult<PickTaskVO>

    @POST("/api/pda/pick/lack")
    suspend fun pickLack(
        @retrofit2.http.Query("requestId") requestId: String,
        @retrofit2.http.Query("taskId") taskId: Long,
    ): ApiResult<Unit>

    // ---- 收书现场评估（A4） ----

    @GET("/api/pda/acquisition/index")
    suspend fun acquisitionIndex(
        @retrofit2.http.Query("since") since: Long,
        @retrofit2.http.Query("limit") limit: Int = 1000,
    ): ApiResult<List<AcqIndexRow>>

    @GET("/api/pda/acquisition/rules")
    suspend fun acquisitionRules(): ApiResult<List<PricingRuleVO>>

    // ---- 采购批次（分拣归集） ----

    @GET("/api/pda/purchase/suppliers")
    suspend fun suppliers(): ApiResult<List<SupplierVO>>

    @GET("/api/pda/purchase/open-batches")
    suspend fun openBatches(): ApiResult<List<PurchaseBatchVO>>

    @POST("/api/pda/purchase/batch")
    suspend fun createBatch(@Body req: BatchCreateReq): ApiResult<PurchaseBatchVO>
}
