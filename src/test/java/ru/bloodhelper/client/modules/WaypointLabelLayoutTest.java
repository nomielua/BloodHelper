package ru.bloodhelper.client.modules;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class WaypointLabelLayoutTest {
 @Test void normalLabelIsCenteredAboveAnchor(){var r=WaypointLabelLayout.place(200,180,100,30,800,400,List.of());assertEquals(new WaypointLabelLayout.Rect(150,141,100,30),r);}
 @Test void collidingMarkersGetDistinctStablePositions(){var used=new ArrayList<WaypointLabelLayout.Rect>();for(int i=0;i<8;i++){var r=WaypointLabelLayout.place(400,220,100,30,800,400,used);assertNotNull(r);assertTrue(used.stream().noneMatch(r::overlaps));used.add(r);}assertEquals(used.get(0),WaypointLabelLayout.place(400,220,100,30,800,400,List.of()));}
 @Test void edgesStayInsideViewport(){for(int x:new int[]{0,399})for(int y:new int[]{0,199}){var r=WaypointLabelLayout.place(x,y,100,30,400,200,List.of());assertNotNull(r);assertTrue(r.x()>=4&&r.y()>=4&&r.x()+r.width()<=396&&r.y()+r.height()<=196);}}
 @Test void crowdedOrTinyViewportKeepsOnlyAnchor(){assertNull(WaypointLabelLayout.place(10,10,100,30,50,50,List.of()));assertNull(WaypointLabelLayout.place(200,100,100,30,400,200,List.of(new WaypointLabelLayout.Rect(0,0,400,200))));}
 @Test void invalidCoordinatesAreRejected(){assertNull(WaypointLabelLayout.place(Double.NaN,10,100,30,400,200,List.of()));}
}
