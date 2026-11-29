package com.example.otakumaster.data.repository

import com.example.otakumaster.data.db.OtakuDatabase
import com.example.otakumaster.data.query.HomeSearchRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * 首页搜索只读入口。数据库变化时才由 Room 重新读取投影。
 * 关键词不进入此接口；不改变原 AnimeRepository 的查询、分页及写入行为。
 * 修改简介/集数等未投影字段时，Room 可能重新执行 SQL，但相同快照不会重复发布。
 * 后续控制器只建立一个观察订阅；失败传播给调用方，不能伪造空库。
 */
class HomeSearchRepository(db: OtakuDatabase) {
    private val dao = db.animeDao()

    fun observeRecords(): Flow<List<HomeSearchRecord>> =
        dao.observeHomeSearchRecords().distinctUntilChanged()

    suspend fun getRecords(): List<HomeSearchRecord> = dao.getHomeSearchRecords()
}
