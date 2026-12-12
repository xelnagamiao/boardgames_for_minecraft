package cn.salasasa.boardgames.engine;

import java.util.Objects;

/**
 * Unified immutable move representation across Shogi, Xiangqi, Go, and Gomoku.
 * - Normal move: fromX >= 0, fromY >= 0, toX >= 0, toY >= 0, promote optional (Shogi).
 * - Placement / Drop: fromX == -1, fromY == -1, toX >= 0, toY >= 0, dropPiece > 0 for Shogi drop (0 for Go/Gomoku).
 * - Pass: pass == true (Go).
 */
public final class BoardMove {
    public final int fromX;
    public final int fromY;
    public final int toX;
    public final int toY;
    public final boolean promote;
    public final int promotionPiece;
    public final int dropPiece;
    public final boolean pass;

    private BoardMove(int fromX, int fromY, int toX, int toY, boolean promote, int promotionPiece, int dropPiece, boolean pass) {
        this.fromX = fromX;
        this.fromY = fromY;
        this.toX = toX;
        this.toY = toY;
        this.promote = promote;
        this.promotionPiece = promotionPiece;
        this.dropPiece = dropPiece;
        this.pass = pass;
    }

    public static BoardMove move(int fromX, int fromY, int toX, int toY) {
        return move(fromX, fromY, toX, toY, false);
    }

    public static BoardMove move(int fromX, int fromY, int toX, int toY, boolean promote) {
        return new BoardMove(fromX, fromY, toX, toY, promote, 0, 0, false);
    }

    public static BoardMove promoteTo(int fromX, int fromY, int toX, int toY, int piece) {
        return new BoardMove(fromX, fromY, toX, toY, true, piece, 0, false);
    }

    public static BoardMove place(int toX, int toY) {
        return drop(0, toX, toY);
    }

    public static BoardMove drop(int pieceType, int toX, int toY) {
        return new BoardMove(-1, -1, toX, toY, false, 0, pieceType, false);
    }

    public static BoardMove pass() {
        return new BoardMove(-1, -1, -1, -1, false, 0, 0, true);
    }

    public String encode() {
        if (pass) return "PASS";
        if (fromX < 0) return "D:" + dropPiece + ":" + toX + "," + toY;
        String suffix = promotionPiece != 0 ? ":P" + promotionPiece : promote ? ":P" : "";
        return "M:" + fromX + "," + fromY + ":" + toX + "," + toY + suffix;
    }

    public static BoardMove decode(String s) {
        try {
            return parse(s);
        } catch (IllegalArgumentException | IndexOutOfBoundsException ignored) {
            return null;
        }
    }

    private static BoardMove parse(String s) {
        if (s == null || s.isEmpty()) return null;
        if ("PASS".equals(s)) return pass();
        if (s.startsWith("D:")) {
            String[] parts = s.substring(2).split(":");
            if (parts.length != 2) return null;
            int piece = Integer.parseInt(parts[0]);
            String[] xy = parts[1].split(",");
            return drop(piece, Integer.parseInt(xy[0]), Integer.parseInt(xy[1]));
        }
        if (s.startsWith("M:")) {
            String[] parts = s.substring(2).split(":");
            if (parts.length < 2) return null;
            String[] f = parts[0].split(",");
            String[] t = parts[1].split(",");
            int fx = Integer.parseInt(f[0]), fy = Integer.parseInt(f[1]);
            int tx = Integer.parseInt(t[0]), ty = Integer.parseInt(t[1]);
            if (parts.length == 2) return move(fx, fy, tx, ty);
            if (parts.length != 3 || !parts[2].startsWith("P")) return null;
            if (parts[2].length() == 1) return move(fx, fy, tx, ty, true);
            return promoteTo(fx, fy, tx, ty, Integer.parseInt(parts[2].substring(1)));
        }
        return null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof BoardMove that)) return false;
        return fromX == that.fromX && fromY == that.fromY
                && toX == that.toX && toY == that.toY
                && promote == that.promote && promotionPiece == that.promotionPiece
                && dropPiece == that.dropPiece && pass == that.pass;
    }

    @Override
    public int hashCode() {
        return Objects.hash(fromX, fromY, toX, toY, promote, promotionPiece, dropPiece, pass);
    }

    @Override
    public String toString() {
        return encode();
    }
}
