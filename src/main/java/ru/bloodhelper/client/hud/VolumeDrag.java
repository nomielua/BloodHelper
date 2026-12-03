package ru.bloodhelper.client.hud;

/** A volume gesture belongs to one observed audio target, with a bounded write rate. */
public final class VolumeDrag {
    private static final long INTERVAL_NS = 50_000_000L;
    private String target = "";
    private double value, sentValue = Double.NaN;
    private long sentAt;

    public void begin(String token, double amount) {
        target = token == null ? "" : token;
        value = bounded(amount);
        sentValue = Double.NaN;
        sentAt = 0;
    }

    public boolean active() { return !target.isEmpty(); }
    public String target() { return target; }
    public double value() { return value; }

    public boolean retain(String currentTarget) {
        if (active() && target.equals(currentTarget)) return true;
        cancel();
        return false;
    }

    public void move(double amount) { value = bounded(amount); }

    /** NaN means no write; releasing flushes the final change inside the time limit. */
    public double request(long now, boolean release) {
        if (!active() || value == sentValue) return Double.NaN;
        if (!release && !Double.isNaN(sentValue) && now - sentAt < INTERVAL_NS) return Double.NaN;
        sentValue = value;
        sentAt = now;
        return value;
    }

    public void cancel() { target = ""; sentValue = Double.NaN; }

    public static double at(double x, double left, double width) {
        return bounded((x - left) / Math.max(.001, width));
    }

    private static double bounded(double value) {
        return Double.isFinite(value) ? Math.clamp(value, 0, 1) : 0;
    }
}
