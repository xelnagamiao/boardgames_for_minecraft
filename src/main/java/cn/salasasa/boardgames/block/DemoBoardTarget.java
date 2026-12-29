package cn.salasasa.boardgames.block;

import cn.salasasa.boardgames.blockentity.DemoBoardBlockEntity;
import cn.salasasa.boardgames.blockentity.LevelBoardIndex;
import cn.salasasa.boardgames.engine.DemoBoardLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;

/** The demo board extends beyond its anchor block, so aim at its rendered plane. */
public record DemoBoardTarget(BlockPos pos, double x, double y, double distance) {
    private static final double PICK_PLANE = DemoBoardLayout.FACE_Z + 0.002;

    public static DemoBoardTarget pick(Player player, Vec3 direction) {
        if (player == null || !WorldSpaceRay.isFinite(direction)) return null;
        double dirLenSq = direction.lengthSqr();
        if (dirLenSq < 1.0e-12) return null;
        if (Math.abs(dirLenSq - 1.0) > 1.0e-6) direction = direction.normalize();

        Level level = player.level();
        Vec3 eye = WorldSpaceRay.eyePosition(player, 1.0f);
        //? if >=1.20.5 {
        double rawReach = player.blockInteractionRange();
        //?} else {
        /*double rawReach = player.isCreative() ? 5.0 : 4.5;
        *///?}
        double reach = WorldSpaceRay.sanitizeReach(rawReach);
        if (reach <= 0.0 || !LevelBoardIndex.hasDemoBoardNear(level, eye, reach + 3.0)) return null;
        var wall = level.clip(new ClipContext(eye, eye.add(direction.scale(reach)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        boolean blocked = wall.getType() != HitResult.Type.MISS;
        double visible = blocked ? WorldSpaceRay.clampedHitDistance(level, eye, wall.getLocation(), reach) : reach;
        var furniture = FurnitureLayout.pickOverhang(level, eye, eye.add(direction.scale(visible)));
        if (furniture != null) {
            wall = furniture;
            blocked = true;
            visible = WorldSpaceRay.clampedHitDistance(level, eye, furniture.getLocation(), visible);
        }
        var checked = new HashSet<BlockPos>();
        DemoBoardTarget nearest = null;
        for (double step = 0; step < visible + 0.5; step += 0.5) {
            var at = BlockPos.containing(eye.add(direction.scale(Math.min(visible, step))));
            for (BlockPos candidate : BlockPos.betweenClosed(at.offset(-2, -2, -2), at.offset(2, 0, 2))) {
                if (!level.isLoaded(candidate) || checked.contains(candidate)) continue;
                var pos = candidate.immutable();
                checked.add(pos);
                if (!(level.getBlockEntity(pos) instanceof DemoBoardBlockEntity board)) continue;
                var hit = intersect(board, eye, direction);
                double limit = blocked && !pos.equals(wall.getBlockPos()) ? visible + 0.001 : reach;
                if (hit != null && hit.distance <= limit && (nearest == null || hit.distance < nearest.distance)) nearest = hit;
            }
        }
        return nearest;
    }

    public static DemoBoardTarget intersect(DemoBoardBlockEntity board, Vec3 eye, Vec3 direction) {
        var pos = board.getBlockPos();
        var front = board.getBlockState().getValue(DemoBoardBlock.FACING);
        var normal = new Vec3(front.getStepX(), front.getStepY(), front.getStepZ());
        double slope = direction.dot(normal);
        if (slope >= -1.0e-6) return null;
        var origin = Vec3.atBottomCenterOf(pos);
        double distance = (PICK_PLANE - eye.subtract(origin).dot(normal)) / slope;
        if (distance < 0) return null;
        var relative = eye.add(direction.scale(distance)).subtract(origin);
        double x = relative.x * normal.z - relative.z * normal.x;
        double y = relative.y;
        if (Math.abs(x) > DemoBoardLayout.PANEL_HALF_W
                || y < DemoBoardLayout.PANEL_BOTTOM || y > DemoBoardLayout.PANEL_TOP) return null;
        return new DemoBoardTarget(pos, x, y, distance);
    }
}
