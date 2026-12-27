package com.example.otakumaster.ui.screens.profile

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.otakumaster.OtakuMasterApp
import com.example.otakumaster.data.backup.*
import com.example.otakumaster.data.network.CloudException
import com.example.otakumaster.data.network.model.SharePreview
import kotlinx.coroutines.*

internal enum class BackupDialog { Export, Find, Rename, Details, Share, Delete, DeleteCloud, Import }

internal class BackupViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as OtakuMasterApp
    private val library = app.backups
    val profile = app.accounts.profile
    val local = library.local
    val remote = library.remote
    val pins get() = library.pins.value
    val pinChanges = library.pins
    val locked = library.locked
    var searchError by mutableStateOf<String?>(null)
        private set
    var ascending by mutableStateOf(false)
    var dialog by mutableStateOf<BackupDialog?>(null)
        private set
    var selected by mutableStateOf<String?>(null)
        private set
    var query by mutableStateOf("")
        private set
    var result by mutableStateOf<SharePreview?>(null)
        private set
    var preview by mutableStateOf<BackupRepository.ImportPreview?>(null)
        private set
    var busy by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)
    var restart by mutableStateOf(false)
        private set

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            try {
                app.accounts.restore()
                app.accounts.expireIfNeeded()
                library.scan()
                profile.value?.takeIf { it.mustChangePassword == false && !remote.value.loading }?.let {
                    library.sync(it.uid)
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { message = e.backupMessage() }
        }
    }

    fun open(next: BackupDialog, row: ArchiveRow? = null) {
        if (busy != null) return
        selected = row?.hash
        if (next == BackupDialog.Find) changeQuery("")
        dialog = next
    }

    fun dismiss() {
        if (busy != null) return
        BackupRepository.discardPreview(preview)
        preview = null
        dialog = null
        selected = null
        result = null
    }

    override fun onCleared() { BackupRepository.discardPreview(preview) }

    private fun execute(label: String, action: suspend () -> Unit) {
        if (busy != null) return
        busy = label
        viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                message = e.backupMessage()
                if (e is CloudException && e.code == "DUPLICATE_BACKUP") refresh()
            } finally {
                busy = null
            }
        }
    }

    fun changeQuery(value: String) {
        searchError = null
        query = value
        result = null
    }

    fun search() = execute("正在查找分享") {
        result = null
        searchError = null
        try {
            result = library.search(query)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            searchError = e.backupMessage()
        }
    }

    fun download(title: String?) = execute("正在下载并校验") {
        val file = library.downloadShare(query, requireNotNull(result), title)
        preview = BackupRepository.previewFile(app, file)
        dialog = BackupDialog.Import
    }

    fun selectFile(uri: Uri) = execute("正在校验存档") {
        preview = BackupRepository.prepareSelectedImportPreview(app, uri)
        dialog = BackupDialog.Import
    }

    fun prepare(row: ArchiveRow) = execute("正在校验存档") {
        val file = library.ensureLocal(row, profile.value?.uid)
        val checked = BackupRepository.previewFile(app, file)
        if (checked.archiveHash != row.hash) throw BackupCorruptedException("存档已变化，请刷新后重试")
        preview = checked
        dialog = BackupDialog.Import
    }

    fun restore(merge: Boolean) = execute(if (merge) "正在合并清单" else "正在恢复存档") {
        val checked = requireNotNull(preview)
        val outcome = BackupRepository.importBackup(app, checked, merge)
        BackupRepository.discardPreview(checked)
        preview = null
        dialog = null
        restart = outcome.requiresRestart
        if (merge) message = "合并完成，已有番剧和观看记录已保留。"
    }

    fun export(type: BackupType, title: String?) = execute("正在导出到本地") {
        library.export(type, title)
        dialog = null
    }

    fun rename(row: ArchiveRow, title: String) = execute("正在重命名") {
        library.rename(row, title)
        dialog = BackupDialog.Details
    }

    fun pin(row: ArchiveRow) = library.pin(row.hash, !row.pinned)

    fun upload(row: ArchiveRow) = execute("正在上传存档") {
        val uid = profile.value?.uid ?: throw CloudException("SESSION_EXPIRED")
        library.upload(row, uid)
    }

    fun share(row: ArchiveRow, enabled: Boolean) = execute("正在更新共享状态") {
        val uid = profile.value?.uid ?: throw CloudException("SESSION_EXPIRED")
        library.sharing(row, uid, enabled)
        dialog = null
    }

    fun delete(row: ArchiveRow, cloudOnly: Boolean) = execute("正在删除存档") {
        library.delete(row, profile.value?.uid, cloudOnly)
        if (!cloudOnly && row.pinned) pin(row)
        dialog = null
    }
}
