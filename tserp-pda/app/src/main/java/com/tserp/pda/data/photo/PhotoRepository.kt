package com.tserp.pda.data.photo

import com.tserp.pda.data.network.ApiService
import com.tserp.pda.data.network.unwrap
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 实拍图上传数据层（一书一拍）。
 * 图片是二进制大文件，v1 仅在线上传（不入离线队列）；离线由上层提示重试。
 */
@Singleton
class PhotoRepository @Inject constructor(
    private val api: ApiService,
) {
    /** 上传某图书实例的实拍图。首张为主图（由后端按顺序定）。 */
    suspend fun upload(itemCode: String, files: List<File>) {
        val requestId = UUID.randomUUID().toString()
        val parts = files.map { f ->
            val body = f.asRequestBody("image/jpeg".toMediaType())
            MultipartBody.Part.createFormData("files", f.name, body)
        }
        api.uploadItemPhotos(itemCode, requestId, parts).unwrap()
    }
}
