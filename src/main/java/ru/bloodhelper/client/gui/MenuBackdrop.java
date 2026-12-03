package ru.bloodhelper.client.gui;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.bloodhelper.client.BloodHelperClient;

/** Blurs the completed world and HUD once, before the menu's native GUI stratum. */
public final class MenuBackdrop {
    private static final Logger LOGGER = LoggerFactory.getLogger("BloodHelper/MenuBackdrop");
    private static final Identifier TARGET = Identifier.fromNamespaceAndPath("bloodhelper", "dynamic/menu_backdrop");
    private static final RenderPipeline HORIZONTAL = pipeline("horizontal", true, false);
    private static final RenderPipeline VERTICAL = pipeline("vertical", false, false);
    private static final RenderPipeline HORIZONTAL_LOW = pipeline("horizontal_low", true, true);
    private static final RenderPipeline VERTICAL_LOW = pipeline("vertical_low", false, true);
    private static final RenderPipeline COMPOSITE = compositePipeline();
    private static GuiGraphics scheduledFrame;
    private static Screen scheduledScreen;
    private static Object scheduledWorld;
    private static double scheduledAmount;
    private static int scheduledMip;
    private static boolean scheduledLow, pending;
    private static BackdropTexture target;
    private static TextureManager targetOwner;
    private static long retryAfter, processedFrames, blurPasses, compositePasses, failureCount;
    private static boolean reportedFailure;

    private MenuBackdrop() { }

    public static boolean handlesScreen(Screen screen) {
        return screen instanceof BloodHelperScreen || screen instanceof BackgroundMenuScreen;
    }

    /** Only queues a barrier; reading the target here would miss the deferred HUD. */
    public static void render(GuiGraphics graphics) {
        if (ReGlassCompat.installed() || EmbeddedReGlass.active()) return;
        if (scheduledFrame == graphics) return;
        scheduledFrame = graphics;
        pending = false;
        var mc = Minecraft.getInstance();
        if (mc.level == null || !handlesScreen(mc.screen) || !RenderSystem.isOnRenderThread()) return;
        double amount = BloodHelperClient.config().glassBlur;
        if (!Double.isFinite(amount) || amount <= 0 || System.nanoTime() < retryAfter) return;
        var quality = RenderQuality.settings();
        scheduledScreen = mc.screen;
        scheduledWorld = mc.level;
        scheduledAmount = Math.clamp(amount, 0, 16);
        scheduledMip = quality.blurMipLevel();
        scheduledLow = !quality.dispersion();
        // Screen normally starts a fresh stratum already. Keep this helper safe
        // when called directly after HUD extraction as well.
        graphics.nextStratum();
        graphics.blurBeforeThisStratum();
        pending = true;
    }

    /** Clears an unconsumed barrier before another native render begins. */
    public static void beginFrame() { ReGlassCompat.beginFrame();
        ru.bloodhelper.client.hud.HeldCooldownWidget.clear();
        ru.bloodhelper.client.hud.WorldWaypoints.beginFrame();
        pending = false;
        scheduledFrame = null;
        scheduledScreen = null;
        scheduledWorld = null;
    }

    /**
     * Called at GameRenderer.processBlurEffect, after the native renderer has
     * executed the HUD draws. False leaves unrelated vanilla screens untouched.
     */
    public static boolean processBlur() {
        if (!pending) return false;
        pending = false;
        var mc = Minecraft.getInstance();
        // This barrier belongs to us even if an overlay changed the active screen
        // during extraction. Do not fall back to the expensive vanilla blur.
        if (mc.screen != scheduledScreen || mc.level != scheduledWorld || mc.level == null
                || !handlesScreen(mc.screen) || !RenderSystem.isOnRenderThread()
                || System.nanoTime() < retryAfter) return true;
        try {
            var main = mc.getMainRenderTarget();
            GpuTexture source = main.getColorTexture();
            GpuTextureView sourceView = main.getColorTextureView();
            if (source == null || source.isClosed() || sourceView == null || sourceView.isClosed()
                    || source.getWidth(0) < 2 || source.getHeight(0) < 2) return true;
            var horizontal = scheduledLow ? HORIZONTAL_LOW : HORIZONTAL;
            var vertical = scheduledLow ? VERTICAL_LOW : VERTICAL;
            if (!RenderSystem.getDevice().precompilePipeline(horizontal).isValid()
                    || !RenderSystem.getDevice().precompilePipeline(vertical).isValid()
                    || !RenderSystem.getDevice().precompilePipeline(COMPOSITE).isValid()) {
                failed("Menu blur shader is unavailable; keeping the HUD and world sharp", null);
                return true;
            }
            var manager = mc.getTextureManager();
            if (targetOwner != manager || target == null || !target.matches(source, scheduledMip)) {
                BackdropTexture replacement = new BackdropTexture(source, scheduledMip);
                try {
                    // The manager closes a replaced texture, and owns this one
                    // through reloads and shutdown. Closed targets rebuild lazily.
                    manager.register(TARGET, replacement);
                } catch (RuntimeException failure) {
                    replacement.close();
                    throw failure;
                }
                target = replacement;
                targetOwner = manager;
            }
            target.blur(source, sourceView, scheduledAmount, horizontal, vertical);
            processedFrames++;
            blurPasses += 2;
            compositePasses++;
            RenderMetrics.blur(2L * target.getTexture().getWidth(0) * target.getTexture().getHeight(0));
        } catch (RuntimeException failure) {
            failed("Unable to blur the menu backdrop; keeping the HUD and world sharp", failure);
        }
        return true;
    }

    public static long processedFrames() { return processedFrames; }
    public static long blurPasses() { return blurPasses; }
    public static long compositePasses() { return compositePasses; }
    public static long failureCount() { return failureCount; }

    private static void failed(String message, RuntimeException failure) {
        failureCount++;
        retryAfter = System.nanoTime() + 5_000_000_000L;
        if (reportedFailure) return;
        reportedFailure = true;
        if (failure == null) LOGGER.warn(message);
        else LOGGER.warn(message, failure);
    }

    private static RenderPipeline pipeline(String name, boolean horizontal, boolean low) {
        var builder = RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath("bloodhelper", "pipeline/menu_backdrop_" + name))
                .withVertexShader(Identifier.fromNamespaceAndPath("bloodhelper", "core/glass_blur"))
                .withFragmentShader(Identifier.fromNamespaceAndPath("bloodhelper", "core/menu_backdrop_blur"))
                .withSampler("Sampler0")
                .withUniform("GlassBlur", UniformType.UNIFORM_BUFFER)
                .withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withDepthWrite(false).withCull(false).withoutBlend();
        if (horizontal) builder.withShaderDefine("HORIZONTAL");
        if (low) builder.withShaderDefine("BLUR_LOW");
        return builder.build();
    }

    private static RenderPipeline compositePipeline() {
        return RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath("bloodhelper", "pipeline/menu_backdrop_composite"))
                .withVertexShader(Identifier.fromNamespaceAndPath("bloodhelper", "core/glass_blur"))
                .withFragmentShader(Identifier.fromNamespaceAndPath("bloodhelper", "core/menu_backdrop_blit"))
                .withSampler("Sampler0")
                .withVertexFormat(DefaultVertexFormat.EMPTY, VertexFormat.Mode.TRIANGLES)
                .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                .withDepthWrite(false).withCull(false).withoutBlend().build();
    }

    /** Owns both reduced targets; the main render target is borrowed. */
    private static final class BackdropTexture extends AbstractTexture {
        private final int sourceWidth, sourceHeight, mip;
        private final ByteBuffer values = ByteBuffer.allocateDirect(16).order(ByteOrder.nativeOrder());
        private GpuBuffer parameters;
        private GpuTexture blurredTexture;
        private GpuTextureView blurredView;

        BackdropTexture(GpuTexture source, int mip) {
            sourceWidth = source.getWidth(0);
            sourceHeight = source.getHeight(0);
            this.mip = mip;
            try {
                texture = RenderSystem.getDevice().createTexture("BLOODHELPER menu backdrop intermediate",
                        GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT,
                        source.getFormat(), Math.max(1, sourceWidth >> mip), Math.max(1, sourceHeight >> mip), 1, 1);
                textureView = RenderSystem.getDevice().createTextureView(texture);
                blurredTexture = RenderSystem.getDevice().createTexture("BLOODHELPER menu backdrop blurred",
                        GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT,
                        source.getFormat(), texture.getWidth(0), texture.getHeight(0), 1, 1);
                blurredView = RenderSystem.getDevice().createTextureView(blurredTexture);
                parameters = RenderSystem.getDevice().createBuffer(() -> "BLOODHELPER menu backdrop settings",
                        GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, 16);
                sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
            } catch (RuntimeException failure) {
                close();
                throw failure;
            }
        }

        boolean matches(GpuTexture source, int level) {
            return mip == level && sourceWidth == source.getWidth(0) && sourceHeight == source.getHeight(0)
                    && texture != null && !texture.isClosed() && texture.getFormat() == source.getFormat()
                    && textureView != null && !textureView.isClosed() && parameters != null && !parameters.isClosed()
                    && blurredTexture != null && !blurredTexture.isClosed() && blurredView != null && !blurredView.isClosed();
        }

        void blur(GpuTexture source, GpuTextureView sourceView, double amount,
                  RenderPipeline horizontal, RenderPipeline vertical) {
            float pixels = (float)(amount * Minecraft.getInstance().getWindow().getGuiScale() * .5);
            values.clear();
            values.putFloat(pixels / source.getWidth(0)).putFloat(pixels / source.getHeight(0));
            values.putFloat(1f / texture.getWidth(0)).putFloat(1f / texture.getHeight(0)).flip();
            RenderSystem.getDevice().createCommandEncoder().writeToBuffer(parameters.slice(), values);
            // Both filters run at reduced resolution. One bilinear sample per
            // output pixel then reconstructs the completed blur into the viewport.
            pass(sourceView, textureView, horizontal);
            pass(textureView, blurredView, vertical);
            pass(blurredView, sourceView, COMPOSITE);
        }

        private void pass(GpuTextureView source, GpuTextureView destination, RenderPipeline pipeline) {
            try (var pass = RenderSystem.getDevice().createCommandEncoder()
                    .createRenderPass(() -> "BLOODHELPER menu backdrop blur", destination, OptionalInt.empty())) {
                pass.setPipeline(pipeline);
                pass.bindTexture("Sampler0", source, sampler);
                if (pipeline != COMPOSITE) pass.setUniform("GlassBlur", parameters);
                pass.draw(0, 3);
            }
        }

        @Override public void close() {
            if (blurredView != null) { blurredView.close(); blurredView = null; }
            if (blurredTexture != null) { blurredTexture.close(); blurredTexture = null; }
            if (textureView != null) { textureView.close(); textureView = null; }
            if (parameters != null) { parameters.close(); parameters = null; }
            super.close();
        }
    }
}
