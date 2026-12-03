package ru.bloodhelper.client.policy;

import com.google.gson.Gson;
import java.util.*;
import java.util.stream.Stream;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import ru.bloodhelper.client.config.ClientConfig;
import static org.junit.jupiter.api.Assertions.*;

class ClientControlPolicyTest {
    @BeforeEach @AfterEach void clear() { ClientControlPolicy.restore(null,null,false); }
    static ControlSnapshot state(long revision,boolean disabled,Set<String> global,Set<String> device) {
        return new ControlSnapshot(revision,"1",disabled,global,device,false,false,null,null,null,1000+revision);
    }
    static Stream<String> modules() { return ModulePolicy.MODULES.stream().sorted(); }
    static boolean enabled(ClientConfig cfg,String module) throws Exception { return ModulePolicyTest.setting(cfg,module).getBoolean(); }
    static void enable(ClientConfig cfg,String module,boolean value) throws Exception { ModulePolicyTest.setting(cfg,module).setBoolean(value); }
    static ClientConfig runtime(ClientConfig saved) {
        var runtime=new ClientConfig();
        RuntimeConfig.refresh(runtime,saved,ModulePolicyTest.policy(),false,null,Map.of(),ClientControlPolicy::allows,!ClientControlPolicy.enabled());
        return runtime;
    }
    @ParameterizedTest @MethodSource("modules") void globalAndUidRestrictionsComposeForEveryModuleAndPreserveChoices(String module) throws Exception {
        var saved=new ClientConfig();enable(saved,module,true);String json=new Gson().toJson(saved);
        ClientControlPolicy.accept(state(1,false,Set.of(module),Set.of()));
        assertFalse(enabled(runtime(saved),module),"global: "+module);
        ClientControlPolicy.accept(state(2,false,Set.of(),Set.of(module)));
        assertFalse(enabled(runtime(saved),module),"UID: "+module);
        ClientControlPolicy.accept(state(3,false,Set.of(),Set.of()));
        assertTrue(enabled(runtime(saved),module),"restored: "+module);
        assertEquals(json,new Gson().toJson(saved));
        enable(saved,module,false);
        assertFalse(enabled(runtime(saved),module),"permission must never enable user's disabled toggle");
    }
    @ParameterizedTest @MethodSource("modules") void wholeClientDisableCoversEveryCatalogPathAndReenablesWithoutSaving(String module) throws Exception {
        var saved=new ClientConfig();enable(saved,module,true);String json=new Gson().toJson(saved);
        ClientControlPolicy.accept(state(1,true,Set.of(),Set.of()));assertFalse(ClientControlPolicy.enabled());
        assertFalse(enabled(runtime(saved),module),module);assertEquals(json,new Gson().toJson(saved));
        ClientControlPolicy.accept(state(2,false,Set.of(),Set.of()));assertTrue(enabled(runtime(saved),module));assertEquals(json,new Gson().toJson(saved));
    }
    @Test void wholeClientAlsoDisablesGlassAndChatEditorWithoutMutatingNestedPreferences() {
        var saved=new ClientConfig();saved.reglassEnabled=true;saved.reglassFullGui=true;saved.hudEditor.showChatEditor=true;
        saved.hudEditor.chatEditingEnabled=true;saved.combatTimeline.enabled=true;
        String json=new Gson().toJson(saved);ClientControlPolicy.accept(state(1,true,Set.of(),Set.of()));
        var runtime=runtime(saved);assertFalse(runtime.reglassEnabled);assertFalse(runtime.reglassFullGui);assertEquals("MATTE",runtime.surfaceStyle);
        assertFalse(runtime.hudEditor.showChatEditor);assertFalse(runtime.hudEditor.chatEditingEnabled);assertFalse(runtime.combatTimeline.enabled);
        assertEquals(json,new Gson().toJson(saved));ClientControlPolicy.accept(state(2,false,Set.of(),Set.of()));assertSame(saved.hudEditor,runtime(saved).hudEditor);
    }
    @Test void ownerAllowsCannotOverrideGithubServerOrLocalChoices() throws Exception {
        var saved=new ClientConfig();saved.music.enabled=true;saved.zoom.enabled=true;saved.crosshair.enabled=true;
        ClientControlPolicy.accept(state(3,false,Set.of(),Set.of()));
        var github=new ModulePolicy(1,false,Map.of("music",false),Map.of());
        var ban=new ServerModuleRule(true,List.of(ServerModuleRule.Address.parse("bloodstone.example",true)));
        var view=new ClientConfig();RuntimeConfig.refresh(view,saved,github,false,"bloodstone.example",Map.of("zoom",ban),ClientControlPolicy::allows,false);
        assertFalse(view.music.enabled);assertFalse(view.zoom.enabled);assertTrue(view.crosshair.enabled);
        ClientControlPolicy.accept(state(4,false,Set.of("crosshair"),Set.of()));
        RuntimeConfig.refresh(view,saved,github,false,"bloodstone.example",Map.of("zoom",ban),ClientControlPolicy::allows,false);
        assertFalse(view.crosshair.enabled);assertTrue(saved.music.enabled);assertTrue(saved.zoom.enabled);assertTrue(saved.crosshair.enabled);
    }
    @Test void newerPublicGlobalRestrictionsSurviveOlderDeviceReplyAndOutage() {
        ClientControlPolicy.acceptGlobal(new ControlSnapshot.Global(12,Set.of("music"),1200));
        ClientControlPolicy.accept(state(11,false,Set.of(),Set.of("zoom")));
        assertFalse(ClientControlPolicy.allows("music"));assertFalse(ClientControlPolicy.allows("zoom"));
        assertFalse(ClientControlPolicy.accept(null));assertFalse(ClientControlPolicy.acceptGlobal(null));
        assertFalse(ClientControlPolicy.allows("music"));assertFalse(ClientControlPolicy.allows("zoom"));
        ClientControlPolicy.accept(state(13,false,Set.of(),Set.of()));assertTrue(ClientControlPolicy.allows("music"));assertTrue(ClientControlPolicy.allows("zoom"));
    }
    @Test void replayCannotReenableDisabledDeviceAndSameRestrictionsDoNotCloseMenusOnEveryPoll() {
        ClientControlPolicy.accept(state(10,true,Set.of(),Set.of()));long changed=ClientControlPolicy.restrictionGeneration();
        assertFalse(ClientControlPolicy.accept(state(9,false,Set.of(),Set.of())));assertFalse(ClientControlPolicy.enabled());
        ClientControlPolicy.accept(state(11,true,Set.of(),Set.of()));assertEquals(changed,ClientControlPolicy.restrictionGeneration());
        ClientControlPolicy.accept(state(12,false,Set.of(),Set.of()));assertTrue(ClientControlPolicy.restrictionGeneration()>changed);
    }
    @Test void missingCacheDefaultsRemainOrdinaryButDamagedCacheWaitsForVerifiedDevice() {
        assertTrue(ClientControlPolicy.enabled());assertTrue(ClientControlPolicy.allows("music"));
        ClientControlPolicy.restore(null,null,true);assertFalse(ClientControlPolicy.enabled());
        ClientControlPolicy.acceptGlobal(new ControlSnapshot.Global(2,Set.of(),1200));assertFalse(ClientControlPolicy.enabled());
        ClientControlPolicy.accept(state(3,false,Set.of(),Set.of()));assertTrue(ClientControlPolicy.enabled());
    }
    @Test void retiredVoiceRestrictionsDoNotBreakExistingPanelResponses() {
        var original=state(3,false,Set.of("simpleVoice","music"),Set.of("plasmoVoice"));
        var parsed=ControlSnapshot.parse(original.json());assertEquals(original,parsed);
        ClientControlPolicy.accept(parsed);
        assertTrue(ClientControlPolicy.enabled());assertFalse(ClientControlPolicy.allows("simpleVoice"));
        assertFalse(ClientControlPolicy.allows("plasmoVoice"));assertFalse(ClientControlPolicy.allows("music"));
        assertTrue(ClientControlPolicy.allows("zoom"));
        var global=new ControlSnapshot.Global(4,Set.of("simpleVoice","plasmoVoice","music"),1234);
        assertEquals(global,ControlSnapshot.Global.parse(global.json()));
    }
    @Test void strictResponsesRejectUnknownModuleInconsistentUnionWrongTypesAndInvalidIdentity() {
        var valid=state(3,false,Set.of("music"),Set.of("zoom")).json();assertEquals(state(3,false,Set.of("music"),Set.of("zoom")),ControlSnapshot.parse(valid));
        var union=valid.deepCopy();union.getAsJsonArray("disabledModules").add("notAModule");assertThrows(RuntimeException.class,()->ControlSnapshot.parse(union));
        var mismatch=valid.deepCopy();mismatch.getAsJsonArray("disabledModules").remove(0);assertThrows(RuntimeException.class,()->ControlSnapshot.parse(mismatch));
        var wrong=valid.deepCopy();wrong.addProperty("clientDisabled","false");assertThrows(RuntimeException.class,()->ControlSnapshot.parse(wrong));
        var uid=valid.deepCopy();uid.addProperty("publicUid","BH-000001");assertThrows(RuntimeException.class,()->ControlSnapshot.parse(uid));
        var number=valid.deepCopy();number.addProperty("revision",1.5);assertThrows(RuntimeException.class,()->ControlSnapshot.parse(number));
    }
}
