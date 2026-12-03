package ru.bloodhelper.client.music;

/** Explicit private-D-Bus integration probe; never run on a desktop session bus. */
public final class LinuxMediaIntegrationProbe {
    public static void main(String[] args) throws Exception {
        if (args.length != 1 || !"--private-session-mpris".equals(args[0])
                || !"1".equals(System.getenv("BLOODHELPER_PRIVATE_MPRIS_FIXTURE")))
            throw new IllegalArgumentException("Only run from the disposable MPRIS fixture");
        try (var media = new MediaService(MediaBridgePlatform.LINUX)) {
            media.setPreferredSource("org.mpris.MediaPlayer2.bloodhelper_fixture");
            media.start();
            long deadline = System.nanoTime() + 8_000_000_000L;
            while (!media.snapshot().available() && System.nanoTime() < deadline) Thread.sleep(30);
            MediaSnapshot initial = media.snapshot();
            require(initial.available() && initial.canSeek() && initial.canControlVolume(), "Native snapshot/capabilities " + media.diagnostic());
            require(initial.title().startsWith("Трек"), "Unicode metadata");
            require(media.sources().activeId().equals(media.preferredSource()), "Selected source");
            require(media.seekTo(4000, initial.trackToken()) > 0, "Seek queued");
            deadline = System.nanoTime() + 5_000_000_000L;
            while (!media.snapshot().seekAccepted() && System.nanoTime() < deadline) Thread.sleep(30);
            require(media.snapshot().seekAccepted(), "Native seek acknowledgment");
            require(media.setVolume(.45), "Volume queued");
            deadline = System.nanoTime() + 5_000_000_000L;
            while (!media.snapshot().volumeAccepted() && System.nanoTime() < deadline) Thread.sleep(30);
            require(media.snapshot().volumeAccepted() && Math.abs(media.snapshot().volume() - .45) < .02, "Native volume acknowledgment");
            media.playPause();
            deadline = System.nanoTime() + 5_000_000_000L;
            while (!"paused".equals(media.status()) && System.nanoTime() < deadline) Thread.sleep(30);
            require("paused".equals(media.status()), "Selected native transport");
            media.setEnabled(false);
            require(!media.snapshot().available(), "Disabled clears snapshot immediately");
            media.setEnabled(true);
            deadline = System.nanoTime() + 8_000_000_000L;
            while (!media.snapshot().available() && System.nanoTime() < deadline) Thread.sleep(30);
            require(media.snapshot().available() && !media.snapshot().playing(), "Reconnect does not autoplay");
            media.close();
            media.start();
            require(!media.isEnabled() && !media.snapshot().available(), "Close is final");
        }
        System.out.println("LINUX_MPRIS_JAVA_INTEGRATION_PASS");
    }
    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
