package ru.bloodhelper.client.music;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.*;
import javax.sound.sampled.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalMusicDecoderTest {
    @TempDir Path temp;
    @Test void mp3InfoHeaderBitrateDoesNotDistortDuration() throws Exception {
        Path file=temp.resolve("info-header.mp3");
        try(var input=getClass().getResourceAsStream("mp3-info-header.mp3")) { assertNotNull(input);Files.copy(input,file); }
        long duration=Mp3Duration.milliseconds(file.toFile());
        assertTrue(Math.abs(duration-10000)<100,"Actual MPEG frame duration: "+duration);
        assertEquals(duration,Mp3Duration.milliseconds(file.toFile()),"Stable cached frame scan");
    }
    @Test void bundledCodecsDecodeWavMp3AndOggWithoutAudioHardware() throws Exception {
        for (String extension : new String[]{"wav", "mp3", "ogg"}) {
            Path file = temp.resolve("tone." + extension);
            try (var input = getClass().getResourceAsStream("tone." + extension)) {
                assertNotNull(input); Files.copy(input, file);
            }
            AudioFileFormat metadata = AudioSystem.getAudioFileFormat(file.toFile());
            try (AudioInputStream encoded = AudioSystem.getAudioInputStream(file.toFile())) {
                AudioFormat source = encoded.getFormat();
                AudioFormat format = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, source.getSampleRate(), 16,
                        source.getChannels(), source.getChannels() * 2, source.getSampleRate(), false);
                try (AudioInputStream pcm = LocalMusicPlayer.decode(file.toFile(), metadata, format, encoded)) {
                    assertTrue(LocalMusicPlayer.durationMs(metadata, pcm) > 0, extension + " duration");
                    byte[] decoded = pcm.readNBytes(44100);
                    assertTrue(decoded.length > 16000, extension + " decoded PCM");
                    boolean nonzero = false; for (byte sample : decoded) nonzero |= sample != 0;
                    assertTrue(nonzero, extension + " audible samples");
                }
            }
        }
    }
}
