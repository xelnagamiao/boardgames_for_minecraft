package cn.salasasa.boardgames.engine;

/** Board and piece-rack coordinates in the front-facing plane of the floor-standing demo board. */
public final class DemoBoardLayout {
    public static final float BOTTOM = 0.40f, TOP = 2.40f, FACE_Z = 0.084f;
    public static final float PANEL_HALF_W = 1.31f, PANEL_BOTTOM = 0.14f, PANEL_TOP = 2.66f;
    public static final float PANEL_BACK = -0.055f, PANEL_FRONT = 0.074f;
    public static final float POST_X = 0.82f, POST_HALF_WIDTH = 0.075f;
    public static final float POST_BACK = -0.22f, POST_FRONT = -0.050f, POST_TOP = 1.94f;
    public static final float FOOT_BACK = -0.78f, FOOT_TOP = 0.115f;
    public static final float BRACE_BOTTOM_Y = 0.105f, BRACE_BOTTOM_Z = -0.68f;
    public static final float BRACE_TOP_Y = 1.98f, BRACE_TOP_Z = -0.14f, BRACE_HALF_DEPTH = 0.052f;
    private static final float RACK_X = 1.15f;
    private static final int[] GO = {1, 1, 1};
    private static final int[] XIANGQI = {1, 2, 3, 4, 5, 6, 7};
    private static final int[] CHESS = {6, 5, 4, 3, 2, 1};
    private static final int[] SHOGI = {8, 7, 6, 5, 4, 3, 2, 1, 15, 14, 12, 11, 10, 9};

    private DemoBoardLayout() {}

    public record Cell(int column, int row) {}

    public record RackPiece(int code, float x, float y) {}

    public static int[] rack(BoardGameType type) {
        return rackCodes(type).clone();
    }

    public static boolean validPiece(BoardGameType type, int code) {
        for (int piece : rackCodes(type)) if (code == piece || code == -piece) return true;
        return false;
    }

    private static int[] rackCodes(BoardGameType type) {
        return switch (type) {
            case SHOGI -> SHOGI;
            case XIANGQI -> XIANGQI;
            case CHESS -> CHESS;
            case GO_19, GO_13, GO_9, GOMOKU, GOMOKU_LEGACY -> GO;
        };
    }

    public static float rackY(BoardGameType type, int row) {
        int count = rackCodes(type).length;
        float step = Math.min(0.24f, 1.98f / (count - 1));
        return 1.42f + ((count - 1) * 0.5f - row) * step;
    }

    public static float rackX(boolean rightSide) {
        return rightSide ? RACK_X : -RACK_X;
    }

    public static float rackRadius(BoardGameType type) {
        return type == BoardGameType.SHOGI ? 0.056f : 0.085f;
    }

    public static int rackPiece(BoardGameType type, double x, double y) {
        var pick = rackPieceAt(type, x, y);
        return pick == null ? 0 : pick.code();
    }

    public static RackPiece rackPieceAt(BoardGameType type, double x, double y) {
        if (Math.abs(x) < 1) return null;
        boolean right = x > 0;
        int[] pieces = rackCodes(type);
        float radius = rackRadius(type) + 0.007f;
        double nearestDistance = radius * radius;
        RackPiece nearest = null;
        float px = rackX(right);
        for (int index = 0; index < pieces.length; index++) {
            float py = rackY(type, index);
            double dx = x - px;
            double dy = y - py;
            double distance = dx * dx + dy * dy;
            if (distance <= nearestDistance) {
                nearestDistance = distance;
                nearest = new RackPiece(right ? -pieces[index] : pieces[index], px, py);
            }
        }
        return nearest;
    }

    public static float x(BoardGameType type, int column) {
        return -1f + 2f * uv(type, column, type.width, false);
    }

    public static float y(BoardGameType type, int row) {
        return TOP - 2f * uv(type, row, type.height, true);
    }

    public static Cell cellAt(BoardGameType type, double x, double y) {
        if (Math.abs(x) > 1f || y < BOTTOM || y > TOP) return null;
        double stepX = x(type, 1) - x(type, 0);
        double stepY = y(type, 0) - y(type, 1);
        int column = (int) Math.round((x - x(type, 0)) / stepX);
        int row = (int) Math.round((y(type, 0) - y) / stepY);
        return column >= 0 && column < type.width && row >= 0 && row < type.height ? new Cell(column, row) : null;
    }

    public static float radius(BoardGameType type) {
        return switch (type) {
            case GO_19, GOMOKU_LEGACY -> 0.043f;
            case GOMOKU -> 0.053f;
            case GO_13 -> 0.064f;
            case GO_9 -> 0.09f;
            case XIANGQI, SHOGI -> 0.077f;
            case CHESS -> 0.078f;
        };
    }

    public static float placementOutlineHalf(BoardGameType type) {
        if (type.isGoOrGomoku()) return radius(type) * 1.20f;
        float stepX = Math.abs(x(type, 1) - x(type, 0));
        float stepY = Math.abs(y(type, 1) - y(type, 0));
        return Math.min(stepX, stepY) * (type == BoardGameType.SHOGI ? 0.49f : 0.46f);
    }

    private static float uv(BoardGameType type, int index, int size, boolean vertical) {
        if (type == BoardGameType.SHOGI) return 0.088f + 0.824f * (index + 0.5f) / size;
        if (type == BoardGameType.CHESS) return 0.08f + 0.84f * (index + 0.5f) / size;
        if (type == BoardGameType.XIANGQI) {
            return ((vertical ? 80.5f : 112.5f) + (vertical ? 864f : 800f) * index / (size - 1)) / 1024f;
        }
        return (68f + 890f * index / (size - 1)) / 1024f;
    }
}
