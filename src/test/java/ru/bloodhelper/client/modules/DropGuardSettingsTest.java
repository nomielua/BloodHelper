package ru.bloodhelper.client.modules;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.config.DropGuardSettings;
import static org.junit.jupiter.api.Assertions.*;

class DropGuardSettingsTest {
    private static DropGuardSettings.Entry entry(String id, String name) { return new DropGuardSettings.Entry(id, name, name, "", ""); }
    @Test void defaultsOffAndNullListNormalizes() {
        var s = new DropGuardSettings(); assertFalse(s.enabled); assertTrue(s.protectedItems.isEmpty());
        s.protectedItems = null; s.sanitize(); assertNotNull(s.protectedItems); assertTrue(s.protectedItems.isEmpty());
    }
    @Test void sanitizeDeduplicatesExactTypesButRetainsCustomVariants() {
        var s = new DropGuardSettings();
        s.protectedItems = new ArrayList<>(List.of(entry("minecraft:mace", "Light Mace"), entry("minecraft:mace", "Light Mace"), entry("minecraft:mace", "Other Mace"), entry("minecraft:air", "air"), entry("bad id", "bad")));
        s.protectedItems.add(null); s.sanitize(); assertEquals(2, s.protectedItems.size());
        assertNotEquals(s.protectedItems.get(0).key(), s.protectedItems.get(1).key());
    }
    @Test void malformedModelAndOversizedLibraryAreBounded() {
        var s = new DropGuardSettings(); var bad = entry("minecraft:mace", "bad"); bad.customModel = "not a hash"; s.protectedItems.add(bad);
        for (int i = 0; i < 300; i++) s.protectedItems.add(entry("minecraft:mace", "mace" + i));
        s.sanitize(); assertEquals(DropGuardSettings.MAX_ITEMS, s.protectedItems.size()); assertEquals("mace0", s.protectedItems.getFirst().name);
    }
}
