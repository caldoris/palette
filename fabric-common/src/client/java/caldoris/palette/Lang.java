package caldoris.palette;

import caldoris.palette.core.Text;
import net.minecraft.locale.Language;

import java.util.HashSet;
import java.util.Set;

public final class Lang {
    private Lang() {
    }

    private static final Set<String> reported = new HashSet<>();

    public static boolean has(String key) {
        return Language.getInstance().has(key);
    }

    public static String get(String key) {
        return Language.getInstance().getOrDefault(key);
    }

    public static String opt(String key) {
        return has(key) ? get(key) : "";
    }

    public static void reportMissing(String key) {
        if (reported.add(key)) System.out.println("[Palette] No description for " + key);
    }

    public static String slug(String s) {
        return Text.slug(s);
    }

    public static String settingDesc(String key, String label) {
        String d = opt("palette.desc." + key);
        return d.isEmpty() ? opt("palette.desc.text." + slug(label)) : d;
    }

    public static String choiceDesc(String choiceKey, String label, String valueText) {
        String d = opt("palette.opt." + choiceKey);
        return d.isEmpty() ? opt("palette.opt.text." + slug(label) + "." + slug(valueText)) : d;
    }
}
