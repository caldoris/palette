package caldoris.palette.core;

import java.util.Properties;
import java.io.InputStream;
import java.io.IOException;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

public final class PaletteConfig {
    private PaletteConfig() {
    }

    public static boolean collapsibleGroups = true;
    public static int tooltipDelayMs = 300;
    public static boolean showOptionIds = false;
    public static boolean hideStartupScreen = true;
    public static boolean hideReloadScreen = true;
    public static boolean reloadInput = true;
    public static boolean reloadUnpause = true;
    public static boolean reloadDrawScreen = false;
    public static String audioDevice = "";
    public static String curseForgeProxy = defaultProxy();

    private static String defaultProxy() {
        Properties props = new Properties();
        try (InputStream in = PaletteConfig.class.getResourceAsStream("/palette-curseforge.properties")) {
            if (in != null) props.load(in);
        } catch (IOException ignored) {
        }
        return props.getProperty("proxyUrl", "").trim();
    }
    private static final Set<String> disabledParticles = new HashSet<String>();
    private static boolean loaded;

    private static Path file() {
        return Core.platform().configDir().resolve("palette.json");
    }

    public static synchronized void load() {
        if (loaded) return;
        loaded = true;
        try {
            Path p = file();
            if (!Files.exists(p)) return;
            JsonObject o = Json.read(p);
            if (o.has("collapsibleGroups")) collapsibleGroups = o.get("collapsibleGroups").getAsBoolean();
            if (o.has("tooltipDelayMs")) tooltipDelayMs = o.get("tooltipDelayMs").getAsInt();
            if (o.has("showOptionIds")) showOptionIds = o.get("showOptionIds").getAsBoolean();
            if (o.has("hideStartupScreen")) hideStartupScreen = o.get("hideStartupScreen").getAsBoolean();
            if (o.has("hideReloadScreen")) hideReloadScreen = o.get("hideReloadScreen").getAsBoolean();
            if (o.has("reloadInput")) reloadInput = o.get("reloadInput").getAsBoolean();
            if (o.has("reloadUnpause")) reloadUnpause = o.get("reloadUnpause").getAsBoolean();
            if (o.has("reloadDrawScreen")) reloadDrawScreen = o.get("reloadDrawScreen").getAsBoolean();
            if (o.has("audioDevice")) audioDevice = o.get("audioDevice").getAsString();
            if (o.has("curseForgeProxy")) curseForgeProxy = o.get("curseForgeProxy").getAsString();
            if (o.has("disabledParticles")) {
                for (JsonElement el : o.getAsJsonArray("disabledParticles")) disabledParticles.add(el.getAsString());
            }
        } catch (Exception ignored) {
        }
    }

    public static synchronized void save() {
        try {
            JsonObject o = new JsonObject();
            o.addProperty("collapsibleGroups", collapsibleGroups);
            o.addProperty("tooltipDelayMs", tooltipDelayMs);
            o.addProperty("showOptionIds", showOptionIds);
            o.addProperty("hideStartupScreen", hideStartupScreen);
            o.addProperty("hideReloadScreen", hideReloadScreen);
            o.addProperty("reloadInput", reloadInput);
            o.addProperty("reloadUnpause", reloadUnpause);
            o.addProperty("reloadDrawScreen", reloadDrawScreen);
            o.addProperty("audioDevice", audioDevice);
            o.addProperty("curseForgeProxy", curseForgeProxy);
            JsonArray arr = new JsonArray();
            for (String s : disabledParticles) arr.add(new JsonPrimitive(s));
            o.add("disabledParticles", arr);
            Json.write(file(), o);
        } catch (Exception ignored) {
        }
    }

    public static synchronized boolean isParticleDisabled(String id) {
        load();
        return disabledParticles.contains(id);
    }

    public static synchronized void setParticlesDisabled(Collection<String> ids, boolean disabled) {
        load();
        if (disabled) disabledParticles.addAll(ids);
        else disabledParticles.removeAll(ids);
        save();
    }

    public static synchronized void setParticleDisabled(String id, boolean disabled) {
        load();
        if (disabled) disabledParticles.add(id);
        else disabledParticles.remove(id);
        save();
    }
}
