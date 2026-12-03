package ru.bloodhelper.client.hud;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EffectTimeTest {
    @Test void realAndServerEncodedPermanentEffectsUseInfinity() {
        assertEquals("∞",EffectTime.format(-1,true));
        assertEquals("∞",EffectTime.format((8295*60+9)*20,false));
        assertEquals("∞",EffectTime.format((83295*60+9)*20,false));
        assertEquals("∞",EffectTime.format(Integer.MAX_VALUE,false));
    }
    @Test void ordinaryFiniteEffectsKeepTheirTimerAndCannotOverflow() {
        assertEquals("0:00",EffectTime.format(0,false));
        assertEquals("0:01",EffectTime.format(1,false));
        assertEquals("1:00",EffectTime.format(1200,false));
        assertEquals("120:00",EffectTime.format(144000,false));
        assertFalse(EffectTime.indefinite(EffectTime.PERMANENT_DISPLAY_TICKS-1,false));
        assertTrue(EffectTime.indefinite(EffectTime.PERMANENT_DISPLAY_TICKS,false));
    }
}
