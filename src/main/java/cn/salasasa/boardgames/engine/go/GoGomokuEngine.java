package cn.salasasa.boardgames.engine.go;

import cn.salasasa.boardgames.engine.BoardGameEngine;
import cn.salasasa.boardgames.engine.BoardGameType;
import cn.salasasa.boardgames.engine.BoardMove;
import cn.salasasa.boardgames.engine.BoardState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Combined Go (19x19 / 13x13 / 9x9) and Gomoku (15x15) engine.
 * - Side 0 = Black (stone = +1), Side 1 = White (stone = -1).
 * - Go implements liberties, capture, suicide prevention, simple Ko rule,
 *   consecutive pass scoring (Chinese area rules, 3.75 stones / 7.5 points komi), and full undo.
 * - Gomoku implements 5-in-a-row win detection and full undo.
 */
public final class GoGomokuEngine implements BoardGameEngine {
    public static final int BLACK = 1;
    public static final int WHITE = -1;
    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int[][] GOMOKU_DIRS = {{1, 0}, {0, 1}, {1, 1}, {1, -1}};

    private final BoardGameType type;
    private final int size;
    private int[][] board;
    private int turn = 0;
    private int winner = -1;
    private int captured0 = 0;
    private int captured1 = 0;
    private int consecutivePasses = 0;
    private int lastToX = -1;
    private int lastToY = -1;
    private int moveCount = 0;
    private String statusText = "";
    private String previousBoardHash = "";

    // Interactive Go scoring phase (数子 / 死子标记与双方确认)
    private boolean scoringMode = false;
    private boolean[][] deadMarks;
    private boolean scoreConfirm0 = false;
    private boolean scoreConfirm1 = false;

    private ScoreSummary areaScore;
    private ScoreSummary influenceScore;

    private final Deque<UndoRecord> history = new ArrayDeque<>();

    public record ScoreSummary(int[][] territory, int blackArea, int whiteArea, double blackLead) {}

    private record UndoRecord(
            int[][] board, int turn, int winner, int captured0, int captured1,
            int consecutivePasses, int lastToX, int lastToY, int moveCount,
            String statusText, String previousBoardHash
    ) {}

    public GoGomokuEngine(BoardGameType type) {
        if (!type.isGoOrGomoku()) {
            throw new IllegalArgumentException("Expected Go or Gomoku type: " + type);
        }
        this.type = type;
        this.size = type.width;
        this.board = new int[size][size];
        this.deadMarks = new boolean[size][size];
        reset();
    }

    public boolean isScoringMode() {
        return scoringMode;
    }

    public boolean isDeadMark(int x, int y) {
        return inBounds(x, y) && deadMarks[y][x];
    }

    public boolean isScoreConfirmed(int side) {
        return side == 0 ? scoreConfirm0 : scoreConfirm1;
    }

    public void enterScoringMode() {
        if (!type.isGoFamily() || winner >= 0) return;
        invalidateScore();
        scoringMode = true;
        for (int y = 0; y < size; y++) Arrays.fill(deadMarks[y], false);
        scoreConfirm0 = false;
        scoreConfirm1 = false;
    }

    public void resumeFromScoring() {
        invalidateScore();
        scoringMode = false;
        for (int y = 0; y < size; y++) Arrays.fill(deadMarks[y], false);
        scoreConfirm0 = false;
        scoreConfirm1 = false;
        consecutivePasses = 0;
    }

    public boolean toggleDeadGroup(int x, int y) {
        if (!scoringMode || !inBounds(x, y) || board[y][x] == 0) return false;
        invalidateScore();
        boolean nextDead = !deadMarks[y][x];
        for (int[] p : collectGroup(board, x, y)) {
            deadMarks[p[1]][p[0]] = nextDead;
        }
        scoreConfirm0 = false;
        scoreConfirm1 = false;
        return true;
    }

    public boolean confirmScoring(int side, boolean opponentSeated) {
        if (!scoringMode || winner >= 0) return false;
        if (side == 0) scoreConfirm0 = true;
        else if (side == 1) scoreConfirm1 = true;
        if (!opponentSeated || (scoreConfirm0 && scoreConfirm1)) {
            finalizeScoring();
        }
        return true;
    }

    private void finalizeScoring() {
        ScoreSummary sum = computeTerritory(false);
        scoringMode = false;
        if (sum.blackLead > 0) {
            winner = 0;
            statusText = String.format("黑胜 %.1f 目 (%d : %d)", sum.blackLead, sum.blackArea, sum.whiteArea);
        } else {
            winner = 1;
            statusText = String.format("白胜 %.1f 目 (%d : %d)", -sum.blackLead, sum.blackArea, sum.whiteArea);
        }
    }

    public ScoreSummary computeTerritory(boolean useInfluence) {
        if (useInfluence) {
            if (influenceScore == null) influenceScore = calculateTerritory(true);
            return influenceScore;
        }
        if (areaScore == null) areaScore = calculateTerritory(false);
        return areaScore;
    }

    private void invalidateScore() {
        areaScore = influenceScore = null;
    }

    private ScoreSummary calculateTerritory(boolean useInfluence) {
        int[][] terr = new int[size][size];
        int blackArea = 0;
        int whiteArea = 0;

        if (useInfluence) {
            double[][] inf = new double[size][size];
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    int v = deadMarks[y][x] ? 0 : board[y][x];
                    if (v == BLACK) inf[y][x] = 64.0;
                    else if (v == WHITE) inf[y][x] = -64.0;
                }
            }
            for (int iter = 0; iter < 5; iter++) {
                double[][] next = new double[size][size];
                for (int y = 0; y < size; y++) {
                    for (int x = 0; x < size; x++) {
                        int v = deadMarks[y][x] ? 0 : board[y][x];
                        if (v == BLACK) { next[y][x] = 64.0; continue; }
                        if (v == WHITE) { next[y][x] = -64.0; continue; }
                        double sum = inf[y][x] * 0.35;
                        for (int[] d : DIRS) {
                            int nx = x + d[0], ny = y + d[1];
                            if (inBounds(nx, ny)) sum += inf[ny][nx] * 0.22;
                        }
                        next[y][x] = sum;
                    }
                }
                inf = next;
            }
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    int v = deadMarks[y][x] ? 0 : board[y][x];
                    if (v == BLACK) { blackArea++; }
                    else if (v == WHITE) { whiteArea++; }
                    else if (inf[y][x] > 2.2) { terr[y][x] = BLACK; blackArea++; }
                    else if (inf[y][x] < -2.2) { terr[y][x] = WHITE; whiteArea++; }
                }
            }
            return new ScoreSummary(terr, blackArea, whiteArea, blackArea - (whiteArea + 7.5));
        }

        boolean[][] vis = new boolean[size][size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int v = deadMarks[y][x] ? 0 : board[y][x];
                if (v == BLACK) {
                    blackArea++;
                } else if (v == WHITE) {
                    whiteArea++;
                } else if (!vis[y][x]) {
                    List<int[]> region = new ArrayList<>();
                    ArrayDeque<int[]> q = new ArrayDeque<>();
                    q.add(new int[]{x, y});
                    vis[y][x] = true;
                    boolean touchesBlack = false;
                    boolean touchesWhite = false;
                    while (!q.isEmpty()) {
                        int[] cur = q.poll();
                        region.add(cur);
                        for (int[] d : DIRS) {
                            int nx = cur[0] + d[0];
                            int ny = cur[1] + d[1];
                            if (!inBounds(nx, ny)) continue;
                            int nv = deadMarks[ny][nx] ? 0 : board[ny][nx];
                            if (nv == 0 && !vis[ny][nx]) {
                                vis[ny][nx] = true;
                                q.add(new int[]{nx, ny});
                            } else if (nv == BLACK) {
                                touchesBlack = true;
                            } else if (nv == WHITE) {
                                touchesWhite = true;
                            }
                        }
                    }
                    if (touchesBlack && !touchesWhite) {
                        blackArea += region.size();
                        for (int[] p : region) terr[p[1]][p[0]] = BLACK;
                    } else if (touchesWhite && !touchesBlack) {
                        whiteArea += region.size();
                        for (int[] p : region) terr[p[1]][p[0]] = WHITE;
                    }
                }
            }
        }
        return new ScoreSummary(terr, blackArea, whiteArea, blackArea - (whiteArea + 7.5));
    }

    @Override
    public BoardGameType type() {
        return type;
    }

    @Override
    public BoardState snapshot() {
        return new BoardState(
                type, board, null, null, captured0, captured1,
                turn, winner, false, -1, -1, lastToX, lastToY, moveCount, statusText
        );
    }

    @Override
    public List<BoardMove> legalMovesFrom(int x, int y) {
        return Collections.emptyList();
    }

    @Override
    public List<BoardMove> legalDrops(int pieceType) {
        if (winner >= 0) return Collections.emptyList();
        List<BoardMove> list = new ArrayList<>();
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (board[y][x] == 0) {
                    if (type.isGomoku() || isLegalGoPlacement(x, y, turn)) {
                        list.add(BoardMove.place(x, y));
                    }
                }
            }
        }
        return list;
    }

    @Override
    public boolean applyMove(BoardMove move) {
        invalidateScore();
        if (move == null || winner >= 0) return false;
        if (move.pass) {
            if (!type.isGoFamily()) return false;
            pushUndo();
            consecutivePasses++;
            lastToX = -1;
            lastToY = -1;
            moveCount++;
            previousBoardHash = hashBoard(board);
            turn = 1 - turn;
            if (consecutivePasses >= 2) {
                enterScoringMode();
            } else {
                statusText = (turn == 0 ? "白方停一手，轮到黑方" : "黑方停一手，轮到白方");
            }
            return true;
        }
        int x = move.toX;
        int y = move.toY;
        if (!inBounds(x, y) || board[y][x] != 0) return false;

        if (type.isGomoku()) {
            pushUndo();
            int stone = turn == 0 ? BLACK : WHITE;
            board[y][x] = stone;
            lastToX = x;
            lastToY = y;
            moveCount++;
            if (checkFiveInRow(x, y, stone)) {
                winner = turn;
                statusText = turn == 0 ? "黑方五连胜！" : "白方五连胜！";
            } else if (moveCount >= size * size) {
                winner = 2;
                statusText = "和棋";
            } else {
                turn = 1 - turn;
                statusText = "";
            }
            return true;
        }

        // Go rules
        int stone = turn == 0 ? BLACK : WHITE;
        int[][] next = copyBoard(board);
        next[y][x] = stone;
        int captured = removeDeadOpponentGroups(next, x, y, -stone);
        if (captured == 0 && countLiberties(next, x, y) == 0) {
            return false; // suicide forbidden
        }
        String nextHash = hashBoard(next);
        if (!previousBoardHash.isEmpty() && nextHash.equals(previousBoardHash)) {
            return false; // simple Ko forbidden
        }
        pushUndo();
        previousBoardHash = hashBoard(board);
        board = next;
        if (turn == 0) captured0 += captured;
        else captured1 += captured;
        consecutivePasses = 0;
        lastToX = x;
        lastToY = y;
        moveCount++;
        turn = 1 - turn;
        statusText = captured > 0 ? ((1 - turn == 0 ? "黑方" : "白方") + "提 " + captured + " 子") : "";
        return true;
    }

    private boolean isLegalGoPlacement(int x, int y, int side) {
        if (!inBounds(x, y) || board[y][x] != 0) return false;
        int stone = side == 0 ? BLACK : WHITE;
        int[][] next = copyBoard(board);
        next[y][x] = stone;
        int captured = removeDeadOpponentGroups(next, x, y, -stone);
        if (captured == 0 && countLiberties(next, x, y) == 0) return false;
        if (!previousBoardHash.isEmpty() && hashBoard(next).equals(previousBoardHash)) return false;
        return true;
    }

    private int removeDeadOpponentGroups(int[][] b, int placedX, int placedY, int oppStone) {
        int removed = 0;
        for (int[] d : DIRS) {
            int nx = placedX + d[0];
            int ny = placedY + d[1];
            if (inBounds(nx, ny) && b[ny][nx] == oppStone) {
                List<int[]> group = collectGroup(b, nx, ny);
                if (countGroupLiberties(b, group) == 0) {
                    for (int[] p : group) {
                        b[p[1]][p[0]] = 0;
                        removed++;
                    }
                }
            }
        }
        return removed;
    }

    private List<int[]> collectGroup(int[][] b, int sx, int sy) {
        int color = b[sy][sx];
        boolean[][] vis = new boolean[size][size];
        List<int[]> group = new ArrayList<>();
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(new int[]{sx, sy});
        vis[sy][sx] = true;
        while (!q.isEmpty()) {
            int[] cur = q.poll();
            group.add(cur);
            for (int[] d : DIRS) {
                int nx = cur[0] + d[0];
                int ny = cur[1] + d[1];
                if (inBounds(nx, ny) && !vis[ny][nx] && b[ny][nx] == color) {
                    vis[ny][nx] = true;
                    q.add(new int[]{nx, ny});
                }
            }
        }
        return group;
    }

    private int countLiberties(int[][] b, int x, int y) {
        return countGroupLiberties(b, collectGroup(b, x, y));
    }

    private int countGroupLiberties(int[][] b, List<int[]> group) {
        Set<Integer> libs = new HashSet<>();
        for (int[] p : group) {
            for (int[] d : DIRS) {
                int nx = p[0] + d[0];
                int ny = p[1] + d[1];
                if (inBounds(nx, ny) && b[ny][nx] == 0) {
                    libs.add(ny * size + nx);
                }
            }
        }
        return libs.size();
    }

    /** Chinese area scoring: stones + surrounded empty intersections, komi 3.75 stones (7.5 points). */
    private void scoreChineseGo() {
        int blackArea = 0;
        int whiteArea = 0;
        boolean[][] vis = new boolean[size][size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (board[y][x] == BLACK) {
                    blackArea++;
                } else if (board[y][x] == WHITE) {
                    whiteArea++;
                } else if (!vis[y][x]) {
                    List<int[]> region = new ArrayList<>();
                    ArrayDeque<int[]> q = new ArrayDeque<>();
                    q.add(new int[]{x, y});
                    vis[y][x] = true;
                    boolean touchesBlack = false;
                    boolean touchesWhite = false;
                    while (!q.isEmpty()) {
                        int[] cur = q.poll();
                        region.add(cur);
                        for (int[] d : DIRS) {
                            int nx = cur[0] + d[0];
                            int ny = cur[1] + d[1];
                            if (!inBounds(nx, ny)) continue;
                            int v = board[ny][nx];
                            if (v == 0 && !vis[ny][nx]) {
                                vis[ny][nx] = true;
                                q.add(new int[]{nx, ny});
                            } else if (v == BLACK) {
                                touchesBlack = true;
                            } else if (v == WHITE) {
                                touchesWhite = true;
                            }
                        }
                    }
                    if (touchesBlack && !touchesWhite) blackArea += region.size();
                    else if (touchesWhite && !touchesBlack) whiteArea += region.size();
                }
            }
        }
        double komi = 7.5;
        double diff = blackArea - (whiteArea + komi);
        if (diff > 0) {
            winner = 0;
            statusText = String.format("黑胜 %.1f 目 (%d : %d)", diff, blackArea, whiteArea);
        } else {
            winner = 1;
            statusText = String.format("白胜 %.1f 目 (%d : %d)", -diff, blackArea, whiteArea);
        }
    }

    private boolean checkFiveInRow(int x, int y, int stone) {
        for (int[] d : GOMOKU_DIRS) {
            int count = 1;
            count += countDir(x, y, d[0], d[1], stone);
            count += countDir(x, y, -d[0], -d[1], stone);
            if (count >= 5) return true;
        }
        return false;
    }

    private int countDir(int x, int y, int dx, int dy, int stone) {
        int c = 0;
        int nx = x + dx;
        int ny = y + dy;
        while (inBounds(nx, ny) && board[ny][nx] == stone) {
            c++;
            nx += dx;
            ny += dy;
        }
        return c;
    }

    private void pushUndo() {
        history.push(new UndoRecord(
                copyBoard(board), turn, winner, captured0, captured1,
                consecutivePasses, lastToX, lastToY, moveCount, statusText, previousBoardHash
        ));
    }

    @Override
    public boolean undo() {
        invalidateScore();
        if (history.isEmpty()) return false;
        UndoRecord r = history.pop();
        this.board = r.board;
        this.turn = r.turn;
        this.winner = r.winner;
        this.captured0 = r.captured0;
        this.captured1 = r.captured1;
        this.consecutivePasses = r.consecutivePasses;
        this.lastToX = r.lastToX;
        this.lastToY = r.lastToY;
        this.moveCount = r.moveCount;
        this.statusText = r.statusText;
        this.previousBoardHash = r.previousBoardHash;
        return true;
    }

    @Override
    public void resign(int side) {
        if (winner >= 0 || (side != 0 && side != 1)) return;
        pushUndo();
        winner = 1 - side;
        statusText = side == 0 ? "黑方认输，白方胜" : "白方认输，黑方胜";
    }

    @Override
    public void reset() {
        invalidateScore();
        for (int y = 0; y < size; y++) Arrays.fill(board[y], 0);
        turn = 0;
        winner = -1;
        captured0 = 0;
        captured1 = 0;
        consecutivePasses = 0;
        lastToX = -1;
        lastToY = -1;
        moveCount = 0;
        statusText = "";
        previousBoardHash = "";
        scoringMode = false;
        for (int y = 0; y < size; y++) Arrays.fill(deadMarks[y], false);
        scoreConfirm0 = false;
        scoreConfirm1 = false;
        history.clear();
    }

    @Override
    public String serialize() {
        StringBuilder deadSb = new StringBuilder();
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                deadSb.append(deadMarks[y][x] ? '1' : '0');
            }
        }
        StringBuilder sb = new StringBuilder();
        sb.append(type.id).append('|')
                .append(turn).append('|')
                .append(winner).append('|')
                .append(captured0).append('|')
                .append(captured1).append('|')
                .append(consecutivePasses).append('|')
                .append(lastToX).append(',').append(lastToY).append('|')
                .append(moveCount).append('|')
                .append(hashBoard(board)).append('|')
                .append(previousBoardHash).append('|')
                .append(statusText.replace("|", "/")).append('|')
                .append(scoringMode ? 1 : 0).append(',')
                .append(scoreConfirm0 ? 1 : 0).append(',')
                .append(scoreConfirm1 ? 1 : 0).append('|')
                .append(deadSb);
        return sb.toString();
    }

    @Override
    public void deserialize(String data) {
        reset();
        if (data == null || data.isEmpty()) return;
        String[] parts = data.split("\\|", -1);
        if (parts.length < 11) return;
        turn = Integer.parseInt(parts[1]);
        winner = Integer.parseInt(parts[2]);
        captured0 = Integer.parseInt(parts[3]);
        captured1 = Integer.parseInt(parts[4]);
        consecutivePasses = Integer.parseInt(parts[5]);
        String[] last = parts[6].split(",");
        lastToX = Integer.parseInt(last[0]);
        lastToY = Integer.parseInt(last[1]);
        moveCount = Integer.parseInt(parts[7]);
        decodeBoard(parts[8], board);
        previousBoardHash = parts[9];
        statusText = parts[10];
        if (parts.length >= 13) {
            String[] sf = parts[11].split(",");
            if (sf.length == 3) {
                scoringMode = "1".equals(sf[0]);
                scoreConfirm0 = "1".equals(sf[1]);
                scoreConfirm1 = "1".equals(sf[2]);
            }
            String dm = parts[12];
            if (dm.length() == size * size) {
                int k = 0;
                for (int y = 0; y < size; y++) {
                    for (int x = 0; x < size; x++) {
                        deadMarks[y][x] = dm.charAt(k++) == '1';
                    }
                }
            }
        }
    }

    private boolean inBounds(int x, int y) {
        return x >= 0 && y >= 0 && x < size && y < size;
    }

    public static boolean isLegacyGomokuMatch(String serialized) {
        String[] parts = serialized.split("\\|", 10);
        return parts.length >= 9 && !"0".equals(parts[7]) && parts[8].length() == 19 * 19;
    }

    private int[][] copyBoard(int[][] src) {
        int[][] dst = new int[size][size];
        for (int y = 0; y < size; y++) System.arraycopy(src[y], 0, dst[y], 0, size);
        return dst;
    }

    private String hashBoard(int[][] b) {
        char[] chars = new char[size * size];
        int k = 0;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                chars[k++] = b[y][x] == BLACK ? 'B' : (b[y][x] == WHITE ? 'W' : '.');
            }
        }
        return new String(chars);
    }

    private void decodeBoard(String s, int[][] b) {
        if (s == null || s.length() != size * size) return;
        int k = 0;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                char c = s.charAt(k++);
                b[y][x] = c == 'B' ? BLACK : (c == 'W' ? WHITE : 0);
            }
        }
    }
}
