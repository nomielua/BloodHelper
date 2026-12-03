package ru.bloodhelper.client.mixin;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.List;
import java.util.function.Supplier;
import ru.bloodhelper.client.gui.LiquidGlass;

/** Finish preceding GUI commands before sampling them. Never copy a texture inside an active render pass. */
@Mixin(GuiRenderer.class)
public abstract class GlassGuiRendererMixin {
    @Shadow @Final private List<?> draws;
    @Unique private boolean bloodhelper$insideGlassRange;
    @Shadow private void executeDrawRange(Supplier<String> name, RenderTarget target, GpuBufferSlice fog,
            GpuBufferSlice transform, GpuBuffer indices, VertexFormat.IndexType type, int start, int end) { throw new AssertionError(); }

    @Inject(method = "executeDrawRange", at = @At("HEAD"), cancellable = true)
    private void bloodhelper$compositeGui(Supplier<String> name, RenderTarget target, GpuBufferSlice fog,
            GpuBufferSlice transform, GpuBuffer indices, VertexFormat.IndexType type, int start, int end, CallbackInfo ci) {
        if (bloodhelper$insideGlassRange || !LiquidGlass.hasGuiGlass()) return;
        boolean hasGlass = false;
        for (int i = start; i < end; i++) if (bloodhelper$isGlass(i)) { hasGlass = true; break; }
        if (!hasGlass) return;
        bloodhelper$insideGlassRange = true;
        LiquidGlass.beginGuiRange();
        try {
            int from = start;
            while (from < end) {
                boolean glass = bloodhelper$isGlass(from);
                int to = from + 1;
                while (to < end && bloodhelper$isGlass(to) == glass
                        && (!glass || ((GlassDrawAccessor)draws.get(from)).bloodhelper$pipeline()
                                == ((GlassDrawAccessor)draws.get(to)).bloodhelper$pipeline())) to++;
                if (glass) LiquidGlass.captureGuiBackground(((GlassDrawAccessor)draws.get(from)).bloodhelper$pipeline());
                executeDrawRange(name, target, fog, transform, indices, type, from, to);
                from = to;
            }
        } finally { bloodhelper$insideGlassRange = false; }
        ci.cancel();
    }
    @Unique private boolean bloodhelper$isGlass(int index) {
        return LiquidGlass.isGlassPipeline(((GlassDrawAccessor)draws.get(index)).bloodhelper$pipeline());
    }
}
