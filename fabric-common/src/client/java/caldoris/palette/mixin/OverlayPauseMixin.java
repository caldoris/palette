package caldoris.palette.mixin;

import caldoris.palette.ReloadRing;
import net.minecraft.client.gui.screens.Overlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Overlay.class)
public abstract class OverlayPauseMixin {
    @Inject(method = {"isPausing", "isPauseScreen"}, at = @At("RETURN"), cancellable = true, require = 0)
    private void palette$pausing(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && ReloadRing.hiddenPause()) cir.setReturnValue(false);
    }
}
