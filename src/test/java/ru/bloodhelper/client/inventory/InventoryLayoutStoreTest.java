package ru.bloodhelper.client.inventory;

import com.google.gson.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class InventoryLayoutStoreTest {
    private static JsonObject profile(String name, int slots) {
        var p = new JsonObject(); p.addProperty("id", name); p.addProperty("name", name);
        var items = new JsonArray(); for (int i=0;i<slots;i++) items.add(JsonNull.INSTANCE);
        p.add("slots",items); return p;
    }
    private static String document(int version, JsonObject... profiles) {
        var root = new JsonObject(); root.addProperty("version",version);
        var list = new JsonArray(); for (var p: profiles) list.add(p); root.add("profiles",list); return root.toString();
    }
    @Test void oldProfilesKeep36SlotsInsteadOfAcquiringAnUnequipInstruction() {
        var profiles = InventoryLayoutStore.decodeProfiles(document(1,profile("Legacy",36)));
        assertEquals(36,profiles.getFirst().slots().size()); assertEquals("Legacy",profiles.getFirst().name());
    }
    @Test void upgradedFileRetainsOldProfilesAlongsideCompleteEquipmentProfiles() {
        var equipped = profile("Equipped",41); var shield = new JsonObject(); shield.addProperty("id","minecraft:shield");
        equipped.getAsJsonArray("slots").set(40,shield);
        var profiles = InventoryLayoutStore.decodeProfiles(document(2,profile("Legacy",36),equipped));
        assertEquals(36,profiles.get(0).slots().size()); assertEquals(41,profiles.get(1).slots().size());
        assertEquals("minecraft:shield",profiles.get(1).slots().get(40).getAsJsonObject().get("id").getAsString());
    }
    @Test void malformedAndUnknownVersionsFailRatherThanSilentlyLosingSlots() {
        assertThrows(IllegalArgumentException.class,()->InventoryLayoutStore.decodeProfiles(document(2,profile("Broken",40))));
        assertThrows(IllegalArgumentException.class,()->InventoryLayoutStore.decodeProfiles(document(3,profile("Future",41))));
        assertThrows(IllegalArgumentException.class,()->InventoryLayoutStore.decodeProfiles(document(2,profile("Same",36),profile("same",41))));
    }
}
