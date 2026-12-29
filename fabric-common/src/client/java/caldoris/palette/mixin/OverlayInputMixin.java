package caldoris.palette.mixin;

import caldoris.palette.ReloadRing;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Overlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({KeyboardHandler.class, MouseHandler.class})
public abstract class OverlayInputMixin {
    @WrapOperation(method = "*", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Gui;overlay()Lnet/minecraft/client/gui/screens/Overlay;"), require = 0)
    private Overlay palette$overlay(Gui gui, Operation<Overlay> original) {
        Overlay overlay = original.call(gui);
        if (overlay != null && ReloadRing.hiddenInput()) {
            return null;
        }
        return overlay;
    }
}
