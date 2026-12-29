package cn.salasasa.boardgames.blockentity;

import cn.salasasa.boardgames.BoardGamesMod;
import cn.salasasa.boardgames.block.FurnitureLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class FurnitureTableBlockEntity extends BlockEntity {
    private volatile FurnitureLayout.Footprint cachedFootprint;
    private volatile long cachedRevision = -1L;

    public FurnitureTableBlockEntity(BlockPos pos, BlockState state) {
        super(BoardGamesMod.FURNITURE_TABLE_BE, pos, state);
    }

    public FurnitureLayout.Footprint cachedFootprint(Level level) {
        long revision = LevelBoardIndex.furnitureRevision(level);
        FurnitureLayout.Footprint cached = cachedFootprint;
        if (cached != null && cachedRevision == revision) return cached;
        FurnitureLayout.Footprint computed = FurnitureLayout.around(level, worldPosition);
        cachedFootprint = computed;
        cachedRevision = revision;
        return computed;
    }

    @Override
    public void setLevel(Level level) {
        Level previous = this.level;
        if (previous != null && previous != level) {
            LevelBoardIndex.removeFurniture(previous, this);
        }
        super.setLevel(level);
        cachedFootprint = null;
        cachedRevision = -1L;
        if (level != null && !isRemoved()) {
            LevelBoardIndex.addFurniture(level, this);
        }
    }

    @Override
    public void clearRemoved() {
        super.clearRemoved();
        cachedFootprint = null;
        cachedRevision = -1L;
        if (this.level != null) {
            LevelBoardIndex.addFurniture(this.level, this);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        cachedFootprint = null;
        cachedRevision = -1L;
        if (this.level != null) {
            LevelBoardIndex.removeFurniture(this.level, this);
        }
    }
}
