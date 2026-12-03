package ru.bloodhelper.client.music;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import ru.bloodhelper.client.BloodHelperClient;

/** Optional playback shortcuts. Minecraft Controls owns all bindings. */
public final class MusicControlBindings {
    private static KeyMapping toggle, previous, next, backward, forward, favorite;
    private MusicControlBindings() {}

    public static void register(KeyMapping.Category category) {
        toggle = register("music_toggle", category);
        previous = register("music_previous", category);
        next = register("music_next", category);
        backward = register("music_backward", category);
        forward = register("music_forward", category);
        favorite = register("music_favorite", category);
    }
    private static KeyMapping register(String name, KeyMapping.Category category) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.bloodhelper." + name,
                InputConstants.Type.KEYBOARD, InputConstants.UNKNOWN.getValue(), category));
    }
    public static void tick(Minecraft client) {
        // Drain even when disabled or typing, so ignored presses cannot fire later.
        boolean pause=consume(toggle), prev=consume(previous), skip=consume(next);
        int back=consumeCount(backward), ahead=consumeCount(forward);
        boolean save=consume(favorite);
        if (client.player == null || client.gui.screen() != null || !BloodHelperClient.config().music.enabled) return;
        MediaService media=BloodHelperClient.media();
        if (pause) media.playPause();
        if (prev) media.previous();
        if (skip) media.next();
        if (save && !prev && !skip) media.addFavorite(media.snapshot().trackToken());
        // A simultaneous track change makes the old timeline unsuitable for a seek.
        if (prev || skip || back == ahead) return;
        media.seekBy((ahead - back) * 10_000L);
    }
    private static boolean consume(KeyMapping key) {
        return consumeCount(key) > 0;
    }
    private static int consumeCount(KeyMapping key) {
        int presses=0;
        if(key!=null)while(key.consumeClick())presses=Math.min(16,presses+1);
        return presses;
    }
}
