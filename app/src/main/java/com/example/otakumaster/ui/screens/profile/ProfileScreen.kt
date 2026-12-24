package com.example.otakumaster.ui.screens.profile

import android.app.Activity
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.example.otakumaster.ui.glass.OtakuGlassSurface
import com.example.otakumaster.ui.navigation.components.LocalBottomNavigationInset
import com.example.otakumaster.ui.screens.settings.AppearanceBanner
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
fun ProfileScreen(onSettings: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var importPreview by remember { mutableStateOf<BackupRepository.ImportPreview?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var isImporting by remember { mutableStateOf(false) }

    if (showImportDialog && importPreview != null) {
        val p = importPreview!!

        AlertDialog(
            onDismissRequest = { if (!isImporting) showImportDialog = false },
            title = { Text("最近存档：\n ${TimeUtils.formatDate(p.createdAt.timestamp)}") },
            text = {
                Column {
                    Text("备份文件：${p.backupFile.name}")
                    Text("\n文件对比（存档 / 本地）：")
                    Text("番剧：${p.backupStatistics.animeCount} / ${p.localStatistics.animeCount}")
                    Text("系列：${p.backupStatistics.seriesCount} / ${p.localStatistics.seriesCount}")
                    Text("事件：${p.backupStatistics.eventCount} / ${p.localStatistics.eventCount}")
                    Text("文本：${p.backupStatistics.textEntryCount} / ${p.localStatistics.textEntryCount}")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isImporting,
                    onClick = {
                        scope.launch {
                            isImporting = true
                            try {
                                val result = BackupRepository.importLatestBackup(context)
                                Toast.makeText(
                                    context,
                                    "导入完成，正在返回首页…",
                                    Toast.LENGTH_LONG
                                ).show()
                                showImportDialog = false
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
                TextButton(
                    enabled = !isImporting,
                    onClick = { showImportDialog = false }
                ) {
                    Text("取消")
                }
            }
        )
    }

    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxSize(), color = colors.background) {
        Box(contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 560.dp).fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 24.dp,
                        bottom = 24.dp + LocalBottomNavigationInset.current)
            ) {
                Text("我的", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(18.dp))
                AppearanceBanner(Modifier.height(176.dp)) {
                    OtakuGlassSurface(
                        Modifier.align(Alignment.BottomCenter).padding(12.dp),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        ProfileAction(Icons.Outlined.Settings, "设置", "主题模式、首页背景与液态玻璃", onSettings)
                    }
                }
                Text("本地存档", Modifier.padding(start = 6.dp, top = 24.dp, bottom = 10.dp),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                    Column {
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
                        ProfileAction(Icons.Outlined.FileDownload, "导入最近存档（测试）") {
                            scope.launch {
                                try {
                                    importPreview = BackupRepository.prepareLatestImportPreview(context)
                                    showImportDialog = true
                                } catch (e: com.example.otakumaster.data.backup.BackupException) {
                                    Toast.makeText(context, e.userMessage, Toast.LENGTH_LONG).show()
                                } catch (e: Throwable) {
                                    Log.e(TAG, "读取存档发生程序错误", e)
                                    Toast.makeText(
                                        context,
                                        "读取存档错误",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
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
