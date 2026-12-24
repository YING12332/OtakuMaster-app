package com.example.otakumaster.core

/** 存档使用固定字符串，调整枚举名或顺序时保持 storedValue 不变。 */
enum class ThemeMode(val storedValue: String) {
    System("system"),
    Light("light"),
    Dark("dark")
}

enum class GlassQuality(val storedValue: String) {
    Off("off"),
    Standard("standard"),
    Full("full"),
    Custom("custom")
}
