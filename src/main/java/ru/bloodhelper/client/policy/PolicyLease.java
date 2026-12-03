package ru.bloodhelper.client.policy;

/** Failure discards permissions immediately, even after a previous successful fetch. */
final class PolicyLease {
    private final long duration;
    private ModulePolicy current;
    private long acceptedAt, highestRevision;
    PolicyLease(long duration) { this.duration = duration; }
    ModulePolicy current() { return current; }
    boolean accept(ModulePolicy fetched, long now) {
        if (fetched != null && fetched.revision() < highestRevision) fetched = null;
        if (fetched != null) { highestRevision = fetched.revision(); acceptedAt = now; }
        boolean changed = !java.util.Objects.equals(current, fetched);
        current = fetched;
        return changed;
    }
    boolean expire(long now) {
        if (current == null || now - acceptedAt < duration) return false;
        current = null; return true;
    }
}
