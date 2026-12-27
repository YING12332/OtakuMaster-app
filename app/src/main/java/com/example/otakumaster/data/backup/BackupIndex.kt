package com.example.otakumaster.data.backup

import com.example.otakumaster.data.network.model.CloudBackup
import java.io.File

internal data class LocalArchive(val file: File, val manifest: BackupManifestData, val hash: String)

internal data class ArchiveRow(
    val hash: String, val local: LocalArchive?, val cloud: CloudBackup?, val pinned: Boolean
) {
    val name get() = (local?.file?.name ?: requireNotNull(cloud).originalFileName).substringBeforeLast(".otaku_backup")
    val time get() = local?.manifest?.createdAt?.timestamp ?: requireNotNull(cloud).backupTime
    val type get() = local?.manifest?.backupType ?: BackupType.valueOf(requireNotNull(cloud).backupType)
    val author get() = local?.manifest?.username
    fun ownedBy(username: String?) = username != null && (author == null || author == username || author == GUEST_AUTHOR)
}

internal fun archiveRows(local: List<LocalArchive>, cloud: List<CloudBackup>,
                         pins: Set<String>, ascending: Boolean): List<ArchiveRow> {
    val files = local.associateBy { it.hash }
    val remote = cloud.associateBy { it.sha256 }
    return (files.keys + remote.keys).map { ArchiveRow(it, files[it], remote[it], it in pins) }
        .sortedWith(compareByDescending<ArchiveRow> { it.pinned }
            .thenBy { if (ascending) it.time else -it.time }.thenBy { it.hash })
}
