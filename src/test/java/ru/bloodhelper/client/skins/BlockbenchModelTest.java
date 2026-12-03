package ru.bloodhelper.client.skins;
import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class BlockbenchModelTest {
 static final String ID="CUSTOM_"+"a".repeat(64);
 static JsonObject model()throws IOException {try(var in=BlockbenchModelTest.class.getResourceAsStream("/test-cube.bbmodel")){return JsonParser.parseString(new String(in.readAllBytes(),StandardCharsets.UTF_8)).getAsJsonObject();}}
 static BlockbenchModel.Result parse(JsonObject o){return BlockbenchModel.parse(ID,o.toString().getBytes(StandardCharsets.UTF_8));}
 @Test void legacyCubeKeepsEmbeddedTextureAndNamedHeadBone()throws Exception {
  var r=parse(model());assertEquals(1,r.textures().size());assertEquals(1,r.mesh().bones()[1].surfaces().length);assertEquals(24*8,r.mesh().bones()[1].surfaces()[0].vertices().length);assertEquals(0,r.mesh().bones()[0].surfaces().length);assertEquals(0,r.mesh().bones()[1].y(),.0001);
 }
 @Test void currentBlockbenchGroupsResolveMetadataFromSeparateTable()throws Exception {
  var o=model();var head=o.getAsJsonArray("outliner").get(0).getAsJsonObject();var metadata=head.deepCopy();metadata.remove("children");var groups=new JsonArray();groups.add(metadata);o.add("groups",groups);head.remove("name");head.remove("origin");assertEquals(1,parse(o).mesh().bones()[1].surfaces().length);
 }
 @Test void refusesRemoteTexturesAndUnboundedData()throws Exception {
  var o=model();o.getAsJsonArray("textures").get(0).getAsJsonObject().addProperty("source","https://invalid.test/skin.png");assertThrows(IllegalArgumentException.class,()->parse(o));
  var outside=model();outside.getAsJsonArray("elements").get(0).getAsJsonObject().add("to",JsonParser.parseString("[1000,1000,1000]"));assertThrows(IllegalArgumentException.class,()->parse(outside));
  assertThrows(IllegalArgumentException.class,()->BlockbenchModel.parse("../../bad",new byte[0]));
 }
 @Test void cubeRotationAndHiddenElementsAreRespected()throws Exception {
  var o=model();o.getAsJsonArray("outliner").get(0).getAsJsonObject().add("rotation",JsonParser.parseString("[0,90,0]"));var r=parse(o);for(float f:r.mesh().bones()[1].surfaces()[0].vertices())assertTrue(Float.isFinite(f));
  o.getAsJsonArray("outliner").get(0).getAsJsonObject().addProperty("visibility",false);assertThrows(IllegalArgumentException.class,()->parse(o));
 }
 @Test void bundledJennyAndMimiAreFiniteTexturedAndBounded(){
  for(String name:new String[]{"JENNY","MIMI_TYPH"}){var mesh=SkinMesh.get(name);assertNotNull(mesh,name);assertTrue(mesh.bones()[0].surfaces().length>0,"Torso was incorrectly assigned to an arm: "+name);if(name.equals("JENNY"))for(int arm:new int[]{2,3})for(var surface:mesh.bones()[arm].surfaces())for(int i=1;i<surface.vertices().length;i+=8)assertTrue(surface.vertices()[i]>-.1f&&surface.vertices()[i]<1f,"Arm geometry must stay below the head");int count=0;for(var b:mesh.bones())for(var s:b.surfaces()){count+=s.vertices().length/8;for(float f:s.vertices())assertTrue(Float.isFinite(f)&&Math.abs(f)<=8);}assertTrue(count>10000&&count<100000);}
 }
}
