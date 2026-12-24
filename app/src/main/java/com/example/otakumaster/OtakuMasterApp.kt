package com.example.otakumaster

import android.app.Application
import android.widget.Toast
import androidx.room.withTransaction
import com.example.otakumaster.data.db.OtakuDatabase
import com.example.otakumaster.data.repository.AnimeRepository
import com.example.otakumaster.data.repository.AnimeSeriesRepository
import com.example.otakumaster.data.repository.AnimeStatusEventRepository
import com.example.otakumaster.data.repository.AnimeTextEntryRepository
import com.example.otakumaster.data.repository.AppVersionRepository
import com.example.otakumaster.data.repository.PersonalizationRepository
import com.example.otakumaster.ui.screens.middle.EpisodeActionQueue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class OtakuMasterApp :Application(){
    val database: OtakuDatabase
        get() = OtakuDatabase.get(this)

    val appVersionRepository: AppVersionRepository
        get() = AppVersionRepository(database.appVersionDao())

    val personalizationRepository: PersonalizationRepository
        get() = PersonalizationRepository(database.personalizationSettingDao())

    val animeRepository: AnimeRepository
        get() = AnimeRepository(database)

    val animeSeriesRepository: AnimeSeriesRepository
        get() = AnimeSeriesRepository(database)

    val animeStatusEventRepository: AnimeStatusEventRepository
        get() = AnimeStatusEventRepository(database)

    val animeTextEntryRepository: AnimeTextEntryRepository
        get() = AnimeTextEntryRepository(database)

    // 应用级队列只在首次打开计划页时创建，任务不随某张卡片或页面销毁而取消。
    internal val episodeActions: EpisodeActionQueue by lazy {
        EpisodeActionQueue(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
            adjust = { id, delta -> animeRepository.adjustEpisode(id, delta) },
            complete = { id ->
                // 与此前排队的集数操作串行，事务内读取状态，不用旧实体覆盖最新集数。
                val db = database
                db.withTransaction { AnimeRepository(db).changeStatus(id, "completed") }
            },
            onMessage = { Toast.makeText(this, it, Toast.LENGTH_SHORT).show() }
        )
    }

    override fun onCreate() {
        super.onCreate()
        // 现在什么都不用做
        // 以后可以在这里初始化日志、Repository、全局配置等
    }
}
