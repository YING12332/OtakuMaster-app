package com.example.otakumaster.data.network

import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import kotlinx.coroutines.ensureActive
import retrofit2.Response
import java.io.IOException
import kotlin.coroutines.coroutineContext

internal class CloudException(
    val code: String,
    val status: Int? = null,
    val retryAfter: Long? = null,
    val requestId: String? = null,
    val details: JsonObject? = null
) : Exception(code)

internal suspend fun <T> cloudResponse(request: suspend () -> Response<T>): Response<T> {
    val response = try {
        request()
    } catch (e: IOException) {
        coroutineContext.ensureActive()
        throw CloudException("NETWORK")
    } catch (e: JsonParseException) {
        throw CloudException("INVALID_RESPONSE")
    }
    if (response.isSuccessful) return response
    // 代理可能只返回 HTML。错误正文与服务器提示均不直接显示或记录。
    val error = response.errorBody()?.use {
        runCatching { JsonParser.parseString(it.string()).asJsonObject }.getOrNull()
    }
    fun field(key: String) = error?.get(key)?.takeIf { it.isJsonPrimitive }?.asString
    throw CloudException(
        field("code") ?: "HTTP_${response.code()}", response.code(),
        response.headers()["Retry-After"]?.toLongOrNull(),
        response.headers()["X-Request-Id"] ?: field("requestId"),
        error?.get("details")?.takeIf { it.isJsonObject }?.asJsonObject
    )
}

internal suspend fun <T : Any> cloudBody(request: suspend () -> Response<T>): T =
    cloudResponse(request).body() ?: throw CloudException("INVALID_RESPONSE")
