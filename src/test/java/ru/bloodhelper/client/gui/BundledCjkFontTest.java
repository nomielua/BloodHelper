package ru.bloodhelper.client.gui;

import java.io.ByteArrayInputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BundledCjkFontTest {
    @Test void reconstructedFontIsExactlyTheOriginalAndStreamsHaveIndependentPositions() throws Exception {
        try (var first = BundledCjkFont.open(); var second = BundledCjkFont.open()) {
            byte[] original = first.readAllBytes();
            assertEquals(BundledCjkFont.LENGTH, original.length);
            assertEquals(BundledCjkFont.SHA256, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(original)));
            assertArrayEquals(original, second.readAllBytes());
        }
        assertNull(getClass().getResource("/assets/bloodhelper/font/cjk.ttf"), "Do not also package the uncompressed duplicate");
    }
    @Test void damagedCompressedDataFailsBeforeAnyFontIsUsed() throws Exception {
        byte[] bytes;
        try (var source = getClass().getResourceAsStream(BundledCjkFont.RESOURCE)) { bytes = source.readAllBytes(); }
        bytes[bytes.length / 2] ^= 0x40;
        assertThrows(java.io.IOException.class, () -> BundledCjkFont.decode(new ByteArrayInputStream(bytes)));
        assertThrows(java.io.IOException.class, () -> BundledCjkFont.decode(new ByteArrayInputStream(new byte[0])));
    }
    @Test void vanillaFontDefinitionsStillUseSameProviderMetricsAndFontName() throws Exception {
        for (String filename : new String[]{"ui.json", "ui_medium.json"}) {
            try (var source = getClass().getResourceAsStream("/assets/bloodhelper/font/" + filename)) {
                String json = new String(source.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                assertTrue(json.contains("bloodhelper:cjk.ttf"));
                assertTrue(json.contains("\"type\": \"ttf\""));
                assertTrue(json.contains("\"oversample\": 2.0"));
            }
        }
    }
}
