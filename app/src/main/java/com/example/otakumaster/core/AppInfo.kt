package com.example.otakumaster.core

import com.example.otakumaster.BuildConfig

/** 关于页、版本检查和启动记录共用当前构建的版本信息。 */
object AppInfo {
    val VERSION_CODE: Int = BuildConfig.VERSION_CODE
    val VERSION_NAME: String = BuildConfig.VERSION_NAME
}
