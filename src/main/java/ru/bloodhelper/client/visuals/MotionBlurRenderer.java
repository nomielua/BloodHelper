package ru.bloodhelper.client.visuals;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.modules.ZoomModule;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.OptionalInt;

/** World-only temporal accumulation. No CPU readback, GUI capture or render-target feedback. */
public final class MotionBlurRenderer {
    private static final Logger LOGGER = LoggerFactory.getLogger("BloodHelper/MotionBlur");
    private static final MotionBlurHistory HISTORY = new MotionBlurHistory();
    private static final RenderPipeline PIPELINE = pipeline();
    private static Buffers buffers;
    private static long processedFrames, seededFrames, retryAfter;
    private static boolean reportedFailure;
    private static double observedAspect, observedFov;

    private MotionBlurRenderer() {}

    /** Also runs on frames without a world draw, so menu/disable transitions clear history. */
    public static void beginFrame() {
        if (!available(Minecraft.getInstance())) close();
    }

    private static boolean available(Minecraft mc) {
        var settings = BloodHelperClient.config().motionBlur;
        return settings.enabled && settings.strength > 0 && mc.level != null && mc.player != null
                && mc.gui.screen() == null && mc.gui.overlay() == null && !mc.isPaused() && mc.isWindowActive()
                && (settings.duringZoom || ZoomModule.scaleFov(1) >= .999f);
    }

    /** Called immediately after the world/hand render and before any GUI draws. */
    public static void compositeWorld() {
        Minecraft mc = Minecraft.getInstance();
        if (!available(mc) || System.nanoTime() < retryAfter) { HISTORY.reset(); return; }
        try {
            var target = mc.gameRenderer.mainRenderTarget();
            GpuTexture source = target.getColorTexture();
            if (source == null || source.isClosed() || source.getWidth(0) < 2 || source.getHeight(0) < 2) {
                close(); return;
            }
            if (RenderSystem.getCompiledPipelineNullable(PIPELINE) == null)
                throw new IllegalStateException("Motion Blur shader unavailable");
            if (buffers == null || !buffers.matches(source)) {
                close(); buffers = new Buffers(source);
            }
            var settings = BloodHelperClient.config().motionBlur;
            double aspect = BloodHelperClient.config().aspectRatio.ratio((float)source.getWidth(0) / source.getHeight(0));
            double fov = mc.options.fov().get();
            if (aspect != observedAspect || fov != observedFov) HISTORY.reset();
            observedAspect = aspect; observedFov = fov;
            var position = mc.gameRenderer.mainCamera().position();
            double weight = HISTORY.advance(System.nanoTime(), mc.level, mc.getCameraEntity(),
                    mc.options.getCameraType(), settings, source.getWidth(0), source.getHeight(0),
                    position.x, position.y, position.z, settings.strength, settings.durationMs);
            var commands = RenderSystem.getDevice().createCommandEncoder();
            if (weight <= 0) {
                commands.copyTextureToTexture(source, buffers.history, 0, 0, 0, 0, 0,
                        source.getWidth(0), source.getHeight(0));
                seededFrames++; return;
            }
            commands.copyTextureToTexture(source, buffers.current, 0, 0, 0, 0, 0,
                    source.getWidth(0), source.getHeight(0));
            buffers.parameters.clear();
            buffers.parameters.putFloat((float)weight).putFloat(0).putFloat(0).putFloat(0).flip();
            commands.writeToBuffer(buffers.uniform.slice(), buffers.parameters);
            try (var pass = commands.createRenderPass(() -> "BLOODHELPER world Motion Blur",
                    target.getColorTextureView(), java.util.Optional.empty())) {
                pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE));
                pass.setUniform("CurrentFrame", buffers.currentView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
                pass.setUniform("HistoryFrame", buffers.historyView, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
                pass.setUniform("MotionBlur", buffers.uniform);
                pass.draw(3, 1, 0, 0);
            }
            // Save only the completed world effect. All GUI remains outside the history.
            commands.copyTextureToTexture(source, buffers.history, 0, 0, 0, 0, 0,
                    source.getWidth(0), source.getHeight(0));
            processedFrames++;
        } catch (RuntimeException failure) {
            close(); retryAfter = System.nanoTime() + 5_000_000_000L;
            if (!reportedFailure) { reportedFailure = true; LOGGER.warn("Motion Blur unavailable; leaving world unchanged", failure); }
        }
    }

    public static void close() {
        HISTORY.reset();
        if (buffers != null) { buffers.close(); buffers = null; }
    }
    public static long processedFrames() { return processedFrames; }
    public static long seededFrames() { return seededFrames; }
    public static boolean hasHistory() { return HISTORY.valid() && buffers != null; }

    private static RenderPipeline pipeline() {
        return RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath("bloodhelper", "pipeline/motion_blur"))
                .withVertexShader(Identifier.fromNamespaceAndPath("bloodhelper", "core/motion_blur"))
                .withFragmentShader(Identifier.fromNamespaceAndPath("bloodhelper", "core/motion_blur"))
                .withBindGroupLayout(com.mojang.renderpearl.api.pipeline.BindGroupLayout.builder().withUniform("CurrentFrame", UniformType.COMBINED_IMAGE_SAMPLER).withUniform("HistoryFrame", UniformType.COMBINED_IMAGE_SAMPLER)
                .withUniform("MotionBlur", UniformType.UNIFORM_BUFFER).build())
                .withPrimitiveTopology(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.TRIANGLES)
                .withDepthStencilState(java.util.Optional.empty())
                .withCull(false).withColorTargetState(ColorTargetState.DEFAULT).build();
    }

    private static final class Buffers implements AutoCloseable {
        private GpuTexture current, history;
        private GpuTextureView currentView, historyView;
        private GpuBuffer uniform;
        private final ByteBuffer parameters = ByteBuffer.allocateDirect(16).order(ByteOrder.nativeOrder());
        Buffers(GpuTexture source) {
            try {
                int usage = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING;
                current = RenderSystem.getDevice().createTexture("BLOODHELPER motion current", usage,
                        source.getFormat(), source.getWidth(0), source.getHeight(0), 1, 1);
                history = RenderSystem.getDevice().createTexture("BLOODHELPER motion history", usage,
                        source.getFormat(), source.getWidth(0), source.getHeight(0), 1, 1);
                currentView = RenderSystem.getDevice().createTextureView(current);
                historyView = RenderSystem.getDevice().createTextureView(history);
                uniform = RenderSystem.getDevice().createBuffer(() -> "BLOODHELPER Motion Blur settings",
                        GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, 16);
            } catch (RuntimeException failure) { close(); throw failure; }
        }
        boolean matches(GpuTexture source) {
            return current != null && !current.isClosed() && history != null && !history.isClosed()
                    && current.getFormat() == source.getFormat() && current.getWidth(0) == source.getWidth(0)
                    && current.getHeight(0) == source.getHeight(0);
        }
        public void close() {
            if (currentView != null) { currentView.close(); currentView = null; }
            if (historyView != null) { historyView.close(); historyView = null; }
            if (current != null) { current.close(); current = null; }
            if (history != null) { history.close(); history = null; }
            if (uniform != null) { uniform.close(); uniform = null; }
        }
    }
}
