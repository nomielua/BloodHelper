package ru.bloodhelper.client.policy;

import java.util.Set;

/** Restrictions compose with GitHub/server policy; local settings never pass through this store. */
public final class ClientControlPolicy {
    private static volatile ControlSnapshot snapshot = ControlSnapshot.empty();
    private static volatile ControlSnapshot.Global global = ControlSnapshot.Global.empty();
    private static volatile boolean damagedCache;
    private static volatile long generation, restrictionGeneration;
    private static Restrictions lastRestrictions = new Restrictions(false, Set.of());
    private record Restrictions(boolean disabled, Set<String> denied) {}
    private static void changedRestrictions() {
        var denied = new java.util.HashSet<>(global.disabledModules()); denied.addAll(snapshot.deviceDisabledModules());
        var next = new Restrictions(!enabled(), Set.copyOf(denied));
        if (!lastRestrictions.equals(next)) { lastRestrictions = next; restrictionGeneration++; }
    }
    public static long restrictionGeneration() { return restrictionGeneration; }
    private ClientControlPolicy() {}
    public static ControlSnapshot snapshot() { return snapshot; }
    public static ControlSnapshot.Global global() { return global; }
    public static boolean cacheDamaged() { return damagedCache; }
    public static long generation() { return generation; }
    public static String publicUid() { return snapshot.publicUid(); }
    public static boolean enabled() { return !damagedCache && !snapshot.clientDisabled(); }
    public static boolean allows(String id) { return enabled() && ModulePolicy.MODULES.contains(id)
            && !global.disabledModules().contains(id) && !snapshot.deviceDisabledModules().contains(id); }
    /** Both mutation methods are called on the client thread, never the transport thread. */
    public static boolean accept(ControlSnapshot next) {
        if (next == null || next.revision() < snapshot.revision()) return false;
        boolean changed = damagedCache || !snapshot.equals(next);
        snapshot = next; damagedCache = false;
        changed |= acceptGlobal(new ControlSnapshot.Global(next.revision(),next.globalDisabledModules(),next.generatedAt(),global.announcement()));
        if (changed) generation++;
        changedRestrictions();
        return changed;
    }
    public static boolean acceptGlobal(ControlSnapshot.Global next) {
        if (next == null || next.revision() < global.revision() || next.equals(global)) return false;
        global = next; generation++; changedRestrictions(); return true;
    }
    public static void restore(ControlSnapshot cached,ControlSnapshot.Global cachedGlobal,boolean damaged) {
        snapshot = cached == null ? ControlSnapshot.empty() : cached;
        global = cachedGlobal == null ? ControlSnapshot.Global.empty() : cachedGlobal;
        if (snapshot.revision() > global.revision()) global = new ControlSnapshot.Global(snapshot.revision(),snapshot.globalDisabledModules(),snapshot.generatedAt(),global.announcement());
        damagedCache = damaged; generation++; changedRestrictions();
    }
    public static String status(boolean russian) {
        if (damagedCache) return russian ? "Не удалось проверить сохранённый статус · ожидаем сервис" : "Saved status could not be verified · waiting for service";
        if (!enabled()) return russian ? "BloodHelper отключён владельцем сервиса" : "BloodHelper disabled by the service owner";
        return russian ? "Отключено владельцем сервиса" : "Disabled by the service owner";
    }
}
