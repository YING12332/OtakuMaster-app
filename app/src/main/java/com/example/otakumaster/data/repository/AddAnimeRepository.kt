package com.example.otakumaster.data.repository

import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import com.example.otakumaster.data.db.OtakuDatabase
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.db.entities.AnimeSeriesEntity

/** OTK-15 独立业务入口；不改变原 createAnime 只写主表的契约。 */
internal class AddAnimeRepository(private val db: OtakuDatabase) {
    private val animeDao = db.animeDao()
    private val seriesRepo = AnimeSeriesRepository(db)
    private val statusRepo = AnimeStatusEventRepository(db)

    // 使用已有 RawQuery API，精确匹配且绑定参数；不影响首页 DAO 投影或 schema。
    suspend fun findDuplicate(title: String): String? = animeDao.rawQueryList(
        SimpleSQLiteQuery("SELECT * FROM anime WHERE isDeleted = 0 AND title = ? ORDER BY id ASC LIMIT 1",
            arrayOf<Any>(title.trim()))
    ).firstOrNull()?.id

    suspend fun save(input: NewAnimeInput): AddAnimeResult = db.withTransaction {
        val title = input.title.trim()
        require(title.isNotEmpty())
        require(input.status in setOf("plan", "watching", "completed", "dropped"))
        findDuplicate(title)?.let { return@withTransaction AddAnimeResult.Duplicate(it) }
        if (input.seriesId != null && seriesRepo.getActiveById(input.seriesId) == null) {
            return@withTransaction AddAnimeResult.InvalidSeries
        }
        // 1) 插入番剧（拿到 id）；保留原实体默认 episode=0，不增加集数输入。
        val anime = AnimeEntity(id = input.id, title = title, description = input.description.trim(),
            currentStatus = input.status, tags = input.tags.toList(), seriesId = input.seriesId,
            createdAt = input.createdAt, isDeleted = false, deletedAt = null, extraJson = "{}")
        animeDao.insert(anime)
        // 2) 插入状态事件：使用用户所选状态，时间=createdAt；失败则主表一起回滚。
        statusRepo.addEvent(animeId = anime.id, status = input.status, changedAt = input.createdAt)
        AddAnimeResult.Saved
    }

    suspend fun searchSeries(query: String): List<AnimeSeriesEntity> =
        seriesRepo.searchSeriesListByName(query.trim())

    suspend fun activeSeries(id: String): AnimeSeriesEntity? = seriesRepo.getActiveById(id)

    // 保留旧选择器独立持久化行为，创建与同名检查使用同一事务。
    suspend fun createSeries(name: String): AnimeSeriesEntity? = db.withTransaction {
        val title = name.trim()
        require(title.isNotEmpty())
        if (seriesRepo.existsExactName(title)) {
            seriesRepo.searchSeriesListByName(title).firstOrNull { it.name == title }
        } else seriesRepo.createSeries(title)
    }
}
