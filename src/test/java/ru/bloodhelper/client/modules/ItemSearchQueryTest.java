package ru.bloodhelper.client.modules;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ItemSearchQueryTest {
    @Test void matchesAcrossNameLoreAndEnchantmentWithDifferentCaseAndWordOrder() {
        assertTrue(ItemSearchQuery.matches("§bСкалковый Арбалет Быстрая перезарядка III", "перезарядка скалк"));
        assertTrue(ItemSearchQuery.matches("Тёмный щит", "темный"));
        assertTrue(ItemSearchQuery.matches("minecraft:diamond_sword Sharpness V", "sword sharpness"));
        assertFalse(ItemSearchQuery.matches("Скалковый арбалет", "скалк щит"));
    }
    @Test void emptyQueryKeepsEverythingAndDoesNotInterpretRegex() {
        assertTrue(ItemSearchQuery.matches("Любой предмет", "  "));
        assertFalse(ItemSearchQuery.matches("Любой предмет", ".*"));
        assertTrue(ItemSearchQuery.matches("Sword [12]", "[12]"));
    }
}
