package caldoris.palette;

import caldoris.palette.core.ModInfo;
import caldoris.palette.core.Text;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.fabricmc.loader.api.metadata.ModOrigin;
import net.minecraft.client.gui.screens.Screen;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

public final class ModConfigs {
    private ModConfigs() {
    }

    public record Entry(String id, String name, String version, String description, String authors,
            Function<Screen, Screen> factory, ModContainer container) implements ModInfo {
        public boolean hasSettings() {
            return factory != null;
        }

        @Override
        public Path jar() {
            try {
                if (container.getOrigin().getKind() != ModOrigin.Kind.PATH) return null;
                List<Path> paths = container.getOrigin().getPaths();
                if (paths.size() != 1) return null;
                Path p = paths.get(0);
                return Files.isRegularFile(p) && p.getFileName().toString().toLowerCase().endsWith(".jar") ? p : null;
            } catch (RuntimeException e) {
                return null;
            }
        }

        @Override
        public String contact(String key) {
            try {
                return container.getMetadata().getContact().get(key).orElse(null);
            } catch (RuntimeException e) {
                return null;
            }
        }
    }

    private static final String API_PREFIX = "com.terraformersmc.modmenu.";
    private static final Set<String> EMBEDDED = Set.of(
            API_PREFIX + "api.ConfigScreenFactory",
            API_PREFIX + "api.ModMenuApi",
            API_PREFIX + "api.UpdateChannel",
            API_PREFIX + "api.UpdateChecker",
            API_PREFIX + "api.UpdateInfo",
            API_PREFIX + "util.NullScreenFactory");

    private static List<Entry> cache;

    public static synchronized List<Entry> all() {
        if (cache == null) cache = discover();
        return cache;
    }

    private static boolean apiPresent() {
        try {
            Class.forName(API_PREFIX + "api.ModMenuApi", false, ModConfigs.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    private static List<Entry> discover() {
        Map<String, Entry> out = new LinkedHashMap<>();
        List<ModContainer> mods = new ArrayList<>(FabricLoader.getInstance().getAllMods());

        for (ModContainer mod : mods) {
            try {
                ModOrigin.Kind kind = mod.getOrigin().getKind();
                if (kind == ModOrigin.Kind.NESTED || kind == ModOrigin.Kind.UNKNOWN) continue;
                out.put(mod.getMetadata().getId(), entry(mod, null));
            } catch (Throwable ignored) {
            }
        }

        boolean sharedApi = apiPresent();
        for (ModContainer mod : mods) {
            for (String className : modMenuEntrypoints(mod)) {
                try {
                    Object api = instantiate(mod, className, sharedApi);
                    if (api == null) continue;

                    Object f = call(api, "getModConfigScreenFactory");
                    if (f != null && !f.getClass().getSimpleName().contains("NullScreenFactory")) {
                        Function<Screen, Screen> fn = wrap(f);
                        if (fn != null && out.containsKey(mod.getMetadata().getId())) out.put(mod.getMetadata().getId(), entry(mod, fn));
                    }

                    Object provided = call(api, "getProvidedConfigScreenFactories");
                    if (provided instanceof Map<?, ?> map) {
                        for (Map.Entry<?, ?> e : map.entrySet()) {
                            if (!(e.getKey() instanceof String modId) || e.getValue() == null) continue;
                            ModContainer target = FabricLoader.getInstance().getModContainer(modId).orElse(null);
                            Function<Screen, Screen> fn = wrap(e.getValue());
                            if (target != null && fn != null && out.containsKey(modId)) out.put(modId, entry(target, fn));
                        }
                    }
                } catch (Throwable t) {
                }
            }
        }
        List<Entry> list = new ArrayList<>(out.values());
        list.sort(Comparator.comparing(e -> e.name().toLowerCase()));
        return list;
    }

    private static Entry entry(ModContainer mod, Function<Screen, Screen> fn) {
        ModMetadata md = mod.getMetadata();
        List<String> names = new ArrayList<>();
        try {
            for (var person : md.getAuthors()) names.add(person.getName());
        } catch (RuntimeException ignored) {
        }
        String authors = Text.authors(names);
        return new Entry(md.getId(), md.getName(), md.getVersion().getFriendlyString(), md.getDescription(), authors, fn, mod);
    }

    private static List<String> modMenuEntrypoints(ModContainer mod) {
        List<String> out = new ArrayList<>();
        try {
            Optional<Path> p = mod.findPath("fabric.mod.json");
            if (p.isEmpty()) return out;
            JsonObject root = JsonParser.parseString(Files.readString(p.get())).getAsJsonObject();
            JsonObject eps = root.has("entrypoints") && root.get("entrypoints").isJsonObject() ? root.getAsJsonObject("entrypoints") : null;
            if (eps == null || !eps.has("modmenu")) return out;
            JsonElement mm = eps.get("modmenu");
            if (mm.isJsonArray()) {
                for (JsonElement el : mm.getAsJsonArray()) addEntrypoint(out, el);
            } else {
                addEntrypoint(out, mm);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    private static void addEntrypoint(List<String> out, JsonElement el) {
        String v = null;
        if (el.isJsonPrimitive()) v = el.getAsString();
        else if (el.isJsonObject() && el.getAsJsonObject().has("value")) v = el.getAsJsonObject().get("value").getAsString();
        if (v != null && !v.contains("::")) out.add(v);
    }

    private static Object instantiate(ModContainer mod, String className, boolean sharedApi) throws Exception {
        Class<?> c = sharedApi
                ? Class.forName(className, true, ModConfigs.class.getClassLoader())
                : new ApiLoader(mod, className).loadClass(className);
        var ctor = c.getDeclaredConstructor();
        ctor.setAccessible(true);
        return ctor.newInstance();
    }

    private static Object call(Object target, String name) throws ReflectiveOperationException {
        Method m = target.getClass().getMethod(name);
        m.setAccessible(true);
        return m.invoke(target);
    }

    private static Function<Screen, Screen> wrap(Object factory) {
        Method create = null;
        Set<Class<?>> types = new LinkedHashSet<>();
        for (Class<?> c = factory.getClass(); c != null; c = c.getSuperclass()) {
            types.add(c);
            collectInterfaces(c, types);
        }
        for (Class<?> t : types) {
            try {
                create = t.getMethod("create", Screen.class);
                if (java.lang.reflect.Modifier.isPublic(t.getModifiers())) break;
            } catch (NoSuchMethodException ignored) {
            }
        }
        if (create == null) return null;
        final Method m = create;
        return parent -> {
            try {
                m.setAccessible(true);
                return (Screen) m.invoke(factory, parent);
            } catch (ReflectiveOperationException | RuntimeException e) {
                System.err.println("[Palette] Config screen failed to open: " + e);
                return null;
            }
        };
    }

    private static void collectInterfaces(Class<?> c, Set<Class<?>> out) {
        for (Class<?> i : c.getInterfaces()) {
            if (out.add(i)) collectInterfaces(i, out);
        }
    }

    private static final class ApiLoader extends ClassLoader {
        private final ModContainer mod;
        private final String root;

        ApiLoader(ModContainer mod, String root) {
            super(ModConfigs.class.getClassLoader());
            this.mod = mod;
            this.root = root;
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            synchronized (getClassLoadingLock(name)) {
                Class<?> c = findLoadedClass(name);
                if (c == null) {
                    byte[] bytes = null;
                    if (name.startsWith(API_PREFIX) && EMBEDDED.contains(name)) bytes = embedded(name);
                    else if (name.equals(root) || name.startsWith(root + "$")) bytes = fromMod(name);
                    if (bytes == null) return super.loadClass(name, resolve);
                    c = defineClass(name, bytes, 0, bytes.length);
                }
                if (resolve) resolveClass(c);
                return c;
            }
        }

        private byte[] embedded(String name) {
            try (InputStream in = ModConfigs.class.getResourceAsStream("/modmenu_api/" + name + ".bin")) {
                return in == null ? null : in.readAllBytes();
            } catch (Exception e) {
                return null;
            }
        }

        private byte[] fromMod(String name) {
            try {
                Optional<Path> p = mod.findPath(name.replace('.', '/') + ".class");
                return p.isEmpty() ? null : Files.readAllBytes(p.get());
            } catch (Exception e) {
                return null;
            }
        }
    }
}
