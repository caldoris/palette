package caldoris.palette.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class CoreSelfTest {
    private static int failures;
    private static int checks;

    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) {
            failures++;
            System.out.println("FAIL: " + what);
        }
    }

    private static String sha512(byte[] data) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-512");
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest(data)) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private static final class Mod implements ModInfo {
        final String id;
        final String version;
        final Path jar;
        final String sources;

        Mod(String id, String version, Path jar, String sources) {
            this.id = id;
            this.version = version;
            this.jar = jar;
            this.sources = sources;
        }

        public String id() {
            return id;
        }

        public String version() {
            return version;
        }

        public Path jar() {
            return jar;
        }

        public String contact(String key) {
            return "sources".equals(key) ? sources : null;
        }
    }

    private static void waitIdle() throws Exception {
        long end = System.currentTimeMillis() + 15000;
        Thread.sleep(100);
        while (Updates.isChecking() && System.currentTimeMillis() < end) Thread.sleep(50);
    }

    private static void waitState(String id, Updates.State s) throws Exception {
        long end = System.currentTimeMillis() + 15000;
        while (Updates.info(id).state != s && System.currentTimeMillis() < end) Thread.sleep(50);
    }

    public static void main(String[] args) throws Exception {
        final Path root = Files.createTempDirectory("palette-test");
        final Path game = root.resolve("game");
        final Path config = game.resolve("config");
        final Path mods = game.resolve("mods");
        Files.createDirectories(config);
        Files.createDirectories(mods);

        Core.init(new Platform() {
            public Path gameDir() {
                return game;
            }

            public Path configDir() {
                return config;
            }

            public String gameVersion() {
                return "26.2";
            }

            public String loaderId() {
                return "fabric";
            }
        });

        check(Text.slug("  Hello, World! 2 ").equals("hello_world_2"), "slug");
        check(Text.slug("A--B").equals("a_b"), "slug collapses separators");
        check(Text.blank(null) && Text.blank("  ") && !Text.blank("x"), "blank");
        check(Text.authors(Arrays.asList("a", "b")).equals("a, b"), "authors short");
        check(Text.authors(Arrays.asList("a", "b", "c", "d", "e")).equals("a, b, c +2"), "authors long");

        check(KeyCombos.get("key.x").isEmpty(), "combos start empty");
        KeyCombos.set("key.x", Arrays.asList("k:65", "m:1"));
        check(KeyCombos.get("key.x").equals(Arrays.asList("k:65", "m:1")), "combos round trip");
        JsonObject combosFile = Json.read(config.resolve("palette-binds.json"));
        check(combosFile.getAsJsonArray("key.x").size() == 2, "combos file written");
        KeyCombos.get("key.x").add("junk");
        check(KeyCombos.get("key.x").size() == 2, "combos get returns a copy");
        KeyCombos.set("key.x", new ArrayList<String>());
        check(KeyCombos.get("key.x").isEmpty(), "combos cleared");
        check(!Json.read(config.resolve("palette-binds.json")).has("key.x"), "combos cleared in file");

        check(AltBinds.get("key.jump").isEmpty(), "alt binds start empty");
        AltBinds.set("key.jump", Arrays.asList(Arrays.asList("k:85"), Arrays.asList("k:341", "k:32")));
        check(AltBinds.get("key.jump").size() == 2 && AltBinds.get("key.jump").get(1).equals(Arrays.asList("k:341", "k:32")), "alt binds round trip");
        JsonObject altFile = Json.read(config.resolve("palette-alt-binds.json"));
        check(altFile.getAsJsonArray("key.jump").size() == 2, "alt binds file written");
        AltBinds.get("key.jump").get(0).add("junk");
        check(AltBinds.get("key.jump").get(0).size() == 1, "alt binds get returns a copy");
        AltBinds.set("key.jump", new ArrayList<List<String>>());
        check(AltBinds.get("key.jump").isEmpty() && !Json.read(config.resolve("palette-alt-binds.json")).has("key.jump"), "alt binds cleared");

        check(Presets.clean("  My <Setup>: v2!! ").equals("My Setup v2"), "preset name cleaned");
        check(Presets.clean("...").equals("Preset") && Presets.clean(null).equals("Preset"), "preset name fallback");
        check(Presets.names().isEmpty(), "no presets at start");
        JsonObject preset = Presets.create("Streaming", "fabric");
        JsonObject presetOptions = new JsonObject();
        presetOptions.addProperty("options.fov", 90);
        presetOptions.addProperty("options.gamma", 0.5);
        preset.add("options", presetOptions);
        JsonObject presetKeys = new JsonObject();
        JsonObject jumpKeys = new JsonObject();
        jumpKeys.addProperty("key", "key.keyboard.space");
        presetKeys.add("key.jump", jumpKeys);
        preset.add("keys", presetKeys);
        Presets.write("Streaming", preset);
        check(Presets.names().equals(Arrays.asList("Streaming")), "preset listed");
        check(Presets.unique("streaming").equals("streaming 2"), "preset names stay unique ignoring case");
        JsonObject loaded = Presets.read("Streaming");
        check(Presets.count(loaded, "options") == 2 && Presets.count(loaded, "keys") == 1 && Presets.count(loaded, "particles") == 0, "preset counts");
        check("fabric".equals(Presets.string(loaded, "family")) && "26.2".equals(Presets.string(loaded, "game")), "preset header");
        JsonObject pasted = Presets.parse("  some chat noise " + Presets.toText(loaded) + " trailing  ");
        check(pasted != null && pasted.get("options").getAsJsonObject().get("options.fov").getAsInt() == 90, "preset survives the clipboard round trip");
        check(Presets.parse("not a preset") == null && Presets.parse("{\"a\":1}") == null && Presets.parse(null) == null, "garbage is not a preset");
        check(Presets.delete("Streaming") && Presets.names().isEmpty() && !Presets.delete("Streaming"), "preset deleted");

        boolean namesOk = true;
        for (int code = -100; code < 230; code++) {
            String modernName = KeyNames.modern(code);
            if (modernName != null && !Integer.valueOf(code).equals(KeyNames.legacy(modernName))) namesOk = false;
        }
        check(namesOk && "key.keyboard.w".equals(KeyNames.modern(17)) && "key.mouse.left".equals(KeyNames.modern(-100)) && "key.mouse.4".equals(KeyNames.modern(-97)), "key names round trip");
        check(Integer.valueOf(57).equals(KeyNames.legacy("key.keyboard.space")) && KeyNames.legacy("key.keyboard.f20") == null && Integer.valueOf(-98).equals(KeyNames.legacy("key.mouse.middle")), "key names lookups");

        JsonObject modern = Presets.create("Cross", "fabric");
        JsonObject mo = new JsonObject();
        mo.addProperty("options.fov", 90);
        mo.addProperty("options.gamma", 0.5);
        mo.addProperty("options.guiScale", 4);
        mo.addProperty("options.graphics", 1);
        mo.addProperty("options.ao", true);
        mo.addProperty("soundCategory.master", 0.8);
        mo.addProperty("options.vsync", false);
        mo.addProperty("options.onlyNew26", 5);
        modern.add("options", mo);
        JsonObject mk = new JsonObject();
        JsonObject jump = new JsonObject();
        jump.addProperty("key", "key.keyboard.space");
        com.google.gson.JsonArray jumpExtras = new com.google.gson.JsonArray();
        jumpExtras.add(new com.google.gson.JsonPrimitive("key.keyboard.left.control"));
        jump.add("extras", jumpExtras);
        com.google.gson.JsonArray jumpAlts = new com.google.gson.JsonArray();
        com.google.gson.JsonArray altOne = new com.google.gson.JsonArray();
        altOne.add(new com.google.gson.JsonPrimitive("key.keyboard.u"));
        jumpAlts.add(altOne);
        com.google.gson.JsonArray altBad = new com.google.gson.JsonArray();
        altBad.add(new com.google.gson.JsonPrimitive("key.keyboard.f20"));
        jumpAlts.add(altBad);
        jump.add("alts", jumpAlts);
        mk.add("key.jump", jump);
        JsonObject modernOnly = new JsonObject();
        modernOnly.addProperty("key", "key.keyboard.f20");
        mk.add("key.advancements", modernOnly);
        modern.add("keys", mk);

        JsonObject legacy = Presets.adapt(modern, "forge-1.8.9");
        check(legacy != null && "forge-1.8.9".equals(Presets.string(legacy, "family")) && "fabric".equals(Presets.string(legacy, "convertedFrom")), "modern preset converted for 1.8.9");
        JsonObject lo = legacy.getAsJsonObject("options");
        check("90.0".equals(lo.get("fov").getAsString()) && "0.5".equals(lo.get("gamma").getAsString()) && "3".equals(lo.get("guiScale").getAsString()), "legacy options fov, gamma and gui scale clamp");
        check("true".equals(lo.get("fancyGraphics").getAsString()) && "2".equals(lo.get("ao").getAsString()) && "0.8".equals(lo.get("soundCategory_master").getAsString()) && "false".equals(lo.get("enableVsync").getAsString()), "legacy options graphics, ao, volume, vsync");
        check(!lo.has("onlyNew26") && Presets.dropped(legacy) >= 2, "options without an equivalent are dropped and counted (dropped " + Presets.dropped(legacy) + ")");
        JsonObject lk = legacy.getAsJsonObject("keys").getAsJsonObject("key.jump");
        check(lk.get("key").getAsInt() == 57 && lk.getAsJsonArray("extras").iterator().next().getAsInt() == 29 && lk.getAsJsonArray("alts").size() == 1 && !legacy.getAsJsonObject("keys").has("key.advancements"), "legacy key binds");

        JsonObject back = Presets.adapt(legacy, "fabric");
        check(back != null && back.getAsJsonObject("options").get("options.fov").getAsInt() == 90 && !back.getAsJsonObject("options").get("options.vsync").getAsBoolean() && back.getAsJsonObject("options").get("options.graphics").getAsInt() == 1, "legacy preset converted back for Fabric");
        check("key.keyboard.space".equals(back.getAsJsonObject("keys").getAsJsonObject("key.jump").get("key").getAsString()), "round trip keeps key binds");
        check(Presets.adapt(modern, "fabric") == modern && Presets.adapt(modern, "something-else") == null, "same family untouched, unknown family refused");

        JsonObject fast = PerfPresets.modern("fast");
        JsonObject quality = PerfPresets.modern("quality");
        check(fast.get("options.renderDistance").getAsInt() == 8 && quality.get("options.renderDistance").getAsInt() == 20 && !fast.get("options.ao").getAsBoolean() && quality.get("options.ao").getAsBoolean(), "modern performance presets");
        check("0.5".equals(fast.get("options.entityDistanceScaling").getAsString()) && "2.0".equals(PerfPresets.modern("balanced").get("options.entityDistanceScaling").getAsString()) && "5.0".equals(quality.get("options.entityDistanceScaling").getAsString()) && PerfPresets.modern("nothing").entrySet().isEmpty(), "performance preset values and unknown name");
        check("6".equals(PerfPresets.legacy("fast").get("renderDistance").getAsString()) && "2".equals(PerfPresets.legacy("quality").get("ao").getAsString()) && PerfPresets.NAMES.length == 3, "legacy performance presets");
        check(PerfPresets.modern("balanced").entrySet().size() == 9 && PerfPresets.legacy("balanced").entrySet().size() == 7, "performance preset sizes");

        PaletteConfig.load();
        check(PaletteConfig.hideStartupScreen && PaletteConfig.hideReloadScreen && PaletteConfig.reloadInput && PaletteConfig.reloadUnpause && !PaletteConfig.reloadDrawScreen && PaletteConfig.audioDevice.isEmpty(), "new config defaults");
        check(PaletteConfig.collapsibleGroups && PaletteConfig.tooltipDelayMs == 300, "config defaults");
        PaletteConfig.tooltipDelayMs = 450;
        PaletteConfig.showOptionIds = true;
        PaletteConfig.audioDevice = "Test Speakers";
        PaletteConfig.hideReloadScreen = false;
        PaletteConfig.setParticlesDisabled(Arrays.asList("flame", "smoke"), true);
        PaletteConfig.setParticleDisabled("heart", true);
        PaletteConfig.setParticleDisabled("smoke", false);
        check(PaletteConfig.isParticleDisabled("flame") && PaletteConfig.isParticleDisabled("heart") && !PaletteConfig.isParticleDisabled("smoke"), "particle toggles");
        JsonObject cfg = Json.read(config.resolve("palette.json"));
        check(cfg.get("tooltipDelayMs").getAsInt() == 450 && cfg.get("showOptionIds").getAsBoolean(), "config file values");
        check(cfg.getAsJsonArray("disabledParticles").size() == 2, "config file particles");
        check("Test Speakers".equals(cfg.get("audioDevice").getAsString()) && !cfg.get("hideReloadScreen").getAsBoolean(), "config file audio device and reload toggle");

        final byte[] oldBytes = "old jar bytes".getBytes(StandardCharsets.UTF_8);
        final byte[] newBytes = "new jar bytes, longer".getBytes(StandardCharsets.UTF_8);
        final byte[] badBytes = "tampered".getBytes(StandardCharsets.UTF_8);
        final String oldHash = sha512(oldBytes);
        final String newHash = sha512(newBytes);
        final String ghBytesText = "github release jar";
        final byte[] ghBytes = ghBytesText.getBytes(StandardCharsets.UTF_8);

        Path jarA = mods.resolve("moda-1.0.jar");
        Path jarB = mods.resolve("modb-1.0.jar");
        Path jarC = mods.resolve("modc-1.0.jar");
        Path jarD = mods.resolve("modd-1.0.jar");
        Files.write(jarA, oldBytes);
        Files.write(jarB, "b".getBytes(StandardCharsets.UTF_8));
        Files.write(jarC, "c".getBytes(StandardCharsets.UTF_8));
        Files.write(jarD, "d".getBytes(StandardCharsets.UTF_8));
        final String hashB = sha512("b".getBytes(StandardCharsets.UTF_8));
        final String hashC = sha512("c".getBytes(StandardCharsets.UTF_8));

        final List<String> seenBodies = new ArrayList<String>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        final int port = server.getAddress().getPort();
        final String base = "http://127.0.0.1:" + port;

        server.createContext("/v2/version_files/update", new HttpHandler() {
            public void handle(HttpExchange ex) throws IOException {
                ByteArrayOutputStream in = new ByteArrayOutputStream();
                InputStream is = ex.getRequestBody();
                byte[] buf = new byte[1024];
                int n;
                while ((n = is.read(buf)) > 0) in.write(buf, 0, n);
                synchronized (seenBodies) {
                    seenBodies.add(new String(in.toByteArray(), StandardCharsets.UTF_8));
                }
                String resp = "{\"" + oldHash + "\":{\"version_number\":\"2.0\",\"files\":[{\"primary\":true,\"filename\":\"moda-2.0.jar\",\"url\":\"" + base + "/files/moda-2.0.jar\",\"hashes\":{\"sha512\":\"" + newHash + "\"}}]},"
                        + "\"" + hashB + "\":{\"version_number\":\"1.0\",\"files\":[{\"primary\":true,\"filename\":\"modb-1.0.jar\",\"url\":\"" + base + "/files/modb-1.0.jar\",\"hashes\":{\"sha512\":\"" + hashB + "\"}}]}}";
                send(ex, 200, resp.getBytes(StandardCharsets.UTF_8));
            }
        });
        server.createContext("/files/moda-2.0.jar", new HttpHandler() {
            public void handle(HttpExchange ex) throws IOException {
                send(ex, 200, newBytes);
            }
        });
        server.createContext("/files/tampered.jar", new HttpHandler() {
            public void handle(HttpExchange ex) throws IOException {
                send(ex, 200, badBytes);
            }
        });
        server.createContext("/repos/owner/repo/releases", new HttpHandler() {
            public void handle(HttpExchange ex) throws IOException {
                String resp = "[{\"draft\":false,\"prerelease\":false,\"tag_name\":\"v2.0-26.2\",\"assets\":[{\"name\":\"modc-2.0-26.2-sources.jar\",\"browser_download_url\":\"" + base + "/x\"},{\"name\":\"modc-2.0-26.2.jar\",\"browser_download_url\":\"" + base + "/files/gh.jar\"}]}]";
                send(ex, 200, resp.getBytes(StandardCharsets.UTF_8));
            }
        });
        server.createContext("/files/gh.jar", new HttpHandler() {
            public void handle(HttpExchange ex) throws IOException {
                send(ex, 200, ghBytes);
            }
        });
        final Path jarG = mods.resolve("modg-1.0.jar");
        final Path jarH = mods.resolve("modh-1.0.jar");
        final Path jarI = mods.resolve("modi-1.0.jar");
        final Path jarJ = mods.resolve("modj-1.0.jar");
        Files.write(jarG, "modg original bytes\n with whitespace".getBytes(StandardCharsets.UTF_8));
        Files.write(jarH, "modh original bytes".getBytes(StandardCharsets.UTF_8));
        Files.write(jarI, "modi original bytes".getBytes(StandardCharsets.UTF_8));
        Files.write(jarJ, "modj original bytes".getBytes(StandardCharsets.UTF_8));
        final long fpG = CurseForge.fingerprint(jarG);
        final long fpH = CurseForge.fingerprint(jarH);
        final long fpJ = CurseForge.fingerprint(jarJ);
        final byte[] cfBytes = "curseforge new jar".getBytes(StandardCharsets.UTF_8);
        final String cfSha1 = sha1(cfBytes);
        final List<String> cfBodies = new ArrayList<String>();

        server.createContext("/cf/api/fingerprints", new HttpHandler() {
            public void handle(HttpExchange ex) throws IOException {
                ByteArrayOutputStream in = new ByteArrayOutputStream();
                InputStream is = ex.getRequestBody();
                byte[] buf = new byte[1024];
                int n;
                while ((n = is.read(buf)) > 0) in.write(buf, 0, n);
                synchronized (cfBodies) {
                    cfBodies.add(new String(in.toByteArray(), StandardCharsets.UTF_8));
                }
                String good = "{\"id\":1001,\"fileName\":\"modg-2.0.jar\",\"displayName\":\"ModG 2.0\",\"fileDate\":\"2026-06-01T00:00:00Z\",\"releaseType\":1,\"downloadUrl\":\"" + base + "/files/cf.jar\",\"gameVersions\":[\"26.2\",\"Fabric\"],\"hashes\":[{\"value\":\"" + cfSha1 + "\",\"algo\":1}]}";
                String otherVersion = "{\"id\":1002,\"fileName\":\"modg-3.0.jar\",\"displayName\":\"ModG 3.0\",\"fileDate\":\"2026-07-01T00:00:00Z\",\"releaseType\":1,\"downloadUrl\":\"" + base + "/files/cf.jar\",\"gameVersions\":[\"26.4\",\"Fabric\"]}";
                String alpha = "{\"id\":1003,\"fileName\":\"modg-4.0-alpha.jar\",\"displayName\":\"ModG 4.0 alpha\",\"fileDate\":\"2026-08-01T00:00:00Z\",\"releaseType\":3,\"downloadUrl\":\"" + base + "/files/cf.jar\",\"gameVersions\":[\"26.2\",\"Fabric\"]}";
                String noDirect = "{\"id\":2001,\"fileName\":\"modh-2.0.jar\",\"displayName\":\"ModH 2.0\",\"fileDate\":\"2026-06-01T00:00:00Z\",\"releaseType\":1,\"downloadUrl\":null,\"gameVersions\":[\"26.2\",\"Fabric\"]}";
                String tampered = "{\"id\":3001,\"fileName\":\"modj-2.0.jar\",\"displayName\":\"ModJ 2.0\",\"fileDate\":\"2026-06-01T00:00:00Z\",\"releaseType\":1,\"downloadUrl\":\"" + base + "/files/tampered.jar\",\"gameVersions\":[\"26.2\",\"Fabric\"],\"hashes\":[{\"value\":\"" + cfSha1 + "\",\"algo\":1}]}";
                String resp = "{\"data\":{\"exactMatches\":["
                        + "{\"id\":77,\"file\":{\"id\":1000,\"fileFingerprint\":" + fpG + ",\"fileDate\":\"2026-01-01T00:00:00Z\"},\"latestFiles\":[" + good + "," + otherVersion + "," + alpha + "]},"
                        + "{\"id\":78,\"file\":{\"id\":2000,\"fileFingerprint\":" + fpH + ",\"fileDate\":\"2026-01-01T00:00:00Z\"},\"latestFiles\":[" + noDirect + "]},"
                        + "{\"id\":79,\"file\":{\"id\":3000,\"fileFingerprint\":" + fpJ + ",\"fileDate\":\"2026-01-01T00:00:00Z\"},\"latestFiles\":[" + tampered + "]}"
                        + "]}}";
                send(ex, 200, resp.getBytes(StandardCharsets.UTF_8));
            }
        });
        server.createContext("/cf/api/download-url", new HttpHandler() {
            public void handle(HttpExchange ex) throws IOException {
                boolean right = ex.getRequestURI().getQuery().contains("mod=78") && ex.getRequestURI().getQuery().contains("file=2001");
                send(ex, right ? 200 : 404, ("{\"data\":\"" + (right ? base + "/files/cf.jar" : "") + "\"}").getBytes(StandardCharsets.UTF_8));
            }
        });
        server.createContext("/files/cf.jar", new HttpHandler() {
            public void handle(HttpExchange ex) throws IOException {
                send(ex, 200, cfBytes);
            }
        });
        server.start();

        System.setProperty("palette.curseForgeProxy", base + "/cf/");
        System.setProperty("palette.modrinthApi", base + "/v2");
        System.setProperty("palette.githubApi", base);

        final Mod modA = new Mod("moda", "1.0", jarA, null);
        final Mod modB = new Mod("modb", "1.0", jarB, null);
        final Mod modC = new Mod("modc", "1.0", jarC, "https://github.com/owner/repo");
        final Mod modD = new Mod("modd", "1.0", jarD, null);
        final Mod modE = new Mod("mode", "1.0", jarD, null);
        List<Mod> all = Arrays.asList(modA, modB, modC, modD);

        Updates.checkAll(all);
        waitIdle();
        check(!Updates.isChecking() && Updates.hasChecked(), "check finished");
        check(Updates.info("moda").state == Updates.State.AVAILABLE, "A: update available (was " + Updates.info("moda").state + ": " + Updates.info("moda").message + ")");
        check("2.0".equals(Updates.info("moda").newVersion) && "Modrinth".equals(Updates.info("moda").source), "A: version and source");
        check(Updates.info("modb").state == Updates.State.UP_TO_DATE, "B: up to date (was " + Updates.info("modb").state + ")");
        check(Updates.info("modc").state == Updates.State.AVAILABLE && "GitHub".equals(Updates.info("modc").source), "C: found on GitHub (was " + Updates.info("modc").state + ": " + Updates.info("modc").message + ")");
        check("v2.0-26.2".equals(Updates.info("modc").newVersion), "C: GitHub tag used as version");
        check(Updates.info("modd").state == Updates.State.NO_SOURCE, "D: no source (was " + Updates.info("modd").state + ")");
        check(Updates.availableCount() == 2, "available count is 2 (was " + Updates.availableCount() + ")");

        String body;
        synchronized (seenBodies) {
            check(seenBodies.size() == 1, "one Modrinth request (was " + seenBodies.size() + ")");
            body = seenBodies.isEmpty() ? "" : seenBodies.get(0);
        }
        JsonObject req = JsonParser_parse(body);
        check("sha512".equals(req.get("algorithm").getAsString()), "request algorithm");
        check(req.getAsJsonArray("loaders").iterator().next().getAsString().equals("fabric"), "request loader");
        check(req.getAsJsonArray("game_versions").iterator().next().getAsString().equals("26.2"), "request game version");
        check(req.getAsJsonArray("hashes").size() == 4, "request has all four hashes (was " + req.getAsJsonArray("hashes").size() + ")");

        Updates.update(modA);
        waitState("moda", Updates.State.DOWNLOADED);
        check(Updates.info("moda").state == Updates.State.DOWNLOADED, "A: downloaded (was " + Updates.info("moda").state + ": " + Updates.info("moda").message + ")");
        Path stagedA = game.resolve("palette").resolve("updates").resolve("moda-2.0.jar");
        check(Files.exists(stagedA) && Arrays.equals(Files.readAllBytes(stagedA), newBytes), "A: staged file matches");

        Updates.update(modC);
        waitState("modc", Updates.State.DOWNLOADED);
        check(Updates.info("modc").state == Updates.State.DOWNLOADED, "C: downloaded (was " + Updates.info("modc").state + ": " + Updates.info("modc").message + ")");
        Path stagedC = game.resolve("palette").resolve("updates").resolve("modc-2.0-26.2.jar");
        check(Files.exists(stagedC) && Arrays.equals(Files.readAllBytes(stagedC), ghBytes), "C: staged file matches");

        Path pending = game.resolve("palette").resolve("updates").resolve("pending.txt");
        check(Files.exists(pending), "pending list written");
        int lines = 0;
        for (String line : Files.readAllLines(pending, StandardCharsets.UTF_8)) {
            if (line.split("\t").length == 3) lines++;
        }
        check(lines == 2, "pending list has two entries (was " + lines + ")");

        Updates.Info e = Updates.info("mode");
        e.currentJar = jarD;
        e.url = base + "/files/tampered.jar";
        e.fileName = "mode-2.0.jar";
        e.sha512 = newHash;
        e.newVersion = "2.0";
        e.state = Updates.State.AVAILABLE;
        Updates.update(modE);
        waitState("mode", Updates.State.DOWNLOADING);
        long end = System.currentTimeMillis() + 15000;
        while (Updates.info("mode").state == Updates.State.DOWNLOADING && System.currentTimeMillis() < end) Thread.sleep(50);
        check(Updates.info("mode").state == Updates.State.AVAILABLE && Updates.info("mode").message.startsWith("Download failed"), "E: checksum mismatch refused (was " + Updates.info("mode").state + ": " + Updates.info("mode").message + ")");
        check(!Files.exists(game.resolve("palette").resolve("updates").resolve("mode-2.0.jar")), "E: tampered file not staged");

        Updates.update(modB);
        check(Updates.info("modb").state == Updates.State.UP_TO_DATE, "update on an up-to-date mod does nothing");

        final Mod modG = new Mod("modg", "1.0", jarG, null);
        final Mod modH = new Mod("modh", "1.0", jarH, null);
        final Mod modI = new Mod("modi", "1.0", jarI, null);
        final Mod modJ = new Mod("modj", "1.0", jarJ, null);
        Updates.checkAll(Arrays.asList(modG, modH, modI, modJ));
        waitIdle();
        check(Updates.info("modg").state == Updates.State.AVAILABLE && "CurseForge".equals(Updates.info("modg").source), "CF: update found (was " + Updates.info("modg").state + ": " + Updates.info("modg").message + ")");
        check("ModG 2.0".equals(Updates.info("modg").newVersion), "CF: newest compatible release chosen, other game version and alpha ignored (was " + Updates.info("modg").newVersion + ")");
        check(Updates.info("modh").state == Updates.State.AVAILABLE && Updates.info("modh").url != null && Updates.info("modh").url.endsWith("/files/cf.jar"), "CF: missing direct link resolved through the proxy (was " + Updates.info("modh").state + ")");
        check(Updates.info("modi").state == Updates.State.NO_SOURCE, "CF: unknown jar has no source");
        String cfBody;
        synchronized (cfBodies) {
            check(cfBodies.size() == 2, "CF: one lookup earlier for the mod without a source and one for these four (was " + cfBodies.size() + ")");
            cfBody = cfBodies.isEmpty() ? "{}" : cfBodies.get(cfBodies.size() - 1);
        }
        check(JsonParser_parse(cfBody).getAsJsonArray("fingerprints").size() == 4, "CF: all four fingerprints sent");
        Updates.update(modG);
        waitState("modg", Updates.State.DOWNLOADED);
        check(Updates.info("modg").state == Updates.State.DOWNLOADED, "CF: downloaded (was " + Updates.info("modg").state + ": " + Updates.info("modg").message + ")");
        Updates.update(modH);
        waitState("modh", Updates.State.DOWNLOADED);
        check(Updates.info("modh").state == Updates.State.DOWNLOADED, "CF: downloaded through the looked up link (was " + Updates.info("modh").state + ": " + Updates.info("modh").message + ")");
        Updates.update(modJ);
        long endJ = System.currentTimeMillis() + 15000;
        waitState("modj", Updates.State.DOWNLOADING);
        while (Updates.info("modj").state == Updates.State.DOWNLOADING && System.currentTimeMillis() < endJ) Thread.sleep(50);
        check(Updates.info("modj").state == Updates.State.AVAILABLE && Updates.info("modj").message.startsWith("Download failed"), "CF: wrong checksum refused (was " + Updates.info("modj").state + ": " + Updates.info("modj").message + ")");
        check(!Files.exists(game.resolve("palette").resolve("updates").resolve("modj-2.0.jar")), "CF: tampered file not staged");
        Path fpA = root.resolve("fp-a.bin");
        Path fpB = root.resolve("fp-b.bin");
        Path fpC = root.resolve("fp-c.bin");
        Files.write(fpA, "ab c\r\nd\te".getBytes(StandardCharsets.UTF_8));
        Files.write(fpB, "abcde".getBytes(StandardCharsets.UTF_8));
        Files.write(fpC, "abcdf".getBytes(StandardCharsets.UTF_8));
        check(CurseForge.fingerprint(fpA) == CurseForge.fingerprint(fpB) && CurseForge.fingerprint(fpA) != CurseForge.fingerprint(fpC) && CurseForge.fingerprint(fpA) >= 0 && CurseForge.fingerprint(fpA) <= 0xFFFFFFFFL, "CF: fingerprint ignores whitespace and differs for different bytes");

        Files.write(root.resolve("expected.txt"), (
                "absent " + jarG + "\n"
                + "present " + mods.resolve("modg-2.0.jar") + " " + cfBytes.length + "\n"
                + "absent " + jarH + "\n"
                + "present " + mods.resolve("modh-2.0.jar") + " " + cfBytes.length + "\n"
                + "present " + jarJ + " 19\n"
                + "present " + jarI + " 19\n"
                + "absent " + jarA + "\n"
                + "present " + mods.resolve("moda-2.0.jar") + " " + newBytes.length + "\n"
                + "absent " + jarC + "\n"
                + "present " + mods.resolve("modc-2.0-26.2.jar") + " " + ghBytes.length + "\n"
                + "present " + jarB + " 1\n").getBytes(StandardCharsets.UTF_8));
        Files.write(root.resolve("root.txt"), root.toString().getBytes(StandardCharsets.UTF_8));

        server.stop(0);
        System.out.println(checks + " checks, " + failures + " failures");
        System.out.println("ROOT=" + root);
        if (failures > 0) System.exit(1);
    }

    private static JsonObject JsonParser_parse(String text) {
        JsonElement el = new JsonParser().parse(text);
        return el.getAsJsonObject();
    }

    private static String sha1(byte[] data) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-1");
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest(data)) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private static void send(HttpExchange ex, int code, byte[] body) throws IOException {
        ex.sendResponseHeaders(code, body.length);
        ex.getResponseBody().write(body);
        ex.close();
    }
}
