package cn.salasasa.boardgames.engine;

import java.util.Arrays;

/**
 * Immutable-style snapshot of a board game table for rendering, UI, and network sync.
 * Piece convention:
 * - 0: empty
 * - > 0: side 0 (Shogi Sente / Xiangqi Red / Go & Gomoku Black)
 * - < 0: side 1 (Shogi Gote / Xiangqi Black / Go & Gomoku White)
 */
public final class BoardState {
    public final BoardGameType type;
    public final int width;
    public final int height;
    public final int[][] cells;
    /** Shogi captured pieces in hand indexed by unpromoted piece type (1..7). */
    public final int[] hand0;
    public final int[] hand1;
    /** Go captured stone counts by each side. */
    public final int captured0;
    public final int captured1;
    /** 0 = side 0 to move, 1 = side 1 to move. */
    public final int turn;
    /** -1 = ongoing, 0 = side 0 won, 1 = side 1 won, 2 = draw. */
    public final int winner;
    public final boolean inCheck;
    public final int lastFromX;
    public final int lastFromY;
    public final int lastToX;
    public final int lastToY;
    public final int moveCount;
    public final String statusText;

    public BoardState(
            BoardGameType type,
            int[][] cells,
            int[] hand0,
            int[] hand1,
            int captured0,
            int captured1,
            int turn,
            int winner,
            boolean inCheck,
            int lastFromX,
            int lastFromY,
            int lastToX,
            int lastToY,
            int moveCount,
            String statusText
    ) {
        this.type = type;
        this.width = type.width;
        this.height = type.height;
        this.cells = new int[height][width];
        for (int y = 0; y < height; y++) {
            System.arraycopy(cells[y], 0, this.cells[y], 0, width);
        }
        this.hand0 = hand0 != null ? Arrays.copyOf(hand0, hand0.length) : new int[0];
        this.hand1 = hand1 != null ? Arrays.copyOf(hand1, hand1.length) : new int[0];
        this.captured0 = captured0;
        this.captured1 = captured1;
        this.turn = turn;
        this.winner = winner;
        this.inCheck = inCheck;
        this.lastFromX = lastFromX;
        this.lastFromY = lastFromY;
        this.lastToX = lastToX;
        this.lastToY = lastToY;
        this.moveCount = moveCount;
        this.statusText = statusText == null ? "" : statusText;
    }

    public int pieceAt(int x, int y) {
        if (x < 0 || y < 0 || x >= width || y >= height) return 0;
        return cells[y][x];
    }

    public static int ownerOf(int piece) {
        if (piece > 0) return 0;
        if (piece < 0) return 1;
        return -1;
    }
}
