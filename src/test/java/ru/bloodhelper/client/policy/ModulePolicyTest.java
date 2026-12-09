package ru.bloodhelper.client.policy;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import ru.bloodhelper.client.config.ClientConfig;
import java.util.Map;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;

class ModulePolicyTest {
    static JsonObject document() {
        JsonObject root = new JsonObject(); root.addProperty("schemaVersion", 1); root.addProperty("revision", 3); root.addProperty("safeMode", false);
        JsonObject modules = new JsonObject();
        for (String id : ModulePolicy.POLICY_MODULES) {
            JsonObject rule = new JsonObject(); rule.addProperty("allowed", true); rule.addProperty("enabled", true); modules.add(id, rule);
        }
        root.add("modules", modules); root.add("updates", new JsonObject()); return root;
    }
    static ModulePolicy policy() { return ModulePolicy.parse(document().toString()); }
    @Test void retiredVoiceRulesRemainReadableButCannotEnableRemovedModules() {
        var p=policy();
        assertFalse(p.allows("simpleVoice",false));assertFalse(p.allows("plasmoVoice",false));
        assertFalse(ModulePolicy.MODULES.contains("simpleVoice"));assertFalse(ModulePolicy.MODULES.contains("plasmoVoice"));
        assertTrue(p.allows("music",false));
        assertFalse(p.allows("betterNameVisibility", false));
        var withoutRetiredKey = document();
        withoutRetiredKey.getAsJsonObject("modules").remove("betterNameVisibility");
        assertTrue(ModulePolicy.parse(withoutRetiredKey.toString()).allows("music", false));
    }
    @Test void legacyPolicyKeepsNewModulesAvailableWithoutChangingOldRequiredRules() {
        var root=document(); for(String id:ModulePolicy.EXTENSION_MODULES) root.getAsJsonObject("modules").remove(id);
        var policy=ModulePolicy.parse(root.toString());
        assertTrue(policy.allows("generalHud",false));assertTrue(policy.allows("freeLook",false));
        assertFalse(policy.allows("inventedRemoteCode",false));
        root.getAsJsonObject("modules").add("futureUnknown",new JsonObject());
        assertThrows(RuntimeException.class,()->ModulePolicy.parse(root.toString()));
    }
    record Setting(Object owner, java.lang.reflect.Field field) {
        boolean getBoolean() throws Exception { return field.getBoolean(owner); }
        void setBoolean(boolean value) throws Exception { field.setBoolean(owner,value); }
    }
    static Setting setting(ClientConfig config,String id) throws Exception {
        Object owner=config; String[] parts=ModulePolicy.settingPath(id).split("\\.");
        for(int i=0;i<parts.length-1;i++) owner=owner.getClass().getField(parts[i]).get(owner);
        var field=owner.getClass().getField(parts[parts.length-1]);
        if(field.getType()!=boolean.class){owner=field.get(owner);field=owner.getClass().getField("enabled");}
        return new Setting(owner,field);
    }
    @Test void nestedSiblingRestrictionsAreCombinedWithoutMutatingSavedChoices() {
        var saved=new ClientConfig();saved.hudItemControls.hotbar.markersEnabled=true;saved.hudItemControls.hotbar.keysEnabled=true;
        saved.worldVisuals.timeEnabled=true;saved.worldVisuals.weatherEnabled=true;
        var p=new ModulePolicy(1,false,Map.of("hotbarMarkers",false,"hotbarKeys",false,"timeChanger",false,"weatherChanger",false),Map.of());
        var runtime=RuntimeConfig.restrict(saved,p,false);
        assertFalse(runtime.hudItemControls.hotbar.markersEnabled);assertFalse(runtime.hudItemControls.hotbar.keysEnabled);
        assertFalse(runtime.worldVisuals.timeEnabled);assertFalse(runtime.worldVisuals.weatherEnabled);
        assertTrue(saved.hudItemControls.hotbar.markersEnabled);assertTrue(saved.hudItemControls.hotbar.keysEnabled);
        assertTrue(saved.worldVisuals.timeEnabled);assertTrue(saved.worldVisuals.weatherEnabled);
    }
    static Stream<String> moduleIds() { return ModulePolicy.MODULES.stream().sorted(); }
    @ParameterizedTest @MethodSource("moduleIds") void everyModuleIsGatedWithoutChangingSavedChoice(String id) throws Exception {
        ClientConfig saved = new ClientConfig();
        setting(saved,id).setBoolean(true);
        String before = new Gson().toJson(saved);
        var json = document(); json.getAsJsonObject("modules").getAsJsonObject(id).addProperty("allowed", false);
        ClientConfig runtime = RuntimeConfig.restrict(saved, ModulePolicy.parse(json.toString()), false);
        assertFalse(setting(runtime,id).getBoolean());
        assertEquals(before, new Gson().toJson(saved));
        runtime = RuntimeConfig.restrict(saved, policy(), false);
        assertTrue(setting(runtime,id).getBoolean());
    }
    @Test void localRefreshKeepsEditorContextAndUpdatesTopLevelSettings() {
        var saved = new ClientConfig(); var view = RuntimeConfig.restrict(saved, policy(), false);
        var combat = view.combatHud;
        saved.accent = 0xFF112233; saved.combatHud.blastLeggings.position.x = .7;
        RuntimeConfig.refresh(view, saved, policy(), false);
        assertSame(combat, view.combatHud); assertSame(saved.hudEditor, view.hudEditor);
        assertEquals(saved.accent, view.accent); assertEquals(.7, view.combatHud.blastLeggings.position.x);
    }
    @Test void permissionNeverEnablesLocalModule() {
        var runtime = RuntimeConfig.restrict(new ClientConfig(), policy(), false);
        assertFalse(runtime.aiAssistant.enabled); assertFalse(runtime.combatHud.enabled); assertFalse(runtime.inventorySearch);
    }
    @Test void fallbackIsExistingSafeModeAndDoesNotPersistIt() {
        ClientConfig saved = new ClientConfig(); saved.legendaryVisuals.enabled = true; saved.opponentCooldowns.enabled = true;
        saved.music.enabled = true;
        var runtime = RuntimeConfig.restrict(saved, null, true);
        assertTrue(runtime.serverSafeMode); assertFalse(saved.serverSafeMode);
        assertFalse(runtime.legendaryVisuals.enabled); assertFalse(runtime.opponentCooldowns.enabled);
        assertSame(saved.music, runtime.music); assertTrue(saved.legendaryVisuals.enabled);
    }
    @Test void manualSafeModeOverridesPermissiveRemoteRules() {
        var saved = new ClientConfig(); saved.serverSafeMode = true; saved.legendaryVisuals.enabled = true;
        assertFalse(RuntimeConfig.restrict(saved, policy(), false).legendaryVisuals.enabled);
        assertTrue(saved.legendaryVisuals.enabled);
    }
    @Test void enabledFalseIsAlsoARestriction() {
        var json = document(); json.getAsJsonObject("modules").getAsJsonObject("music").addProperty("enabled", false);
        assertFalse(ModulePolicy.parse(json.toString()).allows("music", false));
    }
    @Test void rejectWrongTypesMissingAndUnknownFields() {
        var json = document(); json.getAsJsonObject("modules").getAsJsonObject("music").addProperty("allowed", "false");
        assertThrows(RuntimeException.class, () -> ModulePolicy.parse(json.toString()));
        var missing = document(); missing.getAsJsonObject("modules").remove("music");
        assertThrows(RuntimeException.class, () -> ModulePolicy.parse(missing.toString()));
        var unknown = document(); unknown.addProperty("command", "download");
        assertThrows(RuntimeException.class, () -> ModulePolicy.parse(unknown.toString()));
        var schema = document(); schema.addProperty("schemaVersion", 3);
        assertThrows(RuntimeException.class, () -> ModulePolicy.parse(schema.toString()));
        assertThrows(RuntimeException.class, () -> ModulePolicy.parse("{"));
        assertThrows(RuntimeException.class, () -> ModulePolicy.parse(" ".repeat(ModulePolicy.MAX_BYTES + 1)));
    }
    @Test void updateComparisonIsNumericAndCannotCarryUrls() {
        assertTrue(ModulePolicy.newer("1.1.13", "1.1.9")); assertFalse(ModulePolicy.newer("1.1.11", "1.1.13"));
        assertFalse(ModulePolicy.newer("1.1.13", "1.1.13")); assertFalse(ModulePolicy.newer("https://example.org", "1.1.13"));
        var json = document(); json.getAsJsonObject("updates").addProperty("1.21.11", "https://example.org/evil.jar");
        assertThrows(RuntimeException.class, () -> ModulePolicy.parse(json.toString()));
    }
    @Test void leaseDiscardsLastGoodRulesOnNetworkFailure() {
        var lease = new PolicyLease(100); assertNull(lease.current());
        assertTrue(lease.accept(policy(), 10)); assertNotNull(lease.current());
        assertTrue(lease.accept(null, 20)); assertNull(lease.current());
        assertTrue(lease.accept(policy(), 30)); assertNotNull(lease.current());
    }
    @Test void leaseExpiresEvenWhenNetworkWorkerIsStuckAndRejectsRollback() {
        var lease = new PolicyLease(100); lease.accept(policy(), 10);
        assertFalse(lease.expire(109)); assertTrue(lease.expire(110)); assertNull(lease.current());
        var old = new ModulePolicy(2, false, policy().modules(), Map.of());
        lease.accept(old, 111); assertNull(lease.current());
        assertTrue(lease.accept(policy(), 120)); assertNotNull(lease.current());
    }
    @Test void freshIdenticalResponseRenewsLeaseWithoutRebuildingSettings() {
        var lease = new PolicyLease(100); lease.accept(policy(), 10);
        assertFalse(lease.accept(policy(), 90)); assertFalse(lease.expire(110)); assertTrue(lease.expire(190));
    }
    @Test void combatSwitchControlsTimerAndLeggingsTogether() {
        var saved = new ClientConfig(); saved.combatHud.enabled = true; saved.combatHud.blastLeggings.enabled = true; saved.pvp.enabled = true;
        var json = document(); json.getAsJsonObject("modules").getAsJsonObject("combatHud").addProperty("allowed", false);
        var runtime = RuntimeConfig.restrict(saved, ModulePolicy.parse(json.toString()), false);
        assertFalse(runtime.pvpTimerEnabled());
        assertFalse(ru.bloodhelper.client.hud.HudWidgets.enabled("blastLeggings", runtime));
        assertTrue(saved.combatHud.blastLeggings.enabled); assertTrue(saved.combatHud.enabled);
    }
}
