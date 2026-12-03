package ru.bloodhelper.client.skins;

import com.mojang.blaze3d.platform.NativeImage;
import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Local cosmetic files only. No network, remote catalog or asset downloads. */
public final class CustomModels {
    public record Descriptor(String id,String name,int bytes) {}
    private static volatile Map<String,Descriptor> catalog=Map.of();
    private static final Map<String,SkinMesh> loaded=new ConcurrentHashMap<>();
    private static final Set<String> pending=ConcurrentHashMap.newKeySet();
    private static final Map<String,Long> retryAt=new ConcurrentHashMap<>();
    private static final ExecutorService IO=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"BloodHelper local models");t.setDaemon(true);return t;});
    private static final AtomicBoolean started=new AtomicBoolean(),choosing=new AtomicBoolean();
    private static volatile String notice="";
    private CustomModels(){}
    public static boolean validId(String id){return id!=null&&id.matches("CUSTOM_[a-f0-9]{64}");}
    private static Path directory(){return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("bloodhelper/local-models");}
    public static void initialize(){
        if(!started.compareAndSet(false,true))return;
        IO.execute(()->{
            try{
                Files.createDirectories(directory());
                try(var files=Files.list(directory())){
                    for(Path path:files.filter(p->p.getFileName().toString().endsWith(".bbmodel")).sorted().limit(16).toList()){
                        try{importFile(path,false);}catch(Exception invalid){notice="Не удалось прочитать модель / Cannot read model";}
                    }
                }
            }catch(IOException error){notice="Папка моделей недоступна / Model folder unavailable";}
        });
    }
    public static String notice(){return notice;}
    public static List<Descriptor> available(){return List.copyOf(catalog.values());}
    public static String[] ids(){var result=new ArrayList<String>(List.of("RUDY","VERITI","JENNY","MIMI_TYPH"));result.addAll(catalog.keySet());return result.toArray(String[]::new);}
    public static String[] names(boolean ru){var result=new ArrayList<String>(List.of(ru?"Руди":"Rudy",ru?"Верити":"Verity","Jenny","Mimi Typh"));for(var item:catalog.values())result.add(item.name());return result.toArray(String[]::new);}
    public static SkinMesh get(String id){return validId(id)?loaded.get(id):null;}
    public static void choose(){
        if(!choosing.compareAndSet(false,true))return;
        Thread picker=new Thread(()->{
            try{
                javax.swing.SwingUtilities.invokeAndWait(()->{
                    var chooser=new javax.swing.JFileChooser();
                    chooser.setDialogTitle("BloodHelper · Blockbench");
                    chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Blockbench (.bbmodel)","bbmodel"));
                    if(chooser.showOpenDialog(null)==javax.swing.JFileChooser.APPROVE_OPTION){
                        Path path=chooser.getSelectedFile().toPath();
                        IO.execute(()->{try{importFile(path,true);}catch(Exception invalid){notice="Не удалось загрузить .bbmodel: проверь формат и встроенные PNG / Invalid model or embedded PNG";}});
                    }
                });
            }catch(Exception|LinkageError error){notice="Выбор файла недоступен / File picker unavailable";}
            finally{choosing.set(false);}
        },"BloodHelper model picker");picker.setDaemon(true);picker.start();
    }
    static void importFile(Path path,boolean select)throws Exception{
        if(!path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".bbmodel"))throw new IOException("Expected .bbmodel");
        byte[] bytes;
        try(var in=Files.newInputStream(path)){bytes=in.readNBytes(BlockbenchModel.MAX_BYTES+1);}
        if(bytes.length>BlockbenchModel.MAX_BYTES)throw new IOException("Model too large");
        String digest=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)),id="CUSTOM_"+digest;
        if(catalog.size()>=16&&!catalog.containsKey(id))throw new IOException("Maximum 16 local models");
        var result=BlockbenchModel.parse(id,bytes);
        Files.createDirectories(directory());Path target=directory().resolve(digest+".bbmodel");
        if(!path.toAbsolutePath().normalize().equals(target.toAbsolutePath().normalize())){
            Path tmp=Files.createTempFile(directory(),"import-",".tmp");
            try{Files.write(tmp,bytes);Files.move(tmp,target,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(tmp);}
        }
        String name=path.getFileName().toString().replaceFirst("(?i)\\.bbmodel$","");
        if(name.equals(digest))name="Model "+digest.substring(0,8);
        if(name.length()>60)name=name.substring(0,60);
        Map<String,Descriptor> next=new LinkedHashMap<>(catalog);next.put(id,new Descriptor(id,name,bytes.length));catalog=Collections.unmodifiableMap(next);
        install(id,result);
        if(select)Minecraft.getInstance().execute(()->{
            var settings=ru.bloodhelper.client.config.ConfigStore.get().skins;
            settings.character=id;settings.enabled=true;ru.bloodhelper.client.config.ConfigStore.requestSave();
        });
        notice="Модель загружена локально · видна только тебе / Local model · only visible to you";
    }
    public static void install(String id,BlockbenchModel.Result result) throws IOException {
        var images=new ArrayList<NativeImage>();
        try{
            for(byte[] png:result.textures()){
                NativeImage image=NativeImage.read(new ByteArrayInputStream(png));
                if(image.getWidth()>512||image.getHeight()>512){image.close();throw new IOException("Texture too large");}
                images.add(image);
            }
        }catch(Exception error){images.forEach(NativeImage::close);throw new IOException("Invalid custom texture",error);}
        Minecraft.getInstance().execute(()->{
            try{
                for(int i=0;i<images.size();i++){
                    Identifier texture=Identifier.fromNamespaceAndPath("bloodhelper",result.mesh().textures()[i]);
                    Minecraft.getInstance().getTextureManager().register(texture,new DynamicTexture(()->"BloodHelper custom costume",images.get(i)));
                }
                loaded.put(id,result.mesh());retryAt.remove(id);pending.remove(id);
            }catch(RuntimeException failure){images.forEach(NativeImage::close);pending.remove(id);retryAt.put(id,System.nanoTime()+30_000_000_000L);}
        });
    }
    public static void close(){IO.shutdownNow();}
}
