package ru.bloodhelper.client.community;

import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import ru.bloodhelper.client.hud.NotificationInbox;

/** Plain text only. Worker-owned disk cache; immutable snapshots for rendering. */
public final class CommunityFeed {
    public record Message(long id,String title,String body) {}
    public record Panel(String title,String body) {}
    private static volatile Panel mainMenu;
    private static volatile List<Message> messages=List.of();
    private static long lastSeen;
    private static Path cache;
    private CommunityFeed() {}
    public static void initialize(Path directory) {
        cache=directory.resolve("community-cache.json");
        try { if(Files.isRegularFile(cache)&&Files.size(cache)<256_000) {
            JsonObject value=JsonParser.parseString(Files.readString(cache)).getAsJsonObject();
            lastSeen=Math.max(0,value.get("lastSeen").getAsLong());
            mainMenu=panel(value.get("mainMenu"));
        }}catch(Exception ignored){}
    }
    private static String text(JsonObject value,String key,int max) {
        JsonElement e=value.get(key);if(e==null||!e.isJsonPrimitive()||!e.getAsJsonPrimitive().isString())throw new IllegalArgumentException("Invalid message text");
        String s=e.getAsString();if(s.length()>max)throw new IllegalArgumentException("Message too long");return s;
    }
    private static Panel panel(JsonElement value) {
        if(value==null||value.isJsonNull())return null;
        var o=value.getAsJsonObject();return new Panel(text(o,"title",120),text(o,"body",4000));
    }
    public static void accept(JsonObject value) throws java.io.IOException {
        if(value.get("schema").getAsInt()!=1)throw new IllegalArgumentException("Unsupported community schema");
        Panel title=panel(value.get("mainMenu"));
        var entries=value.getAsJsonArray("messages");if(entries==null||entries.size()>40)throw new IllegalArgumentException("Too many messages");
        List<Message> parsed=new ArrayList<>();
        long now=System.currentTimeMillis()/1000;
        for(var e:entries){var o=e.getAsJsonObject();long id=o.get("id").getAsLong();
            if(id<=0)throw new IllegalArgumentException("Invalid message id");
            Message m=new Message(id,text(o,"title",120),text(o,"body",4000));
            if(o.get("expires").getAsLong()>now)parsed.add(m);
        }
        long previousSeen=lastSeen;
        boolean titleChanged=!java.util.Objects.equals(mainMenu,title);
        parsed.sort(Comparator.comparingLong(Message::id));
        for(Message m:parsed)if(m.id>lastSeen){NotificationInbox.record("BloodHelper · объявление",m.title,m.body);lastSeen=m.id;}
        mainMenu=title;messages=List.copyOf(parsed);
        if(cache!=null&&(titleChanged||previousSeen!=lastSeen)){Files.createDirectories(cache.getParent());JsonObject save=new JsonObject();save.addProperty("lastSeen",lastSeen);
            save.add("mainMenu",new Gson().toJsonTree(title));Path tmp=Files.createTempFile(cache.getParent(),"community-",".tmp");
            try{Files.writeString(tmp,save.toString());try{Files.move(tmp,cache,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(tmp,cache,StandardCopyOption.REPLACE_EXISTING);}}finally{Files.deleteIfExists(tmp);}}
    }
    public static Panel mainMenu(){return mainMenu;}
    public static List<Message> messages(){return messages;}
}
