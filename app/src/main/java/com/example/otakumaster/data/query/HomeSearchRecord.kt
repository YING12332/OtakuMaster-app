package com.example.otakumaster.data.query

/**
 * OTK-09 D1：只读搜索投影，不是 Entity，不进入备份或数据库 Schema。
 * seriesId 保留原关联；seriesName 为 null 表示无关联或系列不存在/已软删除。
 * OTK-11：上述是 D1 原始口径；首页 SQL 现仅投影有效系列 ID，失效关联 ID/名称均为 null。
 * effectiveUpdatedAt 与旧列表的时间排序口径相同。
 * 仅供检索和首页展示，不得作为完整 AnimeEntity 写回数据库。
 */
data class HomeSearchRecord(
    val id: String,
    val title: String,
    val currentStatus: String,
    val seriesId: String?,
    val seriesName: String?,
    val createdAt: Long,
    val effectiveUpdatedAt: Long,
    // OTK-10：仅增加卡片展示字段；0 与现有 AnimeEntity 默认值一致。
    val episode: Int? = 0,
    val tags: List<String> = emptyList(),
    // OTK-12：仅查询有效痕迹的聚合时间，不读取文本内容。
    val latestTraceAt: Long? = null
)
