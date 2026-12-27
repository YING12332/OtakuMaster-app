package com.example.otakumaster.core

import com.example.otakumaster.BuildConfig

/** 关于页、版本检查和启动记录共用当前构建的版本信息。 */
object AppInfo {
    val VERSION_CODE: Int = BuildConfig.VERSION_CODE
    val VERSION_NAME: String = displayVersion(BuildConfig.VERSION_NAME, VERSION_CODE)

    fun displayVersion(name: String?, code: Int): String {
        val version = Regex("""^v?(\d+\.\d+\.\d+)""").find(name.orEmpty())
        return version?.groupValues?.get(1) ?: "${code / 10000}.${code / 100 % 100}.${code % 100}"
    }
}
