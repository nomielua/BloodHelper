package ru.bloodhelper.client.modules;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;

/** Groups display entries, not network messages. Original signatures remain available for deletion. */
public final class ChatMessageGroups {
    public record Result(GuiMessage message, boolean replacesPrevious) {}
    private record Group(Component key, GuiMessage display, List<GuiMessage> originals) {}
    private final IdentityHashMap<Component, Group> groups = new IdentityHashMap<>();
    private final LinkedList<Group> order = new LinkedList<>();
    private final int capacity;
    private int retained;

    public ChatMessageGroups(int capacity) {
        if (capacity < 2) throw new IllegalArgumentException("capacity");
        this.capacity = capacity;
    }

    public Result accept(Component key, GuiMessage incoming, GuiMessage previous, boolean enabled) {
        Group group = previous == null ? null : groups.get(previous.content());
        boolean repeat = enabled && group != null && group.key.equals(key)
                && Objects.equals(previous.tag(), incoming.tag())
                && previous.source() == incoming.source()
                && (previous.signature() == null) == (incoming.signature() == null)
                && group.originals.size() < capacity;
        var originals = new ArrayList<GuiMessage>();
        if (repeat) { originals.addAll(group.originals); forget(group); }
        originals.add(incoming);
        GuiMessage display = remember(key, originals);
        return new Result(display, repeat);
    }

    /** Other chat mods may wrap the constructor argument after our modifier has run. */
    public void rebind(Component prepared, GuiMessage stored) {
        Group group = groups.get(prepared);
        if (group == null || prepared == stored.content()) return;
        Group rebound = new Group(group.key, stored, group.originals);
        groups.remove(prepared); groups.put(stored.content(), rebound);
        int index = order.indexOf(group);
        if (index >= 0) order.set(index, rebound);
    }

    /** Returns true only when a hidden/grouped signature was handled, leaving normal vanilla deletion alone. */
    public boolean delete(MessageSignature signature, List<GuiMessage> messages) {
        if (signature == null) return false;
        for (int i = 0; i < messages.size(); i++) {
            Group group = groups.get(messages.get(i).content());
            if (group == null || group.originals.size() < 2) continue;
            var remaining = new ArrayList<>(group.originals);
            if (!remaining.removeIf(message -> signature.equals(message.signature()))) continue;
            forget(group);
            if (remaining.isEmpty()) messages.remove(i);
            else messages.set(i, remember(group.key, remaining));
            return true;
        }
        return false;
    }

    private GuiMessage remember(Component key, List<GuiMessage> originals) {
        GuiMessage newest = originals.getLast();
        // A fresh wrapper keeps the suffix outside the server's style/click/hover component.
        var content = Component.empty().append(newest.content());
        if (originals.size() > 1)
            content.append(Component.literal(" (×" + originals.size() + ")").withStyle(ChatFormatting.GRAY));
        var display = new GuiMessage(newest.addedTime(), content, newest.signature(), newest.source(), newest.tag());
        Group group = new Group(key.copy(), display, List.copyOf(originals));
        groups.put(content, group); order.addLast(group); retained += originals.size();
        while (retained > capacity) forget(order.getFirst());
        return display;
    }

    private void forget(Group group) {
        groups.remove(group.display.content()); order.remove(group); retained -= group.originals.size();
    }

    public int retainedMessages() { return retained; }
    public void clear() { groups.clear(); order.clear(); retained = 0; }
}
