package com.example.otakumaster.data.backup

import com.example.otakumaster.data.network.model.CloudBackup
import java.io.File
import org.junit.Test
import org.junit.Assert.*

class BackupIndexTest {
    @Test fun namesKeepTheExtensionPrivateAndRejectPaths() {
        assertEquals("十二月 · 想看", BackupPaths.title(" 十二月 · 想看.otaku_backup "))
        listOf("/tmp/x", "..", "a\\b", "x:y", "abc.", "a\n1", "a\u202eb", "📚".repeat(65)).forEach {
            assertNull(it, BackupPaths.title(it))
        }
        assertTrue(BackupPaths.defaultTitle(1, BackupType.ANIME_LIST).startsWith("番剧清单 "))
        assertEquals("3.3.0", com.example.otakumaster.core.AppInfo.displayVersion(null, 30300))
        assertEquals("2.10.3", com.example.otakumaster.core.AppInfo.displayVersion("2.10.3", 42))
    }
    private fun local(hash: String, time: Long, author: String) = LocalArchive(File("$hash.otaku_backup"),
        BackupManifestData(2, hash, BackupCreatedAt(time,""), BackupAppInfo("app","3",30300),
            BackupDatabaseInfo("db",7,7,"wal",null),BackupStatistics(1,2,0,0),emptyList(),
            BackupType.FULL, author), hash)

    @Test fun mergesByContentAndOrdersByPinThenManifestTime() {
        val mine = local("1", 20, "alice")
        val other = local("2", 40, "bob")
        val guest = local("3", 10, "游客")
        val cloud = CloudBackup("cloud", "1", "share", true, "changed.otaku_backup","FULL",2,30300,
            20L,123,"1",null)
        val rows = archiveRows(listOf(mine, other, guest),listOf(cloud), setOf("3"), false)
        assertEquals(listOf("3","2","1"), rows.map { it.hash })
        assertEquals("share", rows.last().cloud?.shareId)
        assertEquals(mine, rows.last().local)
        assertFalse(rows[1].ownedBy("alice"))
        assertTrue(rows.last().ownedBy("alice"))
        assertFalse(rows.last().ownedBy(null))
        assertEquals(listOf("3","1","2"),archiveRows(listOf(mine,other,guest),emptyList(),emptySet(),true).map { it.hash })
    }
}
