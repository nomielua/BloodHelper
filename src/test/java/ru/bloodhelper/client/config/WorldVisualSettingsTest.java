package ru.bloodhelper.client.config;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorldVisualSettingsTest {
    @Test void allFourModulesAreOffByDefaultAndPreserveNativeValues() {
        var s = new WorldVisualSettings();
        assertFalse(s.timeEnabled); assertFalse(s.weatherEnabled);
        assertFalse(s.fullBrightEnabled); assertFalse(s.ambienceEnabled);
        assertEquals(91234, s.visualDayTime(91234));
        assertEquals(.73f, s.rain(.73f)); assertEquals(.38f, s.thunder(.38f));
        assertEquals(.42f, s.nightVision(.42f));
    }
    @Test void timePresetsUseDistinctDayEveningNightAndPreserveDayIndex() {
        var s = new WorldVisualSettings(); s.timeEnabled = true;
        assertEquals(54000, s.visualDayTime(55000));
        s.timePreset = "EVENING"; assertEquals(60700, s.visualDayTime(55000));
        s.timePreset = "NIGHT"; assertEquals(66000, s.visualDayTime(55000));
        s.timePreset = "CUSTOM"; s.customTime = 23999; assertEquals(71999, s.visualDayTime(55000));
    }
    @Test void negativeWorldTimesKeepTheirOriginalDayCycle() {
        var s = new WorldVisualSettings(); s.timeEnabled = true; s.timePreset = "NIGHT";
        assertEquals(-6000, s.visualDayTime(-1));
        assertEquals(-30000, s.visualDayTime(-24001));
    }
    @Test void disablingTimeImmediatelyRestoresTheLatestServerValue() {
        var s = new WorldVisualSettings(); s.timeEnabled = true;
        assertEquals(6000, s.visualDayTime(20000));
        s.timeEnabled = false;
        assertEquals(21754, s.visualDayTime(21754));
    }
    @Test void clearAndSnowReplaceOnlyTheDisplayIntensityAndThunder() {
        var s = new WorldVisualSettings(); s.weatherEnabled = true;
        assertEquals(0, s.rain(1)); assertEquals(0, s.thunder(1));
        s.weather = "SNOW"; s.precipitationPercent = 35;
        assertEquals(.35f, s.rain(0));
        s.weather = "RAIN"; assertEquals(.35f, s.rain(0));
        s.weatherEnabled = false;
        assertEquals(.87f, s.rain(.87f)); assertEquals(.6f, s.thunder(.6f));
    }
    @Test void fullBrightDoesNotReduceExistingNightVisionAndDisableRestoresIt() {
        var s = new WorldVisualSettings(); s.fullBrightEnabled = true; s.brightnessPercent = 45;
        assertEquals(.45f, s.nightVision(0)); assertEquals(.9f, s.nightVision(.9f));
        s.brightnessPercent = 100; assertEquals(1, s.nightVision(.2f));
        s.fullBrightEnabled = false; assertEquals(.2f, s.nightVision(.2f));
    }
    @Test void lightmapStrengthTracksTogglesAndSliderChangesWithoutATick() {
        var s = new WorldVisualSettings();
        assertEquals(0, s.fullBrightStrength());
        s.fullBrightEnabled = true;
        assertEquals(1, s.fullBrightStrength());
        s.brightnessPercent = 35;
        assertEquals(.35f, s.fullBrightStrength());
        s.fullBrightEnabled = false;
        assertEquals(0, s.fullBrightStrength());
        s.fullBrightEnabled = true;
        assertEquals(.35f, s.fullBrightStrength());
        s.brightnessPercent = -10; assertEquals(0, s.fullBrightStrength());
        s.brightnessPercent = 1000; assertEquals(1, s.fullBrightStrength());
    }
    @Test void fullBrightAmbientFloorIsNeutralAndNeverDarkensExistingLight() {
        var s = new WorldVisualSettings(); s.fullBrightEnabled = true; s.brightnessPercent = 60;
        assertEquals(.6f, s.ambientLight(.04f));
        assertEquals(.6f, s.ambientLight(.18f));
        assertEquals(.9f, s.ambientLight(.9f));
        s.brightnessPercent = 100; assertEquals(1, s.ambientLight(.04f));
        s.brightnessPercent = 0; assertEquals(.04f, s.ambientLight(.04f));
        s.brightnessPercent = 60; s.fullBrightEnabled = false;
        assertEquals(.04f, s.ambientLight(.04f));
    }
    @Test void malformedImportedConfigurationIsBoundedWithoutEnablingModules() {
        var s = new WorldVisualSettings(); s.timePreset = null; s.weather = "broken";
        s.customTime = Integer.MAX_VALUE; s.precipitationPercent = -1; s.brightnessPercent = Integer.MAX_VALUE;
        s.biome = "bad biome"; s.sanitize();
        assertEquals("DAY", s.timePreset); assertEquals("CLEAR", s.weather);
        assertEquals(23999, s.customTime); assertEquals(10, s.precipitationPercent); assertEquals(100, s.brightnessPercent);
        assertEquals("minecraft:pale_garden", s.biome);
        assertFalse(s.timeEnabled || s.weatherEnabled || s.fullBrightEnabled || s.ambienceEnabled);
    }
    @Test void validCustomRegistryBiomesSurviveAndBareNamesGainMinecraftNamespace() {
        var s = new WorldVisualSettings(); s.biome = " Custom:Forest/Pale "; s.sanitize();
        assertEquals("custom:forest/pale", s.biome);
        s.biome = "cherry_grove"; s.sanitize(); assertEquals("minecraft:cherry_grove", s.biome);
        s.biome = null; s.sanitize(); assertEquals("minecraft:pale_garden", s.biome);
    }
}
