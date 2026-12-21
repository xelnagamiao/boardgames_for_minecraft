package cn.salasasa.boardgames.block;

import cn.salasasa.boardgames.blockentity.DemoBoardBlockEntity;
//? if >=1.20.5 {
import com.mojang.serialization.MapCodec;
//?} else {
/*import net.minecraft.world.InteractionHand;
*///?}
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

import static cn.salasasa.boardgames.engine.DemoBoardLayout.*;

/**
 * Large floor-standing universal commentary / demonstration easel board (演示挂盘, ~2 players wide)
 * with a rear wooden A-frame stand. Supports Shogi, Go (19/13/9), and Chinese Xiangqi while
 * independently preserving every game's board layout when switching modes!
 */
public class DemoBoardBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape shape = orientedBox(facing, -PANEL_HALF_W, PANEL_BOTTOM, PANEL_BACK,
                    PANEL_HALF_W, PANEL_TOP, FACE_Z);
            for (float x : new float[] {-POST_X, POST_X}) {
                double left = x - POST_HALF_WIDTH, right = x + POST_HALF_WIDTH;
                shape = Shapes.or(shape,
                        orientedBox(facing, left, 0, POST_BACK, right, POST_TOP, POST_FRONT),
                        orientedBox(facing, left, 0, FOOT_BACK, right, FOOT_TOP, POST_BACK));
                for (int i = 0; i < 10; i++) {
                    double from = i / 10.0, to = (i + 1) / 10.0;
                    shape = Shapes.or(shape, orientedBox(facing,
                            left, BRACE_BOTTOM_Y + from * (BRACE_TOP_Y - BRACE_BOTTOM_Y),
                            BRACE_BOTTOM_Z + from * (BRACE_TOP_Z - BRACE_BOTTOM_Z) - BRACE_HALF_DEPTH,
                            right, BRACE_BOTTOM_Y + to * (BRACE_TOP_Y - BRACE_BOTTOM_Y),
                            BRACE_BOTTOM_Z + to * (BRACE_TOP_Z - BRACE_BOTTOM_Z) + BRACE_HALF_DEPTH));
                }
            }
            SHAPES.put(facing, shape.optimize());
        }
    }

    public DemoBoardBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.SOUTH));
    }

    //? if >=1.20.5 && <26.3 {
    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        throw new UnsupportedOperationException("Codec not used for direct registration");
    }
    //?}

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
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES.get(state.getValue(FACING));
    }

    private static VoxelShape orientedBox(Direction facing, double x0, double y0, double z0,
                                          double x1, double y1, double z1) {
        return switch (facing) {
            case SOUTH -> Shapes.box(0.5 + x0, y0, 0.5 + z0, 0.5 + x1, y1, 0.5 + z1);
            case WEST -> Shapes.box(0.5 - z1, y0, 0.5 + x0, 0.5 - z0, y1, 0.5 + x1);
            case NORTH -> Shapes.box(0.5 - x1, y0, 0.5 - z1, 0.5 - x0, y1, 0.5 - z0);
            case EAST -> Shapes.box(0.5 + z0, y0, 0.5 - x1, 0.5 + z1, y1, 0.5 - x0);
            default -> throw new IllegalArgumentException("Expected a horizontal demo board");
        };
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DemoBoardBlockEntity(pos, state);
    }

    //? if >=1.20.5 {
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return handleUse(level, pos, player);
    }
    //?} else {
    /*@Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return handleUse(level, pos, player);
    }
    *///?}

    private InteractionResult handleUse(Level level, BlockPos pos, Player player) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer)) return InteractionResult.PASS;
        if (!(level.getBlockEntity(pos) instanceof DemoBoardBlockEntity be)) return InteractionResult.PASS;
        be.cyclePrimaryType();
        return InteractionResult.CONSUME;
    }
}
