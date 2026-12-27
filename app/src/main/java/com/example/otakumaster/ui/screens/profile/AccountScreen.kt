package com.example.otakumaster.ui.screens.profile

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import com.example.otakumaster.data.network.model.Profile
import com.example.otakumaster.ui.screens.home.components.HomeSpaceAvatar
import com.example.otakumaster.utils.TimeUtils
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.otakumaster.ui.glass.*
import com.example.otakumaster.ui.theme.OtakuNeutralAlertDialog

@Composable
internal fun AccountScreen(model: AccountViewModel, onBack: () -> Unit) {
    val user by model.profile.collectAsStateWithLifecycle()
    LifecycleResumeEffect(model) {
        model.checkExpiry()
        onPauseOrDispose { }
    }
    val temporary = user?.mustChangePassword == true
    val mode = when {
        user == null -> if (model.form == AccountForm.Register) AccountForm.Register else AccountForm.Login
        model.form == AccountForm.Settings -> AccountForm.Settings
        temporary -> AccountForm.Change
        model.form == AccountForm.Avatar -> AccountForm.Avatar
        model.form == AccountForm.Change || model.form == AccountForm.Deactivate -> model.form
        else -> AccountForm.Manage
    }
    val busy = model.busy
    val loading = busy || model.refreshing
    fun back() {
        if (busy) return
        when {
            mode == AccountForm.Register -> model.open(AccountForm.Login)
            mode == AccountForm.Settings || mode == AccountForm.Avatar -> model.open(AccountForm.Manage)
            !temporary && (mode == AccountForm.Change || mode == AccountForm.Deactivate) -> model.open(AccountForm.Settings)
            else -> onBack()
        }
    }
    BackHandler { back() }
    model.notice?.let { message ->
        AlertDialog(onDismissRequest = model::dismissNotice, title = { Text("提示") },
            text = { Text(message) }, confirmButton = {
                TextButton(model::dismissNotice) { Text("确定") }
            })
    }
    Column(Modifier.fillMaxSize().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        val pageTitle = when (mode) {
            AccountForm.Avatar -> "头像预览"
            AccountForm.Settings -> "账号设置"
            AccountForm.Change -> "修改密码"
            AccountForm.Deactivate -> "账号注销"
            else -> "云端账号"
        }
        GlassPageBar(pageTitle, ::back, enabled = !busy, modifier = Modifier.widthIn(max = 560.dp)) {
            if (mode == AccountForm.Manage || (temporary && mode == AccountForm.Change)) {
                IconButton({ model.open(AccountForm.Settings) }, enabled = !busy) {
                    Icon(Icons.Outlined.Settings, "账号设置")
                }
            }
        }
        key(mode, user?.uid) {
            Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (mode == AccountForm.Manage) {
                    AccountDetails(requireNotNull(user), model, loading)
                } else if (mode == AccountForm.Avatar) {
                    AvatarPreview(requireNotNull(user), model, loading)
                } else if (mode == AccountForm.Settings) {
                    AccountSettings(model, temporary, loading)
                } else Column(Modifier.fillMaxWidth().softPanel().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val (title, hint) = when (mode) {
                        AccountForm.Register -> "创建账号" to "用户名可用 3–32 个文字、数字、下划线或短横线。密码需为 8–128 个字符。"
                        AccountForm.Change -> if (temporary) "设置新密码" to "你正在使用临时密码。请先改密，再重新登录。"
                            else "设置新密码" to "新密码需为 8–128 个字符。修改后所有设备都需要重新登录。"
                        AccountForm.Deactivate -> "注销前确认" to "注销 ${user?.username} 后，所有设备将退出登录，分享立即关闭。云端存档会保留，可联系管理员恢复账号。本地番剧不受影响。"
                        else -> "登录御宅大师" to "未登录也可以使用本地番剧库和导入导出。"
                    }
                    Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                    if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                    AccountFields(model, mode)
                }

                if (mode == AccountForm.Login) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        when {
                            model.loadingConfig -> Text("正在获取注册设置…")
                            model.registration == true -> TextButton({ model.open(AccountForm.Register) }, enabled = !busy) { Text("注册账号") }
                            model.registration == false -> Text("暂未开放注册")
                            else -> TextButton(model::loadConfig) { Text("重试获取注册设置") }
                        }
                        var help by remember { mutableStateOf(false) }
                        TextButton({ help = true }) { Text("忘记密码") }
                        if (help) OtakuNeutralAlertDialog(
                            onDismissRequest = { help = false },
                            title = { Text("忘记密码") },
                            text = { Text("请联系管理员重置密码。临时密码有效期为 24 小时，登录后请立即修改。") },
                            confirmButton = { TextButton({ help = false }) { Text("知道了") } }
                        )
                    }
                }
                if (mode == AccountForm.Register) {
                    TextButton({ model.open(AccountForm.Login) }, enabled = !busy) { Text("已有账号，返回登录") }
                }
            }
        }
    }
}

@Composable
private fun AccountSettings(model: AccountViewModel, temporary: Boolean, loading: Boolean) {
    Column(Modifier.fillMaxWidth().softPanel()) {
        ProfileAction(Icons.Outlined.Lock, "修改密码", "改密后需要重新登录", enabled = !loading) {
            model.open(AccountForm.Change)
        }
        HorizontalDivider(Modifier.padding(start = 64.dp))
        ProfileAction(Icons.Outlined.Logout, "退出登录", "保留本地番剧与存档", enabled = !loading) {
            model.logout()
        }
    }
    if (!temporary) {
        TextButton({ model.open(AccountForm.Deactivate) }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
            Text("注销账号", color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun AvatarPreview(user: Profile, model: AccountViewModel, loading: Boolean) {
    val context = LocalContext.current.applicationContext
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) model.selectAvatar(context, uri, user.uid)
    }
    fun choose() = picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
    model.editing?.let { AvatarEditor(it, model::cancelCrop, model::saveAvatar) }
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        HomeSpaceAvatar(avatarSize = minOf(maxWidth, 360.dp))
    }
    if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
    GlassAction(::choose, Modifier.fillMaxWidth(), enabled = !loading) {
        Icon(Icons.Outlined.PhotoCamera, null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("更换头像")
    }
}

@Composable
private fun AccountDetails(user: Profile, model: AccountViewModel, loading: Boolean) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().softPanel().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.testTag("account_avatar").clip(CircleShape).clickable(enabled = !loading, onClickLabel = "预览头像") { model.open(AccountForm.Avatar) }) {
            HomeSpaceAvatar(avatarSize = 96.dp)
        }
        Text(user.username, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
    Column(Modifier.fillMaxWidth().softPanel().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Column(Modifier.padding(vertical = 12.dp)) {
            Text("UID", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
            SelectionContainer { Text(user.uid, style = MaterialTheme.typography.bodyMedium) }
        }
        listOf("注册时间" to TimeUtils.formatDate(user.createdAt),
            "账号等级" to if (user.level == "TRUSTED") "可信用户" else "普通用户",
            "封面贡献" to if (user.canContribute == true) "已允许" else "未开放"
        ).forEach { (label, value) ->
            HorizontalDivider(color = colors.outlineVariant)
            Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(label, color = colors.onSurfaceVariant)
                Text(value, Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
        }
    }
    GlassAction(model::refresh, Modifier.fillMaxWidth(), !loading, quiet = true) {
        Icon(Icons.Outlined.Refresh, null, Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("刷新账号资料")
    }
}

@Composable
private fun AccountFields(model: AccountViewModel, mode: AccountForm) {
    // 口令只留在当前表单内，不进入 SavedState、持久化配置或 ViewModel。
    var password by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var confirming by remember { mutableStateOf(false) }
    val guest = mode == AccountForm.Login || mode == AccountForm.Register
    val change = mode == AccountForm.Change
    val repeat = change || mode == AccountForm.Register
    val enabled = !model.busy && !model.refreshing
    if (guest) {
        OutlinedTextField(value = model.username, onValueChange = { model.username = it },
            modifier = Modifier.fillMaxWidth().testTag("account_username"), enabled = enabled,
            singleLine = true, colors = glassFieldColors(), label = { Text("用户名") })
    }
    PasswordField(if (guest) "密码" else "当前密码", "account_password", password, enabled) { password = it }
    if (change) PasswordField("新密码", "account_new_password", newPassword, enabled) { newPassword = it }
    if (repeat) PasswordField("确认密码", "account_confirm", confirm, enabled) { confirm = it }

    val deactivate = mode == AccountForm.Deactivate
    val ready = enabled && (!guest || model.username.isNotBlank()) && password.isNotEmpty() &&
        (!change || newPassword.isNotEmpty()) && (!repeat || confirm.isNotEmpty())
    GlassAction({
        if (deactivate) confirming = true else model.submit(mode, password, newPassword, confirm)
    }, Modifier.fillMaxWidth(), enabled = ready, destructive = deactivate) {
        Text(when (mode) {
            AccountForm.Register -> "注册并登录"
            AccountForm.Change -> "确认改密"
            AccountForm.Deactivate -> "注销账号"
            else -> "登录"
        })
    }
    if (confirming) OtakuNeutralAlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text("确认注销账号？") },
        text = { Text("所有分享将立即关闭，恢复账号需要联系管理员。") },
        confirmButton = {
            GlassAction({
                confirming = false
                model.submit(mode, password, "", "")
            }, destructive = true) { Text("确认注销") }
        },
        dismissButton = { TextButton({ confirming = false }) { Text("取消") } }
    )
}

@Composable
private fun PasswordField(label: String, tag: String, value: String, enabled: Boolean, update: (String) -> Unit) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(value, update, Modifier.fillMaxWidth().testTag(tag), enabled = enabled,
        singleLine = true, colors = glassFieldColors(), label = { Text(label) },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        trailingIcon = {
            IconButton({ visible = !visible }) {
                Icon(if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    if (visible) "隐藏密码" else "显示密码")
            }
        })
}
