package ru.bloodhelper.client.resourcepack;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ServerPackSessionTest {
    private final ServerPackSession session = new ServerPackSession();
    private final Object connection = new Object();
    private final UUID first = UUID.randomUUID(), second = UUID.randomUUID();

    @Test void allOfferedPacksMustApplyBeforeTheSetIsComplete() {
        assertCounts(0, 0, 0);
        session.offer(connection, first);
        session.offer(connection, second);
        assertCounts(0, 2, 0);
        session.result(connection, second, true);
        assertCounts(1, 2, 0);
        session.result(connection, first, true);
        assertCounts(2, 2, 0);
    }

    @Test void aLaterPackReturnsTheAlreadyAppliedSetToPending() {
        session.offer(connection, first);
        session.result(connection, first, true);
        assertCounts(1, 1, 0);
        session.offer(connection, second);
        assertCounts(1, 2, 0);
    }

    @Test void aFailureIsNotHiddenByAnAppliedOrNewlyOfferedPack() {
        session.offer(connection, first);
        session.result(connection, first, false);
        session.offer(connection, second);
        assertCounts(0, 2, 1);
        session.result(connection, second, true);
        assertCounts(1, 2, 1);
        session.offer(connection, UUID.randomUUID());
        assertCounts(1, 3, 1);
    }

    @Test void retryingTheFailedUuidClearsOnlyItsFailureAndCountsItOnce() {
        session.offer(connection, first);
        session.offer(connection, second);
        session.result(connection, first, false);
        session.result(connection, second, false);
        session.offer(connection, first);
        assertCounts(0, 2, 1);
        session.result(connection, first, true);
        assertCounts(1, 2, 1);
    }

    @Test void replacingAnAppliedUuidRequiresASecondSuccessfulReload() {
        session.offer(connection, first);
        session.offer(connection, second);
        session.result(connection, first, true);
        session.result(connection, second, true);
        session.offer(connection, first);
        assertCounts(1, 2, 0);
        session.result(connection, first, true);
        assertCounts(2, 2, 0);
    }

    @Test void repeatedAndUnknownFeedbackCannotInflateTotals() {
        session.offer(connection, first);
        session.result(connection, first, true);
        session.result(connection, first, true);
        session.result(connection, second, true);
        session.result(connection, second, false);
        assertCounts(1, 1, 0);
    }

    @Test void popRemovesOnlyTheRequestedPackAndIgnoresItsLateFeedback() {
        session.offer(connection, first);
        session.offer(connection, second);
        session.result(connection, second, true);
        session.result(connection, first, false);
        session.pop(connection, Optional.of(first));
        assertCounts(1, 1, 0);
        session.result(connection, first, false);
        session.result(connection, first, true);
        assertCounts(1, 1, 0);
    }

    @Test void popAllReturnsToWaitingEvenWhenSomePacksFailed() {
        session.offer(connection, first);
        session.offer(connection, second);
        session.result(connection, first, false);
        session.pop(connection, Optional.empty());
        session.result(connection, second, true);
        assertCounts(0, 0, 0);
    }

    @Test void anotherConnectionCannotChangeTheCurrentSession() {
        Object foreign = new Object();
        session.offer(connection, first);
        session.result(foreign, first, true);
        session.result(foreign, first, false);
        session.pop(foreign, Optional.empty());
        assertCounts(0, 1, 0);
    }

    @Test void reconnectingClearsOldPacksAndIgnoresOldConnectionFeedback() {
        session.offer(connection, first);
        session.result(connection, first, true);
        Object reconnected = new Object();
        session.offer(reconnected, second);
        session.result(connection, first, false);
        session.result(connection, second, true);
        session.pop(connection, Optional.empty());
        assertCounts(0, 1, 0);
        session.result(reconnected, second, true);
        assertCounts(1, 1, 0);
    }

    @Test void disablingOrDisconnectingDropsStateButDoesNotActOnAnyPack() {
        session.offer(connection, first);
        session.result(connection, first, false);
        session.clear();
        session.result(connection, first, true);
        session.pop(connection, Optional.empty());
        assertCounts(0, 0, 0);
        session.offer(connection, second);
        assertCounts(0, 1, 0);
    }

    private void assertCounts(int completed, int total, int failed) {
        assertEquals(new ServerPackSession.Counts(completed, total, failed), session.counts());
    }
}
