package com.example.otakumaster.ui.screens.home

import android.util.Log
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Compose 最小化环境诊断测试。
 *
 * 用于区分 Compose 测试环境初始化问题与
 * OtakuMaster 首页组件自身的交互问题。
 *
 * 不访问数据库，不加载正式首页，
 * 不使用自定义主题和动画组件。
 */
@RunWith(AndroidJUnit4::class)
class HomeComposeSmokeTest {

    init {
        Log.d("OtakuUiSmoke", "01 测试类实例已创建")
    }

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun beforeTest() {
        Log.d("OtakuUiSmoke", "02 测试 Rule 初始化完成")
    }

    @Test
    fun basicComposeRenderingWorks() {
        Log.d("OtakuUiSmoke", "03 已进入测试方法")

        compose.setContent {
            Text("Compose Smoke Test")
        }

        Log.d("OtakuUiSmoke", "04 setContent 完成")

        compose.onNodeWithText("Compose Smoke Test")
            .assertIsDisplayed()

        Log.d("OtakuUiSmoke", "05 文字显示验证通过")
    }
}