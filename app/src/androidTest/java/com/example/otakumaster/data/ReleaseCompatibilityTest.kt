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
import com.example.otakumaster.data.network.*
import com.example.otakumaster.data.network.api.*
import com.example.otakumaster.data.network.model.Session
import okhttp3.*
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.MediaType.Companion.toMediaType

/** 使用临时目录中的旧库，生产库和实际备份目录不参与测试。 */
class ReleaseCompatibilityTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun isolated(block: suspend (Context) -> Unit) = runBlocking {
        val target = instrumentation.targetContext
        check(target.packageName == "com.ying.otakumaster.instrumented")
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

    @Test fun v2ArchivesUseManifestTimeAndCleanList() = isolated { context ->
        createOldDatabase(BackupDatabaseSource.dbFile(context), 6)
        val db = OtakuDatabase.get(context)
        db.openHelper.writableDatabase.execSQL("UPDATE anime SET extraJson='private-data'")
        val newer = BackupRepository.exportBackup(context, 2000L, BackupType.ANIME_LIST, "测试账号")
        val older = BackupRepository.exportBackup(context, 1000L)
        older.setLastModified(System.currentTimeMillis() + 10000)
        assertEquals(newer, BackupPaths.findLatestBackupFile(context))
        val manifest = JSONObject(BackupZip.readManifestJson(newer))
        assertEquals(2, manifest.getInt("formatVersion"))
        assertEquals("ANIME_LIST", manifest.getString("backupType"))
        assertEquals("测试账号", manifest.getString("username"))
        assertEquals("游客", JSONObject(BackupZip.readManifestJson(older)).getString("username"))
        val data = BackupManifest.fromJsonString(manifest.toString())
        assertEquals(BackupStatistics(1, 1, 0, 0), data.statistics)
        val snapshot = File(context.cacheDir, "list.db")
        BackupZip.extractDbToFile(newer, snapshot, data.files.single().size)
        SQLiteDatabase.openDatabase(snapshot.path, null, SQLiteDatabase.OPEN_READONLY).use { read ->
            read.rawQuery("SELECT currentStatus,episode,createdAt,tags,seriesId,extraJson FROM anime",null).use {
                assertTrue(it.moveToFirst())
                assertEquals("plan", it.getString(0))
                assertEquals(0, it.getInt(1))
                assertEquals(0, it.getLong(2))
                assertEquals("""["校园"]""", it.getString(3))
                assertEquals("s", it.getString(4))
                assertEquals("{}", it.getString(5))
            }
        }
        manifest.remove("backupType")
        assertThrows(BackupException::class.java) { BackupManifest.fromJsonString(manifest.toString()) }
        manifest.put("formatVersion", 1).remove("username")
        assertEquals(BackupType.FULL, BackupManifest.fromJsonString(manifest.toString()).backupType)
        manifest.put("formatVersion", 2).put("backupType", "full")
        assertThrows(BackupException::class.java) { BackupManifest.fromJsonString(manifest.toString()) }
        verify(context, 23)
        db.openHelper.writableDatabase.execSQL("UPDATE anime SET title='保留原题',episode=42")
        val preview = BackupRepository.previewFile(context, newer)
        BackupRepository.importBackup(context, preview, merge = true)
        db.openHelper.readableDatabase.query("SELECT title,episode FROM anime").use {
            assertEquals(1, it.count)
            assertTrue(it.moveToFirst())
            assertEquals("保留原题", it.getString(0))
            assertEquals(42, it.getInt(1))
        }
        BackupRepository.importBackup(context, preview)
        val fresh = OtakuDatabase.get(context)
        assertEquals(BackupStatistics(1,1,0,0), BackupManifest.statistics(fresh))
        fresh.openHelper.readableDatabase.query("SELECT title,currentStatus,episode FROM anime").use {
            assertTrue(it.moveToFirst())
            assertEquals("番剧", it.getString(0))
            assertEquals("plan", it.getString(1))
            assertEquals(0, it.getInt(2))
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

    @Test fun syncChecksFilesDeduplicatesAndKeepsLocalAfterCloudDeletion() = isolated { context ->
        val exported = BackupRepository.exportBackup(context, 1234, BackupType.FULL, "alice", "冬季补番")
        assertEquals("冬季补番.otaku_backup", exported.name)
        val hash = BackupRepository.sha256Hex(exported)
        val data = exported.readBytes()
        val manifest = BackupManifest.fromJsonString(BackupZip.readManifestJson(exported))
        assertEquals("冬季补番", manifest.displayName)
        val record = """{"cloudBackupId":"c1","backupId":"${manifest.backupId}","shareId":"OM-1234","isShared":true,
            "originalFileName":"冬季补番.otaku_backup","backupType":"FULL","formatVersion":2,"versionCode":30300,
            "backupTime":1234,"sizeBytes":${data.size},"sha256":"$hash","animeCount":0,"seriesCount":0}"""
        val queue = java.util.concurrent.ConcurrentLinkedQueue<Pair<String,String>>()
        val requests = mutableListOf<Request>()
        val retrofit = NetworkModule.retrofit(NetworkModule.client.newBuilder().addInterceptor { chain ->
            val request = chain.request()
            requests += request
            val (path, result) = queue.remove()
            val builder = Response.Builder().request(request).protocol(Protocol.HTTP_1_1).message("response")
            if (request.url.encodedPath != "/api/v1/$path")
                return@addInterceptor builder.code(400).body("{}".toResponseBody()).build()
            if (result == "offline") throw java.io.IOException("模拟传输中断")
            if (result.startsWith("zip")) {
                builder.header("X-Content-SHA256", if (result == "zip") hash else "bad")
                    .header("Content-Length", data.size.toString()).code(200).body(data.toResponseBody()).build()
            } else builder.code(200).body(result.toResponseBody("application/json".toMediaType())).build()
        }.build())
        val accounts = AccountRepository(retrofit.create(AccountApi::class.java), object : SessionStore {
            override fun read(): Session? = null
            override fun write(value: Session?) {}
        })
        val library = BackupLibrary(context, accounts, retrofit.create(BackupApi::class.java))
        check(exported.delete())
        queue.add("auth/login" to """{"accessToken":"t","expiresAt":4102444800000,
            "user":{"uid":"u","username":"alice","level":"NORMAL","canContribute":true,"mustChangePassword":false,"createdAt":1}}""")
        accounts.login("alice","password")
        queue.add("me/backups" to """{"items":[$record],"total":1}""")
        queue.add("me/backups/c1/download" to "zip")
        library.sync("u")
        val local = library.local.value.single()
        assertEquals(hash,local.hash)
        assertTrue(local.file.isFile)
        assertEquals("Bearer t", requests.last().header("Authorization"))
        queue.add("me/backups/c1" to "{}")
        val row = archiveRows(library.local.value,library.remote.value.items,emptySet(),false).single()
        assertEquals("冬季补番", row.name)
        assertTrue(runCatching { library.rename(row.copy(cloud = null), "禁止更改") }.isFailure)
        library.delete(row, "u", true)
        assertTrue(local.file.isFile)
        assertTrue(library.remote.value.items.isEmpty())
        queue.add("shares/preview" to record)
        val preview = library.search("OM-1234")
        queue.add("shares/download" to "zip-bad")
        val failed = runCatching { library.downloadShare("OM-1234", preview) }
        assertTrue(failed.isFailure)
        queue.add("shares/download" to "zip")
        assertEquals(local.file, library.downloadShare("OM-1234", preview))
        assertEquals(1,library.local.value.size)
        assertNull(requests.last().header("Authorization"))
        assertEquals("POST", requests.last().method)
        val offline = archiveRows(library.local.value, emptyList(), emptySet(),false).single()
        val quota = """{"usedCount":0,"usedBytes":0,"limitCount":1,"limitBytes":${data.size},"maxFileBytes":67108864}"""
        val config = """{"registrationEnabled":true,"maxBackupBytes":67108864,"maxCoverBytes":1048576,"coverMime":"image/webp","coverWidth":600,"coverHeight":900,"readFormatVersions":[1,2],"writeFormatVersion":2}"""
        repeat(2) {
            queue.add("config" to config)
            queue.add("me/backup-quota" to quota)
            queue.add("me/backups" to if (it == 0) "offline" else """{"backup":${record.replace("true","false")},"quota":$quota}""")
        }
        assertTrue(runCatching { library.upload(offline,"u") }.isFailure)
        val key = requests.last().header("Idempotency-Key")
        assertNotNull(key)
        library.upload(offline,"u")
        assertEquals(key, requests.last().header("Idempotency-Key"))
        assertFalse(library.remote.value.items.single().isShared)
        assertEquals("POST",requests.last().method)
        assertEquals(1,(requests.last().body as MultipartBody).size)
        queue.add("me/backups/c1" to record)
        library.sharing(offline.copy(cloud = library.remote.value.items.single()),"u",true)
        assertTrue(library.remote.value.items.single().isShared)
        assertEquals("PATCH",requests.last().method)
        assertEquals("Bearer t",requests.last().header("Authorization"))
        check(local.file.delete())
        library.scan()
        val cloudOnly = archiveRows(library.local.value,library.remote.value.items,emptySet(),false).single()
        queue.add("me/backups/c1/download" to "zip-bad")
        assertTrue(runCatching { library.delete(cloudOnly, "u", true) }.isFailure)
        assertEquals("GET", requests.last().method)
        assertEquals(1, library.remote.value.items.size)
        queue.add("me/backups/c1/download" to "zip")
        queue.add("me/backups/c1" to "{}")
        library.delete(cloudOnly, "u", true)
        assertEquals(hash, BackupRepository.sha256Hex(library.local.value.single().file))
        assertTrue(library.remote.value.items.isEmpty())
        assertEquals("DELETE", requests.last().method)
        val retained = archiveRows(library.local.value, emptyList(), emptySet(), false).single()
        library.rename(retained, "周末补番")
        assertEquals("周末补番.otaku_backup", library.local.value.single().file.name)
        assertEquals(hash, library.local.value.single().hash)
        check(library.local.value.single().file.delete())
        library.scan()
        queue.add("shares/download" to "zip")
        assertEquals("冬季补番.otaku_backup", library.downloadShare("OM-1234", preview).name)
        queue.add("shares/download" to "zip")
        assertEquals("我的副本.otaku_backup", library.downloadShare("OM-1234", preview, "我的副本").name)
        assertEquals(hash, library.local.value.single().hash)
        library.pin(hash, true)
        val named = library.prepareNamedUpload(library.local.value.single())
        assertTrue(named.hash in library.pins.value)
        library.pin(named.hash, false)
        assertEquals("我的副本", BackupManifest.fromJsonString(BackupZip.readManifestJson(named.file)).displayName)
        assertEquals(manifest.files, named.manifest.files)
        assertNotEquals(hash, named.hash)
        assertTrue(queue.isEmpty())
    }
}
