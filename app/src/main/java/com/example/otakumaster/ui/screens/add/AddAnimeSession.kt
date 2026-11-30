package com.example.otakumaster.ui.screens.add

import androidx.lifecycle.ViewModel
import com.example.otakumaster.OtakuMasterApp
import com.example.otakumaster.core.IdGenerator
import com.example.otakumaster.data.repository.AddAnimeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.withContext

/** 添加页返回栈级草稿，不将任意长度的简介/标题写入 Bundle 或数据库。 */
internal class AddAnimeSession : ViewModel() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var form: AddAnimeFormController? = null

    fun controller(app: OtakuMasterApp): AddAnimeFormController = form ?: AddAnimeFormController(
        scope, IdGenerator.newId(),
        lookup = { title -> withContext(Dispatchers.IO) { AddAnimeRepository(app.database).findDuplicate(title) } },
        persist = { input -> withContext(Dispatchers.IO) { AddAnimeRepository(app.database).save(input) } }
    ).also { form = it }

    override fun onCleared() {
        scope.cancel()
        super.onCleared()
    }
}
