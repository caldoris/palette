package caldoris.palette;

import caldoris.palette.core.AltBinds;
import caldoris.palette.core.KeyCombos;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Locale;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class BindManager {
    private BindManager() {
    }

    public record Chord(int type, int code) {
        public String id() {
            return (type == 1 ? "m:" : "k:") + code;
        }

        static Chord parse(String s) {
            try {
                return new Chord(s.startsWith("m:") ? 1 : 0, Integer.parseInt(s.substring(2)));
            } catch (RuntimeException e) {
                return null;
            }
        }
    }

    public record Alt(List<Chord> keys) {
        public Chord trigger() {
            return keys.get(keys.size() - 1);
        }
    }

    private static final Map<String, List<Alt>> ALTS = new HashMap<>();
    private static final Map<KeyMapping, Integer> ALT_CLICKS = new IdentityHashMap<>();

    public static synchronized List<Alt> alts(KeyMapping m) {
        List<Alt> cached = ALTS.get(m.getName());
        if (cached != null) return cached;
        List<Alt> list = new ArrayList<>();
        for (List<String> ids : AltBinds.get(m.getName())) {
            List<Chord> keys = new ArrayList<>();
            for (String id : ids) {
                Chord c = Chord.parse(id);
                if (c != null) keys.add(c);
            }
            if (!keys.isEmpty()) list.add(new Alt(List.copyOf(keys)));
        }
        List<Alt> frozen = List.copyOf(list);
        ALTS.put(m.getName(), frozen);
        return frozen;
    }

    public static synchronized void setAlts(KeyMapping m, List<Alt> alts) {
        List<List<String>> all = new ArrayList<>();
        if (alts != null) {
            for (Alt a : alts) {
                List<String> ids = new ArrayList<>();
                for (Chord c : a.keys()) ids.add(c.id());
                all.add(ids);
            }
        }
        AltBinds.set(m.getName(), all);
        ALTS.remove(m.getName());
    }

    public static String describeAlt(Alt a) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < a.keys().size(); i++) {
            if (i > 0) sb.append(" + ");
            sb.append(name(a.keys().get(i)));
        }
        return sb.toString();
    }

    public static List<String> altNames(KeyMapping m, int index) {
        List<String> out = new ArrayList<>();
        List<Alt> alts = alts(m);
        if (index < 0 || index >= alts.size()) return out;
        for (Chord c : alts.get(index).keys()) out.add(name(c));
        return out;
    }

    private static boolean altHeld(KeyMapping m) {
        List<Alt> alts = alts(m);
        if (alts.isEmpty() || !inGameplay()) return false;
        for (Alt a : alts) {
            if (allDown(a.keys())) return true;
        }
        return false;
    }

    private static synchronized boolean altClick(KeyMapping m) {
        Integer count = ALT_CLICKS.get(m);
        if (count == null || count <= 0) return false;
        ALT_CLICKS.put(m, count - 1);
        return true;
    }

    public static void onClick(InputConstants.Key key) {
        try {
            Chord pressed = chordOf(key);
            for (KeyMapping m : SettingsData.keyMappings(Minecraft.getInstance().options)) {
                List<Alt> alts = alts(m);
                if (alts.isEmpty()) continue;
                for (Alt a : alts) {
                    if (!a.trigger().equals(pressed)) continue;
                    if (!allDown(a.keys().subList(0, a.keys().size() - 1))) continue;
                    synchronized (BindManager.class) {
                        ALT_CLICKS.merge(m, 1, Integer::sum);
                    }
                    break;
                }
            }
        } catch (RuntimeException ignored) {
        }
    }

    private static final Map<String, List<Chord>> EXTRAS = new HashMap<>();

    public static synchronized List<Chord> extras(KeyMapping m) {
        List<Chord> cached = EXTRAS.get(m.getName());
        if (cached != null) return cached;
        List<Chord> list = new ArrayList<>();
        for (String id : KeyCombos.get(m.getName())) {
            Chord c = Chord.parse(id);
            if (c != null) list.add(c);
        }
        List<Chord> frozen = List.copyOf(list);
        EXTRAS.put(m.getName(), frozen);
        return frozen;
    }

    public static synchronized void setExtras(KeyMapping m, List<Chord> extras) {
        List<String> ids = new ArrayList<>();
        if (extras != null) {
            for (Chord c : extras) ids.add(c.id());
        }
        KeyCombos.set(m.getName(), ids);
        EXTRAS.remove(m.getName());
        conflictStamp = 0;
    }

    public static Chord chordOf(InputConstants.Key k) {
        return new Chord(k.getType() == InputConstants.Type.MOUSE ? 1 : 0, k.getValue());
    }

    public static InputConstants.Key keyOf(Chord c) {
        return (c.type() == 1 ? InputConstants.Type.MOUSE : keyboardType()).getOrCreate(c.code());
    }

    private static InputConstants.Type keyboardType() {
        for (InputConstants.Type t : InputConstants.Type.values()) {
            if (t.name().equals("KEYSYM")) return t;
        }
        for (InputConstants.Type t : InputConstants.Type.values()) {
            if (t != InputConstants.Type.MOUSE && !t.name().contains("SCAN")) return t;
        }
        return InputConstants.Type.values()[0];
    }

    public static String name(Chord c) {
        try {
            return keyOf(c).getDisplayName().getString();
        } catch (RuntimeException e) {
            return c.id();
        }
    }

    private static Field keyField;
    private static boolean keyFieldSearched;

    public static InputConstants.Key currentKey(KeyMapping m) {
        try {
            if (!keyFieldSearched) {
                keyFieldSearched = true;
                for (Field f : KeyMapping.class.getDeclaredFields()) {
                    if (f.getType() == InputConstants.Key.class && !Modifier.isStatic(f.getModifiers()) && !Modifier.isFinal(f.getModifiers())) {
                        f.setAccessible(true);
                        keyField = f;
                    }
                }
            }
            if (keyField != null) return (InputConstants.Key) keyField.get(m);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
        }
        return null;
    }

    public static Chord trigger(KeyMapping m) {
        if (m.isUnbound()) return null;
        InputConstants.Key k = currentKey(m);
        return k == null ? null : chordOf(k);
    }

    public static String describe(KeyMapping m) {
        StringBuilder sb = new StringBuilder();
        for (Chord c : implicit(m)) sb.append(name(c)).append(" + ");
        for (Chord c : extras(m)) sb.append(name(c)).append(" + ");
        sb.append(m.isUnbound() ? "" : m.getTranslatedKeyMessage().getString());
        return sb.toString();
    }

    public static List<String> keyNames(KeyMapping m) {
        List<String> out = new ArrayList<>();
        for (Chord c : implicit(m)) out.add(name(c));
        for (Chord c : extras(m)) out.add(name(c));
        if (!m.isUnbound()) out.add(m.getTranslatedKeyMessage().getString());
        return out;
    }

    private record Bind(Chord trigger, java.util.Set<String> mods) {
    }

    private static Bind mainBind(KeyMapping m) {
        if (m.isUnbound()) return null;
        Chord t = trigger(m);
        return t == null ? null : new Bind(t, chordIds(m));
    }

    private static Bind altBind(Alt a) {
        java.util.Set<String> mods = new java.util.HashSet<>();
        for (int i = 0; i < a.keys().size() - 1; i++) mods.add(a.keys().get(i).id());
        return new Bind(a.trigger(), mods);
    }

    private static List<KeyMapping> sharingWith(KeyMapping m, Bind mine) {
        List<KeyMapping> out = new ArrayList<>();
        if (mine == null) return out;
        for (KeyMapping other : SettingsData.keyMappings(Minecraft.getInstance().options)) {
            if (other == m) continue;
            List<Bind> theirs = new ArrayList<>();
            Bind main = mainBind(other);
            if (main != null) theirs.add(main);
            for (Alt a : alts(other)) theirs.add(altBind(a));
            for (Bind b : theirs) {
                if (b.trigger().equals(mine.trigger()) && mine.mods().containsAll(b.mods())) {
                    out.add(other);
                    break;
                }
            }
        }
        return out;
    }

    public static List<KeyMapping> sharing(KeyMapping m) {
        return sharingWith(m, mainBind(m));
    }

    public static List<KeyMapping> sharingAlt(KeyMapping m, int index) {
        List<Alt> list = alts(m);
        return index < 0 || index >= list.size() ? new ArrayList<>() : sharingWith(m, altBind(list.get(index)));
    }

    public static boolean filterMatches(KeyMapping m, int code, boolean mouse, boolean orig) {
        if (orig) return true;
        try {
            for (Alt a : alts(m)) {
                Chord t = a.trigger();
                if (t.type() != (mouse ? 1 : 0) || t.code() != code) continue;
                if (allDown(a.keys().subList(0, a.keys().size() - 1))) {
                    return true;
                }
            }
        } catch (RuntimeException ignored) {
        }
        return false;
    }

    private static java.util.Set<String> chordIds(KeyMapping m) {
        java.util.Set<String> ids = new java.util.HashSet<>();
        for (Chord c : implicit(m)) ids.add(c.id());
        for (Chord c : extras(m)) ids.add(c.id());
        return ids;
    }

    private static String signature(KeyMapping m) {
        Chord t = trigger(m);
        List<String> ids = new ArrayList<>();
        for (Chord c : implicit(m)) ids.add(c.id());
        for (Chord c : extras(m)) ids.add(c.id());
        java.util.Collections.sort(ids);
        return (t == null ? "-" : t.id()) + "|" + String.join(",", ids);
    }

    private static boolean down(Chord c) {
        if (InputState.isDown(c.type(), c.code())) return true;
        return c.type() == 1 ? Input.mouseDown(c.code()) : Input.keyDown(c.code());
    }

    private static boolean allDown(List<Chord> list) {
        for (Chord c : list) {
            if (!down(c)) return false;
        }
        return true;
    }

    private static boolean inGameplay() {
        return Compat.mouseGrabbed();
    }

    private static final Map<KeyMapping, Boolean> CONFLICTED = new IdentityHashMap<>();
    private static final Map<KeyMapping, Boolean> WAS_DOWN = new IdentityHashMap<>();
    private static long conflictStamp;

    private static boolean isConflicted(KeyMapping m) {
        long now = System.currentTimeMillis();
        if (now - conflictStamp > 500) {
            conflictStamp = now;
            CONFLICTED.clear();
            Map<String, Integer> counts = new HashMap<>();
            List<KeyMapping> all = SettingsData.keyMappings(Minecraft.getInstance().options);
            for (KeyMapping k : all) {
                if (!k.isUnbound()) counts.merge(signature(k), 1, Integer::sum);
            }
            for (KeyMapping k : all) {
                if (!k.isUnbound() && counts.getOrDefault(signature(k), 0) > 1) CONFLICTED.put(k, Boolean.TRUE);
            }
        }
        return CONFLICTED.containsKey(m);
    }

    public static boolean filterDown(KeyMapping m, boolean orig) {
        try {
            List<Chord> ex = extras(m);
            boolean exOk = ex.isEmpty() || allDown(ex);
            boolean main = false;
            if (orig) {
                main = exOk;
            } else if (isConflicted(m) && inGameplay()) {
                Chord t = trigger(m);
                main = t != null && down(t) && exOk;
            }
            return main || altHeld(m);
        } catch (RuntimeException e) {
            return orig;
        }
    }

    public static boolean filterClick(KeyMapping m, boolean orig) {
        try {
            List<Chord> ex = extras(m);
            boolean exOk = ex.isEmpty() || allDown(ex);
            boolean fired = orig && exOk;
            if (isConflicted(m) && inGameplay()) {
                Chord t = trigger(m);
                boolean now = t != null && down(t) && exOk;
                boolean was = WAS_DOWN.getOrDefault(m, false);
                WAS_DOWN.put(m, now);
                if (now && !was) fired = true;
            }
            return altClick(m) || fired;
        } catch (RuntimeException e) {
            return orig;
        }
    }

    private static final Chord F3 = new Chord(0, Input.F3);
    private static final Map<KeyMapping, Boolean> DEBUG = new IdentityHashMap<>();

    public static List<Chord> implicit(KeyMapping m) {
        return isDebugBind(m) ? List.of(F3) : List.of();
    }

    public static synchronized boolean isDebugBind(KeyMapping m) {
        return DEBUG.computeIfAbsent(m, k -> {
            String name = k.getName().toLowerCase(Locale.ROOT);
            String cat = Compat.categoryText(k);
            boolean debug = name.contains("debug") || cat.contains("debug");
            if (debug) {
                try {
                    InputConstants.Key d = k.getDefaultKey();
                    if (d != null && chordOf(d).type() == 0 && d.getValue() == Input.F3) debug = false;
                } catch (RuntimeException ignored) {
                }
            }
            return debug;
        });
    }
}
