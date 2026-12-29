package caldoris.palette;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.LinkedHashSet;
import java.util.Set;

public final class Refl {
    private Refl() {
    }

    public static final Object FAIL = new Object();

    public static Object call(Object target, String name, Object... args) {
        if (target == null) return FAIL;
        for (Class<?> c : types(target.getClass())) {
            for (Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != args.length || Modifier.isStatic(m.getModifiers())) continue;
                if (!fits(m, args)) continue;
                try {
                    m.setAccessible(true);
                    return m.invoke(target, args);
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                }
            }
        }
        return FAIL;
    }

    public static boolean has(Object target, String name, int argc) {
        if (target == null) return false;
        for (Class<?> c : types(target.getClass())) {
            for (Method m : c.getDeclaredMethods()) {
                if (m.getName().equals(name) && m.getParameterCount() == argc && !Modifier.isStatic(m.getModifiers())) return true;
            }
        }
        return false;
    }

    private static boolean fits(Method m, Object[] args) {
        Class<?>[] p = m.getParameterTypes();
        for (int i = 0; i < p.length; i++) {
            if (args[i] == null) {
                if (p[i].isPrimitive()) return false;
                continue;
            }
            if (!box(p[i]).isInstance(args[i])) return false;
        }
        return true;
    }

    private static Class<?> box(Class<?> c) {
        if (!c.isPrimitive()) return c;
        if (c == int.class) return Integer.class;
        if (c == double.class) return Double.class;
        if (c == boolean.class) return Boolean.class;
        if (c == long.class) return Long.class;
        if (c == float.class) return Float.class;
        return c;
    }

    private static Set<Class<?>> types(Class<?> start) {
        Set<Class<?>> out = new LinkedHashSet<>();
        for (Class<?> c = start; c != null; c = c.getSuperclass()) {
            out.add(c);
            addInterfaces(c, out);
        }
        return out;
    }

    private static void addInterfaces(Class<?> c, Set<Class<?>> out) {
        for (Class<?> i : c.getInterfaces()) {
            if (out.add(i)) addInterfaces(i, out);
        }
    }
}
