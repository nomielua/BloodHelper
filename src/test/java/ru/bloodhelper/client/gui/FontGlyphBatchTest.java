package ru.bloodhelper.client.gui;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import org.joml.Matrix3x2f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FontGlyphBatchTest {
    @Test void batchingPreservesNativeVertexWindingUvColorAndTransformedPositions() {
        float[] quads = {-.25f, .125f, .75f, 1.125f, .1f, .2f, .3f, .4f,
                .5f, -.25f, 1.25f, 1.25f, .4f, .3f, .8f, .9f};
        var run = new FontGlyphRun(quads);
        var pose = new Matrix3x2f().translation(4.25f, -7.5f).rotate(.25f).scale(.73f, 1.1f);
        int color = 0x7F51ABFF;
        var clip = new ScreenRectangle(0, 0, 100, 100);
        var context = new BlitRenderState(null, TextureSetup.noTexture(), new Matrix3x2f(pose),
                run.left(3, 8), run.top(5, 8), run.right(3, 8), run.bottom(5, 8), 0, 1, 0, 1, color, clip);
        var batched = new FontGlyphBatchState(context, run, 3, 5, 8);
        var actual = new Vertices();
        batched.buildVertices(actual);
        var expected = new Vertices();
        for (int i = 0; i < quads.length; i += 8) {
            float x = 3 + quads[i] * 8, y = 5 + quads[i + 1] * 8;
            int w = Math.round((quads[i + 2] - quads[i]) * 8);
            int h = Math.round((quads[i + 3] - quads[i + 1]) * 8);
            new BlitRenderState(null, TextureSetup.noTexture(), new Matrix3x2f(pose).translate(x, y),
                    0, 0, w, h, quads[i + 4], quads[i + 6], quads[i + 5], quads[i + 7], color, clip)
                    .buildVertices(expected);
        }
        assertEquals(expected.vertices.size(), actual.vertices.size());
        for (int i = 0; i < actual.vertices.size(); i++) {
            float[] a = actual.vertices.get(i), e = expected.vertices.get(i);
            assertArrayEquals(e, a, .00001f);
        }
        assertSame(context.scissorArea(), batched.scissorArea());
        assertSame(context.bounds(), batched.bounds());
        assertSame(context.textureSetup(), batched.textureSetup());
        assertEquals(2, run.glyphCount());
    }

    @Test void runOwnsItsGeometryAndBoundsIncludeNegativeBearingsAndFractionalEdges() {
        float[] source = {-.2f, -.1f, .9f, 1.1f, 0, 0, 1, 1};
        var run = new FontGlyphRun(source);
        source[0] = 900;
        assertEquals(2, run.left(4.3f, 9));
        assertEquals(-1, run.top(0, 9));
        assertEquals(13, run.right(4.3f, 9));
        assertEquals(10, run.bottom(0, 9));
        assertThrows(IllegalArgumentException.class, () -> new FontGlyphRun(new float[0]));
        assertThrows(IllegalArgumentException.class, () -> new FontGlyphRun(new float[]{Float.NaN, 0, 1, 1, 0, 0, 1, 1}));
    }

    @Test void nativeClippingAndOverlappingGlyphOrderAreRetained() {
        var run = new FontGlyphRun(new float[]{0, 0, 1, 1, 0, 0, .1f, .1f,
                0, 0, 1, 1, .7f, .8f, 1, 1});
        var clip = new ScreenRectangle(20, 20, 3, 3);
        var nativeState = new BlitRenderState(null, TextureSetup.noTexture(), new Matrix3x2f(),
                0, 0, 10, 10, 0, 1, 0, 1, -1, clip);
        var state = new FontGlyphBatchState(nativeState, run, 0, 0, 10);
        assertNull(state.bounds(), "Fully clipped runs must be culled by native GuiRenderState");
        var vertices = new Vertices();
        state.buildVertices(vertices);
        assertEquals(0, vertices.vertices.get(0)[3]);
        assertEquals(.7f, vertices.vertices.get(4)[3]);
    }

    private static final class Vertices implements VertexConsumer {
        final List<float[]> vertices = new ArrayList<>();
        float[] current;
        @Override public VertexConsumer addVertex(float x, float y, float z) {
            current = new float[]{x, y, z, 0, 0, 0}; vertices.add(current); return this;
        }
        @Override public VertexConsumer setColor(int color) { current[5] = Float.intBitsToFloat(color); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return setColor(a << 24 | r << 16 | g << 8 | b); }
        @Override public VertexConsumer setUv(float u, float v) { current[3] = u; current[4] = v; return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setUv3(float u, float v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
        @Override public VertexConsumer setLineWidth(float width) { return this; }
    }
}
