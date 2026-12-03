package ru.bloodhelper.client.config;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LyricsPreferencesTest {
    @Test void adjustmentsRoundTripAndAreBoundedWithoutChangingLegacyGlobalOffset() {
        var settings=new ClientConfig.MusicSettings();settings.lyricOffsetMs=750;
        settings.lyricAdjustments.setOffset("track\u0000LRCLIB\u0000123",9000);
        settings.lyricAdjustments.preferRecord("track","123");
        var copy=new Gson().fromJson(new Gson().toJson(settings),ClientConfig.MusicSettings.class);
        assertEquals(9000,copy.lyricAdjustments.offset("track\u0000LRCLIB\u0000123"));
        assertEquals("123",copy.lyricAdjustments.preferredRecord("track"));assertEquals(750,copy.lyricOffsetMs);
        assertEquals(0,copy.lyricAdjustments.offset("another"));
        for(int i=0;i<140;i++)copy.lyricAdjustments.setOffset("track"+i,90_000);
        assertEquals(128,copy.lyricAdjustments.offsets.size());assertEquals(30_000,copy.lyricAdjustments.offset("track139"));
        copy.lyricAdjustments.setOffset("track139",0);assertFalse(copy.lyricAdjustments.offsets.containsKey("track139"));
    }
    @Test void malformedEntriesCannotBreakPlaybackAndOldConfigsStartWithNoAdjustment() {
        var settings=new Gson().fromJson("{}",ClientConfig.MusicSettings.class);
        assertEquals(0,settings.lyricAdjustments.offset("song"));
        var prefs=new LyricsPreferences();prefs.offsets.put("x",null);prefs.offsets.put("y",Integer.MIN_VALUE);
        prefs.records.put("bad","https://untrusted.test");prefs.sanitize();
        assertEquals(0,prefs.offset("x"));assertEquals(-30_000,prefs.offset("y"));assertEquals("",prefs.preferredRecord("bad"));
        prefs.offsets=null;prefs.records=null;prefs.sanitize();assertTrue(prefs.offsets.isEmpty());assertTrue(prefs.records.isEmpty());
    }
}
