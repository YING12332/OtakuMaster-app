package com.example.otakumaster.benchmark.search

import android.os.Build
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.otakumaster.core.search.pinyin.AndroidIcuPinyinProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** 单独运行的设备性能测试，不启动 Activity，不访问正式数据库，不将耗时目标写成易波动的断言。 */
@RunWith(AndroidJUnit4::class)
class HomeSearchPerformanceTest {
    private fun runCases(sizes: List<Int>, unique: Boolean) = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        fun report(line: String) {
            Log.i("OtakuSearchPerf", line)
            instrumentation.sendStatus(2, android.os.Bundle().apply { putString("stream", "$line\n") })
        }
        report("DEVICE model=${Build.MODEL} sdk=${Build.VERSION.SDK_INT} unique=$unique")
        val selected = InstrumentationRegistry.getArguments().getString("otakuSearchSize")?.let { raw ->
            val size = raw.toInt()
            require(size in sizes) { "otakuSearchSize must be one of $sizes" }
            listOf(size)
        } ?: sizes
        for (size in selected) {
            HomeSearchBenchmark.run(size, unique, AndroidIcuPinyinProvider(), emit = ::report)
        }
    }
    @Test fun normalRepeatedTitles() = runCases(listOf(100, 1000, 5000, 10000), false)
    @Test fun normalUniqueTitles() = runCases(listOf(100, 1000, 5000, 10000), true)
    @Test fun extremeRepeatedTitles() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("otakuSearchStress") == "true")
        runCases(listOf(50000, 100000), false)
    }
    @Test fun extremeUniqueTitles() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("otakuSearchStress") == "true")
        // 大量长标题可能显著增加堆占用，极端测试必须单独显式运行。
        runCases(listOf(50000, 100000), true)
    }
}
