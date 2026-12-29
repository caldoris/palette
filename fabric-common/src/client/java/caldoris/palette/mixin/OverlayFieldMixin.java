package caldoris.palette.mixin;

import caldoris.palette.ReloadRing;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Overlay;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Gui.class)
public abstract class OverlayFieldMixin {
    @WrapOperation(method = "handleKeybinds", at = @At(value = "FIELD", target = "Lnet/minecraft/client/gui/Gui;overlay:Lnet/minecraft/client/gui/screens/Overlay;", opcode = Opcodes.GETFIELD), require = 0)
    private Overlay palette$overlayField(Gui self, Operation<Overlay> original) {
        Overlay overlay = original.call(self);
        return overlay != null && ReloadRing.hiddenInput() ? null : overlay;
    }
}
