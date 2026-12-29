package caldoris.palette.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.management.ManagementFactory;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Updates {
    private Updates() {
    }

    public enum State {UNKNOWN, CHECKING, UP_TO_DATE, AVAILABLE, DOWNLOADING, DOWNLOADED, FAILED, NO_SOURCE}

    public static final class Info {
        public volatile State state = State.UNKNOWN;
        public volatile String message = "";
        public volatile String newVersion;
        public volatile String source;
        volatile String url;
        volatile String fileName;
        volatile String sha512;
        volatile String sha1;
        volatile Path currentJar;
        volatile String currentHash;
    }

    private static final String MODRINTH = System.getProperty("palette.modrinthApi", "https://api.modrinth.com/v2");
    private static final String GITHUB_API = System.getProperty("palette.githubApi", "https://api.github.com");
    private static final String AGENT = "Palette (Minecraft mod update checker)";
    private static final Pattern GITHUB = Pattern.compile("github\\.com/([^/\\s]+)/([^/\\s#?]+)");
    private static final Map<String, Info> INFOS = new ConcurrentHashMap<String, Info>();
    private static final ExecutorService POOL = Executors.newFixedThreadPool(2, new ThreadFactory() {
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "Palette-Updates");
            t.setDaemon(true);
            return t;
        }
    });
    private static volatile boolean checking;
    private static volatile boolean checkedOnce;

    public static Info info(String modId) {
        Info i = INFOS.get(modId);
        if (i == null) {
            i = new Info();
            Info prev = INFOS.putIfAbsent(modId, i);
            if (prev != null) i = prev;
        }
        return i;
    }

    public static boolean isChecking() {
        return checking;
    }

    public static boolean hasChecked() {
        return checkedOnce;
    }

    public static int availableCount() {
        int n = 0;
        for (Info i : INFOS.values()) {
            if (i.state == State.AVAILABLE) n++;
        }
        return n;
    }

    private static boolean busy(Info i) {
        return i.state == State.DOWNLOADED || i.state == State.DOWNLOADING;
    }

    public static void checkAll(final List<? extends ModInfo> entries) {
        if (checking) return;
        checking = true;
        for (ModInfo e : entries) {
            Info i = info(e.id());
            if (!busy(i)) i.state = State.CHECKING;
        }
        POOL.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    runCheck(entries);
                } catch (Throwable t) {
                    System.err.println("[Palette] Update check failed: " + t);
                } finally {
                    for (ModInfo e : entries) {
                        Info i = info(e.id());
                        if (i.state == State.CHECKING) {
                            i.state = State.FAILED;
                            i.message = "Could not check for updates.";
                        }
                    }
                    checking = false;
                    checkedOnce = true;
                }
            }
        });
    }

    private static void runCheck(List<? extends ModInfo> entries) throws Exception {
        Map<String, ModInfo> byHash = new HashMap<String, ModInfo>();
        for (ModInfo e : entries) {
            Info info = info(e.id());
            if (busy(info)) continue;
            Path jar = e.jar();
            if (jar == null) {
                info.state = State.NO_SOURCE;
                info.message = "Built-in or unpacked mod: can't be updated here.";
                continue;
            }
            info.currentJar = jar;
            try {
                info.currentHash = sha512(jar);
                byHash.put(info.currentHash, e);
            } catch (IOException ex) {
                info.state = State.FAILED;
                info.message = "Could not read the mod file.";
            }
        }

        String mc = Core.platform().gameVersion();
        Map<String, JsonObject> modrinth = byHash.isEmpty() ? new HashMap<String, JsonObject>() : modrinthLatest(new ArrayList<String>(byHash.keySet()), mc);
        List<ModInfo> rest = new ArrayList<ModInfo>();
        for (Map.Entry<String, ModInfo> en : byHash.entrySet()) {
            ModInfo e = en.getValue();
            JsonObject v = modrinth.get(en.getKey());
            if (v == null) {
                rest.add(e);
                continue;
            }
            applyModrinth(info(e.id()), v);
        }

        List<ModInfo> curse = new ArrayList<ModInfo>();
        for (ModInfo e : rest) {
            Info info = info(e.id());
            if (info.state != State.CHECKING) continue;
            try {
                if (!checkGithub(e, info, mc)) curse.add(e);
            } catch (Exception ex) {
                curse.add(e);
            }
        }
        if (!curse.isEmpty()) CurseForge.check(curse, mc);
    }

    private static String firstNonNull(String a, String b) {
        return a != null ? a : b;
    }

    private static String sha512(Path p) throws IOException {
        return digest(p, "SHA-512");
    }

    private static String digest(Path p, String algorithm) throws IOException {
        try {
            MessageDigest md = MessageDigest.getInstance(algorithm);
            InputStream in = Files.newInputStream(p);
            try {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            } finally {
                in.close();
            }
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest()) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }

    static final class Response {
        final int code;
        final String body;

        Response(int code, String body) {
            this.code = code;
            this.body = body;
        }
    }

    static HttpURLConnection open(String url, String method) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestMethod(method);
        c.setInstanceFollowRedirects(true);
        c.setConnectTimeout(10000);
        c.setReadTimeout(20000);
        c.setRequestProperty("User-Agent", AGENT);
        return c;
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            in.close();
        }
        return out.toByteArray();
    }

    private static Response send(HttpURLConnection c) throws IOException {
        int code = c.getResponseCode();
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        String body = in == null ? "" : new String(readAll(in), Json.UTF8);
        return new Response(code, body);
    }

    static Response get(String url, String accept) throws IOException {
        HttpURLConnection c = open(url, "GET");
        if (accept != null) c.setRequestProperty("Accept", accept);
        return send(c);
    }

    static Response post(String url, String json) throws IOException {
        HttpURLConnection c = open(url, "POST");
        c.setRequestProperty("Content-Type", "application/json");
        c.setDoOutput(true);
        OutputStream out = c.getOutputStream();
        try {
            out.write(json.getBytes(Json.UTF8));
        } finally {
            out.close();
        }
        return send(c);
    }

    private static Map<String, JsonObject> modrinthLatest(List<String> hashes, String mc) throws IOException {
        JsonObject body = new JsonObject();
        JsonArray h = new JsonArray();
        for (String s : hashes) h.add(new JsonPrimitive(s));
        body.add("hashes", h);
        body.addProperty("algorithm", "sha512");
        JsonArray loaders = new JsonArray();
        loaders.add(new JsonPrimitive(Core.platform().loaderId()));
        body.add("loaders", loaders);
        JsonArray games = new JsonArray();
        if (!mc.isEmpty()) games.add(new JsonPrimitive(mc));
        body.add("game_versions", games);
        JsonArray types = new JsonArray();
        types.add(new JsonPrimitive("release"));
        types.add(new JsonPrimitive("beta"));
        body.add("version_types", types);

        Response res = post(MODRINTH + "/version_files/update", body.toString());
        Map<String, JsonObject> out = new HashMap<String, JsonObject>();
        if (res.code != 200) return out;
        for (Map.Entry<String, JsonElement> e : Json.parse(res.body).getAsJsonObject().entrySet()) {
            out.put(e.getKey(), e.getValue().getAsJsonObject());
        }
        return out;
    }

    private static void applyModrinth(Info info, JsonObject version) {
        JsonObject primary = null;
        for (JsonElement f : version.getAsJsonArray("files")) {
            JsonObject fo = f.getAsJsonObject();
            if (primary == null || (fo.has("primary") && fo.get("primary").getAsBoolean())) primary = fo;
        }
        if (primary == null) {
            info.state = State.NO_SOURCE;
            info.message = "No downloadable file found.";
            return;
        }
        String newHash = primary.getAsJsonObject("hashes").get("sha512").getAsString();
        if (newHash.equalsIgnoreCase(info.currentHash)) {
            info.state = State.UP_TO_DATE;
            info.message = "Up to date.";
            return;
        }
        info.newVersion = version.get("version_number").getAsString();
        info.url = primary.get("url").getAsString();
        info.fileName = primary.get("filename").getAsString();
        info.sha512 = newHash;
        info.source = "Modrinth";
        info.state = State.AVAILABLE;
        info.message = "Update available: " + info.newVersion + " (Modrinth)";
    }

    private static boolean checkGithub(ModInfo e, Info info, String mc) throws IOException {
        String owner = null;
        String repo = null;
        for (String key : new String[]{"sources", "homepage", "issues"}) {
            String link = e.contact(key);
            if (link == null) continue;
            Matcher m = GITHUB.matcher(link);
            if (m.find()) {
                owner = m.group(1);
                repo = m.group(2).replaceAll("\\.git$", "");
                break;
            }
        }
        if (owner == null) return false;

        Response res = get(GITHUB_API + "/repos/" + owner + "/" + repo + "/releases?per_page=20", "application/vnd.github+json");
        if (res.code != 200) return false;

        for (JsonElement el : Json.parse(res.body).getAsJsonArray()) {
            JsonObject rel = el.getAsJsonObject();
            if (rel.get("draft").getAsBoolean() || rel.get("prerelease").getAsBoolean()) continue;
            String tag = rel.get("tag_name").getAsString();
            for (JsonElement a : rel.getAsJsonArray("assets")) {
                JsonObject asset = a.getAsJsonObject();
                String name = asset.get("name").getAsString();
                String lower = name.toLowerCase(Locale.ROOT);
                if (!lower.endsWith(".jar") || lower.contains("sources") || lower.contains("dev") || lower.contains("javadoc")) continue;

                if (!mc.isEmpty() && !name.contains(mc) && !tag.contains(mc)) continue;

                String currentName = info.currentJar.getFileName().toString();
                String ver = e.version();
                if (name.equals(currentName) || name.contains(ver) || tag.contains(ver)) {
                    info.state = State.UP_TO_DATE;
                    info.message = "Up to date.";
                    return true;
                }
                info.newVersion = tag;
                info.url = asset.get("browser_download_url").getAsString();
                info.fileName = name;
                info.sha512 = null;
                info.source = "GitHub";
                info.state = State.AVAILABLE;
                info.message = "Update available: " + tag + " (GitHub)";
                return true;
            }
        }
        return false;
    }

    public static void update(ModInfo e) {
        final Info info = info(e.id());
        if (info.state != State.AVAILABLE) return;
        info.state = State.DOWNLOADING;
        info.message = "Downloading...";
        POOL.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    download(info);
                    info.state = State.DOWNLOADED;
                    info.message = "Downloaded " + info.newVersion + ". It will replace the current version when you close the game.";
                } catch (Throwable t) {
                    info.state = State.AVAILABLE;
                    info.message = "Download failed: " + t.getMessage();
                }
            }
        });
    }

    public static void updateAll(List<? extends ModInfo> entries) {
        for (ModInfo e : entries) {
            if (info(e.id()).state == State.AVAILABLE) update(e);
        }
    }

    private static Path stagingDir() {
        return Core.platform().gameDir().resolve("palette").resolve("updates");
    }

    private static void download(Info info) throws IOException {
        Path staging = stagingDir();
        Files.createDirectories(staging);
        Path part = staging.resolve(info.fileName + ".part");
        Path staged = staging.resolve(info.fileName);

        HttpURLConnection c = open(info.url, "GET");
        c.setReadTimeout(30000);
        if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
        InputStream in = c.getInputStream();
        OutputStream out = Files.newOutputStream(part);
        try {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            out.close();
            in.close();
        }
        if (info.sha512 != null && !sha512(part).equalsIgnoreCase(info.sha512)) {
            Files.deleteIfExists(part);
            throw new IOException("file did not match its checksum");
        }
        if (info.sha1 != null && !digest(part, "SHA-1").equalsIgnoreCase(info.sha1)) {
            Files.deleteIfExists(part);
            throw new IOException("file did not match its checksum");
        }
        Files.move(part, staged, StandardCopyOption.REPLACE_EXISTING);

        Path target = info.currentJar.getParent().resolve(info.fileName);
        recordPending(staging, info.currentJar, staged, target);
        launchSwapper(staging, info.currentJar, staged, target);
    }

    private static void recordPending(Path staging, Path oldJar, Path staged, Path target) {
        try {
            String line = oldJar + "\t" + staged + "\t" + target + System.lineSeparator();
            Files.write(staging.resolve("pending.txt"), line.getBytes(Json.UTF8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {
        }
    }

    private static void launchSwapper(Path staging, Path oldJar, Path staged, Path target) throws IOException {
        Path dir = staging.resolve("swapper");
        Files.createDirectories(dir);
        InputStream in = Updates.class.getResourceAsStream("Swapper.class");
        if (in == null) throw new IOException("swapper helper missing from the mod jar");
        Path helper = dir.resolve("caldoris/palette/core");
        Files.createDirectories(helper);
        Files.write(helper.resolve("Swapper.class"), readAll(in));

        boolean windows = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        Path bin = Paths.get(System.getProperty("java.home"), "bin");
        Path java = bin.resolve(windows ? "javaw.exe" : "java");
        if (!Files.exists(java)) java = bin.resolve(windows ? "java.exe" : "java");
        String pid = ManagementFactory.getRuntimeMXBean().getName().split("@")[0];
        ProcessBuilder pb = new ProcessBuilder(java.toString(), "-cp", dir.toString(), "caldoris.palette.core.Swapper", pid,
                oldJar.toString(), staged.toString(), target.toString(), staging.resolve("swap.log").toString());
        pb.redirectErrorStream(true);
        pb.redirectOutput(ProcessBuilder.Redirect.to(new File(windows ? "NUL" : "/dev/null")));
        pb.start();
    }

    public static void resumePending() {
        POOL.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    Path staging = stagingDir();
                    Path pending = staging.resolve("pending.txt");
                    if (!Files.exists(pending)) return;
                    List<String> keep = new ArrayList<String>();
                    for (String line : Files.readAllLines(pending, Json.UTF8)) {
                        String[] p = line.split("\t");
                        if (p.length != 3) continue;
                        Path staged = Paths.get(p[1]);
                        if (!Files.exists(staged)) continue;
                        keep.add(line);
                        try {
                            if (Files.exists(staging.resolve("swapper").resolve("caldoris/palette/core/Swapper.class"))) {
                                launchSwapper(staging, Paths.get(p[0]), staged, Paths.get(p[2]));
                            }
                        } catch (IOException ignored) {
                        }
                    }
                    if (keep.isEmpty()) Files.deleteIfExists(pending);
                    else Files.write(pending, keep, Json.UTF8);
                } catch (IOException ignored) {
                }
            }
        });
    }
}
