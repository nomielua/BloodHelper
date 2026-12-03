package ru.bloodhelper.client.music;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

/** Platform selection is independent of Minecraft. Launches only bundled bridge code. */
enum MediaBridgePlatform {
    WINDOWS, LINUX, UNSUPPORTED;

    static MediaBridgePlatform current() { return fromName(System.getProperty("os.name", "")); }
    static MediaBridgePlatform fromName(String osName) {
        String name = osName == null ? "" : osName.toLowerCase(Locale.ROOT);
        return name.startsWith("windows") ? WINDOWS : name.equals("linux") ? LINUX : UNSUPPORTED;
    }
    String[] resources() {
        return switch (this) {
            case WINDOWS -> new String[]{"media-bridge.ps1", "media-favorites.ps1", "media-sources.ps1"};
            case LINUX -> new String[]{"media-linux.py"};
            case UNSUPPORTED -> new String[0];
        };
    }
    List<String> arguments(Path directory, String preferredSource) throws IOException {
        var args = new ArrayList<String>();
        if (this == WINDOWS) {
            String windows = System.getenv("SystemRoot");
            if (windows == null || windows.isBlank()) throw new IOException("Windows directory is unavailable");
            args.addAll(List.of(Path.of(windows, "System32", "WindowsPowerShell", "v1.0", "powershell.exe").toString(),
                    "-NoLogo", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-Mta",
                    "-ExecutionPolicy", "Bypass", "-File", directory.resolve("media-bridge.ps1").toString()));
        } else if (this == LINUX) {
            Path python = List.of(Path.of("/usr/bin/python3"), Path.of("/usr/local/bin/python3"), Path.of("/bin/python3"))
                    .stream().filter(Files::isExecutable).findFirst()
                    .orElseThrow(() -> new IOException("missing_python3: install Python 3"));
            // Isolated mode ignores PYTHONPATH, user-site packages and Python env hooks.
            args.addAll(List.of(python.toString(), "-I", "-u", directory.resolve("media-linux.py").toString()));
        } else throw new IOException("unsupported_os");
        if (!preferredSource.isEmpty()) {
            if (this == WINDOWS) args.add("-PreferredSourceBase64");
            args.add(Base64.getEncoder().encodeToString(preferredSource.getBytes(StandardCharsets.UTF_8)));
        }
        return args;
    }
}
