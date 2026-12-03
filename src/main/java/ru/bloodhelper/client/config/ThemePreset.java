package ru.bloodhelper.client.config;

import com.google.gson.JsonObject;
import java.io.IOException;

/** Built-in palettes. Sparse overlays intentionally contain no HUD layout or module settings. */
public enum ThemePreset {
    BLOOD("Blood", "Красный акцент · тёмное стекло", "Crimson accent · dark glass",
            0xFFCC171D, "DARK", "LIQUID_GLASS", 0xFF171318, 210, 6, 3, true),
    AMOLED("AMOLED", "Почти чёрный фон · мягкий фиолетовый", "Near-black surfaces · soft violet",
            0xFFC4A4FF, "DARK", "MATTE", 0xFF000000, 255, 0, 0, true),
    FROST("Frost", "Светлое стекло · ледяной голубой", "Light glass · ice blue",
            0xFF2385AD, "LIGHT", "LIQUID_GLASS", 0xFFDCEAF2, 220, 9, 2, false),
    MINIMAL("Minimal", "Тонкие контуры · нейтральный акцент", "Fine outlines · neutral accent",
            0xFFD1D5DB, "DARK", "OUTLINE", 0xFF14171C, 210, 0, 0, false);

    private final String title, descriptionRu, descriptionEn;
    private final AppearancePreset appearance;

    ThemePreset(String title, String descriptionRu, String descriptionEn, int accent, String mode,
                String surface, int backgroundColor, int alpha, double blur, double refraction, boolean shadow) {
        this.title = title;
        this.descriptionRu = descriptionRu;
        this.descriptionEn = descriptionEn;
        var visual = new JsonObject();
        visual.addProperty("accent", accent);
        visual.addProperty("themeMode", mode);
        visual.addProperty("surfaceStyle", surface);
        visual.addProperty("background", true);
        visual.addProperty("backgroundColor", backgroundColor);
        visual.addProperty("backgroundAlpha", alpha);
        visual.addProperty("glassBlur", blur);
        visual.addProperty("glassRefraction", refraction);
        visual.addProperty("textShadow", shadow);
        var document = new JsonObject();
        document.addProperty("format", "bloodhelper-appearance");
        document.addProperty("version", 1);
        document.add("appearance", visual);
        try { appearance = AppearancePreset.decode(document.toString()); }
        catch (IOException failure) { throw new ExceptionInInitializerError(failure); }
    }

    public String title() { return title; }
    public String descriptionRu() { return descriptionRu; }
    public String descriptionEn() { return descriptionEn; }
    public AppearancePreset appearance() { return appearance; }
    /** An independent candidate; changes made by the preview cannot reach live settings. */
    public ClientConfig preview(ClientConfig current) { return appearance.preview(current); }
}
