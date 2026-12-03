package ru.bloodhelper.client.skins;

import com.google.gson.Gson;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import ru.bloodhelper.client.BloodHelperClient;

/** Original Verity walk/walkback/jump tracks, driven by local gameplay instead of an idle playlist. */
public final class VeritiAnimation {
    private static final double TURN = Math.PI * 2;
    private static Object world, player;
    private static Vec3 previous;
    private static double roll, previousRoll, phase, rollOrigin;
    private static int lastTick, jumpTick = -1000, mouthTick = -1000, lastHurt;
    private static boolean grounded, moving, backward;
    private VeritiAnimation() {}

    public record Pose(float rotation, float y, float scaleX, float scaleY, float scaleZ, boolean mouthOpen) {}
    private record Track(float[] times, float[][] values) {
        float sample(double time, int component) {
            if (time <= times[0]) return values[0][component];
            for (int i = 1; i < times.length; i++) {
                if (time <= times[i]) {
                    float alpha = (float)((time-times[i-1]) / (times[i]-times[i-1]));
                    return values[i-1][component] + (values[i][component]-values[i-1][component])*alpha;
                }
            }
            return values[values.length-1][component];
        }
        float duration() { return times[times.length-1]; }
    }
    private record Source(float[] pivot, Map<String, Map<String, Track>> clips) {}
    private static final class Asset {
        private static final Source DATA = read();
        private static Source read() {
            try (var stream = VeritiAnimation.class.getResourceAsStream("/assets/bloodhelper/skins/verity.animation.json")) {
                if (stream == null) throw new java.io.IOException("Missing Verity animations");
                var data = new Gson().fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), Source.class);
                for (String clip : new String[]{"walk", "walkback", "jump"}) {
                    for (var track : data.clips().get(clip).values()) {
                        if (track.times().length == 0 || track.times().length > 128
                                || track.times().length != track.values().length) throw new java.io.IOException("Invalid track");
                    }
                }
                return data;
            } catch (Exception error) {
                org.slf4j.LoggerFactory.getLogger("BloodHelper/Skins").warn("Cannot load Verity animations", error);
                return null;
            }
        }
    }

    private static boolean enabled(Minecraft mc) {
        var settings = BloodHelperClient.config().skins;
        return settings.enabled && "VERITI".equals(settings.character) && mc.player != null && mc.level != null;
    }

    public static void tick(Minecraft mc) {
        if (!enabled(mc)) { clear(); return; }
        var local = mc.player;
        if (world != mc.level || player != local) {
            clear(); world = mc.level; player = local; previous = local.position();
            grounded = local.onGround(); lastTick = local.tickCount; lastHurt = local.hurtTime;
        }
        if (mc.isPaused()) return;
        previousRoll = roll;
        lastTick = local.tickCount;
        if (local.hurtTime > lastHurt) mouthTick = lastTick;
        lastHurt = local.hurtTime;
        if (grounded && !local.onGround() && local.getDeltaMovement().y > .05
                && !local.getAbilities().flying && !local.isInWater() && !local.isPassenger()) jumpTick = lastTick;
        grounded = local.onGround();
        var current = local.position();
        double dx = current.x-previous.x, dz = current.z-previous.z;
        double distance = Math.sqrt(dx*dx+dz*dz);
        previous = current;
        if (local.isDeadOrDying()) { moving = false; mouthTick = jumpTick = -1000; return; }
        if (grounded && !local.isPassenger() && distance > .0025 && distance < 2 && Asset.DATA != null) {
            double yaw = Math.toRadians(local.getYRot());
            boolean reverse = dx * -Math.sin(yaw) + dz * Math.cos(yaw) < -distance*.15;
            if (!moving || reverse != backward) { phase = 0; rollOrigin = roll; }
            backward = reverse; moving = true;
            var track = Asset.DATA.clips().get(reverse ? "walkback" : "walk").get("rotation");
            phase += .05 * Math.clamp(distance/.215, .08, 2.5);
            double cycles = Math.floor(phase/track.duration());
            roll = rollOrigin + cycles*track.sample(track.duration(),0) + track.sample(phase%track.duration(),0);
        } else {
            moving = false;
            // Settle to an upright face when stopping; never snap halfway through a roll.
            double upright = Math.rint(roll/TURN)*TURN;
            roll += (upright-roll)*.4;
            if (Math.abs(upright-roll) < .001) roll = upright;
        }
    }

    public static void attack(Entity target) {
        var mc = Minecraft.getInstance();
        if (enabled(mc) && target instanceof LivingEntity && target != mc.player) mouthTick = mc.player.tickCount;
    }

    public static void damage(Entity victim, DamageSource source) {
        var mc = Minecraft.getInstance();
        if (enabled(mc) && (victim == mc.player || source.getEntity() == mc.player)) mouthTick = mc.player.tickCount;
    }

    public static Pose capture(float age) {
        float partial = Math.clamp(age-lastTick,0,1);
        float rotation = (float)(previousRoll+(roll-previousRoll)*partial);
        float y = 0, sx = 1, sy = 1, sz = 1;
        double jump = (age-jumpTick)/20.0;
        if (Asset.DATA != null && jump >= 0) {
            var clip = Asset.DATA.clips().get("jump");
            var scale = clip.get("scale");
            if (jump <= scale.duration()) {
                y = clip.get("translation").sample(jump,0);
                sx = scale.sample(jump,0); sy = scale.sample(jump,1); sz = scale.sample(jump,2);
            }
        }
        return new Pose(rotation,y,sx,sy,sz,age-mouthTick >= 0 && age-mouthTick < 6);
    }

    private static void clear() {
        world = player = null; previous = null;
        roll = previousRoll = phase = rollOrigin = 0;
        lastTick = lastHurt = 0; mouthTick = jumpTick = -1000;
        moving = backward = grounded = false;
    }
}
