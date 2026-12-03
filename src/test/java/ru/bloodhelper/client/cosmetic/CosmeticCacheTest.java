package ru.bloodhelper.client.cosmetic;

import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static ru.bloodhelper.client.cosmetic.CosmeticRosterTest.*;

class CosmeticCacheTest {
    @AfterEach void resetFacade() { CosmeticNames.clear(); }
    @Test void grantsExpireOnMonotonicLeaseWhileUidRemainsAnHonestIdentity() throws Exception {
        var time = new AtomicLong(5);
        var cache = new CosmeticCache(time::get);
        cache.acceptRoster(roster(1, "#123456"));
        cache.acceptSelf("1", "#123456", OWNER.toString(), "nomielua", false);
        assertEquals(0x123456, cache.color(OWNER, "nomielua", false).orElseThrow());
        time.addAndGet(CosmeticCache.LEASE_NANOS);
        assertTrue(cache.color(OWNER, "nomielua", false).isEmpty());
        assertEquals("UID: 1", cache.uidLabel(false));
    }
    @Test void staleRevisionCannotRestoreAnOldColorOrRefreshItsLease() throws Exception {
        var time = new AtomicLong(5);
        var cache = new CosmeticCache(time::get);
        cache.acceptRoster(roster(2, "#123456"));
        time.incrementAndGet(); cache.acceptRoster(roster(1, "#FFFFFF"));
        assertEquals(0x123456, cache.color(OWNER, "nomielua", false).orElseThrow());
        time.addAndGet(CosmeticCache.LEASE_NANOS - 1);
        assertTrue(cache.color(OWNER, "nomielua", false).isEmpty());
    }
    @Test void selfAndTabUseTheSameFreshColorAndNullSelfColorRevokesIt() throws Exception {
        var time = new AtomicLong(5);
        var cache = new CosmeticCache(time::get);
        cache.acceptRoster(roster(1, "#123456"));
        time.incrementAndGet(); cache.acceptSelf("1", "#AB00CD", OWNER.toString(), "nomielua", false);
        assertEquals(0xAB00CD, cache.color(OWNER, "nomielua", false).orElseThrow());
        assertTrue(cache.color(OTHER, "nomielua", false).isEmpty());
        time.incrementAndGet(); cache.acceptSelf("1", null, OWNER.toString(), "nomielua", false);
        assertTrue(cache.color(OWNER, "nomielua", false).isEmpty());
    }
    @Test void newerPublicRevocationOverridesAnOlderSelfGrant() throws Exception {
        var time = new AtomicLong(5);
        var cache = new CosmeticCache(time::get);
        cache.acceptSelf("1", "#AB00CD", OWNER.toString(), "nomielua", false);
        time.incrementAndGet(); cache.acceptRoster(CosmeticRoster.parse(json(2, "")));
        assertTrue(cache.color(OWNER, "nomielua", false).isEmpty());
    }
    @Test void unboundOrInvalidSelfClaimsNeverProduceColor() {
        var cache = new CosmeticCache(() -> 5);
        cache.acceptSelf("1", "#AB00CD", null, "nomielua", false);
        assertTrue(cache.color(OWNER, "nomielua", false).isEmpty());
        cache.acceptSelf("BH-000004", "#AB00CD", OWNER.toString(), "nomielua", false);
        assertTrue(cache.color(OWNER, "nomielua", false).isEmpty());
        cache.acceptSelf("1", "#AB00CD", OWNER.toString(), "nomielua", false);
        assertTrue(cache.color(null, "nomielua", false).isEmpty());
    }
    @Test void streamPrivacySuppressesColorAndUidEvenAfterTheyWereFetched() throws Exception {
        var cache = new CosmeticCache(() -> 5);
        cache.acceptRoster(roster(1, "#123456"));
        cache.acceptSelf("1", "#123456", OWNER.toString(), "nomielua", false);
        assertTrue(cache.color(OWNER, "nomielua", true).isEmpty());
        assertEquals("UID: —", cache.uidLabel(true));
        assertEquals("UID: 1", cache.uidLabel(false));
    }
    @Test void disabledClientCannotRenderColorsAndTimeoutCannotReenableIt() throws Exception {
        var time = new AtomicLong(5);
        var cache = new CosmeticCache(time::get);
        cache.acceptSelf("1", "#123456", OWNER.toString(), "nomielua", true);
        cache.acceptRoster(roster(1, "#123456"));
        assertTrue(cache.color(OWNER, "nomielua", false).isEmpty());
        time.addAndGet(CosmeticCache.LEASE_NANOS * 2);
        cache.acceptRoster(roster(2, "#123456"));
        assertTrue(cache.color(OWNER, "nomielua", false).isEmpty());
    }
    @Test void footerUsesNumericUidOrPlaceholderNeverAConstantOrWireUid() {
        var cache = new CosmeticCache(() -> 5);
        assertEquals("UID: —", cache.uidLabel(false));
        for (String invalid : new String[]{null, "", "0", "01", "BH-000004", "-1", "1000000000000", "1\n"}) {
            cache.acceptSelf(invalid, null, null, null, false);
            assertEquals("UID: —", cache.uidLabel(false));
        }
        cache.acceptSelf("734", null, null, null, false);
        assertEquals("UID: 734", cache.uidLabel(false));
        cache.clear(); assertEquals("UID: —", cache.uidLabel(false));
    }
    @Test void facadeSharesTheExactRgbWithFooterAndForcesOpaqueArgb() throws Exception {
        CosmeticNames.acceptRoster(roster(1, "#123456"));
        CosmeticNames.acceptSelf("1", "#123456", OWNER.toString(), "nomielua", false);
        int tab = CosmeticNames.color(OWNER, "nomielua", false).orElseThrow();
        assertEquals(0xFF000000 | tab, CosmeticNames.displayColor(OWNER, "nomielua", 0xFFAABBCC, false));
        assertEquals(0xFFAABBCC, CosmeticNames.displayColor(OWNER, "nomielua", 0xFFAABBCC, true));
        assertEquals("UID: 1", CosmeticNames.uidLabel(false));
        CosmeticNames.clear(); assertTrue(CosmeticNames.color(OWNER, "nomielua", false).isEmpty());
    }
}
