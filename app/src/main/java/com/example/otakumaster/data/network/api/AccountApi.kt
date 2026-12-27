package com.example.otakumaster.data.network.api

import com.example.otakumaster.data.network.model.*
import retrofit2.Response
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.http.*

internal interface AccountApi {
    @GET("api/v1/config")
    suspend fun config(): Response<ClientConfig>

    @POST("api/v1/auth/register")
    suspend fun register(@Body body: Credentials): Response<Profile>

    @POST("api/v1/auth/login")
    suspend fun login(@Body body: Credentials): Response<Session>

    @GET("api/v1/me")
    suspend fun profile(@Header("Authorization") bearer: String): Response<Profile>

    @Multipart
    @PUT("api/v1/me/avatar")
    suspend fun uploadAvatar(@Header("Authorization") bearer: String, @Part image: MultipartBody.Part): Response<Profile>

    @GET("api/v1/me/avatar")
    suspend fun avatar(@Header("Authorization") bearer: String): Response<ResponseBody>

    @DELETE("api/v1/me/avatar")
    suspend fun deleteAvatar(@Header("Authorization") bearer: String): Response<Unit>

    @PUT("api/v1/me/password")
    suspend fun password(@Header("Authorization") bearer: String, @Body body: PasswordChange): Response<Unit>

    @POST("api/v1/me/deactivate")
    suspend fun deactivate(@Header("Authorization") bearer: String, @Body body: Deactivation): Response<Unit>

    @POST("api/v1/auth/logout")
    suspend fun logout(@Header("Authorization") bearer: String): Response<Unit>
}
