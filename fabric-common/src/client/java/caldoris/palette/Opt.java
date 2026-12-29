package caldoris.palette;

import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

public final class Opt {
    public enum Kind {DROPDOWN, NATIVE}

    public final OptionInstance<Object> oi;
    public final String key;
    public final String label;
    public final Kind kind;
    public final List<Object> values;
    private final Function<Object, Object> toStr;

    private Opt(OptionInstance<Object> oi, String key, String label, Kind kind, List<Object> values, Function<Object, Object> toStr) {
        this.oi = oi;
        this.key = key;
        this.label = label;
        this.kind = kind;
        this.values = values;
        this.toStr = toStr;
    }

    @SuppressWarnings("unchecked")
    public static Opt of(OptionInstance<?> inst) {
        OptionInstance<Object> oi = (OptionInstance<Object>) inst;
        Component caption = caption(oi);
        String key = "";
        String label = "";
        if (caption != null) {
            label = caption.getString();
            if (caption.getContents() instanceof TranslatableContents tc) key = tc.getKey();
        }
        if (key.isEmpty()) key = label.toLowerCase(Locale.ROOT);

        Object vs = valueSet(oi);
        List<Object> list = vs == null ? null : cycleValues(vs);
        boolean slider = vs != null && Refl.has(vs, "toSliderValue", 1) && Refl.has(vs, "fromSliderValue", 1);
        boolean bool = list != null && list.size() == 2 && list.contains(Boolean.TRUE) && list.contains(Boolean.FALSE);
        Kind kind = Kind.NATIVE;
        if (list != null && !list.isEmpty() && !bool && (!slider || list.size() <= 6)) kind = Kind.DROPDOWN;
        return new Opt(oi, key, label, kind, kind == Kind.DROPDOWN ? list : List.of(), toStringFunction(oi));
    }

    public List<Object> currentValues() {
        Object vs = valueSet(oi);
        List<Object> list = vs == null ? null : cycleValues(vs);
        return list == null || list.isEmpty() ? values : list;
    }

    @SuppressWarnings("unchecked")
    private static Codec<Object> codecIn(Object target, boolean declaredOnly) {
        if (target == null) return null;
        Class<?> type = target instanceof Class<?> ? (Class<?>) target : target.getClass();
        Object instance = target instanceof Class<?> ? null : target;
        java.util.Set<Class<?>> seen = new java.util.HashSet<>();
        java.util.ArrayDeque<Class<?>> queue = new java.util.ArrayDeque<>();
        queue.add(type);
        while (!queue.isEmpty()) {
            Class<?> c = queue.poll();
            if (c == null || c == Object.class || !seen.add(c)) continue;
            if (instance != null) {
                for (Method m : c.getDeclaredMethods()) {
                    if (Modifier.isStatic(m.getModifiers()) || m.getParameterCount() != 0 || !Codec.class.isAssignableFrom(m.getReturnType())) continue;
                    try {
                        m.setAccessible(true);
                        Object r = m.invoke(instance);
                        if (r != null) return (Codec<Object>) r;
                    } catch (ReflectiveOperationException | RuntimeException ignored) {
                    }
                }
                for (java.lang.reflect.Field f : c.getDeclaredFields()) {
                    if (Modifier.isStatic(f.getModifiers()) || !Codec.class.isAssignableFrom(f.getType())) continue;
                    try {
                        f.setAccessible(true);
                        Object r = f.get(instance);
                        if (r != null) return (Codec<Object>) r;
                    } catch (ReflectiveOperationException | RuntimeException ignored) {
                    }
                }
            }
            if (declaredOnly) break;
            if (c.getSuperclass() != null) queue.add(c.getSuperclass());
            for (Class<?> i : c.getInterfaces()) queue.add(i);
        }
        return null;
    }

    private Codec<Object> codec() {
        Codec<Object> c = codecIn(oi, true);
        if (c == null) c = codecIn(valueSet(oi), false);
        return c;
    }

    public JsonElement encode() {
        try {
            Object current = oi.get();
            Codec<Object> c = codec();
            JsonElement viaCodec = c == null ? null : c.encodeStart(JsonOps.INSTANCE, current).result().orElse(null);
            if (viaCodec != null) return viaCodec;
            if (current instanceof Integer || current instanceof Double || current instanceof Float || current instanceof Long) return new com.google.gson.JsonPrimitive((Number) current);
            if (current instanceof Boolean b) return new com.google.gson.JsonPrimitive(b);
            if (current instanceof String text) return new com.google.gson.JsonPrimitive(text);
            return null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static Object plainValue(JsonElement json, Object current) {
        try {
            if (!json.isJsonPrimitive()) return null;
            com.google.gson.JsonPrimitive p = json.getAsJsonPrimitive();
            if (current instanceof Integer && p.isNumber()) return p.getAsInt();
            if (current instanceof Double && p.isNumber()) return p.getAsDouble();
            if (current instanceof Boolean && p.isBoolean()) return p.getAsBoolean();
            if (current instanceof String && p.isString()) return p.getAsString();
        } catch (RuntimeException ignored) {
        }
        return null;
    }

    public int decodeAndSet(JsonElement json) {
        try {
            Codec<Object> c = codec();
            if (c == null) return -1;
            Object value = c.parse(JsonOps.INSTANCE, json).result().orElse(null);
            if (value == null) value = plainValue(json, oi.get());
            if (value == null) return -1;
            if (java.util.Objects.equals(value, oi.get())) return 0;
            oi.set(value);
            return 1;
        } catch (RuntimeException e) {
            return -1;
        }
    }

    public Object get() {
        return oi.get();
    }

    public void set(Object v) {
        try {
            oi.set(v);
        } catch (RuntimeException ignored) {
        }
    }

    public String text(Object v) {
        String t;
        try {
            Object r = toStr == null ? null : toStr.apply(v);
            t = r instanceof Component c ? c.getString() : String.valueOf(v);
        } catch (RuntimeException e) {
            t = String.valueOf(v);
        }
        int i = t.indexOf(": ");
        if (i >= 0 && t.startsWith(label)) t = t.substring(i + 2);
        return t;
    }

    public String choiceKey(Object v) {
        if (v instanceof Boolean b) return key + (b ? ".on" : ".off");
        Object k = Refl.call(v, "getKey");
        if (k instanceof String s && !s.isEmpty()) return s;
        return key + "." + text(v).toLowerCase(Locale.ROOT).replace(' ', '_');
    }

    public AbstractWidget createNative(Options options, int width) {
        try {
            Method m = OptionInstance.class.getMethod("createButton", Options.class, int.class, int.class, int.class);
            return (AbstractWidget) m.invoke(oi, options, 0, 0, width);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
        try {
            Method m = OptionInstance.class.getMethod("createButton", Options.class);
            return (AbstractWidget) m.invoke(oi, options);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
        return null;
    }

    private static Object valueSet(OptionInstance<?> oi) {
        Object r = Refl.call(oi, "values");
        if (r != Refl.FAIL && r != null) return r;
        for (Field f : OptionInstance.class.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers()) || !f.getType().getSimpleName().equals("ValueSet")) continue;
            try {
                f.setAccessible(true);
                return f.get(oi);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return null;
    }

    private static List<Object> cycleValues(Object vs) {
        Object sup = Refl.call(vs, "valueListSupplier");
        if (sup == Refl.FAIL || sup == null) return null;
        for (String n : new String[]{"getDefaultList", "getSelectedList"}) {
            Object l = Refl.call(sup, n);
            if (l instanceof List<?> list && !list.isEmpty()) return new ArrayList<>(list);
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static Function<Object, Object> toStringFunction(OptionInstance<?> oi) {
        for (Field f : OptionInstance.class.getDeclaredFields()) {
            if (f.getName().equals("toString") && Function.class.isAssignableFrom(f.getType())) {
                try {
                    f.setAccessible(true);
                    return (Function<Object, Object>) f.get(oi);
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                }
            }
        }
        return null;
    }

    private static Component caption(OptionInstance<?> oi) {
        for (Field f : OptionInstance.class.getDeclaredFields()) {
            if (f.getType() == Component.class && !Modifier.isStatic(f.getModifiers())) {
                try {
                    f.setAccessible(true);
                    return (Component) f.get(oi);
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                }
            }
        }
        return null;
    }
}
