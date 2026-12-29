package caldoris.palette.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class AltBinds {
    private AltBinds() {
    }

    private static final Map<String, List<List<String>>> ALTS = new LinkedHashMap<String, List<List<String>>>();
    private static boolean loaded;

    private static Path file() {
        return Core.platform().configDir().resolve("palette-alt-binds.json");
    }

    private static void load() {
        if (loaded) return;
        loaded = true;
        try {
            Path p = file();
            if (!Files.exists(p)) return;
            for (Map.Entry<String, JsonElement> e : Json.read(p).entrySet()) {
                List<List<String>> binds = new ArrayList<List<String>>();
                for (JsonElement alt : e.getValue().getAsJsonArray()) {
                    List<String> keys = new ArrayList<String>();
                    for (JsonElement key : alt.getAsJsonArray()) keys.add(key.getAsString());
                    if (!keys.isEmpty()) binds.add(keys);
                }
                if (!binds.isEmpty()) ALTS.put(e.getKey(), binds);
            }
        } catch (Exception ignored) {
        }
    }

    private static void save() {
        try {
            JsonObject root = new JsonObject();
            for (Map.Entry<String, List<List<String>>> e : ALTS.entrySet()) {
                JsonArray binds = new JsonArray();
                for (List<String> alt : e.getValue()) {
                    JsonArray keys = new JsonArray();
                    for (String id : alt) keys.add(new JsonPrimitive(id));
                    binds.add(keys);
                }
                root.add(e.getKey(), binds);
            }
            Json.write(file(), root);
        } catch (Exception ignored) {
        }
    }

    public static synchronized List<List<String>> get(String bind) {
        load();
        List<List<String>> stored = ALTS.get(bind);
        List<List<String>> copy = new ArrayList<List<String>>();
        if (stored != null) {
            for (List<String> alt : stored) copy.add(new ArrayList<String>(alt));
        }
        return copy;
    }

    public static synchronized void set(String bind, List<List<String>> alts) {
        load();
        List<List<String>> clean = new ArrayList<List<String>>();
        if (alts != null) {
            for (List<String> alt : alts) {
                if (!alt.isEmpty()) clean.add(new ArrayList<String>(alt));
            }
        }
        if (clean.isEmpty()) ALTS.remove(bind);
        else ALTS.put(bind, clean);
        save();
    }
}
