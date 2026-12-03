package ru.bloodhelper.client.modules;

import java.io.ByteArrayInputStream;
import java.util.concurrent.atomic.AtomicLong;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.gui.*;

/** One small screen-owned artist portrait; never reuses or replaces the playing song's artwork. */
final class MusicArtistArtwork implements AutoCloseable {
    private static final AtomicLong SEQUENCE = new AtomicLong();
    private final Identifier texture = Identifier.fromNamespaceAndPath("bloodhelper", "music-search/artist-" + SEQUENCE.incrementAndGet());
    private byte[] observed;
    private int width, height;
    private long loadedAt;
    void draw(GuiGraphicsExtractor g, byte[] bytes, String name, int x, int y, int size) {
        if (bytes != observed) {
            close(); observed = bytes;
            if (bytes != null) try {
                NativeImage image = NativeImage.read(new ByteArrayInputStream(bytes));
                if (image.getWidth() > 512 || image.getHeight() > 512) image.close();
                else {
                    width = image.getWidth(); height = image.getHeight(); loadedAt = System.nanoTime();
                    Minecraft.getInstance().getTextureManager().register(texture, new DynamicTexture(() -> "BloodHelper artist portrait", image));
                }
            } catch (Exception ignored) { width = height = 0; }
        }
        int background = ThemeColors.surface(0xFF292A32);
        UiDraw.rounded(g, x, y, size, size, 12, background);
        if (width > 0) {
            double fit = (size - 6.0) / Math.max(width, height);
            int w = Math.max(1, (int)(width * fit)), h = Math.max(1, (int)(height * fit));
            g.blit(RenderPipelines.GUI_TEXTURED, texture, x + (size - w) / 2, y + (size - h) / 2, 0, 0, w, h, width, height, width, height);
            double fade = BloodHelperClient.config().animations ? Math.clamp((System.nanoTime() - loadedAt) / 240_000_000.0, 0, 1) : 1;
            if (fade < 1) g.fill(x + 3, y + 3, x + size - 3, y + size - 3, UiDraw.alpha(background, (int)((1 - fade) * 255)));
        } else {
            String initial = name.isBlank() ? "♪" : name.substring(0, name.offsetByCodePoints(0, 1)).toUpperCase(java.util.Locale.ROOT);
            var font = CustomFont.medium();
            int textSize = Math.min(28, Math.max(10, size / 2));
            font.draw(g, initial, x + (size - font.width(initial, textSize)) / 2, y + (size - textSize - 4) / 2, textSize, ThemeColors.accent());
        }
    }
    @Override public void close() {
        if (width > 0) Minecraft.getInstance().getTextureManager().release(texture);
        width = height = 0; observed = null;
    }
}
