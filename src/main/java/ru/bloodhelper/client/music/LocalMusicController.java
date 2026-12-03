package ru.bloodhelper.client.music;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

/** Library IO and native file dialogs are separate from the audio and client threads. */
public final class LocalMusicController implements AutoCloseable {
    public static final String SOURCE = "bloodhelper:local";
    private final LocalMusicLibrary library;
    private final LocalMusicPlayer player = new LocalMusicPlayer();
    private final ExecutorService io = Executors.newSingleThreadExecutor(r -> {
        Thread worker = new Thread(r, "bloodhelper-music-library"); worker.setDaemon(true); return worker;
    });
    private volatile boolean ready, busy = true, closed, suspended;
    private volatile String notice = "Loading library…";
    private volatile Set<String> missing = Set.of();
    private final java.util.concurrent.atomic.AtomicReference<Double> pendingVolume = new java.util.concurrent.atomic.AtomicReference<>();
    private final java.util.concurrent.atomic.AtomicBoolean savingVolume = new java.util.concurrent.atomic.AtomicBoolean();
    public LocalMusicController(Path storage) {
        library = new LocalMusicLibrary(storage);
        io.execute(() -> {
            try { library.load(); refreshMissing(); ready = true; notice = ""; }
            catch (Exception failure) { notice = "Music library could not be read; existing file was preserved"; }
            finally { busy = false; }
        });
    }
    public void setSuspended(boolean value) { if (suspended == value) return; suspended = value; if (value) player.stop(); }
    public LocalMusicLibrary library() { return library; }
    public LocalMusicPlayer player() { return player; }
    public boolean busy() { return busy; }
    public String notice() { return notice; }
    public boolean missing(String id) { return missing.contains(id); }
    public boolean ready() { return ready; }
    public synchronized void run(Action action) {
        if (suspended || closed || busy || !ready) return;
        busy = true; notice = "";
        io.execute(() -> {
            try { if (suspended || closed) return; action.run(); refreshMissing(); player.refresh(library.find(player.trackId())); }
            catch (Exception failure) { notice = safeError(failure); }
            finally { busy = false; }
        });
    }
    @FunctionalInterface public interface Action { void run() throws Exception; }
    private static String safeError(Exception failure) {
        String message = failure.getMessage();
        return message == null || message.isBlank() ? "Could not complete this action" : message.replaceAll("[\\p{Cntrl}]", " ");
    }
    public void importPaths(Collection<Path> paths) {
        run(() -> {
            List<Path> files = new ArrayList<>();
            for (Path path : paths) {
                if (Files.isDirectory(path)) files.addAll(LocalMusicLibrary.folderFiles(path)); else files.add(path);
            }
            var result = library.add(files); notice = "+" + result.added() + " · skipped: " + result.skipped();
        });
    }
    public void rename(String id, String title) { run(() -> { library.rename(id, title); notice = "Saved"; }); }
    public void remove(String id) { run(() -> { library.remove(id); if (player.trackId().equals(id)) player.stop(); notice = "Removed from library; file kept"; }); }
    public void relink(String id, Path file) { run(() -> { library.relink(id, file); notice = "Link restored"; }); }
    public void relinkFolder(Path folder) {
        run(() -> { var result = library.relinkFolder(folder); notice = "Restored: " + result.restored() + " · missing: " + result.missing(); });
    }
    public void play(String id) {
        if (suspended || !ready || closed) return;
        var track = library.find(id); if (track != null) player.play(track, library.volume());
    }
    public void next(int direction) {
        List<LocalMusicLibrary.Track> tracks = library.tracks();
        for (int i = 0; i < tracks.size(); i++) if (tracks.get(i).id().equals(player.trackId())) {
            for (int step = 1; step <= tracks.size(); step++) {
                var next = tracks.get(Math.floorMod(i + direction * step, tracks.size()));
                if (!missing(next.id())) { play(next.id()); return; }
            }
            return;
        }
    }
    public long favorite(String id) { if (!id.equals(player.trackId()) || busy) return 0; run(() -> library.favorite(id)); return 1; }
    /** Preserve the final drag value while coalescing intermediate writes. */
    public void rememberVolume() {
        if (suspended || !ready || closed) return;
        pendingVolume.set(player.snapshot().volume()); scheduleVolume();
    }
    private void scheduleVolume() {
        if (!savingVolume.compareAndSet(false, true)) return;
        io.execute(() -> {
            try { Double value; while ((value = pendingVolume.getAndSet(null)) != null) library.volume(value); }
            catch (Exception failure) { notice = safeError(failure); }
            finally { savingVolume.set(false); if (pendingVolume.get() != null && !closed) scheduleVolume(); }
        });
    }
    private void refreshMissing() {
        Set<String> values = new HashSet<>();
        for (var track : library.tracks()) if (!Files.isRegularFile(track.file())) values.add(track.id());
        missing = Set.copyOf(values);
    }
    /** Explicit chooser only; cancelling does not modify the library. Manual paths remain available. */
    public void choose(boolean directory, boolean multiple, Consumer<List<Path>> selected) {
        if (suspended || busy || !ready || closed) return;
        Thread picker = new Thread(() -> {
            try {
                javax.swing.SwingUtilities.invokeAndWait(() -> {
                    javax.swing.JFileChooser chooser = new javax.swing.JFileChooser();
                    chooser.setDialogTitle(directory ? "BloodHelper · Music folder" : "BloodHelper · MP3 / WAV / OGG");
                    chooser.setFileSelectionMode(directory ? javax.swing.JFileChooser.DIRECTORIES_ONLY : javax.swing.JFileChooser.FILES_ONLY);
                    chooser.setMultiSelectionEnabled(multiple);
                    if (!directory) chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("MP3, WAV, OGG", "mp3", "wav", "ogg"));
                    if (chooser.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) {
                        java.io.File[] files = multiple ? chooser.getSelectedFiles() : new java.io.File[]{chooser.getSelectedFile()};
                        List<Path> paths = Arrays.stream(files).filter(Objects::nonNull).map(java.io.File::toPath).toList();
                        if (!paths.isEmpty() && !closed && !suspended) selected.accept(paths);
                    }
                });
            } catch (Exception | LinkageError unavailable) { notice = "File chooser unavailable; paste a file or folder path"; }
        }, "bloodhelper-music-picker");
        picker.setDaemon(true); picker.start();
    }
    @Override public void close() { closed = true; player.close(); io.shutdown(); }
}
