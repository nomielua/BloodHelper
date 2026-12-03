package ru.bloodhelper.client.policy;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class ServerModuleRuleTest {
    static ServerModuleRule rule(String json) { return ServerModuleRule.parse(JsonParser.parseString(json).getAsJsonObject()); }
    @ParameterizedTest @ValueSource(strings = {"bloodstone.gg", " BLOODSTONE.GG. ", "bloodstone.gg:25565", "bloodstone.gg:25566", "play.bloodstone.gg", "eu.play.bloodstone.gg:12345"})
    void explicitBanCoversBloodstoneAndItsSubdomains(String address) {
        assertTrue(rule("{\"banned-ips\":[\"bloodstone.gg\",\"*.bloodstone.gg\"]}").blocks(address));
    }
    @ParameterizedTest @ValueSource(strings = {"evilbloodstone.gg", "bloodstone.gg.evil.test", "bloodstone.gg@evil.test", "other.example", "127.0.0.1", "http://bloodstone.gg", "", "bloodstone.gg:0", "bloodstone.gg:65536", "bloodstone.gg:abc"})
    void unrelatedServersAndInvalidAddressesDoNotMatch(String address) {
        assertFalse(rule("{\"banned-ips\":[\"bloodstone.gg\",\"*.bloodstone.gg\"]}").blocks(address));
    }
    @Test void layoutsAreAllowedByDefaultIncludingBloodstone() {
        for (String host : new String[]{"bloodstone.gg", "play.bloodstone.gg", "other.example", null})
            assertTrue(ServerModuleRule.allows(ServerModuleRule.DEFAULTS, "inventoryProfiles", host));
    }
    @Test void ipsDefaultsTrueAndFalseDisablesOnlyTheAddressList() {
        assertTrue(rule("{\"banned-ips\":[\"bloodstone.gg\"]}").blocks("bloodstone.gg"));
        assertFalse(rule("{\"ips\":false,\"banned-ips\":[\"bloodstone.gg\"]}").blocks("bloodstone.gg"));
        assertFalse(rule("{}").blocks("bloodstone.gg"));
        assertFalse(rule("{\"ips\":true,\"banned-ips\":[]}").blocks("bloodstone.gg"));
    }
    @Test void exactDomainDoesNotSilentlyIncludeSubdomainsAndWildcardDoesNotIncludeApex() {
        assertFalse(rule("{\"banned-ips\":[\"bloodstone.gg\"]}").blocks("play.bloodstone.gg"));
        assertFalse(rule("{\"banned-ips\":[\"*.bloodstone.gg\"]}").blocks("bloodstone.gg"));
    }
    @Test void explicitPortsAndDefaultMinecraftPortMatchPrecisely() {
        var standard = rule("{\"banned-ips\":[\"example.org:25565\"]}");
        assertTrue(standard.blocks("example.org")); assertTrue(standard.blocks("EXAMPLE.ORG.:25565"));
        assertFalse(standard.blocks("example.org:25566"));
        var custom = rule("{\"banned-ips\":[\"127.0.0.1:25566\",\"*.example.org:25566\"]}");
        assertTrue(custom.blocks("127.0.0.1:25566")); assertFalse(custom.blocks("127.0.0.1"));
        assertTrue(custom.blocks("play.example.org:25566")); assertFalse(custom.blocks("play.example.org"));
    }
    @Test void numericIpv6AndInternationalDomainsAreNormalizedWithoutDns() {
        var ipv6 = rule("{\"banned-ips\":[\"[2001:db8::1]:25565\",\"::ffff:192.0.2.1\"]}");
        assertTrue(ipv6.blocks("[2001:0db8:0:0:0:0:0:1]"));
        assertFalse(ipv6.blocks("[2001:db8::1]:25566"));
        assertTrue(ipv6.blocks("192.0.2.1"));
        assertTrue(rule("{\"banned-ips\":[\"пример.рф\"]}").blocks("xn--e1afmkfd.xn--p1ai"));
    }
    @ParameterizedTest @ValueSource(strings = {"", "*", "*bloodstone.gg", "foo.*.gg", "https://bloodstone.gg", "bloodstone.gg/a", "bloodstone.gg@evil.test", "bloodstone.gg..", "-bad.gg", "bad-.gg", "bad..gg", "example.org:0", "example.org:65536", "example.org:abc", "[::1", "[example.org]", "[::1]oops", "256.1.2.3", "001.2.3.4", "*.127.0.0.1", "[fe80::1%eth0]"})
    void malformedBanEntriesRejectTheDocumentInsteadOfSilentlyFailing(String value) {
        var json = new com.google.gson.JsonObject(); var list = new com.google.gson.JsonArray(); list.add(value); json.add("banned-ips", list);
        assertThrows(IllegalArgumentException.class, () -> ServerModuleRule.parse(json));
    }
    @ParameterizedTest @ValueSource(strings = {"{\"ips\":\"false\"}", "{\"ips\":null}", "{\"banned-ips\":null}", "{\"banned-ips\":\"bloodstone.gg\"}", "{\"banned-ips\":[false]}", "{\"banned-ips\":[null]}"})
    void wrongJsonTypesAreRejected(String json) { assertThrows(RuntimeException.class, () -> rule(json)); }
    @Test void localWorldAndDisconnectClearStaleServerAddress() {
        assertNull(ServerModuleRule.contextAddress(true, true, "bloodstone.gg"));
        assertNull(ServerModuleRule.contextAddress(false, false, "bloodstone.gg"));
        assertEquals("bloodstone.gg", ServerModuleRule.contextAddress(true, false, "bloodstone.gg"));
        assertFalse(rule("{\"banned-ips\":[\"bloodstone.gg\",\"*.bloodstone.gg\"]}").blocks(null));
    }
}
