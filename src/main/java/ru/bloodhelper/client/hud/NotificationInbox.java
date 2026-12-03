package ru.bloodhelper.client.hud;

import com.google.gson.Gson;
import java.nio.file.*;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Local bounded history, including notices received while snoozed or outside the game screen. */
public final class NotificationInbox {
    public record Entry(long time, String source, String title, String body, boolean read) {}
    private static final Gson JSON = new Gson();
    private static final int LIMIT = 200;
    private static final ScheduledExecutorService IO = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t=new Thread(r,"BloodHelper notification history");t.setDaemon(true);return t;
    });
    private record Write(Path path,String json) {}
    private static final AtomicReference<Write> PENDING = new AtomicReference<>();
    private static final AtomicBoolean SCHEDULED = new AtomicBoolean();
    private static final class Data { long snoozedUntil; List<Entry> entries=new ArrayList<>(); }
    private static Data data=new Data();
    private static Path file;
    private NotificationInbox() {}
    public static synchronized void initialize(Path directory) {
        file=directory.resolve("notification-history.json");data=new Data();
        try {
            if(Files.isRegularFile(file)&&Files.size(file)<=512_000) {
                Data loaded=JSON.fromJson(Files.readString(file),Data.class);
                if(loaded!=null&&loaded.entries!=null) {
                    data.snoozedUntil=Math.min(loaded.snoozedUntil,System.currentTimeMillis()+86_400_000L);
                    for(Entry e:loaded.entries) if(e!=null&&e.time>0&&e.source!=null&&e.title!=null&&e.body!=null)
                        data.entries.add(new Entry(e.time,clean(e.source,80),clean(e.title,160),clean(e.body,2048),e.read));
                    trim();
                }
            }
        } catch(Exception e) { org.slf4j.LoggerFactory.getLogger("BloodHelper").warn("Cannot read notification history",e); }
    }
    public static synchronized void record(String source,String title,String body) {
        if(title==null&&body==null)return;
        data.entries.add(new Entry(System.currentTimeMillis(),clean(source,80),clean(title,160),clean(body,2048),false));trim();save();
    }
    private static String clean(String value,int limit){if(value==null)return "";return value.length()<=limit?value:value.substring(0,limit);}
    private static void trim(){if(data.entries.size()>LIMIT)data.entries=new ArrayList<>(data.entries.subList(data.entries.size()-LIMIT,data.entries.size()));}
    public static synchronized List<Entry> entries(){var copy=new ArrayList<>(data.entries);Collections.reverse(copy);return List.copyOf(copy);}
    public static synchronized long unread(){return data.entries.stream().filter(e->!e.read).count();}
    public static synchronized boolean snoozed(){return data.snoozedUntil>System.currentTimeMillis();}
    public static synchronized long snoozedUntil(){return data.snoozedUntil;}
    public static synchronized void snooze(int minutes){data.snoozedUntil=minutes<=0?0:System.currentTimeMillis()+Math.min(1440,minutes)*60_000L;save();}
    public static synchronized void markRead(){data.entries=data.entries.stream().map(e->new Entry(e.time,e.source,e.title,e.body,true)).collect(java.util.stream.Collectors.toCollection(ArrayList::new));save();}
    public static synchronized void clear(){data.entries.clear();save();}
    private static void save(){
        if(file==null)return;
        PENDING.set(new Write(file,JSON.toJson(data)));
        if(SCHEDULED.compareAndSet(false,true))IO.schedule(NotificationInbox::flush,750,TimeUnit.MILLISECONDS);
    }
    public static void flush(){
        try {
            Write write;
            while((write=PENDING.getAndSet(null))!=null) {
                try {
                    Files.createDirectories(write.path.getParent());Path temp=Files.createTempFile(write.path.getParent(),"inbox-",".tmp");
                    try { Files.writeString(temp,write.json);try{Files.move(temp,write.path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
                        catch(AtomicMoveNotSupportedException e){Files.move(temp,write.path,StandardCopyOption.REPLACE_EXISTING);} }
                    finally{Files.deleteIfExists(temp);}
                }catch(IOException e){org.slf4j.LoggerFactory.getLogger("BloodHelper").warn("Cannot save notification history",e);}
            }
        }finally{SCHEDULED.set(false);if(PENDING.get()!=null&&SCHEDULED.compareAndSet(false,true))IO.schedule(NotificationInbox::flush,750,TimeUnit.MILLISECONDS);}
    }
}
