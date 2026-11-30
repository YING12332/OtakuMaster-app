package com.example.otakumaster.ui.screens.add

import com.example.otakumaster.data.repository.AddAnimeResult
import com.example.otakumaster.data.repository.NewAnimeInput
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Test

class AddAnimeFormControllerTest {
    private suspend fun AddAnimeFormController.awaitCheck(check: TitleCheck) =
        withTimeout(3000) { state.first { it.check == check } }

    @Test fun previewOnlyChangesOnCommit() = runBlocking<Unit> {
        val c = AddAnimeFormController(this, "id", { null }, { AddAnimeResult.Saved })
        c.setTitle("  AIR "); c.awaitCheck(TitleCheck.Available)
        check(c.state.value.draft.previewTitle == "")
        c.commitPreview(); check(c.state.value.draft.previewTitle == "AIR")
        c.setTitle("长标题"); c.awaitCheck(TitleCheck.Available)
        check(c.state.value.draft.previewTitle == "AIR")
        c.setTitle(""); c.commitPreview(); check(c.state.value.draft.previewTitle == "")
        check(!c.state.value.canSave)
    }
    @Test fun obsoleteUncooperativeLookupCannotOverwrite() = runBlocking<Unit> {
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val c = AddAnimeFormController(this, "id", {
            if (it == "old") { withContext(NonCancellable) { started.complete(Unit); finish.await() }; "oldId" } else null
        }, { AddAnimeResult.Saved })
        c.setTitle("old"); started.await(); c.setTitle("new"); c.awaitCheck(TitleCheck.Available)
        finish.complete(Unit); yield(); check(c.state.value.check == TitleCheck.Available)
    }
    @Test fun trimEquivalentDoesNotQueryAgain() = runBlocking<Unit> {
        var queries = 0
        val c = AddAnimeFormController(this, "id", { queries++; "existing" }, { AddAnimeResult.Saved })
        c.setTitle("AIR"); c.awaitCheck(TitleCheck.Duplicate)
        c.setTitle(" AIR "); yield(); check(queries == 1 && c.state.value.duplicateId == "existing")
        check(!c.state.value.canSave)
    }
    @Test fun failureRetryAndResume() = runBlocking<Unit> {
        var fail = true; var existing: String? = null
        val c = AddAnimeFormController(this, "id", { if (fail) error("fail") else existing }, { AddAnimeResult.Saved })
        c.setTitle("AIR"); c.awaitCheck(TitleCheck.Failed); check(!c.state.value.canSave)
        fail = false; c.refreshCheck(); c.awaitCheck(TitleCheck.Available)
        existing = "a"; c.refreshCheck(); c.awaitCheck(TitleCheck.Duplicate)
    }
    @Test fun submitOnceWithImmutableDraftAndStableId() = runBlocking<Unit> {
        var calls = 0; var input: NewAnimeInput? = null
        val gate = CompletableDeferred<Unit>()
        val c = AddAnimeFormController(this, "stable-id", { null }, { calls++; input = it; gate.await(); AddAnimeResult.Saved }, { 123L })
        c.setTitle("  AIR  "); c.awaitCheck(TitleCheck.Available)
        c.update { it.copy(description = " intro ", status = "completed", seriesId = "s", tags = listOf("音乐"), expanded = true) }
        c.update { it.copy(expanded = false) }; c.save(); c.save(); c.setTitle("other")
        yield(); check(calls == 1); check(input == NewAnimeInput("stable-id", "AIR", "intro", "completed", listOf("音乐"), "s", 123))
        gate.complete(Unit); withTimeout(3000) { c.state.first { it.saved } }
        check(c.state.value.draft.title == "  AIR  ")
    }
    @Test fun finalDuplicateRetainsDraft() = runBlocking<Unit> {
        val c = AddAnimeFormController(this, "id", { null }, { AddAnimeResult.Duplicate("new") })
        c.setTitle("AIR"); c.awaitCheck(TitleCheck.Available)
        c.update { it.copy(description = "intro", tags = listOf("音乐")) }; c.save()
        c.awaitCheck(TitleCheck.Duplicate)
        check(c.state.value.duplicateId == "new" && c.state.value.draft.description == "intro" && !c.state.value.canSave)
    }
    @Test fun failureAndInvalidSeriesRetainDraft() = runBlocking<Unit> {
        var attempt = 0
        val c = AddAnimeFormController(this, "id", { null }, { if (++attempt == 1) error("write failed") else AddAnimeResult.InvalidSeries })
        c.setTitle("AIR"); c.awaitCheck(TitleCheck.Available)
        c.update { it.copy(seriesId = "s", seriesName = "系列", createdAt = 20) }; c.save()
        withTimeout(3000) { c.state.first { it.error != null } }; check(c.state.value.canSave)
        c.save(); withTimeout(3000) { c.state.first { it.error != null && it.draft.expanded } }
        check(c.state.value.draft.seriesId == "s" && c.state.value.draft.createdAt == 20L)
    }
    @Test fun tagDraftRulesAndLayoutThresholds() {
        check(toggleAddAnimeTag(listOf("青春"), "青春").isEmpty())
        check(addCustomAnimeTag(listOf("青春"), " 青春 ") == listOf("青春"))
        check(addCustomAnimeTag(emptyList(), "  ").isEmpty())
        check(addCustomAnimeTag(emptyList(), " 奇幻 ") == listOf("奇幻"))
        check(!addAnimeTwoColumns(390f, 1f) && addAnimeTwoColumns(600f, 1f))
        check(!addAnimeTwoColumns(640f, 2f) && addAnimeTwoColumns(1280f, 2f))
        check(!AddAnimeDraft("id", expanded = true).dirty)
        check(AddAnimeDraft("id", status = "watching").dirty)
    }
}
