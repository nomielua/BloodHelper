package ru.bloodhelper.client.config;

/** Screenshots remain local; the gallery limit never deletes saved images. */
public final class DeathScreenshotSettings {
    public boolean enabled = false;
    public boolean notifySaved = true;
    public int galleryLimit = 100;

    public void sanitize() { galleryLimit = Math.clamp(galleryLimit, 10, 200); }
}
