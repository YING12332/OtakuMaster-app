package com.example.otakumaster.ui.screens.profile

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import com.example.otakumaster.data.network.AccountRepository
import com.example.otakumaster.data.network.CloudException
import kotlinx.coroutines.launch

internal enum class AccountForm { Login, Register, Manage, Avatar, Settings, Change, Deactivate }

internal class AccountViewModel(private val accounts: AccountRepository) : ViewModel() {
    val profile = accounts.profile
    var editing by mutableStateOf<Bitmap?>(null)
        private set
    private var editorUid: String? = null
    var form by mutableStateOf(AccountForm.Login)
        private set
    var username by mutableStateOf("")
    var notice by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var refreshing by mutableStateOf(false)
        private set
    var registration by mutableStateOf<Boolean?>(null)
        private set
    var loadingConfig by mutableStateOf(false)
        private set

    init {
        loadConfig()
        viewModelScope.launch {
            profile.collect { account ->
                if (account?.uid != editorUid || account?.mustChangePassword == true) cancelCrop()
            }
        }
        viewModelScope.launch {
            accounts.restore()
            accounts.expireIfNeeded()
            if (profile.value != null) {
                form = AccountForm.Manage
                refresh()
            }
        }
    }

    fun loadConfig() {
        if (loadingConfig) return
        loadingConfig = true
        viewModelScope.launch {
            try {
                registration = accounts.config().registrationEnabled
            } catch (e: CloudException) {
                registration = null
            } finally {
                loadingConfig = false
            }
        }
    }

    fun open(target: AccountForm) {
        form = target
        notice = null
    }

    fun checkExpiry() {
        viewModelScope.launch { accounts.expireIfNeeded() }
    }

    fun refresh() {
        if (busy || refreshing) return
        refreshing = true
        notice = null
        viewModelScope.launch {
            try {
                accounts.refresh()
                accounts.loadAvatar()
            } catch (e: CloudException) {
                notice = e.label()
            } finally {
                refreshing = false
            }
        }
    }

    fun selectAvatar(context: Context, uri: Uri, uid: String) = execute {
        try {
            val bitmap = withContext(Dispatchers.IO) { decodeAvatar(context, uri) }
            if (profile.value?.uid == uid) {
                editorUid = uid
                editing = bitmap
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            notice = "无法读取图片，请重新选择"
        }
    }

    fun cancelCrop() {
        editing = null
        editorUid = null
    }

    fun saveAvatar(crop: AvatarCrop) = execute {
        val source = editing ?: return@execute
        val uid = editorUid
        cancelCrop()
        val bytes = try {
            withContext(Dispatchers.Default) { encodeAvatar(source, crop) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            throw CloudException("INVALID_IMAGE")
        }
        if (profile.value?.uid != uid) return@execute
        accounts.uploadAvatar(bytes)
    }

    fun dismissNotice() { notice = null }

    private fun execute(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        notice = null
        viewModelScope.launch {
            try {
                action()
            } catch (e: CloudException) {
                if (e.code == "REGISTRATION_CLOSED") {
                    registration = false
                    form = AccountForm.Login
                }
                notice = e.label()
            } finally {
                busy = false
            }
        }
    }

    fun submit(mode: AccountForm, password: String, newPassword: String, confirm: String) {
        if (busy) return
        if (mode == AccountForm.Register && password != confirm ||
            mode == AccountForm.Change && newPassword != confirm) {
            notice = "两次输入的密码不一致"
            return
        }
        execute {
            when (mode) {
                AccountForm.Login, AccountForm.Register -> {
                    val name = username.trim()
                    if (mode == AccountForm.Register) {
                        if (registration != true) throw CloudException("REGISTRATION_CLOSED")
                        accounts.register(name, password)
                        form = AccountForm.Login
                    }
                    try {
                        accounts.login(name, password)
                        form = AccountForm.Manage
                    } catch (e: CloudException) {
                        if (mode != AccountForm.Register) throw e
                        notice = "注册成功，自动登录失败。请重新登录。${e.label()}"
                        return@execute
                    }
                    accounts.loadAvatar()
                }
                AccountForm.Change -> {
                    accounts.changePassword(password, newPassword)
                    form = AccountForm.Login
                    notice = "密码已修改，请重新登录"
                }
                AccountForm.Deactivate -> {
                    accounts.deactivate(password)
                    username = ""
                    form = AccountForm.Login
                    notice = "账号已注销，本机番剧和存档已保留"
                }
                AccountForm.Manage, AccountForm.Avatar, AccountForm.Settings -> return@execute
            }
        }
    }

    fun logout() = execute {
        try {
            accounts.logout()

        } catch (e: CloudException) {
            notice = if (e.code == "SESSION_STORAGE") e.label()
                else "已退出本机登录，未能确认服务器会话已撤销"
        }
        username = ""
        form = AccountForm.Login
    }
}

private fun CloudException.label(): String = when (code) {
    "INVALID_IMAGE", "FILE_TOO_LARGE", "UNSUPPORTED_MEDIA_TYPE" -> "头像格式或大小不符合要求，请重新选择"
    "AVATAR_PENDING" -> "头像已保存，请稍后刷新查看"
    "INVALID_ARGUMENT" -> "请检查用户名和密码"
    "USERNAME_FORMAT" -> "用户名需为 3–32 个字符，可用文字、数字、下划线和短横线"
    "USERNAME_TAKEN" -> "用户名已被占用"
    "PASSWORD_LENGTH" -> "新密码需为 8–128 个字符"
    "PASSWORD_UNCHANGED" -> "新密码不能与当前密码相同"
    "INVALID_CREDENTIALS" -> "用户名或密码错误，临时密码也可能已过期"
    "SESSION_EXPIRED" -> "登录已过期，请重新登录"
    "ACCOUNT_DISABLED" -> "账号已禁用，请联系管理员"
    "ACCOUNT_DEACTIVATED" -> "账号已注销，请联系管理员恢复"
    "PASSWORD_CHANGE_REQUIRED" -> "请先修改临时密码"
    "REGISTRATION_CLOSED" -> "当前未开放注册"
    "RATE_LIMITED" -> retryAfter?.let { "操作过于频繁，请在 $it 秒后重试" } ?: "操作过于频繁，请稍后再试"
    "NETWORK" -> "无法连接服务器，请检查网络后重试"
    "SESSION_STORAGE" -> "无法安全保存登录状态，请检查设备存储后重试"
    else -> "请求失败，请稍后重试" + (requestId?.let { "（请求编号 $it）" } ?: "")
}
