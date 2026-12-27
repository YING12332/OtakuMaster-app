package com.example.otakumaster.data.network

import com.example.otakumaster.data.network.api.VersionApi
import com.example.otakumaster.data.network.api.AccountApi
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.io.IOException
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object NetworkModule {

    private val origin = "https://ying12332.top/".toHttpUrl()

    internal val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            // 账号请求不能跟随重定向转发口令，写入失败由用户明确重试。
            .followRedirects(false)
            .retryOnConnectionFailure(false)
            .addInterceptor { chain ->
                val request = chain.request()
                val url = request.url
                if (!url.isHttps || url.host != origin.host || url.port != origin.port) {
                    throw IOException("Untrusted API origin")
                }
                chain.proceed(request)
            }
            .callTimeout(25, TimeUnit.SECONDS)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    internal fun retrofit(client: OkHttpClient): Retrofit =
        Retrofit.Builder()
            .baseUrl(origin)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

    private val retrofit by lazy { retrofit(client) }
    internal val accountApi by lazy { retrofit.create(AccountApi::class.java) }

    // 大文件传输采用独立的读写超时，保留 Retrofit 协程取消能力。
    internal val transferRetrofit by lazy {
        retrofit(client.newBuilder().callTimeout(0, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS).writeTimeout(60, TimeUnit.SECONDS).build())
    }

    val versionApi: VersionApi by lazy {
        retrofit.create(VersionApi::class.java)
    }
}
