package com.example.otakumaster.ui.screens.profile

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.runtime.DisposableEffect
import kotlinx.coroutines.CancellationException
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast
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
import com.example.otakumaster.ui.theme.OtakuNeutralAlertDialog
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.otakumaster.MainActivity
import com.example.otakumaster.data.backup.BackupRepository
import com.example.otakumaster.data.db.OtakuDatabase
import com.example.otakumaster.utils.TimeUtils
import kotlinx.coroutines.launch

private const val TAG = "ProfileScreen"

private fun softRestartToMain(context: Context) {
    val appContext = context.applicationContext

    OtakuDatabase.closeInstance()

    val intent = Intent(appContext, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
    appContext.startActivity(intent)

    (context as? Activity)?.finishAffinity()
}

@Composable
fun ProfileScreen(settings: AppearanceViewModel, onSettings: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var importPreview by remember { mutableStateOf<BackupRepository.ImportPreview?>(null) }
    var preparing by remember { mutableStateOf(false) }
    var isImporting by remember { mutableStateOf(false) }

    fun preview(uri: Uri?) {
        if (preparing || isImporting || importPreview != null) return
        preparing = true
        scope.launch {
            try {
                importPreview = if (uri == null) BackupRepository.prepareLatestImportPreview(context)
                    else BackupRepository.prepareSelectedImportPreview(context, uri)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (e: Exception) {
                Log.e(TAG, "读取存档失败", e)
                val message = (e as? com.example.otakumaster.data.backup.BackupException)?.userMessage
                    ?: "无法读取存档，请选择完整的 .otaku_backup 文件"
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            } finally {
                preparing = false
            }
        }
    }
    val picker = rememberLauncherForActivityResult(OpenDocument()) { uri -> uri?.let { preview(it) } }
    importPreview?.let { p ->
        DisposableEffect(p) {
            onDispose { BackupRepository.discardPreview(p) }
        }

        OtakuNeutralAlertDialog(
            onDismissRequest = { if (!isImporting) importPreview = null },
            title = { Text("确认导入存档\n ${TimeUtils.formatDate(p.createdAt.timestamp)}") },
            text = {
                Column {
                    Text("导入会覆盖新版当前数据，不会修改旧版。请先备份需要保留的数据。", color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold)
                    Text("来源版本  ${p.sourceVersion}")
                    if (!p.temporary) Text("备份文件  ${p.backupFile.name}")
                    Text("\n文件对比（存档 / 本地）：")
                    Text("番剧：${p.backupStatistics.animeCount} / ${p.localStatistics.animeCount}")
                    Text("系列：${p.backupStatistics.seriesCount} / ${p.localStatistics.seriesCount}")
                    Text("事件：${p.backupStatistics.eventCount} / ${p.localStatistics.eventCount}")
                    Text("文本：${p.backupStatistics.textEntryCount} / ${p.localStatistics.textEntryCount}")
                }
            },
            confirmButton = {
                GlassAction(
                    enabled = !isImporting, destructive = true,
                    onClick = {
                        scope.launch {
                            isImporting = true
                            try {
                                BackupRepository.importBackup(context, p)
                                Toast.makeText(
                                    context,
                                    "导入完成，正在返回首页…",
                                    Toast.LENGTH_LONG
                                ).show()
                                importPreview = null
                                softRestartToMain(context)
                            } catch (e: com.example.otakumaster.data.backup.BackupException) {
                                Toast.makeText(context, e.userMessage, Toast.LENGTH_LONG).show()
                            } catch (e: Throwable) {
                                Log.e(TAG, "导入发生程序错误", e)
                                Toast.makeText(
                                    context,
                                    "导入错误",
                                    Toast.LENGTH_LONG
                                ).show()
                            } finally {
                                isImporting = false
                            }
                        }
                    }
                ) {
                    Text(if (isImporting) "正在导入…" else "确认导入")
                }
            },
            dismissButton = {
                GlassAction(
                    quiet = true, enabled = !isImporting,
                    onClick = { importPreview = null }
                ) {
                    Text("取消")
                }
            }
        )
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
                val current = appearance
                val summary = if (current == null) "主题与首页背景" else
                    "${current.mode.label} · 全局玻璃${current.glass.global.quality.label} · 首页背景"
                ProfileAction(Icons.Outlined.Settings, "设置", summary, onSettings)
            }
            SectionTitle("数据管理")
            Column(Modifier.fillMaxWidth().softPanel()) {
                ProfileAction(Icons.Outlined.FileUpload, "导出存档") {
                    scope.launch {
                        try {
                            BackupRepository.exportBackup(context)
                            Toast.makeText(context, "存档已保存", Toast.LENGTH_LONG).show()
                        } catch (e: com.example.otakumaster.data.backup.BackupException) {
                            Toast.makeText(context, e.userMessage, Toast.LENGTH_LONG).show()
                        } catch (e: Throwable) {
                            Log.e(TAG, "导出发生程序错误", e)
                            Toast.makeText(
                                context,
                                "导出错误",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(start = 64.dp), color = colors.outlineVariant)
                ProfileAction(Icons.Outlined.FileDownload, "导入最近存档", "读取本应用最近导出的备份") {
                    preview(null)
                }
                HorizontalDivider(Modifier.padding(start = 64.dp), color = colors.outlineVariant)
                ProfileAction(Icons.Outlined.FolderOpen, "从文件导入",
                    if (preparing) "正在校验存档…" else "迁移旧版数据，请先将 .otaku_backup 文件复制到下载目录") {
                    if (!preparing && !isImporting) picker.launch(arrayOf("*/*"))
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, Modifier.padding(start = 6.dp, top = 22.dp, bottom = 10.dp),
        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun ProfileAction(icon: ImageVector, title: String, hint: String? = null, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().heightIn(min = 66.dp).clickable(onClick = onClick)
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
