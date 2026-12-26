package com.example.otakumaster.data

import android.content.Context
import android.content.ContextWrapper
import android.database.DatabaseErrorHandler
import android.database.sqlite.SQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import com.example.otakumaster.core.AppInfo
import com.example.otakumaster.data.backup.*
import com.example.otakumaster.data.db.OtakuDatabase
import com.example.otakumaster.data.db.entities.PersonalizationSettingEntity
import java.io.File
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

/** 使用临时目录中的旧库，生产库和实际备份目录不参与测试。 */
class ReleaseCompatibilityTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun isolated(block: suspend (Context) -> Unit) = runBlocking {
        val target = instrumentation.targetContext
        check(target.packageName == "com.example.otakumaster.instrumented")
        val root = File(target.cacheDir, "migration-${UUID.randomUUID()}").apply { check(mkdir()) }
        val context = object : ContextWrapper(target) {
            override fun getApplicationContext(): Context = this
            override fun getDatabasePath(name: String) = File(root, File(name).name)
            override fun getCacheDir() = root
            override fun getExternalFilesDir(type: String?) = root
            override fun openOrCreateDatabase(name: String, mode: Int, factory: SQLiteDatabase.CursorFactory?,
                                              errorHandler: DatabaseErrorHandler?) =
                target.openOrCreateDatabase(getDatabasePath(name).path, mode, factory, errorHandler)
        }
        OtakuDatabase.closeInstance()
        try {
            block(context)
        } finally {
            OtakuDatabase.closeInstance()
            root.deleteRecursively()
        }
    }

    private fun createOldDatabase(file: File, version: Int): String {
        val path = "com.example.otakumaster.data.db.OtakuDatabase/$version.json"
        val schema = instrumentation.context.assets.open(path).bufferedReader().use {
            JSONObject(it.readText()).getJSONObject("database")
        }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            val entities = schema.getJSONArray("entities")
            repeat(entities.length()) { i ->
                val entity = entities.getJSONObject(i)
                fun execute(sql: String) = db.execSQL(sql.replace("\${TABLE_NAME}", entity.getString("tableName")))
                execute(entity.getString("createSql"))
                entity.optJSONArray("indices")?.let { indices ->
                    repeat(indices.length()) { execute(indices.getJSONObject(it).getString("createSql")) }
                }
            }
            val setup = schema.getJSONArray("setupQueries")
            repeat(setup.length()) { db.execSQL(setup.getString(it)) }
            db.version = version
            db.execSQL("""INSERT INTO anime_series(id,name,isDeleted,extraJson) VALUES('s','系列',0,'{}')""")
            db.execSQL("""INSERT INTO anime(id,title,description,currentStatus,tags,seriesId,createdAt,isDeleted,extraJson)
                VALUES('a','番剧','描述','watching','["校园"]','s',10,0,'{}')""")
            if (version >= 3) db.execSQL("UPDATE anime SET episode=23")
            db.execSQL("INSERT INTO anime_text_entry VALUES('t','a','观看笔记',11,0,0,NULL,'{}')")
            db.execSQL("INSERT INTO anime_status_event VALUES('e','a','watching',10,'{}')")
            if (version <= 5) db.execSQL("INSERT INTO anime_status_event VALUES('f','a','watching',10,'{}')")
        }
        return schema.getString("identityHash")
    }

    private fun verify(context: Context, expectedEpisode: Int) {
        val db = OtakuDatabase.get(context).openHelper.writableDatabase
        assertEquals(7, db.version)
        db.query("""SELECT a.title, a.episode, a.tags, s.name, t.content, e.status
            FROM anime a JOIN anime_series s ON a.seriesId=s.id
            JOIN anime_text_entry t ON t.animeId=a.id JOIN anime_status_event e ON e.animeId=a.id""").use {
            assertEquals(1, it.count)
            assertTrue(it.moveToFirst())
            assertEquals(listOf("番剧", expectedEpisode.toString(), """["校园"]""", "系列", "观看笔记", "watching"),
                (0..5).map(it::getString))
        }
        db.query("PRAGMA foreign_key_check").use { assertEquals(0, it.count) }
    }

    @Test fun upgradeEveryHistoricalSchema() {
        for (version in 2..6) isolated { context ->
            createOldDatabase(BackupDatabaseSource.dbFile(context), version)
            // v2 尚无集数字段，v3 新增时的默认值是 1。v4 只调整新记录的默认值。
            verify(context, if (version == 2) 1 else 23)
            assertNull(OtakuDatabase.get(context).personalizationSettingDao().get("theme"))
        }
    }

    @Test fun oldArchiveAndNewBackupRoundTrip() = isolated { context ->
        val old = File(context.cacheDir, "legacy.db")
        val hash = createOldDatabase(old, 6)
        val digest = MessageDigest.getInstance("SHA-256").digest(old.readBytes()).joinToString("") { "%02x".format(it) }
        val manifest = BackupManifestData(1, BackupManifest.newBackupId(), BackupManifest.createdAt(1L),
            BackupAppInfo("com.example.otakumaster", "3.1.0", 30100),
            BackupDatabaseInfo("otaku_master.db", 6, 6, "wal", hash), BackupStatistics(1, 1, 1, 1),
            listOf(BackupFileEntry("db/otaku_master.db", old.length(), digest)))
        val archive = BackupPaths.uniqueBackupFile(context, 1L)
        BackupZip.writeBackupZip(archive, BackupManifest.toJsonString(manifest), old)
        val preview = BackupRepository.prepareLatestImportPreview(context)
        assertEquals(manifest.statistics, preview.backupStatistics)
        assertEquals(0L, preview.localStatistics.animeCount)
        assertTrue(BackupRepository.importLatestBackup(context).requiresRestart)
        verify(context, 23)
        check(archive.delete())
        val db = OtakuDatabase.get(context)
        db.personalizationSettingDao().upsert(PersonalizationSettingEntity("theme", "dark"))
        val exported = BackupRepository.exportBackup(context)
        val saved = BackupManifest.fromJsonString(BackupZip.readManifestJson(exported))
        assertEquals(AppInfo.VERSION_CODE, saved.app.versionCode)
        assertEquals(AppInfo.VERSION_NAME, saved.app.versionName)
        assertEquals(7, saved.database.roomVersion)
        db.personalizationSettingDao().remove("theme")
        db.openHelper.writableDatabase.execSQL("UPDATE anime SET episode=99")
        BackupRepository.importLatestBackup(context)
        verify(context, 23)
        assertEquals("dark", OtakuDatabase.get(context).personalizationSettingDao().get("theme"))
    }
}
