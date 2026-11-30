package com.example.otakumaster.ui.screens.home.model

import androidx.lifecycle.ViewModel
import com.example.otakumaster.data.repository.AnimeRepository
import com.example.otakumaster.data.query.AnimeQueryParams
import com.example.otakumaster.data.query.AnimeScope
import com.example.otakumaster.data.query.AnimeStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.withContext

/** OTK-14：与首页返回栈同寿命；详情暂时隐藏，主动关闭才释放抽取库。 */
internal class HomeRandomSession : ViewModel() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controller: HomeRandomDrawController? = null

    fun controller(repo: AnimeRepository): HomeRandomDrawController = controller ?: HomeRandomDrawController(
        scope = scope,
        loadIds = {
            withContext(Dispatchers.IO) {
                repo.list(AnimeQueryParams(scope = AnimeScope.BY_STATUS, status = AnimeStatus.PLAN))
                    .filter { !it.isDeleted && it.currentStatus == AnimeStatus.PLAN.value }.map { it.id }
            }
        },
        lookup = { id ->
            withContext(Dispatchers.IO) {
                repo.getById(id)?.takeUnless { it.isDeleted }?.let {
                    HomeRandomAnime(it.id, it.title, it.currentStatus, it.episode, it.tags.toList())
                }
            }
        }
    ).also { controller = it }

    override fun onCleared() {
        controller?.close()
        scope.cancel()
        super.onCleared()
    }
}
