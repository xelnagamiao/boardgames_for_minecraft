package cn.salasasa.boardgames.client.mixin;

import cn.salasasa.boardgames.block.FurnitureLayout;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
abstract class FurniturePickingMixin {
    @Inject(method = "pick(Lnet/minecraft/world/entity/Entity;DDF)Lnet/minecraft/world/phys/HitResult;",
            at = @At("RETURN"), cancellable = true)
    private void boardgames$pickOverhang(Entity camera, double blockReach, double entityReach, float partialTick,
                                         CallbackInfoReturnable<HitResult> callback) {
        var start = camera.getEyePosition(partialTick);
        var vanilla = callback.getReturnValue();
        double limit = vanilla.getType() == HitResult.Type.MISS ? blockReach
                : Math.min(blockReach, start.distanceTo(vanilla.getLocation()) - 0.0001);
        if (limit <= 0) return;
        var end = start.add(camera.getViewVector(partialTick).scale(limit));
        var hit = FurnitureLayout.pickOverhang(camera.level(), start, end);
        if (hit != null) callback.setReturnValue(hit);
    }
}
