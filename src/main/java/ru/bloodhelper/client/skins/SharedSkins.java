package ru.bloodhelper.client.skins;

import com.google.gson.JsonObject;
import java.util.*;

/** Server provides only names of bundled, allowed models; no remote textures or code. */
public final class SharedSkins {
    private record Entry(String name,String model) {}
    private static volatile Map<UUID,Entry> entries=Map.of();
    private static volatile long received;
    public static volatile String selected="NONE";
    private SharedSkins() {}
    public static void accept(JsonObject value){
        var array=value.getAsJsonArray("entries");if(array==null||array.size()>256)throw new IllegalArgumentException("Invalid model roster");
        Map<UUID,Entry> parsed=new HashMap<>();
        for(var e:array){var o=e.getAsJsonObject();UUID id=UUID.fromString(o.get("uuid").getAsString());String name=o.get("name").getAsString(),model=o.get("model").getAsString();
            if(!name.matches("[A-Za-z0-9_]{3,16}")||!Set.of("RUDY","VERITI","JENNY","MIMI_TYPH").contains(model)||parsed.put(id,new Entry(name,model))!=null)throw new IllegalArgumentException("Invalid shared model");}
        entries=Map.copyOf(parsed);received=System.nanoTime();
    }
    public static String model(UUID uuid,String name){
        if(System.nanoTime()-received>180_000_000_000L)return "";
        Entry entry=entries.get(uuid);return entry!=null&&entry.name.equalsIgnoreCase(name)?entry.model:"";
    }
}
