package ru.bloodhelper.client.modules;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.*;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import ru.bloodhelper.client.BloodHelperClient;
import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Local-only capabilities: server-provided custom chat events can never open/copy a file. */
public final class ScreenshotActions {
    public static final Identifier EVENT=Identifier.fromNamespaceAndPath("bloodhelper","screenshot_action");
    private record Action(Path file, String kind) {}
    private static final IdentityHashMap<ClickEvent,Action> ACTIONS=new IdentityHashMap<>();
    private static final ArrayDeque<ClickEvent> ORDER=new ArrayDeque<>();
    private static final AtomicBoolean COPYING=new AtomicBoolean();
    private ScreenshotActions() {}
    public static Consumer<Component> decorate(Consumer<Component> original) {
        return message -> {
            if(!BloodHelperClient.config().screenshotActions){original.accept(message);return;}
            Path file=findSavedFile(message);
            if(file==null){original.accept(message);return;}
            Minecraft.getInstance().execute(()->{
                original.accept(message.copy().append(Component.literal("\n")).append(buttons(file)));
            });
        };
    }
    private static Path findSavedFile(Component message) {
        if(!(message.getContents() instanceof TranslatableContents text)||!text.getKey().equals("screenshot.success"))return null;
        for(Object arg:text.getArgs())if(arg instanceof Component component && component.getStyle().getClickEvent() instanceof ClickEvent.OpenFile open) {
            try{return allowed(Path.of(open.path()));}catch(Exception ignored){return null;}
        }
        return null;
    }
    static Path allowed(Path file)throws java.io.IOException {
        Path root=Minecraft.getInstance().gameDirectory.toPath().resolve("screenshots").toRealPath();
        Path normalized=file.toAbsolutePath().normalize();
        if(!normalized.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")
                ||Files.isSymbolicLink(normalized)||!Files.isRegularFile(normalized,LinkOption.NOFOLLOW_LINKS))throw new java.io.IOException("Invalid screenshot");
        Path real=normalized.toRealPath();
        if(!real.startsWith(root))throw new java.io.IOException("Outside screenshot directory");return real;
    }
    public static Component buttons(Path file) {
        var line=Component.empty();
        add(line,file,"copy",tr("Скопировать","Copy"));
        add(line,file,"crop",tr("Обрезать","Crop"));add(line,file,"redact",tr("Замазать","Redact"));
        add(line,file,"arrow",tr("Стрелка","Arrow"));
        return line;
    }
    private static void add(MutableComponent line,Path file,String kind,String label) {
        ClickEvent event=new ClickEvent.Custom(EVENT,Optional.empty());
        ACTIONS.put(event,new Action(file,kind));ORDER.add(event);
        while(ORDER.size()>512)ACTIONS.remove(ORDER.removeFirst());
        line.append(Component.literal("["+label+"] ").withStyle(style->style.withColor(0x8AE0C0).withClickEvent(event)));
    }
    public static boolean clicked(Style style,boolean insertion,Screen parent) {
        if(style==null||!(style.getClickEvent() instanceof ClickEvent.Custom event)||!EVENT.equals(event.id()))return false;
        if(insertion)return true;
        var action=ACTIONS.get(event);
        if(action==null||!BloodHelperClient.config().screenshotActions)return true;
        try {
            Path file=allowed(action.file);
            if(action.kind.equals("copy"))copyFile(file);
            else Minecraft.getInstance().gui.setScreen(new ScreenshotEditorScreen(parent,file,switch(action.kind){
                case "redact"->ScreenshotImages.Tool.REDACT;case "arrow"->ScreenshotImages.Tool.ARROW;default->ScreenshotImages.Tool.CROP;}));
        } catch(Exception failure){message(tr("Не удалось открыть скриншот","Could not open screenshot"));}
        return true;
    }
    public static void copyFile(Path file) {
        if(!COPYING.compareAndSet(false,true))return;
        Util.ioPool().execute(()->{
            try {ImageClipboard.copy(ScreenshotImages.read(allowed(file)));message(tr("Изображение скопировано в буфер обмена","Image copied to clipboard"));}
            catch(Exception failure){message(tr("Не удалось скопировать изображение","Could not copy image"));}
            finally{COPYING.set(false);}
        });
    }
    public static void message(String text) {Minecraft.getInstance().execute(()->Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(Component.literal(text)));}
    public static void saved(Path file) {
        Minecraft.getInstance().execute(()->Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(
                Component.literal(tr("Сохранено: ","Saved: ")+file.getFileName()+"\n").append(buttons(file))));
    }
}
