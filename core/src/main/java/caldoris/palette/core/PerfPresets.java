package caldoris.palette.core;

import com.google.gson.JsonObject;

public final class PerfPresets {
    private PerfPresets() {
    }

    public static final String[] NAMES = {"fast", "balanced", "quality"};

    private static final Object[][] MODERN = {
            {"options.renderDistance", 8, 12, 20},
            {"options.simulationDistance", 6, 10, 16},
            {"options.graphics", 0, 1, 2},
            {"options.renderClouds", 0, 1, 2},
            {"options.particles", 2, 1, 0},
            {"options.entityShadows", false, true, true},
            {"options.ao", false, true, true},
            {"options.mipmapLevels", 0, 2, 4},
            {"options.entityDistanceScaling", 0.5, 2.0, 5.0}
    };

    private static final String[][] LEGACY = {
            {"renderDistance", "6", "10", "16"},
            {"fancyGraphics", "false", "true", "true"},
            {"ao", "0", "1", "2"},
            {"particles", "2", "1", "0"},
            {"entityShadows", "false", "true", "true"},
            {"mipmapLevels", "0", "2", "4"},
            {"useVbo", "true", "true", "true"}
    };

    private static int index(String name) {
        for (int i = 0; i < NAMES.length; i++) {
            if (NAMES[i].equals(name)) return i;
        }
        return -1;
    }

    public static JsonObject modern(String name) {
        JsonObject out = new JsonObject();
        int i = index(name);
        if (i < 0) return out;
        for (Object[] row : MODERN) {
            Object v = row[i + 1];
            if (v instanceof Boolean) out.addProperty((String) row[0], (Boolean) v);
            else out.addProperty((String) row[0], (Number) v);
        }
        return out;
    }

    public static JsonObject legacy(String name) {
        JsonObject out = new JsonObject();
        int i = index(name);
        if (i < 0) return out;
        for (String[] row : LEGACY) out.addProperty(row[0], row[i + 1]);
        return out;
    }
}
