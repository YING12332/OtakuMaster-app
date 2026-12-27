package com.example.otakumaster.data.backup

import android.content.Context
import com.example.otakumaster.data.network.*
import com.example.otakumaster.data.network.api.BackupApi
import com.example.otakumaster.data.network.model.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import java.io.File
import java.util.UUID

internal data class RemoteArchives(val uid: String? = null, val items: List<CloudBackup> = emptyList(),
    val loading: Boolean = false, val error: String? = null)

/** 本地目录跨账号保留，云端状态只属于当前会话。登录只补齐文件，不触发数据库导入。 */
internal class BackupLibrary(
    private val context: Context,
    private val accounts: AccountRepository,
    private val api: BackupApi
) {
    private val disk = Mutex()
    private val changes = Mutex()
    private val files = MutableStateFlow<List<LocalArchive>>(emptyList())
    val local = files.asStateFlow()
    private val cloud = MutableStateFlow(RemoteArchives())
    val remote = cloud.asStateFlow()
    private val prefs by lazy { context.getSharedPreferences("backup_library", Context.MODE_PRIVATE) }

    private val pinPrefs by lazy { context.getSharedPreferences("backup_pins", Context.MODE_PRIVATE) }
    private val pinned = MutableStateFlow(pinPrefs.getStringSet("pins", null)?.toSet().orEmpty())
    val pins = pinned.asStateFlow()

    fun pin(hash: String, enabled: Boolean) {
        pinned.update { if (enabled) it + hash else it - hash }
        pinPrefs.edit().putStringSet("pins", pinned.value).apply()
    }

    // 断网、退出账号后仍保留已同步文件的锁，直到对应账号确认云端副本已删除。
    private fun knownCloudFiles() = prefs.all.filterKeys { it.startsWith("synced:") }
        .values.filterIsInstance<Set<*>>().flatMap { it.filterIsInstance<String>() }.toSet()
    private val locks = MutableStateFlow(knownCloudFiles())
    val locked = locks.asStateFlow()

    private fun rememberSynced(uid: String, records: List<CloudBackup>) {
        prefs.edit().putStringSet("synced:$uid", records.map { it.sha256 }.toSet()).apply()
        locks.value = knownCloudFiles()
    }

    suspend fun observeLogin() {
        accounts.profile.map { it?.takeIf { p -> p.mustChangePassword == false }?.uid }
            .distinctUntilChanged().collectLatest { uid ->
                cloud.value = RemoteArchives()
                if (uid != null) sync(uid)
            }
    }

    suspend fun scan() = withContext(Dispatchers.IO) {
        disk.withLock { scanDirectory() }
    }

    private fun scanDirectory() {
        val archives = BackupPaths.backupsDir(context).listFiles { f ->
            f.isFile && f.name.endsWith(".otaku_backup", ignoreCase = true)
        } ?: emptyArray()
        files.value = archives.sortedBy { it.name }.mapNotNull { file ->
            try {
                val meta = BackupManifest.fromJsonString(BackupZip.readManifestJson(file))
                LocalArchive(file, meta, BackupRepository.sha256Hex(file))
            } catch (_: Exception) { null }
        }
    }

    private fun checkAccount(uid: String) {
        if (accounts.profile.value?.uid != uid) throw CloudException("SESSION_EXPIRED")
    }

    suspend fun sync(uid: String) = withContext(Dispatchers.IO) {
        changes.withLock {
            if (accounts.profile.value?.uid != uid) return@withLock
            cloud.value = cloud.value.takeIf { it.uid == uid }?.copy(loading = true, error = null)
                ?: RemoteArchives(uid, loading = true)
            try {
                scan()
                accounts.withSession { auth ->
                    checkAccount(uid)
                    val records = mutableListOf<CloudBackup>()
                    var page = 1
                    do {
                        val batch = cloudBody { api.list(auth, page++) }
                        records.addAll(batch.items)
                    } while (batch.items.isNotEmpty() && records.size < batch.total)
                    checkAccount(uid)
                    rememberSynced(uid, records)
                    cloud.value = RemoteArchives(uid, records, loading = true)
                    var missing = 0
                    for (item in records) {
                        if (local.value.any { it.hash == item.sha256 }) continue
                        try {
                            checkAccount(uid)
                            download(item.sha256, item.sizeBytes, item.backupType, item.formatVersion,
                                item.backupTime, uid, item.originalFileName) { api.download(auth, item.cloudBackupId) }
                        } catch (e: CancellationException) { throw e }
                        catch (e: Exception) {
                            if (e is CloudException && e.code in setOf("SESSION_EXPIRED", "PASSWORD_CHANGE_REQUIRED")) throw e
                            missing++
                        }
                    }
                    if (missing > 0) throw BackupCorruptedException("有 ${missing} 份云端存档未下载成功")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                cloud.update { it.copy(error = e.backupMessage()) }
            } finally {
                cloud.update { if (accounts.profile.value?.uid == uid) it.copy(loading = false) else RemoteArchives() }
            }
        }
    }

    suspend fun export(type: BackupType, title: String? = null) {
        accounts.restore()
        accounts.expireIfNeeded()
        val author = accounts.profile.value?.username ?: GUEST_AUTHOR
        withContext(Dispatchers.IO) {
            disk.withLock {
                BackupRepository.exportBackup(context, type = type, username = author, title = title)
                scanDirectory()
            }
        }
    }

    private fun checkLocalOnly(hash: String) {
        if (hash in locked.value || cloud.value.items.any { it.sha256 == hash })
            throw BackupCorruptedException("请先仅删除云端副本，再重命名本地存档")
    }

    suspend fun rename(row: ArchiveRow, title: String) = withContext(Dispatchers.IO) {
        changes.withLock {
            if (row.cloud != null) throw BackupCorruptedException("请先仅删除云端副本，再重命名本地存档")
            disk.withLock { renameLocal(requireNotNull(row.local), title) }
        }
    }

    private fun renameLocal(item: LocalArchive, title: String): File {
        checkLocalOnly(item.hash)
        val source = item.file
        val name = BackupPaths.requireTitle(title)
        val target = File(BackupPaths.backupsDir(context), name + BackupPaths.EXTENSION)
        if (!source.isFile || item !in files.value || BackupRepository.sha256Hex(source) != item.hash)
            throw BackupCorruptedException("存档已更改，请刷新后重试")
        if (target == source) return source
        if (target.exists()) throw BackupCorruptedException("已有同名存档，请换个名称")
        if (!source.renameTo(target)) throw BackupCorruptedException("无法重命名，请检查本地文件")
        prefs.edit().putString("title:${item.hash}", name).apply()
        files.update { list -> list.map { if (it == item) item.copy(file = target) else it } }
        return target
    }

    // 下载时改名只影响本机文件。仅在用户决定上传时，将新名称写入将要共享的清单。
    internal suspend fun prepareNamedUpload(local: LocalArchive): LocalArchive = disk.withLock {
        val name = prefs.getString("title:${local.hash}", null) ?: return@withLock local
        if (name != local.file.nameWithoutExtension || name == local.manifest.displayName) return@withLock local
        checkLocalOnly(local.hash)
        if (local !in files.value || BackupRepository.sha256Hex(local.file) != local.hash)
            throw BackupCorruptedException("存档已更改，请刷新后重试")
        val temp = File.createTempFile("named-", ".tmp", local.file.parentFile)
        try {
            BackupZip.copyWithTitle(local, temp, name)
            val preview = BackupRepository.previewFile(context, temp)
            if (preview.databaseHash != local.manifest.files.single().sha256 || preview.backupId != local.manifest.backupId)
                throw BackupVerificationFailedException("存档内容已变化，请重新检查")
            val updated = LocalArchive(local.file, local.manifest.copy(displayName = name), preview.archiveHash)
            android.system.Os.rename(temp.absolutePath, local.file.absolutePath)
            if (local.hash in pinned.value) {
                pin(updated.hash, true)
                pin(local.hash, false)
            }
            prefs.edit().remove("title:${local.hash}").apply()
            files.update { list -> list.map { if (it == local) updated else it } }
            updated
        } finally {
            temp.delete()
        }
    }

    suspend fun upload(row: ArchiveRow, uid: String) = withContext(Dispatchers.IO) {
        changes.withLock {
            accounts.withSession { auth ->
                checkAccount(uid)
                if (!row.ownedBy(accounts.profile.value?.username) || row.cloud != null) throw CloudException("FORBIDDEN")
                if (cloud.value.items.any { it.sha256 == row.hash }) throw CloudException("DUPLICATE_BACKUP")
                val upload = prepareNamedUpload(requireNotNull(row.local))
                val file = upload.file
                val preview = BackupRepository.previewFile(context, file)
                if (preview.archiveHash != upload.hash) throw BackupCorruptedException("存档已更改，请刷新列表")
                val config = accounts.config()
                val quota = cloudBody { api.quota(auth) }
                if (file.length() > minOf(config.maxBackupBytes, quota.maxFileBytes)) throw CloudException("FILE_TOO_LARGE")
                if (quota.limitCount?.let { quota.usedCount >= it } == true) throw CloudException("QUOTA_COUNT_EXCEEDED")
                if (quota.limitBytes?.let { file.length() > it - quota.usedBytes } == true) throw CloudException("QUOTA_BYTES_EXCEEDED")
                val part = MultipartBody.Part.createFormData("file", file.name, file.asRequestBody("application/zip".toMediaType()))
                // 不确定上传是否到达时，重试复用本次操作的 UUID。成功后再上传使用新键。
                val slot = "upload:$uid:${upload.hash}:${file.name}"
                val key = prefs.getString(slot, null) ?: UUID.randomUUID().toString().also {
                    prefs.edit().putString(slot, it).commit()
                }
                checkAccount(uid)
                val saved = cloudBody { api.upload(auth, key, part) }.backup
                prefs.edit().remove(slot).apply()
                checkAccount(uid)
                if (saved.sha256 != upload.hash) throw CloudException("INVALID_RESPONSE")
                upsert(uid, saved)
            }
        }
    }

    private fun upsert(uid: String, saved: CloudBackup) {
        val previous = cloud.value.takeIf { it.uid == uid }?.items.orEmpty()
        val records = previous.filterNot { it.sha256 == saved.sha256 } + saved
        rememberSynced(uid, records)
        cloud.value = RemoteArchives(uid, records)
    }

    suspend fun sharing(row: ArchiveRow, uid: String, shared: Boolean) = changes.withLock {
        accounts.withSession { auth ->
            checkAccount(uid)
            if (!row.ownedBy(accounts.profile.value?.username)) throw CloudException("FORBIDDEN")
            val id = requireNotNull(row.cloud).cloudBackupId
            val updated = cloudBody { api.sharing(auth, id, Sharing(shared)) }
            checkAccount(uid)
            upsert(uid, updated)
        }
    }

    suspend fun delete(row: ArchiveRow, uid: String?, cloudOnly: Boolean) = withContext(Dispatchers.IO) {
        changes.withLock {
            if (cloudOnly) {
                val retained = ensureLocal(row, uid)
                if (!retained.isFile || BackupRepository.sha256Hex(retained) != row.hash) {
                    throw BackupVerificationFailedException("无法确认本地副本完整，已保留云端存档，请刷新后重试")
                }
            }
            if (row.cloud != null) accounts.withSession { auth ->
                checkAccount(requireNotNull(uid))
                cloudBody { api.delete(auth, row.cloud.cloudBackupId) }
                checkAccount(uid)
                cloud.update { state -> state.copy(items = state.items.filterNot { it.sha256 == row.hash }) }
                rememberSynced(uid, cloud.value.items)
            }
            if (!cloudOnly) disk.withLock {
                for (item in files.value.filter { it.hash == row.hash }) {
                    if (!item.file.exists()) continue
                    if (BackupRepository.sha256Hex(item.file) != row.hash || !item.file.delete()) {
                        throw BackupCorruptedException("本地文件发生变化或无法删除，请刷新后重试")
                    }
                }
                scanDirectory()
            }
        }
    }

    suspend fun search(id: String) = cloudBody { api.preview(ShareKey(id.trim())) }

    suspend fun downloadShare(id: String, preview: SharePreview, title: String? = null) = withContext(Dispatchers.IO) {
        changes.withLock {
            download(preview.sha256, preview.sizeBytes, preview.backupType, preview.formatVersion, preview.backupTime,
                null, null, title) { api.shared(ShareKey(id.trim())) }
        }
    }

    suspend fun ensureLocal(row: ArchiveRow, uid: String?): File {
        row.local?.let { return it.file }
        val item = requireNotNull(row.cloud)
        return withContext(Dispatchers.IO) {
            accounts.withSession { auth ->
                checkAccount(requireNotNull(uid))
                download(item.sha256, item.sizeBytes, item.backupType, item.formatVersion,
                    item.backupTime, uid, item.originalFileName) { api.download(auth, item.cloudBackupId) }
            }
        }
    }

    private suspend fun download(hash: String, size: Long, type: String, version: Int, time: Long,
                                 owner: String?, name: String?, localTitle: String? = null,
                                 request: suspend () -> Response<ResponseBody>): File {
        fun invalid(): Nothing = throw BackupVerificationFailedException("下载的存档校验失败，请重试")
        if (size !in 1L..268435456L || !hash.matches(Regex("[a-f0-9]{64}"))) invalid()
        val dir = BackupPaths.backupsDir(context)
        val temp = File.createTempFile("download-", ".tmp", dir)
        try {
            val response = cloudResponse(request)
            (response.body() ?: invalid()).use { body ->
                if (response.headers()["X-Content-SHA256"] != hash || body.contentLength() != size) invalid()
                body.byteStream().use { input ->
                    temp.outputStream().use { out ->
                        val buffer = ByteArray(65536)
                        var remaining = size
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val n = input.read(buffer)
                            if (n < 0) break
                            remaining -= n
                            if (remaining < 0) invalid()
                            out.write(buffer, 0, n)
                        }
                        if (remaining != 0L) invalid()
                        out.fd.sync()
                    }
                }
            }
            if (BackupRepository.sha256Hex(temp) != hash) invalid()
            val meta = BackupManifest.fromJsonString(BackupZip.readManifestJson(temp))
            if (meta.formatVersion != version || meta.backupType.name != type || meta.createdAt.timestamp != time) invalid()
            val preview = BackupRepository.previewFile(context, temp)
            if (preview.archiveHash != hash || preview.backupStatistics != meta.statistics) invalid()
            return disk.withLock {
                if (owner != null) checkAccount(owner)
                val custom = localTitle?.let(BackupPaths::requireTitle)
                if (custom != null) checkLocalOnly(hash)
                files.value.firstOrNull { it.hash == hash && it.file.isFile }?.let {
                    return@withLock if (custom == null) it.file else renameLocal(it, custom)
                }
                val original = name?.takeIf { it.endsWith(BackupPaths.EXTENSION, true) }?.let(BackupPaths::title)
                val target = BackupPaths.uniqueBackupFile(context, time, meta.backupType,
                    custom ?: original ?: meta.displayName)
                if (!temp.renameTo(target)) throw BackupCorruptedException("无法保存下载的存档")
                if (custom != null) prefs.edit().putString("title:$hash", target.nameWithoutExtension).apply()
                files.update { it + LocalArchive(target, meta, hash) }
                target
            }
        } finally {
            temp.delete()
        }
    }
}

internal fun Exception.backupMessage(): String = when (this) {
    is BackupException -> userMessage
    is CloudException -> when (code) {
        "SHARE_UNAVAILABLE" -> "分享已失效或不可用"
        "SESSION_EXPIRED" -> "登录已过期，请重新登录"
        "PASSWORD_CHANGE_REQUIRED" -> "请先在云端账号中修改密码"
        "QUOTA_COUNT_EXCEEDED" -> "云端存档数量已达上限"
        "QUOTA_BYTES_EXCEEDED" -> "云端剩余容量不足"
        "DUPLICATE_BACKUP" -> "这份存档已上传，正在刷新列表"
        "FILE_TOO_LARGE" -> "文件超过云端单份存档上限"
        "RATE_LIMITED" -> "操作过于频繁，请稍后重试"
        "STORAGE_LOW" -> "服务器存储空间不足"
        "NETWORK" -> "无法连接云端，请检查网络"
        "FORBIDDEN" -> "此存档属于其他账号"
        else -> "云端操作失败，请稍后重试"
    }
    else -> "操作未完成，请检查文件、网络和可用空间"
}
