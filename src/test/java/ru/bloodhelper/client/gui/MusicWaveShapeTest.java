package ru.bloodhelper.client.gui;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class MusicWaveShapeTest {
 @Test void allPackedCoordinatesAreExactAndDecodeWithoutOverlap(){
  for(int i=0;i<10000;i++){
   double phase=i*.177,energy=(i%64)/63d;
   int u=MusicWaveShape.x(18,phase),v=MusicWaveShape.y(10,phase,energy);
   assertEquals(u,(int)(float)u);assertEquals(v,(int)(float)v);
   assertEquals(22,u%256);assertEquals(14,v%256);
   assertEquals(MusicWaveShape.phase(phase),u/256);
   assertEquals(MusicWaveShape.phase(phase*.62),(v/256)%1024);
   assertEquals(i%64,v/262144);
  }
 }
 @Test void phasesWrapAndInvalidEnergyIsBounded(){
  assertEquals(MusicWaveShape.phase(-1),MusicWaveShape.phase(2*Math.PI-1));
  assertEquals(0,MusicWaveShape.phase(Double.NaN));
  assertEquals(0,MusicWaveShape.y(10,0,Double.NaN)/262144);
 }
}
