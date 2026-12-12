package cn.salasasa.boardgames.client.mixin;

import cn.salasasa.boardgames.client.DemoBoardInput;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class DemoBoardInputMixin {
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void boardgames$attack(CallbackInfoReturnable<Boolean> callback) {
        if (DemoBoardInput.click((Minecraft) (Object) this, true)) callback.setReturnValue(false);
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void boardgames$continueAttack(boolean holding, CallbackInfo callback) {
        if (!holding) return;
        var client = (Minecraft) (Object) this;
        if (DemoBoardInput.consumesAttack(client)) {
            client.gameMode.stopDestroyBlock();
            callback.cancel();
        }
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void boardgames$use(CallbackInfo callback) {
        if (DemoBoardInput.click((Minecraft) (Object) this, false)) callback.cancel();
    }
}
