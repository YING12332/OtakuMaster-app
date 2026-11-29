package com.example.otakumaster.ui.screens.home.search

import com.example.otakumaster.core.search.SearchDocumentBuilder
import com.example.otakumaster.core.search.SearchMatcher
import com.example.otakumaster.core.search.SearchQuery
import com.example.otakumaster.core.search.SearchRange
import com.example.otakumaster.core.search.pinyin.PinyinProvider
import com.example.otakumaster.data.query.HomeSearchRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class HomeSearchIndexTest {
    private val index = HomeSearchIndex(SearchDocumentBuilder(PinyinProvider { cp ->
        when (cp) {
            '夏'.code -> listOf("xia")
            '日'.code -> listOf("ri")
            '重'.code -> listOf("zhong")
            '现'.code -> listOf("xian")
            else -> emptyList()
        }
    }))
    private fun row(id: String, title: String = "夏日重现") =
        HomeSearchRecord(id, title, "plan", null, null, 1L, 1L)

    @Test fun emptySnapshot() = runBlocking {
        val snapshot = index.prepare(emptyList())
        assertEquals(0, snapshot.recordCount)
        assertEquals(0, snapshot.distinctTitleCount)
    }
    @Test fun duplicateTitlesShareDocumentNotIdentity() = runBlocking {
        val s = index.prepare(listOf(row("1"), row("2")))
        assertEquals(2, s.recordCount)
        assertEquals(1, s.distinctTitleCount)
        assertEquals(listOf("1", "2"), s.entries.map { it.record.id })
        assertTrue(s.entries[0].document === s.entries[1].document)
    }
    @Test fun exactRawTitleRequiredForHighlightMapping() = runBlocking {
        val s = index.prepare(listOf(row("1", "Aﬃ"), row("2", "Affi")))
        assertEquals(2, s.distinctTitleCount)
        assertFalse(s.entries[0].document === s.entries[1].document)
        val q = SearchQuery.compile("fi")
        assertEquals(listOf(SearchRange(1, 2)), SearchMatcher.match(s.entries[0].document, q)?.highlightRanges)
        assertEquals(listOf(SearchRange(2, 4)), SearchMatcher.match(s.entries[1].document, q)?.highlightRanges)
    }
    @Test fun unchangedRecordsReuseSnapshot() = runBlocking {
        val records = listOf(row("1"), row("2", "Fate"))
        val s = index.prepare(records)
        assertTrue(s === index.prepare(records.map { it.copy() }, s))
    }
    @Test fun statusSeriesAndTimeChangesReuseDocuments() = runBlocking {
        val r = row("1")
        val old = index.prepare(listOf(r))
        val changed = r.copy(currentStatus = "watching", seriesId = "s", seriesName = "新系列", effectiveUpdatedAt = 9)
        val s = index.prepare(listOf(changed), old)
        assertEquals(changed, s.entries.single().record)
        assertTrue(old.entries.single().document === s.entries.single().document)
        assertEquals(r, old.entries.single().record)
    }
    @Test fun renameAtSameCountInvalidatesOldTitle() = runBlocking {
        val old = index.prepare(listOf(row("1")))
        val s = index.prepare(listOf(row("1", "Fate/stay night")), old)
        assertEquals(1, s.distinctTitleCount)
        assertNull(SearchMatcher.match(s.entries.single().document, SearchQuery.compile("xrcx")))
        assertNotNull(SearchMatcher.match(s.entries.single().document, SearchQuery.compile("fs")))
        assertFalse(s.documentsByTitle.containsKey("夏日重现"))
    }
    @Test fun deletingOneOfTwoSameTitleKeepsSharedDocument() = runBlocking {
        val old = index.prepare(listOf(row("1"), row("2")))
        val s = index.prepare(listOf(row("2")), old)
        assertEquals(1, s.recordCount)
        assertTrue(old.entries.first().document === s.entries.single().document)
    }
    @Test fun removingLastRecordPrunesTitle() = runBlocking {
        val old = index.prepare(listOf(row("1")))
        val s = index.prepare(emptyList(), old)
        assertTrue(s.documentsByTitle.isEmpty())
        assertEquals(1, old.recordCount)
        val restored = index.prepare(listOf(row("1")), s)
        assertNotNull(SearchMatcher.match(restored.entries.single().document, SearchQuery.compile("xrcx")))
    }
    @Test fun addedRecordReusesExistingDocument() = runBlocking {
        val old = index.prepare(listOf(row("1")))
        val s = index.prepare(listOf(row("1"), row("2"), row("3", "Fate")), old)
        assertEquals(3, s.recordCount)
        assertEquals(2, s.distinctTitleCount)
        assertTrue(old.entries[0].document === s.entries[1].document)
    }
    @Test fun cancelledBuildDoesNotMutatePreviousSnapshot() = runBlocking {
        val old = index.prepare(listOf(row("1")))
        val cancelling = HomeSearchIndex(SearchDocumentBuilder(PinyinProvider { throw CancellationException("test") }))
        try {
            cancelling.prepare(listOf(row("1"), row("2", "魔法")), old)
            fail("Cancellation must propagate")
        } catch (_: CancellationException) { }
        assertEquals(1, old.recordCount)
        assertEquals(setOf("夏日重现"), old.documentsByTitle.keys)
    }
    @Test fun duplicateIdsRejectedRatherThanSilentlyLost() = runBlocking {
        try {
            index.prepare(listOf(row("1"), row("1", "Fate")))
            fail("Duplicate IDs must be rejected")
        } catch (_: IllegalArgumentException) { }
    }
    @Test fun repeatedSearchesDoNotReconvertTitles() = runBlocking {
        var calls = 0
        val i = HomeSearchIndex(SearchDocumentBuilder(PinyinProvider { calls++; listOf("xia") }))
        val s = i.prepare(listOf(row("1", "夏"), row("2", "夏")))
        repeat(20) { SearchMatcher.match(s.entries[0].document, SearchQuery.compile("x")) }
        assertEquals(1, calls)
        assertNull(SearchMatcher.match(s.entries[0].document, SearchQuery.compile("a")))
    }
    @Test fun displayMetadataChangesReuseTitleDocument() = runBlocking {
        val original = row("1")
        val old = index.prepare(listOf(original))
        val changed = original.copy(episode = 12, tags = listOf("奇幻", "悬疑"))
        val current = index.prepare(listOf(changed), old)
        assertFalse(old === current)
        assertTrue(old.entries.single().document === current.entries.single().document)
        assertEquals(original, old.entries.single().record)
        assertEquals(changed, current.entries.single().record)
        val result = HomeSearchEngine.search(current, HomeSearchRequest.fromRaw("xrcx"))
        val item = result.items.single() as HomeSearchItem.Anime
        assertEquals(changed, item.record)
        assertEquals(listOf(SearchRange(0, 4)), item.highlightRanges)
    }
}
