package ru.bloodhelper.client.modules;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.slf4j.LoggerFactory;
import ru.bloodhelper.client.BloodHelperClient;

import static ru.bloodhelper.client.hud.HudStyle.tr;

/** Copies one completed frame for an observed local death, then writes its PNG off the render thread. */
public final class DeathScreenshotModule {
    public enum State { SAVING, SAVED, FAILED }
    public record Capture(String filename, Instant time, State state) {}
    private static final DeathObservation<Boolean> OBSERVATION = new DeathObservation<>();
    private static final AtomicInteger WRITING = new AtomicInteger();
    private static final SystemToast.SystemToastId TOAST = new SystemToast.SystemToastId(5000);
    private static Object connection, level, deathPlayer;
    private static Capture currentDeath, lastCapture;
    private DeathScreenshotModule() {}

    public static void tick(Minecraft client) {
        if (connection != client.getConnection() || level != client.level) {
            reset(); connection = client.getConnection(); level = client.level;
        }
        if (!BloodHelperClient.config().deathScreenshot.enabled || connection == null || level == null || client.player == null) {
            OBSERVATION.reset(); currentDeath = null; deathPlayer = null; return;
        }
        boolean alive = client.player.isAlive() && !client.player.isDeadOrDying();
        if (alive) { currentDeath = null; deathPlayer = null; }
        if (OBSERVATION.sample(client.player, alive, alive ? Boolean.TRUE : null) != null) capture(client);
    }

    private static void capture(Minecraft client) {
        Instant instant = Instant.now();
        Capture requested = new Capture(DeathScreenshotFiles.filename(instant, UUID.randomUUID()), instant, State.SAVING);
        currentDeath = lastCapture = requested;
        deathPlayer = client.player;
        Object capturedConnection = client.getConnection();
        boolean notify = BloodHelperClient.config().deathScreenshot.notifySaved;
        Path gameDirectory = client.gameDirectory.toPath();
        // Bound outstanding native images if a server or a damaged disk causes rapid repeated deaths.
        if (WRITING.incrementAndGet() > 3) {
            WRITING.decrementAndGet();
            finish(client, requested, false, capturedConnection, notify);
            return;
        }
        try {
            Screenshot.takeScreenshot(client.gameRenderer.mainRenderTarget(), image -> {
                try {
                    Util.ioPool().execute(() -> {
                        boolean saved = false;
                        Path temporary = null;
                        try (image) {
                            Path folder = DeathScreenshotFiles.ensureDirectory(gameDirectory);
                            temporary = Files.createTempFile(folder, ".death-", ".tmp");
                            image.writeToFile(temporary);
                            // No replace-existing option: an existing image can never be overwritten.
                            Files.move(temporary, DeathScreenshotFiles.resolve(gameDirectory, requested.filename()));
                            saved = true;
                        } catch (Exception exception) {
                            LoggerFactory.getLogger(DeathScreenshotModule.class).warn("Could not save death screenshot", exception);
                        } finally {
                            if (temporary != null) try { Files.deleteIfExists(temporary); } catch (Exception ignored) {}
                            WRITING.decrementAndGet();
                        }
                        boolean success = saved;
                        client.execute(() -> finish(client, requested, success, capturedConnection, notify));
                    });
                } catch (RuntimeException rejected) {
                    image.close(); WRITING.decrementAndGet();
                    client.execute(() -> finish(client, requested, false, capturedConnection, notify));
                }
            });
        } catch (RuntimeException exception) {
            WRITING.decrementAndGet();
            LoggerFactory.getLogger(DeathScreenshotModule.class).warn("Could not capture death frame", exception);
            finish(client, requested, false, capturedConnection, notify);
        }
    }

    private static void finish(Minecraft client, Capture capture, boolean success, Object capturedConnection, boolean notify) {
        Capture completed = new Capture(capture.filename(), capture.time(), success ? State.SAVED : State.FAILED);
        if (lastCapture != null && lastCapture.filename().equals(capture.filename())) lastCapture = completed;
        if (currentDeath != null && currentDeath.filename().equals(capture.filename())) currentDeath = completed;
        if (notify && BloodHelperClient.config().deathScreenshot.enabled && client.getConnection() == capturedConnection) {
            SystemToast.addOrUpdate(client.gui.toastManager(), TOAST,
                    Component.literal(tr("Скриншот смерти", "Death Screenshot")),
                    Component.literal(success ? tr("Сохранён в локальной галерее", "Saved to the local gallery")
                            : tr("Не удалось сохранить изображение", "Could not save the image")));
        }
    }

    /** Read synchronously when creating the recap; worker completion never attaches to a different death. */
    static String fileForCurrentDeath(Object player) {
        return deathPlayer == player && currentDeath != null ? currentDeath.filename() : null;
    }
    public static Capture lastCapture() { return lastCapture; }
    public static Path directory() { return DeathScreenshotFiles.directory(Minecraft.getInstance().gameDirectory.toPath()); }
    public static void reset() { OBSERVATION.reset(); currentDeath = null; deathPlayer = null; }
    public static void openGallery(Screen parent) { Minecraft.getInstance().gui.setScreen(new DeathScreenshotGallery(parent)); }
    public static void openScreenshot(Screen parent, String filename) {
        if (DeathScreenshotFiles.owned(filename)) Minecraft.getInstance().gui.setScreen(new DeathScreenshotViewer(parent, filename));
    }
}
