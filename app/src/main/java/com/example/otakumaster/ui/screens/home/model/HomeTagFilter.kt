package com.example.otakumaster.ui.screens.home.model

/** OTK-12：精确标签匹配；不以子串、大小写或拼音替代标签身份。 */
enum class HomeTagMatchMode(val label: String) { All("全部匹配"), Any("任一匹配") }

data class HomeTagFilter private constructor(val tags: Set<String>, val mode: HomeTagMatchMode) {
    val active: Boolean get() = tags.isNotEmpty()
    fun matches(recordTags: List<String>): Boolean = tags.isEmpty() || when (mode) {
        HomeTagMatchMode.All -> tags.all { it in recordTags }
        HomeTagMatchMode.Any -> tags.any { it in recordTags }
    }
    fun toggle(tag: String): HomeTagFilter = of(if (tag in tags) tags - tag else tags + tag, mode)
    fun remove(tag: String): HomeTagFilter = of(tags - tag, mode)
    fun withMode(mode: HomeTagMatchMode): HomeTagFilter = of(tags, mode)
    // 没有标签时匹配方式不影响查询身份，但仍保存用户偏好。
    fun effective(): HomeTagFilter = if (active) this else of()
    companion object {
        fun of(tags: Iterable<String> = emptyList(), mode: HomeTagMatchMode = HomeTagMatchMode.All): HomeTagFilter =
            HomeTagFilter(tags.filter { it.isNotBlank() }.toSortedSet().toSet(), mode)
        fun restore(tags: Any?, mode: Any?): HomeTagFilter = of(
            (tags as? Collection<*>)?.filterIsInstance<String>().orEmpty(),
            HomeTagMatchMode.entries.firstOrNull { it.name == mode } ?: HomeTagMatchMode.All)
    }
}

data class HomeSortFilterSettings(val sort: HomeLibrarySort = HomeLibrarySort.Recent, val filter: HomeTagFilter = HomeTagFilter.of())

data class HomeTagOption(val label: String, val count: Int)

/** 每部作品每个标签最多计一次；调用方只传有效作品。 */
fun homeTagOptions(tags: Iterable<List<String>>, check: () -> Unit = {}): List<HomeTagOption> {
    val counts = HashMap<String, Int>()
    for (row in tags) {
        check()
        for (tag in row.distinct()) if (tag.isNotBlank()) counts[tag] = (counts[tag] ?: 0) + 1
    }
    return counts.map { HomeTagOption(it.key, it.value) }
        .sortedWith(compareByDescending<HomeTagOption> { it.count }.thenBy { it.label })
}
