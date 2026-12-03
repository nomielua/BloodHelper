package ru.bloodhelper.client.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class MenuStateTest {
    @TempDir Path temporary;
    @Test void remembersNavigationAcrossRestartWithoutChangingGameplaySettings() throws Exception {
        ConfigStore.init(temporary);
        MenuState state = new MenuState(); state.page = "STAFF"; state.query = "музыка"; state.scroll = 164;
        state.expanded = List.of("music", "motionBlur"); state.advanced = List.of("music.records");
        ConfigStore.rememberMenuState(state); ConfigStore.flush();
        state.query = "mutated after saving";
        ConfigStore.init(temporary);
        var restored = ConfigStore.menuState();
        assertEquals("STAFF", restored.page); assertEquals("музыка", restored.query); assertEquals(164, restored.scroll);
        assertEquals(List.of("music", "motionBlur"), restored.expanded);
        assertEquals(List.of("music.records"), restored.advanced);
        assertFalse(ConfigStore.get().motionBlur.enabled);
        restored.query = "mutated snapshot"; assertEquals("музыка", ConfigStore.menuState().query);
    }
    @Test void switchingAndSharingProfilesKeepsNavigationLocal() throws Exception {
        ConfigStore.init(temporary);
        var state = new MenuState(); state.query = "my-local-search"; state.page = "APPEARANCE";
        ConfigStore.rememberMenuState(state); ConfigStore.createProfile("One"); ConfigStore.createProfile("Two");
        ConfigStore.switchProfile("One");
        assertEquals("my-local-search", ConfigStore.menuState().query);
        assertFalse(Files.readString(ConfigStore.exportProfile("One")).contains("my-local-search"));
    }
    @Test void invalidOrOversizedLocalStateFallsBackWithoutBreakingConfigLoading() throws Exception {
        Path directory = Files.createDirectories(temporary.resolve("bloodhelper"));
        Files.writeString(directory.resolve("menu-state.json"), "{broken");
        ConfigStore.init(temporary); assertEquals("", ConfigStore.menuState().query);
        Files.writeString(directory.resolve("menu-state.json"), " ".repeat(40_000));
        ConfigStore.init(temporary); assertEquals("VISUALS", ConfigStore.menuState().page);
    }
    @Test void normalizesInvalidNavigationAndBoundsCollections() {
        var state = new MenuState(); state.page = "MISSING"; state.query = "a".repeat(100);
        state.scroll = Double.NaN; state.profileScroll = -1; state.expanded = null;
        state.advanced = java.util.Arrays.asList(null,"music.records","music.records","../bad"); state.sanitize();
        assertEquals("VISUALS",state.page); assertEquals(80,state.query.length());
        assertEquals(0,state.scroll); assertEquals(0,state.profileScroll); assertTrue(state.expanded.isEmpty());
        assertEquals(List.of("music.records"),state.advanced);
    }
}
