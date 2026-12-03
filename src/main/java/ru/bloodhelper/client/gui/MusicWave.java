package ru.bloodhelper.client.gui;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;

/** One GUI submission per rounded surface, with edge coverage at physical pixel resolution. */
final class MusicWave {
    private static final Identifier WHITE = Identifier.fromNamespaceAndPath("bloodhelper", "textures/gui/shape.png");
    private static final RenderPipeline PIPELINE = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("bloodhelper", "pipeline/music_wave"))
            .withVertexShader(Identifier.fromNamespaceAndPath("bloodhelper", "core/music_wave"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("bloodhelper", "core/music_wave"))
            .withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
            .withUniform("Projection", UniformType.UNIFORM_BUFFER)
            .withSampler("Sampler0")
            .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS)
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false).withCull(false).build();

    private MusicWave() {}

    static void draw(GuiGraphics g,float x,float y,float width,float height,double phase,double energy,int color) {
        if(width<=0||height<=0||color>>>24==0)return;
        int w=Math.clamp((int)Math.ceil(width),1,251),h=Math.clamp((int)Math.ceil(height),1,251);
        int u=MusicWaveShape.x(w,phase),v=MusicWaveShape.y(h,phase,energy);
        g.pose().pushMatrix();
        g.pose().translate(x-2,y-2);
        g.blit(PIPELINE,WHITE,0,0,-u,-v,w+4,h+4,u*2,v*2,1,1,color);
        g.pose().popMatrix();
    }
}
