package ru.bloodhelper.client.gui;

import java.lang.reflect.Method;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;
import ru.bloodhelper.client.BloodHelperClient;

/** Optional public-API bridge. No ReGlass classes are loaded when the mod is absent. */
public final class ReGlassCompat {
    private static final boolean INSTALLED = FabricLoader.getInstance().isModLoaded("reglass");
    private static final int MAX_SURFACES = 40; // ReGlass supports 64; reserve space for vanilla widgets.
    private static boolean checked, failed;
    private static Method create, dimensions, cornerRadius, style, render, styleCreate, tint, blur, shadow, layer, smoothing;
    private static final Method[] REF_GET = new Method[6], REF_SET = new Method[6];
    private static Method uniformsGet, applyBlur, count;
    private static int surfaces;
    private static long submitted, failures, fallbacks;
    private record StyleKey(int color, int radius, double refraction, int layer) {}
    private static final Map<StyleKey, Object> STYLES = new LinkedHashMap<>();
    private ReGlassCompat() {}

    public static void beginFrame() { surfaces = 0; }
    public static boolean installed() { return INSTALLED; }
    public static long submitted() { return submitted; }
    public static long failures() { return failures; }
    public static long fallbacks() { return fallbacks; }
    public static String status(boolean ru) {
        if (!INSTALLED) return ru ? "Встроенное стекло для кнопок, меню и HUD" : "Built-in glass for buttons, menus and HUD";
        if (failed) return ru ? "API недоступен — безопасный матовый фон" : "API unavailable — safe matte fallback";
        return ru ? "Внешний ReGlass · встроенная функция заблокирована" : "External ReGlass · built-in feature locked";
    }

    private static void initialize(Class<?> contextClass) throws ReflectiveOperationException {
        Class<?> api = Class.forName("restudio.reglass.client.api.ReGlassApi");
        // The Minecraft context is remapped by Fabric; the public API names remain stable.
        for (Method method : api.getMethods())
            if (method.getName().equals("create") && method.getParameterCount() == 1
                    && method.getParameterTypes()[0].isAssignableFrom(contextClass)) create = method;
        if (create == null) throw new NoSuchMethodException("ReGlassApi.create(context)");
        Class<?> builder = create.getReturnType(), widgetStyle = Class.forName("restudio.reglass.client.api.WidgetStyle");
        dimensions = builder.getMethod("dimensions", int.class, int.class, int.class, int.class);
        cornerRadius = builder.getMethod("cornerRadius", float.class);
        style = builder.getMethod("style", widgetStyle);
        render = builder.getMethod("render");
        styleCreate = widgetStyle.getMethod("create");
        tint = widgetStyle.getMethod("tint", int.class, float.class);
        blur = widgetStyle.getMethod("blurRadius", int.class);
        shadow = widgetStyle.getMethod("shadow", float.class, float.class, float.class, float.class);
        layer = widgetStyle.getMethod("layer", int.class);
        smoothing = widgetStyle.getMethod("smoothing", float.class);
        String[] getters = {"getRefThickness", "getRefFactor", "getRefDispersion", "getRefFresnelRange", "getRefFresnelHardness", "getRefFresnelFactor"};
        String[] setters = {"refractionThickness", "refractionFactor", "refractionDispersion", "fresnelRange", "fresnelHardness", "fresnelFactor"};
        for (int i = 0; i < getters.length; i++) {
            REF_GET[i] = widgetStyle.getMethod(getters[i]);
            REF_SET[i] = widgetStyle.getMethod(setters[i], float.class);
        }
        Class<?> uniforms = Class.forName("restudio.reglass.client.LiquidGlassUniforms");
        uniformsGet = uniforms.getMethod("get");
        applyBlur = uniforms.getMethod("tryApplyBlur", create.getParameterTypes()[0]);
        count = uniforms.getMethod("getCount");
    }

    /** ReGlass uniforms use screen coordinates; its supplied pose only affects culling. */
    public static boolean draw(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int radius, int color) {
        if (!INSTALLED || failed) return false;
        var pose = graphics.pose();
        // Arbitrary rotations cannot be represented by ReGlass's axis-aligned shader rectangles.
        if (Math.abs(pose.m01()) > .0001f || Math.abs(pose.m10()) > .0001f || pose.m00() <= 0 || pose.m11() <= 0) return false;
        int left = Math.round(x * pose.m00() + pose.m20()), top = Math.round(y * pose.m11() + pose.m21());
        int right = Math.round((x + width) * pose.m00() + pose.m20()), bottom = Math.round((y + height) * pose.m11() + pose.m21());
        int corner = Math.round(radius * Math.min(pose.m00(), pose.m11()));
        pose.pushMatrix();
        try {
            pose.identity();
            return drawScreenSpace(graphics, left, top, right - left, bottom - top, corner, color);
        } finally { pose.popMatrix(); }
    }

    /** All shared controls and HUD surfaces use this path, respecting their pose and scissor. */
    private static boolean drawScreenSpace(Object graphics, int x, int y, int width, int height, int radius, int color) {
        if (!INSTALLED || failed || width <= 0 || height <= 0 || color >>> 24 == 0) return false;
        var config = BloodHelperClient.config();
        if (!"LIQUID_GLASS".equals(config.surfaceStyle) || config.glassBlur <= 0) return false;
        try {
            if (!checked) { checked = true; initialize(graphics.getClass()); }
            Object uniforms = uniformsGet.invoke(null);
            // On 1.21.11 widgets are collected later by the special-element renderer.
            if (surfaces >= MAX_SURFACES || ((Number)count.invoke(uniforms)).intValue() >= 56) {
                fallbacks++; return false;
            }
            var key = new StyleKey(color, (int)Math.clamp(Math.round(config.glassBlur), 1, 16), config.glassRefraction, width > 200 && height > 150 ? 1 : 3);
            Object material = STYLES.get(key);
            if (material == null) {
                material = styleCreate.invoke(null);
                tint.invoke(material, color & 0xFFFFFF, (color >>> 24) / 255f * .72f);
                blur.invoke(material, key.radius());
                shadow.invoke(material, 0f, 0f, 0f, 0f);
                layer.invoke(material, key.layer());
                smoothing.invoke(material, 0f);
                // WidgetStyle groups these overrides: populate all values before changing the factor.
                float[] refraction = new float[REF_GET.length];
                for (int i = 0; i < refraction.length; i++) refraction[i] = ((Number)REF_GET[i].invoke(material)).floatValue();
                refraction[1] *= (float)(key.refraction() / 3.0);
                refraction[2] *= (float)(key.refraction() / 3.0);
                for (int i = 0; i < refraction.length; i++) REF_SET[i].invoke(material, refraction[i]);
                if (STYLES.size() >= 256) STYLES.clear();
                STYLES.put(key, material);
            }
            Object builder = create.invoke(null, graphics);
            dimensions.invoke(builder, x, y, width, height);
            cornerRadius.invoke(builder, (float)Math.max(0, radius));
            style.invoke(builder, material);
            applyBlur.invoke(uniforms, graphics); // Idempotent in ReGlass, including 1.21.11.
            render.invoke(builder);
            surfaces++; submitted++;
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            failed = true; failures++; STYLES.clear();
            LoggerFactory.getLogger("BloodHelper/ReGlass").warn("ReGlass API unavailable; using matte surfaces without a second blur renderer", error);
            return false;
        }
    }
}
