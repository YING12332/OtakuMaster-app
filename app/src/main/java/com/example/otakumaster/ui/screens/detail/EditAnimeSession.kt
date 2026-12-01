package com.example.otakumaster.ui.screens.detail

import androidx.lifecycle.ViewModel
import com.example.otakumaster.OtakuMasterApp
import com.example.otakumaster.data.repository.EditAnimeRepository
import kotlinx.coroutines.*

/** 与当前编辑路由的 NavBackStackEntry 绑定；旋转及查看同名详情不丢草稿。 */
internal class EditAnimeSession : ViewModel() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var form: EditAnimeController? = null
    fun controller(app: OtakuMasterApp, id: String): EditAnimeController = form ?: EditAnimeController(scope, id,
        loadRecord = { withContext(Dispatchers.IO) { EditAnimeRepository(app.database).load(id) } },
        lookup = { title -> withContext(Dispatchers.IO) { EditAnimeRepository(app.database).findDuplicate(title, id) } },
        persist = { input -> withContext(Dispatchers.IO) { EditAnimeRepository(app.database).save(input) } }
    ).also { form = it }
    override fun onCleared() { scope.cancel(); super.onCleared() }
}
