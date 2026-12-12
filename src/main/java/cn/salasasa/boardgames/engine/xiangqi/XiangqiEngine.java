package cn.salasasa.boardgames.engine.xiangqi;

import cn.salasasa.boardgames.engine.BoardGameEngine;
import cn.salasasa.boardgames.engine.BoardGameType;
import cn.salasasa.boardgames.engine.BoardMove;
import cn.salasasa.boardgames.engine.BoardState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/**
 * Full Chinese Chess (Xiangqi, 9x10) rule engine.
 * Coordinates: x in [0..8] (left to right from Red's perspective), y in [0..9] (0 = Black back rank, 9 = Red back rank).
 * Side 0 = Red (>0, moves UP toward y=0), Side 1 = Black (<0, moves DOWN toward y=9).
 */
public final class XiangqiEngine implements BoardGameEngine {
    public static final int GENERAL = 1;  // 帅 / 将
    public static final int ADVISOR = 2;  // 仕 / 士
    public static final int ELEPHANT = 3; // 相 / 象
    public static final int HORSE = 4;    // 马
    public static final int CHARIOT = 5;  // 车
    public static final int CANNON = 6;   // 炮
    public static final int SOLDIER = 7;  // 兵 / 卒

    public static final int W = 9;
    public static final int H = 10;

    private int[][] board = new int[H][W];
    private int turn = 0;
    private int winner = -1;
    private boolean inCheck = false;
    private int lastFromX = -1, lastFromY = -1, lastToX = -1, lastToY = -1;
    private int moveCount = 0;
    private String statusText = "";
    private final List<String> kifu = new ArrayList<>();
    private final Deque<UndoRecord> history = new ArrayDeque<>();

    private static final String[] RED_FILES = {"九", "八", "七", "六", "五", "四", "三", "二", "一"};
    private static final String[] RED_STEPS = {"", "一", "二", "三", "四", "五", "六", "七", "八", "九"};

    private record UndoRecord(
            int[][] board, int turn, int winner, boolean inCheck,
            int lastFromX, int lastFromY, int lastToX, int lastToY,
            int moveCount, String statusText, int kifuSize
    ) {}

    public List<String> getKifu() {
        return Collections.unmodifiableList(kifu);
    }

    @Override
    public List<String> moveHistory() {
        return getKifu();
    }

    public XiangqiEngine() {
        reset();
    }

    public static String pieceLabel(int piece) {
        if (piece == 0) return "";
        boolean red = piece > 0;
        return switch (Math.abs(piece)) {
            case GENERAL -> red ? "帅" : "将";
            case ADVISOR -> red ? "仕" : "士";
            case ELEPHANT -> red ? "相" : "象";
            case HORSE -> "马";
            case CHARIOT -> "车";
            case CANNON -> "炮";
            case SOLDIER -> red ? "兵" : "卒";
            default -> "";
        };
    }

    @Override
    public BoardGameType type() {
        return BoardGameType.XIANGQI;
    }

    @Override
    public BoardState snapshot() {
        return new BoardState(
                BoardGameType.XIANGQI, board, null, null, 0, 0,
                turn, winner, inCheck, lastFromX, lastFromY, lastToX, lastToY, moveCount, statusText
        );
    }

    @Override
    public List<BoardMove> legalMovesFrom(int x, int y) {
        if (winner >= 0 || !inBounds(x, y)) return Collections.emptyList();
        int p = board[y][x];
        if (p == 0 || ownerOf(p) != turn) return Collections.emptyList();
        List<BoardMove> pseudo = pseudoMoves(board, x, y);
        List<BoardMove> legal = new ArrayList<>();
        for (BoardMove m : pseudo) {
            if (!leavesOwnKingExposed(board, m, turn)) {
                legal.add(m);
            }
        }
        return legal;
    }

    @Override
    public List<BoardMove> legalDrops(int pieceType) {
        return Collections.emptyList();
    }

    @Override
    public boolean applyMove(BoardMove move) {
        if (move == null || winner >= 0 || move.pass || move.fromX < 0) return false;
        List<BoardMove> legal = legalMovesFrom(move.fromX, move.fromY);
        BoardMove matched = null;
        for (BoardMove m : legal) {
            if (m.toX == move.toX && m.toY == move.toY) {
                matched = m;
                break;
            }
        }
        if (matched == null) return false;

        pushUndo();
        int p = board[matched.fromY][matched.fromX];
        String note = formatChineseMove(board, p, matched.fromX, matched.fromY, matched.toX, matched.toY);
        board[matched.fromY][matched.fromX] = 0;
        board[matched.toY][matched.toX] = p;
        lastFromX = matched.fromX;
        lastFromY = matched.fromY;
        lastToX = matched.toX;
        lastToY = matched.toY;
        moveCount++;
        kifu.add(moveCount + ". " + note);
        turn = 1 - turn;
        inCheck = isInCheck(board, turn);
        if (!hasAnyLegalMove(turn)) {
            winner = 1 - turn;
            statusText = (winner == 0 ? "红方胜" : "黑方胜") + (inCheck ? "（绝杀）" : "（困毙）");
        } else {
            statusText = inCheck ? (turn == 0 ? "黑方将军！" : "红方将军！") : "";
        }
        return true;
    }

    private boolean hasAnyLegalMove(int side) {
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int p = board[y][x];
                if (p != 0 && ownerOf(p) == side) {
                    for (BoardMove m : pseudoMoves(board, x, y)) {
                        if (!leavesOwnKingExposed(board, m, side)) return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean leavesOwnKingExposed(int[][] b, BoardMove m, int side) {
        int[][] next = copyBoard(b);
        next[m.toY][m.toX] = next[m.fromY][m.fromX];
        next[m.fromY][m.fromX] = 0;
        return kingsFacing(next) || isInCheck(next, side);
    }

    private boolean kingsFacing(int[][] b) {
        int rx = -1, ry = -1, bx = -1, by = -1;
        for (int y = 0; y < H; y++) {
            for (int x = 3; x <= 5; x++) {
                if (b[y][x] == GENERAL) { rx = x; ry = y; }
                else if (b[y][x] == -GENERAL) { bx = x; by = y; }
            }
        }
        if (rx < 0 || bx < 0 || rx != bx) return false;
        for (int y = Math.min(ry, by) + 1; y < Math.max(ry, by); y++) {
            if (b[y][rx] != 0) return false;
        }
        return true;
    }

    private boolean isInCheck(int[][] b, int side) {
        int kingPiece = side == 0 ? GENERAL : -GENERAL;
        int kx = -1, ky = -1;
        for (int y = 0; y < H; y++) {
            for (int x = 3; x <= 5; x++) {
                if (b[y][x] == kingPiece) { kx = x; ky = y; break; }
            }
        }
        if (kx < 0) return true;
        int opp = 1 - side;
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int p = b[y][x];
                if (p != 0 && ownerOf(p) == opp) {
                    for (BoardMove m : pseudoMoves(b, x, y)) {
                        if (m.toX == kx && m.toY == ky) return true;
                    }
                }
            }
        }
        return false;
    }

    private List<BoardMove> pseudoMoves(int[][] b, int x, int y) {
        int p = b[y][x];
        if (p == 0) return Collections.emptyList();
        int side = ownerOf(p);
        int kind = Math.abs(p);
        List<BoardMove> list = new ArrayList<>();

        switch (kind) {
            case GENERAL -> {
                int[][] ds = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                for (int[] d : ds) {
                    int nx = x + d[0], ny = y + d[1];
                    if (inPalace(nx, ny, side) && !isFriendly(b, nx, ny, side)) {
                        list.add(BoardMove.move(x, y, nx, ny));
                    }
                }
            }
            case ADVISOR -> {
                int[][] ds = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
                for (int[] d : ds) {
                    int nx = x + d[0], ny = y + d[1];
                    if (inPalace(nx, ny, side) && !isFriendly(b, nx, ny, side)) {
                        list.add(BoardMove.move(x, y, nx, ny));
                    }
                }
            }
            case ELEPHANT -> {
                int[][] ds = {{2, 2}, {2, -2}, {-2, 2}, {-2, -2}};
                for (int[] d : ds) {
                    int nx = x + d[0], ny = y + d[1];
                    int ex = x + d[0] / 2, ey = y + d[1] / 2;
                    if (inOwnHalf(ny, side) && inBounds(nx, ny) && b[ey][ex] == 0 && !isFriendly(b, nx, ny, side)) {
                        list.add(BoardMove.move(x, y, nx, ny));
                    }
                }
            }
            case HORSE -> {
                int[][] ds = {
                        {1, 2, 0, 1}, {-1, 2, 0, 1}, {1, -2, 0, -1}, {-1, -2, 0, -1},
                        {2, 1, 1, 0}, {2, -1, 1, 0}, {-2, 1, -1, 0}, {-2, -1, -1, 0}
                };
                for (int[] d : ds) {
                    int lx = x + d[2], ly = y + d[3];
                    int nx = x + d[0], ny = y + d[1];
                    if (inBounds(nx, ny) && b[ly][lx] == 0 && !isFriendly(b, nx, ny, side)) {
                        list.add(BoardMove.move(x, y, nx, ny));
                    }
                }
            }
            case CHARIOT -> {
                int[][] ds = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                for (int[] d : ds) {
                    int nx = x + d[0], ny = y + d[1];
                    while (inBounds(nx, ny)) {
                        if (b[ny][nx] == 0) {
                            list.add(BoardMove.move(x, y, nx, ny));
                        } else {
                            if (ownerOf(b[ny][nx]) != side) list.add(BoardMove.move(x, y, nx, ny));
                            break;
                        }
                        nx += d[0];
                        ny += d[1];
                    }
                }
            }
            case CANNON -> {
                int[][] ds = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                for (int[] d : ds) {
                    int nx = x + d[0], ny = y + d[1];
                    boolean jumped = false;
                    while (inBounds(nx, ny)) {
                        if (!jumped) {
                            if (b[ny][nx] == 0) {
                                list.add(BoardMove.move(x, y, nx, ny));
                            } else {
                                jumped = true;
                            }
                        } else {
                            if (b[ny][nx] != 0) {
                                if (ownerOf(b[ny][nx]) != side) list.add(BoardMove.move(x, y, nx, ny));
                                break;
                            }
                        }
                        nx += d[0];
                        ny += d[1];
                    }
                }
            }
            case SOLDIER -> {
                int forward = side == 0 ? -1 : 1;
                int ny = y + forward;
                if (inBounds(x, ny) && !isFriendly(b, x, ny, side)) {
                    list.add(BoardMove.move(x, y, x, ny));
                }
                if (!inOwnHalf(y, side)) {
                    for (int dx : new int[]{-1, 1}) {
                        int nx = x + dx;
                        if (inBounds(nx, y) && !isFriendly(b, nx, y, side)) {
                            list.add(BoardMove.move(x, y, nx, y));
                        }
                    }
                }
            }
        }
        return list;
    }

    private static boolean inPalace(int x, int y, int side) {
        if (x < 3 || x > 5) return false;
        return side == 0 ? (y >= 7 && y <= 9) : (y >= 0 && y <= 2);
    }

    private static boolean inOwnHalf(int y, int side) {
        return side == 0 ? y >= 5 : y <= 4;
    }

    private static boolean inBounds(int x, int y) {
        return x >= 0 && y >= 0 && x < W && y < H;
    }

    private static int ownerOf(int p) {
        return p > 0 ? 0 : (p < 0 ? 1 : -1);
    }

    private static boolean isFriendly(int[][] b, int x, int y, int side) {
        int p = b[y][x];
        return p != 0 && ownerOf(p) == side;
    }

    private static int[][] copyBoard(int[][] src) {
        int[][] dst = new int[H][W];
        for (int y = 0; y < H; y++) System.arraycopy(src[y], 0, dst[y], 0, W);
        return dst;
    }

    private static String formatChineseMove(int[][] b, int piece, int fx, int fy, int tx, int ty) {
        boolean red = piece > 0;
        int kind = Math.abs(piece);
        String name = pieceLabel(piece);
        String fromFile = red ? RED_FILES[fx] : String.valueOf(fx + 1);
        String toFile = red ? RED_FILES[tx] : String.valueOf(tx + 1);

        // Check for same-file duplicate piece (前/后)
        String prefix = name + fromFile;
        int sameCount = 0;
        boolean hasAhead = false;
        for (int y = 0; y < H; y++) {
            if (b[y][fx] == piece) {
                sameCount++;
                if (y != fy && ((red && y < fy) || (!red && y > fy))) {
                    hasAhead = true;
                }
            }
        }
        if (sameCount >= 2 && kind != ADVISOR && kind != ELEPHANT) {
            prefix = (hasAhead ? "后" : "前") + name;
        }

        if (ty == fy) {
            return prefix + "平" + toFile;
        }
        boolean forward = red ? (ty < fy) : (ty > fy);
        String dir = forward ? "进" : "退";
        if (kind == HORSE || kind == ELEPHANT || kind == ADVISOR) {
            return prefix + dir + toFile;
        }
        int steps = Math.abs(ty - fy);
        String stepStr = red ? (steps < RED_STEPS.length ? RED_STEPS[steps] : String.valueOf(steps)) : String.valueOf(steps);
        return prefix + dir + stepStr;
    }

    private void pushUndo() {
        history.push(new UndoRecord(
                copyBoard(board), turn, winner, inCheck,
                lastFromX, lastFromY, lastToX, lastToY, moveCount, statusText, kifu.size()
        ));
    }

    @Override
    public boolean undo() {
        if (history.isEmpty()) return false;
        UndoRecord r = history.pop();
        this.board = r.board;
        this.turn = r.turn;
        this.winner = r.winner;
        this.inCheck = r.inCheck;
        this.lastFromX = r.lastFromX;
        this.lastFromY = r.lastFromY;
        this.lastToX = r.lastToX;
        this.lastToY = r.lastToY;
        this.moveCount = r.moveCount;
        this.statusText = r.statusText;
        while (kifu.size() > r.kifuSize) {
            kifu.remove(kifu.size() - 1);
        }
        return true;
    }

    @Override
    public void resign(int side) {
        if (winner >= 0 || (side != 0 && side != 1)) return;
        pushUndo();
        winner = 1 - side;
        statusText = side == 0 ? "红方认输，黑方胜" : "黑方认输，红方胜";
    }

    @Override
    public void reset() {
        for (int y = 0; y < H; y++) Arrays.fill(board[y], 0);
        int[] back = {CHARIOT, HORSE, ELEPHANT, ADVISOR, GENERAL, ADVISOR, ELEPHANT, HORSE, CHARIOT};
        for (int x = 0; x < W; x++) {
            board[0][x] = -back[x];
            board[9][x] = back[x];
        }
        board[2][1] = -CANNON; board[2][7] = -CANNON;
        board[7][1] = CANNON;  board[7][7] = CANNON;
        for (int x = 0; x < W; x += 2) {
            board[3][x] = -SOLDIER;
            board[6][x] = SOLDIER;
        }
        turn = 0;
        winner = -1;
        inCheck = false;
        lastFromX = lastFromY = lastToX = lastToY = -1;
        moveCount = 0;
        statusText = "";
        kifu.clear();
        history.clear();
    }

    @Override
    public String serialize() {
        StringBuilder cells = new StringBuilder();
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                if (x > 0 || y > 0) cells.append(',');
                cells.append(board[y][x]);
            }
        }
        String kifuJoined = String.join(";", kifu).replace("|", "/");
        return "xiangqi|" + turn + "|" + winner + "|" + (inCheck ? 1 : 0) + "|"
                + lastFromX + "," + lastFromY + "," + lastToX + "," + lastToY + "|"
                + moveCount + "|" + cells + "|" + statusText.replace("|", "/")
                + "|" + kifuJoined;
    }

    @Override
    public void deserialize(String data) {
        reset();
        if (data == null || data.isEmpty()) return;
        String[] parts = data.split("\\|", -1);
        if (parts.length < 8) return;
        turn = Integer.parseInt(parts[1]);
        winner = Integer.parseInt(parts[2]);
        inCheck = "1".equals(parts[3]);
        String[] last = parts[4].split(",");
        lastFromX = Integer.parseInt(last[0]);
        lastFromY = Integer.parseInt(last[1]);
        lastToX = Integer.parseInt(last[2]);
        lastToY = Integer.parseInt(last[3]);
        moveCount = Integer.parseInt(parts[5]);
        String[] nums = parts[6].split(",");
        if (nums.length == W * H) {
            for (int i = 0; i < nums.length; i++) {
                board[i / W][i % W] = Integer.parseInt(nums[i]);
            }
        }
        statusText = parts[7];
        if (parts.length >= 9 && !parts[8].isEmpty()) {
            for (String entry : parts[8].split(";")) {
                if (!entry.isEmpty()) kifu.add(entry);
            }
        }
    }
}
