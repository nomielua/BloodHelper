// Adapted from Bloodstone Circles 2.0.1, TukisgDev/Yz1kk, MIT. See BLOODSTONE-CIRCLES-LICENSE.txt.
package ru.bloodhelper.client.circles;

import java.util.function.IntBinaryOperator;

public final class DominantColor {
    public static final int UNKNOWN = -1;
    private static final int HUE_BUCKETS = 24;

    private DominantColor() {
    }

    public static int extract(int width, int height, IntBinaryOperator pixels) {
        Bucket[] colors = new Bucket[HUE_BUCKETS + 16];
        long totalAlpha = 0;
        long coloredAlpha = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int argb = pixels.applyAsInt(x, y);
                int alpha = argb >>> 24;
                if (alpha < 16) {
                    continue;
                }
                int red = argb >> 16 & 255;
                int green = argb >> 8 & 255;
                int blue = argb & 255;
                int max = Math.max(red, Math.max(green, blue));
                int min = Math.min(red, Math.min(green, blue));
                boolean colored = max >= 24 && max - min >= max * 0.2;
                int key = colored ? hueBucket(red, green, blue, max, min) : HUE_BUCKETS + (max >> 4);
                if (colors[key] == null) {
                    colors[key] = new Bucket();
                }
                colors[key].add(red, green, blue, alpha, max);
                totalAlpha += alpha;
                if (colored) {
                    coloredAlpha += alpha;
                }
            }
        }
        Bucket best = null;
        boolean preferColored = coloredAlpha > 0 && coloredAlpha * 10 >= totalAlpha;
        int start = preferColored ? 0 : HUE_BUCKETS;
        int end = preferColored ? HUE_BUCKETS : colors.length;
        for (int key = start; key < end; key++) {
            Bucket bucket = new Bucket();
            bucket.merge(colors[key]);
            if (preferColored) {
                bucket.merge(colors[(key + HUE_BUCKETS - 1) % HUE_BUCKETS]);
                bucket.merge(colors[(key + 1) % HUE_BUCKETS]);
            }
            if (bucket.weight > 0 && (best == null || bucket.weight > best.weight)) {
                best = bucket;
            }
        }
        return best == null ? UNKNOWN : best.rgb();
    }

    private static int hueBucket(int red, int green, int blue, int max, int min) {
        double delta = max - min;
        double hue;
        if (max == red) {
            hue = (green - blue) / delta;
        } else if (max == green) {
            hue = 2 + (blue - red) / delta;
        } else {
            hue = 4 + (red - green) / delta;
        }
        return (int) Math.floor((hue + 6) * HUE_BUCKETS / 6) % HUE_BUCKETS;
    }

    public static int tint(int rgb, int tint) {
        int red = (rgb >> 16 & 255) * (tint >> 16 & 255) / 255;
        int green = (rgb >> 8 & 255) * (tint >> 8 & 255) / 255;
        int blue = (rgb & 255) * (tint & 255) / 255;
        return red << 16 | green << 8 | blue;
    }

    private static final class Bucket {
        private long weight;
        private long red;
        private long green;
        private long blue;

        void add(int r, int g, int b, int alpha, int brightness) {
            long contribution = (long) alpha * (32 + brightness);
            weight += contribution;
            red += r * contribution;
            green += g * contribution;
            blue += b * contribution;
        }

        void merge(Bucket other) {
            if (other != null) {
                weight += other.weight;
                red += other.red;
                green += other.green;
                blue += other.blue;
            }
        }

        int rgb() {
            return (int) (red / weight) << 16 | (int) (green / weight) << 8 | (int) (blue / weight);
        }

    }
}
