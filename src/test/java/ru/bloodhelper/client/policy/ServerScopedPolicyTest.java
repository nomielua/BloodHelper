package ru.bloodhelper.client.policy;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import ru.bloodhelper.client.config.ClientConfig;
import static org.junit.jupiter.api.Assertions.*;

class ServerScopedPolicyTest {
    static JsonObject document(String module) {
        var json = ModulePolicyTest.document(); json.addProperty("schemaVersion", 2);
        var rule = json.getAsJsonObject("modules").getAsJsonObject(module);
        rule.addProperty("ips", true);
        var banned = new JsonArray(); banned.add("bloodstone.gg"); banned.add("*.bloodstone.gg");
        rule.add("banned-ips", banned); return json;
    }
    @ParameterizedTest @MethodSource("ru.bloodhelper.client.policy.ModulePolicyTest#moduleIds")
    void everyModuleSupportsServerBansAndRestoresTheSavedPreference(String id) throws Exception {
        var saved = new ClientConfig(); ModulePolicyTest.setting(saved,id).setBoolean(true);
        String before = new Gson().toJson(saved);
        var policy = ModulePolicy.parse(document(id).toString()); var view = new ClientConfig();
        assertTrue(policy.allows(id, false)); assertFalse(policy.allows(id, false, "bloodstone.gg"));
        RuntimeConfig.refresh(view, saved, policy, false, "bloodstone.gg", policy.serverRules());
        assertFalse(ModulePolicyTest.setting(view,id).getBoolean());
        for (String address : new String[]{"other.example", null}) {
            RuntimeConfig.refresh(view, saved, policy, false, address, policy.serverRules());
            assertTrue(ModulePolicyTest.setting(view,id).getBoolean());
        }
        assertEquals(before, new Gson().toJson(saved));
    }
    @Test void banningLayoutsLeavesOtherModulesAndProfileDataUnchanged() {
        var saved = new ClientConfig(); saved.inventoryProfiles = true; saved.slotLocks.enabled = true;
        saved.inventorySearch = true; saved.armor.enabled = true; saved.freeLook.enabled = true;
        var policy = ModulePolicy.parse(document("inventoryProfiles").toString()); var view = new ClientConfig();
        RuntimeConfig.refresh(view, saved, policy, false, "play.bloodstone.gg:25565", policy.serverRules());
        var expected = new Gson().toJsonTree(saved).getAsJsonObject(); expected.addProperty("inventoryProfiles", false);
        assertEquals(expected, new Gson().toJsonTree(view));
        assertTrue(saved.inventoryProfiles);
    }
    @Test void ipsFalseNeverOverridesGlobalDenialOrEnablesPersonalDisabledModules() {
        var json = document("inventoryProfiles"); var rule = json.getAsJsonObject("modules").getAsJsonObject("inventoryProfiles");
        rule.addProperty("ips", false);
        assertTrue(ModulePolicy.parse(json.toString()).allows("inventoryProfiles", false, "bloodstone.gg"));
        rule.addProperty("allowed", false);
        assertFalse(ModulePolicy.parse(json.toString()).allows("inventoryProfiles", false, "other.example"));
        rule.addProperty("allowed", true); rule.addProperty("enabled", false);
        assertFalse(ModulePolicy.parse(json.toString()).allows("inventoryProfiles", false, "bloodstone.gg"));
        var policy = ModulePolicy.parse(document("inventoryProfiles").toString()); var saved = new ClientConfig(); var view = new ClientConfig();
        RuntimeConfig.refresh(view, saved, policy, false, "other.example", policy.serverRules());
        assertFalse(view.inventoryProfiles);
    }
    @Test void omittedIpsDefaultsTrueAndUnknownFieldsRemainRejected() {
        var json = document("inventoryProfiles"); var rule = json.getAsJsonObject("modules").getAsJsonObject("inventoryProfiles");
        rule.remove("ips"); assertFalse(ModulePolicy.parse(json.toString()).allows("inventoryProfiles", false, "bloodstone.gg"));
        rule.addProperty("command", "run"); assertThrows(RuntimeException.class, () -> ModulePolicy.parse(json.toString()));
        var legacy = document("inventoryProfiles"); legacy.addProperty("schemaVersion", 1);
        assertThrows(RuntimeException.class, () -> ModulePolicy.parse(legacy.toString()));
    }
    @Test void startupAndOutagesRestrictOnlyMatchingServersAndDoNotSaveOverPreferences() {
        var saved = new ClientConfig(); saved.inventoryProfiles = true; var view = new ClientConfig();
        RuntimeConfig.refresh(view, saved, null, true, "bloodstone.gg", ServerModuleRule.DEFAULTS);
        assertTrue(view.inventoryProfiles); assertTrue(saved.inventoryProfiles);
        RuntimeConfig.refresh(view, saved, null, true, "other.example", ServerModuleRule.DEFAULTS);
        assertTrue(view.inventoryProfiles);
        RuntimeConfig.refresh(view, saved, null, true, null, ServerModuleRule.DEFAULTS);
        assertTrue(view.inventoryProfiles);
        var json = document("inventoryProfiles"); var list = new JsonArray(); list.add("other.example");
        json.getAsJsonObject("modules").getAsJsonObject("inventoryProfiles").add("banned-ips", list);
        var rules = ModulePolicy.parse(json.toString()).serverRules();
        RuntimeConfig.refresh(view, saved, null, true, "other.example", rules);
        assertFalse(view.inventoryProfiles);
    }
    @Test void legacyScreenshotAutoCopyStaysDisabledOnEveryServer() {
        var saved = new ClientConfig(); saved.screenshotAutoCopy = true;
        var policy = ModulePolicy.parse(document("screenshotActions").toString()); var view = new ClientConfig();
        RuntimeConfig.refresh(view, saved, policy, false, "bloodstone.gg", policy.serverRules());
        assertFalse(view.screenshotAutoCopy); assertTrue(saved.screenshotAutoCopy);
        RuntimeConfig.refresh(view, saved, policy, false, null, policy.serverRules());
        assertFalse(view.screenshotAutoCopy);
    }
}
