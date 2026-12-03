package ru.bloodhelper.client.modules;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChatDraftStateTest {
    @Test void restoresUnsentTextAndSelectionButNeverReplacesExplicitInitialInput() {
        var state = new ChatDraftState(); Object session = new Object(), settings = new Object();
        state.update(session, settings, true);
        state.closed(session, "unfinished message", 5, 10, false, false);
        assertEquals(new ChatDraftState.Draft("unfinished message", 5, 10), state.restore(""));
        assertNull(state.restore("/"));
        assertNull(state.restore("/msg Friend "));
        assertNull(state.restore("explicit message"));
    }
    @Test void sendingClearsDraftAndClosingACommandPreservesTheOrdinaryDraft() {
        var state = new ChatDraftState(); Object session = new Object(); state.update(session, this, true);
        state.closed(session, "hello", 5, 5, false, false);
        state.closed(session, "/spawn", 6, 6, true, true);
        assertEquals("hello", state.restore("").text());
        state.closed(session, "hello", 5, 5, true, false);
        assertNull(state.restore(""));
    }
    @Test void emptyInputClearsDraftButCommandsAreNotStored() {
        var state = new ChatDraftState(); Object session = new Object(); state.update(session, this, true);
        state.closed(session, "/login secret", 10, 10, false, false);
        assertNull(state.restore(""));
        state.closed(session, "hello", 5, 5, false, false);
        state.closed(session, "  ", 2, 2, false, false);
        assertNull(state.restore(""));
    }
    @Test void disconnectDisableSettingsChangeAndStaleScreenCannotLeakDraft() {
        var state = new ChatDraftState(); Object session = new Object(), settings = new Object();
        state.update(session, settings, true); state.closed(session, "private", 7, 7, false, false);
        state.update(session, settings, false); assertNull(state.restore(""));
        state.update(session, settings, true); assertNull(state.restore(""));
        state.closed(session, "private", 7, 7, false, false);
        Object next = new Object(); state.update(next, settings, true);
        state.closed(session, "stale screen", 5, 5, false, false); assertNull(state.restore(""));
        state.closed(next, "hello", 2, 3, false, false);
        state.update(next, new Object(), true); assertNull(state.restore(""));
        state.closed(next, "goodbye", 7, 7, false, false);
        state.update(null, settings, true); assertNull(state.restore(""));
    }
    @Test void snapshotsBoundInputAndClampCursorSelection() {
        var draft = new ChatDraftState.Draft("x".repeat(400), 400, -5);
        assertEquals(256, draft.text().length()); assertEquals(256, draft.cursor()); assertEquals(0, draft.anchor());
    }
    @Test void replacingSlashWithNormalTextStillCreatesADraft() {
        var state = new ChatDraftState(); Object session = new Object(); state.update(session, this, true);
        state.closed(session, "now ordinary text", 5, 5, false, true);
        assertEquals("now ordinary text", state.restore("").text());
    }
}
