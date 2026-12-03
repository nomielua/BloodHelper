package ru.bloodhelper.client.config;

/** One opt-in module; ability overlays and dropped loot can be switched independently. */
public final class LegendaryVisualSettings {
    public boolean enabled = false;
    public boolean trails = true, loot = true;
    public boolean self = true, others = true;
    public boolean katana = true, mace = true, staff = true, sculk = true, shadow = true, timeBow = true;
    public boolean orbital = true, orbitalPreview = true;
    public double orbitalRadius = 8, orbitalSeconds = 3;
    public int orbitalColor = 0xFFFFAA65;
    public double trailSeconds = 10, shadowSeconds = 15, timeBowSeconds = 20;
    public boolean legendary = true, totems = true, enchantedApples = true;
    public String lootStyle = "MARKERS";
    public boolean names = true, beams = true;
    public double distance = 48, labelScale = 1;
    public int katanaColor = 0xFFFF7079, maceColor = 0xFFAA96FF, staffColor = 0xFF76D893,
            sculkColor = 0xFF4CD5D0, shadowColor = 0xFFB794F6, timeBowColor = 0xFF70BFFF,
            legendaryColor = 0xFFFFC66D, totemColor = 0xFF7BE09A, appleColor = 0xFFE8A0EE;
    public void sanitize() {
        orbitalRadius = finite(orbitalRadius,8,1,24);
        orbitalSeconds = finite(orbitalSeconds,3,.5,10);
        orbitalColor |= 0xFF000000;
        trailSeconds = finite(trailSeconds, 10, 2, 60);
        shadowSeconds = finite(shadowSeconds, 15, 3, 60);
        timeBowSeconds = finite(timeBowSeconds, 20, 3, 60);
        distance = finite(distance, 48, 8, 128);
        labelScale = finite(labelScale, 1, .6, 1.5);
        if (!"OUTLINE".equals(lootStyle)) lootStyle = "MARKERS";
        katanaColor |= 0xFF000000; maceColor |= 0xFF000000; staffColor |= 0xFF000000;
        sculkColor |= 0xFF000000; shadowColor |= 0xFF000000; timeBowColor |= 0xFF000000;
        legendaryColor |= 0xFF000000; totemColor |= 0xFF000000; appleColor |= 0xFF000000;
    }
    private static double finite(double v,double fallback,double min,double max) {
        return Double.isFinite(v) ? Math.clamp(v,min,max) : fallback;
    }
}
