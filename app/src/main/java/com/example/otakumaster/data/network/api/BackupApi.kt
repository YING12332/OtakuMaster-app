package com.example.otakumaster.data.network.api

import com.example.otakumaster.data.network.model.*
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.*

internal interface BackupApi {
    @GET("api/v1/me/backups?pageSize=100")
    suspend fun list(@Header("Authorization") auth: String, @Query("page") page: Int): Response<BackupPage>

    @GET("api/v1/me/backup-quota")
    suspend fun quota(@Header("Authorization") auth: String): Response<Quota>

    @Multipart
    @POST("api/v1/me/backups")
    suspend fun upload(@Header("Authorization") auth: String, @Header("Idempotency-Key") key: String,
                       @Part file: MultipartBody.Part): Response<UploadResult>

    @PATCH("api/v1/me/backups/{id}")
    suspend fun sharing(@Header("Authorization") auth: String, @Path("id") id: String,
                        @Body state: Sharing): Response<CloudBackup>

    @DELETE("api/v1/me/backups/{id}")
    suspend fun delete(@Header("Authorization") auth: String, @Path("id") id: String): Response<Quota>

    @Streaming
    @GET("api/v1/me/backups/{id}/download")
    suspend fun download(@Header("Authorization") auth: String, @Path("id") id: String): Response<ResponseBody>

    @POST("api/v1/shares/preview")
    suspend fun preview(@Body key: ShareKey): Response<SharePreview>

    @Streaming
    @POST("api/v1/shares/download")
    suspend fun shared(@Body key: ShareKey): Response<ResponseBody>
}
