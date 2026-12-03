package ru.bloodhelper.client.config;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LegendaryVisualSettingsTest {
    @Test void orbitalDefaultsAndMalformedNumbersStayBounded() {
        var s=new LegendaryVisualSettings();assertFalse(s.enabled);assertTrue(s.orbitalPreview);
        s.orbitalRadius=Double.NaN;s.orbitalSeconds=1e12;s.sanitize();
        assertEquals(8,s.orbitalRadius);assertEquals(10,s.orbitalSeconds);
    }
    @Test void existingMusicAndLayoutSurviveMigrationWithVisualsOff() {
        var c=new Gson().fromJson("{\"music\":{\"enabled\":true,\"lyricsMode\":\"BOTH\",\"lyricDistance\":3,\"position\":{\"x\":0.7,\"y\":0.8}}}",ClientConfig.class);
        c.sanitize();assertTrue(c.music.enabled);assertEquals("BOTH",c.music.lyricsMode);
        assertEquals(3,c.music.lyricDistance);assertEquals(.7,c.music.position.x);assertEquals(.8,c.music.position.y);
        assertFalse(c.legendaryVisuals.enabled);assertEquals(1,c.music.lyricSize);
    }
    @Test void malformedSettingsCannotCreateUnboundedEffects() {
        var c=new ClientConfig();var s=c.legendaryVisuals;s.distance=Double.NaN;s.trailSeconds=1e20;
        s.shadowSeconds=-100;s.timeBowSeconds=Double.POSITIVE_INFINITY;s.lootStyle=null;s.labelScale=-9;
        c.music.lyricSize=Double.NaN;c.sanitize();assertEquals(48,s.distance);assertEquals(60,s.trailSeconds);
        assertEquals(3,s.shadowSeconds);assertEquals(20,s.timeBowSeconds);assertEquals("MARKERS",s.lootStyle);
        assertEquals(.6,s.labelScale);assertEquals(1,c.music.lyricSize);
    }
    @Test void sharedAppearanceCarriesColorsButDoesNotEnableFeatures() throws Exception {
        var c=new ClientConfig();c.legendaryVisuals.enabled=true;c.legendaryVisuals.others=false;
        c.legendaryVisuals.katanaColor=0xFF125678;c.music.lyricSize=1.7;
        var received=AppearancePreset.decode(AppearancePreset.capture(c).encode()).preview(new ClientConfig());
        assertFalse(received.legendaryVisuals.enabled);assertTrue(received.legendaryVisuals.others);
        assertEquals(0xFF125678,received.legendaryVisuals.katanaColor);assertEquals(1.7,received.music.lyricSize);
    }
}
