package ru.bloodhelper.client.resourcepack;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PackOfferPolicyTest {
    @Test void trustUsesDomainBoundariesAndValidPorts() {
        for (String address : new String[]{"bloodstone.gg", "BLOODSTONE.GG:25565", "play.bloodstone.gg", "bloodstone.gg.", " bloodstone.gg "})
            assertTrue(PackOfferPolicy.isBloodstoneAddress(address), address);
        for (String address : new String[]{"evilbloodstone.gg", "bloodstone.gg.evil.test", "bloodstone.gg@evil.test", "http://bloodstone.gg", "127.0.0.1", "bloodstone.gg:0", "bloodstone.gg:65536", "bloodstone.gg:foo", "bloodstone.gg:25565:25565", "bloodstone.gg..", "", "unrelated.example"})
            assertFalse(PackOfferPolicy.isBloodstoneAddress(address), address);
        assertFalse(PackOfferPolicy.isBloodstoneAddress(null));
    }

    @Test void onlyActualRemoteHttpUrlsAreHandled() {
        assertNotNull(PackOfferPolicy.remoteUrl("https://github.com/Trard/bloodstone3/releases/latest/download/BloodStone.zip"));
        assertNotNull(PackOfferPolicy.remoteUrl("http://bloodstone.gg/pack.zip?v=2"));
        assertNotNull(PackOfferPolicy.remoteUrl("https://cdn.example.net/private-server-pack-v3.zip"));
        for (String invalid : new String[]{"file:///etc/passwd", "jar:https://example.com/a.zip", "https://user:pw@example.com/a.zip", "https://example.com/a.zip#fragment", "https:///bad", "garbage", "https://example.com/white space"})
            assertNull(PackOfferPolicy.remoteUrl(invalid), invalid);
        assertNull(PackOfferPolicy.remoteUrl(null));
    }
}
