package ru.bloodhelper.client.community;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ChangelogLayoutTest {
 @Test void longChangelogStaysLeftAndCannotCoverCentralButtons(){for(int w:new int[]{400,426,640,960,1920})for(int h:new int[]{180,240,360,540,1080}){var b=ChangelogLayout.box(w,h,10000);assertTrue(b.width()<=220);assertTrue(b.height()<=176);assertTrue(b.x()+b.width()<=(w-200)/2-10);assertTrue(b.y()+b.height()<=h-10);assertTrue(b.rows()>0&&b.rows()<=14);}}
 @Test void hoverIsNotPartOfLayoutAndSmallWindowsHaveNoOverlappingCard(){var b=ChangelogLayout.box(960,540,1000);assertFalse(b.contains(960/2,540/2));assertTrue(b.contains(20,40));assertEquals(0,ChangelogLayout.box(399,540,1000).width());assertEquals(0,ChangelogLayout.box(640,179,1000).width());}
}
