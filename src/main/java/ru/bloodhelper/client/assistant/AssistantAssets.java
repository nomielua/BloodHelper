package ru.bloodhelper.client.assistant;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.function.*;
import java.util.zip.*;

/** Fixed, publicly attributed downloads. Nothing is downloaded or executed on class load. */
public final class AssistantAssets {
    public static final String MODEL_NAME = "Qwen2.5 0.5B Instruct · Q4_0";
    public static final String MODEL_PAGE = "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF";
    public static final String ENGINE_PAGE = "https://github.com/ggml-org/llama.cpp/releases/tag/b11719";
    public static final long MODEL_BYTES = 428730208L;
    public static final long ENGINE_BYTES = 19662517L;
    private static final String MODEL_SHA = "7671c0c304e6ce5a7fc577bcb12aba01e2c155cc2efd29b2213c95b18edaf6ed";
    private static final String ENGINE_SHA = "1b1234d208a8b851cc27cd3d96b850d1547a4e5cfc5cd75f0a9fdd1d4c5bea20";
    private static final String MODEL_URL = "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/9217f5db79a29953eb74d5343926648285ec7e67/qwen2.5-0.5b-instruct-q4_0.gguf";
    private static final String ENGINE_URL = "https://github.com/ggml-org/llama.cpp/releases/download/b11719/llama-b11719-bin-win-cpu-x64.zip";
    private final Path root;
    private volatile InputStream downloading;

    public AssistantAssets(Path root) { this.root = root.toAbsolutePath().normalize(); }
    record Engine(String file, String url, long bytes, String sha, boolean linux) {}
    static Engine engine(String os, String arch) {
        os = os.toLowerCase(Locale.ROOT); arch = arch.toLowerCase(Locale.ROOT);
        if (!(arch.equals("amd64") || arch.equals("x86_64"))) return null;
        if (os.startsWith("windows")) return new Engine("llama-b11719-win-cpu-x64.zip", ENGINE_URL, ENGINE_BYTES, ENGINE_SHA, false);
        if (os.equals("linux")) return new Engine("llama-b11719-bin-ubuntu-x64.tar.gz",
                "https://github.com/ggml-org/llama.cpp/releases/download/b11719/llama-b11719-bin-ubuntu-x64.tar.gz",
                17968546L, "2c50edd1422cdc686a1620923a7dda9a33634509566d2821155fb3d4879510a3", true);
        return null;
    }
    private static Engine engine() { return engine(System.getProperty("os.name", ""), System.getProperty("os.arch", "")); }
    public static boolean supported() { return engine() != null; }
    public static boolean linux() { return engine() != null && engine().linux; }
    public static String requirements(boolean ru) {
        String text = ru ? "Qwen2.5-0.5B-Instruct (0,49 млрд параметров). Модель: 429 МБ, вместе с движком: 449 МБ. ОЗУ дополнительно: примерно 600–900 МиБ, зависит от ПК."
                : "Qwen2.5-0.5B-Instruct (0.49B parameters). Model: 429 MB; with engine: 449 MB. Additional RAM: roughly 600–900 MiB, depending on your PC.";
        return linux() ? text.replace("449", "447") + (ru ? " Linux x64." : " Linux x64.") : text;
    }
    public Path model() { return root.resolve("qwen2.5-0.5b-instruct-q4_0.gguf"); }
    private Path archive() { return root.resolve(Objects.requireNonNull(engine()).file); }
    public boolean installed() {
        try { return supported() && regular(model(), MODEL_BYTES) && regular(archive(), engine().bytes); }
        catch (IOException error) { return false; }
    }
    public void install(BooleanSupplier cancelled, DoubleConsumer progress) throws IOException {
        if (!supported()) throw new IOException("unsupported_platform");
        Files.createDirectories(root);
        if (Files.isSymbolicLink(root)) throw new IOException("invalid_install_directory");
        download(MODEL_URL, model(), MODEL_BYTES, MODEL_SHA, cancelled, v -> progress.accept(v * .95));
        download(engine().url, archive(), engine().bytes, engine().sha, cancelled, v -> progress.accept(.95 + v * .05));
        for (String name : List.of("QWEN_APACHE_2.0.txt", "LLAMA_CPP_MIT.txt")) {
            try (InputStream input = AssistantAssets.class.getResourceAsStream("/assets/bloodhelper/assistant/" + name)) {
                if (input != null) Files.copy(input, root.resolve(name), StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }
    public Runnable downloadCancellation() {
        InputStream input = downloading;
        return () -> {
            if (input != null) try { input.close(); } catch (IOException ignored) { }
        };
    }
    /** Verify both files on a worker before executing a fresh extraction of the pinned engine. */
    public Path prepare(BooleanSupplier cancelled) throws IOException {
        if (!supported() || !verified(model(), MODEL_BYTES, MODEL_SHA, cancelled)
                || !verified(archive(), engine().bytes, engine().sha, cancelled)) throw new IOException("install_required");
        Path run = Files.createTempDirectory(root, "runtime-");
        if (linux()) {
            try (InputStream input = new GZIPInputStream(Files.newInputStream(archive()))) {
                extractLinux(input, run, cancelled);
                Path executable = run.resolve("llama-server");
                Files.setPosixFilePermissions(executable, java.nio.file.attribute.PosixFilePermissions.fromString("rwx------"));
                if (!Files.isExecutable(executable)) throw new IOException("linux_execute");
                return executable;
            } catch (IOException | RuntimeException error) { removeRuntime(run); throw error; }
        }
        long total = 0; int count = 0;
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(archive()))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null;) {
                check(cancelled);
                if (++count > 256) throw new IOException("invalid_engine_archive");
                if (entry.isDirectory()) continue;
                String path = entry.getName().replace('\\', '/');
                if (path.startsWith("/") || path.contains(":") || Arrays.asList(path.split("/")).contains(".."))
                    throw new IOException("invalid_engine_path");
                String name = path.substring(path.lastIndexOf('/') + 1);
                // Only the server, its libraries, and license files are materialised. No shell scripts.
                if (!(name.equals("llama-server.exe") || name.endsWith(".dll") || name.startsWith("LICENSE"))) continue;
                Path dest = run.resolve(name);
                try (OutputStream output = Files.newOutputStream(dest, StandardOpenOption.CREATE_NEW)) {
                    byte[] buffer = new byte[65536];
                    for (int read; (read = zip.read(buffer)) != -1;) {
                        check(cancelled); total += read;
                        if (total > 256L * 1024 * 1024) throw new IOException("engine_too_large");
                        output.write(buffer, 0, read);
                    }
                }
            }
            Path executable = run.resolve("llama-server.exe");
            if (!Files.isRegularFile(executable)) throw new IOException("engine_missing");
            return executable;
        } catch (IOException error) { removeRuntime(run); throw error; }
    }
    /** Materialize only native binaries/libraries. Archive aliases become copies, never filesystem links. */
    static void extractLinux(InputStream input, Path run, BooleanSupplier cancelled) throws IOException {
        var aliases = new LinkedHashMap<String, String>();
        long total = 0; int count = 0;
        try (var tar = new org.apache.commons.compress.archivers.tar.TarArchiveInputStream(input)) {
            for (var entry = tar.getNextEntry(); entry != null; entry = tar.getNextEntry()) {
                check(cancelled);
                if (++count > 256 || !tar.canReadEntryData(entry)) throw new IOException("invalid_engine_archive");
                String name = archiveName(entry.getName());
                if (entry.isDirectory()) continue;
                if (!linuxFile(name)) continue;
                if (entry.isSymbolicLink() || entry.isLink()) {
                    String target = archiveName(entry.getLinkName());
                    if (!linuxFile(target) || name.equals(target) || aliases.putIfAbsent(name, target) != null)
                        throw new IOException("invalid_engine_link");
                    continue;
                }
                if (!entry.isFile() || entry.isSparse()) throw new IOException("invalid_engine_entry");
                try (var output = Files.newOutputStream(run.resolve(name), StandardOpenOption.CREATE_NEW)) {
                    byte[] buffer = new byte[65536];
                    for (int read; (read = tar.read(buffer)) != -1;) {
                        check(cancelled); total += read;
                        if (total > 256L * 1024 * 1024) throw new IOException("engine_too_large");
                        output.write(buffer, 0, read);
                    }
                }
            }
        }
        for (int pass = 0; !aliases.isEmpty() && pass < 16; pass++) {
            for (var it = aliases.entrySet().iterator(); it.hasNext();) {
                var alias = it.next(); Path target = run.resolve(alias.getValue());
                if (!Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS)) continue;
                total += Files.size(target);
                if (total > 256L * 1024 * 1024) throw new IOException("engine_too_large");
                Files.copy(target, run.resolve(alias.getKey())); it.remove();
            }
        }
        if (!aliases.isEmpty()) throw new IOException("invalid_engine_link");
        if (!Files.isRegularFile(run.resolve("llama-server"), LinkOption.NOFOLLOW_LINKS)) throw new IOException("engine_missing");
    }
    private static boolean linuxFile(String name) {
        return name.equals("llama-server") || name.matches("lib[a-zA-Z0-9_-]+\\.so(?:\\.[0-9]+)*") || name.startsWith("LICENSE");
    }
    private static String archiveName(String raw) throws IOException {
        String path = raw.replace('\\', '/');
        if (path.startsWith("/") || path.contains(":") || Arrays.asList(path.split("/")).contains("..")) throw new IOException("invalid_engine_path");
        return path.substring(path.lastIndexOf('/') + 1);
    }
    public static void removeRuntime(Path directory) {
        if (directory == null) return;
        try (var files = Files.walk(directory)) {
            for (Path path : files.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
        } catch (IOException ignored) { /* A closing process may briefly retain its DLLs. */ }
    }
    private void download(String url, Path dest, long bytes, String sha, BooleanSupplier cancelled,
                          DoubleConsumer progress) throws IOException {
        if (verified(dest, bytes, sha, cancelled)) { progress.accept(1); return; }
        Path part = dest.resolveSibling(dest.getFileName() + ".part");
        Files.deleteIfExists(part);
        try {
            URLConnection connection = connection(URI.create(url));
            long advertised = connection.getContentLengthLong();
            if (advertised >= 0 && advertised != bytes) throw new IOException("download_size_changed");
            MessageDigest digest = digest(); long size = 0;
            try (InputStream input = connection.getInputStream();
                 OutputStream output = Files.newOutputStream(part, StandardOpenOption.CREATE_NEW)) {
                downloading = input; byte[] buffer = new byte[65536];
                for (int read; (read = input.read(buffer)) != -1;) {
                    check(cancelled); size += read;
                    if (size > bytes) throw new IOException("download_too_large");
                    digest.update(buffer, 0, read); output.write(buffer, 0, read);
                    progress.accept(size / (double)bytes);
                }
            } finally { downloading = null; }
            check(cancelled);
            if (size != bytes || !HexFormat.of().formatHex(digest.digest()).equals(sha)) throw new IOException("download_checksum");
            Files.move(part, dest, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(part); }
    }
    private static URLConnection connection(URI uri) throws IOException {
        throw new IOException("offline_edition");
    }
    private static boolean regular(Path path, long size) throws IOException {
        return Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) && Files.size(path) == size;
    }
    private static boolean verified(Path file, long bytes, String sha, BooleanSupplier cancelled) throws IOException {
        if (!regular(file, bytes)) return false;
        MessageDigest digest = digest();
        try (InputStream input = Files.newInputStream(file)) {
            byte[] buffer = new byte[65536];
            for (int read; (read = input.read(buffer)) != -1;) { check(cancelled); digest.update(buffer, 0, read); }
        }
        return HexFormat.of().formatHex(digest.digest()).equals(sha);
    }
    private static MessageDigest digest() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    static void check(BooleanSupplier cancelled) throws InterruptedIOException {
        if (cancelled.getAsBoolean() || Thread.currentThread().isInterrupted()) throw new InterruptedIOException("cancelled");
    }
}
