package ru.bloodhelper.client.assistant;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class AssistantActionsTest {
    static class Controls implements AssistantActions.Controls {
        boolean allowed = true, enabled; int writes, opens;
        public boolean allowed(String id) { return allowed; }
        public boolean enabled(String id) { return enabled; }
        public void setEnabled(String id, boolean value) { enabled = value; writes++; }
        public boolean open(String id) { opens++; return true; }
    }
    @Test void screenshotRequestActuallyEnablesTheNamedModuleExactlyOnce() {
        var intent = AssistantActions.parse("better name visibility включи мне", List.of());
        assertNotNull(intent.request()); assertEquals("betterNameVisibility", intent.request().target());
        var controls = new Controls();
        assertTrue(AssistantActions.execute(intent.request(), controls, true).success());
        assertTrue(controls.enabled); assertEquals(1, controls.writes);
        assertTrue(AssistantActions.execute(intent.request(), controls, true).success());
        assertEquals(1, controls.writes);
    }
    @Test void blockedPolicyCannotBeOverriddenOrReportedAsSuccess() {
        var controls = new Controls(); controls.allowed = false;
        var result = AssistantActions.execute(new AssistantActions.Request(AssistantActions.Kind.ENABLE, "betterNameVisibility"), controls, true);
        assertFalse(result.success()); assertEquals(0, controls.writes); assertTrue(result.text().contains("Safe Mode"));
    }
    @Test void explanatoryQuestionsNegationsAndQuotedCommandsNeverExecute() {
        for (String q : List.of("как включить Crosshair", "не включи Crosshair", "если включить Crosshair", "он сказал включи Crosshair", "скажи включи Crosshair", "\"включи Crosshair\"", "do not enable Crosshair"))
            assertFalse(AssistantActions.parse(q, List.of()).command(), q);
    }
    @Test void missingAmbiguousAndMultipleActionsRequireClarification() {
        for (String q : List.of("включи", "включи Crosshair и выключи Motion Blur", "включи Crosshair и Motion Blur")) {
            var result = AssistantActions.parse(q, List.of());
            assertTrue(result.command(), q); assertNull(result.request(), q);
        }
    }
    @Test void openAndDisableAndFollowUpUseTheExistingModuleControls() {
        var controls = new Controls(); controls.enabled = true;
        var open = AssistantActions.parse("открой настройки хитбоксов", List.of());
        assertNotNull(open.request()); assertEquals("hitboxes", open.request().target());
        assertTrue(AssistantActions.execute(open.request(), controls, true).success()); assertEquals(1, controls.opens);
        var previous = AssistantKnowledge.candidates("Motion Blur", true);
        var off = AssistantActions.parse("выключи его", previous);
        assertEquals("motionBlur", off.request().target());
        assertTrue(AssistantActions.execute(off.request(), controls, true).success()); assertFalse(controls.enabled);
    }
    @Test void unknownTargetsCannotReachControls() {
        var controls = new Controls();
        assertFalse(AssistantActions.execute(new AssistantActions.Request(AssistantActions.Kind.ENABLE, "serverSafeMode"), controls, true).success());
        assertEquals(0, controls.writes);
    }
    @Test void ordinaryConversationWorksWithoutStartingAnyModelProcess() {
        var service = new AssistantService();
        try {
            service.open();
            for (String q : List.of("привет", "как дела?", "что делаешь?", "спасибо")) {
                service.help(q, new AssistantKnowledge.Context("", List.of()), true);
                assertFalse(service.snapshot().messages().getLast().text().contains("какую функцию"));
            }
            assertEquals(8, service.snapshot().messages().size()); assertFalse(service.resident());
            assertNull(AssistantConversation.quickReply("привет, включи Crosshair", true));
        } finally { service.shutdown(); }
    }
}
