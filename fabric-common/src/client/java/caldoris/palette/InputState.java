package caldoris.palette;

import com.mojang.blaze3d.platform.InputConstants;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class InputState {
    private InputState() {
    }

    private static final Set<Integer> KEYS = ConcurrentHashMap.newKeySet();
    private static final Set<Integer> BUTTONS = ConcurrentHashMap.newKeySet();

    public static void key(int code, boolean down) {
        if (down) KEYS.add(code);
        else KEYS.remove(code);
    }

    public static void button(int code, boolean down) {
        if (down) BUTTONS.add(code);
        else BUTTONS.remove(code);
    }

    public static void track(InputConstants.Key key, boolean down) {
        if (key.getType() == InputConstants.Type.MOUSE) button(key.getValue(), down);
        else key(key.getValue(), down);
    }

    public static boolean isDown(int type, int code) {
        return type == 1 ? BUTTONS.contains(code) : KEYS.contains(code);
    }
}
