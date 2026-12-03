package ru.bloodhelper.client.config;

/** Visual work only: no game rules, packets, hitboxes or interaction changes. */
public final class OptimizerSettings {
    public boolean enabled = false;
    public boolean signs = true;
    public boolean hideGrass = true;
    public boolean disableEntityShadows = true;
    public boolean decorativeParticles = true;
    public int signDistance = 32;
    public int signTextDistance = 16;
    public DroppedItemFilterSettings droppedItems = new DroppedItemFilterSettings();

    public void sanitize() {
        if (droppedItems == null) droppedItems = new DroppedItemFilterSettings();
        droppedItems.sanitize();
        signDistance = Math.clamp(signDistance, 16, 64);
        signTextDistance = Math.clamp(signTextDistance, 8, signDistance);
    }

    /** Published atomically to chunk workers; they never access the mutable config. */
    public Snapshot snapshot() {
        int distance = Math.clamp(signDistance, 16, 64);
        int text = Math.clamp(signTextDistance, 8, distance);
        return new Snapshot(enabled && signs, enabled && hideGrass,
                enabled && disableEntityShadows, enabled && decorativeParticles,
                distance * distance, text * text);
    }
    public record Snapshot(boolean signs, boolean hideGrass, boolean disableEntityShadows,
                           boolean decorativeParticles, int signDistanceSquared, int textDistanceSquared) {
        public boolean hideSign(double distanceSquared) {
            return signs && Double.isFinite(distanceSquared) && distanceSquared > signDistanceSquared;
        }
        public boolean hideSignText(double distanceSquared) {
            return signs && Double.isFinite(distanceSquared) && distanceSquared > textDistanceSquared;
        }
    }
}
