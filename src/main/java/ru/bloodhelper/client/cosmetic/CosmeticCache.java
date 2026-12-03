package ru.bloodhelper.client.cosmetic;

import java.time.Duration;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.function.LongSupplier;

/** Immutable snapshots with a short, monotonic display lease. No saved roles or authority live here. */
final class CosmeticCache {
    static final long LEASE_NANOS = Duration.ofMinutes(3).toNanos();
    private record RosterSnapshot(CosmeticRoster roster, long received) {}
    private record Self(String publicUid, UUID uuid, String name, OptionalInt color, NicknamePalette palette, boolean disabled, long received) {
        boolean matches(UUID candidateUuid, String candidateName) {
            return uuid != null && candidateUuid != null && uuid.equals(candidateUuid)
                    && name != null && name.equalsIgnoreCase(candidateName);
        }
    }
    private final LongSupplier clock;
    private volatile RosterSnapshot roster;
    private volatile Self self;

    CosmeticCache(LongSupplier clock) { this.clock = clock; }

    synchronized void acceptRoster(CosmeticRoster value) {
        if (value == null) return;
        RosterSnapshot old = roster;
        if (old == null || value.revision() >= old.roster.revision()) roster = new RosterSnapshot(value, clock.getAsLong());
    }

    synchronized void acceptSelf(String uid, String color, String uuid, String name, boolean disabled) {
        acceptSelf(uid,color,null,uuid,name,disabled);
    }
    synchronized void acceptSelf(String uid,String color,NicknamePalette palette,String uuid,String name,boolean disabled) {
        String publicUid = validUid(uid) ? uid : "";
        UUID boundUuid = CosmeticRoster.canonicalUuid(uuid);
        OptionalInt rgb = CosmeticRoster.parseColor(color);
        boolean bound = !publicUid.isEmpty() && boundUuid != null && CosmeticRoster.validName(name);
        self = new Self(publicUid, bound ? boundUuid : null, bound ? name : null, rgb, palette != null ? palette : rgb.isPresent() ? NicknamePalette.solid(rgb.getAsInt()) : null, disabled, clock.getAsLong());
    }

    OptionalInt color(UUID uuid, String name, boolean privacyHidden) {
        if (privacyHidden || !CosmeticRoster.validName(name)) return OptionalInt.empty();
        Self own = self;
        if (own != null && own.disabled) return OptionalInt.empty();
        RosterSnapshot publicRoster = roster;
        // Both TAB and footer use the same resolution. The self response may update sooner than the public roster.
        if (own != null && own.matches(uuid, name) && fresh(own.received)
                && (publicRoster == null || own.received >= publicRoster.received)) return own.color;
        return publicRoster != null && fresh(publicRoster.received) ? publicRoster.roster.color(uuid, name) : OptionalInt.empty();
    }

    java.util.Optional<NicknamePalette> palette(UUID uuid,String name,boolean privacyHidden) {
        if(privacyHidden||!CosmeticRoster.validName(name))return java.util.Optional.empty();
        Self own=self;if(own!=null&&own.disabled)return java.util.Optional.empty();
        RosterSnapshot publicRoster=roster;
        if(own!=null&&own.matches(uuid,name)&&fresh(own.received)&&(publicRoster==null||own.received>=publicRoster.received))return java.util.Optional.ofNullable(own.palette);
        return publicRoster!=null&&fresh(publicRoster.received)?publicRoster.roster.palette(uuid,name):java.util.Optional.empty();
    }
    String uidLabel(boolean privacyHidden) {
        Self own = self;
        return "UID: " + (privacyHidden || own == null || own.publicUid.isEmpty() ? "—" : own.publicUid);
    }

    synchronized void clear() { roster = null; self = null; }
    private boolean fresh(long received) { long age = clock.getAsLong() - received; return age >= 0 && age < LEASE_NANOS; }
    static boolean validUid(String value) { return value != null && value.matches("[1-9][0-9]{0,11}"); }
}
