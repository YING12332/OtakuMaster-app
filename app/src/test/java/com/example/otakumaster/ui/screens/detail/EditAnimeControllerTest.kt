package com.example.otakumaster.ui.screens.detail

import com.example.otakumaster.data.repository.*
import com.example.otakumaster.ui.screens.add.TitleCheck
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class EditAnimeControllerTest {
    private val original = EditAnimeFields("AIR", "简介", "series", listOf("音乐", "青春"))
    private class Fixture(scope: CoroutineScope, original: EditAnimeFields) {
        var record: EditAnimeRecord? = EditAnimeRecord("id", original, "原系列")
        var result: EditAnimeResult = EditAnimeResult.Saved
        var lookupFn: suspend (String) -> String? = { if (it == "重复") "other" else null }
        var saveGate: CompletableDeferred<Unit>? = null
        var failSave = false
        val submissions = mutableListOf<EditAnimeInput>()
        val controller = EditAnimeController(scope, "id", { record }, { lookupFn(it) }, {
            submissions.add(it); saveGate?.await(); if (failSave) error("IO"); result
        })
        val ui get() = controller.state.value
    }
    private suspend fun settle() { repeat(8) { yield() } }
    @Test fun unchangedAndRestoredDraftCannotSave() = runBlocking<Unit> {
        val f = Fixture(this, original); settle()
        assertEquals(TitleCheck.Available, f.ui.form.check)
        assertEquals("AIR", f.ui.form.draft.previewTitle)
        assertFalse(f.ui.dirty); assertFalse(f.ui.canSave); f.controller.save(); assertTrue(f.submissions.isEmpty())
        f.controller.update { it.copy(description = "新简介") }; assertTrue(f.ui.canSave)
        f.controller.update { it.copy(description = original.description) }; assertFalse(f.ui.canSave)
        f.controller.setTitle(" AIR "); assertFalse(f.ui.dirty)
    }
    @Test fun previewAndDisplayStateDoNotCountAsChanges() = runBlocking<Unit> {
        val f = Fixture(this, original); settle()
        f.controller.update { it.copy(seriesName = "系列已改名", expanded = false) }
        assertFalse(f.ui.dirty)
        f.controller.setTitle("新名称"); settle(); assertEquals("AIR", f.ui.form.draft.previewTitle)
        f.controller.commitPreview(); assertEquals("新名称", f.ui.form.draft.previewTitle)
        f.controller.setTitle("AIR"); settle(); assertFalse(f.ui.dirty)
    }
    @Test fun duplicateAndFailedChecksBlockSaveAndRetryWorks() = runBlocking<Unit> {
        val f = Fixture(this, original); settle()
        f.controller.setTitle("重复"); settle(); assertEquals(TitleCheck.Duplicate, f.ui.form.check)
        assertEquals("other", f.ui.form.duplicateId); assertFalse(f.ui.canSave)
        f.lookupFn = { error("IO") }; f.controller.setTitle("新名称"); settle()
        assertEquals(TitleCheck.Failed, f.ui.form.check); assertFalse(f.ui.canSave)
        f.lookupFn = { null }; f.controller.refreshCheck(); settle(); assertTrue(f.ui.canSave)
    }
    @Test fun staleLookupCannotReplaceLatestResult() = runBlocking<Unit> {
        val f = Fixture(this, original); settle()
        val gate = CompletableDeferred<Unit>()
        f.lookupFn = { t -> if (t == "旧") withContext(NonCancellable) { gate.await(); "other" } else null }
        f.controller.setTitle("旧"); settle(); f.controller.setTitle("新"); settle()
        assertEquals(TitleCheck.Available, f.ui.form.check)
        gate.complete(Unit); settle(); assertEquals(TitleCheck.Available, f.ui.form.check); assertNull(f.ui.form.duplicateId)
    }
    @Test fun oneSaveUsesSnapshotAndRejectsRepeatedClicks() = runBlocking<Unit> {
        val f = Fixture(this, original); settle()
        f.controller.update { it.copy(seriesId = null, seriesName = "", tags = listOf("音乐")) }
        f.saveGate = CompletableDeferred(); f.controller.save(); f.controller.save(); settle()
        assertTrue(f.ui.form.saving); assertFalse(f.ui.canSave); assertEquals(1, f.submissions.size)
        f.controller.setTitle("不能修改"); assertEquals("AIR", f.ui.form.draft.title)
        assertNull(f.submissions.single().draft.seriesId); assertEquals(listOf("音乐"), f.submissions.single().draft.tags)
        f.saveGate!!.complete(Unit); settle(); assertTrue(f.ui.form.saved)
    }
    @Test fun saveFailureAndTransactionalDuplicateKeepDraft() = runBlocking<Unit> {
        val f = Fixture(this, original); settle()
        f.controller.update { it.copy(description = "新简介") }; f.failSave = true; f.controller.save(); settle()
        assertEquals("新简介", f.ui.form.draft.description); assertTrue(f.ui.canSave)
        f.failSave = false; f.result = EditAnimeResult.Duplicate("other"); f.controller.save(); settle()
        assertFalse(f.ui.canSave); assertEquals("other", f.ui.form.duplicateId); assertTrue(f.ui.dirty)
    }
    @Test fun conflictRequiresExplicitReloadAndInvalidSeriesIsRetryable() = runBlocking<Unit> {
        val f = Fixture(this, original); settle()
        f.controller.update { it.copy(seriesId = "new") }; f.result = EditAnimeResult.InvalidSeries
        f.controller.save(); settle(); assertTrue(f.ui.canSave)
        f.result = EditAnimeResult.Conflict(listOf("所属系列")); f.controller.save(); settle()
        assertTrue(f.ui.conflict); assertFalse(f.ui.canSave); assertEquals("new", f.ui.form.draft.seriesId)
        f.controller.refreshCheck(); settle(); assertTrue(f.ui.conflict)
        f.record = EditAnimeRecord("id", original.copy(seriesId = "external"), "外部系列")
        f.controller.load(); settle(); assertFalse(f.ui.conflict); assertFalse(f.ui.dirty); assertEquals("external", f.ui.form.draft.seriesId)
    }
    @Test fun missingRecordCannotBeSaved() = runBlocking<Unit> {
        val f = Fixture(this, original); settle()
        f.controller.update { it.copy(description = "新简介") }; f.result = EditAnimeResult.Missing
        f.controller.save(); settle(); assertTrue(f.ui.missing); assertFalse(f.ui.canSave); assertTrue(f.ui.dirty)
    }
    @Test fun fieldConflictsIgnoreUntouchedOrAlreadyAppliedFields() {
        val input = EditAnimeInput("id", original, original.copy(title = " 新名 ", tags = listOf("音乐")))
        assertTrue(input.titleChanged); assertFalse(input.descriptionChanged); assertTrue(input.tagsChanged)
        assertTrue(input.conflicts(original.copy(description = "外部简介", title = "新名")).isEmpty())
        assertEquals(listOf("番剧名称", "标签"), input.conflicts(original.copy(title = "其他", tags = listOf("日常"))))
    }
}
