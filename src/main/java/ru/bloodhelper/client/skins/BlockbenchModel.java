package ru.bloodhelper.client.skins;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Data-only Blockbench import. No scripts, remote textures or local file references. */
public final class BlockbenchModel {
    public record Result(SkinMesh mesh, List<byte[]> textures) {}
    public static final int MAX_BYTES=8*1024*1024;
    private final JsonObject model;
    private final String id;
    private final List<byte[]> images=new ArrayList<>();
    private final Map<String,JsonObject> elements=new LinkedHashMap<>();
    private final Map<String,JsonObject> groups=new HashMap<>();
    private final Set<String> visited=new HashSet<>();
    private final List<List<List<Float>>> surfaces=new ArrayList<>();
    private final Vector3f[] pivots={new Vector3f(0,.75f,0),new Vector3f(),new Vector3f(5/16f,2/16f,0),new Vector3f(-5/16f,2/16f,0),new Vector3f(1.9f/16,.75f,0),new Vector3f(-1.9f/16,.75f,0)};
    private int vertices;
    private float uvWidth,uvHeight;
    private BlockbenchModel(String id,byte[] bytes){
        if(!id.matches("CUSTOM_[a-f0-9]{64}")||bytes.length>MAX_BYTES)throw new IllegalArgumentException("Invalid custom model");
        this.id=id;model=JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject();
    }
    public static Result parse(String id,byte[] bytes){return new BlockbenchModel(id,bytes).parse();}
    private Result parse(){
        var textures=model.getAsJsonArray("textures");
        if(textures==null||textures.isEmpty()||textures.size()>4)throw new IllegalArgumentException("Use one to four embedded PNG textures");
        for(var value:textures){
            String data=value.getAsJsonObject().get("source").getAsString();
            if(!data.startsWith("data:image/png;base64,")||data.length()>1_400_000)throw new IllegalArgumentException("Embed PNG textures inside the bbmodel");
            byte[] png=Base64.getDecoder().decode(data.substring(22));
            if(png.length<24||png.length>1024*1024||png[0]!=(byte)137||png[1]!=80||png[2]!=78||png[3]!=71)throw new IllegalArgumentException("Invalid PNG texture");
            var header=java.nio.ByteBuffer.wrap(png);int w=header.getInt(16),h=header.getInt(20);
            if(w<1||w>512||h<1||h>512)throw new IllegalArgumentException("Maximum texture size is 512 x 512");
            images.add(png);
        }
        JsonObject resolution=model.has("resolution")?model.getAsJsonObject("resolution"):new JsonObject();
        uvWidth=positive(resolution,"width",16);uvHeight=positive(resolution,"height",16);
        var source=model.getAsJsonArray("elements");
        if(source==null||source.isEmpty()||source.size()>1024)throw new IllegalArgumentException("Use 1 to 1024 model elements");
        for(var value:source){var e=value.getAsJsonObject();String uuid=e.get("uuid").getAsString();if(uuid.length()>80||elements.put(uuid,e)!=null)throw new IllegalArgumentException("Duplicate model element");}
        for(int b=0;b<6;b++){List<List<Float>> materials=new ArrayList<>();for(int m=0;m<images.size();m++)materials.add(new ArrayList<>());surfaces.add(materials);}
        if(model.has("groups")){var sourceGroups=model.getAsJsonArray("groups");if(sourceGroups.size()>2048)throw new IllegalArgumentException("Too many model groups");for(var item:sourceGroups){var group=item.getAsJsonObject();groups.put(group.get("uuid").getAsString(),group);}}
        if(model.has("outliner"))walk(model.getAsJsonArray("outliner"),new Matrix4f(),0,0,true);
        for(String uuid:elements.keySet())if(!visited.contains(uuid))element(uuid,new Matrix4f(),0,true);
        if(vertices==0)throw new IllegalArgumentException("Model has no textured faces");
        SkinMesh.Bone[] bones=new SkinMesh.Bone[6];
        for(int b=0;b<6;b++){
            List<SkinMesh.Surface> list=new ArrayList<>();
            for(int m=0;m<images.size();m++){
                var data=surfaces.get(b).get(m);if(data.isEmpty())continue;
                float[] array=new float[data.size()];for(int i=0;i<array.length;i++)array[i]=data.get(i);
                list.add(new SkinMesh.Surface(m,array));
            }
            var p=pivots[b];bones[b]=new SkinMesh.Bone(p.x,p.y,p.z,list.toArray(SkinMesh.Surface[]::new));
        }
        String[] paths=new String[images.size()];
        for(int i=0;i<paths.length;i++)paths[i]="textures/skins/custom_"+id.substring(7)+"_"+i+".png";
        return new Result(new SkinMesh(bones,paths),List.copyOf(images));
    }
    private void walk(JsonArray nodes,Matrix4f parent,int bone,int depth,boolean visible){
        if(depth>32||nodes.size()>2048)throw new IllegalArgumentException("Model hierarchy too deep");
        for(var node:nodes){
            if(node.isJsonPrimitive()){element(node.getAsString(),parent,bone,visible);continue;}
            var group=node.getAsJsonObject().deepCopy();
            if(group.has("uuid")&&groups.containsKey(group.get("uuid").getAsString())){var template=groups.get(group.get("uuid").getAsString());for(var field:template.entrySet())if(!group.has(field.getKey()))group.add(field.getKey(),field.getValue());}
            int selected=bone(group.has("name")?group.get("name").getAsString():"",bone);
            var matrix=transform(parent,group);
            if(selected!=bone&&group.has("origin"))pivots[selected]=position(matrix,new Vector3f(vector(group,"origin")));
            if(group.has("children"))walk(group.getAsJsonArray("children"),matrix,selected,depth+1,visible&&flag(group,"visibility")&&flag(group,"export"));
        }
    }
    private void element(String uuid,Matrix4f parent,int bone,boolean visible){
        JsonObject e=elements.get(uuid);if(e==null||!visited.add(uuid))return;
        if(!visible||!flag(e,"visibility")||!flag(e,"export"))return;
        Matrix4f matrix=transform(parent,e);String type=e.has("type")?e.get("type").getAsString():"cube";
        JsonObject faces=e.getAsJsonObject("faces");if(faces==null)return;
        if(type.equals("mesh")){
            JsonObject points=e.getAsJsonObject("vertices");if(points==null||points.size()>8192)throw new IllegalArgumentException("Invalid mesh vertices");
            Vector3f origin=vector(e,"origin");
            for(var entry:faces.entrySet()){
                var face=entry.getValue().getAsJsonObject();int material=material(face);if(material<0)continue;
                JsonArray keys=face.getAsJsonArray("vertices");JsonObject uv=face.getAsJsonObject("uv");
                if(keys==null||keys.size()<3||keys.size()>64||uv==null)throw new IllegalArgumentException("Invalid mesh face");
                for(int i=1;i<keys.size()-1;i++){
                    String[] names={keys.get(0).getAsString(),keys.get(i).getAsString(),keys.get(i+1).getAsString(),keys.get(i+1).getAsString()};
                    Vector3f[] v=new Vector3f[4];float[][] u=new float[4][];
                    for(int k=0;k<4;k++){v[k]=position(matrix,array(points.getAsJsonArray(names[k])).add(origin));u[k]=uv(uv.getAsJsonArray(names[k]));}
                    emit(bone,material,v,u);
                }
            }
        }else if(type.equals("cube")){
            Vector3f a=vector(e,"from"),b=vector(e,"to");float inflate=e.has("inflate")?finite(e.get("inflate").getAsFloat()):0;
            a.sub(inflate,inflate,inflate);b.add(inflate,inflate,inflate);
            for(var entry:faces.entrySet()){
                var face=entry.getValue().getAsJsonObject();int material=material(face);if(material<0)continue;
                float x=a.x,y=a.y,z=a.z,X=b.x,Y=b.y,Z=b.z;
                float[][] points=switch(entry.getKey()){
                    case "north"->new float[][]{{X,y,z},{x,y,z},{x,Y,z},{X,Y,z}};
                    case "south"->new float[][]{{x,y,Z},{X,y,Z},{X,Y,Z},{x,Y,Z}};
                    case "west"->new float[][]{{x,y,z},{x,y,Z},{x,Y,Z},{x,Y,z}};
                    case "east"->new float[][]{{X,y,Z},{X,y,z},{X,Y,z},{X,Y,Z}};
                    case "up"->new float[][]{{x,Y,Z},{X,Y,Z},{X,Y,z},{x,Y,z}};
                    case "down"->new float[][]{{x,y,z},{X,y,z},{X,y,Z},{x,y,Z}};
                    default->throw new IllegalArgumentException("Unknown cube face");};
                var rect=face.getAsJsonArray("uv");if(rect==null||rect.size()!=4)throw new IllegalArgumentException("Missing cube face UV");
                float u0=finite(rect.get(0).getAsFloat())/uvWidth,v0=finite(rect.get(1).getAsFloat())/uvHeight,u1=finite(rect.get(2).getAsFloat())/uvWidth,v1=finite(rect.get(3).getAsFloat())/uvHeight;
                float[][] uv={{u0,v1},{u1,v1},{u1,v0},{u0,v0}},rotated=new float[4][];int rotation=face.has("rotation")?Math.floorMod(face.get("rotation").getAsInt()/90,4):0;
                Vector3f[] v=new Vector3f[4];for(int i=0;i<4;i++){v[i]=position(matrix,new Vector3f(points[i]));rotated[i]=uv[(i+rotation)%4];}
                emit(bone,material,v,rotated);
            }
        }else throw new IllegalArgumentException("Only cube and mesh elements are supported");
    }
    private void emit(int bone,int material,Vector3f[] v,float[][] uv){
        if((vertices+=4)>65536)throw new IllegalArgumentException("Custom model exceeds 65536 vertices");
        Vector3f normal=new Vector3f(v[1]).sub(v[0]).cross(new Vector3f(v[2]).sub(v[0]));
        if(normal.lengthSquared()<1e-10f)return;normal.normalize();var list=surfaces.get(bone).get(material);
        for(int i=0;i<4;i++){for(float n:new float[]{v[i].x,v[i].y,v[i].z,normal.x,normal.y,normal.z,uv[i][0],uv[i][1]}){if(!Float.isFinite(n)||Math.abs(n)>8)throw new IllegalArgumentException("Model extends outside supported bounds");list.add(n);}}
    }
    private int material(JsonObject face){
        if(!face.has("texture")||face.get("texture").isJsonNull())return -1;
        String s=face.get("texture").getAsString();if(s.startsWith("#"))s=s.substring(1);
        int value=Integer.parseInt(s);if(value<0||value>=images.size())throw new IllegalArgumentException("Invalid texture index");return value;
    }
    private float[] uv(JsonArray a){if(a==null||a.size()!=2)throw new IllegalArgumentException("Invalid mesh UV");return new float[]{finite(a.get(0).getAsFloat())/uvWidth,finite(a.get(1).getAsFloat())/uvHeight};}
    private static Matrix4f transform(Matrix4f parent,JsonObject o){
        Vector3f origin=vector(o,"origin"),r=vector(o,"rotation");
        return new Matrix4f(parent).translate(origin).rotateZYX((float)Math.toRadians(r.z),(float)Math.toRadians(r.y),(float)Math.toRadians(r.x)).translate(-origin.x,-origin.y,-origin.z);
    }
    private static Vector3f position(Matrix4f transform,Vector3f point){transform.transformPosition(point);return point.set(point.x/16,1.5f-point.y/16,point.z/16);}
    private static Vector3f vector(JsonObject o,String key){return o.has(key)?array(o.getAsJsonArray(key)):new Vector3f();}
    private static Vector3f array(JsonArray a){if(a==null||a.size()!=3)throw new IllegalArgumentException("Invalid position");return new Vector3f(finite(a.get(0).getAsFloat()),finite(a.get(1).getAsFloat()),finite(a.get(2).getAsFloat()));}
    private static float finite(float f){if(!Float.isFinite(f)||Math.abs(f)>4096)throw new IllegalArgumentException("Invalid numeric value");return f;}
    private static float positive(JsonObject o,String key,float fallback){float f=o.has(key)?finite(o.get(key).getAsFloat()):fallback;if(f<=0)throw new IllegalArgumentException("Invalid texture resolution");return f;}
    private static boolean flag(JsonObject o,String key){return !o.has(key)||o.get(key).getAsBoolean();}
    private static int bone(String name,int fallback){return switch(name.toLowerCase(Locale.ROOT).replaceAll("[^a-z]","")){
        case "body","torso","chest"->0;case "head"->1;case "leftarm","armleft"->2;case "rightarm","armright"->3;case "leftleg","legleft"->4;case "rightleg","legright"->5;default->fallback;};}
}
