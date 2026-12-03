package ru.bloodhelper.client.modules;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Bounded received messages. Grouping is a view, so disabling it never loses repeats. */
public final class ChatHistory<T> {
    public record Entry<T>(long id, Instant receivedAt, T value, String text, Object signature) {}
    public record Row<T>(Entry<T> latest, int count) {}
    private int capacity;
    private final List<Entry<T>> entries = new ArrayList<>();
    private long sequence;

    public ChatHistory(int capacity) {
        setCapacity(capacity);
    }

    public void add(T value, String text, Object signature, Instant receivedAt) {
        entries.add(new Entry<>(++sequence, receivedAt, // null means the restored message has no saved date
                
                Objects.requireNonNull(value), Objects.requireNonNull(text), signature));
        if (entries.size() > capacity) entries.remove(0);
    }

    public List<Row<T>> rows(String query, boolean collapse) {
        String needle = query == null ? "" : query.toLowerCase(Locale.ROOT);
        List<Row<T>> grouped = new ArrayList<>();
        for (Entry<T> entry : entries) {
            int lastIndex = grouped.size() - 1;
            if (collapse && lastIndex >= 0 && grouped.get(lastIndex).latest.value.equals(entry.value)) {
                Row<T> previous = grouped.get(lastIndex);
                grouped.set(lastIndex, new Row<>(entry, previous.count + 1));
            } else grouped.add(new Row<>(entry, 1));
        }
        // Filter after grouping: an intervening hidden message must still break a run.
        return grouped.stream().filter(row -> row.latest.text.toLowerCase(Locale.ROOT).contains(needle)).toList();
    }

    public void delete(Object signature) {
        if (signature != null) entries.removeIf(entry -> signature.equals(entry.signature));
    }
    public int size() { return entries.size(); }
    public void clear() { entries.clear(); }
    public void setCapacity(int capacity) {
        if (capacity < 1) throw new IllegalArgumentException("capacity must be positive");
        this.capacity = capacity;
        if (entries.size() > capacity) entries.subList(0, entries.size() - capacity).clear();
    }
}
