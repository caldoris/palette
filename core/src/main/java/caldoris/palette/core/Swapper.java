package caldoris.palette.core;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Date;

public final class Swapper {
    private Swapper() {
    }

    public static void main(String[] args) throws Exception {
        String pid = args[0];
        Path oldJar = Paths.get(args[1]);
        Path staged = Paths.get(args[2]);
        Path target = Paths.get(args[3]);
        Path log = Paths.get(args[4]);

        while (alive(pid)) Thread.sleep(1000L);

        for (int attempt = 0; attempt < 90; attempt++) {
            try {
                if (!Files.exists(staged)) {
                    log(log, "staged file is gone, nothing to do: " + staged);
                    return;
                }
                if (Files.exists(oldJar)) Files.delete(oldJar);
                if (!Files.exists(oldJar)) {
                    Files.move(staged, target, StandardCopyOption.REPLACE_EXISTING);
                    log(log, "updated: " + oldJar.getFileName() + " -> " + target.getFileName());
                    return;
                }
            } catch (IOException ignored) {
            }
            Thread.sleep(1000L);
        }
        log(log, "gave up: could not replace " + oldJar + " (update stays staged at " + staged + ")");
    }

    private static boolean alive(String pid) {
        try {
            boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");
            ProcessBuilder builder = windows
                    ? new ProcessBuilder("tasklist", "/FI", "PID eq " + pid, "/NH")
                    : new ProcessBuilder("kill", "-0", pid);
            builder.redirectErrorStream(true);
            Process process = builder.start();
            if (!windows) return process.waitFor() == 0;
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.contains(pid)) return true;
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    private static void log(Path file, String message) {
        try {
            Files.write(file, (new Date() + " " + message + System.lineSeparator()).getBytes(Charset.forName("UTF-8")),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
        }
    }
}
