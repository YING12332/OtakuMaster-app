package com.example.otakumaster.ui.screens.profile

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.otakumaster.OtakuMasterApp
import com.example.otakumaster.ui.screens.home.components.HomeSpaceAvatar
import com.example.otakumaster.ui.screens.settings.AppearanceViewModel
import com.example.otakumaster.ui.screens.settings.label
import com.example.otakumaster.ui.screens.settings.asHomeWallpaper
import com.example.otakumaster.ui.glass.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.example.otakumaster.ui.navigation.components.LocalBottomNavigationInset
import com.example.otakumaster.ui.screens.settings.AppearanceBanner
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.otakumaster.MainActivity
import com.example.otakumaster.data.db.OtakuDatabase
import kotlinx.coroutines.launch

internal fun softRestartToMain(context: Context) {
    val appContext = context.applicationContext

    OtakuDatabase.closeInstance()

    val intent = Intent(appContext, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
    appContext.startActivity(intent)

    (context as? Activity)?.finishAffinity()
}

@Composable
fun ProfileScreen(settings: AppearanceViewModel, onAccount: () -> Unit, onBackups: () -> Unit, onSettings: () -> Unit) {
    val context = LocalContext.current
    val accounts = (context.applicationContext as OtakuMasterApp).accounts
    val profile by accounts.profile.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    androidx.lifecycle.compose.LifecycleResumeEffect(accounts) {
        scope.launch { accounts.expireIfNeeded() }
        onPauseOrDispose { }
    }

    val colors = MaterialTheme.colorScheme
    val appearance by settings.appearance.collectAsStateWithLifecycle()
    val counts by remember(context) {
        (context.applicationContext as OtakuMasterApp).database.animeDao().observeProfileCounts()
    }.collectAsStateWithLifecycle(initialValue = null)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 24.dp,
                    bottom = 24.dp + LocalBottomNavigationInset.current)
        ) {
            val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
            val wallpaper by settings.wallpaper.collectAsStateWithLifecycle()
            AppearanceBanner(Modifier.height(230.dp * scale), wallpaper.asHomeWallpaper()) {
                Column(Modifier.fillMaxSize().padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly) {
                    HomeSpaceAvatar(avatarSize = 58.dp)
                    OtakuGlassSurface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                        Column(Modifier.fillMaxWidth().background(colors.surface.copy(alpha = if (wallpaper.bitmap != null) .70f else .42f))
                            .padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("我的空间", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.fillMaxWidth()) {
                                listOf("想看" to counts?.planned, "在看" to counts?.watching,
                                    "看完" to counts?.completed).forEach { (name, count) ->
                                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(count?.toString() ?: "—", style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold)
                                        Text(name, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Column(Modifier.fillMaxWidth().softPanel()) {
                ProfileAction(Icons.Outlined.AccountCircle, "云端账号", profile?.let {
                    if (it.mustChangePassword == true) "${it.username} · 请先修改密码" else it.username
                } ?: "登录或注册", onClick = onAccount)
                HorizontalDivider(Modifier.padding(start = 64.dp), color = colors.outlineVariant)
                ProfileAction(Icons.Outlined.Inventory2, "存档", "本地存档、云端备份与分享", onClick = onBackups)
                HorizontalDivider(Modifier.padding(start = 64.dp), color = colors.outlineVariant)
                val current = appearance
                val summary = if (current == null) "主题与首页背景" else
                    "${current.mode.label} · 全局玻璃${current.glass.global.quality.label} · 首页背景"
                ProfileAction(Icons.Outlined.Settings, "设置", summary, onClick = onSettings)
            }
        }
    }
}

@Composable
internal fun ProfileAction(icon: ImageVector, title: String, hint: String? = null, enabled: Boolean = true, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().heightIn(min = 66.dp).clickable(enabled = enabled, onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(36.dp).background(colors.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(21.dp), tint = colors.onPrimaryContainer)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = colors.onSurfaceVariant)
    }
}
