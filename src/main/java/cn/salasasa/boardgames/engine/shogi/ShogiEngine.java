package cn.salasasa.boardgames.engine.shogi;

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
 * Full Japanese Shogi (9x9) rule engine.
 * Coordinates: x in [0..8] (9-suji to 1-suji), y in [0..8] (0 = Gote back rank, 8 = Sente back rank).
 * Side 0 = Sente (>0, moves UP toward y=0), Side 1 = Gote (<0, moves DOWN toward y=8).
 * Piece codes (abs):
 *   1 = Pawn (歩)     9  = Promoted Pawn (と)
 *   2 = Lance (香)    10 = Promoted Lance (杏)
 *   3 = Knight (桂)   11 = Promoted Knight (圭)
 *   4 = Silver (銀)   12 = Promoted Silver (全)
 *   5 = Gold (金)
 *   6 = Bishop (角)   14 = Horse / Promoted Bishop (馬)
 *   7 = Rook (飛)     15 = Dragon / Promoted Rook (龍)
 *   8 = King (玉/王)
 */
public final class ShogiEngine implements BoardGameEngine {
    public static final int PAWN = 1;
    public static final int LANCE = 2;
    public static final int KNIGHT = 3;
    public static final int SILVER = 4;
    public static final int GOLD = 5;
    public static final int BISHOP = 6;
    public static final int ROOK = 7;
    public static final int KING = 8;
    public static final int PROMOTE_OFFSET = 8;

    public static final int SIZE = 9;
    /** Hand array size 8 (indices 1..7 for Pawn..Rook). */
    public static final int HAND_SIZE = 8;

    private int[][] board = new int[SIZE][SIZE];
    private int[] hand0 = new int[HAND_SIZE];
    private int[] hand1 = new int[HAND_SIZE];
    private int turn = 0;
    private int winner = -1;
    private boolean inCheck = false;
    private int lastFromX = -1, lastFromY = -1, lastToX = -1, lastToY = -1;
    private int moveCount = 0;
    private String statusText = "";
    private final List<String> kifu = new ArrayList<>();
    private final Deque<UndoRecord> history = new ArrayDeque<>();

    private static final String[] RANK_KANJI = {"一", "二", "三", "四", "五", "六", "七", "八", "九"};

    private record UndoRecord(
            int[][] board, int[] hand0, int[] hand1, int turn, int winner, boolean inCheck,
            int lastFromX, int lastFromY, int lastToX, int lastToY, int moveCount, String statusText,
            int kifuSize
    ) {}

    public ShogiEngine() {
        reset();
    }

    public static boolean isPromoted(int piece) {
        int a = Math.abs(piece);
        return a > PROMOTE_OFFSET;
    }

    public static int unpromote(int piece) {
        int a = Math.abs(piece);
        return a > PROMOTE_OFFSET ? a - PROMOTE_OFFSET : a;
    }

    public static boolean canPiecePromote(int baseKind) {
        return baseKind == PAWN || baseKind == LANCE || baseKind == KNIGHT
                || baseKind == SILVER || baseKind == BISHOP || baseKind == ROOK;
    }

    public static String pieceLabel(int piece) {
        if (piece == 0) return "";
        boolean sente = piece > 0;
        int a = Math.abs(piece);
        return switch (a) {
            case PAWN -> "歩";
            case LANCE -> "香";
            case KNIGHT -> "桂";
            case SILVER -> "銀";
            case GOLD -> "金";
            case BISHOP -> "角";
            case ROOK -> "飛";
            case KING -> sente ? "玉" : "王";
            case PAWN + PROMOTE_OFFSET -> "と";
            case LANCE + PROMOTE_OFFSET -> "杏";
            case KNIGHT + PROMOTE_OFFSET -> "圭";
            case SILVER + PROMOTE_OFFSET -> "全";
            case BISHOP + PROMOTE_OFFSET -> "馬";
            case ROOK + PROMOTE_OFFSET -> "龍";
            default -> "";
        };
    }

    @Override
    public BoardGameType type() {
        return BoardGameType.SHOGI;
    }

    @Override
    public BoardState snapshot() {
        return new BoardState(
                BoardGameType.SHOGI, board, hand0, hand1, 0, 0,
                turn, winner, inCheck, lastFromX, lastFromY, lastToX, lastToY, moveCount, statusText
        );
    }

    @Override
    public boolean canPromote(int fromX, int fromY, int toX, int toY) {
        if (!inBounds(fromX, fromY) || !inBounds(toX, toY)) return false;
        int p = board[fromY][fromX];
        if (p == 0 || isPromoted(p)) return false;
        int side = ownerOf(p);
        if (!canPiecePromote(Math.abs(p))) return false;
        return inPromoZone(fromY, side) || inPromoZone(toY, side);
    }

    @Override
    public boolean mustPromote(int fromX, int fromY, int toX, int toY) {
        if (!inBounds(fromX, fromY) || !inBounds(toX, toY)) return false;
        int p = board[fromY][fromX];
        if (p == 0 || isPromoted(p)) return false;
        int side = ownerOf(p);
        int kind = Math.abs(p);
        if (kind == PAWN || kind == LANCE) {
            return side == 0 ? toY == 0 : toY == SIZE - 1;
        }
        if (kind == KNIGHT) {
            return side == 0 ? toY <= 1 : toY >= SIZE - 2;
        }
        return false;
    }

    @Override
    public List<BoardMove> legalMovesFrom(int x, int y) {
        if (winner >= 0 || !inBounds(x, y)) return Collections.emptyList();
        int p = board[y][x];
        if (p == 0 || ownerOf(p) != turn) return Collections.emptyList();
        List<BoardMove> legal = new ArrayList<>();
        for (int[] dst : pseudoTargets(board, x, y)) {
            int tx = dst[0], ty = dst[1];
            boolean canProm = canPromote(x, y, tx, ty);
            boolean mustProm = mustPromote(x, y, tx, ty);
            if (!mustProm) {
                BoardMove m = BoardMove.move(x, y, tx, ty, false);
                if (!leavesOwnKingInCheck(board, m, turn)) legal.add(m);
            }
            if (canProm) {
                BoardMove mp = BoardMove.move(x, y, tx, ty, true);
                if (!leavesOwnKingInCheck(board, mp, turn)) legal.add(mp);
            }
        }
        return legal;
    }

    @Override
    public List<BoardMove> legalDrops(int pieceType) {
        if (winner >= 0 || pieceType < PAWN || pieceType > ROOK) return Collections.emptyList();
        int[] hand = turn == 0 ? hand0 : hand1;
        if (hand[pieceType] <= 0) return Collections.emptyList();
        List<BoardMove> list = new ArrayList<>();
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (board[y][x] != 0) continue;
                if (!isLegalDropSquare(board, turn, pieceType, x, y)) continue;
                BoardMove drop = BoardMove.drop(pieceType, x, y);
                if (leavesOwnKingInCheck(board, drop, turn)) continue;
                // Uchifuzume: pawn drop cannot give immediate checkmate
                if (pieceType == PAWN && isPawnDropCheckmate(board, hand0, hand1, turn, x, y)) continue;
                list.add(drop);
            }
        }
        return list;
    }

    @Override
    public List<String> moveHistory() {
        return Collections.unmodifiableList(kifu);
    }

    @Override
    public boolean applyMove(BoardMove move) {
        if (move == null || winner >= 0 || move.pass) return false;
        BoardMove matched = null;
        if (move.fromX < 0) {
            for (BoardMove d : legalDrops(move.dropPiece)) {
                if (d.toX == move.toX && d.toY == move.toY) {
                    matched = d;
                    break;
                }
            }
        } else {
            for (BoardMove m : legalMovesFrom(move.fromX, move.fromY)) {
                if (m.toX == move.toX && m.toY == move.toY && m.promote == move.promote) {
                    matched = m;
                    break;
                }
            }
        }
        if (matched == null) return false;

        int prevToX = lastToX;
        int prevToY = lastToY;
        int movingPieceBefore = matched.fromX < 0
                ? (turn == 0 ? matched.dropPiece : -matched.dropPiece)
                : board[matched.fromY][matched.fromX];

        pushUndo();
        if (matched.fromX < 0) {
            int[] hand = turn == 0 ? hand0 : hand1;
            hand[matched.dropPiece]--;
            board[matched.toY][matched.toX] = turn == 0 ? matched.dropPiece : -matched.dropPiece;
            lastFromX = -1;
            lastFromY = -1;
        } else {
            int p = board[matched.fromY][matched.fromX];
            int captured = board[matched.toY][matched.toX];
            if (captured != 0) {
                int capBase = unpromote(captured);
                if (capBase >= PAWN && capBase <= ROOK) {
                    if (turn == 0) hand0[capBase]++;
                    else hand1[capBase]++;
                }
            }
            board[matched.fromY][matched.fromX] = 0;
            int placed = p;
            if (matched.promote && !isPromoted(p)) {
                int abs = Math.abs(p) + PROMOTE_OFFSET;
                placed = p > 0 ? abs : -abs;
            }
            board[matched.toY][matched.toX] = placed;
            lastFromX = matched.fromX;
            lastFromY = matched.fromY;
        }
        lastToX = matched.toX;
        lastToY = matched.toY;
        moveCount++;
        kifu.add(formatKifuEntry(moveCount, turn, matched, movingPieceBefore, prevToX, prevToY));
        turn = 1 - turn;
        inCheck = isInCheck(board, turn);
        if (!hasAnyLegalAction(board, hand0, hand1, turn)) {
            winner = 1 - turn;
            statusText = (winner == 0 ? "先手胜（詰み）" : "后手胜（詰み）");
        } else {
            statusText = inCheck ? (turn == 0 ? "后手王手！" : "先手王手！") : "";
        }
        return true;
    }

    private static String formatKifuEntry(int ply, int side, BoardMove m, int pieceBefore, int prevToX, int prevToY) {
        String mark = side == 0 ? "▲" : "△";
        String dest;
        if (m.fromX >= 0 && m.toX == prevToX && m.toY == prevToY) {
            dest = "同";
        } else {
            int suji = 9 - m.toX;
            String dan = (m.toY >= 0 && m.toY < 9) ? RANK_KANJI[m.toY] : String.valueOf(m.toY + 1);
            dest = suji + dan;
        }
        String name = pieceLabel(pieceBefore);
        String suffix = m.fromX < 0 ? "打" : (m.promote ? "成" : "");
        return ply + " " + mark + dest + name + suffix;
    }

    private boolean isPawnDropCheckmate(int[][] b, int[] h0, int[] h1, int side, int x, int y) {
        int[][] next = copyBoard(b);
        int[] nh0 = Arrays.copyOf(h0, HAND_SIZE);
        int[] nh1 = Arrays.copyOf(h1, HAND_SIZE);
        if (side == 0) nh0[PAWN]--; else nh1[PAWN]--;
        next[y][x] = side == 0 ? PAWN : -PAWN;
        int opp = 1 - side;
        if (!isInCheck(next, opp)) return false;
        return !hasAnyLegalAction(next, nh0, nh1, opp);
    }

    private boolean hasAnyLegalAction(int[][] b, int[] h0, int[] h1, int side) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int p = b[y][x];
                if (p != 0 && ownerOf(p) == side) {
                    for (int[] dst : pseudoTargets(b, x, y)) {
                        int tx = dst[0], ty = dst[1];
                        boolean canProm = !isPromoted(p) && canPiecePromote(Math.abs(p))
                                && (inPromoZone(y, side) || inPromoZone(ty, side));
                        boolean mustProm = !isPromoted(p) && (
                                ((Math.abs(p) == PAWN || Math.abs(p) == LANCE) && (side == 0 ? ty == 0 : ty == SIZE - 1))
                                || (Math.abs(p) == KNIGHT && (side == 0 ? ty <= 1 : ty >= SIZE - 2))
                        );
                        if (!mustProm && !leavesOwnKingInCheck(b, BoardMove.move(x, y, tx, ty, false), side)) return true;
                        if (canProm && !leavesOwnKingInCheck(b, BoardMove.move(x, y, tx, ty, true), side)) return true;
                    }
                }
            }
        }
        int[] hand = side == 0 ? h0 : h1;
        for (int kind = PAWN; kind <= ROOK; kind++) {
            if (hand[kind] <= 0) continue;
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    if (b[y][x] == 0 && isLegalDropSquare(b, side, kind, x, y)) {
                        if (!leavesOwnKingInCheck(b, BoardMove.drop(kind, x, y), side)) return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean isLegalDropSquare(int[][] b, int side, int kind, int x, int y) {
        if (kind == PAWN || kind == LANCE) {
            if (side == 0 && y == 0) return false;
            if (side == 1 && y == SIZE - 1) return false;
        }
        if (kind == KNIGHT) {
            if (side == 0 && y <= 1) return false;
            if (side == 1 && y >= SIZE - 2) return false;
        }
        if (kind == PAWN) {
            // Nifu: cannot drop unpromoted pawn on a file that already has own unpromoted pawn
            int ownPawn = side == 0 ? PAWN : -PAWN;
            for (int row = 0; row < SIZE; row++) {
                if (b[row][x] == ownPawn) return false;
            }
        }
        return true;
    }

    private boolean leavesOwnKingInCheck(int[][] b, BoardMove m, int side) {
        int[][] next = copyBoard(b);
        if (m.fromX < 0) {
            next[m.toY][m.toX] = side == 0 ? m.dropPiece : -m.dropPiece;
        } else {
            int p = next[m.fromY][m.fromX];
            next[m.fromY][m.fromX] = 0;
            if (m.promote && !isPromoted(p)) {
                int abs = Math.abs(p) + PROMOTE_OFFSET;
                p = p > 0 ? abs : -abs;
            }
            next[m.toY][m.toX] = p;
        }
        return isInCheck(next, side);
    }

    private boolean isInCheck(int[][] b, int side) {
        int kingPiece = side == 0 ? KING : -KING;
        int kx = -1, ky = -1;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (b[y][x] == kingPiece) { kx = x; ky = y; break; }
            }
        }
        if (kx < 0) return true;
        int opp = 1 - side;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int p = b[y][x];
                if (p != 0 && ownerOf(p) == opp) {
                    for (int[] dst : pseudoTargets(b, x, y)) {
                        if (dst[0] == kx && dst[1] == ky) return true;
                    }
                }
            }
        }
        return false;
    }

    private List<int[]> pseudoTargets(int[][] b, int x, int y) {
        int p = b[y][x];
        if (p == 0) return Collections.emptyList();
        int side = ownerOf(p);
        int fwd = side == 0 ? -1 : 1;
        int abs = Math.abs(p);
        List<int[]> out = new ArrayList<>();

        switch (abs) {
            case PAWN -> addStep(b, x, y, 0, fwd, side, out);
            case LANCE -> addSlide(b, x, y, 0, fwd, side, out);
            case KNIGHT -> {
                addStep(b, x, y, -1, 2 * fwd, side, out);
                addStep(b, x, y, 1, 2 * fwd, side, out);
            }
            case SILVER -> {
                addStep(b, x, y, -1, fwd, side, out);
                addStep(b, x, y, 0, fwd, side, out);
                addStep(b, x, y, 1, fwd, side, out);
                addStep(b, x, y, -1, -fwd, side, out);
                addStep(b, x, y, 1, -fwd, side, out);
            }
            case GOLD,
                 PAWN + PROMOTE_OFFSET,
                 LANCE + PROMOTE_OFFSET,
                 KNIGHT + PROMOTE_OFFSET,
                 SILVER + PROMOTE_OFFSET -> {
                addStep(b, x, y, -1, fwd, side, out);
                addStep(b, x, y, 0, fwd, side, out);
                addStep(b, x, y, 1, fwd, side, out);
                addStep(b, x, y, -1, 0, side, out);
                addStep(b, x, y, 1, 0, side, out);
                addStep(b, x, y, 0, -fwd, side, out);
            }
            case BISHOP -> {
                addSlide(b, x, y, 1, 1, side, out);
                addSlide(b, x, y, 1, -1, side, out);
                addSlide(b, x, y, -1, 1, side, out);
                addSlide(b, x, y, -1, -1, side, out);
            }
            case BISHOP + PROMOTE_OFFSET -> {
                addSlide(b, x, y, 1, 1, side, out);
                addSlide(b, x, y, 1, -1, side, out);
                addSlide(b, x, y, -1, 1, side, out);
                addSlide(b, x, y, -1, -1, side, out);
                addStep(b, x, y, 1, 0, side, out);
                addStep(b, x, y, -1, 0, side, out);
                addStep(b, x, y, 0, 1, side, out);
                addStep(b, x, y, 0, -1, side, out);
            }
            case ROOK -> {
                addSlide(b, x, y, 1, 0, side, out);
                addSlide(b, x, y, -1, 0, side, out);
                addSlide(b, x, y, 0, 1, side, out);
                addSlide(b, x, y, 0, -1, side, out);
            }
            case ROOK + PROMOTE_OFFSET -> {
                addSlide(b, x, y, 1, 0, side, out);
                addSlide(b, x, y, -1, 0, side, out);
                addSlide(b, x, y, 0, 1, side, out);
                addSlide(b, x, y, 0, -1, side, out);
                addStep(b, x, y, 1, 1, side, out);
                addStep(b, x, y, 1, -1, side, out);
                addStep(b, x, y, -1, 1, side, out);
                addStep(b, x, y, -1, -1, side, out);
            }
            case KING -> {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        if (dx != 0 || dy != 0) addStep(b, x, y, dx, dy, side, out);
                    }
                }
            }
        }
        return out;
    }

    private static void addStep(int[][] b, int x, int y, int dx, int dy, int side, List<int[]> out) {
        int nx = x + dx, ny = y + dy;
        if (inBounds(nx, ny) && (b[ny][nx] == 0 || ownerOf(b[ny][nx]) != side)) {
            out.add(new int[]{nx, ny});
        }
    }

    private static void addSlide(int[][] b, int x, int y, int dx, int dy, int side, List<int[]> out) {
        int nx = x + dx, ny = y + dy;
        while (inBounds(nx, ny)) {
            if (b[ny][nx] == 0) {
                out.add(new int[]{nx, ny});
            } else {
                if (ownerOf(b[ny][nx]) != side) out.add(new int[]{nx, ny});
                break;
            }
            nx += dx;
            ny += dy;
        }
    }

    private static boolean inPromoZone(int y, int side) {
        return side == 0 ? y <= 2 : y >= 6;
    }

    private static boolean inBounds(int x, int y) {
        return x >= 0 && y >= 0 && x < SIZE && y < SIZE;
    }

    private static int ownerOf(int p) {
        return p > 0 ? 0 : (p < 0 ? 1 : -1);
    }

    private static int[][] copyBoard(int[][] src) {
        int[][] dst = new int[SIZE][SIZE];
        for (int y = 0; y < SIZE; y++) System.arraycopy(src[y], 0, dst[y], 0, SIZE);
        return dst;
    }

    private void pushUndo() {
        history.push(new UndoRecord(
                copyBoard(board), Arrays.copyOf(hand0, HAND_SIZE), Arrays.copyOf(hand1, HAND_SIZE),
                turn, winner, inCheck, lastFromX, lastFromY, lastToX, lastToY, moveCount, statusText,
                kifu.size()
        ));
    }

    @Override
    public boolean undo() {
        if (history.isEmpty()) return false;
        UndoRecord r = history.pop();
        this.board = r.board;
        this.hand0 = r.hand0;
        this.hand1 = r.hand1;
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
        statusText = side == 0 ? "先手投了，后手胜" : "后手投了，先手胜";
    }

    @Override
    public void reset() {
        for (int y = 0; y < SIZE; y++) Arrays.fill(board[y], 0);
        Arrays.fill(hand0, 0);
        Arrays.fill(hand1, 0);
        int[] back = {LANCE, KNIGHT, SILVER, GOLD, KING, GOLD, SILVER, KNIGHT, LANCE};
        for (int x = 0; x < SIZE; x++) {
            board[0][x] = -back[x];
            board[8][x] = back[x];
            board[2][x] = -PAWN;
            board[6][x] = PAWN;
        }
        board[1][1] = -ROOK;   board[1][7] = -BISHOP;
        board[7][1] = BISHOP;  board[7][7] = ROOK;
        turn = 0;
        winner = -1;
        inCheck = false;
        lastFromX = lastFromY = lastToX = lastToY = -1;
        moveCount = 0;
        statusText = "";
        kifu.clear();
        history.clear();
    }

    // ---- Setup / Redeploy Mode API (自由摆盘 / 重新部署棋子) ----

    public boolean setupMoveOrSwap(int fx, int fy, int tx, int ty) {
        if (!inBounds(fx, fy) || !inBounds(tx, ty) || (fx == tx && fy == ty)) return false;
        if (board[fy][fx] == 0) return false;
        pushUndo();
        int tmp = board[ty][tx];
        board[ty][tx] = board[fy][fx];
        board[fy][fx] = tmp;
        refreshAfterSetup();
        return true;
    }

    public boolean setupTogglePromote(int x, int y) {
        if (!inBounds(x, y)) return false;
        int p = board[y][x];
        if (p == 0) return false;
        int base = unpromote(p);
        if (!canPiecePromote(base)) return false;
        pushUndo();
        int nextAbs = isPromoted(p) ? base : (base + PROMOTE_OFFSET);
        board[y][x] = p > 0 ? nextAbs : -nextAbs;
        refreshAfterSetup();
        return true;
    }

    public boolean setupFlipOwner(int x, int y) {
        if (!inBounds(x, y) || board[y][x] == 0) return false;
        pushUndo();
        board[y][x] = -board[y][x];
        refreshAfterSetup();
        return true;
    }

    public boolean setupMoveToHand(int x, int y) {
        if (!inBounds(x, y)) return false;
        int p = board[y][x];
        if (p == 0) return false;
        int base = unpromote(p);
        if (base < PAWN || base > ROOK) return false; // Kings stay on board
        pushUndo();
        board[y][x] = 0;
        if (p > 0) hand0[base]++; else hand1[base]++;
        refreshAfterSetup();
        return true;
    }

    public boolean setupPlaceFromHand(int side, int kind, int tx, int ty) {
        if (!inBounds(tx, ty) || board[ty][tx] != 0) return false;
        if (kind < PAWN || kind > ROOK || (side != 0 && side != 1)) return false;
        int[] hand = side == 0 ? hand0 : hand1;
        if (hand[kind] <= 0) return false;
        pushUndo();
        hand[kind]--;
        board[ty][tx] = side == 0 ? kind : -kind;
        refreshAfterSetup();
        return true;
    }

    public void setupClearNonKings() {
        pushUndo();
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                int p = board[y][x];
                if (p == 0) continue;
                int base = unpromote(p);
                if (base == KING) continue;
                board[y][x] = 0;
                if (p > 0) hand0[base]++; else hand1[base]++;
            }
        }
        refreshAfterSetup();
    }

    public void setupToggleTurn() {
        pushUndo();
        turn = 1 - turn;
        refreshAfterSetup();
    }

    private void refreshAfterSetup() {
        winner = -1;
        inCheck = isInCheck(board, turn);
        lastFromX = lastFromY = lastToX = lastToY = -1;
        statusText = "";
    }

    @Override
    public String serialize() {
        StringBuilder cells = new StringBuilder();
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (x > 0 || y > 0) cells.append(',');
                cells.append(board[y][x]);
            }
        }
        StringBuilder kifuSb = new StringBuilder();
        for (int i = 0; i < kifu.size(); i++) {
            if (i > 0) kifuSb.append(';');
            kifuSb.append(kifu.get(i).replace("|", "/").replace(";", ","));
        }
        return "shogi|" + turn + "|" + winner + "|" + (inCheck ? 1 : 0) + "|"
                + lastFromX + "," + lastFromY + "," + lastToX + "," + lastToY + "|"
                + moveCount + "|" + encodeHand(hand0) + "|" + encodeHand(hand1) + "|"
                + cells + "|" + statusText.replace("|", "/") + "|" + kifuSb;
    }

    @Override
    public void deserialize(String data) {
        reset();
        if (data == null || data.isEmpty()) return;
        String[] parts = data.split("\\|", -1);
        if (parts.length < 10) return;
        turn = Integer.parseInt(parts[1]);
        winner = Integer.parseInt(parts[2]);
        inCheck = "1".equals(parts[3]);
        String[] last = parts[4].split(",");
        lastFromX = Integer.parseInt(last[0]);
        lastFromY = Integer.parseInt(last[1]);
        lastToX = Integer.parseInt(last[2]);
        lastToY = Integer.parseInt(last[3]);
        moveCount = Integer.parseInt(parts[5]);
        decodeHand(parts[6], hand0);
        decodeHand(parts[7], hand1);
        String[] nums = parts[8].split(",");
        if (nums.length == SIZE * SIZE) {
            for (int i = 0; i < nums.length; i++) {
                board[i / SIZE][i % SIZE] = Integer.parseInt(nums[i]);
            }
        }
        statusText = parts[9];
        kifu.clear();
        if (parts.length >= 11 && !parts[10].isEmpty()) {
            String[] entries = parts[10].split(";");
            Collections.addAll(kifu, entries);
        }
    }

    private static String encodeHand(int[] hand) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < HAND_SIZE; i++) {
            if (i > 1) sb.append(',');
            sb.append(hand[i]);
        }
        return sb.toString();
    }

    private static void decodeHand(String s, int[] hand) {
        Arrays.fill(hand, 0);
        String[] nums = s.split(",");
        for (int i = 0; i < nums.length && i + 1 < HAND_SIZE; i++) {
            hand[i + 1] = Integer.parseInt(nums[i]);
        }
    }
}
