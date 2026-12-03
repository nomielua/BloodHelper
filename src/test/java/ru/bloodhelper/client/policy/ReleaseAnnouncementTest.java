package ru.bloodhelper.client.policy;
import com.google.gson.*;
import java.util.Set;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
class ReleaseAnnouncementTest {
 @AfterEach void reset(){ClientControlPolicy.restore(null,null,false);}
 @Test void showOnlyNewerReleaseIncludingVariantSuffix(){
  var n=new ReleaseAnnouncement(true,"1.3.4");
  for(String v:new String[]{"1.3.2","1.3.3","1.3.3+lunarclient","1.2.99"})assertTrue(n.visibleFor(v),v);
  for(String v:new String[]{"1.3.4","1.3.4+linux","1.3.5","1.10.0","2.0.0","broken"})assertFalse(n.visibleFor(v),v);
  assertFalse(ReleaseAnnouncement.NONE.visibleFor("1.3.3"));
  assertTrue(new ReleaseAnnouncement(true,"1.10.0").visibleFor("1.9.99"));
 }
 @Test void strictBoundedVersionAndTypes(){
  for(String v:new String[]{"","v1.3.4","1.3","1.3.4/","1.3.4\n","<script>","12345.1.1","https://evil.test/"})assertThrows(IllegalArgumentException.class,()->new ReleaseAnnouncement(true,v));
  for(String s:new String[]{"null","[]","{\"enabled\":1,\"version\":\"1.3.4\"}","{\"enabled\":true}"})assertThrows(IllegalArgumentException.class,()->ReleaseAnnouncement.parse(JsonParser.parseString(s)));
 }
 @Test void globalRoundTripAndOldServiceCompatibility(){
  var value=new ControlSnapshot.Global(14,Set.of("music"),1000,new ReleaseAnnouncement(true,"1.3.4"));
  assertEquals(value,ControlSnapshot.Global.parse(value.json()));
  var legacy=value.json();legacy.remove("announcement");assertEquals(ReleaseAnnouncement.NONE,ControlSnapshot.Global.parse(legacy).announcement());
 }
 @Test void deviceResponsesAndCacheRestoreDoNotDismissAnnouncement(){
  var notice=new ReleaseAnnouncement(true,"1.3.4");
  var g=new ControlSnapshot.Global(10,Set.of(),1000,notice);ClientControlPolicy.acceptGlobal(g);
  ClientControlPolicy.accept(new ControlSnapshot(10,"1",false,Set.of(),Set.of(),false,false,null,null,null,1001));
  assertEquals(notice,ClientControlPolicy.global().announcement());
  ClientControlPolicy.restore(new ControlSnapshot(11,"1",false,Set.of("zoom"),Set.of(),false,false,null,null,null,1002),g,false);
  assertEquals(notice,ClientControlPolicy.global().announcement());
  assertFalse(ClientControlPolicy.acceptGlobal(new ControlSnapshot.Global(9,Set.of(),999)));
  assertEquals(notice,ClientControlPolicy.global().announcement());
  ClientControlPolicy.acceptGlobal(new ControlSnapshot.Global(12,Set.of(),1003,ReleaseAnnouncement.NONE));
  assertEquals(ReleaseAnnouncement.NONE,ClientControlPolicy.global().announcement());
 }
}
