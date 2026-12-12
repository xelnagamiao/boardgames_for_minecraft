package cn.salasasa.boardgames.engine;

public enum BoardGameType {
    SHOGI("shogi", 9, 9, false),
    XIANGQI("xiangqi", 9, 10, true),
    GO_19("go_19", 19, 19, true),
    GO_13("go_13", 13, 13, true),
    GO_9("go_9", 9, 9, true),
    GOMOKU("gomoku", 15, 15, true),
    GOMOKU_LEGACY("gomoku_19_legacy", 19, 19, true),
    CHESS("chess", 8, 8, false);

    public static final int BOARD_CAMERA_FOV = 46;

    public double cameraBack() {
        return switch (this) {
            case CHESS -> 0.98;
            case XIANGQI -> 0.65;
            case SHOGI -> 0.60;
            default -> 0.70;
        };
    }

    public double cameraHeight() {
        return switch (this) {
            case CHESS -> 1.35;
            case XIANGQI -> 1.54;
            case SHOGI -> 1.30;
            default -> 1.68;
        };
    }

    public final String id;
    public final int width;
    public final int height;
    /** True for intersections (Xiangqi/Go/Gomoku), false for cells (Shogi/Chess). */
    public final boolean intersectionGrid;

    BoardGameType(String id, int width, int height, boolean intersectionGrid) {
        this.id = id;
        this.width = width;
        this.height = height;
        this.intersectionGrid = intersectionGrid;
    }

    public boolean isGoFamily() {
        return this == GO_19 || this == GO_13 || this == GO_9;
    }

    public boolean isGoOrGomoku() {
        return isGoFamily() || isGomoku();
    }

    public boolean isGomoku() { return this == GOMOKU || this == GOMOKU_LEGACY; }

    public static BoardGameType byId(String id) {
        if (id == null) return GO_19;
        for (BoardGameType t : values()) {
            if (t.id.equals(id)) return t;
        }
        return GO_19;
    }
}
