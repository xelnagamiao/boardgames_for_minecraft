package cn.salasasa.boardgames.block;

import cn.salasasa.boardgames.blockentity.LevelBoardIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import java.util.HashSet;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** A two-block tabletop divided at the midpoint wherever adjacent tables overlap. */
public final class FurnitureLayout {
    public static final double SURFACE_BASE = 13.5 / 16;
    public static final double MAX_OVERHANG_PICK_DISTANCE = 16.0;
    public static final double CHAIR_WIDTH = 0.92, CHAIR_HEIGHT = 1.30, CHAIR_SEAT_TOP = 0.58;
    private static final double TABLE_HALF_WIDTH = 1.0;
    private static final double CHAIR_CLEARANCE = 0.10;
    public static final double CHAIR_DISTANCE = TABLE_HALF_WIDTH + CHAIR_WIDTH / 2 + CHAIR_CLEARANCE;
    private static final double LEG_MIN = -0.405, LEG_MAX = 1.405, LEG_WIDTH = 0.15;
    private static final Map<Footprint, VoxelShape> SHAPES = new ConcurrentHashMap<>();

    private FurnitureLayout() {}

    public record Footprint(int cells, int corners) {
        public boolean owns(int x, int z) { return (cells & 1 << (z * 4 + x)) != 0; }
        public boolean hasLeg(int x, int z) { return (corners & 1 << (z * 2 + x)) != 0; }
    }

    public static Footprint around(BlockGetter level, BlockPos pos) {
        var cursor = new BlockPos.MutableBlockPos();
        int px = pos.getX(), py = pos.getY(), pz = pos.getZ();
        int nearby = 0;
        for (int z = -1; z <= 1; z++) {
            for (int x = -1; x <= 1; x++) {
                if (isTable(level, cursor.set(px + x, py, pz + z))) nearby |= 1 << ((z + 1) * 3 + x + 1);
            }
        }
        return footprint(nearby,
                connected(level, pos, Direction.NORTH, cursor),
                connected(level, pos, Direction.EAST, cursor),
                connected(level, pos, Direction.SOUTH, cursor),
                connected(level, pos, Direction.WEST, cursor));
    }

    static Footprint footprint(int nearby, boolean north, boolean east, boolean south, boolean west) {
        int cells = 0;
        for (int z = 0; z < 4; z++) {
            for (int x = 0; x < 4; x++) {
                if (ownsCell(nearby, x, z)) cells |= 1 << (z * 4 + x);
            }
        }
        int corners = (!north && !west ? 1 : 0) | (!north && !east ? 2 : 0)
                | (!south && !west ? 4 : 0) | (!south && !east ? 8 : 0);
        int visibleCorners = ((cells & 1) != 0 ? 1 : 0) | ((cells & 8) != 0 ? 2 : 0)
                | ((cells & 4096) != 0 ? 4 : 0) | ((cells & 32768) != 0 ? 8 : 0);
        return new Footprint(cells, corners & visibleCorners);
    }

    private static boolean ownsCell(int nearby, int x, int z) {
        int cx = 2 * x - 3, cz = 2 * z - 3;
        int ownDistance = cx * cx + cz * cz;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                int index = (dz + 1) * 3 + dx + 1;
                if (index == 4 || (nearby & 1 << index) == 0) continue;
                int ax = cx - 4 * dx, az = cz - 4 * dz;
                if (Math.abs(ax) >= 4 || Math.abs(az) >= 4) continue;
                int distance = ax * ax + az * az;
                if (distance < ownDistance || distance == ownDistance && index < 4) return false;
            }
        }
        return true;
    }

    public static double edge(int tile) { return tile * 0.5 - 0.5; }
    public static double legStart(int side) { return side == 0 ? LEG_MIN : LEG_MAX - LEG_WIDTH; }
    public static double legEnd(int side) { return legStart(side) + LEG_WIDTH; }

    static VoxelShape shape(Footprint footprint) {
        return SHAPES.computeIfAbsent(footprint, FurnitureLayout::buildShape);
    }

    private static VoxelShape buildShape(Footprint footprint) {
        VoxelShape shape = Shapes.empty();
        for (int z = 0; z < 4; z++) {
            for (int x = 0; x < 4; x++) {
                if (footprint.owns(x, z)) shape = Shapes.or(shape,
                        Shapes.box(edge(x), SURFACE_BASE, edge(z), edge(x + 1), 1, edge(z + 1)));
            }
        }
        for (int z = 0; z < 2; z++) {
            for (int x = 0; x < 2; x++) {
                if (footprint.hasLeg(x, z)) shape = Shapes.or(shape,
                        Shapes.box(legStart(x), 0, legStart(z), legEnd(x), SURFACE_BASE, legEnd(z)));
            }
        }
        return shape.optimize();
    }

    /** Vanilla ray traversal may visit the overhang's empty cell without checking its anchor. */
    public static BlockHitResult pickOverhang(Level level, Vec3 start, Vec3 end) {
        if (level == null || !WorldSpaceRay.isFinite(start) || !WorldSpaceRay.isFinite(end)
                || !LevelBoardIndex.hasOverhangTargets(level)) return null;
        Vec3 clampedEnd = WorldSpaceRay.clampRayEnd(start, end, MAX_OVERHANG_PICK_DISTANCE);
        if (start.distanceToSqr(clampedEnd) <= 1.0e-12) return null;
        var checked = new HashSet<BlockPos>();
        BlockHitResult[] nearest = {null};
        BlockGetter.traverseBlocks(start, clampedEnd, level, (world, cell) -> {
            for (BlockPos candidate : BlockPos.betweenClosed(cell.offset(-1, 0, -1), cell.offset(1, 0, 1))) {
                if (!world.isLoaded(candidate) || checked.contains(candidate)) continue;
                BlockPos anchor = candidate.immutable();
                checked.add(anchor);
                var state = world.getBlockState(anchor);
                VoxelShape outline;
                if (state.getBlock() instanceof BoardgameFurnitureTableBlock) {
                    outline = shape(around(world, anchor));
                } else if (state.getBlock() instanceof BoardTableBlock board && board.hasChessOverhang()) {
                    outline = state.getShape(world, anchor);
                } else continue;
                var hit = outline.clip(start, clampedEnd, anchor);
                if (hit != null && (nearest[0] == null || start.distanceToSqr(hit.getLocation())
                        < start.distanceToSqr(nearest[0].getLocation()))) nearest[0] = hit;
            }
            return null;
        }, ignored -> null);
        return nearest[0];
    }

    public static boolean connected(BlockGetter level, BlockPos pos, Direction side) {
        return connected(level, pos, side, new BlockPos.MutableBlockPos());
    }

    private static boolean connected(BlockGetter level, BlockPos pos, Direction side, BlockPos.MutableBlockPos cursor) {
        int px = pos.getX(), py = pos.getY(), pz = pos.getZ();
        int sx = side.getStepX(), sz = side.getStepZ();
        return isTable(level, cursor.set(px + sx, py, pz + sz))
                || isTable(level, cursor.set(px + sx * 2, py, pz + sz * 2));
    }

    public static boolean isTable(BlockGetter level, BlockPos pos) {
        if (level instanceof LevelReader reader && !reader.hasChunkAt(pos)) return false;
        return level.getBlockState(pos).getBlock() instanceof BoardgameFurnitureTableBlock;
    }

    public static Direction chairSide(Direction front, int side) {
        return side == 0 ? front : front.getOpposite();
    }

    public static boolean chairBlocked(BlockGetter level, BlockPos pos, Direction side) {
        var cursor = new BlockPos.MutableBlockPos();
        if (connected(level, pos, side, cursor)) return true;
        int px = pos.getX(), py = pos.getY(), pz = pos.getZ();
        int sx = side.getStepX(), sz = side.getStepZ();
        var cw = side.getClockWise();
        var ccw = side.getCounterClockWise();
        int cwx = cw.getStepX(), cwz = cw.getStepZ();
        int ccwx = ccw.getStepX(), ccwz = ccw.getStepZ();
        for (int distance = 1; distance <= 2; distance++) {
            int nx = px + sx * distance;
            int nz = pz + sz * distance;
            if (isTable(level, cursor.set(nx + cwx, py, nz + cwz))
                    || isTable(level, cursor.set(nx + ccwx, py, nz + ccwz))) return true;
        }
        return false;
    }

    public static Vec3 chairPosition(BlockPos pos, Direction side) {
        return Vec3.atBottomCenterOf(pos).add(side.getStepX() * CHAIR_DISTANCE, 0, side.getStepZ() * CHAIR_DISTANCE);
    }
}
