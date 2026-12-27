package com.example.otakumaster.data.network.model

internal data class CloudBackup(
    val cloudBackupId: String, val backupId: String, val shareId: String, val isShared: Boolean,
    val originalFileName: String, val backupType: String, val formatVersion: Int, val versionCode: Int,
    val backupTime: Long, val sizeBytes: Long, val sha256: String, val statistics: CloudStats?
)
internal class CloudStats(val animeCount: Long, val seriesCount: Long, val eventCount: Long, val textEntryCount: Long)
internal class Quota(val usedCount: Long, val usedBytes: Long, val limitCount: Long?, val limitBytes: Long?, val maxFileBytes: Long)
internal class BackupPage(val items: List<CloudBackup>, val total: Long, val quota: Quota)
internal class UploadResult(val backup: CloudBackup, val quota: Quota)
internal class Sharing(val isShared: Boolean)
internal class ShareKey(val shareId: String)
internal class SharePreview(
    val backupType: String, val formatVersion: Int, val versionCode: Int, val backupTime: Long,
    val sizeBytes: Long, val sha256: String, val animeCount: Long, val seriesCount: Long
)
