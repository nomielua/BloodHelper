package ru.bloodhelper.client.hud;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Selects a bounded, useful set of cards without changing the source events or their lifetime. */
public final class NotificationPolicy {
    public static final int MAX_PENDING = 16;
    private static final long EFFECT_BATCH_MS = 750;
    private NotificationPolicy() {}

    public static int priority(AlertTracker.Notice notice) {
        String key = notice.key();
        if (key.startsWith("armor:")) return 4;
        if (key.startsWith("item:")) return 3;
        if (key.startsWith("feature:cooldownReady:") || key.startsWith("feature:chatMentions:")) return 2;
        if (key.endsWith(":expires") || key.startsWith("effects:expires:")) return 1;
        return 0;
    }

    public static List<AlertTracker.Notice> select(List<AlertTracker.Notice> source, int limit, String language) {
        var ordered = source.stream().sorted(Comparator.comparingLong(AlertTracker.Notice::createdAt)
                .thenComparing(AlertTracker.Notice::key)).toList();
        var cards = new ArrayList<AlertTracker.Notice>();
        var batch = new ArrayList<AlertTracker.Notice>();
        for (var notice : ordered) {
            if (!notice.key().startsWith("effect:") || !notice.key().endsWith(":expires")) {
                cards.add(notice);
                continue;
            }
            if (!batch.isEmpty() && notice.createdAt() - batch.getFirst().createdAt() > EFFECT_BATCH_MS) {
                cards.add(combine(batch, language)); batch.clear();
            }
            batch.add(notice);
        }
        if (!batch.isEmpty()) cards.add(combine(batch, language));
        // Important warnings survive a burst of routine effect updates. Newest wins within a priority.
        cards.sort(Comparator.comparingInt(NotificationPolicy::priority).reversed()
                .thenComparing(Comparator.comparingLong(AlertTracker.Notice::createdAt).reversed())
                .thenComparing(AlertTracker.Notice::key));
        return List.copyOf(cards.subList(0, Math.clamp(limit, 0, Math.min(4, cards.size()))));
    }

    private static AlertTracker.Notice combine(List<AlertTracker.Notice> batch, String language) {
        if (batch.size() == 1) return batch.getFirst();
        var first = batch.getFirst();
        String names = batch.stream().map(AlertTracker.Notice::title).distinct()
                .collect(java.util.stream.Collectors.joining(", "));
        boolean sameTime = batch.stream().allMatch(n -> n.body().equals(first.body()));
        String title = sameTime ? names : "ru".equals(language) ? "Эффекты" : "Effects";
        String body = sameTime ? first.body() : batch.stream().map(n -> n.title() + " — " + n.body())
                .collect(java.util.stream.Collectors.joining("; "));
        return new AlertTracker.Notice("effects:expires:" + first.key(),
                title, body, "effects",
                first.createdAt(), batch.stream().mapToLong(AlertTracker.Notice::expiresAt).min().orElse(first.expiresAt()));
    }
}
