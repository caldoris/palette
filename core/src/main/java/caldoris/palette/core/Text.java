package caldoris.palette.core;

import java.util.List;
import java.util.Locale;

public final class Text {
    private Text() {
    }

    public static String slug(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
    }

    public static boolean blank(String s) {
        return s == null || s.trim().isEmpty();
    }

    public static String authors(List<String> names) {
        StringBuilder sb = new StringBuilder();
        int shown = Math.min(3, names.size());
        for (int i = 0; i < shown; i++) {
            if (i > 0) sb.append(", ");
            sb.append(names.get(i));
        }
        if (names.size() > 3) sb.append(" +").append(names.size() - 3);
        return sb.toString();
    }
}
