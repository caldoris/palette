package caldoris.palette;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiContainerCreative;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

public class BindHandler {
    private static Field pressedField;
    private static Field pressTimeField;

    static {
        try {
            pressedField = ReflectionHelper.findField(KeyBinding.class, "pressed", "field_74513_e");
            pressTimeField = ReflectionHelper.findField(KeyBinding.class, "pressTime", "field_151474_i");
        } catch (Exception e) {
            pressedField = null;
            pressTimeField = null;
        }
    }

    private static Method keyTypedMethod;
    private static boolean keyTypedLooked;

    private static Method keyTyped() {
        if (!keyTypedLooked) {
            keyTypedLooked = true;
            try {
                keyTypedMethod = ReflectionHelper.findMethod(GuiScreen.class, null, new String[]{"keyTyped", "func_73869_a"}, char.class, int.class);
            } catch (Exception e) {
                keyTypedMethod = null;
            }
        }
        return keyTypedMethod;
    }

    private static boolean altTriggered(KeyBinding kb, int code) {
        for (List<Integer> alt : BindManager.alts(kb)) {
            if (alt.get(alt.size() - 1) != code) continue;
            boolean ok = true;
            for (int i = 0; i < alt.size() - 1; i++) {
                if (!down(alt.get(i))) {
                    ok = false;
                    break;
                }
            }
            if (ok) return true;
        }
        return false;
    }

    @SubscribeEvent
    public void onGuiKey(GuiScreenEvent.KeyboardInputEvent.Pre event) {
        if (!(event.gui instanceof GuiContainer) || !Keyboard.getEventKeyState()) return;
        if (event.gui instanceof GuiContainerCreative && ((GuiContainerCreative) event.gui).getSelectedTabIndex() == CreativeTabs.tabAllSearch.getTabIndex()) return;
        Method typed = keyTyped();
        if (typed == null) return;
        int code = Keyboard.getEventKey();
        Minecraft mc = Minecraft.getMinecraft();
        List<KeyBinding> targets = new java.util.ArrayList<KeyBinding>();
        targets.add(mc.gameSettings.keyBindInventory);
        targets.add(mc.gameSettings.keyBindDrop);
        for (KeyBinding hotbar : mc.gameSettings.keyBindsHotbar) targets.add(hotbar);
        for (KeyBinding kb : targets) {
            if (kb.getKeyCode() == 0 || !altTriggered(kb, code)) continue;
            try {
                typed.invoke(event.gui, '\0', kb.getKeyCode());
                event.setCanceled(true);
            } catch (ReflectiveOperationException ignored) {
            }
            return;
        }
    }

    @SubscribeEvent
    public void onKey(InputEvent.KeyInputEvent event) {
        handle(Keyboard.getEventKey(), Keyboard.getEventKeyState());
    }

    @SubscribeEvent
    public void onMouse(InputEvent.MouseInputEvent event) {
        int button = Mouse.getEventButton();
        if (button >= 0) handle(-100 + button, Mouse.getEventButtonState());
    }

    private static boolean down(int code) {
        return code < 0 ? Mouse.isButtonDown(code + 100) : Keyboard.isKeyDown(code);
    }

    private static boolean altFullyDown(List<Integer> alt) {
        for (Integer key : alt) {
            if (!down(key)) return false;
        }
        return true;
    }

    private static boolean primaryActive(KeyBinding kb) {
        if (kb.getKeyCode() == 0 || !down(kb.getKeyCode())) return false;
        for (Integer extra : BindManager.extras(kb)) {
            if (!down(extra)) return false;
        }
        return true;
    }

    private void handleAlts(int code, boolean pressed) {
        for (KeyBinding kb : Minecraft.getMinecraft().gameSettings.keyBindings) {
            List<List<Integer>> alts = BindManager.alts(kb);
            if (alts.isEmpty()) continue;
            boolean involved = false;
            boolean anyDown = false;
            for (List<Integer> alt : alts) {
                if (alt.contains(code)) involved = true;
                if (altFullyDown(alt)) anyDown = true;
            }
            if (!involved) continue;
            try {
                if (pressed && anyDown) {
                    pressedField.setBoolean(kb, true);
                    if (pressTimeField.getInt(kb) == 0) pressTimeField.setInt(kb, 1);
                } else if (!pressed && !anyDown && !primaryActive(kb)) {
                    pressedField.setBoolean(kb, false);
                }
            } catch (IllegalAccessException ignored) {
            }
        }
    }

    private void handle(int code, boolean pressed) {
        if (code == 0 || pressedField == null || pressTimeField == null) return;
        handleAlts(code, pressed);
        for (KeyBinding kb : Minecraft.getMinecraft().gameSettings.keyBindings) {
            if (kb.getKeyCode() != code) continue;
            try {
                if (!pressed) {
                    pressedField.setBoolean(kb, false);
                    continue;
                }
                List<Integer> extras = BindManager.extras(kb);
                boolean ok = true;
                for (Integer extra : extras) {
                    if (!down(extra)) {
                        ok = false;
                        break;
                    }
                }
                if (ok) {
                    pressedField.setBoolean(kb, true);
                    if (pressTimeField.getInt(kb) == 0) pressTimeField.setInt(kb, 1);
                } else {
                    pressedField.setBoolean(kb, false);
                    pressTimeField.setInt(kb, 0);
                }
            } catch (IllegalAccessException ignored) {
            }
        }
    }
}
