package ru.bloodhelper.client.notifications;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DesktopNotificationServiceTest {
    private static final DesktopNotification NOTICE = new DesktopNotification("BLOODHELPER", "Test data", false);
    private static final class Fake implements DesktopNotificationService.Backend {
        final AtomicInteger calls = new AtomicInteger(), clears = new AtomicInteger();
        final CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1), cleared = new CountDownLatch(1);
        volatile boolean foreground, block, fail;
        @Override public boolean supported() { return true; }
        @Override public boolean foreground(long window) {
            entered.countDown();
            if (block) try { assertTrue(release.await(2, TimeUnit.SECONDS)); }
            catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            return foreground;
        }
        @Override public boolean show(long window, DesktopNotification message) {
            calls.incrementAndGet(); if (fail) throw new IllegalStateException("native unavailable"); return true;
        }
        @Override public void clear() { clears.incrementAndGet(); cleared.countDown(); }
    }

    @Test void actualForegroundWindowWinsEvenBeforeTheNextClientTick() throws Exception {
        var fake = new Fake(); fake.foreground = true;
        try (var service = new DesktopNotificationService(fake)) {
            service.context(true, false, 1, 99); service.submit(NOTICE);
            assertTrue(fake.entered.await(2, TimeUnit.SECONDS));
            service.context(false, true, 2, 99);
            assertTrue(fake.cleared.await(2, TimeUnit.SECONDS));
            assertEquals(0, fake.calls.get());
        }
    }

    @Test void refocusWhileWorkerLoadsNativeLibrariesCancelsTheOldNotification() throws Exception {
        var fake = new Fake(); fake.block = true;
        try (var service = new DesktopNotificationService(fake)) {
            service.context(true, false, 1, 99); service.submit(NOTICE);
            assertTrue(fake.entered.await(2, TimeUnit.SECONDS));
            service.context(true, true, 1, 99);
            service.context(true, false, 1, 99); // a second Alt-Tab must not revive the old event
            fake.release.countDown();
            assertTrue(fake.cleared.await(2, TimeUnit.SECONDS));
            assertEquals(0, fake.calls.get());
        }
    }

    @Test void sessionSwitchAndDisableCancelQueuedBursts() throws Exception {
        var fake = new Fake(); fake.block = true;
        try (var service = new DesktopNotificationService(fake)) {
            service.context(true, false, 1, 99); service.submit(NOTICE);
            assertTrue(fake.entered.await(2, TimeUnit.SECONDS));
            for (int i = 0; i < 100; i++) service.submit(NOTICE);
            service.context(false, false, 2, 99);
            fake.release.countDown();
            assertTrue(fake.cleared.await(2, TimeUnit.SECONDS));
            assertEquals(0, fake.calls.get());
        }
    }

    @Test void nativeFailureBecomesStatusAndCleanupWithoutPropagating() throws Exception {
        var fake = new Fake(); fake.fail = true;
        try (var service = new DesktopNotificationService(fake)) {
            service.context(true, false, 1, 99); service.submit(NOTICE);
            assertTrue(fake.cleared.await(2, TimeUnit.SECONDS));
            assertEquals("unavailable", service.status()); assertEquals(1, fake.calls.get());
        }
    }

    @Test void closeCancelsAnInFlightNotificationAndRemovesNativeIcon() throws Exception {
        var fake = new Fake(); fake.block = true;
        var service = new DesktopNotificationService(fake);
        service.context(true, false, 1, 99); service.submit(NOTICE);
        assertTrue(fake.entered.await(2, TimeUnit.SECONDS));
        service.close(); fake.release.countDown();
        assertTrue(fake.cleared.await(2, TimeUnit.SECONDS));
        assertEquals(0, fake.calls.get());
        service.submit(NOTICE);
    }
}
