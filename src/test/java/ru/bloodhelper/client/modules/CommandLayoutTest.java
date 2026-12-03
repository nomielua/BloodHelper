package ru.bloodhelper.client.modules;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static org.junit.jupiter.api.Assertions.*;

class CommandLayoutTest {
    @ParameterizedTest
    @CsvSource(value = {
        "/ызфцт|/spawn", "/рудз|/help", "/пфьуьщву spectator|/gamemode spectator",
        "/игт Player 1d причина с пробелами|/bun Player 1d причина с пробелами",
        "/ифт Player 1d причина с пробелами|/ban Player 1d причина с пробелами",
        "/ьгеу НИК 1h привет|/mute НИК 1h привет", "/ЦЗ Player|/WP Player",
        "/ьштускфае:рудз|/minecraft:help", "/spфцт|/spawn", ".рудз|/help",
        "/msg Player привет|/msg Player привет", "привет всем|привет всем",
        ".привет всем|.привет всем", ".help|.help", "/|/", "/я.я|/я.я"
    }, delimiter = '|')
    void correctsOnlyWrongLayoutCommandName(String input, String expected) {
        assertEquals(expected, CommandLayout.correct(input, Set.of("help", "spawn")));
    }
    @Test void preservesRegisteredRussianCommands() {
        assertEquals("/дом домой", CommandLayout.correct("/дом домой", Set.of("дом")));
    }
    @Test void preservesArgumentSpacingAndPunctuation() {
        assertEquals("/ban  Player   причина, текст!", CommandLayout.correct("/ифт  Player   причина, текст!", Set.of()));
    }
    @Test void preservesEmptyNullAndNonCommandMessages() {
        assertNull(CommandLayout.correct(null, Set.of()));
        assertEquals("", CommandLayout.correct("", Set.of()));
        assertEquals("я написал /рудз", CommandLayout.correct("я написал /рудз", Set.of()));
    }
    @Test void disabledByDefaultAndCanBeSaved() {
        var gson = new com.google.gson.Gson();
        var config = new ru.bloodhelper.client.config.ClientConfig();
        assertFalse(config.commandLayout);
        config.commandLayout = true;
        assertTrue(gson.fromJson(gson.toJson(config), ru.bloodhelper.client.config.ClientConfig.class).commandLayout);
    }
}
