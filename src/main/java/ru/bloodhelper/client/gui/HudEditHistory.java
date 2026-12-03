package ru.bloodhelper.client.gui;

import java.util.ArrayDeque;
import java.util.Objects;

/** A bounded, session-local undo stack. Callers store immutable values, never live config objects. */
public final class HudEditHistory<T> {
    private record Edit<T>(T before, T after) { }
    private final int limit;
    private final ArrayDeque<Edit<T>> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    public HudEditHistory(int limit) { this.limit = Math.max(1, limit); }
    public void clear() { undo.clear(); redo.clear(); }
    public boolean canUndo() { return !undo.isEmpty(); }
    public boolean canRedo() { return !redo.isEmpty(); }
    public void record(T before, T after) {
        if (Objects.equals(before, after)) return;
        undo.addLast(new Edit<>(before, after));
        while (undo.size() > limit) undo.removeFirst();
        redo.clear();
    }
    public T undo() { if (undo.isEmpty()) return null; var edit = undo.removeLast(); redo.addLast(edit); return edit.before; }
    public T redo() { if (redo.isEmpty()) return null; var edit = redo.removeLast(); undo.addLast(edit); return edit.after; }
}
