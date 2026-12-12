package cn.salasasa.boardgames.client.mixin;

import cn.salasasa.boardgames.block.BoardgameFurnitureTableBlock;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LevelRenderer.class)
abstract class FurnitureOutlineMixin {
    @Redirect(method = "renderHitOutline", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;"))
    private VoxelShape boardgames$showPlacementAnchor(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getBlock() instanceof BoardgameFurnitureTableBlock ? Shapes.block() : state.getShape(level, pos, context);
    }
}
