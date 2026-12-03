package ru.bloodhelper.client.music;

import java.lang.reflect.Field;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class MediaOwnerControlTest {
    @TempDir Path directory;
    @Test void suspendStopsLocalPlaybackEvenWhenMetadataAlreadyOffAndNeverChangesLibrary() throws Exception {
        var controller=new LocalMusicController(directory.resolve("library.json"));
        var service=new MediaService(MediaBridgePlatform.UNSUPPORTED);
        Field local=MediaService.class.getDeclaredField("localMusic");local.setAccessible(true);local.set(service,controller);
        service.setPreferredSource(LocalMusicController.SOURCE);
        // A local GUI can play while metadata polling is already disabled.
        Field track=LocalMusicPlayer.class.getDeclaredField("playing");track.setAccessible(true);track.setBoolean(controller.player(),true);
        assertFalse(service.isEnabled());service.suspendPlayback();assertFalse(track.getBoolean(controller.player()));
        assertEquals(LocalMusicController.SOURCE,service.preferredSource());
        assertEquals(0,service.seekTo(100,"stale"));assertEquals(0,service.addFavorite("stale"));assertFalse(service.setVolume(.5,"stale"));
        service.playPause();service.next();service.previous();assertFalse(track.getBoolean(controller.player()));
        Field suspended=LocalMusicController.class.getDeclaredField("suspended");suspended.setAccessible(true);assertTrue(suspended.getBoolean(controller));
        service.setControlsAllowed(true);assertFalse(suspended.getBoolean(controller));assertFalse(track.getBoolean(controller.player()),"restoration must not auto-play");
        service.close();
    }
}
