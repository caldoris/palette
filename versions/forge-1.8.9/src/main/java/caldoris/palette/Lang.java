package caldoris.palette;

import net.minecraft.client.resources.I18n;
import net.minecraft.util.StatCollector;

public final class Lang {
    private Lang() {
    }

    public static boolean has(String key) {
        return StatCollector.canTranslate(key);
    }

    public static String get(String key, Object... args) {
        return I18n.format(key, args);
    }

    public static String opt(String key) {
        return has(key) ? I18n.format(key) : "";
    }
}
