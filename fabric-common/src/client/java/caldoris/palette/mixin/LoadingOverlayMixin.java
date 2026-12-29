package caldoris.palette.mixin;

import caldoris.palette.ReloadRing;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LoadingOverlay.class)
public abstract class LoadingOverlayMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), require = 0)
    private void palette$begin(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        ReloadRing.begin(g, this, mouseX, mouseY, delta);
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"), require = 0)
    private void palette$end(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        ReloadRing.end(g, this);
    }

    @Inject(method = {"isPausing", "isPauseScreen"}, at = @At("RETURN"), cancellable = true, require = 0)
    private void palette$pausing(CallbackInfoReturnable<Boolean> cir) {
        if (ReloadRing.hiddenPause()) cir.setReturnValue(false);
    }
}
