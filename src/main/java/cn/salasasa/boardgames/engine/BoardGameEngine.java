package cn.salasasa.boardgames.engine;

import cn.salasasa.boardgames.engine.chess.ChessEngine;
import cn.salasasa.boardgames.engine.go.GoGomokuEngine;
import cn.salasasa.boardgames.engine.shogi.ShogiEngine;
import cn.salasasa.boardgames.engine.xiangqi.XiangqiEngine;

import java.util.List;

public interface BoardGameEngine {
    BoardGameType type();

    BoardState snapshot();

    List<BoardMove> legalMovesFrom(int x, int y);

    List<BoardMove> legalDrops(int pieceType);

    default boolean canPromote(int fromX, int fromY, int toX, int toY) {
        return false;
    }

    default boolean mustPromote(int fromX, int fromY, int toX, int toY) {
        return false;
    }

    default List<String> moveHistory() {
        return List.of();
    }

    boolean applyMove(BoardMove move);

    boolean undo();

    void resign(int side);

    void reset();

    String serialize();

    void deserialize(String data);

    static BoardGameEngine create(BoardGameType type) {
        return switch (type) {
            case SHOGI -> new ShogiEngine();
            case XIANGQI -> new XiangqiEngine();
            case CHESS -> new ChessEngine();
            case GO_19, GO_13, GO_9, GOMOKU, GOMOKU_LEGACY -> new GoGomokuEngine(type);
        };
    }
}
