package ru.bloodhelper.client.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.Minecraft;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.api.textures.GpuSampler;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import ru.bloodhelper.client.gui.FontBatchAccess;
import ru.bloodhelper.client.gui.FontGlyphBatchState;
import ru.bloodhelper.client.gui.FontGlyphRun;

/**
 * Uses native blit setup once to capture the current texture, copied transform,
 * intersected scissor and bounds. All other GuiGraphicsExtractor calls remain untouched.
 */
@Mixin(GuiGraphicsExtractor.class)
public abstract class FontGlyphBatchMixin implements FontBatchAccess {
    @Unique private FontGlyphRun bloodhelper$pendingGlyphs;
    @Unique private float bloodhelper$fontX, bloodhelper$fontY, bloodhelper$fontSize;

    @Override public void bloodhelper$submitGlyphRun(FontGlyphRun run, Identifier texture,
                                                    float x, float y, float size, int color) {
        if (bloodhelper$pendingGlyphs != null) throw new IllegalStateException("Nested custom font submission");
        int left = run.left(x, size), top = run.top(y, size);
        int width = run.right(x, size) - left, height = run.bottom(y, size) - top;
        if (width <= 0 || height <= 0) return;
        bloodhelper$pendingGlyphs = run;
        bloodhelper$fontX = x; bloodhelper$fontY = y; bloodhelper$fontSize = size;
        try {
            var atlas = Minecraft.getInstance().getTextureManager().getTexture(texture);
            bloodhelper$invokeSubmitBlit(RenderPipelines.GUI_TEXTURED, atlas.getTextureView(), atlas.getSampler(),
                    left, top, left + width, top + height, 0, 1, 0, 1, color);
        } finally {
            bloodhelper$pendingGlyphs = null;
        }
    }

    @Invoker("innerBlit")
    public abstract void bloodhelper$invokeSubmitBlit(RenderPipeline pipeline, GpuTextureView texture, GpuSampler sampler,
                                                     int x0, int y0, int x1, int y1,
                                                     float u0, float u1, float v0, float v1, int color);

    @ModifyArg(method = "innerBlit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Lcom/mojang/renderpearl/api/textures/GpuSampler;IIIIFFFFI)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/state/gui/GuiRenderState;addGuiElement(Lnet/minecraft/client/renderer/state/gui/GuiElementRenderState;)V"), index = 0)
    private GuiElementRenderState bloodhelper$batchOwnGlyphs(GuiElementRenderState original) {
        if (bloodhelper$pendingGlyphs == null) return original;
        if (!(original instanceof BlitRenderState blit))
            throw new IllegalStateException("Unexpected custom-font blit context");
        return new FontGlyphBatchState(blit, bloodhelper$pendingGlyphs,
                bloodhelper$fontX, bloodhelper$fontY, bloodhelper$fontSize);
    }
}
