package com.example.otakumaster.data.repository

import com.example.otakumaster.data.db.Converters
import com.example.otakumaster.data.db.OtakuDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** OTK-17：只读活动番剧标签快照，沿用原 JSON 格式；损坏数据不伪装为空库。 */
internal class AnimeTagRepository(private val db: OtakuDatabase) {
    suspend fun loadRows(): List<List<String>> = withContext(Dispatchers.IO) {
        val rows = db.animeDao().getActiveTagJsonRows()
        val converters = Converters()
        rows.map { json ->
            ensureActive()
            converters.fromString(json)
        }
    }
}
