package ru.bloodhelper.client.inventory;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TooltipPlacementTest {
    @Test void longLoreStaysNearTheHoveredSlotInsteadOfJumpingAcrossTheInventory() {
        // Before this fix, the same inputs returned (378,44), over 260px to the right.
        var point = TooltipPlacement.avoid(112,63,250,180,640,360,100,75,230,240,180,15);
        assertEquals(new TooltipPlacement.Point(112,44), point);
        assertTrue(point.y()+180+12 <= 240);
    }
    @Test void clearTooltipKeepsItsVanillaPosition() {
        assertEquals(new TooltipPlacement.Point(212,88), TooltipPlacement.avoid(212,88,100,50,640,360,200,100,230,300,180,15));
    }
    @Test void edgesAndSmallWindowsRemainReachable() {
        var point = TooltipPlacement.avoid(630,350,100,50,640,360,620,350,230,300,180,15);
        assertTrue(point.x() >= 12 && point.x()+100+12 <= 640);
        assertTrue(point.y() >= 12 && point.y()+50+12 <= 360);
        var oversized = TooltipPlacement.avoid(-500,700,900,900,320,240,5,5,20,20,80,15);
        assertEquals(12, oversized.x()); assertEquals(12, oversized.y());
    }
    @Test void freelyMovedHintIsAvoidedOnEitherSide() {
        for (int hx : new int[]{20,200,400}) for (int hy : new int[]{20,140,280}) {
            var point = TooltipPlacement.avoid(hx+12,hy-12,130,60,640,360,hx,hy,hx,hy,150,15);
            boolean intersects = point.x()-12 < hx+150 && point.x()+130+12 > hx
                    && point.y()-12 < hy+15 && point.y()+60+12 > hy;
            assertFalse(intersects, hx+","+hy+" -> "+point);
        }
    }
}
