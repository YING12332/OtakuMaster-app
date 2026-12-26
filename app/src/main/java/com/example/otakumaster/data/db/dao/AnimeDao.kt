package com.example.otakumaster.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.query.LibraryStatistics
import com.example.otakumaster.data.query.HomeSearchRecord
import kotlinx.coroutines.flow.Flow

data class ProfileCounts(val planned: Long, val watching: Long, val completed: Long)

// G-R1：同一份只读 SQL 同时供首次快照和持续观察使用。
// COUNT(CASE...) 在空表也返回 0；计划与在看互斥，保留全库总数供其他业务使用。
private const val HOME_LIBRARY_STATISTICS_SQL = """
    SELECT COUNT(*) AS animeCount,
           COUNT(CASE WHEN currentStatus = 'watching' THEN 1 END) AS watchingCount,
           COUNT(DISTINCT s.id) + COUNT(CASE WHEN s.id IS NULL THEN 1 END) AS seriesCount,
           COUNT(CASE WHEN currentStatus = 'plan' THEN 1 END) AS planCount
    FROM anime a
    LEFT JOIN anime_series s ON a.seriesId = s.id AND s.isDeleted = 0
    WHERE a.isDeleted = 0
"""

// OTK-09 D1：只读投影，同时观察番剧、系列及状态事件。
// OTK-12：增加有效痕迹时间聚合，Room 同时观察第四张表。
// 与原列表一致，仅取当前状态的最新事件；无对应事件则回退创建时间。
// ID 固定排序用于稳定快照比较，不是最终 UI 排序。
private const val HOME_SEARCH_RECORDS_SQL = """
    SELECT a.id AS id, a.title AS title, a.currentStatus AS currentStatus,
           s.id AS seriesId, s.name AS seriesName, a.createdAt AS createdAt,
           IFNULL(e.maxChangedAt, a.createdAt) AS effectiveUpdatedAt,
           a.episode AS episode, a.tags AS tags,
           t.latestTraceAt AS latestTraceAt
    FROM anime a
    LEFT JOIN (
        SELECT animeId, status, MAX(changedAt) AS maxChangedAt
        FROM anime_status_event GROUP BY animeId, status
    ) e ON a.id = e.animeId AND a.currentStatus = e.status
    LEFT JOIN anime_series s ON a.seriesId = s.id AND s.isDeleted = 0
    LEFT JOIN (
        SELECT animeId, MAX(timeAt) AS latestTraceAt
        FROM anime_text_entry WHERE isDeleted = 0 GROUP BY animeId
    ) t ON a.id = t.animeId
    WHERE a.isDeleted = 0
    ORDER BY a.id ASC
"""

@Dao
interface AnimeDao {
    // 单条查询取得一致快照。创建记录单独保留，供没有初始状态事件的旧存档使用。
    @Query("""
        SELECT a.id AS animeId, a.title, a.createdAt AS atMillis, 'add' AS kind,
               a.id AS recordId, a.currentStatus AS body, 0 AS edited FROM anime a WHERE a.isDeleted = 0
        UNION ALL
        SELECT a.id, a.title, e.changedAt, 'status', e.id, e.status, 0
        FROM anime_status_event e JOIN anime a ON a.id = e.animeId WHERE a.isDeleted = 0
        UNION ALL
        SELECT a.id, a.title, t.timeAt, 'trace', t.id, t.content, t.isEdited
        FROM anime_text_entry t JOIN anime a ON a.id = t.animeId
        WHERE a.isDeleted = 0 AND t.isDeleted = 0
        ORDER BY atMillis DESC, recordId
    """)
    fun observeMemories(): Flow<List<MemoryRecord>>


    // ---------- 写入/更新 ----------

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(anime: AnimeEntity) // 新增番剧（UUID 主键，避免误覆盖）

    @Update
    suspend fun update(anime: AnimeEntity) // 更新整行（改简介/标签/系列/状态/软删字段等）

    @Query("UPDATE anime SET isDeleted = 1, deletedAt = :deletedAt WHERE id = :id")
    suspend fun softDelete(id: String, deletedAt: Long) // 软删除：不物理删

    @Query("UPDATE anime SET isDeleted = 0, deletedAt = NULL WHERE id = :id")
    suspend fun restore(id: String) // 恢复：未来回收站用

    @Query("UPDATE anime SET seriesId=NULL WHERE seriesId =:seriesId AND isDeleted=0")
    suspend fun softDelSeriesId(seriesId: String)

    // OTK-19：删除系列时，仅软删除活动成员；此前的删除时间保持不变。
    @Query("UPDATE anime SET isDeleted = 1, deletedAt = :now WHERE seriesId = :seriesId AND isDeleted = 0")
    suspend fun deleteActiveSeriesMembers(seriesId: String, now: Long): Int

    // 解除全部关联，包括此前已经软删除的番剧；恢复时仍为无系列。
    @Query("UPDATE anime SET seriesId = NULL WHERE seriesId = :seriesId")
    suspend fun detachAllSeriesMembers(seriesId: String): Int

    @Query("SELECT id FROM anime WHERE seriesId = :seriesId AND isDeleted = 0 ORDER BY id ASC")
    suspend fun activeSeriesMemberIds(seriesId: String): List<String>

    // OTK-16：资料编辑只写实际变化的字段，禁止覆盖进度、状态与扩展数据。
    @Query("UPDATE anime SET title = :title WHERE id = :id AND isDeleted = 0")
    suspend fun editTitle(id: String, title: String): Int

    // 观看进度仅更新 episode，避免旧实体覆盖其他字段。
    @Query("UPDATE anime SET episode = :episode WHERE id = :id AND isDeleted = 0")
    suspend fun updateEpisode(id: String, episode: Int): Int

    @Query("UPDATE anime SET description = :description WHERE id = :id AND isDeleted = 0")
    suspend fun editDescription(id: String, description: String): Int

    @Query("UPDATE anime SET seriesId = :seriesId WHERE id = :id AND isDeleted = 0")
    suspend fun editSeries(id: String, seriesId: String?): Int

    // 使用现有 Converters 序列化标签，沿用数据库原有 JSON 格式。
    @Query("UPDATE anime SET tags = :tagsJson WHERE id = :id AND isDeleted = 0")
    suspend fun editTags(id: String, tagsJson: String): Int

    @Query("UPDATE anime SET isDeleted = 1, deletedAt = :now WHERE id = :id AND isDeleted = 0")
    suspend fun deleteActive(id: String, now: Long): Int

    // ---------- 单条查询 ----------

    @Query("SELECT * FROM anime WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AnimeEntity? // 不过滤删除（回收站/调试可能用）

    @Query("SELECT * FROM anime WHERE id = :id AND isDeleted = 0 LIMIT 1")
    suspend fun getActiveById(id: String): AnimeEntity? // 正常详情用（未删除）

    // ---------- V1 完全重复检查（精确 title） ----------

    @Query("SELECT COUNT(1) FROM anime WHERE isDeleted = 0 AND title = :title")
    suspend fun countByExactTitleActive(title: String): Int // 统计未删除且 title 完全相同数量

    // ---------- 动态列表查询（B方案核心） ----------
    // 由 Repository 拼接 SQL（过滤：isDeleted、可选 status、可选 keyword；排序：createdAt/title + ASC/DESC）
    // 注意：Room 不支持 ORDER BY 列名/方向使用参数绑定，所以必须 RawQuery + 白名单拼 SQL
    @RawQuery(observedEntities = [AnimeEntity::class])
    suspend fun rawQueryList(query: SupportSQLiteQuery): List<AnimeEntity>

    //查询所有在看的番剧信息
    @Query("SELECT * FROM anime WHERE currentStatus='watching' AND isDeleted=0 ")
    suspend fun getWatchingAnime():List<AnimeEntity>

    // 观察数据库中的实际进度；无需每次点击后再开启一个可能乱序返回的查询。
    @Query("SELECT * FROM anime WHERE currentStatus='watching' AND isDeleted=0 ")
    fun observeWatchingAnime(): Flow<List<AnimeEntity>>

    @Query("""SELECT COUNT(CASE WHEN currentStatus='plan' THEN 1 END) AS planned,
        COUNT(CASE WHEN currentStatus='watching' THEN 1 END) AS watching,
        COUNT(CASE WHEN currentStatus='completed' THEN 1 END) AS completed
        FROM anime WHERE isDeleted=0""")
    fun observeProfileCounts(): Flow<ProfileCounts>

    @Query("SELECT COUNT(*) FROM anime WHERE isDeleted=0")
    suspend fun getAnimeCount(): Long
    // OTK-17：只读取活动番剧的标签 JSON；每行代表一部番剧，不读取其它字段。
    @Query("SELECT tags FROM anime WHERE isDeleted = 0")
    suspend fun getActiveTagJsonRows(): List<String>

    // ---------- 首页全库统计（OTK-07 D5-A） ----------
    // 单条 SQL 同时读取三个计数，避免分次查询得到不同时间点的结果。
    // G-R1：在原有三个计数之外加入 planCount，共四个投影字段。
    // Room 观察 anime 和 anime_series 两张表；不加载实体列表，不依赖搜索条件。
    @Query(HOME_LIBRARY_STATISTICS_SQL)
    fun observeLibraryStatistics(): Flow<LibraryStatistics>

    // G-R1：先读取真实快照，即使观察订阅尚未发出首个值也能显示数据。
    @Query(HOME_LIBRARY_STATISTICS_SQL)
    suspend fun getLibraryStatistics(): LibraryStatistics
    // ---------- OTK-09 D1：本地搜索快照（不读取简介、标签或扩展 JSON） ----------
    // OTK-10：上述 D1 注释为历史说明；现读取已有 episode/tags，仍不读取简介及扩展 JSON。
    @Query(HOME_SEARCH_RECORDS_SQL)
    fun observeHomeSearchRecords(): Flow<List<HomeSearchRecord>>

    @Query(HOME_SEARCH_RECORDS_SQL)
    suspend fun getHomeSearchRecords(): List<HomeSearchRecord>
}

data class MemoryRecord(val animeId: String, val title: String, val atMillis: Long,
    val kind: String, val recordId: String, val body: String, val edited: Int = 0)
