package cn.salasasa.boardgames.client.mixin;

import cn.salasasa.boardgames.block.FurnitureLayout;
//? if >=26.1 {
/*import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?} else if >=1.21.11 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?} else if >=1.20.5 {
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
//?} else {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;

//? if >=26.1 {
/*@Mixin(Minecraft.class)
*///?} else {
@Mixin(GameRenderer.class)
//?}
abstract class FurniturePickingMixin {
    //? if >=26.1 {
    /*@Inject(method = "pick(F)V", at = @At("RETURN"))
    private void boardgames$pickOverhang(float partialTick, CallbackInfo callback) {
        Minecraft minecraft = (Minecraft) (Object) this;
        Entity camera = minecraft.getCameraEntity();
        var player = minecraft.player;
        var vanilla = minecraft.hitResult;
        if (camera == null || player == null || vanilla == null) return;
        double blockReach = player.blockInteractionRange();
        var start = camera.getEyePosition(partialTick);
        double limit = vanilla.getType() == HitResult.Type.MISS ? blockReach
                : Math.min(blockReach, start.distanceTo(vanilla.getLocation()) - 0.0001);
        if (limit <= 0) return;
        var end = start.add(camera.getViewVector(partialTick).scale(limit));
        var hit = FurnitureLayout.pickOverhang(camera.level(), start, end);
        if (hit != null) minecraft.hitResult = hit;
    }
    *///?} else if >=1.21.11 {
    /*@Shadow @Final private Minecraft minecraft;

    @Inject(method = "pick(F)V", at = @At("RETURN"))
    private void boardgames$pickOverhang(float partialTick, CallbackInfo callback) {
        Entity camera = minecraft.getCameraEntity();
        var player = minecraft.player;
        var vanilla = minecraft.hitResult;
        if (camera == null || player == null || vanilla == null) return;
        double blockReach = player.blockInteractionRange();
        var start = camera.getEyePosition(partialTick);
        double limit = vanilla.getType() == HitResult.Type.MISS ? blockReach
                : Math.min(blockReach, start.distanceTo(vanilla.getLocation()) - 0.0001);
        if (limit <= 0) return;
        var end = start.add(camera.getViewVector(partialTick).scale(limit));
        var hit = FurnitureLayout.pickOverhang(camera.level(), start, end);
        if (hit != null) minecraft.hitResult = hit;
    }
    *///?} else if >=1.20.5 {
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
    //?} else {
    /*@Shadow @Final private Minecraft minecraft;

    @Inject(method = "pick(F)V", at = @At("RETURN"))
    private void boardgames$pickOverhang(float partialTick, CallbackInfo callback) {
        Entity camera = minecraft.getCameraEntity();
        var player = minecraft.player;
        var vanilla = minecraft.hitResult;
        if (camera == null || player == null || vanilla == null) return;
        double blockReach = player.isCreative() ? 5.0 : 4.5;
        var start = camera.getEyePosition(partialTick);
        double limit = vanilla.getType() == HitResult.Type.MISS ? blockReach
                : Math.min(blockReach, start.distanceTo(vanilla.getLocation()) - 0.0001);
        if (limit <= 0) return;
        var end = start.add(camera.getViewVector(partialTick).scale(limit));
        var hit = FurnitureLayout.pickOverhang(camera.level(), start, end);
        if (hit != null) minecraft.hitResult = hit;
    }
    *///?}
}
