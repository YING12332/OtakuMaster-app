package com.example.otakumaster.data.backup

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Build
import android.system.Os
import android.util.Log
import com.example.otakumaster.data.db.OtakuDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

object BackupRepository {

    private const val TAG = "BackupRepository"

    /**
     * 备份操作互斥锁：避免导入、导出和导入预览同时操作数据库文件。
     */
    private val backupOperationMutex = Mutex()

    /**
     * 一键导出备份（推荐入口）。
     *
     * 设计目的：
     * - UI 层只需要拿到 Context（例如 LocalContext.current），不用关心 database 的获取。
     * - 内部自动复用 Room 的单例数据库实例。
     */
    suspend fun exportBackup(
        context: Context,
        nowMillis: Long = System.currentTimeMillis(),
        type: BackupType = BackupType.FULL,
        username: String = GUEST_AUTHOR,
        title: String? = null
    ): File = backupOperationMutex.withLock {
        val appContext = context.applicationContext
        val database = withContext(Dispatchers.IO) { OtakuDatabase.get(appContext) }
        exportBackupInternal(appContext, database, nowMillis, type, username, title)
    }

    /**
     * 一键导出备份（底层实现，便于测试/注入）。
     *
     * 重要约束：
     * - 不删除旧备份：每次导出都会生成一个新的备份文件并保留。
     * - 一致性：先复制出数据库快照副本，再对“同一个副本”计算 sha256 并打包，避免导出期间写入导致校验失败。
     *
     * @param context 任意 Context 均可，函数内部会自动转换为 applicationContext，避免 Activity 泄漏。
     * @param database Room 数据库实例（用于 checkpoint、读取统计、读取 db 元信息）。
     * @param nowMillis 当前时间戳（默认取系统时间；测试时可注入固定值）。
     */
    suspend fun exportBackup(
        context: Context,
        database: OtakuDatabase,
        nowMillis: Long = System.currentTimeMillis()
    ): File = backupOperationMutex.withLock {
        exportBackupInternal(context.applicationContext, database, nowMillis)
    }

    private suspend fun exportBackupInternal(
        appContext: Context,
        database: OtakuDatabase,
        nowMillis: Long,
        type: BackupType = BackupType.FULL,
        username: String = GUEST_AUTHOR,
        title: String? = null
    ): File = withContext(Dispatchers.IO) {
            // 1) 生成“不会覆盖旧备份”的输出文件名（必要时自动追加 _1/_2...）
            val outFile = BackupPaths.uniqueBackupFile(appContext, nowMillis, type, title)

            // 2) 临时文件：先写入 .tmp，写完再 rename 为正式备份文件，避免半成品
            val tmpFile = BackupPaths.tmpBackupFileFor(outFile)
            if (tmpFile.exists()) tmpFile.delete()

            // 3) 生成 backupId：manifest 与快照文件都使用同一个 ID，便于排错与追踪
            val backupId = BackupManifest.newBackupId()

            // 4) 导出一致性关键点：复制数据库快照副本
            //    - 后续 sha256 与 zip 内内容都基于这个“快照副本”，两者必然一致
            val backupsDir = BackupPaths.backupsDir(appContext)
            val snapshotDbFile = File(backupsDir, "otaku_master_snapshot_${backupId}.db")

            try {
                Log.d(TAG, "export start nowMillis=$nowMillis outFile=${outFile.absolutePath} tmpFile=${tmpFile.absolutePath} backupId=$backupId")
                Log.d(TAG, "export snapshot path=${snapshotDbFile.absolutePath}")

                if (type == BackupType.ANIME_LIST) AnimeListSnapshot.export(appContext, database, snapshotDbFile)
                else BackupDatabaseSource.copyDbForExport(appContext, database, snapshotDbFile)
                Log.d(TAG, "export snapshot copied size=${snapshotDbFile.length()}")

                // 5) 读取 App 版本信息，写入 manifest.app
                val pkgInfo = getPackageInfoCompat(appContext.packageManager, appContext.packageName)

                val versionName = pkgInfo.versionName ?: ""
                val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    pkgInfo.longVersionCode.toInt()
                } else {
                    @Suppress("DEPRECATION")
                    pkgInfo.versionCode
                }
                Log.d(TAG, "export app versionName=$versionName versionCode=$versionCode")

                // 6) 基于“快照副本”计算文件信息，写入 manifest.files（导入校验会用到）
                val dbSize = snapshotDbFile.length()
                val dbSha256 = sha256Hex(snapshotDbFile)
                Log.d(TAG, "export db size=$dbSize sha256=$dbSha256")

                val files = listOf(
                    BackupFileEntry(
                        path = "db/otaku_master.db",
                        size = dbSize,
                        sha256 = dbSha256
                    )
                )

                // 7) 生成 manifest.json
                val snapshotStats = queryStatisticsFromSQLiteFile(snapshotDbFile)
                Log.d(
                    TAG,
                    "export snapshotStats anime=${snapshotStats.animeCount} series=${snapshotStats.seriesCount} event=${snapshotStats.eventCount} text=${snapshotStats.textEntryCount}"
                )

                val manifest = BackupManifestData(
                    formatVersion = BackupManifest.FORMAT_VERSION,
                    backupType = type,
                    username = username,
                    displayName = outFile.nameWithoutExtension,
                    backupId = backupId,
                    createdAt = BackupManifest.createdAt(nowMillis),
                    app = BackupManifest.appInfo(appContext, versionName, versionCode),
                    database = BackupManifest.databaseInfo(appContext, database).let {
                        if (type == BackupType.FULL) it else it.copy(journalMode = "delete")
                    },
                    statistics = snapshotStats,
                    files = files
                )

                val manifestJson = BackupManifest.toJsonString(manifest)
                Log.d(TAG, "export manifest jsonLength=${manifestJson.length}")

                // 8) 写入 zip：结构固定为 manifest.json + db/otaku_master.db
                BackupZip.writeBackupZip(
                    tmpFile = tmpFile,
                    manifestJson = manifestJson,
                    dbFile = snapshotDbFile
                )
                Log.d(TAG, "export zip written tmpSize=${tmpFile.length()}")

                // 9) 原子替换：把临时文件改名为正式备份文件
                check(tmpFile.renameTo(outFile)) {
                    "备份文件生成失败：无法将临时文件移动为正式文件：${tmpFile.absolutePath} -> ${outFile.absolutePath}"
                }
                Log.d(TAG, "export success outFile=${outFile.absolutePath} size=${outFile.length()}")

                outFile
            } catch (e: Throwable) {
                Log.e(TAG, "export failed backupId=$backupId", e)
                throw e
            } finally {
                // 10) 清理快照文件：它只用于生成备份，不应长期占用空间
                deleteSqliteSidecars(snapshotDbFile)
                if (snapshotDbFile.exists()) snapshotDbFile.delete()

                // 如果中途失败，tmpFile 可能残留；这里尽量清理
                if (tmpFile.exists()) tmpFile.delete()
            }
    }

    /**
     * 导入预览信息：用于 UI 展示“存档 vs 本地”的数据对比。
     */
    data class ImportPreview(
        val type: BackupType,
        val archiveHash: String,
        val backupFile: File,
        val backupId: String,
        val createdAt: BackupCreatedAt,
        val backupStatistics: BackupStatistics,
        val localStatistics: BackupStatistics,
        val sourceVersion: String,
        val databaseHash: String,
        internal val temporary: Boolean
    )

    /**
     * 导入结果：测试阶段我们返回 requiresRestart=true，提示重启以确保所有 DAO/缓存读取到新库。
     */
    data class ImportResult(
        val backupFile: File,
        val backupId: String,
        val requiresRestart: Boolean
    )

    /**
     * 读取“最近的本地备份”的预览数据（不修改本地数据库）。
     */
    suspend fun prepareLatestImportPreview(context: Context): ImportPreview = preparePreview(context, null)

    suspend fun prepareSelectedImportPreview(context: Context, uri: Uri): ImportPreview =
        preparePreview(context, uri)

    suspend fun previewFile(context: Context, file: File) = backupOperationMutex.withLock {
        withContext(Dispatchers.IO) { readPreview(context.applicationContext, file, false) }
    }

    fun discardPreview(preview: ImportPreview?) {
        if (preview?.temporary == true) preview.backupFile.delete()
    }

    private suspend fun preparePreview(context: Context, uri: Uri?): ImportPreview = backupOperationMutex.withLock {
        var staged: File? = null
        try {
            withContext(Dispatchers.IO) {
                val appContext = context.applicationContext

                val backupFile = if (uri == null) {
                    BackupPaths.findLatestBackupFile(appContext)
                        ?: throw BackupNotFoundException("未找到本地备份文件（请先导出备份）")
                } else {
                    if (uri.scheme != "content") throw BackupCorruptedException("请通过系统文件选择器打开存档")
                    // 在私有目录暂存，避免用户选择的文档在确认前变化，也不会干扰最近的本地备份。
                    val file = File.createTempFile("selected-", ".otaku_backup", appContext.cacheDir)
                    staged = file
                    val input = appContext.contentResolver.openInputStream(uri)
                        ?: throw BackupNotFoundException("无法打开所选存档")
                    input.use { source ->
                        file.outputStream().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var remaining = file.parentFile!!.usableSpace / 2
                            while (true) {
                                val n = source.read(buffer)
                                if (n < 0) break
                                remaining -= n
                                if (remaining < 0) throw BackupVerificationFailedException("存档过大或可用空间不足")
                                output.write(buffer, 0, n)
                            }
                        }
                    }
                    file
                }

                readPreview(appContext, backupFile, uri != null)
            }
        } catch (error: Throwable) {
            staged?.delete()
            throw error
        }
    }

    private suspend fun readPreview(appContext: Context, backupFile: File, temporary: Boolean): ImportPreview {
        Log.d(TAG, "import preview start file=${backupFile.absolutePath} lastModified=${backupFile.lastModified()} size=${backupFile.length()}")

        val manifestJson = BackupZip.readManifestJson(backupFile)
        Log.d(TAG, "import preview manifestJson length=${manifestJson.length}")
        val manifest = BackupManifest.fromJsonString(manifestJson)
        if (manifest.app.packageName !in setOf("com.example.otakumaster", "com.ying.otakumaster", appContext.packageName)) {
            throw BackupCorruptedException("请选择兼容的御宅大师存档")
        }
        Log.d(TAG, "import preview parsed backupId=${manifest.backupId} createdAt=${manifest.createdAt.formatted}")

        val expectedDbEntry = manifest.files.firstOrNull { it.path == "db/otaku_master.db" }
            ?: throw BackupCorruptedException("备份文件损坏：manifest.files 缺少 db/otaku_master.db")

        val importTmpDir = File(appContext.cacheDir, "backup_preview").apply { mkdirs() }
        val tmpDbFile = File.createTempFile("preview-", ".db", importTmpDir)

        val archiveStats = try {
            BackupZip.extractDbToFile(backupFile, tmpDbFile, expectedDbEntry.size)
            val actualSize = tmpDbFile.length()
            if (actualSize != expectedDbEntry.size) {
                throw BackupVerificationFailedException(
                    "校验失败：数据库文件大小不一致（期望 ${expectedDbEntry.size}，实际 $actualSize）"
                )
            }
            val actualSha256 = sha256Hex(tmpDbFile)
            if (!actualSha256.equals(expectedDbEntry.sha256, ignoreCase = true)) {
                throw BackupVerificationFailedException(
                    "校验失败：数据库文件 sha256 不一致（期望 ${expectedDbEntry.sha256}，实际 $actualSha256）"
                )
            }
            verifySqliteDatabaseFile(tmpDbFile)
            queryStatisticsFromSQLiteFile(tmpDbFile)
        } finally {
            deleteSqliteSidecars(tmpDbFile)
            if (tmpDbFile.exists()) tmpDbFile.delete()
        }

        Log.d(
            TAG,
            "import preview archiveStats anime=${archiveStats.animeCount} series=${archiveStats.seriesCount} event=${archiveStats.eventCount} text=${archiveStats.textEntryCount}"
        )

        val localDb = OtakuDatabase.get(appContext)
        val localStats = BackupManifest.statistics(localDb)
        Log.d(TAG, "import preview localStats anime=${localStats.animeCount} series=${localStats.seriesCount} event=${localStats.eventCount} text=${localStats.textEntryCount}")

        return ImportPreview(
            type = manifest.backupType,
            archiveHash = sha256Hex(backupFile),
            backupFile = backupFile,
            backupId = manifest.backupId,
            createdAt = manifest.createdAt,
            backupStatistics = archiveStats,
            localStatistics = localStats,
            sourceVersion = manifest.app.versionName,
            databaseHash = expectedDbEntry.sha256,
            temporary = temporary
        )
    }

    suspend fun importLatestBackup(context: Context): ImportResult =
        importBackup(context, prepareLatestImportPreview(context))

    suspend fun importBackup(context: Context, preview: ImportPreview, merge: Boolean = false): ImportResult = backupOperationMutex.withLock {
        withContext(Dispatchers.IO) {
            val appContext = context.applicationContext

            val backupFile = preview.backupFile
            if (!backupFile.isFile) throw BackupNotFoundException("存档已失效，请重新选择")

            Log.d(TAG, "import start file=${backupFile.absolutePath} lastModified=${backupFile.lastModified()} size=${backupFile.length()}")

            val manifestJson = BackupZip.readManifestJson(backupFile)
            Log.d(TAG, "import manifestJson length=${manifestJson.length}")
            val manifest = BackupManifest.fromJsonString(manifestJson)
            Log.d(TAG, "import manifest backupId=${manifest.backupId} createdAt=${manifest.createdAt.formatted}")

            val expectedDbEntry = manifest.files.firstOrNull { it.path == "db/otaku_master.db" }
                ?: throw BackupCorruptedException("备份文件损坏：manifest.files 缺少 db/otaku_master.db")

            if (manifest.backupId != preview.backupId || expectedDbEntry.sha256 != preview.databaseHash ||
                manifest.backupType != preview.type || sha256Hex(backupFile) != preview.archiveHash) {
                throw BackupVerificationFailedException("存档已更改，请重新预览")
            }
            val importTmpDir = File(appContext.cacheDir, "backup_import").apply { mkdirs() }
            val tmpDbFile = File.createTempFile("import-", ".db", importTmpDir)

            try {
                Log.d(TAG, "import expected size=${expectedDbEntry.size} sha256=${expectedDbEntry.sha256} tmpDb=${tmpDbFile.absolutePath}")
                BackupZip.extractDbToFile(backupFile, tmpDbFile, expectedDbEntry.size)

                val actualSize = tmpDbFile.length()
                val actualSha256 = sha256Hex(tmpDbFile)
                Log.d(TAG, "import extracted size=$actualSize sha256=$actualSha256")

                if (actualSize != expectedDbEntry.size) {
                    throw BackupVerificationFailedException(
                        "校验失败：数据库文件大小不一致（期望 ${expectedDbEntry.size}，实际 $actualSize）"
                    )
                }

                if (!actualSha256.equals(expectedDbEntry.sha256, ignoreCase = true)) {
                    throw BackupVerificationFailedException(
                        "校验失败：数据库文件 sha256 不一致（期望 ${expectedDbEntry.sha256}，实际 $actualSha256）"
                    )
                }

                // 在替换前检查 SQLite 文件本身是否完整，并在替换后强制打开 Room。
                // replaceDatabaseFile 内部负责关闭 Room、原子替换及失败回滚。
                Log.d(TAG, "import validate and replace database file")
                if (preview.type == BackupType.ANIME_LIST) {
                    val clean = if (merge) null else File.createTempFile("clean-", ".db", importTmpDir)
                    try {
                        AnimeListSnapshot.restore(appContext, tmpDbFile, clean, OtakuDatabase.get(appContext))
                        if (clean != null) replaceDatabaseFile(appContext, clean)
                    } finally {
                        clean?.let { deleteSqliteSidecars(it); it.delete() }
                    }
                } else {
                    require(!merge)
                    replaceDatabaseFile(appContext, tmpDbFile)
                }
                Log.d(TAG, "import replace and Room validation completed")

                ImportResult(
                    backupFile = backupFile,
                    backupId = manifest.backupId,
                    requiresRestart = !merge
                )
            } catch (e: Throwable) {
                Log.e(TAG, "import failed file=${backupFile.absolutePath}", e)
                throw e
            } finally {
                deleteSqliteSidecars(tmpDbFile)
                if (tmpDbFile.exists()) tmpDbFile.delete()
            }
        }
    }

    /**
     * 安全替换正式数据库。
     *
     * 顺序：
     * 1. 校验待导入数据库；
     * 2. 关闭 Room；
     * 3. 用 VACUUM INTO 创建当前数据库的独立回滚快照；
     * 4. 将待导入数据库复制到正式数据库同目录的 staging 文件并 fsync；
     * 5. 确认旧数据库 WAL 已 checkpoint，删除旧 sidecar；
     * 6. 使用同目录 rename 原子替换；
     * 7. 强制打开 Room，触发 Schema 检查和必要的 Migration；
     * 8. 任一步骤失败，恢复回滚快照并重新打开旧数据库。
     */
    private fun replaceDatabaseFile(context: Context, srcDbFile: File) {
        val appContext = context.applicationContext
        val targetDbFile = appContext.getDatabasePath("otaku_master.db")
        val parent = targetDbFile.parentFile
            ?: throw BackupDatabaseReplaceFailedException("无法定位应用数据库目录")

        if (!parent.exists() && !parent.mkdirs()) {
            throw BackupDatabaseReplaceFailedException("无法创建应用数据库目录")
        }

        val stagingFile = File(
            parent,
            ".${targetDbFile.name}.import-${UUID.randomUUID()}.tmp"
        )

        var rollbackFile: File? = null
        var roomClosed = false
        var installed = false
        var preserveRollbackFile = false

        try {
            // 在关闭当前数据库前，先确认导入文件不是损坏的 SQLite 文件。
            verifySqliteDatabaseFile(srcDbFile)

            Log.d(TAG, "replace: closing Room before database file operations")
            roomClosed = true
            OtakuDatabase.closeInstance()

            // 回滚快照必须在 Room 关闭后创建，确保快照包含最后一次已提交的数据。
            rollbackFile = createRollbackSnapshot(targetDbFile)
            Log.d(
                TAG,
                "replace: rollback snapshot=${rollbackFile?.absolutePath ?: "<no previous database>"}"
            )

            copyFileAndSync(srcDbFile, stagingFile)
            verifySqliteDatabaseFile(stagingFile)

            // 只有 WAL 已经完全 checkpoint 后才允许清理旧 sidecar。
            ensureOldDatabaseSidecarsAreSafeToRemove(targetDbFile)
            deleteSqliteSidecarsStrict(targetDbFile)

            // staging 与正式数据库位于同一目录/文件系统；rename 在文件系统层面原子替换。
            Os.rename(stagingFile.absolutePath, targetDbFile.absolutePath)
            installed = true

            verifySqliteDatabaseFile(targetDbFile)

            // build() 本身是惰性打开；访问 writableDatabase 才会真正触发 Room Schema 校验/Migration。
            val importedDatabase = OtakuDatabase.get(appContext)
            importedDatabase.openHelper.writableDatabase
            importedDatabase.openHelper.readableDatabase.query(
                "SELECT 1 FROM sqlite_master LIMIT 1"
            ).use { cursor ->
                if (!cursor.moveToFirst()) {
                    throw BackupDatabaseReplaceFailedException("导入后的数据库无法读取")
                }
            }

            Log.d(TAG, "replace: imported database opened and validated successfully")
        } catch (cause: Throwable) {
            Log.e(TAG, "replace: database import failed", cause)

            // 如果尚未关闭 Room，失败发生在文件操作之前，不触碰当前数据库。
            if (!roomClosed) {
                if (cause is Error) throw cause
                if (cause is BackupException) throw cause
                throw BackupDatabaseReplaceFailedException("导入数据库失败，原数据库未修改。", cause)
            }

            var diskRestored = !installed
            try {
                // 关闭可能已经打开失败/迁移失败的新 Room 实例。
                OtakuDatabase.closeInstance()

                if (installed) {
                    // 这里的 sidecar 属于刚导入的新库，可以在连接关闭后丢弃。
                    deleteSqliteSidecarsStrict(targetDbFile)

                    val rollback = rollbackFile
                    if (rollback != null && rollback.exists()) {
                        Os.rename(rollback.absolutePath, targetDbFile.absolutePath)
                        rollbackFile = null
                    } else {
                        // 设备原先没有数据库时，没有旧快照可恢复；删除失败的新库，之后由 Room 重建空库。
                        if (targetDbFile.exists() && !targetDbFile.delete()) {
                            throw BackupDatabaseReplaceFailedException("无法清理导入失败的数据库文件")
                        }
                    }
                    diskRestored = true
                }

                // 如果 rename 尚未发生，正式数据库仍是旧库；如果发生过，则上面已恢复旧快照。
                val recoveredDatabase = OtakuDatabase.get(appContext)
                recoveredDatabase.openHelper.writableDatabase
            } catch (restoreError: Throwable) {
                cause.addSuppressed(restoreError)
                preserveRollbackFile = rollbackFile?.exists() == true

                if (cause is Error) throw cause
                if (restoreError is Error) throw restoreError

                val rollbackPath = rollbackFile?.takeIf { it.exists() }?.absolutePath
                val message = if (diskRestored) {
                    "导入失败。原数据库文件已恢复，但 Room 重新打开失败。请停止继续写入并保留应用数据。"
                } else {
                    "导入失败，且自动恢复原数据库失败。请停止继续操作。回滚文件：${rollbackPath ?: "未生成"}"
                }
                throw BackupDatabaseReplaceFailedException(message, cause)
            }

            if (cause is Error) throw cause
            if (cause is BackupException) throw cause
            throw BackupDatabaseReplaceFailedException("导入失败，原数据库已恢复。", cause)
        } finally {
            if (stagingFile.exists() && !stagingFile.delete()) {
                Log.w(TAG, "replace: could not delete staging file ${stagingFile.absolutePath}")
            }

            // 成功导入或已确认旧数据库重新打开成功后，回滚快照才可以删除。
            if (!preserveRollbackFile && rollbackFile?.exists() == true) {
                if (!rollbackFile!!.delete()) {
                    Log.w(TAG, "replace: could not delete rollback file ${rollbackFile!!.absolutePath}")
                }
            }
        }
    }

    /**
     * 创建旧数据库的独立、可回滚快照。
     *
     * 使用 SQLite 的 VACUUM INTO，而不是直接复制 .db 文件，避免漏掉 WAL 中已提交的数据。
     */
    private fun createRollbackSnapshot(targetDbFile: File): File? {
        if (!targetDbFile.exists()) return null

        val parent = targetDbFile.parentFile
            ?: throw BackupDatabaseReplaceFailedException("无法定位原数据库目录")
        val rollbackFile = File(
            parent,
            ".${targetDbFile.name}.rollback-${UUID.randomUUID()}.db"
        )

        try {
            val sourceDb = SQLiteDatabase.openDatabase(
                targetDbFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READWRITE
            )

            try {
                sourceDb.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { cursor ->
                    if (!cursor.moveToFirst()) {
                        throw BackupDatabaseReplaceFailedException(
                            "无法确认原数据库 WAL checkpoint 状态，已取消导入。"
                        )
                    }

                    val busy = cursor.getInt(0)
                    val logFrames = cursor.getInt(1)
                    val checkpointedFrames = cursor.getInt(2)

                    if (busy != 0 || (logFrames >= 0 && checkpointedFrames < logFrames)) {
                        throw BackupDatabaseReplaceFailedException(
                            "原数据库仍有未完成的 WAL 写入，已取消导入以保护现有数据。"
                        )
                    }
                }

                val escapedPath = rollbackFile.absolutePath.replace("'", "''")
                sourceDb.execSQL("VACUUM INTO '$escapedPath'")
            } finally {
                sourceDb.close()
            }

            verifySqliteDatabaseFile(rollbackFile)
            return rollbackFile
        } catch (e: Exception) {
            if (rollbackFile.exists()) rollbackFile.delete()
            if (e is BackupException) throw e
            throw BackupDatabaseReplaceFailedException(
                "无法创建原数据库回滚副本，已取消导入。原数据库未被替换。",
                e
            )
        }
    }

    /** 将导入文件复制到与正式数据库相同的文件系统，并确保内容落盘。 */
    private fun copyFileAndSync(source: File, destination: File) {
        if (!source.isFile || source.length() <= 0L) {
            throw BackupCorruptedException("待导入数据库文件不存在或为空")
        }

        FileInputStream(source).use { input ->
            FileOutputStream(destination, false).use { output ->
                input.copyTo(output)
                output.fd.sync()
            }
        }

        if (!destination.isFile || destination.length() != source.length()) {
            throw BackupDatabaseReplaceFailedException("准备导入数据库失败：临时文件长度不一致")
        }
    }

    /**
     * 检查 SQLite 完整性及 Room 数据库标识。
     * Room 的实际版本兼容性仍由后续 Room.open + Migration 再次验证。
     */
    private fun verifySqliteDatabaseFile(dbFile: File) {
        if (!dbFile.isFile || dbFile.length() <= 0L) {
            throw BackupCorruptedException("数据库文件不存在或为空")
        }

        val db = try {
            SQLiteDatabase.openDatabase(
                dbFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY
            )
        } catch (e: Exception) {
            throw BackupCorruptedException("数据库文件无法作为 SQLite 数据库打开", e)
        }

        try {
            db.rawQuery("PRAGMA integrity_check", null).use { cursor ->
                if (!cursor.moveToFirst()) {
                    throw BackupCorruptedException("SQLite 完整性检查没有返回结果")
                }

                do {
                    val result = cursor.getString(0)
                    if (!result.equals("ok", ignoreCase = true)) {
                        throw BackupCorruptedException("SQLite 完整性检查失败：$result")
                    }
                } while (cursor.moveToNext())
            }

            val userVersion = db.rawQuery("PRAGMA user_version", null).use { cursor ->
                if (cursor.moveToFirst()) cursor.getInt(0) else 0
            }
            if (userVersion <= 0) {
                throw BackupCorruptedException("数据库缺少有效的 Room Schema 版本")
            }

            val hasRoomMasterTable = db.rawQuery(
                "SELECT 1 FROM sqlite_master WHERE type='table' AND name='room_master_table' LIMIT 1",
                null
            ).use { cursor -> cursor.moveToFirst() }

            if (!hasRoomMasterTable) {
                throw BackupCorruptedException("数据库缺少 Room 元数据表，不能安全导入")
            }
        } catch (e: BackupException) {
            throw e
        } catch (e: Exception) {
            throw BackupCorruptedException("读取或检查 SQLite 数据库时发生错误", e)
        } finally {
            db.close()
        }
    }

    /** WAL/journal 仍有数据时禁止删除 sidecar，避免破坏原数据库。 */
    private fun ensureOldDatabaseSidecarsAreSafeToRemove(dbFile: File) {
        val parent = dbFile.parentFile ?: return
        val walFile = File(parent, "${dbFile.name}-wal")
        val journalFile = File(parent, "${dbFile.name}-journal")

        if (walFile.exists() && walFile.length() > 0L) {
            throw BackupDatabaseReplaceFailedException(
                "原数据库 WAL 文件仍包含数据，已取消导入以避免数据丢失。请重试。"
            )
        }

        if (journalFile.exists() && journalFile.length() > 0L) {
            throw BackupDatabaseReplaceFailedException(
                "原数据库仍存在未完成的事务日志，已取消导入以保护现有数据。"
            )
        }
    }

    /** 数据库连接关闭后严格删除 sidecar；删除失败时不继续替换。 */
    private fun deleteSqliteSidecarsStrict(dbFile: File) {
        val parent = dbFile.parentFile ?: return
        val sidecars = listOf(
            File(parent, "${dbFile.name}-wal"),
            File(parent, "${dbFile.name}-shm"),
            File(parent, "${dbFile.name}-journal")
        )

        sidecars.forEach { file ->
            if (file.exists() && !file.delete()) {
                throw BackupDatabaseReplaceFailedException(
                    "无法清理数据库临时文件：${file.name}"
                )
            }
        }
    }

    private fun getPackageInfoCompat(pm: PackageManager, packageName: String): PackageInfo {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(packageName, 0)
        }
    }

    internal fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString(separator = "") { b -> "%02x".format(b) }
    }

    private fun queryStatisticsFromSQLiteFile(dbFile: File): BackupStatistics {
        val db = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        try {
            fun queryCount(sql: String): Long {
                db.rawQuery(sql, null).use { c ->
                    return if (c.moveToFirst()) c.getLong(0) else 0L
                }
            }

            return BackupStatistics(
                animeCount = queryCount("SELECT COUNT(*) FROM anime WHERE isDeleted=0"),
                seriesCount = queryCount("SELECT COUNT(*) FROM anime_series WHERE isDeleted=0"),
                eventCount = queryCount("SELECT COUNT(*) FROM anime_status_event"),
                textEntryCount = queryCount("SELECT COUNT(*) FROM anime_text_entry WHERE isDeleted=0")
            )
        } finally {
            db.close()
        }
    }

    private fun deleteSqliteSidecars(dbFile: File) {
        val parent = dbFile.parentFile ?: return
        val name = dbFile.name
        File(parent, "$name-wal").delete()
        File(parent, "$name-shm").delete()
        File(parent, "$name-journal").delete()
    }
}
