package caldoris.palette;

import caldoris.palette.core.Core;
import caldoris.palette.core.Updates;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;

import java.lang.reflect.Field;

public class PaletteClient implements ClientModInitializer {
    public static final String MOD_ID = "palette";

    public static boolean bypass = false;

    private static Screen pending;

    @Override
    public void onInitializeClient() {
        Core.init(new FabricPlatform());
        Updates.resumePending();

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen.getClass() != OptionsScreen.class) return;
            if (bypass) {
                bypass = false;
                return;
            }
            if (ReloadRing.overlayPresent(client)) {
                pending = screen;
                return;
            }
            ScreenOpener.open(client, new SettingsScreen(findParent(screen), screen));
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            Screen waiting = pending;
            if (waiting == null || ReloadRing.overlayPresent(client)) return;
            pending = null;
            if (ReloadRing.screenNow(client) == waiting) ScreenOpener.open(client, new SettingsScreen(findParent(waiting), waiting));
        });
    }

    private static Screen findParent(Screen options) {
        for (Class<?> c = options.getClass(); c != null && c != Screen.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (!Screen.class.isAssignableFrom(f.getType())) continue;
                try {
                    f.setAccessible(true);
                    Object v = f.get(options);
                    if (v instanceof Screen s && s != options) return s;
                } catch (ReflectiveOperationException | RuntimeException ignored) {
                }
            }
        }
        return null;
    }
}
