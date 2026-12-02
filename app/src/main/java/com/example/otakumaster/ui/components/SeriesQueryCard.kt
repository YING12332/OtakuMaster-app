package com.example.otakumaster.ui.components

import androidx.compose.runtime.Composable
import com.example.otakumaster.data.db.entities.AnimeSeriesEntity
import com.example.otakumaster.data.repository.AnimeSeriesRepository

/** OTK-18：保留旧签名及可返回无系列的契约，所有选择和创建交互使用公共实现。 */
@Composable
fun SeriesQueryCard(
    visible: Boolean,
    repo: AnimeSeriesRepository,
    nowSeriesId: String?,
    onDismiss: () -> Unit,
    onConfirm: (AnimeSeriesEntity?) -> Unit
) {
    if (!visible) return
    SeriesSelectorDialog(initialId = nowSeriesId, initialName = "",
        loadSeries = { repo.listCreatedAtDesc() },
        createSeries = { repo.createOrGetActiveSeries(it) },
        activeSeries = { repo.getActiveById(it) },
        onDismiss = onDismiss, onConfirm = onConfirm, allowNone = true)
}
