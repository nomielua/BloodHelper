package ru.bloodhelper.client.music;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class LocalMusicPlayerTest {
    @Test void softwareVolumePreservesSignedStereoSamplesAndSilence() {
        byte[] pcm = {(byte)0xff, 0x7f, 0, (byte)0x80, 0, 0};
        LocalMusicPlayer.applyGain(pcm, pcm.length, .5);
        assertArrayEquals(new byte[]{0, 0x40, 0, (byte)0xc0, 0, 0}, pcm);
        LocalMusicPlayer.applyGain(pcm, pcm.length, 0);
        assertArrayEquals(new byte[6], pcm);
    }
    @Test void closedPlayerCannotStartAndRejectsStaleControls() {
        var player = new LocalMusicPlayer(); player.close();
        assertEquals(0, player.seek(1000, "00000000000000000000000000000000"));
        assertFalse(player.volume(.5, "00000000000000000000000000000000"));
        assertFalse(player.snapshot().available());
    }
}
