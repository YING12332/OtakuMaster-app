package com.example.otakumaster.data.network

import com.example.otakumaster.data.network.api.AccountApi
import com.example.otakumaster.data.network.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.Normalizer
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

internal interface SessionStore {
    fun read(): Session?
    fun write(value: Session?)
}

internal class AccountRepository(
    private val api: AccountApi,
    private val store: SessionStore,
    private val avatarCache: AvatarCache? = null,
    private val now: () -> Long = System::currentTimeMillis
) {
    private val lock = Mutex()
    private var restored = false
    private var session: Session? = null
    private val current = MutableStateFlow<Profile?>(null)
    val profile = current.asStateFlow()
    private val picture = MutableStateFlow<Avatar?>(null)
    val avatar = picture.asStateFlow()
    private val deadline = MutableStateFlow<Long?>(null)

    // 仅在锁内执行，持久化完成后才发布登录状态。
    private suspend fun replace(next: Session?) = withContext(NonCancellable + Dispatchers.IO) {
        try {
            store.write(next)
        } catch (e: Exception) {
            if (next != null) throw CloudException("SESSION_STORAGE")
            publish(null)
            throw CloudException("SESSION_STORAGE")
        }
        publish(next)
    }

    private fun publish(next: Session?) {
        if (picture.value?.matches(next?.user) != true) {
            picture.value = null
            avatarCache?.clear()
        }
        session = next
        current.value = next?.user
        deadline.value = next?.expiresAt
    }

    suspend fun restore() = lock.withLock {
        if (!restored) {
            val saved = withContext(Dispatchers.IO) { store.read() }
            if (saved != null && saved.expiresAt > now() && saved.valid()) {
                withContext(Dispatchers.IO) {
                    if (saved.user.mustChangePassword == false) picture.value = avatarCache?.read(saved.user)
                    publish(saved)
                }
            } else if (saved != null) replace(null)
            else withContext(Dispatchers.IO) { avatarCache?.clear() }
            restored = true
        }
    }

    suspend fun expireIfNeeded() = lock.withLock {
        if ((session?.expiresAt ?: return@withLock) <= now()) replace(null)
    }

    suspend fun observeExpiry() {
        restore()
        deadline.collectLatest { until ->
            if (until != null) {
                delay((until - now()).coerceAtLeast(0))
                expireIfNeeded()
            }
        }
    }

    suspend fun config() = cloudBody { api.config() }

    suspend fun register(username: String, password: String): Profile {
        val name = username.trim()
        val normalized = Normalizer.normalize(name, Normalizer.Form.NFKC).lowercase()
        if (name.codePointsLength() > 32 || !Regex("[\\p{L}\\p{N}_-]{3,32}").matches(normalized)) {
            throw CloudException("USERNAME_FORMAT")
        }
        validateNewPassword(password)
        val user = cloudBody { api.register(Credentials(name, password)) }
        if (!user.valid()) throw CloudException("INVALID_RESPONSE")
        return user
    }

    suspend fun login(username: String, password: String) {
        restore()
        val name = username.trim()
        if (name.isEmpty() || name.codePointsLength() > 32 || password.isEmpty()) {
            throw CloudException("INVALID_ARGUMENT")
        }
        val next = cloudBody { api.login(Credentials(name, password)) }
        if (!next.valid()) throw CloudException("INVALID_RESPONSE")
        if (next.expiresAt <= now()) throw CloudException("SESSION_EXPIRED")
        lock.withLock { replace(next) }
    }

    // 先捕获请求所属的账号与令牌。网络等待期间不持锁，旧请求不能覆盖后来的登录。
    private suspend fun <T> authenticated(
        allowTemporary: Boolean = false,
        action: suspend (Session) -> T
    ): T {
        restore()
        val active = lock.withLock {
            val snapshot = session ?: throw CloudException("SESSION_EXPIRED")
            if (snapshot.expiresAt <= now()) {
                replace(null)
                throw CloudException("SESSION_EXPIRED")
            }
            if (!allowTemporary && snapshot.user.mustChangePassword != false) throw CloudException("PASSWORD_CHANGE_REQUIRED")
            snapshot
        }
        try {
            return action(active)
        } catch (e: CloudException) {
            when (e.code) {
                "SESSION_EXPIRED" -> updateIfCurrent(active, null)
                "PASSWORD_CHANGE_REQUIRED" -> updateIfCurrent(active, active.user.copy(mustChangePassword = true))
            }
            throw e
        }
    }

    private suspend fun updateIfCurrent(expected: Session, user: Profile?) = withContext(NonCancellable) {
        lock.withLock {
            val actual = session ?: return@withLock
            if (actual.accessToken == expected.accessToken && actual.user.uid == expected.user.uid) {
                if (user == null) replace(null)
                else if (actual.user != user) replace(Session(actual.accessToken, actual.expiresAt, user))
            }
        }
    }

    suspend fun <T> withSession(request: suspend (String) -> T): T =
        authenticated { active -> request(active.bearer()) }

    suspend fun refresh() = authenticated(allowTemporary = true) { active ->
        val user = cloudBody { api.profile(active.bearer()) }
        if (user.uid != active.user.uid || !user.valid()) throw CloudException("INVALID_RESPONSE")
        updateIfCurrent(active, user)
    }

    suspend fun uploadAvatar(bytes: ByteArray) = authenticated { active ->
        if (bytes.isEmpty() || bytes.size > MAX_AVATAR_BYTES) throw CloudException("INVALID_IMAGE")
        val part = MultipartBody.Part.createFormData("image", "avatar.webp",
            bytes.toRequestBody("image/webp".toMediaType()))
        val user = cloudBody { api.uploadAvatar(active.bearer(), part) }
        if (!user.valid() || user.uid != active.user.uid || user.avatarVersion == null)
            throw CloudException("INVALID_RESPONSE")
        updateIfCurrent(active, user)
        try {
            loadAvatar()
        } catch (e: CloudException) {
            if (e.code == "NETWORK") throw CloudException("AVATAR_PENDING")
            throw e
        }
    }

    suspend fun deleteAvatar() = authenticated { active ->
        cloudResponse { api.deleteAvatar(active.bearer()) }
        updateIfCurrent(active, active.user.copy(avatarVersion = null))
    }

    suspend fun loadAvatar() {
        val user = current.value ?: return
        if (user.mustChangePassword != false || user.avatarVersion == null || picture.value?.matches(user) == true) return
        authenticated { active ->
            if (user != active.user) return@authenticated
            val response = try {
                cloudResponse { api.avatar(active.bearer()) }
            } catch (e: CloudException) {
                if (e.code != "NOT_FOUND") throw e
                updateIfCurrent(active, user.copy(avatarVersion = null))
                return@authenticated
            }
            val version = response.headers()["X-Avatar-Version"]
            val bytes = response.body()?.use { it.bytes() } ?: throw CloudException("INVALID_RESPONSE")
            if (version == null || bytes.size !in 1..MAX_AVATAR_BYTES || bytes.avatarHash() != version) {
                throw CloudException("INVALID_RESPONSE")
            }
            // 读取期间可能已切换账号、替换或删除头像。
            lock.withLock {
                if (session !== active) return@withLock
                withContext(NonCancellable + Dispatchers.IO) {
                    if (version != user.avatarVersion) {
                        replace(Session(active.accessToken, active.expiresAt, user.copy(avatarVersion = version)))
                    }
                    val image = Avatar(user.uid, version, bytes)
                    avatarCache?.save(image)
                    picture.value = image
                }
            }
        }
    }

    suspend fun changePassword(currentPassword: String, newPassword: String) =
        authenticated(allowTemporary = true) { active ->
            validateNewPassword(newPassword)
            if (currentPassword == newPassword) throw CloudException("PASSWORD_UNCHANGED")
            cloudResponse { api.password(active.bearer(), PasswordChange(currentPassword, newPassword)) }
            updateIfCurrent(active, null)
        }

    suspend fun deactivate(password: String) = authenticated { active ->
        cloudResponse { api.deactivate(active.bearer(), Deactivation(password)) }
        updateIfCurrent(active, null)
    }

    suspend fun logout() = authenticated(allowTemporary = true) { active ->
        try {
            cloudResponse { api.logout(active.bearer()) }
            Unit
        } finally {
            updateIfCurrent(active, null)
        }
    }

    private fun Session.bearer() = "Bearer $accessToken"
    private fun Session.valid() = !accessToken.isNullOrBlank() &&
        accessToken.all { it.code in 33..126 } && user.valid()

    // Gson 可绕过 Kotlin 构造器，服务端缺字段时连非空引用也需要检查。
    private fun Profile?.valid() = this != null && !uid.isNullOrBlank() && !username.isNullOrBlank() &&
        level in setOf("NORMAL", "TRUSTED") && createdAt > 0 && canContribute != null && mustChangePassword != null
    private fun String.codePointsLength() = codePointCount(0, length)
    private fun validateNewPassword(password: String) {
        if (password.codePointsLength() !in 8..128) throw CloudException("PASSWORD_LENGTH")
    }
}
