package ru.bloodhelper.client.music;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MediaDisplayTransitionTest {
    private static final long NOW = 10_000_000_000L;
    private static MediaSnapshot song(String title, String token) {
        return new MediaSnapshot(title,"Artist",5000,120000,true,new byte[]{1,2,3},7,true,token,0,false,
                1,NOW,true,.4,token,0,false,new MediaFavoriteState("yandex",true,false,0,false,"ready"));
    }
    @Test void shortEmptyObservationKeepsOneFrozenVisualWithoutOldControls() {
        var view=new MediaDisplayTransition();var song=song("First","0123456789abcdef0123456789abcdef");
        assertSame(song,view.observe(song,NOW));
        var frozen=view.observe(MediaSnapshot.empty(),NOW+100_000_000L);
        assertTrue(view.holding());assertEquals("First",frozen.title());assertEquals(5100,frozen.positionMs());
        assertFalse(frozen.canSeek());assertFalse(frozen.canControlVolume());assertFalse(frozen.favorite().canAdd());
        assertEquals(5100,frozen.playbackPosition(NOW+600_000_000L));
        assertSame(frozen,view.observe(MediaSnapshot.empty(),NOW+500_000_000L));
        assertArrayEquals(song.artwork(),frozen.artwork());
    }
    @Test void realNextSongImmediatelyReplacesRetentionAndLongDisconnectClearsIt() {
        var view=new MediaDisplayTransition();var first=song("First","0123456789abcdef0123456789abcdef");
        var next=song("Second","fedcba9876543210fedcba9876543210");
        view.observe(first,NOW);view.observe(MediaSnapshot.empty(),NOW+100_000_000L);
        assertSame(next,view.observe(next,NOW+200_000_000L));assertFalse(view.holding());
        assertFalse(view.observe(MediaSnapshot.empty(),NOW+1_000_000_000L).available());assertFalse(view.holding());
    }
    @Test void explicitResetAndInitiallyEmptySessionNeverResurrectOldSong() {
        var view=new MediaDisplayTransition();assertFalse(view.observe(MediaSnapshot.empty(),NOW).available());
        view.observe(song("First","0123456789abcdef0123456789abcdef"),NOW);
        view.clear();assertFalse(view.observe(MediaSnapshot.empty(),NOW+1).available());
    }
}
