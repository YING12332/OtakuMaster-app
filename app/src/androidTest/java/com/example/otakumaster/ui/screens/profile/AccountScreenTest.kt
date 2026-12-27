package com.example.otakumaster.ui.screens.profile

import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.example.otakumaster.data.network.*
import com.example.otakumaster.data.network.api.AccountApi
import com.example.otakumaster.data.network.model.Session
import com.example.otakumaster.data.backup.*
import com.example.otakumaster.data.network.model.CloudBackup
import androidx.compose.runtime.mutableStateOf
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import com.example.otakumaster.ui.screens.settings.AppearanceViewModel
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking

class AccountScreenTest {
    @get:Rule val compose = createComposeRule()
    private val directory = InstrumentationRegistry.getInstrumentation().targetContext.noBackupFilesDir
    private val file = File(directory, "test-session")
    private var registration = false
    private val refreshGate = CountDownLatch(1)
    private val user = """{"uid":"u1","username":"测试者","level":"NORMAL","canContribute":true,"mustChangePassword":true,"createdAt":100,"avatarVersion":null}"""
    private val api = NetworkModule.client.newBuilder().addInterceptor { chain ->
        val request = chain.request()
        val (status, body) = when (request.url.encodedPath) {
            "/api/v1/config" -> 200 to """{"registrationEnabled":$registration,"maxBackupBytes":67108864,"maxCoverBytes":1048576,"coverMime":"image/webp","coverWidth":600,"coverHeight":900,"readFormatVersions":[1,2],"writeFormatVersion":2}"""
            "/api/v1/auth/register" -> 201 to user.replace("Password\":true", "Password\":false")
            "/api/v1/auth/login" -> 200 to """{"accessToken":"test-private-token","expiresAt":${System.currentTimeMillis()+60000},"user":${if (registration) user.replace("Password\":true", "Password\":false") else user}}"""
            "/api/v1/me/deactivate" -> 204 to ""
            "/api/v1/me" -> {
                refreshGate.await(10, TimeUnit.SECONDS)
                200 to user
            }
            "/api/v1/me/password" -> 204 to ""
            else -> 404 to "{}"
        }
        Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(status)
            .message("response").body(body.toResponseBody("application/json".toMediaType())).build()
    }.build().let { NetworkModule.retrofit(it).create(AccountApi::class.java) }

    @Test fun sessionIsEncryptedRestorableAndRejectsDamagedData() = runBlocking {
        val store = EncryptedSessionStore(file)
        try {
            AccountRepository(api, store).login("测试者", "temporary")
            assertFalse(file.readBytes().decodeToString().contains("test-private-token"))
            assertEquals("test-private-token", EncryptedSessionStore(file).read()?.accessToken)
            file.writeBytes(file.readBytes().dropLast(1).toByteArray())
            assertNull(store.read())
        } finally {
            store.write(null)
        }
    }

    private fun repository() = AccountRepository(api, object : SessionStore {
        override fun read(): Session? = null
        override fun write(value: Session?) = Unit
    })
    private fun enter(tag: String, value: String) = compose.onNodeWithTag(tag).performScrollTo().performTextInput(value)
    private fun waitFor(tag: String) = compose.waitUntil(10000) {
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    }
    private fun click(label: String) = compose.onNodeWithText(label).performScrollTo().performClick()

    @Test fun profileOnlyLinksToBackupAndAccountPages() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as android.app.Application
        var target = ""
        compose.setContent { OtakuMasterTheme {
            ProfileScreen(remember { AppearanceViewModel(app) }, onAccount = { target = "account" },
                onBackups = { target = "backups" }, onSettings = { target = "settings" })
        } }
        listOf("导出存档", "导入最近存档", "从文件导入", "退出登录", "修改密码", "注销账号").forEach {
            compose.onNodeWithText(it).assertDoesNotExist()
        }
        click("存档")
        compose.runOnIdle { assertEquals("backups", target) }
        click("云端账号")
        compose.runOnIdle { assertEquals("account", target) }
        click("设置")
        compose.runOnIdle { assertEquals("settings", target) }
    }

    @Test fun backupPageExposesImportDialogAndExportTypes() {
        var returned = false
        compose.setContent { OtakuMasterTheme { BackupScreen { returned = true } } }
        compose.onNodeWithText("导入最近存档").assertDoesNotExist()
        compose.onNodeWithContentDescription("导出存档").performClick()
        compose.onNodeWithText("完整存档").assertExists()
        compose.onNodeWithText("番剧清单").assertExists()
        compose.onNodeWithText("取消").assertDoesNotExist()
        compose.onNodeWithTag("backup_title").performTextInput("../bad")
        compose.onNodeWithText("导出").assertIsNotEnabled()
        androidx.test.espresso.Espresso.pressBack()
        compose.waitForIdle()
        if (compose.onAllNodesWithTag("backup_title").fetchSemanticsNodes().isNotEmpty())
            androidx.test.espresso.Espresso.pressBack()
        compose.onNodeWithContentDescription("导入存档").performClick()
        compose.onNodeWithContentDescription("从本地文件导入").assertExists()
        compose.onNodeWithText("分享 ID").assertExists()
        compose.onNodeWithTag("share_search").performTextInput("OM-TEST")
        compose.onNodeWithContentDescription("清空").performClick()
        compose.onNodeWithContentDescription("搜索").assertIsNotEnabled()
        compose.onNodeWithText("取消").assertDoesNotExist()
        androidx.test.espresso.Espresso.pressBack()
        compose.waitForIdle()
        if (compose.onAllNodesWithTag("share_search").fetchSemanticsNodes().isNotEmpty())
            androidx.test.espresso.Espresso.pressBack()
        compose.onNodeWithText("云端账号").assertDoesNotExist()
        compose.onNodeWithContentDescription("返回").performClick()
        compose.runOnIdle { assertTrue(returned) }
    }

    @Test fun croppedAvatarEncodesOnlySelectedSquareAsWebp() {
        val source = android.graphics.Bitmap.createBitmap(800, 400, android.graphics.Bitmap.Config.ARGB_8888)
        source.eraseColor(android.graphics.Color.RED)
        android.graphics.Canvas(source).drawRect(400f, 0f, 800f, 400f, android.graphics.Paint().apply {
            color = android.graphics.Color.BLUE
        })
        val encoded = encodeAvatar(source, AvatarCrop(x = 1f))
        assertTrue(encoded.size <= 524288)
        assertEquals("WEBP", String(encoded, 8, 4, Charsets.US_ASCII))
        val result = android.graphics.BitmapFactory.decodeByteArray(encoded, 0, encoded.size)
        assertEquals(256, result.width)
        assertEquals(256, result.height)
        assertEquals(android.graphics.Color.BLUE, result.getPixel(2, 128))
        assertEquals(android.graphics.Color.BLUE, result.getPixel(254, 128))
    }

    @Test fun swipeRevealsPinnedAndCloudOnlyActions() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as android.app.Application
        val model = BackupViewModel(app)
        val item = CloudBackup("id","b","share",false,"example.otaku_backup","FULL",2,30300,2000,99,"test-ui",null)
        val meta = BackupManifestData(2,"b",BackupManifest.createdAt(2000),BackupAppInfo("app","3",30300),
            BackupDatabaseInfo("db",7,7,"wal",null),BackupStatistics(1,1,1,1),emptyList(),BackupType.FULL,"alice")
        val local = LocalArchive(File("example.otaku_backup"),meta,item.sha256)
        val open = mutableStateOf(false)
        compose.setContent { OtakuMasterTheme {
            ArchiveCard(ArchiveRow(item.sha256, local, item, item.sha256 in model.pinChanges.collectAsState().value),
                "alice", true, open.value, model) { open.value = it }
        } }
        fun swipe() {
            compose.onNodeWithText("example").performTouchInput { swipeLeft() }
            compose.waitForIdle()
        }
        swipe()
        compose.onNodeWithText("仅删除云端").assertIsDisplayed()
        compose.onNodeWithText("删除").assertIsDisplayed()
        compose.onNodeWithText("置顶").performTouchInput { swipe(center, center.copy(x = center.x + width * 2.6f), 220) }
        compose.waitForIdle()
        compose.runOnIdle { assertFalse(open.value) }
        swipe()
        compose.onNodeWithText("置顶").performClick()
        compose.runOnIdle { assertTrue(item.sha256 in model.pins) }
        swipe()
        compose.onNodeWithText("取消置顶").performClick()
        compose.runOnIdle { assertFalse(item.sha256 in model.pins) }
        swipe()
        compose.onNodeWithText("仅删除云端").performClick()
        compose.runOnIdle { assertEquals(BackupDialog.DeleteCloud, model.dialog) }
    }

    @Test fun registrationLogsInAndCancellationKeepsAccount() {
        registration = true
        val accounts = repository()
        compose.setContent { OtakuMasterTheme {
            AccountScreen(remember { AccountViewModel(accounts) }) {}
        } }
        compose.waitUntil(10000) { compose.onAllNodesWithText("注册账号").fetchSemanticsNodes().isNotEmpty() }
        click("注册账号")
        enter("account_username", "测试者")
        enter("account_password", "password")
        enter("account_confirm", "password")
        click("注册并登录")
        waitFor("account_avatar")
        compose.onNodeWithText("更换头像").assertDoesNotExist()
        compose.onNodeWithTag("account_avatar").performClick()
        compose.onNodeWithText("更换头像").assertExists()
        compose.onNodeWithText("移除头像").assertDoesNotExist()
        compose.onNodeWithContentDescription("返回").performClick()
        compose.onNodeWithText("注册时间").assertExists()
        compose.onNodeWithText("修改密码").assertDoesNotExist()
        compose.onNodeWithText("退出登录").assertDoesNotExist()
        compose.onNodeWithText("注销账号").assertDoesNotExist()
        compose.onNodeWithContentDescription("账号设置").performClick()
        compose.onNodeWithText("修改密码").assertExists()
        compose.onNodeWithText("退出登录").assertExists()
        compose.onNodeWithContentDescription("返回").performClick()
        waitFor("account_avatar")
        compose.onNodeWithContentDescription("账号设置").performClick()
        click("注销账号")
        enter("account_password", "password")
        click("注销账号")
        compose.onNodeWithText("取消").performClick()
        assertNotNull(accounts.profile.value)
        click("注销账号")
        compose.onNodeWithText("确认注销").performClick()
        waitFor("account_username")
        assertNull(accounts.profile.value)
    }

    @Test fun slowProfileRefreshAllowsReturningToOfflineLibrary() {
        val accounts = repository()
        runBlocking { accounts.login("测试者", "temporary") }
        var returned = false
        try {
            compose.setContent { OtakuMasterTheme {
                AccountScreen(remember { AccountViewModel(accounts) }) { returned = true }
            } }
            waitFor("account_new_password")
            compose.onNodeWithContentDescription("返回").assertIsEnabled().performClick()
            compose.runOnIdle { assertTrue(returned) }
        } finally {
            refreshGate.countDown()
        }
    }

    @Test fun closedRegistrationAndTemporarySessionRequirePasswordChange() {
        val accounts = repository()
        compose.setContent { OtakuMasterTheme {
            AccountScreen(remember { AccountViewModel(accounts) }) {}
        } }
        waitFor("account_username")
        compose.onNodeWithText("注册账号").assertDoesNotExist()
        enter("account_username", "测试者")
        enter("account_password", "temporary")
        compose.onNodeWithText("登录").performScrollTo().performClick()
        waitFor("account_new_password")
        compose.onNodeWithText("注销账号").assertDoesNotExist()
        enter("account_password", "temporary")
        enter("account_new_password", "new-password")
        enter("account_confirm", "new-password")
        compose.onNodeWithText("确认改密").performScrollTo().performClick()
        waitFor("account_username")
        assertNull(accounts.profile.value)
    }
}
