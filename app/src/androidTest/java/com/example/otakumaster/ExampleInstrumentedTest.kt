package com.example.otakumaster

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 校验自动化测试运行在独立测试 App 上，而不是日常使用的 App。
 */
@RunWith(AndroidJUnit4::class)
class ExampleInstrumentedTest {
    @Test
    fun useAppContext() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        // 测试目标必须是专用构建类型，防止误将正式应用作为测试目标。
        assertEquals(
            "自动化测试必须使用独立的 instrumented 构建类型",
            "com.example.otakumaster.instrumented",
            appContext.packageName
        )
    }
}
