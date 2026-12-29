package caldoris.palette;

import net.minecraft.client.Minecraft;

import java.lang.reflect.Method;

public final class Input {
    private Input() {
    }

    public static final int ESCAPE = constant("KEY_ESCAPE", 256);
    public static final int DELETE = constant("KEY_DELETE", 261);
    public static final int F3 = constant("KEY_F3", 292);
    public static final int LEFT = constant("MOUSE_BUTTON_LEFT", -1);
    public static final int RIGHT = constant("MOUSE_BUTTON_RIGHT", -1);
    public static final int MIDDLE = constant("MOUSE_BUTTON_MIDDLE", -1);

    private static int constant(String name, int fallback) {
        try {
            return com.mojang.blaze3d.platform.InputConstants.class.getField(name).getInt(null);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return fallback;
        }
    }

    private static Method keyDownMethod;
    private static boolean keyDownLooked;

    public static boolean keyDown(int code) {
        try {
            if (!keyDownLooked) {
                keyDownLooked = true;
                for (Method m : com.mojang.blaze3d.platform.InputConstants.class.getMethods()) {
                    if (m.getName().equals("isKeyDown") && m.getParameterCount() == 2 && java.lang.reflect.Modifier.isStatic(m.getModifiers())) {
                        keyDownMethod = m;
                    }
                }
            }
            if (keyDownMethod == null) return false;
            Object window = Refl.call(Minecraft.getInstance(), "getWindow");
            if (window == Refl.FAIL) return false;
            Object first = window;
            if (keyDownMethod.getParameterTypes()[0] == long.class && !(window instanceof Long)) {
                first = Refl.call(window, "handle");
                if (first == Refl.FAIL) return false;
            }
            return Boolean.TRUE.equals(keyDownMethod.invoke(null, first, code));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return false;
        }
    }

    private static boolean pressed(String method) {
        try {
            Object handler = Minecraft.class.getField("mouseHandler").get(Minecraft.getInstance());
            return Boolean.TRUE.equals(Refl.call(handler, method));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    private static int left() {
        return LEFT >= 0 ? LEFT : 0;
    }

    private static int right() {
        return RIGHT >= 0 ? RIGHT : 1;
    }

    private static int middle() {
        return MIDDLE >= 0 ? MIDDLE : 2;
    }

    public static boolean isLeft(int button) {
        if (LEFT >= 0) return button == LEFT;
        return button == 0 || (pressed("isLeftPressed") && !pressed("isRightPressed") && !pressed("isMiddlePressed"));
    }

    public static boolean mouseDown(int button) {
        if (button == left()) return pressed("isLeftPressed");
        if (button == right()) return pressed("isRightPressed");
        if (button == middle()) return pressed("isMiddlePressed");
        return false;
    }
}
