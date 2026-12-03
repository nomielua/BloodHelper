package ru.bloodhelper.client.modules;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class CombatMetricsTest {
    private static final long SECOND=1_000_000_000L;
    @Test void requiresMatchingLocalMeleeConfirmation() {
        var m=new CombatMetrics();m.attack(7,2.87,SECOND);
        m.confirmed(8,true,SECOND+1,3*SECOND); assertEquals(0,m.combo(SECOND+1,3*SECOND));
        m.confirmed(7,false,SECOND+2,3*SECOND);assertTrue(Double.isNaN(m.reach(SECOND+2,3*SECOND)));
        m.confirmed(7,true,SECOND+3,3*SECOND);assertEquals(1,m.combo(SECOND+3,3*SECOND));assertEquals(2.87,m.reach(SECOND+3,3*SECOND));
        m.confirmed(7,true,SECOND+4,3*SECOND);assertEquals(1,m.combo(SECOND+4,3*SECOND));
    }
    @Test void resetsOnTargetChangeTimeoutAndDamageReset() {
        var m=new CombatMetrics();m.attack(7,2,SECOND);m.confirmed(7,true,SECOND+1,3*SECOND);
        m.attack(7,2,2*SECOND);m.confirmed(7,true,2*SECOND+1,3*SECOND);assertEquals(2,m.combo(2*SECOND+2,3*SECOND));
        m.attack(8,1,3*SECOND);m.confirmed(8,true,3*SECOND+1,3*SECOND);assertEquals(1,m.combo(3*SECOND+2,3*SECOND));
        assertEquals(0,m.combo(7*SECOND,3*SECOND));assertTrue(Double.isNaN(m.reach(7*SECOND,3*SECOND)));
        m.reset();assertEquals(0,m.combo(7*SECOND,3*SECOND));
    }
    @Test void expiredAttackCannotCreditUnrelatedLaterDamage() {
        var m=new CombatMetrics();m.attack(4,2,SECOND);m.confirmed(4,true,2*SECOND,3*SECOND);assertEquals(0,m.combo(2*SECOND,3*SECOND));
        m.attack(4,Double.NaN,2*SECOND);m.confirmed(4,true,2*SECOND+1,3*SECOND);assertTrue(Double.isNaN(m.reach(2*SECOND+1,3*SECOND)));
    }
}
