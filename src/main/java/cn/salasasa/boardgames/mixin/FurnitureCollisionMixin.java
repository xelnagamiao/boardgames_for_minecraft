package cn.salasasa.boardgames.mixin;

import cn.salasasa.boardgames.block.BoardgameFurnitureTableBlock;
import cn.salasasa.boardgames.block.BoardTableBlock;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(BlockCollisions.class)
abstract class FurnitureCollisionMixin {
    // Furniture and chessboards can extend into the diagonal cell.
    //? if >=26.1 {
    /*@Redirect(method = "computeNext", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;is(Ljava/lang/Object;)Z"))
    private boolean boardgames$diagonalFurniture(BlockState state, Object vanilla) {
        return (vanilla instanceof Block b && state.is(b)) || state.getBlock() instanceof BoardgameFurnitureTableBlock
                || (state.getBlock() instanceof BoardTableBlock board && board.hasChessOverhang());
    }
    *///?} else {
    @Redirect(method = "computeNext", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/world/level/block/Block;)Z"))
    private boolean boardgames$diagonalFurniture(BlockState state, Block vanilla) {
        return state.is(vanilla) || state.getBlock() instanceof BoardgameFurnitureTableBlock
                || (state.getBlock() instanceof BoardTableBlock board && board.hasChessOverhang());
    }
    //?}
}
