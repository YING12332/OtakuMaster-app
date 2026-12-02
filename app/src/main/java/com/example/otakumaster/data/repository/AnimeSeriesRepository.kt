package com.example.otakumaster.data.repository

import androidx.room.withTransaction
import com.example.otakumaster.data.query.SeriesManagementRecord
import com.example.otakumaster.data.query.SeriesDeletePreview
import com.example.otakumaster.data.query.SeriesDeleteResult
import com.example.otakumaster.data.query.SeriesRenameResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import com.example.otakumaster.core.IdGenerator
import com.example.otakumaster.data.db.OtakuDatabase
import com.example.otakumaster.data.db.entities.AnimeSeriesEntity
import com.example.otakumaster.utils.TimeUtils

/**
 * AnimeSeriesRepository：系列表的业务入口
 * 作用：封装 AnimeSeriesDao 的常用操作，统一软删除规则与创建逻辑；V1 不做“按创建时间排序”（你没有 createdAt 字段）。
 */
class AnimeSeriesRepository(private val db: OtakuDatabase) {

    private val dao = db.animeSeriesDao() // 系列表 Dao

    suspend fun listNameAsc(): List<AnimeSeriesEntity> = dao.getAllActiveByNameAsc() // 系列列表：名字A→Z

    suspend fun listNameDesc(): List<AnimeSeriesEntity> = dao.getAllActiveByNameDesc() // 系列列表：名字Z→A

    suspend fun listCreatedAtDesc(): List<AnimeSeriesEntity> = dao.getAllActiveByCreatedAtDesc()//系列列表：时间倒序

    suspend fun getById(id: String): AnimeSeriesEntity? = dao.getById(id) // 单条：不过滤删除（回收站/调试）

    suspend fun getActiveById(id: String): AnimeSeriesEntity? = dao.getActiveById(id) // 单条：未删除（正常页面）

    suspend fun existsExactName(name: String): Boolean = dao.countByExactNameActive(name) > 0 // 完全重复检查（系列名）

    /**
     * 新增系列：默认未删除；extraJson 默认 {}
     * 说明：是否做“系列名重复检查”由你上层 UI 决定；这里提供 existsExactName 配合使用即可。
     */
    suspend fun createSeries(name: String): AnimeSeriesEntity {
        val series = AnimeSeriesEntity(
            id = IdGenerator.newId(),
            name = name,
            isDeleted = false,
            deletedAt = null,
            extraJson = "{}",
            createdAt = TimeUtils.nowTime()
        )
        dao.insert(series)
        return series
    }

    /**
     * OTK-18：选择器的独立持久化入口。精确查重与插入在同一 Room 事务。
     * 若快照加载后其它入口已经创建同名系列，返回该活动记录而不重复插入。
     * 保留原 createSeries 的调用契约；备份及其它旧调用者不受影响。
     */
    suspend fun createOrGetActiveSeries(rawName: String): AnimeSeriesEntity = db.withTransaction {
        val name = rawName.trim()
        require(name.isNotEmpty())
        dao.findActiveByExactName(name) ?: createSeries(name)
    }

    // OTK-19：管理页观察活动系列与活动成员数量；空系列也可管理。
    fun observeManagementRows(): Flow<List<SeriesManagementRecord>> =
        dao.observeManagementRows().distinctUntilChanged()

    /** 严格创建：同名返回 null，而不是把既有系列误报为创建成功。 */
    suspend fun createManagedSeries(rawName: String): AnimeSeriesEntity? = db.withTransaction {
        val name = rawName.trim()
        require(name.isNotEmpty())
        if (dao.findActiveByExactName(name) != null) null else createSeries(name)
    }

    suspend fun renameManagedSeries(id: String, expectedName: String, rawName: String): SeriesRenameResult = db.withTransaction {
        val name = rawName.trim()
        require(name.isNotEmpty())
        val current = dao.getActiveById(id) ?: return@withTransaction SeriesRenameResult.Missing
        if (current.name != expectedName) return@withTransaction SeriesRenameResult.Changed
        if (name == current.name.trim()) return@withTransaction SeriesRenameResult.Unchanged
        if (dao.countOtherExactActiveNames(id, name) > 0) return@withTransaction SeriesRenameResult.Duplicate
        check(dao.renameActive(id, current.name, name) == 1)
        SeriesRenameResult.Applied
    }

    private suspend fun readDeletePreview(id: String): SeriesDeletePreview? {
        val series = dao.getActiveById(id) ?: return null
        return SeriesDeletePreview(id, series.name, db.animeDao().activeSeriesMemberIds(id))
    }

    suspend fun previewManagedDelete(id: String): SeriesDeletePreview? = db.withTransaction { readDeletePreview(id) }

    /** 核对确认时的实际成员 ID，而不仅是数量；任何一步失败均回滚。 */
    suspend fun deleteManagedSeries(preview: SeriesDeletePreview, deleteAnime: Boolean,
        now: Long = System.currentTimeMillis()): SeriesDeleteResult = db.withTransaction {
        val current = readDeletePreview(preview.id) ?: return@withTransaction SeriesDeleteResult.Missing
        if (current != preview) return@withTransaction SeriesDeleteResult.Changed(current)
        val animeDao = db.animeDao()
        val deleted = if (deleteAnime) animeDao.deleteActiveSeriesMembers(current.id, now) else 0
        if (deleteAnime) check(deleted == current.activeIds.size)
        animeDao.detachAllSeriesMembers(current.id)
        check(dao.deleteManagedActive(current.id, now) == 1)
        SeriesDeleteResult.Deleted(deleted)
    }

    suspend fun updateSeries(series: AnimeSeriesEntity) = dao.update(series) // 更新整行（改名等）

    suspend fun renameSeries(id: String, newName: String) { // 便捷改名：读取后 copy 更新（上层也可直接 updateSeries）
        val current = dao.getById(id) ?: return
        dao.update(current.copy(name = newName))
    }

    suspend fun softDeleteSeries(id: String, now: Long = System.currentTimeMillis()) = dao.softDelete(id, now) // 软删除系列

    suspend fun restoreSeries(id: String) = dao.restore(id) // 恢复系列

    suspend fun searchSeriesListByName(keyword: String): List<AnimeSeriesEntity>{
        return if (keyword.isBlank()) dao.getAllActiveByCreatedAtDesc() else dao.searchSeriesListByName(keyword)
    }
}
