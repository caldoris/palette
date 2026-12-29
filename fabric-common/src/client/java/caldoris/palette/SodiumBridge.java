package caldoris.palette;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

public final class SodiumBridge {
    private SodiumBridge() {
    }

    private static final class Node {
        final String kind;
        final Map<String, Object[]> calls = new HashMap<>();
        final List<Node> children = new ArrayList<>();
        Class<?> enumClass;
        String modId;
        String id;

        Node(String kind) {
            this.kind = kind;
        }

        Object arg(String method, int i) {
            Object[] a = calls.get(method);
            return a != null && a.length > i ? a[i] : null;
        }

        boolean has(String method) {
            return calls.containsKey(method);
        }
    }

    public static final class Captured {
        public final String modId;
        public final String modName;
        public final String pageName;
        public final String groupName;
        public final String id;
        public final String label;
        public final String tooltip;
        public final AbstractWidget widget;
        public final boolean needsReload;

        public final Runnable refresh;
        public final boolean dropdown;

        Captured(String modId, String modName, String pageName, String groupName, String id, String label, String tooltip,
                AbstractWidget widget, boolean needsReload, Runnable refresh, boolean dropdown) {
            this.modId = modId;
            this.modName = modName;
            this.pageName = pageName;
            this.groupName = groupName;
            this.id = id;
            this.label = label;
            this.tooltip = tooltip;
            this.widget = widget;
            this.needsReload = needsReload;
            this.refresh = refresh;
            this.dropdown = dropdown;
        }
    }

    public static volatile boolean rendererReload;
    public static volatile boolean assetReload;

    public static void applyPendingReloads() {
        Minecraft mc = Minecraft.getInstance();
        if (assetReload) {
            assetReload = false;
            rendererReload = false;
            Compat.reloadResources(mc);
        } else if (rendererReload) {
            rendererReload = false;
            Compat.rebuildRenderer(mc);
        }
    }

    private static final Map<String, Node> BY_ID = new HashMap<>();

    private static List<Node> cache;

    private static synchronized List<Node> capture() {
        if (cache != null) return cache;
        cache = new ArrayList<>();
        ClassLoader cl = SodiumBridge.class.getClassLoader();
        Class<?> builderType;
        try {
            builderType = Class.forName("net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder", false, cl);
        } catch (ClassNotFoundException | LinkageError e) {
            return cache;
        }
        List<EntrypointContainer<Object>> containers;
        try {
            containers = FabricLoader.getInstance().getEntrypointContainers("sodium:config_api_user", Object.class);
        } catch (Throwable t) {
            return cache;
        }
        for (EntrypointContainer<Object> c : containers) {
            ModContainer provider = c.getProvider();
            String modId = provider.getMetadata().getId();
            if (modId.equals("sodium")) continue;
            try {
                Object entry = c.getEntrypoint();
                Recorder rec = new Recorder(modId);
                Object builder = rec.proxy(builderType, new Node("ConfigBuilder"));
                for (String name : new String[]{"registerConfigEarly", "registerConfigLate"}) {
                    try {
                        Method m = entry.getClass().getMethod(name, builderType);
                        m.invoke(entry, builder);
                    } catch (NoSuchMethodException ignored) {
                    } catch (Throwable t) {
                        System.err.println("[Palette] Could not read options from " + modId + ": " + t);
                    }
                }
                cache.addAll(rec.mods);
            } catch (Throwable t) {
                System.err.println("[Palette] Could not load the options entrypoint of " + modId + ": " + t);
            }
        }
        return cache;
    }

    private static final class Recorder {
        final String defaultModId;
        final List<Node> mods = new ArrayList<>();
        final Map<Object, Node> byProxy = new IdentityHashMap<>();

        Recorder(String defaultModId) {
            this.defaultModId = defaultModId;
        }

        Object proxy(Class<?> iface, Node node) {
            Object p = Proxy.newProxyInstance(iface.getClassLoader(), new Class<?>[]{iface}, new Handler(iface, node));
            byProxy.put(p, node);
            return p;
        }

        private final class Handler implements InvocationHandler {
            final Class<?> iface;
            final Node node;

            Handler(Class<?> iface, Node node) {
                this.iface = iface;
                this.node = node;
            }

            @Override
            public Object invoke(Object self, Method m, Object[] args) {
                String name = m.getName();
                if (m.getDeclaringClass() == Object.class) {
                    return switch (name) {
                        case "hashCode" -> System.identityHashCode(self);
                        case "equals" -> self == args[0];
                        default -> "recorder";
                    };
                }
                Object[] a = args == null ? new Object[0] : args;
                Class<?> ret = m.getReturnType();

                if (name.equals("addPage") || name.equals("addOptionGroup") || name.equals("addOption")) {
                    for (Object o : a) {
                        Node child = byProxy.get(o);
                        if (child != null) node.children.add(child);
                    }
                    return ret == void.class ? null : self;
                }
                if (name.startsWith("registerOptionReplacement") || name.startsWith("registerOptionOverlay")) {
                    return ret == void.class ? null : self;
                }

                if (name.equals("registerOwnModOptions") || name.equals("registerModOptions")) {
                    Node mod = new Node("ModOptions");
                    mod.modId = a.length > 0 && a[0] instanceof String s ? s : defaultModId;
                    mods.add(mod);
                    return ret.isInterface() ? proxy(ret, mod) : null;
                }
                if (name.startsWith("create") && ret.isInterface()) {
                    Node n = new Node(kindOf(ret));
                    if (a.length > 1 && a[1] instanceof Class<?> cls) n.enumClass = cls;
                    if (a.length > 0 && a[0] != null && !(a[0] instanceof Class<?>)) {
                        n.id = a[0].toString();
                        BY_ID.put(n.id, n);
                    }
                    return proxy(ret, n);
                }

                if (!name.startsWith("get") && !name.startsWith("is")) node.calls.put(name, a);
                if (ret == void.class) return null;
                if (ret.isAssignableFrom(iface)) return self;
                if (ret.isInterface()) return proxy(ret, new Node(kindOf(ret)));
                if (ret == boolean.class) return false;
                if (ret.isPrimitive()) return 0;
                return null;
            }
        }

        private String kindOf(Class<?> iface) {
            String n = iface.getSimpleName();
            if (n.contains("BooleanOption")) return "bool";
            if (n.contains("IntegerOption")) return "int";
            if (n.contains("EnumOption")) return "enum";
            if (n.contains("ExternalButton")) return "button";
            if (n.contains("ExternalPage")) return "externalpage";
            if (n.contains("OptionPage")) return "page";
            if (n.contains("OptionGroup")) return "group";
            if (n.contains("ModOptions")) return "mod";
            return n;
        }
    }

    public static List<Captured> options(int colWidth, Screen host) {
        List<Captured> out = new ArrayList<>();
        for (Node mod : capture()) {
            Object named = mod.arg("setName", 0);
            String modName = named instanceof String ns && !ns.isBlank() ? ns : modName(mod.modId);
            for (Node page : mod.children) {
                if (page.kind.equals("externalpage")) {
                    String label = text(page.arg("setName", 0));
                    Object consumer = page.arg("setScreenConsumer", 0);
                    if (!label.isEmpty() && consumer != null) {
                        out.add(new Captured(mod.modId, modName, label, "", mod.modId + ":page:" + label, label, "",
                                openButton(label, consumer, colWidth, host), false, null, false));
                    }
                    continue;
                }
                if (!page.kind.equals("page")) continue;
                String pageName = text(page.arg("setName", 0));
                for (Node group : page.children) {
                    if (!group.kind.equals("group")) continue;
                    String groupName = text(group.arg("setName", 0));
                    for (Node opt : group.children) {
                        try {
                            Captured c = build(mod, modName, pageName, groupName, opt, colWidth, host);
                            if (c != null) out.add(c);
                        } catch (Throwable t) {
                            System.err.println("[Palette] Skipped an option from " + mod.modId + ": " + t);
                        }
                    }
                }
            }
        }
        return out;
    }

    private static String modName(String id) {
        return FabricLoader.getInstance().getModContainer(id).map(m -> m.getMetadata().getName()).orElse(id);
    }

    private static String text(Object o) {
        if (o instanceof Component c) return c.getString().replaceAll("§.", "");
        return o == null ? "" : String.valueOf(o);
    }

    private static Captured build(Node mod, String modName, String pageName, String groupName, Node opt, int colWidth, Screen host) {
        String label = text(opt.arg("setName", 0));
        if (label.isEmpty()) return null;
        String tooltip = tooltipOf(opt);
        boolean staticEnabled = !(opt.arg("setEnabled", 0) instanceof Boolean b) || b;
        boolean reload = flagsContain(opt, "RENDERER");
        boolean assets = flagsContain(opt, "ASSET");
        Minecraft mc = Minecraft.getInstance();
        Object storage = opt.arg("setStorageHandler", 0);
        Object applyHook = opt.arg("setApplyHook", 0);
        Runnable afterChange = () -> {
            if (storage != null) Refl.call(storage, "afterSave");
            if (applyHook != null) Refl.call(applyHook, "accept", state());
            if (assets) assetReload = true;
            else if (reload) rendererReload = true;
        };

        Built built;
        switch (opt.kind) {
            case "bool" -> built = boolButton(opt, label, colWidth, mc, afterChange);
            case "int" -> built = intSlider(opt, label, colWidth, afterChange);
            case "enum" -> built = enumDropdown(opt, label, colWidth, mc, afterChange, host);
            case "button" -> built = externalButton(opt, label, colWidth, host);
            default -> {
                return null;
            }
        }
        if (built == null) return null;
        Compat.clearTooltip(built.widget);
        final Runnable base = built.refresh;
        final AbstractWidget widget = built.widget;
        Runnable refresh = () -> {
            if (base != null) base.run();
            widget.active = staticEnabled && providerEnabled(opt);
        };
        refresh.run();
        return new Captured(mod.modId, modName, pageName, groupName, mod.modId + ":" + label, label, tooltip, widget, reload,
                refresh, built.dropdown);
    }

    private record Built(AbstractWidget widget, Runnable refresh, boolean dropdown) {
    }

    private static boolean flagsContain(Node opt, String part) {
        Object[] flags = opt.calls.get("setFlags");
        if (flags == null) return false;
        for (Object f : flags) {
            String s = String.valueOf(f);
            if (f != null && f.getClass().isArray()) s = java.util.Arrays.deepToString((Object[]) f);
            if (s.toUpperCase(Locale.ROOT).contains(part)) return true;
        }
        return false;
    }

    private static String tooltipOf(Node opt) {
        Object t = opt.arg("setTooltip", 0);
        if (t instanceof Component) return text(t);
        if (t != null) {
            Object value = null;
            try {
                Object getter = opt.arg("setBinding", 1);
                value = getter == null ? null : Refl.call(getter, "get");
                Object r = Refl.call(t, "apply", value == Refl.FAIL ? null : value);
                if (r instanceof Component) return text(r);
            } catch (RuntimeException ignored) {
            }
        }
        return "";
    }

    private static Object get(Node opt) {
        Object[] b = opt.calls.get("setBinding");
        if (b == null || b.length == 0) return null;
        Object v = b.length >= 2 ? (b[1] == null ? Refl.FAIL : Refl.call(b[1], "get")) : Refl.call(b[0], "load");
        return v == Refl.FAIL ? null : v;
    }

    private static void set(Node opt, Object value, Runnable after) {
        Object[] b = opt.calls.get("setBinding");
        if (b != null && b.length >= 2 && b[0] != null) Refl.call(b[0], "accept", value);
        else if (b != null && b.length == 1 && b[0] != null) Refl.call(b[0], "save", value);
        after.run();
    }

    private static Object state() {
        try {
            Class<?> type = Class.forName("net.caffeinemc.mods.sodium.api.config.ConfigState", false, SodiumBridge.class.getClassLoader());
            return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (self, m, args) -> {
                String name = m.getName();
                if (name.startsWith("read") && args != null && args.length > 0) {
                    Node n = BY_ID.get(String.valueOf(args[0]));
                    Object v = n == null ? null : get(n);
                    if (name.equals("readBooleanOption")) return Boolean.TRUE.equals(v);
                    if (name.equals("readIntOption")) return v instanceof Number num ? num.intValue() : 0;
                    return v;
                }
                if (m.getDeclaringClass() == Object.class) return name.equals("hashCode") ? 0 : name.equals("equals") ? self == args[0] : "state";
                return null;
            });
        } catch (ClassNotFoundException | LinkageError e) {
            return null;
        }
    }

    private static boolean providerEnabled(Node opt) {
        Object[] call = opt.calls.get("setEnabledProvider");
        if (call == null || call.length == 0 || call[0] == null) return true;
        try {
            Object r = Refl.call(call[0], "apply", state());
            return !(r instanceof Boolean b) || b;
        } catch (RuntimeException e) {
            return true;
        }
    }

    private static AbstractWidget openButton(String label, Object consumer, int w, Screen host) {
        return buttonFor(label, consumer, w, host);
    }

    private static Built boolButton(Node opt, String label, int w, Minecraft mc, Runnable after) {
        Button b = Button.builder(Component.literal(label), btn -> set(opt, !Boolean.TRUE.equals(get(opt)), after))
                .bounds(0, 0, w, 20).build();
        Runnable refresh = () -> b.setMessage(Component.literal(Gfx.ellipsize(mc.font, label + ": "
                + (Boolean.TRUE.equals(get(opt)) ? I18n.get("options.on") : I18n.get("options.off")), Math.max(40, b.getWidth() - 8))));
        refresh.run();
        return new Built(b, refresh, false);
    }

    private static Built intSlider(Node opt, String label, int w, Runnable after) {
        int[] r = rangeOf(opt);
        if (r == null) return null;
        int min = r[0];
        int max = r[1];
        int step = r[2];
        Object formatter = opt.arg("setValueFormatter", 0);
        Object cur = get(opt);
        int initial = cur instanceof Number n ? n.intValue() : min;
        SodiumSlider slider = new SodiumSlider(w, label, min, max, step, initial, v -> {
            if (formatter != null) {
                Object res = Refl.call(formatter, "format", v);
                if (res instanceof Component c) return c.getString();
            }
            return Integer.toString(v);
        }, v -> set(opt, v, after));
        return new Built(slider, null, false);
    }

    private static int[] rangeOf(Node opt) {
        Object[] rc = opt.calls.get("setRange");
        if (rc != null && rc.length >= 3) return new int[]{intOf(rc[0], 0), intOf(rc[1], 100), Math.max(1, intOf(rc[2], 1))};
        Object validator = rc != null && rc.length == 1 ? rc[0] : opt.arg("setValidator", 0);
        if (validator == null) {
            for (String provider : new String[]{"setRangeProvider", "setValidatorProvider"}) {
                Object fn = opt.arg(provider, 0);
                if (fn == null) continue;
                try {
                    Object res = Refl.call(fn, "apply", state());
                    if (res != Refl.FAIL && res != null) {
                        validator = res;
                        break;
                    }
                } catch (RuntimeException ignored) {
                }
            }
        }
        if (validator == null) return null;
        Object mn = Refl.call(validator, "min");
        Object mx = Refl.call(validator, "max");
        Object st = Refl.call(validator, "step");
        if (mn == Refl.FAIL || mx == Refl.FAIL) return null;
        return new int[]{intOf(mn, 0), intOf(mx, 100), Math.max(1, intOf(st, 1))};
    }

    private static int intOf(Object o, int fallback) {
        return o instanceof Number n ? n.intValue() : fallback;
    }

    private static Built enumDropdown(Node opt, String label, int w, Minecraft mc, Runnable after, Screen host) {
        List<Object> values = new ArrayList<>();
        Object allowed = opt.arg("setAllowedValues", 0);
        if (allowed == null && opt.arg("setAllowedValuesProvider", 0) != null) {
            Object res = Refl.call(opt.arg("setAllowedValuesProvider", 0), "apply", state());
            if (res != Refl.FAIL) allowed = res;
        }
        if (allowed instanceof Collection<?> col) values.addAll(col);
        else if (allowed instanceof Object[] arr) values.addAll(List.of(arr));
        if (values.isEmpty() && opt.enumClass != null && opt.enumClass.getEnumConstants() != null) values.addAll(List.of(opt.enumClass.getEnumConstants()));
        if (values.isEmpty()) return null;
        Object namer = opt.arg("setElementNameProvider", 0);

        Function<Object, String> nameOf = v -> {
            if (namer != null) {
                Object r = Refl.call(namer, "apply", v);
                if (r instanceof Component c) return c.getString();
            }
            Object r = Refl.call(v, "getName");
            if (r instanceof Component c) return c.getString();
            r = Refl.call(v, "getLocalizedName");
            if (r instanceof Component c) return c.getString();
            return String.valueOf(v);
        };

        final Button[] holder = new Button[1];
        Button b = Button.builder(Component.literal(label), btn -> {
            List<SettingsScreen.Choice> choices = new ArrayList<>();
            Object current = get(opt);
            String base = tooltipOf(opt);
            for (Object v : values) {
                String text = nameOf.apply(v);
                String desc = Lang.opt("palette.opt.text." + Lang.slug(label) + "." + Lang.slug(text));
                if (desc.isEmpty()) desc = base.isEmpty() ? I18n.get("palette.choicefallback", label, text) : base;
                choices.add(new SettingsScreen.Choice(text, desc, v.equals(current), () -> set(opt, v, after)));
            }
            ((SettingsScreen) host).openDropdown(choices, holder[0]);
        }).bounds(0, 0, w, 20).build();
        holder[0] = b;
        Runnable refresh = () -> {
            Object cur = get(opt);
            b.setMessage(Component.literal(Gfx.ellipsize(mc.font, label + ": " + (cur == null ? "?" : nameOf.apply(cur)), Math.max(40, b.getWidth() - 36))));
        };
        refresh.run();
        return new Built(b, refresh, true);
    }

    private static Built externalButton(Node opt, String label, int w, Screen host) {
        Object consumer = opt.arg("setScreenConsumer", 0);
        if (consumer == null) return null;
        return new Built(buttonFor(label, consumer, w, host), null, false);
    }

    private static Button buttonFor(String label, Object consumer, int w, Screen host) {
        return Button.builder(Component.literal(label + "..."), btn -> Refl.call(consumer, "accept", host)).bounds(0, 0, w, 20).build();
    }
}
