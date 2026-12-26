package com.example.otakumaster.ui.screens.home.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.example.otakumaster.data.query.HomeSearchRecord
import kotlinx.coroutines.flow.Flow

/** G：在 effect 内创建控制器，避免未提交的 Composition 启动 Room 订阅。 */
@Composable
fun rememberHomeSearchController(
    observeRecords: () -> Flow<List<HomeSearchRecord>>,
    index: HomeSearchIndex,
    request: HomeSearchRequest,
    prepareRecords: suspend (List<HomeSearchRecord>, HomeSearchSnapshot?) -> HomeSearchSnapshot = index::prepare,
    initialPreview: HomeSearchResult? = null,
    search: suspend (HomeSearchSnapshot, HomeSearchRequest) -> HomeSearchResult = HomeSearchEngine::search
): HomeSearchController? {
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(request)
    var controller by remember(observeRecords, index, scope, prepareRecords) { mutableStateOf<HomeSearchController?>(null) }
    DisposableEffect(observeRecords, index, scope, prepareRecords) {
        val created = HomeSearchController(scope, observeRecords, prepareRecords, latest,
            initialPreview = initialPreview, search = search)
        controller = created
        onDispose { created.close() }
    }
    LaunchedEffect(controller, request) { controller?.updateRequest(request) }
    return controller
}

@Composable
fun homeSearchPresentation(controller: HomeSearchController?, request: HomeSearchRequest,
    initialPreview: HomeSearchResult? = null): HomeSearchPresentation {
    val state = if (controller != null) controller.state.collectAsState().value
        else HomeSearchUiState.Pending(request, initialPreview, HomeSearchStage.Data, initialPreview == null)
    return remember(state, request) { HomeSearchPresentation.from(state, request) }
}
