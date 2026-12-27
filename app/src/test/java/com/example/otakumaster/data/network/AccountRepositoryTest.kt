package com.example.otakumaster.data.network

import com.example.otakumaster.data.network.api.AccountApi
import com.example.otakumaster.data.network.model.Session
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.util.concurrent.ConcurrentLinkedQueue

class AccountRepositoryTest {
    private val profile = """{"uid":"u1","username":"测试者","level":"NORMAL","canContribute":true,"mustChangePassword":false,"createdAt":100,"avatarVersion":null}"""
    private fun session(token: String = "first", user: String = profile) =
        """{"accessToken":"$token","expiresAt":5000,"user":$user}"""
    private var now = 1000L
    private val store = object : SessionStore {
        var saved: Session? = null
        override fun read() = saved
        override fun write(value: Session?) { saved = value }
    }
    private val replies = ConcurrentLinkedQueue<Pair<Int, String>>()
    private val sent = mutableListOf<Request>()
    private var avatarResponse: ByteArray? = null
    private val api = NetworkModule.client.newBuilder().addInterceptor { chain ->
        val request = chain.request()
        sent += request
        if (request.method == "GET" && request.url.encodedPath.endsWith("/avatar")) {
            val data = requireNotNull(avatarResponse)
            return@addInterceptor Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(200).message("OK").header("X-Avatar-Version", hash(data))
                .body(data.toResponseBody("image/webp".toMediaType())).build()
        }
        val (status, body) = replies.remove()
        if (status == 0) throw IOException("offline")
        Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(status)
            .message("response").body(body.toResponseBody("application/json".toMediaType())).build()
    }.build().let { NetworkModule.retrofit(it).create(AccountApi::class.java) }
    private fun repository() = AccountRepository(api, store) { now }
    private val repo = repository()
    private fun hash(data: ByteArray) = java.security.MessageDigest.getInstance("SHA-256")
        .digest(data).joinToString("") { "%02x".format(it) }

    @Test fun avatarUsesDownloadVersionAndOnlyOneMultipartPart() = runBlocking {
        val data = "server-avatar".toByteArray()
        avatarResponse = data
        replies.add(200 to session())
        repo.login("测试者", "password")
        replies.add(200 to profile.replace("null", "\"${"a".repeat(64)}\""))
        repo.uploadAvatar("image".toByteArray())
        assertEquals(listOf("POST", "PUT", "GET"), sent.map { it.method })
        val upload = sent[1]
        assertEquals("/api/v1/me/avatar", upload.url.encodedPath)
        assertEquals("Bearer first", upload.header("Authorization"))
        val body = upload.body as MultipartBody
        assertEquals(1, body.size)
        assertTrue(body.part(0).headers!!["Content-Disposition"]!!.contains("name=\"image\""))
        assertEquals("image/webp", body.part(0).body.contentType().toString())
        assertEquals(hash(data), store.saved?.user?.avatarVersion)
        assertArrayEquals(data, repo.avatar.value?.bytes)
        replies.add(422 to """{"code":"INVALID_IMAGE"}""")
        expectError("INVALID_IMAGE") { repo.uploadAvatar("bad".toByteArray()) }
        assertArrayEquals(data, repo.avatar.value?.bytes)
        replies.add(204 to "")
        repo.deleteAvatar()
        assertEquals("DELETE", sent.last().method)
        assertNull(repo.avatar.value)
        assertNull(store.saved?.user?.avatarVersion)
    }

    @Test fun privateCacheRestoresOfflineAndClearsOnLogout() = runBlocking {
        val cache = java.nio.file.Files.createTempDirectory("avatar-test").toFile()
        val data = "test-avatar".toByteArray()
        avatarResponse = data
        val user = profile.replace("null", "\"${hash(data)}\"")
        val first = AccountRepository(api, store, AvatarCache(cache)) { now }
        replies.add(200 to session(user = user))
        first.login("测试者", "password")
        first.loadAvatar()
        val second = AccountRepository(api, store, AvatarCache(cache)) { now }
        second.restore()
        assertArrayEquals(data, second.avatar.value?.bytes)
        assertEquals(2, sent.size)
        replies.add(204 to "")
        second.logout()
        assertNull(second.avatar.value)
        assertTrue(cache.listFiles().orEmpty().isEmpty())
        assertTrue(cache.delete())
    }

    @Test fun newVersionInvalidatesPrivateFileEvenWhenOffline() = runBlocking {
        val cache = java.nio.file.Files.createTempDirectory("avatar-test").toFile()
        val data = "first".toByteArray()
        avatarResponse = data
        val client = AccountRepository(api, store, AvatarCache(cache)) { now }
        replies.add(200 to session(user = profile.replace("null", "\"${hash(data)}\"")))
        client.login("测试者", "password")
        client.loadAvatar()
        assertEquals(1, cache.listFiles()?.size)
        replies.add(200 to profile.replace("null", "\"${"b".repeat(64)}\""))
        client.refresh()
        assertNull(client.avatar.value)
        assertTrue(cache.listFiles().orEmpty().isEmpty())
        assertTrue(cache.delete())
    }
    private suspend fun expectError(code: String, block: suspend () -> Unit) {
        try {
            block()
            fail("Expected $code")
        } catch (e: CloudException) {
            assertEquals(code, e.code)
        }
    }

    @Test fun registrationAndLoginAreSeparateAndPasswordsArePreserved() = runBlocking {
        replies.add(201 to profile)
        replies.add(200 to session())
        repo.register(" 测试者 ", " 123456 ")
        assertNull(store.saved)
        repo.login("测试者", " 123456 ")
        assertEquals("u1", repo.profile.value?.uid)
        assertEquals(listOf("/api/v1/auth/register", "/api/v1/auth/login"), sent.map { it.url.encodedPath })
        sent.forEach {
            assertEquals("https", it.url.scheme)
            assertEquals("ying12332.top", it.url.host)
            assertNull(it.header("Authorization"))
            assertEquals("""{"username":"测试者","password":" 123456 "}""", Buffer().apply { it.body!!.writeTo(this) }.readUtf8())
        }
    }

    @Test fun restoreUsesAbsoluteExpirationAndKeepsOfflineProfile() = runBlocking {
        replies.add(200 to session())
        repo.login("测试者", "password")
        val reopened = repository()
        reopened.restore()
        assertEquals("测试者", reopened.profile.value?.username)
        replies.add(0 to "")
        expectError("NETWORK") { reopened.refresh() }
        assertNotNull(reopened.profile.value)
        now = 5000
        reopened.expireIfNeeded()
        assertNull(reopened.profile.value)
        assertNull(store.saved)
    }

    @Test fun wrongPasswordPreservesSessionAndExpiredSessionRevokesIt() = runBlocking {
        replies.add(200 to session())
        repo.login("测试者", "password")
        replies.add(401 to """{"code":"INVALID_CREDENTIALS"}""")
        expectError("INVALID_CREDENTIALS") { repo.changePassword("incorrect", "12345678") }
        assertNotNull(repo.profile.value)
        replies.add(401 to """{"code":"SESSION_EXPIRED"}""")
        expectError("SESSION_EXPIRED") { repo.refresh() }
        assertNull(repo.profile.value)
        assertNull(store.saved)
        assertEquals("Bearer first", sent.last().header("Authorization"))
    }

    @Test fun temporaryPasswordLimitsActionsAndPasswordChangeEndsSession() = runBlocking {
        replies.add(200 to session(user = profile.replace("false", "true")))
        repo.login("测试者", "temporary")
        expectError("PASSWORD_CHANGE_REQUIRED") { repo.deactivate("temporary") }
        assertEquals(1, sent.size)
        replies.add(204 to "")
        repo.changePassword("temporary", "new-password")
        assertEquals("PUT", sent.last().method)
        assertEquals("/api/v1/me/password", sent.last().url.encodedPath)
        assertNull(store.saved)
        assertNull(repo.profile.value)
    }

    @Test fun offlineLogoutStillRemovesStoredCredentials() = runBlocking {
        replies.add(200 to session())
        repo.login("测试者", "password")
        replies.add(0 to "")
        expectError("NETWORK") { repo.logout() }
        assertNull(store.saved)
        assertNull(repo.profile.value)
    }

    @Test fun configAndNonJsonProxyFailureAreHandledWithoutCredentials() = runBlocking {
        replies.add(200 to """{"registrationEnabled":false,"maxBackupBytes":67108864,"maxCoverBytes":1048576,"coverMime":"image/webp","coverWidth":600,"coverHeight":900,"readFormatVersions":[1,2],"writeFormatVersion":2}""")
        assertFalse(repo.config().registrationEnabled)
        assertEquals("/api/v1/config", sent.single().url.encodedPath)
        replies.add(502 to "<html>Error</html>")
        expectError("HTTP_502") { repo.config() }
    }

    @Test fun lateExpiryCannotSignOutNewTokenForSameUser() = runBlocking {
        replies.add(200 to session())
        repo.login("测试者", "password")
        val started = CompletableDeferred<Unit>()
        val respond = CompletableDeferred<Unit>()
        val stale = async {
            expectError("SESSION_EXPIRED") {
                repo.withSession {
                    started.complete(Unit)
                    respond.await()
                    throw CloudException("SESSION_EXPIRED")
                }
            }
        }
        started.await()
        replies.add(204 to "")
        repo.logout()
        replies.add(200 to session("second"))
        repo.login("测试者", "password")
        respond.complete(Unit)
        stale.await()
        assertEquals("second", store.saved?.accessToken)
        assertNotNull(repo.profile.value)
    }

    @Test fun deactivationOnlyClearsAfterConfirmationFromServer() = runBlocking {
        replies.add(200 to session())
        repo.login("测试者", "password")
        replies.add(401 to """{"code":"INVALID_CREDENTIALS"}""")
        expectError("INVALID_CREDENTIALS") { repo.deactivate("wrong") }
        assertNotNull(store.saved)
        replies.add(204 to "")
        repo.deactivate("password")
        assertEquals("/api/v1/me/deactivate", sent.last().url.encodedPath)
        assertNull(store.saved)
    }

    @Test fun invalidRegistrationNeverSendsPassword() = runBlocking {
        expectError("USERNAME_FORMAT") { repo.register("a b", "12345678") }
        expectError("PASSWORD_LENGTH") { repo.register("测试者", "123456😀") }
        assertTrue(sent.isEmpty())
    }

    @Test fun malformedLoginCannotCreatePartialSession() = runBlocking {
        replies.add(200 to """{"accessToken":"unexpected","expiresAt":5000}""")
        expectError("INVALID_RESPONSE") { repo.login("测试者", "password") }
        replies.add(200 to session(user = """{"uid":"u1","username":"测试者"}"""))
        expectError("INVALID_RESPONSE") { repo.login("测试者", "password") }
        assertNull(store.saved)
    }

    @Test fun serverCanRestrictExistingSessionWithoutSigningOut() = runBlocking {
        replies.add(200 to session())
        repo.login("测试者", "password")
        replies.add(403 to """{"code":"PASSWORD_CHANGE_REQUIRED"}""")
        expectError("PASSWORD_CHANGE_REQUIRED") { repo.deactivate("password") }
        assertEquals(true, repo.profile.value?.mustChangePassword)
        assertEquals(true, store.saved?.user?.mustChangePassword)
        replies.add(204 to "")
        repo.logout()
        assertNull(store.saved)
    }

    @Test fun untrustedOriginsAreRejectedBeforeSendingCredentials() {
        for (host in listOf("http://ying12332.top/", "https://example.org/", "https://ying12332.top:444/")) {
            val request = Request.Builder().url(host).header("Authorization", "Bearer example").build()
            val client = NetworkModule.client.newBuilder().addInterceptor { error("Unexpected transmission") }.build()
            try {
                client.newCall(request).execute().close()
                fail("Unexpected transmission")
            } catch (_: IOException) { }
        }
    }
}
