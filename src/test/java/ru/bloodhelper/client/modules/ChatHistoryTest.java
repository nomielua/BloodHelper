package ru.bloodhelper.client.modules;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ChatHistoryTest {
    @Test void groupsOnlyConsecutiveEqualComponentsAndRetainsRawMessages() {
        ChatHistory<String> history = new ChatHistory<>(500);
        history.add("a", "Reward", "one", Instant.EPOCH);
        history.add("a", "Reward", "two", Instant.EPOCH.plusSeconds(1));
        history.add("b", "Other", null, Instant.EPOCH.plusSeconds(2));
        history.add("a", "Reward", "three", Instant.EPOCH.plusSeconds(3));
        var filtered = history.rows("REWARD", true);
        assertEquals(2, filtered.size());
        assertEquals(2, filtered.getFirst().count());
        assertEquals(1, filtered.getLast().count());
        assertEquals(Instant.EPOCH.plusSeconds(1), filtered.getFirst().latest().receivedAt());
        assertEquals(4, history.rows("", false).size());
    }

    @Test void deletesSignedMessagesFromGroupedViewsAndBoundsMemory() {
        ChatHistory<String> history = new ChatHistory<>(3);
        for (int i = 0; i < 4; i++) history.add("same", "Message", i, Instant.EPOCH);
        assertEquals(3, history.size());
        history.delete(2);
        assertEquals(2, history.rows("", true).getFirst().count());
        history.delete(null);
        assertEquals(2, history.size());
        history.setCapacity(1);
        assertEquals(1, history.size());
        assertEquals(3, history.rows("", false).getFirst().latest().signature());
        history.clear();
        assertEquals(0, history.size());
    }
}
