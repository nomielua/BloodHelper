package ru.bloodhelper.client.gui;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

/** The resolver takes its tables directly: no Minecraft instance, packs or bootstrap needed. */
class UiLanguageTest {
    @Test void nestedArgumentsAndSiblingsFollowTheSelectedLanguageWithoutChangingTheComponent() {
        var english = Map.of(
                "test.item", "Diamond sword",
                "test.name", "%s of %s",
                "test.effect", "Strength");
        var russian = Map.of(
                "test.item", "Алмазный меч",
                "test.name", "%s: %s",
                "test.effect", "Сила");
        var customOwner = Component.literal("Bloodstone★");
        var component = Component.translatable("test.name", Component.translatable("test.item"), customOwner)
                .append(Component.literal(" ["))
                .append(Component.translatable("test.effect"))
                .append(Component.literal("]"));

        assertEquals("Алмазный меч: Bloodstone★ [Сила]", UiLanguage.resolve(component, russian, english, 0));
        assertEquals("Diamond sword of Bloodstone★ [Strength]", UiLanguage.resolve(component, english, english, 0));
        assertEquals("Алмазный меч: Bloodstone★ [Сила]", UiLanguage.resolve(component, russian, english, 0));
        assertEquals("Bloodstone★", customOwner.getString());
        assertEquals(3, component.getSiblings().size());
    }

    @Test void literalServerAndRenamedItemTextIsNeverTreatedAsATranslationKey() {
        var translations = Map.of("item.minecraft.diamond_sword", "Алмазный меч", "Blood Sword", "Do not use");
        var serverName = Component.literal("Blood Sword")
                .append(Component.literal(" · Клинок 100% · item.minecraft.diamond_sword"));

        assertEquals("Blood Sword · Клинок 100% · item.minecraft.diamond_sword",
                UiLanguage.resolve(serverName, translations, translations, 0));
    }

    @Test void fallbackOrderIsSelectedLanguageThenEnglishThenTheEmbeddedFallback() {
        var component = Component.translatableWithFallback("test.optional", "Pack fallback: %s", "Bloodstone");
        var english = Map.of("test.optional", "English: %s");
        var russian = Map.of("test.optional", "Русский: %s");

        assertEquals("Русский: Bloodstone", UiLanguage.resolve(component, russian, english, 0));
        assertEquals("English: Bloodstone", UiLanguage.resolve(component, Map.of(), english, 0));
        assertEquals("Pack fallback: Bloodstone", UiLanguage.resolve(component, Map.of(), Map.of(), 0));
    }

    @Test void positionalArgumentsDoNotConsumeSequentialArgumentsAndEscapedPercentIsLiteral() {
        var component = Component.translatable("test.order", "first", "second");
        var translations = Map.of("test.order", "%2$s / %s / %1$s / %s / 100%%");

        assertEquals("second / first / first / second / 100%",
                UiLanguage.resolve(component, translations, Map.of(), 0));
    }

    @Test void numericPlaceholdersUseMinecraftLanguageStringSubstitution() {
        var component = Component.translatable("test.numbers", 12, 1.5);
        var translations = Map.of("test.numbers", "%1$d items · %2$.2f seconds");

        // Minecraft language tables normalize numeric placeholders to string placeholders.
        assertEquals("12 items · 1.5 seconds", UiLanguage.resolve(component, translations, Map.of(), 0));
    }

    @Test void malformedPackFormatsRemainReadableInsteadOfThrowingOrLosingTheirOriginalText() {
        var component = Component.translatable("test.bad", "value");
        for (String malformed : new String[]{
                "%2$s", "%0$s", "%999999999999999999999$s", "Value %s, invalid %q", "Incomplete %"
        }) {
            assertEquals(malformed,
                    UiLanguage.resolve(component, Map.of("test.bad", malformed), Map.of(), 0), malformed);
        }
    }

    @Test void unknownTranslationRetainsItsKeyAndSiblings() {
        var component = Component.translatable("bloodhelper_test.unknown.translation")
                .append(Component.literal(" · Custom title"));

        assertEquals("bloodhelper_test.unknown.translation · Custom title",
                UiLanguage.resolve(component, Map.of(), Map.of(), 0));
    }
}
