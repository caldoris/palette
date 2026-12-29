package caldoris.palette;

import caldoris.palette.core.PaletteConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class Particles {
    private Particles() {
    }

    private static Object registry;
    private static boolean registryLooked;
    private static final Map<Object, String> ID_CACHE = new ConcurrentHashMap<>();

    private static Object registry() {
        if (!registryLooked) {
            registryLooked = true;
            try {
                Class<?> c = Class.forName("net.minecraft.core.registries.BuiltInRegistries");
                registry = c.getField("PARTICLE_TYPE").get(null);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            }
        }
        return registry;
    }

    public static List<String> all() {
        List<String> out = new ArrayList<>();
        Object reg = registry();
        if (!(reg instanceof Iterable<?> it)) return out;
        for (Object type : it) {
            String id = idOf(type);
            if (id != null && !out.contains(id)) out.add(id);
        }
        out.sort(String::compareTo);
        return out;
    }

    private static String idOf(Object type) {
        if (type == null) return null;
        String cached = ID_CACHE.get(type);
        if (cached != null) return cached;
        Object reg = registry();
        Object key = Refl.call(reg, "getKey", type);
        if (key == Refl.FAIL || key == null) return null;
        String id = key.toString();
        ID_CACHE.put(type, id);
        return id;
    }

    public static String label(String id) {
        String ns = "minecraft";
        String path = id;
        int i = id.indexOf(':');
        if (i >= 0) {
            ns = id.substring(0, i);
            path = id.substring(i + 1);
        }
        StringBuilder sb = new StringBuilder();
        for (String w : path.split("[_/]")) {
            if (w.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1).toLowerCase(Locale.ROOT));
        }
        return ns.equals("minecraft") ? sb.toString() : sb + " (" + ns + ")";
    }

    public static boolean isDisabled(Object particleOptions) {
        try {
            Object type = Refl.call(particleOptions, "getType");
            if (type == Refl.FAIL) return false;
            String id = idOf(type);
            return id != null && PaletteConfig.isParticleDisabled(id);
        } catch (RuntimeException e) {
            return false;
        }
    }
}
