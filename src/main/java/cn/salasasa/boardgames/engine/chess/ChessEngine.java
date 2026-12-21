package cn.salasasa.boardgames.engine.chess;

import cn.salasasa.boardgames.engine.BoardGameEngine;
import cn.salasasa.boardgames.engine.BoardGameType;
import cn.salasasa.boardgames.engine.BoardMove;
import cn.salasasa.boardgames.engine.BoardState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ChessEngine implements BoardGameEngine {
    public static final int PAWN = 1, KNIGHT = 2, BISHOP = 3, ROOK = 4, QUEEN = 5, KING = 6;
    public static final List<Integer> PROMOTIONS = List.of(QUEEN, ROOK, BISHOP, KNIGHT);
    private static final int SIZE = 8;
    private static final int[] BACK_RANK = {ROOK, KNIGHT, BISHOP, QUEEN, KING, BISHOP, KNIGHT, ROOK};
    private static final int[][] KNIGHT_STEPS = {{1, 2}, {2, 1}, {2, -1}, {1, -2}, {-1, -2}, {-2, -1}, {-2, 1}, {-1, 2}};
    private static final int[][] DIRECTIONS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    private record Position(int[] board, int turn, int castleRights, int enPassant, int halfmoves) {
        int at(int x, int y) {
            return board[square(x, y)];
        }
    }

    private record State(Position position, int winner, String reason, BoardMove last) {}

    private final ArrayDeque<State> history = new ArrayDeque<>();
    private final ArrayList<String> journal = new ArrayList<>();
    private final ArrayList<String> notation = new ArrayList<>();
    private final Map<String, Integer> repetitions = new HashMap<>();
    private State state;

    public ChessEngine() {
        reset();
    }

    @Override
    public BoardGameType type() {
        return BoardGameType.CHESS;
    }

    @Override
    public BoardState snapshot() {
        Position p = state.position;
        int[][] board = new int[SIZE][SIZE];
        for (int y = 0; y < SIZE; y++) System.arraycopy(p.board, y * SIZE, board[y], 0, SIZE);
        BoardMove last = state.last;
        return new BoardState(type(), board, null, null, 0, 0, p.turn, state.winner, inCheck(p, p.turn),
                last == null ? -1 : last.fromX, last == null ? -1 : last.fromY,
                last == null ? -1 : last.toX, last == null ? -1 : last.toY, notation.size(), state.reason);
    }

    @Override
    public List<BoardMove> legalMovesFrom(int x, int y) {
        if (state.winner >= 0 || !onBoard(x, y)) return List.of();
        return legalMoves(state.position, x, y);
    }

    private static List<BoardMove> legalMoves(Position p, int x, int y) {
        int piece = p.at(x, y);
        if (BoardState.ownerOf(piece) != p.turn) return List.of();
        var choices = new ArrayList<BoardMove>();
        switch (Math.abs(piece)) {
            case PAWN -> pawnMoves(p, x, y, choices);
            case KNIGHT -> {
                for (int[] step : KNIGHT_STEPS) addTarget(p, choices, x, y, x + step[0], y + step[1]);
            }
            case BISHOP -> rayMoves(p, choices, x, y, 4, 8, 7);
            case ROOK -> rayMoves(p, choices, x, y, 0, 4, 7);
            case QUEEN -> rayMoves(p, choices, x, y, 0, 8, 7);
            case KING -> {
                rayMoves(p, choices, x, y, 0, 8, 1);
                int backRank = p.turn == 0 ? 7 : 0;
                if (x == 4 && y == backRank && !inCheck(p, p.turn)) {
                    addCastle(p, choices, y, true);
                    addCastle(p, choices, y, false);
                }
            }
        }
        choices.removeIf(move -> inCheck(afterMove(p, move), p.turn));
        return choices;
    }

    private static void pawnMoves(Position p, int x, int y, List<BoardMove> moves) {
        int step = p.turn == 0 ? -1 : 1;
        int targetY = y + step;
        if (!onBoard(x, targetY)) return;
        if (p.at(x, targetY) == 0) {
            addPawnMove(moves, x, y, x, targetY);
            int homeRank = p.turn == 0 ? 6 : 1;
            if (y == homeRank && p.at(x, y + 2 * step) == 0) {
                moves.add(BoardMove.move(x, y, x, y + 2 * step));
            }
        }
        for (int targetX : new int[] {x - 1, x + 1}) {
            if (!onBoard(targetX, targetY)) continue;
            int target = p.at(targetX, targetY);
            if ((BoardState.ownerOf(target) == 1 - p.turn && Math.abs(target) != KING)
                    || (target == 0 && square(targetX, targetY) == p.enPassant
                    && p.at(targetX, y) == sign(1 - p.turn) * PAWN)) {
                addPawnMove(moves, x, y, targetX, targetY);
            }
        }
    }

    private static void addPawnMove(List<BoardMove> moves, int x, int y, int tx, int ty) {
        if (ty == 0 || ty == 7) {
            for (int promotion : PROMOTIONS) moves.add(BoardMove.promoteTo(x, y, tx, ty, promotion));
        } else {
            moves.add(BoardMove.move(x, y, tx, ty));
        }
    }

    private static void rayMoves(Position p, List<BoardMove> moves, int x, int y, int start, int end, int reach) {
        for (int i = start; i < end; i++) {
            int[] step = DIRECTIONS[i];
            for (int distance = 1; distance <= reach; distance++) {
                int tx = x + distance * step[0], ty = y + distance * step[1];
                if (!onBoard(tx, ty)) break;
                addTarget(p, moves, x, y, tx, ty);
                if (p.at(tx, ty) != 0) break;
            }
        }
    }

    private static void addTarget(Position p, List<BoardMove> moves, int x, int y, int tx, int ty) {
        if (!onBoard(tx, ty)) return;
        int target = p.at(tx, ty);
        if (BoardState.ownerOf(target) != p.turn && Math.abs(target) != KING) {
            moves.add(BoardMove.move(x, y, tx, ty));
        }
    }

    private static int castleBit(int side, boolean kingSide) {
        return 1 << (side * 2 + (kingSide ? 0 : 1));
    }

    private static void addCastle(Position p, List<BoardMove> moves, int y, boolean kingSide) {
        int rookX = kingSide ? 7 : 0;
        if ((p.castleRights & castleBit(p.turn, kingSide)) == 0 || p.at(rookX, y) != sign(p.turn) * ROOK) return;
        int step = kingSide ? 1 : -1;
        for (int x = 4 + step; x != rookX; x += step) if (p.at(x, y) != 0) return;
        BoardMove through = BoardMove.move(4, y, 4 + step, y);
        if (!inCheck(afterMove(p, through), p.turn)) moves.add(BoardMove.move(4, y, 4 + 2 * step, y));
    }

    private static boolean inCheck(Position position, int side) {
        int king = sign(side) * KING;
        for (int i = 0; i < position.board.length; i++) {
            if (position.board[i] == king) return attacked(position, i % SIZE, i / SIZE, 1 - side);
        }
        return true;
    }

    private static boolean attacked(Position p, int x, int y, int by) {
        int sign = sign(by);
        int pawnY = y + sign;
        for (int dx : new int[] {-1, 1}) {
            if (onBoard(x + dx, pawnY) && p.at(x + dx, pawnY) == sign * PAWN) return true;
        }
        for (int[] step : KNIGHT_STEPS) {
            int tx = x + step[0], ty = y + step[1];
            if (onBoard(tx, ty) && p.at(tx, ty) == sign * KNIGHT) return true;
        }
        for (int i = 0; i < DIRECTIONS.length; i++) {
            int[] step = DIRECTIONS[i];
            for (int n = 1; n < SIZE; n++) {
                int tx = x + n * step[0], ty = y + n * step[1];
                if (!onBoard(tx, ty)) break;
                int piece = sign * p.at(tx, ty);
                if (piece == 0) continue;
                if (piece == QUEEN || piece == (i < 4 ? ROOK : BISHOP) || (n == 1 && piece == KING)) return true;
                break;
            }
        }
        return false;
    }

    private static Position afterMove(Position p, BoardMove move) {
        int[] board = p.board.clone();
        int from = square(move.fromX, move.fromY), to = square(move.toX, move.toY);
        int piece = board[from], captured = board[to];
        int kind = Math.abs(piece);
        int rights = p.castleRights;
        int enPassant = -1;
        if (kind == KING) {
            rights &= ~(castleBit(p.turn, true) | castleBit(p.turn, false));
            if (Math.abs(move.fromX - move.toX) == 2) {
                boolean kingSide = move.toX > move.fromX;
                int rookFrom = square(kingSide ? 7 : 0, move.fromY);
                board[square(kingSide ? 5 : 3, move.fromY)] = board[rookFrom];
                board[rookFrom] = 0;
            }
        } else if (kind == ROOK) {
            rights &= ~rookRight(move.fromX, move.fromY, p.turn);
        } else if (kind == PAWN) {
            if (move.fromX != move.toX && captured == 0) board[square(move.toX, move.fromY)] = 0;
            if (Math.abs(move.fromY - move.toY) == 2) {
                enPassant = square(move.toX, (move.fromY + move.toY) / 2);
            }
        }
        if (Math.abs(captured) == ROOK) rights &= ~rookRight(move.toX, move.toY, 1 - p.turn);
        board[from] = 0;
        board[to] = move.promotionPiece == 0 ? piece : sign(p.turn) * move.promotionPiece;
        return new Position(board, 1 - p.turn, rights, enPassant,
                kind == PAWN || captured != 0 ? 0 : p.halfmoves + 1);
    }

    private static int rookRight(int x, int y, int side) {
        return y == (side == 0 ? 7 : 0) && (x == 0 || x == 7) ? castleBit(side, x == 7) : 0;
    }

    @Override
    public boolean applyMove(BoardMove move) {
        if (move == null || !legalMovesFrom(move.fromX, move.fromY).contains(move)) return false;
        Position next = afterMove(state.position, move);
        var moveText = coordinate(move.fromX, move.fromY) + "–" + coordinate(move.toX, move.toY);
        if (move.promotionPiece != 0) moveText += "=" + " PNBRQK".charAt(move.promotionPiece);
        int count = repetitions.merge(positionKey(next), 1, Integer::sum);
        int winner = -1;
        String reason = "";
        if (!hasLegalMoves(next)) {
            if (inCheck(next, next.turn)) {
                winner = 1 - next.turn;
                reason = "checkmate";
                moveText += "#";
            } else {
                winner = 2;
                reason = "stalemate";
            }
        } else if (insufficientMaterial(next) || count >= 5 || next.halfmoves >= 150) {
            winner = 2;
            reason = insufficientMaterial(next) ? "insufficient_material" : count >= 5 ? "repetition" : "move_limit";
        } else if (inCheck(next, next.turn)) {
            moveText += "+";
        }
        history.push(state);
        journal.add(move.encode());
        notation.add(moveText);
        state = new State(next, winner, reason, move);
        return true;
    }

    public boolean canClaimDraw() {
        return state.winner < 0 && (state.position.halfmoves >= 100
                || repetitions.getOrDefault(positionKey(state.position), 0) >= 3);
    }

    public boolean claimDraw() {
        if (!canClaimDraw()) return false;
        finish(2, state.position.halfmoves >= 100 ? "move_limit" : "repetition", "DRAW");
        return true;
    }

    public int turn() { return state.position.turn; }

    private static boolean hasLegalMoves(Position p) {
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                if (!legalMoves(p, x, y).isEmpty()) return true;
            }
        }
        return false;
    }

    private static boolean insufficientMaterial(Position p) {
        int bishops = 0, knights = 0, bishopColour = -1;
        for (int i = 0; i < p.board.length; i++) {
            switch (Math.abs(p.board[i])) {
                case PAWN, ROOK, QUEEN -> { return false; }
                case KNIGHT -> knights++;
                case BISHOP -> {
                    int colour = (i / SIZE + i % SIZE) % 2;
                    if (bishopColour >= 0 && bishopColour != colour) return false;
                    bishopColour = colour;
                    bishops++;
                }
            }
        }
        return knights == 0 || (knights == 1 && bishops == 0);
    }

    private static String positionKey(Position p) {
        var key = new StringBuilder(68);
        for (int piece : p.board) key.append((char) ('g' + piece));
        key.append(p.turn).append(':').append(p.castleRights);
        if (p.enPassant >= 0) {
            int x = p.enPassant % SIZE, y = p.enPassant / SIZE;
            for (int fromX : new int[] {x - 1, x + 1}) {
                int fromY = y + sign(p.turn);
                if (onBoard(fromX, fromY) && p.at(fromX, fromY) == sign(p.turn) * PAWN
                        && legalMoves(p, fromX, fromY).contains(BoardMove.move(fromX, fromY, x, y))) {
                    key.append(':').append(p.enPassant);
                    break;
                }
            }
        }
        return key.toString();
    }

    @Override
    public List<BoardMove> legalDrops(int type) { return List.of(); }

    @Override
    public List<String> moveHistory() { return List.copyOf(notation); }

    @Override
    public boolean undo() {
        if (history.isEmpty()) return false;
        State previous = history.pop();
        if (previous.position != state.position) {
            repetitions.computeIfPresent(positionKey(state.position), (key, count) -> count == 1 ? null : count - 1);
            notation.remove(notation.size() - 1);
        }
        journal.remove(journal.size() - 1);
        state = previous;
        return true;
    }

    @Override
    public void resign(int side) {
        if (state.winner < 0 && (side == 0 || side == 1)) finish(1 - side, "resignation", "R" + side);
    }

    private void finish(int winner, String reason, String event) {
        history.push(state);
        journal.add(event);
        state = new State(state.position, winner, reason, state.last);
    }

    @Override
    public void reset() {
        int[] board = new int[SIZE * SIZE];
        for (int x = 0; x < SIZE; x++) {
            board[square(x, 0)] = -BACK_RANK[x];
            board[square(x, 1)] = -PAWN;
            board[square(x, 6)] = PAWN;
            board[square(x, 7)] = BACK_RANK[x];
        }
        Position start = new Position(board, 0, 15, -1, 0);
        history.clear();
        journal.clear();
        notation.clear();
        repetitions.clear();
        repetitions.put(positionKey(start), 1);
        state = new State(start, -1, "", null);
    }

    @Override
    public String serialize() {
        return "chess|" + String.join(";", journal);
    }

    @Override
    public void deserialize(String data) {
        if (serialize().equals(data)) return;
        reset();
        if (data == null || !data.startsWith("chess|") || data.length() == 6) return;
        for (String event : data.substring(6).split(";")) {
            switch (event) {
                case "R0" -> resign(0);
                case "R1" -> resign(1);
                case "DRAW" -> claimDraw();
                default -> {
                    if (!applyMove(BoardMove.decode(event))) return;
                }
            }
        }
    }

    private static int sign(int side) { return side == 0 ? 1 : -1; }
    private static int square(int x, int y) { return y * SIZE + x; }
    private static boolean onBoard(int x, int y) { return x >= 0 && x < SIZE && y >= 0 && y < SIZE; }
    private static String coordinate(int x, int y) { return "" + (char) ('a' + x) + (SIZE - y); }
}
