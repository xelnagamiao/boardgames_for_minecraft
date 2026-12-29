package cn.salasasa.boardgames.blockentity;

import cn.salasasa.boardgames.block.WorldSpaceRay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Weak-referenced, thread-safe per-level index used to avoid redundant block scans
 * and to invalidate cached furniture table footprints without changing behavior.
 */
public final class LevelBoardIndex {
    private static final WeakHashMap<Level, Entry> LEVELS = new WeakHashMap<>();

    private LevelBoardIndex() {}

    private static final class Entry {
        final AtomicLong furnitureRevision = new AtomicLong();
        final WeakHashMap<FurnitureTableBlockEntity, Boolean> furnitureTables = new WeakHashMap<>();
        final WeakHashMap<BlockEntity, Boolean> overhangTargets = new WeakHashMap<>();
        final WeakHashMap<DemoBoardBlockEntity, Boolean> demoBoards = new WeakHashMap<>();
    }

    private static Entry entry(Level level, boolean create) {
        synchronized (LEVELS) {
            Entry e = LEVELS.get(level);
            if (e == null && create) {
                e = new Entry();
                LEVELS.put(level, e);
            }
            return e;
        }
    }

    public static void addFurniture(Level level, FurnitureTableBlockEntity table) {
        Entry e = entry(level, true);
        synchronized (e) {
            if (e.furnitureTables.put(table, Boolean.TRUE) == null) {
                e.overhangTargets.put(table, Boolean.TRUE);
                e.furnitureRevision.incrementAndGet();
            }
        }
    }

    public static void removeFurniture(Level level, FurnitureTableBlockEntity table) {
        Entry e = entry(level, false);
        if (e == null) return;
        synchronized (e) {
            if (e.furnitureTables.remove(table) != null) {
                e.overhangTargets.remove(table);
                e.furnitureRevision.incrementAndGet();
            }
        }
    }

    public static long furnitureRevision(Level level) {
        Entry e = entry(level, false);
        return e == null ? 0L : e.furnitureRevision.get();
    }

    public static void addOverhangTarget(Level level, BlockEntity target) {
        Entry e = entry(level, true);
        synchronized (e) {
            e.overhangTargets.put(target, Boolean.TRUE);
        }
    }

    public static void removeOverhangTarget(Level level, BlockEntity target) {
        Entry e = entry(level, false);
        if (e == null) return;
        synchronized (e) {
            e.overhangTargets.remove(target);
        }
    }

    public static boolean hasOverhangTargets(Level level) {
        Entry e = entry(level, false);
        if (e == null) return false;
        synchronized (e) {
            if (e.overhangTargets.isEmpty()) return false;
            var it = e.overhangTargets.keySet().iterator();
            while (it.hasNext()) {
                BlockEntity be = it.next();
                if (be == null || be.isRemoved() || be.getLevel() != level) {
                    it.remove();
                    continue;
                }
                return true;
            }
            return false;
        }
    }

    public static void addDemoBoard(Level level, DemoBoardBlockEntity board) {
        Entry e = entry(level, true);
        synchronized (e) {
            e.demoBoards.put(board, Boolean.TRUE);
        }
    }

    public static void removeDemoBoard(Level level, DemoBoardBlockEntity board) {
        Entry e = entry(level, false);
        if (e == null) return;
        synchronized (e) {
            e.demoBoards.remove(board);
        }
    }

    public static boolean hasDemoBoardNear(Level level, Vec3 eye, double maxDistance) {
        Entry e = entry(level, false);
        if (e == null) return false;
        double maxDistSq = maxDistance * maxDistance;
        synchronized (e) {
            if (e.demoBoards.isEmpty()) return false;
            var it = e.demoBoards.keySet().iterator();
            while (it.hasNext()) {
                DemoBoardBlockEntity board = it.next();
                if (board == null || board.isRemoved() || board.getLevel() != level) {
                    it.remove();
                    continue;
                }
                if (board.getBlockPos().distToCenterSqr(eye.x, eye.y, eye.z) <= maxDistSq
                        || (WorldSpaceRay.hasSubLevelSupport()
                        && WorldSpaceRay.distanceSqrInWorld(level, Vec3.atCenterOf(board.getBlockPos()), eye) <= maxDistSq)) {
                    return true;
                }
            }
            return false;
        }
    }
}
