package cn.salasasa.boardgames.client;

import cn.salasasa.boardgames.block.BoardTableBlock;
import cn.salasasa.boardgames.engine.BoardGameType;
import cn.salasasa.boardgames.engine.BoardState;
import cn.salasasa.boardgames.engine.shogi.ShogiEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared client-side selection, hover, and square flush Komadai flat-layout mapping.
 */
public final class ClientBoardSelection {
    public static BlockPos selectedPos = null;
    public static int selectedX = -1;
    public static int selectedY = -1;

    /** Selected captured piece to drop (1..7), Komadai side (0=Sente, 1=Gote), and exact flat slot index. */
    public static int selectedDropPiece = 0;
    public static int selectedDropSide = -1;
    public static int selectedDropIndex = -1;

    public static BlockPos hoverPos = null;
    public static int hoverX = -1;
    public static int hoverY = -1;
    public static int hoverKomadaiSide = -1;
    public static int hoverKomadaiIndex = -1;

    /** Shogi inscription mode: false = single-char (一字彫), true = double-char (二字彫). */
    public static boolean doubleCharMode = false;
    public static boolean flatChessPieces = false;
    public static final float XIANGQI_RADIUS = 0.047f, XIANGQI_THICKNESS = 0.025f;
    public static final float CHESS_DISC_RADIUS = 0.042f, CHESS_DISC_THICKNESS = 0.022f;

    public static float roundPieceBase(BoardGameType type, boolean selected) {
        if (type == BoardGameType.XIANGQI) return selected ? 0.024f : 0.002f;
        return selected ? 0.013f : 0.002f;
    }

    @Nullable
    public static int[] pickRoundPiece(BoardState state, Vec3 eye, Vec3 ray, int selectedX, int selectedY) {
        boolean xiangqi = state.type == BoardGameType.XIANGQI;
        double radius = xiangqi ? XIANGQI_RADIUS : CHESS_DISC_RADIUS;
        double thickness = xiangqi ? XIANGQI_THICKNESS : CHESS_DISC_THICKNESS;
        double nearest = 16;
        int[] result = null;
        for (int y = 0; y < state.height; y++) {
            for (int x = 0; x < state.width; x++) {
                if (state.pieceAt(x, y) == 0) continue;
                double base = roundPieceBase(state.type, selectedX == x && selectedY == y);
                double cx = gridToBoardX(state.type, x), cz = gridToBoardZ(state.type, y);
                double dx = eye.x - cx, dz = eye.z - cz;
                double top = (base + thickness - eye.y) / ray.y;
                if (top > 0 && top < nearest
                        && square(dx + top * ray.x) + square(dz + top * ray.z) <= square(radius)) {
                    nearest = top;
                    result = new int[] {x, y};
                }
                double horizontal = square(ray.x) + square(ray.z);
                if (horizontal < 1e-9) continue;
                double along = dx * ray.x + dz * ray.z;
                double disc = square(along) - horizontal * (square(dx) + square(dz) - square(radius));
                if (disc < 0) continue;
                double side = (-along - Math.sqrt(disc)) / horizontal;
                double sideY = eye.y + side * ray.y;
                if (side > 0 && side < nearest && sideY >= base && sideY <= base + thickness) {
                    nearest = side;
                    result = new int[] {x, y};
                }
            }
        }
        return result;
    }

    private static double square(double value) { return value * value; }

    /** Go client-side Score Estimator (形势判断) overlay toggle. */
    public static boolean goEstimateMode = false;

    // Exact 0.36 x 0.36 square Komadai flush against the Shogiban edges (0.9375 and 0.0625)
    public static final float SENTE_KD_X0 = 0.9375f, SENTE_KD_X1 = 1.2975f;
    public static final float SENTE_KD_Z0 = 0.5775f, SENTE_KD_Z1 = 0.9375f;
    public static final float GOTE_KD_X0 = -0.2975f, GOTE_KD_X1 = 0.0625f;
    public static final float GOTE_KD_Z0 = 0.0625f, GOTE_KD_Z1 = 0.4225f;

    private ClientBoardSelection() {}

    public static void selectCell(BlockPos pos, int x, int y) {
        selectedPos = pos.immutable();
        selectedX = x;
        selectedY = y;
        selectedDropPiece = 0;
        selectedDropSide = -1;
        selectedDropIndex = -1;
    }

    public static void selectDrop(BlockPos pos, int side, int pieceKind, int flatIndex) {
        selectedPos = pos.immutable();
        selectedX = -1;
        selectedY = -1;
        selectedDropSide = side;
        selectedDropPiece = pieceKind;
        selectedDropIndex = flatIndex;
    }

    public static void setHover(BlockPos pos, int x, int y) {
        hoverPos = pos.immutable();
        hoverX = x;
        hoverY = y;
        hoverKomadaiSide = -1;
        hoverKomadaiIndex = -1;
    }

    public static void setHoverKomadai(BlockPos pos, int side, int flatIndex) {
        hoverPos = pos.immutable();
        hoverX = -1;
        hoverY = -1;
        hoverKomadaiSide = side;
        hoverKomadaiIndex = flatIndex;
    }

    public static void clearHover() {
        hoverPos = null;
        hoverX = -1;
        hoverY = -1;
        hoverKomadaiSide = -1;
        hoverKomadaiIndex = -1;
    }

    public static void clear() {
        selectedPos = null;
        selectedX = -1;
        selectedY = -1;
        selectedDropPiece = 0;
        selectedDropSide = -1;
        selectedDropIndex = -1;
        clearHover();
    }

    public static boolean isSelected(BlockPos pos, int x, int y) {
        return selectedPos != null && selectedPos.equals(pos) && selectedX == x && selectedY == y;
    }

    public static boolean isDropIndexSelected(BlockPos pos, int side, int flatIndex) {
        return selectedPos != null && selectedPos.equals(pos)
                && selectedDropSide == side && selectedDropIndex == flatIndex;
    }

    public static boolean isKomadaiIndexHovered(BlockPos pos, int side, int flatIndex) {
        return hoverPos != null && hoverPos.equals(pos)
                && hoverKomadaiSide == side && hoverKomadaiIndex == flatIndex;
    }

    // Exact Go/Gomoku grid line alignment matching 1024x1024 textures (lines at pixel centers 67.5..957.5 -> UV 68..958 / 1024)
    private static final double GO_GRID_MIN = -0.15 + 1.30 * (68.0 / 1024.0);
    private static final double GO_GRID_SPAN = 1.30 * (890.0 / 1024.0);

    // Exact Xiangqi grid alignment matching 1024x1024 xiangqi_board.png on [-0.075..1.075] (1.15x1.15) thin board:
    // X lines at 112..912 (span 800px), Y lines at 80..944 (span 864px)
    private static final double XQ_X_MIN = -0.075 + 1.15 * (112.5 / 1024.0);
    private static final double XQ_X_SPAN = 1.15 * (800.0 / 1024.0);
    private static final double XQ_Z_MIN = -0.075 + 1.15 * (80.5 / 1024.0);
    private static final double XQ_Z_SPAN = 1.15 * (864.0 / 1024.0);

    /**
     * Board playable margin in block-local coordinates:
     * - Shogi: [0.0625..0.9375] board with 0.088 texture margin -> 0.1395
     * - Go/Gomoku: larger 1.30x1.30 [-0.15..1.15] Goban aligned to exact texture grid lines
     * - Xiangqi: larger 1.20x1.20 [-0.10..1.10] rosewood board aligned to exact texture grid lines
     */
    public static double margin(BoardGameType type) {
        if (type == BoardGameType.SHOGI) return 0.1395;
        if (type.isGoOrGomoku()) return GO_GRID_MIN;
        if (type == BoardGameType.XIANGQI) return XQ_X_MIN;
        if (type == BoardGameType.CHESS) return BoardTableBlock.CHESS_BOARD_EDGE + 0.08 * BoardTableBlock.CHESS_BOARD_WIDTH;
        return 0.08;
    }

    public static double gridMinX(BoardGameType type) {
        if (type == BoardGameType.XIANGQI) return XQ_X_MIN;
        return margin(type);
    }

    public static double gridMinZ(BoardGameType type) {
        if (type == BoardGameType.XIANGQI) return XQ_Z_MIN;
        return margin(type);
    }

    public static double gridSpanX(BoardGameType type) {
        if (type == BoardGameType.XIANGQI) return XQ_X_SPAN;
        if (type.isGoOrGomoku()) return GO_GRID_SPAN;
        double m = margin(type);
        return 1.0 - 2.0 * m;
    }

    public static double gridSpanZ(BoardGameType type) {
        if (type == BoardGameType.XIANGQI) return XQ_Z_SPAN;
        return gridSpanX(type);
    }

    public static int[] uvToGrid(BoardGameType type, double u, double v) {
        double rx = (u - gridMinX(type)) / gridSpanX(type);
        double ry = (v - gridMinZ(type)) / gridSpanZ(type);
        if (rx < -0.05 || rx > 1.05 || ry < -0.05 || ry > 1.05) return null;

        int gx, gy;
        if (type.intersectionGrid) {
            gx = (int) Math.round(rx * (type.width - 1));
            gy = (int) Math.round(ry * (type.height - 1));
        } else {
            gx = (int) Math.floor(rx * type.width);
            gy = (int) Math.floor(ry * type.height);
        }
        if (gx < 0 || gy < 0 || gx >= type.width || gy >= type.height) return null;
        return new int[]{gx, gy};
    }

    /** Flattens a hand count array into individual captured pieces (no stacking!) ordered high-to-low. */
    public static List<Integer> flattenHand(int[] hand) {
        List<Integer> list = new ArrayList<>();
        if (hand == null) return list;
        for (int kind = ShogiEngine.ROOK; kind >= ShogiEngine.PAWN; kind--) {
            int cnt = kind < hand.length ? hand[kind] : 0;
            for (int i = 0; i < cnt; i++) {
                list.add(kind);
            }
        }
        return list;
    }

    public static int komadaiGridCols(int totalCount) {
        if (totalCount <= 16) return 4;
        if (totalCount <= 25) return 5;
        return 6;
    }

    /** Flat sequential position (x, z) on the 0.36 x 0.36 square Komadai (zero stacking). */
    public static float[] komadaiFlatSlotPos(boolean sente, int index, int totalCount) {
        int cols = komadaiGridCols(totalCount);
        float pad = 0.024f;
        float span = 0.36f - pad * 2f;
        float step = span / cols;
        int col = index % cols;
        int row = index / cols;
        if (sente) {
            float x = SENTE_KD_X0 + pad + step * (col + 0.5f);
            float z = SENTE_KD_Z0 + pad + step * (row + 0.5f);
            return new float[]{x, z};
        } else {
            float x = GOTE_KD_X1 - pad - step * (col + 0.5f);
            float z = GOTE_KD_Z1 - pad - step * (row + 0.5f);
            return new float[]{x, z};
        }
    }

    /** Hit-tests board-local (u, v) against individual flat pieces on both square Komadai. Returns {side, kind, index} or null. */
    @Nullable
    public static int[] uvToKomadaiPiece(double u, double v, int[] hand0, int[] hand1) {
        if (u >= SENTE_KD_X0 && u <= SENTE_KD_X1 && v >= SENTE_KD_Z0 && v <= SENTE_KD_Z1) {
            int[] hit = findNearestFlatPiece(true, u, v, hand0);
            if (hit != null) return new int[]{0, hit[0], hit[1]};
        }
        if (u >= GOTE_KD_X0 && u <= GOTE_KD_X1 && v >= GOTE_KD_Z0 && v <= GOTE_KD_Z1) {
            int[] hit = findNearestFlatPiece(false, u, v, hand1);
            if (hit != null) return new int[]{1, hit[0], hit[1]};
        }
        return null;
    }

    @Nullable
    private static int[] findNearestFlatPiece(boolean sente, double u, double v, int[] hand) {
        List<Integer> flat = flattenHand(hand);
        if (flat.isEmpty()) return null;
        int cols = komadaiGridCols(flat.size());
        double maxDist = (0.312 / cols) * 0.58;
        int bestIdx = -1;
        double bestDist = maxDist;
        for (int i = 0; i < flat.size(); i++) {
            float[] pos = komadaiFlatSlotPos(sente, i, flat.size());
            double d = Math.hypot(u - pos[0], v - pos[1]);
            if (d < bestDist) {
                bestDist = d;
                bestIdx = i;
            }
        }
        return bestIdx >= 0 ? new int[]{flat.get(bestIdx), bestIdx} : null;
    }

    public static double gridToBoardX(BoardGameType type, int gx) {
        double m = gridMinX(type);
        double span = gridSpanX(type);
        if (type.intersectionGrid) {
            return m + span * gx / (type.width - 1.0);
        }
        return m + span * (gx + 0.5) / type.width;
    }

    public static double gridToBoardZ(BoardGameType type, int gy) {
        double m = gridMinZ(type);
        double span = gridSpanZ(type);
        if (type.intersectionGrid) {
            return m + span * gy / (type.height - 1.0);
        }
        return m + span * (gy + 0.5) / type.height;
    }
}
