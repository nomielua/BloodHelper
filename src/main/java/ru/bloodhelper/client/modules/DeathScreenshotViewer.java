package ru.bloodhelper.client.modules;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.util.UUID;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

import static ru.bloodhelper.client.hud.HudStyle.tr;

/** One bounded preview texture; both native pixels and GPU storage are released when the view closes. */
public final class DeathScreenshotViewer extends ModuleDetailScreen {
    private final String filename;
    private final Identifier texture = Identifier.fromNamespaceAndPath("bloodhelper", "death_preview/" + UUID.randomUUID());
    private int generation, imageWidth, imageHeight;
    private boolean ready, loading, failed;
    @Override protected int preferredPanelHeight() { return ready && !StreamerMode.enabled() ? 410 : 194; }

    public DeathScreenshotViewer(Screen parent, String filename) {
        super(parent, tr("Скриншот смерти", "Death Screenshot")); this.filename = filename;
    }
    @Override protected void init() { load(); }
    private void load() {
        if (StreamerMode.enabled() || ready || loading) return;
        int token = ++generation;
        loading = true; failed = false;
        var client = minecraft;
        var gameDirectory = client.gameDirectory.toPath();
        Util.ioPool().execute(() -> {
            NativeImage preview = null;
            try {
                var path = DeathScreenshotFiles.readable(gameDirectory, filename);
                try (var stream = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS); var original = NativeImage.read(stream)) {
                    double factor = Math.min(1, Math.min(1600.0 / original.getWidth(), 900.0 / original.getHeight()));
                    int w = Math.max(1, (int)Math.round(original.getWidth() * factor));
                    int h = Math.max(1, (int)Math.round(original.getHeight() * factor));
                    preview = new NativeImage(w, h, false);
                    original.resizeSubRectTo(0, 0, original.getWidth(), original.getHeight(), preview);
                }
            } catch (Exception ignored) {
                if (preview != null) preview.close();
                preview = null;
            }
            NativeImage result = preview;
            client.execute(() -> {
                if (token != generation) { if (result != null) result.close(); return; }
                loading = false;
                if (result == null) { failed = true; return; }
                try {
                    imageWidth = result.getWidth(); imageHeight = result.getHeight();
                    client.getTextureManager().register(texture, new PreviewTexture(result));
                    ready = true;
                } catch (RuntimeException error) { result.close(); failed = true; }
            });
        });
    }
    @Override public void removed() {
        generation++; loading = false;
        if (ready) { minecraft.getTextureManager().release(texture); ready = false; }
    }
    private void openOriginal() {
        if (StreamerMode.enabled()) return;
        var gameDirectory = minecraft.gameDirectory.toPath();
        Util.ioPool().execute(() -> {
            try {
                var file = DeathScreenshotFiles.readable(gameDirectory, filename);
                minecraft.execute(() -> { if (!StreamerMode.enabled()) org.lwjgl.sdl.SDLMisc.SDL_OpenURL(file.toUri().toString()); });
            }
            catch (Exception ignored) { minecraft.execute(() -> failed = true); }
        });
    }

    @Override protected void renderPanel(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        frame(g, tr("Скриншот смерти", "Death Screenshot"), mouseX, mouseY);
        if (StreamerMode.enabled()) {
            String label = tr("Изображение скрыто в Streamer Mode: на старом скриншоте могут остаться чат, координаты и ники.",
                    "Image hidden by Streamer Mode: an older screenshot may contain chat, coordinates and player names.");
            int y = bodyTop + 20;
            for (String line : wrap(label, panelWidth - 40)) { text(g, line, left + 20, y, MUTED); y += 16; }
            footer(g, tr("Отключи Streamer Mode, чтобы посмотреть изображение", "Disable Streamer Mode to view the image"));
            return;
        }
        if (!ready && !loading && !failed) load();
        button(g, left + 14, top + 47, 138, tr("Открыть оригинал", "Open original"), mouseX, mouseY, this::openOriginal);
        if (failed) button(g, left + 160, top + 47, 94, tr("Повторить", "Retry"), mouseX, mouseY, this::load);
        bodyTop = top + 80;
        if (ready) {
            float factor = Math.min((panelWidth - 28f) / imageWidth, Math.max(1f, bodyBottom - bodyTop) / imageHeight);
            int w = Math.max(1, Math.round(imageWidth * factor)), h = Math.max(1, Math.round(imageHeight * factor));
            int x = left + (panelWidth - w) / 2, y = bodyTop + (bodyBottom - bodyTop - h) / 2;
            g.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, w, h, imageWidth, imageHeight, imageWidth, imageHeight);
        } else {
            var capture = DeathScreenshotModule.lastCapture();
            boolean saving = capture != null && capture.filename().equals(filename) && capture.state() == DeathScreenshotModule.State.SAVING;
            String label = saving ? tr("Изображение ещё сохраняется. Нажми «Повторить» через секунду.",
                    "The image is still saving. Press Retry in a moment.")
                    : loading ? tr("Загрузка изображения…", "Loading the image…")
                    : tr("Изображение отсутствует или не удалось его прочитать.", "The image is missing or could not be read.");
            int y = bodyTop + 20;
            for (String line : wrap(label, panelWidth - 40)) { text(g, line, left + 20, y, MUTED); y += 16; }
        }
        footer(g, tr("Локальный PNG · Без отправки на сервер", "Local PNG · Never uploaded"));
    }
    private static final class PreviewTexture extends DynamicTexture {
        private PreviewTexture(NativeImage image) {
            super(() -> "BloodHelper death screenshot preview", image);
            sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }
}
