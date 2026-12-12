package cn.salasasa.boardgames.blockentity;

import cn.salasasa.boardgames.BoardGamesMod;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class FurnitureTableBlockEntity extends BlockEntity {
    public FurnitureTableBlockEntity(BlockPos pos, BlockState state) {
        super(BoardGamesMod.FURNITURE_TABLE_BE, pos, state);
    }
}
