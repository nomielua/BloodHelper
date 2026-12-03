package ru.bloodhelper.client.modules;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/** Reads the audited LegendaryWeaponFramework PDC format; it never infers an activation from movement. */
final class LegendaryCooldownData {
    static final int MAX_METADATA_KEYS = 128;
    private static final Pattern COOLDOWN_KEY = Pattern.compile("bloodstone:[a-z0-9_]{1,112}cooldown");
    private static final Pattern WEAPON_TYPE = Pattern.compile("[a-z0-9_]{1,64}");
    private static final Pattern MODEL = Pattern.compile("bloodstone:tools/([a-z0-9_]{1,64})/[a-z0-9_./-]{1,128}");
    private static final Map<String, Meaning> KNOWN = Map.of(
            "bloodstone:uwlegendary_lyogkayabulava_primarycooldown", new Meaning("lyogkayabulava", "BOOST"),
            "bloodstone:teleportcooldown", new Meaning("dragonkatana", "TELEPORT"),
            "bloodstone:shadowcooldown", new Meaning("shadowblade", "SHADOW"),
            "bloodstone:shieldcooldown", new Meaning("excalibur", "SHIELD"),
            "bloodstone:hornandmore_shrink_ray_abilitycooldown", new Meaning("shrinkray", "SHRINK"),
            "bloodstone:reaperscythemeleecooldown", new Meaning("reaperscythe", "REAP"),
            "bloodstone:hornandmore_poseidon_abilitycooldown", new Meaning("poseidontrident", "WAVE"));

    record Timer(String abilityKey, long deadlineEpochTicks, String icon) {}
    record Weapon(String weaponKey, String itemKey, List<Timer> timers) {}
    private record Meaning(String weapon, String icon) {}

    private LegendaryCooldownData() {}

    static Optional<Weapon> parse(Map<String, ?> pdc, String itemModel, String baseItem) {
        if (pdc == null || pdc.size() > MAX_METADATA_KEYS
                || !Byte.valueOf((byte) 1).equals(pdc.get("bloodstone:islegendaryweapon"))) return Optional.empty();
        List<Timer> timers = new ArrayList<>();
        for (var entry : pdc.entrySet()) {
            String key = entry.getKey();
            // The provider writes PersistentDataType.LONG, not a string, floating point number or duration.
            if (key == null || !COOLDOWN_KEY.matcher(key).matches() || !(entry.getValue() instanceof Long stamp)
                    || stamp <= 0) continue;
            Meaning known = KNOWN.get(key);
            timers.add(new Timer(key, stamp, known == null ? "ABILITY" : known.icon()));
        }
        if (timers.isEmpty()) return Optional.empty();
        timers.sort(Comparator.comparing(Timer::abilityKey));
        String weapon = weaponKey(pdc, itemModel, timers);
        String itemKey;
        if (pdc.get("bloodstone:uuid") instanceof byte[] uuid && uuid.length > 0 && uuid.length <= 256) {
            // The server uses a serialized UUID. Treat those bytes as an opaque identity; never deserialize them.
            itemKey = "uuid:" + UUID.nameUUIDFromBytes(uuid);
        } else {
            // Without an instance id, preserve each named ability on this recognizable weapon type.
            String base = baseItem != null && baseItem.length() <= 128 ? baseItem : "unknown";
            itemKey = weapon + "/" + base;
        }
        return Optional.of(new Weapon(weapon, itemKey, List.copyOf(timers)));
    }

    private static String weaponKey(Map<String, ?> pdc, String itemModel, List<Timer> timers) {
        if (pdc.get("ulegendary:weapon_type") instanceof String type && WEAPON_TYPE.matcher(type).matches())
            return "bloodstone:" + type;
        for (Timer timer : timers) {
            Meaning known = KNOWN.get(timer.abilityKey());
            if (known != null) return "bloodstone:" + known.weapon();
        }
        if (itemModel != null) {
            var matcher = MODEL.matcher(itemModel);
            if (matcher.matches()) return "bloodstone:" + matcher.group(1);
        }
        return "bloodstone:legendary";
    }
}
