package cn.salasasa.boardgames.block;

import cn.salasasa.boardgames.blockentity.BoardGameBlockEntity;
import cn.salasasa.boardgames.engine.BoardGameType;
import cn.salasasa.boardgames.network.BoardGamePayloads;
//? if >=1.20.5 {
import com.mojang.serialization.MapCodec;
//?} else {
/*import net.minecraft.world.InteractionHand;
*///?}
import cn.salasasa.boardgames.platform.BoardGamesPlatform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 1x1 board game table / floor board block.
 * - Shogi (shogi_table): authentic Japanese floor-standing Ashitsuki Shogiban (脚付将棋盘) with two
 *   clickable Zabuton (蒲团) cushions on both sides. Players kneel-sit by right-clicking a Zabuton;
 *   right-clicking the board itself opens the 2D top-down view (playable if seated, spectate if standing).
 * - Xiangqi & Go/Gomoku: 1x1 tables that open the 2D top-down view by default.
 */
public class BoardTableBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty MOUNTED = BooleanProperty.create("mounted");
    public static final double TABLE_TOP_Y = 0.09375; // 1.5 / 16 block height (Thin portable Xiangqi board)
    public static final double CHESS_BOARD_WIDTH = 1.125;
    public static final double CHESS_BOARD_EDGE = (1.0 - CHESS_BOARD_WIDTH) / 2;
    public static final double SHOGI_TOP_Y = 0.40625; // 6.5 / 16 block height (Floor Shogiban)
    public static final double GO_TOP_Y = 0.50;       // 8 / 16 block height (Larger Floor Ashitsuki Goban)
    private static final double MOUNTED_BOARD_BASE_Y = 0.0;
    private static final double MOUNTED_SHOGI_TOP_Y = MOUNTED_BOARD_BASE_Y + 3.0 / 16.0;
    private static final double MOUNTED_GO_TOP_Y = MOUNTED_BOARD_BASE_Y + 3.25 / 16.0;
    private static final double MOUNTED_XIANGQI_TOP_Y = MOUNTED_BOARD_BASE_Y + 1.5 / 16.0;

    private static final VoxelShape TABLE_SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 1.5, 16.0);
    private static final VoxelShape CHESS_SHAPE = Shapes.box(CHESS_BOARD_EDGE, 0, CHESS_BOARD_EDGE,
            1 - CHESS_BOARD_EDGE, TABLE_TOP_Y, 1 - CHESS_BOARD_EDGE);

    private static final VoxelShape SHOGI_SHAPE = Shapes.or(
            Block.box(1.0, 2.0, 1.0, 15.0, 6.5, 15.0),
            Block.box(2.2, 0.0, 2.2, 4.2, 2.0, 4.2),
            Block.box(11.8, 0.0, 2.2, 13.8, 2.0, 4.2),
            Block.box(2.2, 0.0, 11.8, 4.2, 2.0, 13.8),
            Block.box(11.8, 0.0, 11.8, 13.8, 2.0, 13.8)
    );

    private static final VoxelShape GO_SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 8.0, 16.0);
    private static final VoxelShape MOUNTED_SHOGI_SHAPE = Shapes.box(
            1.0 / 16.0, MOUNTED_BOARD_BASE_Y, 1.0 / 16.0,
            15.0 / 16.0, MOUNTED_SHOGI_TOP_Y, 15.0 / 16.0);
    private static final VoxelShape MOUNTED_GO_SHAPE = Shapes.box(-0.15, MOUNTED_BOARD_BASE_Y, -0.15,
            1.15, MOUNTED_GO_TOP_Y, 1.15);
    private static final VoxelShape MOUNTED_XIANGQI_SHAPE = Shapes.box(
            -1.2 / 16.0, MOUNTED_BOARD_BASE_Y, -1.2 / 16.0,
            17.2 / 16.0, MOUNTED_XIANGQI_TOP_Y, 17.2 / 16.0);

    private final BoardGameType defaultGameType;

    public BoardTableBlock(BoardGameType defaultGameType, Properties properties) {
        super(properties);
        this.defaultGameType = defaultGameType;
        registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(MOUNTED, false));
    }

    public BoardGameType getDefaultGameType() {
        return defaultGameType;
    }

    public boolean hasChessOverhang() {
        return defaultGameType == BoardGameType.CHESS;
    }

    public boolean usesZabuton() {
        return defaultGameType == BoardGameType.SHOGI || defaultGameType.isGoOrGomoku();
    }

    public double getTableTopY() {
        if (defaultGameType == BoardGameType.SHOGI) return SHOGI_TOP_Y;
        if (defaultGameType.isGoOrGomoku()) return GO_TOP_Y;
        return TABLE_TOP_Y;
    }

    public double getTableTopY(BlockState state) {
        if (!state.getValue(MOUNTED)) return getTableTopY();
        if (defaultGameType == BoardGameType.SHOGI) return MOUNTED_SHOGI_TOP_Y;
        if (defaultGameType.isGoOrGomoku()) return MOUNTED_GO_TOP_Y;
        return MOUNTED_XIANGQI_TOP_Y;
    }

    //? if >=1.20.5 && <26.3 {
    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        throw new UnsupportedOperationException("Codec not used for direct registration");
    }
    //?}

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MOUNTED);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        var state = defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        return fitSupport(state, ctx.getLevel().getBlockState(ctx.getClickedPos().below()));
    }

    static BlockState fitSupport(BlockState board, BlockState support) {
        if (support.getBlock() instanceof BoardgameFurnitureTableBlock) {
            return board.setValue(MOUNTED, true).setValue(FACING, support.getValue(BoardgameFurnitureTableBlock.FACING));
        }
        return board.setValue(MOUNTED, false);
    }

    //? if >=1.21.2 {
    /*@Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level,
                                     net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos,
                                     Direction side, BlockPos neighborPos, BlockState neighbor,
                                     net.minecraft.util.RandomSource random) {
        return side == Direction.DOWN ? fitSupport(state, neighbor)
                : super.updateShape(state, level, ticks, pos, side, neighborPos, neighbor, random);
    }
    *///?} else {
    @Override
    public BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
                                  BlockPos pos, BlockPos neighborPos) {
        return side == Direction.DOWN ? fitSupport(state, neighbor) : super.updateShape(state, side, neighbor, level, pos, neighborPos);
    }
    //?}

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (defaultGameType == BoardGameType.SHOGI) return state.getValue(MOUNTED) ? MOUNTED_SHOGI_SHAPE : SHOGI_SHAPE;
        if (defaultGameType.isGoOrGomoku()) return state.getValue(MOUNTED) ? MOUNTED_GO_SHAPE : GO_SHAPE;
        if (hasChessOverhang()) return CHESS_SHAPE;
        if (state.getValue(MOUNTED)) return MOUNTED_XIANGQI_SHAPE;
        return TABLE_SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BoardGameBlockEntity(pos, state);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide()) {
            BlockState supportedState = fitSupport(state, level.getBlockState(pos.below()));
            if (!supportedState.equals(state)) {
                level.setBlockAndUpdate(pos, supportedState);
                state = supportedState;
            }
            if (!oldState.is(this) && !state.getValue(MOUNTED)) {
                // Seats occupy the two ends. The bowls, piece stands and overhanging boards
                // also extend into the cells on either side.
                for (Direction side : Direction.Plane.HORIZONTAL) clearBoardSpace(level, pos.relative(side));
            }
            if (state.getValue(MOUNTED) && level.getBlockEntity(pos) instanceof BoardGameBlockEntity be) {
                be.removeLinkedSeats();
            }
        }
        if (level instanceof net.minecraft.server.level.ServerLevel server && state.getValue(MOUNTED)) {
            BoardgameFurnitureTableBlock.refreshAround(server, pos.below());
        }
        if (!level.isClientSide() && usesZabuton() && !isOnFurnitureTable(level, pos)) {
            if (level.getBlockEntity(pos) instanceof BoardGameBlockEntity be) {
                be.ensureZabutons();
            }
        }
    }

    private static void clearBoardSpace(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)) return;
        BlockState cover = level.getBlockState(pos);
        if (cover.is(Blocks.SNOW) || cover.is(Blocks.TALL_GRASS)
                || cover.is(Blocks.FERN) || cover.is(Blocks.LARGE_FERN)
                //? if >=1.20.5 {
                || cover.is(Blocks.SHORT_GRASS)
                //?} else {
                /*|| cover.is(Blocks.GRASS)
                *///?}
        ) {
            level.removeBlock(pos, false);
        }
    }

    public static boolean isOnFurnitureTable(Level level, BlockPos pos) {
        return level.getBlockState(pos.below()).getBlock() instanceof BoardgameFurnitureTableBlock;
    }

    //? if >=1.21.5 {
    /*@Override
    protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, boolean movedByPiston) {
        if (isOnFurnitureTable(level, pos)) {
            BoardgameFurnitureTableBlock.refreshAround(level, pos.below());
        }
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }
    *///?} else {
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide()) {
            if (level instanceof net.minecraft.server.level.ServerLevel server && isOnFurnitureTable(level, pos)) {
                BoardgameFurnitureTableBlock.refreshAround(server, pos.below());
            }
            if (level.getBlockEntity(pos) instanceof BoardGameBlockEntity be) {
                be.removeLinkedSeats();
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
    //?}

    //? if >=1.20.5 {
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return handleUse(state, level, pos, player);
    }
    //?} else {
    /*@Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return handleUse(state, level, pos, player);
    }
    *///?}

    private InteractionResult handleUse(BlockState state, Level level, BlockPos pos, Player player) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;
        if (!(level.getBlockEntity(pos) instanceof BoardGameBlockEntity be)) return InteractionResult.PASS;

        if (!player.isShiftKeyDown() && be.findSeatOf(player.getUUID()) < 0) {
            Direction facing = state.getValue(FACING);
            Vec3 rel = WorldSpaceRay.toWorld(level, player.position()).subtract(WorldSpaceRay.centerInWorld(level, pos));
            double dot = rel.x * facing.getStepX() + rel.z * facing.getStepZ();
            int preferredSide = dot >= 0 ? 0 : 1;
            boolean seated = be.trySitPlayer(serverPlayer, preferredSide);
            // A mounted board opens through the chair's interaction.
            if (seated && isOnFurnitureTable(level, pos)) return InteractionResult.CONSUME;
        }

        BoardGamesPlatform.get().sendToPlayer(serverPlayer, new BoardGamePayloads.OpenBoardScreenPayload(pos));
        return InteractionResult.CONSUME;
    }

    /**
     * Converts a world-space hit point on the board top plane to normalized board coordinates (u, v) in [0..1],
     * where (0,0) is top-left from side 0's perspective and (1,1) is bottom-right.
     */
    public static double[] worldHitToBoardUV(BlockPos pos, Direction facing, Vec3 hitPos) {
        double lx = hitPos.x - pos.getX() - 0.5;
        double lz = hitPos.z - pos.getZ() - 0.5;
        double fx = -facing.getStepX();
        double fz = -facing.getStepZ();
        double rx = -fz;
        double rz = fx;
        double right = lx * rx + lz * rz;
        double forward = lx * fx + lz * fz;
        double u = right + 0.5;
        double v = 0.5 - forward;
        return new double[]{u, v};
    }
}
