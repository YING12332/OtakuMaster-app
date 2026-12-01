package com.example.otakumaster.data.repository

import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import com.example.otakumaster.data.db.Converters
import com.example.otakumaster.data.db.OtakuDatabase
import com.example.otakumaster.data.db.entities.AnimeEntity

/** OTK-16：资料编辑与创建、观看状态事件完全分离。 */
internal class EditAnimeRepository(private val db: OtakuDatabase) {
    private val dao = db.animeDao()
    private fun AnimeEntity.fields() = EditAnimeFields(title, description, seriesId, tags.toList())

    suspend fun load(id: String): EditAnimeRecord? = db.withTransaction {
        val anime = dao.getActiveById(id) ?: return@withTransaction null
        val name = anime.seriesId?.let { db.animeSeriesDao().getActiveById(it)?.name ?: "系列已失效" }.orEmpty()
        EditAnimeRecord(id, anime.fields(), name)
    }

    suspend fun findDuplicate(title: String, excludeId: String): String? = dao.rawQueryList(
        SimpleSQLiteQuery("SELECT * FROM anime WHERE isDeleted = 0 AND title = ? AND id != ? ORDER BY id ASC LIMIT 1",
            arrayOf<Any>(title.trim(), excludeId))
    ).firstOrNull()?.id

    suspend fun save(input: EditAnimeInput): EditAnimeResult = db.withTransaction {
        val current = dao.getActiveById(input.id) ?: return@withTransaction EditAnimeResult.Missing
        if (!input.changed) return@withTransaction EditAnimeResult.Saved
        require(input.draft.title.isNotBlank())
        val conflicts = input.conflicts(current.fields())
        if (conflicts.isNotEmpty()) return@withTransaction EditAnimeResult.Conflict(conflicts)
        // 按最终生效标题查重，而非使用并发期间已过时且未编辑的标题。
        val finalTitle = if (input.titleChanged) input.draft.title.trim() else current.title
        findDuplicate(finalTitle, input.id)?.let {
            return@withTransaction if (!input.titleChanged && current.title != input.original.title)
                EditAnimeResult.Conflict(listOf("番剧名称")) else EditAnimeResult.Duplicate(it)
        }
        // 仅校验新选择的系列；不因旧失效关联阻止其他资料编辑。
        val newSeries = input.draft.seriesId
        if (input.seriesChanged && newSeries != null && db.animeSeriesDao().getActiveById(newSeries) == null)
            return@withTransaction EditAnimeResult.InvalidSeries
        // 每条 SQL 仅更新一个资料字段；任何一步失败，整个事务回滚。
        if (input.titleChanged && current.title != finalTitle) check(dao.editTitle(input.id, finalTitle) == 1)
        if (input.descriptionChanged && current.description != input.draft.description.trim())
            check(dao.editDescription(input.id, input.draft.description.trim()) == 1)
        if (input.seriesChanged && current.seriesId != newSeries) check(dao.editSeries(input.id, newSeries) == 1)
        if (input.tagsChanged && current.tags != input.draft.tags)
            check(dao.editTags(input.id, Converters().toString(input.draft.tags)) == 1)
        EditAnimeResult.Saved
    }

    /** 仍为软删除；不删除痕迹、状态事件或系列。已删除时不覆盖原删除时间。 */
    suspend fun delete(id: String, now: Long = System.currentTimeMillis()): Boolean = dao.deleteActive(id, now) == 1
}
