package com.example.otakumaster.data.query

/**
 * 全库统计只读投影，不是 Room 实体，不新增数据库表。
 * animeCount：全部未软删除番剧（含弃番）。
 * watchingCount：当前状态为 watching 的未软删除番剧。
 * seriesCount：至少包含一部有效番剧的系列数，加上未关联有效系列的番剧数。
 * planCount：当前状态为 plan 的未软删除番剧（想看），与在看互斥。
 * SQL COUNT 使用 Long，不将查询失败替换为 0。
 */
data class LibraryStatistics(
    val animeCount: Long,
    val watchingCount: Long,
    val seriesCount: Long,
    val planCount: Long = 0L
) {
    init {
        require(animeCount >= 0)
        require(watchingCount >= 0 && watchingCount <= animeCount)
        require(seriesCount >= 0)
        // 使用减法检查互斥集合大小，避免 Long 加法溢出。
        require(planCount >= 0 && planCount <= animeCount - watchingCount)
    }
}
