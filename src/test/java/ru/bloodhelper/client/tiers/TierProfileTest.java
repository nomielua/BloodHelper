package ru.bloodhelper.client.tiers;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class TierProfileTest {
    private TierProfile parse(String provider,String json) {return TierProfile.parse(provider,JsonParser.parseString(json).getAsJsonObject());}
    @Test void cisSnapshotNormalizesModesAndRanks() {var p=parse("CIS","{\"tiers\":{\"sword\":\"lt3\",\"netherite\":\"ht2\",\"axe\":\"unknown\"}}");assertEquals("HT2",p.select("BEST").tier());assertEquals("nethpot",p.select("BEST").mode());assertNull(p.select("axe"));}
    @Test void myTiersDoesNotShowPeakAsCurrentOrRestrictedPlayers() {var p=parse("MY","{\"swordTiers\":[\"LT3\"],\"axePeakTiers\":[\"HT1\"],\"netherpotTiers\":[\"HT5\"]}");assertEquals("LT3",p.select("BEST").tier());assertNull(p.select("axe"));assertEquals("HT5",p.select("nethpot").tier());assertTrue(parse("MY","{\"_fullyRestricted\":true,\"swordTiers\":[\"HT1\"]}").ranks().isEmpty());}
    @Test void aTiersUsesCurrentRanks() {assertEquals("LT4",parse("A","{\"ranks\":{\"NPOT\":\"LT4\"}}").select("nethpot").tier());}
    @Test void pvpSkipsRetiredAndInvalidWireValues() {var p=parse("PVP","{\"rankings\":{\"sword\":{\"tier\":3,\"pos\":0},\"axe\":{\"tier\":1,\"pos\":1,\"retired\":true},\"pot\":{\"tier\":1,\"pos\":2},\"uhc\":{\"tier\":1.5,\"pos\":0}}}");assertEquals("HT3",p.select("BEST").tier());assertEquals(1,p.ranks().size());}
    @Test void unknownDoesNotBecomeLowestRank() {assertNull(parse("MC","{}").select("BEST"));assertNull(parse("CIS","{\"tiers\":{\"sword\":\"LT9\"}}").select("BEST"));}
}
