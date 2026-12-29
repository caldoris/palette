package caldoris.palette;

import caldoris.palette.core.PaletteConfig;
import net.minecraft.util.EnumParticleTypes;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class Particles {
    private Particles() {
    }

    public static boolean isDisabled(String name) {
        return PaletteConfig.isParticleDisabled(name);
    }

    public static void setDisabled(String name, boolean disabled) {
        PaletteConfig.setParticleDisabled(name, disabled);
    }

    public static void setAllDisabled(boolean disabled) {
        PaletteConfig.setParticlesDisabled(names(), disabled);
    }

    public static boolean isDisabled(int particleId) {
        EnumParticleTypes type = EnumParticleTypes.getParticleFromId(particleId);
        return type != null && isDisabled(type.getParticleName());
    }

    public static List<String> names() {
        List<String> out = new ArrayList<String>();
        for (EnumParticleTypes t : EnumParticleTypes.values()) {
            if (!out.contains(t.getParticleName())) out.add(t.getParticleName());
        }
        return out;
    }

    public static String label(String name) {
        StringBuilder sb = new StringBuilder();
        String[] parts = name.split("(?<=[a-z])(?=[A-Z])|_");
        for (String w : parts) {
            if (w.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1).toLowerCase(Locale.ROOT));
        }
        return sb.toString();
    }
}
