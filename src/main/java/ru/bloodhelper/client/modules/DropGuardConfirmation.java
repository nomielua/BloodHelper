package ru.bloodhelper.client.modules;

import java.util.Objects;
import java.util.function.BiPredicate;
import java.util.function.UnaryOperator;

/** One authorization is valid only for the same item/context and a new physical press. */
public final class DropGuardConfirmation<T> {
    public static final long WINDOW_NANOS = 2_000_000_000L;
    private final BiPredicate<T, T> equal;
    private final UnaryOperator<T> copy;
    private Object context;
    private T fingerprint;
    private long firstToken, startedAt, consumedToken, lastAttemptToken;

    public DropGuardConfirmation(BiPredicate<T, T> equal, UnaryOperator<T> copy) {
        this.equal = equal; this.copy = copy;
    }
    /** true means this exact operation was explicitly confirmed; false must cancel vanilla. */
    public boolean confirm(Object context, T fingerprint, long physicalPress, long now) {
        if (physicalPress <= 0 || physicalPress == consumedToken || physicalPress <= lastAttemptToken) return false;
        lastAttemptToken = physicalPress;
        if (this.context != null && Objects.equals(this.context, context)
                && equal.test(this.fingerprint, fingerprint) && now >= startedAt
                && now - startedAt <= WINDOW_NANOS) {
            if (physicalPress <= firstToken) return false; // OS repeat must not renew the deadline.
            consumedToken = physicalPress;
            clearPending();
            return true;
        }
        this.context = context; this.fingerprint = copy.apply(fingerprint);
        firstToken = physicalPress; startedAt = now;
        return false;
    }
    public void expire(long now) { if (context != null && (now < startedAt || now - startedAt > WINDOW_NANOS)) clearPending(); }
    public void reset() { clearPending(); consumedToken = lastAttemptToken = 0; }
    private void clearPending() { context = null; fingerprint = null; firstToken = startedAt = 0; }
}
