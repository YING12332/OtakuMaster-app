package com.example.otakumaster.core.search.pinyin

import android.icu.text.Transliterator

/** API 29+ 原生 ICU；本项目 minSdk 33。仅在首次后台构建标题时创建转换器。 */
class AndroidIcuPinyinProvider : PinyinProvider {
    private val transliterator by lazy { Transliterator.getInstance("Han-Latin") }

    // 一个转换器可供多个搜索任务使用，但不并发调用可变的 ICU 实例。
    @Synchronized
    override fun readingsOf(codePoint: Int): List<String> {
        if (Character.UnicodeScript.of(codePoint) != Character.UnicodeScript.HAN) return emptyList()
        val original = String(Character.toChars(codePoint))
        val converted = transliterator.transliterate(original)
        return if (converted == original) emptyList() else listOf(converted)
    }
}
