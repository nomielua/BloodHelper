package ru.bloodhelper.client.gui;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.bloodhelper.client.config.ClientConfig;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.OptionalInt;

/**
 * Rounded, refractive GUI surfaces over the composed world and lower GUI layers.
 * Extraction reserves a texture; GuiRenderer copies the completed lower layers
 * between render passes. It never samples the texture being rendered into.
 */
public final class LiquidGlass {
    private static final Logger LOGGER = LoggerFactory.getLogger("BloodHelper/LiquidGlass");
    private static final Identifier SNAPSHOT = Identifier.fromNamespaceAndPath("bloodhelper", "dynamic/glass_background");
    private static final RenderPipeline HIGH = glassPipeline("high", 1, false);
    private static final RenderPipeline BALANCED = glassPipeline("balanced", 2, false);
    private static final RenderPipeline LOW = glassPipeline("low", 2, true);
    private static final RenderPipeline OVERLAY_HIGH = glassPipeline("overlay_high", 1, false);
    private static final RenderPipeline OVERLAY_BALANCED = glassPipeline("overlay_balanced", 2, false);
    private static final RenderPipeline OVERLAY_LOW = glassPipeline("overlay_low", 2, true);
    private static int capturedGuiKinds;
    private static final RenderPipeline BLUR_HORIZONTAL = blurPipeline("glass_blur_horizontal", true, false);
    private static final RenderPipeline BLUR_VERTICAL = blurPipeline("glass_blur_vertical", false, false);
    private static final RenderPipeline BLUR_HORIZONTAL_LOW = blurPipeline("glass_blur_horizontal_low", true, true);
    private static final RenderPipeline BLUR_VERTICAL_LOW = blurPipeline("glass_blur_vertical_low", false, true);
    private static RenderPipeline framePipeline;
    private static boolean frameLow;
    private static int frameBlurLevel;
    private static GuiGraphics capturedFrame;
    private static SnapshotTexture snapshot;
    private static boolean ready;
    private static boolean submittedGlass;
    private static boolean blurred;
    private static boolean reportedFailure;
    private static long retryAfter;
    private static long capturedFrames;
    private static long blurPasses, blurredPixels;
    private static int lastBlurWidth, lastBlurHeight;

    private LiquidGlass() {}

    /** May also be called explicitly before drawing a menu. Drawing calls it lazily. */
    public static void beginFrame(GuiGraphics graphics) {
        if (ReGlassCompat.installed()) { ready = false; return; }
        if (capturedFrame == graphics) return;
        capturedFrame = graphics;
        ready = false;
        blurred = false;
        lastBlurWidth = lastBlurHeight = 0;
        var quality = RenderQuality.settings();
        frameBlurLevel = quality.blurMipLevel();
        frameLow = !quality.dispersion();
        framePipeline = frameLow ? LOW : frameBlurLevel == 1 ? HIGH : BALANCED;
        Minecraft mc = Minecraft.getInstance();
        // Full GUI mode captures after the native panorama/background commands too.
        if ((mc.level == null && !ReGlassGui.active()) || !RenderSystem.isOnRenderThread() || System.nanoTime() < retryAfter) return;
        try {
            GpuTexture source = mc.getMainRenderTarget().getColorTexture();
            if (source == null || source.isClosed() || source.getWidth(0) < 2 || source.getHeight(0) < 2) return;
            if (!RenderSystem.getDevice().precompilePipeline(framePipeline).isValid()) {
                failed("Liquid Glass shader is unavailable; using matte surfaces", null);
                return;
            }
            if (snapshot == null || !snapshot.matches(source, frameBlurLevel)) {
                snapshot = new SnapshotTexture(source, frameBlurLevel);
                // TextureManager closes the previous GPU view/texture and owns this
                // one through resource reloads and final client shutdown.
                mc.getTextureManager().register(SNAPSHOT, snapshot);
            }
            // The texture view is stable during extraction; the GUI renderer fills it after lower layers.
            ready = true;
        } catch (RuntimeException exception) {
            failed("Unable to copy Liquid Glass background; using matte surfaces", exception);
        }
    }

    /** Draws glass when selected, or the matching matte surface when unavailable. */
    public static void surface(GuiGraphics graphics, int x, int y, int width, int height, int radius,
                               int tint, ClientConfig config) {
        surface(graphics, x, y, width, height, radius, tint, config, false);
    }

    /** A darker single-sheet material for menu chrome; nested cards should be local overlays. */
    public static void surfaceMenu(GuiGraphics graphics, int x, int y, int width, int height, int radius,
                                   int tint, ClientConfig config) {
        surface(graphics, x, y, width, height, radius, tint, config, true);
    }

    private static void surface(GuiGraphics graphics, int x, int y, int width, int height, int radius,
                                int tint, ClientConfig config, boolean menu) {
        if (width <= 0 || height <= 0 || tint >>> 24 == 0) return;
        if (SimpleHud.active()) {graphics.fill(x,y,x+width,y+height,tint);return;}
        if ("OUTLINE".equals(config.surfaceStyle)) {
            OutlineSurface.draw(graphics, x, y, width, height, radius, tint >>> 24, config, menu);
            return;
        }
        if ("LIQUID_GLASS".equals(config.surfaceStyle)
                && draw(graphics, x, y, width, height, radius,
                        menu ? tint : UiDraw.alpha(tint, (int)Math.round(255.0 * (tint >>> 24) / Math.max(1, config.backgroundAlpha))),
                        config.glassBlur, config.glassRefraction, menu,
                        menu ? 1 : config.backgroundAlpha / 255.0, config)) return;
        if ("LIQUID_GLASS".equals(config.surfaceStyle))
            tint = UiDraw.alpha(tint, (int)Math.round((tint >>> 24) * (menu ? .68 : .42)));
        UiDraw.rounded(graphics, x, y, width, height, radius, tint);
        int opacity = tint >>> 24;
        UiDraw.outline(graphics, x, y, width, height, radius,
                UiDraw.alpha(0xB6B9C2, opacity / ("LIQUID_GLASS".equals(config.surfaceStyle) ? 24 : 12)));
    }

    /**
     * Returns false when no world snapshot is available, so callers can use matte.
     * Normal GuiGraphics batching preserves transformed bounds and active scissors.
     */
    public static boolean draw(GuiGraphics graphics, int x, int y, int width, int height, int radius,
                               int tint, double blur, double refraction) {
        return draw(graphics, x, y, width, height, radius, tint, blur, refraction, false, 1, ru.bloodhelper.client.BloodHelperClient.config());
    }

    private static boolean draw(GuiGraphics graphics, int x, int y, int width, int height, int radius,
                                int tint, double blur, double refraction, boolean menu, double density, ClientConfig cfg) {
        if (width <= 0 || height <= 0 || width >= 4096 || height >= 4096 || tint >>> 24 == 0) return false;
        if (SimpleHud.active()) {graphics.fill(x,y,x+width,y+height,tint);return true;}
        if (ReGlassCompat.installed()) return ReGlassCompat.draw(graphics, x, y, width, height, radius, tint);
        beginFrame(graphics);
        if (!ready) return false;
        if (!blurred && blur > 0) {
            try {
                var horizontal = frameLow ? BLUR_HORIZONTAL_LOW : BLUR_HORIZONTAL;
                var vertical = frameLow ? BLUR_VERTICAL_LOW : BLUR_VERTICAL;
                if (!RenderSystem.getDevice().precompilePipeline(horizontal).isValid()
                        || !RenderSystem.getDevice().precompilePipeline(vertical).isValid()) {
                    ready = false;
                    failed("Liquid Glass blur shader is unavailable; using matte surfaces", null);
                    return false;
                }
                blurred = true;
            } catch (RuntimeException exception) {
                ready = false;
                failed("Unable to blur Liquid Glass background; using matte surfaces", exception);
                return false;
            }
        }
        int corner = Math.clamp(radius, 0, Math.min(63, Math.min(width, height) / 2));
        int softening = (int)Math.round(Math.clamp(Double.isFinite(blur) ? blur : 6, 0, 16));
        int bending = (int)Math.round(Math.clamp(Double.isFinite(refraction) ? refraction : 3, 0, 10) * 2);
        if (EmbeddedReGlass.active()) {
            // Values 21..31 are the embedded optical profile; 0..20 retain classic half-step refraction.
            bending = 21 + (int)Math.round(Math.clamp(Double.isFinite(refraction) ? refraction : 3,0,10));
            EmbeddedReGlass.recordDraw();
        }
        // This pipeline interprets UV0 as shape metadata, not sampler coordinates.
        // All four corners have the same absolute integer pair; the vertex shader
        // unpacks flat per-quad dimensions/effect settings before interpolation.
        // Integers stay exactly representable in float. Standard blit consequently
        // needs neither a mixin nor an extra uniform buffer for each HUD tile.
        int material = (int)Math.round(Math.clamp(density, 0, 1) * 31);
        int packedX = width + (corner + (menu ? 64 : 0) + material * 128) * 4096;
        int readability = !menu && cfg.hudAutoReadability ? ("LIGHT".equals(cfg.themeMode) ? 2 : 1) : 0;
        int packedY = height + (softening + bending * 32 + readability * 1024) * 4096;
        RenderPipeline panelPipeline = !menu && ru.bloodhelper.client.hud.HudRenderer.screenOverlay()
                ? frameLow ? OVERLAY_LOW : frameBlurLevel == 1 ? OVERLAY_HIGH : OVERLAY_BALANCED : framePipeline;
        submittedGlass = true;
        graphics.blit(panelPipeline, SNAPSHOT, x, y, -packedX, -packedY, width, height,
                packedX * 2, packedY * 2, 1, 1, tint);
        return true;
    }

    /** Diagnostic counter used by the isolated game smoke check. */
    public static void beginExtraction() {
        submittedGlass = false;
        ready = false;
        capturedFrame = null;
    }

    public static boolean hasGuiGlass() { return submittedGlass; }

    public static boolean isGlassPipeline(RenderPipeline pipeline) { return pipeline == HIGH || pipeline == BALANCED || pipeline == LOW || pipeline == OVERLAY_HIGH || pipeline == OVERLAY_BALANCED || pipeline == OVERLAY_LOW; }

    /** At execution time the target includes chat, containers and all lower GUI layers. */
    public static void beginGuiRange() { capturedGuiKinds = 0; }
    public static void captureGuiBackground(RenderPipeline pipeline) {
        int kind = pipeline == OVERLAY_HIGH || pipeline == OVERLAY_BALANCED || pipeline == OVERLAY_LOW ? 2 : 1;
        if ((capturedGuiKinds & kind) != 0) return;
        capturedGuiKinds |= kind;
        if (!ready || snapshot == null || System.nanoTime() < retryAfter) return;
        try {
            GpuTexture source = Minecraft.getInstance().getMainRenderTarget().getColorTexture();
            if (source == null || source.isClosed() || !snapshot.matches(source, frameBlurLevel)) return;
            RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(source, snapshot.getTexture(),
                    0, 0, 0, 0, 0, source.getWidth(0), source.getHeight(0));
            double amount = ru.bloodhelper.client.BloodHelperClient.config().glassBlur;
            snapshot.blur(Math.clamp(Double.isFinite(amount) ? amount : 6, 0, 16),
                    frameLow ? BLUR_HORIZONTAL_LOW : BLUR_HORIZONTAL, frameLow ? BLUR_VERTICAL_LOW : BLUR_VERTICAL);
            lastBlurWidth = snapshot.scratch.getWidth(0); lastBlurHeight = snapshot.scratch.getHeight(0);
            capturedFrames++; blurPasses += 2; RenderMetrics.capture();
            long pixels = 2L * snapshot.scratch.getWidth(0) * snapshot.scratch.getHeight(0);
            blurredPixels += pixels; RenderMetrics.blur(pixels);
        } catch (RuntimeException failure) { failed("Unable to capture composed GUI for Liquid Glass", failure); }
    }

    public static long capturedFrames() { return capturedFrames; }
    public static boolean hasCurrentSnapshot() { return ready; }
    public static long blurPasses() { return blurPasses; }
    public static long blurredPixels() { return blurredPixels; }
    public static int lastBlurWidth() { return lastBlurWidth; }
    public static int lastBlurHeight() { return lastBlurHeight; }

    private static void failed(String reason, RuntimeException exception) {
        retryAfter = System.nanoTime() + 5_000_000_000L;
        if (reportedFailure) return;
        reportedFailure = true;
        if (exception == null) LOGGER.warn(reason);
        else LOGGER.warn(reason, exception);
    }

    private static RenderPipeline glassPipeline(String quality, int mip, boolean low) {
        var builder = RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath("bloodhelper", "pipeline/liquid_glass_" + quality))
                .withVertexShader(Identifier.fromNamespaceAndPath("bloodhelper", "core/liquid_glass"))
                .withFragmentShader(Identifier.fromNamespaceAndPath("bloodhelper", "core/liquid_glass"))
                .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
                .withUniform("Projection", UniformType.UNIFORM_BUFFER)
                .withSampler("Sampler0")
                .withShaderDefine("GLASS_BLUR_LOD", mip)
                .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
                .withBlend(BlendFunction.TRANSLUCENT)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withDepthWrite(false).withCull(false);
        if (low) builder.withShaderDefine("GLASS_LOW");
        return builder.build();
    }

    private static RenderPipeline blurPipeline(String name, boolean horizontal, boolean low) {
        var builder = RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath("bloodhelper", "pipeline/" + name))
                .withVertexShader(Identifier.fromNamespaceAndPath("bloodhelper", "core/glass_blur"))
                .withFragmentShader(Identifier.fromNamespaceAndPath("bloodhelper", "core/glass_blur"))
                .withSampler("Sampler0")
                .withUniform("GlassBlur", UniformType.UNIFORM_BUFFER)
                .withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withDepthWrite(false).withCull(false).withoutBlend();
        if (horizontal) builder.withShaderDefine("HORIZONTAL");
        if (low) builder.withShaderDefine("BLUR_LOW");
        return builder.build();
    }

    private static final class SnapshotTexture extends AbstractTexture {
        private GpuTexture scratch;
        private GpuTextureView scratchView;
        private GpuTextureView rawView;
        private GpuTextureView blurredView;
        private GpuBuffer blurParameters;
        private final ByteBuffer blurValues = ByteBuffer.allocateDirect(16).order(ByteOrder.nativeOrder());
        private final int blurLevel;
        SnapshotTexture(GpuTexture source, int blurLevel) {
            this.blurLevel = blurLevel;
            texture = RenderSystem.getDevice().createTexture("BLOODHELPER glass background",
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT,
                    source.getFormat(), source.getWidth(0), source.getHeight(0), 1, blurLevel + 1);
            try {
                textureView = RenderSystem.getDevice().createTextureView(texture);
                rawView = RenderSystem.getDevice().createTextureView(texture, 0, 1);
                blurredView = RenderSystem.getDevice().createTextureView(texture, blurLevel, 1);
                scratch = RenderSystem.getDevice().createTexture("BLOODHELPER glass blur intermediate",
                        GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT,
                        source.getFormat(), Math.max(1, source.getWidth(0) >> blurLevel), Math.max(1, source.getHeight(0) >> blurLevel), 1, 1);
                scratchView = RenderSystem.getDevice().createTextureView(scratch);
                blurParameters = RenderSystem.getDevice().createBuffer(() -> "BLOODHELPER glass blur settings",
                        GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, 16);
                sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR, true);
            } catch (RuntimeException failure) {
                close();
                throw failure;
            }
        }

        void blur(double amount, RenderPipeline horizontal, RenderPipeline vertical) {
            // One separable blur per frame at the chosen resolution. Mip 0 stays
            // sharp, and explicit LOD samples the completed blur mip only.
            float pixels = (float)(amount * Minecraft.getInstance().getWindow().getGuiScale() * .5);
            blurValues.clear();
            blurValues.putFloat(pixels / texture.getWidth(0)).putFloat(pixels / texture.getHeight(0));
            blurValues.putFloat(0).putFloat(0).flip();
            var commands = RenderSystem.getDevice().createCommandEncoder();
            commands.writeToBuffer(blurParameters.slice(), blurValues);
            blurPass(rawView, scratchView, horizontal);
            // Read a different texture from the render target in both passes.
            blurPass(scratchView, blurredView, vertical);
        }

        private void blurPass(GpuTextureView source, GpuTextureView destination, RenderPipeline pipeline) {
            try (var pass = RenderSystem.getDevice().createCommandEncoder()
                    .createRenderPass(() -> "BLOODHELPER glass Gaussian blur", destination, OptionalInt.empty())) {
                pass.setPipeline(pipeline);
                pass.bindTexture("Sampler0", source, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
                pass.setUniform("GlassBlur", blurParameters);
                pass.draw(0, 3);
            }
        }

        @Override public void close() {
            if (rawView != null) { rawView.close(); rawView = null; }
            if (blurredView != null) { blurredView.close(); blurredView = null; }
            if (scratchView != null) { scratchView.close(); scratchView = null; }
            if (scratch != null) { scratch.close(); scratch = null; }
            if (blurParameters != null) { blurParameters.close(); blurParameters = null; }
            super.close();
        }

        boolean matches(GpuTexture source, int level) {
            return blurLevel == level && texture != null && !texture.isClosed() && texture.getFormat() == source.getFormat()
                    && texture.getWidth(0) == source.getWidth(0) && texture.getHeight(0) == source.getHeight(0);
        }
    }
}
