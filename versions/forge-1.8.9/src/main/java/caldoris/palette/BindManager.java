package caldoris.palette;

import caldoris.palette.core.AltBinds;
import caldoris.palette.core.KeyCombos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class BindManager {
    private BindManager() {
    }

    private static final Map<String, List<Integer>> CACHE = new HashMap<String, List<Integer>>();

    public static synchronized List<Integer> extras(KeyBinding kb) {
        List<Integer> cached = CACHE.get(kb.getKeyDescription());
        if (cached == null) {
            cached = new ArrayList<Integer>();
            for (String id : KeyCombos.get(kb.getKeyDescription())) {
                try {
                    cached.add(Integer.valueOf(id));
                } catch (NumberFormatException ignored) {
                }
            }
            CACHE.put(kb.getKeyDescription(), cached);
        }
        return new ArrayList<Integer>(cached);
    }

    public static synchronized void setExtras(KeyBinding kb, List<Integer> extras) {
        List<String> ids = new ArrayList<String>();
        if (extras != null) {
            for (Integer code : extras) ids.add(String.valueOf(code));
        }
        KeyCombos.set(kb.getKeyDescription(), ids);
        CACHE.remove(kb.getKeyDescription());
    }

    private static final Map<String, List<List<Integer>>> ALTS = new HashMap<String, List<List<Integer>>>();

    public static synchronized List<List<Integer>> alts(KeyBinding kb) {
        List<List<Integer>> cached = ALTS.get(kb.getKeyDescription());
        if (cached == null) {
            cached = new ArrayList<List<Integer>>();
            for (List<String> ids : AltBinds.get(kb.getKeyDescription())) {
                List<Integer> keys = new ArrayList<Integer>();
                for (String id : ids) {
                    try {
                        keys.add(Integer.valueOf(id));
                    } catch (NumberFormatException ignored) {
                    }
                }
                if (!keys.isEmpty()) cached.add(keys);
            }
            ALTS.put(kb.getKeyDescription(), cached);
        }
        List<List<Integer>> copy = new ArrayList<List<Integer>>();
        for (List<Integer> alt : cached) copy.add(new ArrayList<Integer>(alt));
        return copy;
    }

    public static synchronized void setAlts(KeyBinding kb, List<List<Integer>> alts) {
        List<List<String>> all = new ArrayList<List<String>>();
        if (alts != null) {
            for (List<Integer> alt : alts) {
                List<String> ids = new ArrayList<String>();
                for (Integer code : alt) ids.add(String.valueOf(code));
                all.add(ids);
            }
        }
        AltBinds.set(kb.getKeyDescription(), all);
        ALTS.remove(kb.getKeyDescription());
    }

    public static String describeAlt(List<Integer> alt) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < alt.size(); i++) {
            if (i > 0) sb.append(" + ");
            sb.append(name(alt.get(i)));
        }
        return sb.toString();
    }

    public static List<String> altNames(KeyBinding kb, int index) {
        List<String> out = new ArrayList<String>();
        List<List<Integer>> alts = alts(kb);
        if (index < 0 || index >= alts.size()) return out;
        for (Integer code : alts.get(index)) out.add(name(code));
        return out;
    }

    public static String name(int code) {
        return GameSettings.getKeyDisplayString(code);
    }

    public static String describe(KeyBinding kb) {
        StringBuilder sb = new StringBuilder();
        for (Integer c : extras(kb)) sb.append(name(c)).append(" + ");
        sb.append(name(kb.getKeyCode()));
        return sb.toString();
    }

    public static List<String> keyNames(KeyBinding kb) {
        List<String> out = new ArrayList<String>();
        for (Integer c : extras(kb)) out.add(name(c));
        if (kb.getKeyCode() != 0) out.add(name(kb.getKeyCode()));
        return out;
    }

    private static final class Bind {
        final int trigger;
        final Set<Integer> mods;

        Bind(int trigger, Set<Integer> mods) {
            this.trigger = trigger;
            this.mods = mods;
        }
    }

    private static Bind mainBind(KeyBinding kb) {
        if (kb.getKeyCode() == 0) return null;
        return new Bind(kb.getKeyCode(), new HashSet<Integer>(extras(kb)));
    }

    private static Bind altBind(List<Integer> alt) {
        Set<Integer> mods = new HashSet<Integer>(alt.subList(0, alt.size() - 1));
        return new Bind(alt.get(alt.size() - 1), mods);
    }

    private static List<KeyBinding> sharingWith(KeyBinding kb, Bind mine) {
        List<KeyBinding> out = new ArrayList<KeyBinding>();
        if (mine == null) return out;
        for (KeyBinding other : Minecraft.getMinecraft().gameSettings.keyBindings) {
            if (other == kb) continue;
            List<Bind> theirs = new ArrayList<Bind>();
            Bind main = mainBind(other);
            if (main != null) theirs.add(main);
            for (List<Integer> alt : alts(other)) theirs.add(altBind(alt));
            for (Bind b : theirs) {
                if (b.trigger == mine.trigger && mine.mods.containsAll(b.mods)) {
                    out.add(other);
                    break;
                }
            }
        }
        return out;
    }

    public static List<KeyBinding> sharing(KeyBinding kb) {
        return sharingWith(kb, mainBind(kb));
    }

    public static List<KeyBinding> sharingAlt(KeyBinding kb, int index) {
        List<List<Integer>> list = alts(kb);
        return index < 0 || index >= list.size() ? new ArrayList<KeyBinding>() : sharingWith(kb, altBind(list.get(index)));
    }
}
