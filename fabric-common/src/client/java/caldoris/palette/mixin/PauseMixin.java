package caldoris.palette.mixin;

import caldoris.palette.ReloadRing;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class PauseMixin {
    @WrapOperation(method = {"runTick", "tick", "renderFrame"}, at = @At(value = "FIELD", target = "Lnet/minecraft/client/Minecraft;pause:Z", opcode = Opcodes.PUTFIELD), require = 0)
    private void palette$pauseField(Minecraft self, boolean value, Operation<Void> original) {
        if (value && ReloadRing.hiddenPause()) {
            original.call(self, false);
            return;
        }
        original.call(self, value);
    }

    @Inject(method = "isPaused", at = @At("RETURN"), cancellable = true, require = 0)
    private void palette$isPaused(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && ReloadRing.hiddenPause()) cir.setReturnValue(false);
    }
}
