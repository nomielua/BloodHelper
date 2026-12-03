package ru.bloodhelper.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import ru.bloodhelper.client.BloodHelperClient;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import ru.bloodhelper.client.config.NotificationSoundSettings;
import ru.bloodhelper.client.config.NotificationSoundSettings.Event;

public final class NotificationSounds {
    private static final AlertSoundGate GATE = new AlertSoundGate();
    private static Object connection, configuration;
    private NotificationSounds() {}

    public static void play(Minecraft client, float pitch, float volume) {
        play(client, Event.INVENTORY, pitch, volume);
    }

    public static void play(Minecraft client, Event event, float pitch, float volume) {
        if(NotificationInbox.snoozed()) return;
        var settings = BloodHelperClient.config().notificationSounds;
        volume = settings.volume(event, volume);
        if (volume <= 0) return;
        if (connection != client.getConnection() || configuration != BloodHelperClient.config()) {
            GATE.clear(); connection = client.getConnection(); configuration = BloodHelperClient.config();
        }
        if (GATE.acquire(Notifications.now())) emit(client, settings, event, pitch, volume);
    }

    /** Explicit settings preview works without enabling any module, but honors this event's mute. */
    public static void preview(Minecraft client, Event event) {
        if(NotificationInbox.snoozed()) return;
        var settings = BloodHelperClient.config().notificationSounds;
        var choice = settings.choice(event);
        if (!choice.silent && choice.volume > 0) emit(client, settings, event, 1, Math.clamp(choice.volume, 0, 100) / 100f, true);
    }
    private static void emit(Minecraft client, NotificationSoundSettings settings, Event event, float pitch, float volume) {
        emit(client, settings, event, pitch, volume, settings.enabled);
    }
    private static void emit(Minecraft client, NotificationSoundSettings settings, Event event, float pitch, float volume, boolean custom) {
        var sound = SoundEvents.UI_BUTTON_CLICK.value();
        if (custom) {
            var id = Identifier.tryParse(settings.choice(event).sound);
            if (id != null) sound = BuiltInRegistries.SOUND_EVENT.getOptional(id).orElse(sound);
        }
        client.getSoundManager().play(SimpleSoundInstance.forUI(sound, custom ? 1 : pitch, volume));
    }
}
