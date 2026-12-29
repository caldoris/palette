package caldoris.palette.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class CurseForge {
    private CurseForge() {
    }

    static String proxy() {
        String url = System.getProperty("palette.curseForgeProxy");
        if (url == null) {
            PaletteConfig.load();
            url = PaletteConfig.curseForgeProxy;
        }
        if (url == null) return "";
        url = url.trim();
        while (url.endsWith("/")) url = url.substring(0, url.length() - 1);
        return url;
    }

    static long fingerprint(Path jar) throws IOException {
        byte[] raw = Files.readAllBytes(jar);
        byte[] data = new byte[raw.length];
        int len = 0;
        for (byte b : raw) {
            if (b != 9 && b != 10 && b != 13 && b != 32) data[len++] = b;
        }
        final int m = 0x5bd1e995;
        final int r = 24;
        int h = 1 ^ len;
        int i = 0;
        int left = len;
        while (left >= 4) {
            int k = (data[i] & 0xff) | ((data[i + 1] & 0xff) << 8) | ((data[i + 2] & 0xff) << 16) | ((data[i + 3] & 0xff) << 24);
            k *= m;
            k ^= k >>> r;
            k *= m;
            h *= m;
            h ^= k;
            i += 4;
            left -= 4;
        }
        switch (left) {
            case 3:
                h ^= (data[i + 2] & 0xff) << 16;
            case 2:
                h ^= (data[i + 1] & 0xff) << 8;
            case 1:
                h ^= data[i] & 0xff;
                h *= m;
                break;
            default:
                break;
        }
        h ^= h >>> 13;
        h *= m;
        h ^= h >>> 15;
        return h & 0xFFFFFFFFL;
    }

    private static String text(JsonObject o, String key) {
        if (o == null || !o.has(key) || o.get(key).isJsonNull()) return null;
        return o.get(key).getAsString();
    }

    private static long number(JsonObject o, String key) {
        String t = text(o, key);
        if (t == null) return -1;
        try {
            return Long.parseLong(t);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static String loaderLabel() {
        String id = Core.platform().loaderId();
        return id.length() == 0 ? "" : id.substring(0, 1).toUpperCase(Locale.ROOT) + id.substring(1);
    }

    private static boolean listed(JsonObject file, String wanted) {
        if (wanted.length() == 0 || !file.has("gameVersions") || !file.get("gameVersions").isJsonArray()) return false;
        for (JsonElement v : file.getAsJsonArray("gameVersions")) {
            if (wanted.equalsIgnoreCase(v.getAsString())) return true;
        }
        return false;
    }

    static void check(List<ModInfo> mods, String mc) {
        String base = proxy();
        Map<Long, ModInfo> byFingerprint = new LinkedHashMap<Long, ModInfo>();
        for (ModInfo e : mods) {
            Updates.Info info = Updates.info(e.id());
            if (info.state != Updates.State.CHECKING) continue;
            try {
                if (base.length() > 0) byFingerprint.put(Long.valueOf(fingerprint(e.jar())), e);
            } catch (IOException ex) {
                info.state = Updates.State.FAILED;
                info.message = "Could not read the mod file.";
            }
        }
        if (!byFingerprint.isEmpty()) {
            List<Long> all = new ArrayList<Long>(byFingerprint.keySet());
            for (int from = 0; from < all.size(); from += 300) {
                List<Long> part = all.subList(from, Math.min(all.size(), from + 300));
                try {
                    lookup(base, part, byFingerprint, mc);
                } catch (Exception ex) {
                    for (Long fp : part) {
                        Updates.Info info = Updates.info(byFingerprint.get(fp).id());
                        if (info.state == Updates.State.CHECKING) {
                            info.state = Updates.State.FAILED;
                            info.message = "Could not check CurseForge.";
                        }
                    }
                }
            }
        }
        for (ModInfo e : mods) {
            Updates.Info info = Updates.info(e.id());
            if (info.state != Updates.State.CHECKING) continue;
            info.state = Updates.State.NO_SOURCE;
            String home = e.contact("homepage") != null ? e.contact("homepage") : e.contact("sources");
            info.message = home != null && home.contains("curseforge.com")
                    ? "Hosted on CurseForge: open its page to update manually."
                    : "No update source found for this mod.";
        }
    }

    private static void lookup(String base, List<Long> fingerprints, Map<Long, ModInfo> byFingerprint, String mc) throws IOException {
        JsonObject body = new JsonObject();
        JsonArray list = new JsonArray();
        for (Long fp : fingerprints) list.add(new JsonPrimitive(fp));
        body.add("fingerprints", list);
        Updates.Response res = Updates.post(base + "/api/fingerprints", body.toString());
        if (res.code != 200) throw new IOException("HTTP " + res.code);
        JsonObject data = Json.parse(res.body).getAsJsonObject().getAsJsonObject("data");
        int matched = 0;
        if (data != null && data.has("exactMatches")) {
            for (JsonElement el : data.getAsJsonArray("exactMatches")) {
                matched++;
            }
        }
        System.out.println("[Palette] CurseForge: " + matched + " of " + fingerprints.size() + " mod files were recognised");
        if (data == null || !data.has("exactMatches")) return;
        for (JsonElement el : data.getAsJsonArray("exactMatches")) {
            JsonObject match = el.getAsJsonObject();
            JsonObject current = match.getAsJsonObject("file");
            long fp = number(current, "fileFingerprint");
            ModInfo mod = byFingerprint.get(Long.valueOf(fp));
            if (mod == null) continue;
            Updates.Info info = Updates.info(mod.id());
            if (info.state != Updates.State.CHECKING) continue;
            decide(base, info, match, current, mc);
        }
    }

    private static void decide(String base, Updates.Info info, JsonObject match, JsonObject current, String mc) throws IOException {
        String loader = loaderLabel();
        JsonObject best = null;
        String bestDate = "";
        if (match.has("latestFiles") && match.get("latestFiles").isJsonArray()) {
            for (JsonElement f : match.getAsJsonArray("latestFiles")) {
                JsonObject file = f.getAsJsonObject();
                long type = number(file, "releaseType");
                if (type > 2) continue;
                if (!listed(file, mc) || !listed(file, loader)) continue;
                String date = text(file, "fileDate");
                if (date == null) date = "";
                if (best == null || date.compareTo(bestDate) > 0) {
                    best = file;
                    bestDate = date;
                }
            }
        }
        String currentDate = text(current, "fileDate");
        if (currentDate == null) currentDate = "";
        if (best == null || number(best, "id") == number(current, "id") || bestDate.compareTo(currentDate) <= 0) {
            info.state = Updates.State.UP_TO_DATE;
            info.message = "Up to date.";
            return;
        }
        String url = text(best, "downloadUrl");
        if (url == null) {
            Updates.Response res = Updates.get(base + "/api/download-url?mod=" + number(match, "id") + "&file=" + number(best, "id"), "application/json");
            if (res.code == 200) {
                JsonObject o = Json.parse(res.body).getAsJsonObject();
                url = text(o, "data");
            }
        }
        if (url == null) {
            info.state = Updates.State.NO_SOURCE;
            info.message = "Its author turned off downloads outside CurseForge: open its page to update manually.";
            return;
        }
        String name = text(best, "displayName");
        info.newVersion = name != null ? name : text(best, "fileName");
        info.url = url;
        info.fileName = text(best, "fileName");
        info.sha512 = null;
        info.sha1 = null;
        if (best.has("hashes") && best.get("hashes").isJsonArray()) {
            for (JsonElement h : best.getAsJsonArray("hashes")) {
                JsonObject ho = h.getAsJsonObject();
                if (number(ho, "algo") == 1) info.sha1 = text(ho, "value");
            }
        }
        info.source = "CurseForge";
        info.state = Updates.State.AVAILABLE;
        info.message = "Update available: " + info.newVersion + " (CurseForge)";
    }
}
