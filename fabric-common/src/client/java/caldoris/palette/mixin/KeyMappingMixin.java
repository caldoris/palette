package caldoris.palette.mixin;

import caldoris.palette.BindManager;
import caldoris.palette.InputState;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(KeyMapping.class)
public abstract class KeyMappingMixin {
    @Inject(method = "isDown", at = @At("RETURN"), cancellable = true, require = 0)
    private void palette$isDown(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(BindManager.filterDown((KeyMapping) (Object) this, cir.getReturnValueZ()));
    }

    @Inject(method = "matches(Lnet/minecraft/client/input/KeyEvent;)Z", at = @At("RETURN"), cancellable = true, require = 0)
    private void palette$matches(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(BindManager.filterMatches((KeyMapping) (Object) this, event.key(), false, cir.getReturnValueZ()));
    }

    @Inject(method = "matchesMouse(Lnet/minecraft/client/input/MouseButtonEvent;)Z", at = @At("RETURN"), cancellable = true, require = 0)
    private void palette$matchesMouse(MouseButtonEvent event, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(BindManager.filterMatches((KeyMapping) (Object) this, event.button(), true, cir.getReturnValueZ()));
    }

    @Inject(method = "set(Lcom/mojang/blaze3d/platform/InputConstants$Key;Z)V", at = @At("HEAD"), require = 0)
    private static void palette$set(InputConstants.Key key, boolean down, CallbackInfo ci) {
        InputState.track(key, down);
    }

    @Inject(method = "click(Lcom/mojang/blaze3d/platform/InputConstants$Key;)V", at = @At("HEAD"), require = 0)
    private static void palette$click(InputConstants.Key key, CallbackInfo ci) {
        BindManager.onClick(key);
    }

    @Inject(method = "consumeClick", at = @At("RETURN"), cancellable = true, require = 0)
    private void palette$consumeClick(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(BindManager.filterClick((KeyMapping) (Object) this, cir.getReturnValueZ()));
    }
}
