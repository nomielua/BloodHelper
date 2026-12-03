package ru.bloodhelper.client.modules;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class TotemActivationRegistrationTest {
    @Test void activationStateMixinIsIncludedWithTheRendererConsumer() throws Exception {
        try (var stream = getClass().getResourceAsStream("/bloodhelper.mixins.json")) {
            assertNotNull(stream);
            var mixins = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("client");
            var names = new java.util.HashSet<String>();
            mixins.forEach(value -> names.add(value.getAsString()));
            assertTrue(names.contains("HudItemControlsTotemMixin"));
            assertTrue(names.contains("HudItemControlsActivationMixin"), "Renderer casts ItemActivation to TotemDurationState; its mixin must be registered");
            assertNotNull(getClass().getResource("/ru/bloodhelper/client/mixin/HudItemControlsActivationMixin.class"));
        }
    }
}
