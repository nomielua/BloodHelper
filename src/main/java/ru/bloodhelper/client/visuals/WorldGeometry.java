package ru.bloodhelper.client.visuals;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

/** Depth-tested world geometry. A circle is one analytic, antialiased surface, never 24 HUD rectangles. */
public final class WorldGeometry {
    public record Line(Vec3 from, Vec3 to, int color, float pixels) {}
    public record Ring(Vec3 center, double radius, int color) {}
    public record Text(Vec3 center,String text,float height,int color,float xOffset,float yOffset) {}
    private static final RenderPipeline LINES = pipeline("world_line", false), RINGS = pipeline("world_ring", true);
    private static final RenderPipeline TEXT = RenderPipeline.builder()
            .withLocation(Identifier.fromNamespaceAndPath("bloodhelper","pipeline/world_text"))
            .withVertexShader(Identifier.fromNamespaceAndPath("bloodhelper","core/world_overlay"))
            .withFragmentShader(Identifier.fromNamespaceAndPath("bloodhelper","core/world_overlay"))
            .withBindGroupLayout(BindGroupLayout.builder().withUniform("DynamicTransforms",UniformType.UNIFORM_BUFFER).withUniform("Projection",UniformType.UNIFORM_BUFFER).withUniform("Sampler0",UniformType.COMBINED_IMAGE_SAMPLER).build()).withShaderDefine("TEXT")
            .withVertexBinding(0,DefaultVertexFormat.POSITION_TEX_COLOR).withPrimitiveTopology(PrimitiveTopology.QUADS)
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT)).withDepthStencilState(new DepthStencilState(DepthStencilState.DEFAULT.depthTest(),false))
            .withCull(false).build();
    private static final ByteBufferBuilder arena = new ByteBufferBuilder(262144);
    private static MappableRingBuffer gpu;
    private static int drawnLines, drawnRings;
    private static long draws;
    private WorldGeometry() {}
    private static RenderPipeline pipeline(String name, boolean ring) {
        var builder = RenderPipeline.builder()
                .withLocation(Identifier.fromNamespaceAndPath("bloodhelper", "pipeline/"+name))
                .withVertexShader(Identifier.fromNamespaceAndPath("bloodhelper", "core/world_overlay"))
                .withFragmentShader(Identifier.fromNamespaceAndPath("bloodhelper", "core/world_overlay"))
                .withBindGroupLayout(BindGroupLayout.builder().withUniform("DynamicTransforms",UniformType.UNIFORM_BUFFER).withUniform("Projection",UniformType.UNIFORM_BUFFER).build())
                .withVertexBinding(0,DefaultVertexFormat.POSITION_TEX_COLOR).withPrimitiveTopology(PrimitiveTopology.QUADS)
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT)).withDepthStencilState(new DepthStencilState(DepthStencilState.DEFAULT.depthTest(),false))
                .withCull(false);
        if (ring) builder.withShaderDefine("RING");
        return builder.build();
    }
    public static void draw(List<Line> lines, List<Ring> rings) {
        drawnLines=drawnRings=0;
        if (!WorldProjection.valid()) return;
        Vec3 camera=WorldProjection.camera();
        if (!rings.isEmpty()) {
            var buffer=new BufferBuilder(arena, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (var ring:rings) {
                if (!(ring.radius>0) || ring.color>>>24==0) continue;
                Vec3 c=ring.center.subtract(camera); double r=ring.radius/.94;
                vertex(buffer,c.add(-r,0,-r),-1,-1,ring.color);
                vertex(buffer,c.add(-r,0,r),-1,1,ring.color);
                vertex(buffer,c.add(r,0,r),1,1,ring.color);
                vertex(buffer,c.add(r,0,-r),1,-1,ring.color); drawnRings++;
            }
            upload(buffer,RINGS);
        }
        if (!lines.isEmpty()) {
            var buffer=new BufferBuilder(arena, PrimitiveTopology.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            for (var line:lines) {
                Vec3 a=line.from.subtract(camera), b=line.to.subtract(camera), direction=b.subtract(a);
                if (direction.lengthSqr()<1e-8 || line.color>>>24==0) continue;
                Vec3 side=direction.cross(a.add(b).scale(.5)).normalize();
                if(side.lengthSqr()<.01) continue;
                double widthA=WorldProjection.worldUnitsPerPixel(line.from)*line.pixels*1.8;
                double widthB=WorldProjection.worldUnitsPerPixel(line.to)*line.pixels*1.8;
                Vec3 sa=side.scale(Math.clamp(widthA,.001,1)), sb=side.scale(Math.clamp(widthB,.001,1));
                vertex(buffer,a.subtract(sa),0,-1,line.color);vertex(buffer,a.add(sa),0,1,line.color);
                vertex(buffer,b.add(sb),1,1,line.color);vertex(buffer,b.subtract(sb),1,-1,line.color);drawnLines++;
            }
            upload(buffer,LINES);
        }
    }
    private static void vertex(BufferBuilder b,Vec3 p,float u,float v,int color) {
        b.addVertex((float)p.x,(float)p.y,(float)p.z).setUv(u,v).setColor(color);
    }
    private static void upload(BufferBuilder builder,RenderPipeline pipeline) {
        upload(builder,pipeline,null);
    }
    public static void text(List<Text> text) {
        if(text.isEmpty()||!WorldProjection.valid())return;
        var font=ru.bloodhelper.client.gui.CustomFont.medium();
        record Part(ru.bloodhelper.client.gui.FontGlyphRun glyphs,Matrix4f pose,float x,float y,int color) {}
        var batches=new java.util.LinkedHashMap<Identifier,java.util.List<Part>>();
        for(var word:text) {
            Vec3 p=word.center.subtract(WorldProjection.camera());
            Matrix4f pose=new Matrix4f().translation((float)p.x,(float)p.y,(float)p.z)
                    .rotate(WorldProjection.rotation()).scale(word.height,-word.height,word.height);
            float x=-font.width(word.text,1)/2+word.xOffset,y=-.5f+word.yOffset;
            for(var run:font.worldRuns(word.text))batches.computeIfAbsent(run.texture(),k->new java.util.ArrayList<>())
                    .add(new Part(run.glyphs(),pose,x,y,word.color));
        }
        for(var entry:batches.entrySet()) {
            var buffer=new BufferBuilder(arena,PrimitiveTopology.QUADS,DefaultVertexFormat.POSITION_TEX_COLOR);
            for(var part:entry.getValue())part.glyphs.buildWorld(buffer,part.pose,part.x,part.y,part.color);
            upload(buffer,TEXT,entry.getKey());
        }
    }
    private static void upload(BufferBuilder builder,RenderPipeline pipeline,Identifier texture) {
        MeshData mesh=builder.build(); if(mesh==null)return;
        try(mesh) {
            int size=mesh.vertexBuffer().remaining();
            if(gpu==null||gpu.size()<size) {
                if(gpu!=null)gpu.close();
                gpu=new MappableRingBuffer(()->"BloodHelper world overlays",GpuBuffer.USAGE_VERTEX|GpuBuffer.USAGE_MAP_WRITE,Math.max(262144,size));
            }
            var encoder=RenderSystem.getDevice().createCommandEncoder();
            try(var mapped=gpu.currentBuffer().slice(0,size).map(false,true)) {
                MemoryUtil.memCopy(mesh.vertexBuffer(),mapped.data());
            }
            var sequential=RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
            var indices=sequential.getBuffer(mesh.drawState().indexCount());
            var transform=RenderSystem.getDynamicUniforms().writeTransform(WorldProjection.view(),new Vector4f(1),new Vector3f(),new Matrix4f());
            var target=Minecraft.getInstance().gameRenderer.mainRenderTarget();
            try(var pass=encoder.createRenderPass(()->"BloodHelper world overlays",target.getColorTextureView(),java.util.Optional.empty(),target.getDepthTextureView(),OptionalDouble.empty())) {
                pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));RenderSystem.bindDefaultUniforms(pass);pass.setUniform("DynamicTransforms",transform);
                if(texture!=null){var atlas=Minecraft.getInstance().getTextureManager().getTexture(texture);pass.setUniform("Sampler0",atlas.getTextureView(),atlas.getSampler());}
                pass.setVertexBuffer(0,gpu.currentBuffer().slice());pass.setIndexBuffer(indices,sequential.type());
                pass.drawIndexed(mesh.drawState().indexCount(),1,0,0,0);draws++;
            }
            gpu.rotate();
        }
    }
    public static int drawnLines(){return drawnLines;}
    public static int drawnRings(){return drawnRings;}
    public static long draws(){return draws;}
    public static void clearCounters(){drawnLines=drawnRings=0;}
    public static void close(){if(gpu!=null){gpu.close();gpu=null;}arena.close();}
}
