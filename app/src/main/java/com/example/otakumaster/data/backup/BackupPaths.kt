package com.example.otakumaster.data.backup

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BackupPaths {
    /**
     * 把时间戳格式化为文件名可用的字符串。
     *
     * 说明：
     * - 以前只到分钟（yyyyMMdd_HHmm），连续多次导出可能重名。
     * - 现在增加毫秒（SSS），显著降低重名概率。
     */
    fun formatTimestamp(nowMillis: Long): String {
        return SimpleDateFormat("yyyyMMdd_HHmm_SSS", Locale.US).format(Date(nowMillis))
    }

    const val EXTENSION = ".otaku_backup"

    fun defaultTitle(time: Long, type: BackupType): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd HH-mm", Locale.US).format(Date(time))
        return "${type.label} $stamp"
    }

    /** 本地输入与网络名称走同一校验，拒绝目录、控制字符和双向文本覆盖。 */
    fun title(raw: String?): String? {
        val value = raw?.trim() ?: return null
        val name = if (value.endsWith(EXTENSION, true)) value.dropLast(EXTENSION.length).trim() else value
        return name.takeIf {
            it.isNotEmpty() && it.toByteArray().size <= 220 && !it.startsWith('.') && !it.endsWith('.') &&
                !it.endsWith(EXTENSION, true) && it.none { c ->
                    c.isISOControl() || c in "/\\:*?\"<>|" || c in '\u202a'..'\u202e' || c in '\u2066'..'\u2069'
                }
        }
    }

    fun requireTitle(raw: String): String = title(raw)
        ?: throw BackupCorruptedException("名称无效，请缩短名称或去掉特殊符号")

    fun backupsDir(context: Context): File {
        val baseExternalDir = checkNotNull(context.getExternalFilesDir(null)) { "外部文件目录不可用" }
        return File(baseExternalDir, "backups").apply { mkdirs() }
    }

    /**
     * 生成一个不覆盖旧文件的备份输出路径。
     *
     * 说明：即使极端情况下发生同名（例如 nowMillis 被手动传入相同值），也会自动追加序号。
     */
    fun uniqueBackupFile(context: Context, nowMillis: Long, type: BackupType = BackupType.FULL,
                         title: String? = null): File {
        val dir = backupsDir(context)
        val base = title?.let(::requireTitle) ?: defaultTitle(nowMillis, type)
        var candidate = File(dir, base + EXTENSION)
        var index = 2
        while (candidate.exists()) {
            candidate = File(dir, "$base (${index++})$EXTENSION")
        }
        return candidate
    }

    /**
     * 生成临时输出文件路径（用于先写入，再 rename 成正式备份文件）。
     *
     * 说明：临时文件与正式文件放在同目录，rename 时更稳定。
     */
    fun tmpBackupFileFor(outFile: File): File {
        return File(outFile.parentFile, "${outFile.name}.tmp")
    }

    /**
     * 只按存档内部的毫秒时间判断先后。
     *
     * 说明：
     * - 仅用于当前“测试导入：从本地文件夹直接导入最近存档”。
     * - 后续如果改为从网络获取存档，这个方法可以保留给“本地导入/离线导入”。
     */
    fun findLatestBackupFile(context: Context): File? {
        val dir = backupsDir(context)
        val files = dir.listFiles { f -> f.isFile && f.name.endsWith(".otaku_backup", ignoreCase = true) } ?: return null
        return files.mapNotNull { file ->
            runCatching { file to BackupManifest.fromJsonString(BackupZip.readManifestJson(file)).createdAt.timestamp }.getOrNull()
        }.maxByOrNull { it.second }?.first
    }
}

