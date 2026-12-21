package cn.salasasa.boardgames.block;

import cn.salasasa.boardgames.entity.BoardSeatEntity;
import cn.salasasa.boardgames.blockentity.BoardGameBlockEntity;
import cn.salasasa.boardgames.blockentity.FurnitureTableBlockEntity;
//? if >=1.20.5 {
import com.mojang.serialization.MapCodec;
//?} else {
/*import net.minecraft.world.InteractionHand;
*///?}
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Dedicated wooden boardgame furniture table (桌游桌) that automatically spawns two clickable wooden chairs
 * on opposite sides. Any board (Shogi, Go/Gomoku, or thin Xiangqi) can be placed directly on top of it,
 * and sitting in either chair seamlessly seats the player into the board on top!
 */
public class BoardgameFurnitureTableBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

    public BoardgameFurnitureTableBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.SOUTH));
    }

    //? if >=1.20.5 && <26.3 {
    @Override
    protected MapCodec<BoardgameFurnitureTableBlock> codec() {
        return simpleCodec(BoardgameFurnitureTableBlock::new);
    }
    //?}

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public FurnitureTableBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FurnitureTableBlockEntity(pos, state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return FurnitureLayout.shape(FurnitureLayout.around(level, pos));
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level instanceof ServerLevel server && !oldState.is(this)) refreshAround(server, pos);
    }

    //? if >=1.21.5 {
    /*@Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        removeChairs(level, pos);
        refreshAround(level, pos);
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }
    *///?} else {
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel server) {
            removeChairs(level, pos);
            refreshAround(server, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
    //?}

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        var boardPos = pos.above();
        var boardState = level.getBlockState(boardPos);
        if (boardState.getBlock() instanceof BoardTableBlock) {
            var mounted = BoardTableBlock.fitSupport(boardState, state);
            if (!boardState.equals(mounted)) {
                if (mounted.getValue(BoardTableBlock.MOUNTED)
                        && level.getBlockEntity(boardPos) instanceof BoardGameBlockEntity table) {
                    table.removeLinkedSeats();
                }
                level.setBlockAndUpdate(boardPos, mounted);
            }
        }
        ensureChairs(level, pos, state);
    }

    //? if >=1.20.5 {
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) ensureChairs(level, pos, state);
        return InteractionResult.PASS;
    }
    //?} else {
    /*@Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide()) ensureChairs(level, pos, state);
        return InteractionResult.PASS;
    }
    *///?}

    public static void refreshAround(ServerLevel level, BlockPos pos) {
        for (BlockPos nearby : BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 0, 2))) {
            if (!level.isLoaded(nearby)) continue;
            if (level.getBlockState(nearby).getBlock() instanceof BoardgameFurnitureTableBlock table) {
                level.scheduleTick(nearby.immutable(), table, 1);
            }
        }
    }

    public static void ensureChairs(Level level, BlockPos pos, BlockState state) {
        List<BoardSeatEntity> chairs = level.getEntitiesOfClass(BoardSeatEntity.class, new AABB(pos).inflate(3.0),
                seat -> seat.isChair() && pos.equals(seat.getTablePos()));
        for (int side = 0; side < 2; side++) {
            Direction direction = FurnitureLayout.chairSide(state.getValue(FACING), side);
            boolean blocked = FurnitureLayout.chairBlocked(level, pos, direction);
            BoardSeatEntity kept = null;
            for (BoardSeatEntity chair : chairs) {
                if (chair.getSide() != side) continue;
                if (blocked || kept != null) {
                    chair.ejectPassengers();
                    chair.discard();
                }
                else kept = chair;
            }
            if (blocked) continue;
            Vec3 position = FurnitureLayout.chairPosition(pos, direction);
            float yaw = direction.getOpposite().toYRot();
            if (kept != null) {
                kept.alignChair(position, yaw);
            } else if (level.isLoaded(BlockPos.containing(position))) {
                level.addFreshEntity(BoardSeatEntity.createChair(level, pos, side, position, yaw));
            }
        }
    }

    public static void removeChairs(Level level, BlockPos pos) {
        AABB box = new AABB(pos).inflate(3.0);
        for (BoardSeatEntity seat : level.getEntitiesOfClass(BoardSeatEntity.class, box,
                s -> s.isChair() && pos.equals(s.getTablePos()))) {
            seat.discard();
        }
    }
}
