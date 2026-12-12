package cn.salasasa.boardgames.engine;

import cn.salasasa.boardgames.engine.chess.ChessEngine;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ChessEngineTest {
    @Test
    void initialPositionMatchesReferenceLegalMoveCounts() {
        ChessEngine chess = new ChessEngine();
        assertEquals(20, perft(chess, 1));
        assertEquals(400, perft(chess, 2));
        assertEquals(8902, perft(chess, 3));
        assertEquals(0, chess.snapshot().moveCount);
    }

    @Test
    void kingsideCastlingMovesBothPiecesAndSurvivesSaveAndUndo() {
        ChessEngine chess = new ChessEngine();
        play(chess, "e2e4", "e7e5", "g1f3", "b8c6", "f1c4", "g8f6", "e1g1");
        assertEquals(ChessEngine.KING, chess.snapshot().pieceAt(6, 7));
        assertEquals(ChessEngine.ROOK, chess.snapshot().pieceAt(5, 7));
        assertEquals(0, chess.snapshot().pieceAt(7, 7));
        ChessEngine restored = new ChessEngine();
        restored.deserialize(chess.serialize());
        assertEquals(chess.moveHistory(), restored.moveHistory());
        assertTrue(restored.undo());
        assertEquals(ChessEngine.KING, restored.snapshot().pieceAt(4, 7));
        assertTrue(restored.applyMove(move("e1g1")));
        assertEquals(chess.serialize(), restored.serialize());
    }

    @Test
    void castlingIntoAnAttackedSquareIsRejected() {
        ChessEngine chess = new ChessEngine();
        play(chess, "e2e4", "e7e6", "g1h3", "f8c5", "f1e2", "a7a6", "f2f4", "a6a5",
                "f4f5", "a5a4");
        assertFalse(chess.snapshot().inCheck);
        assertFalse(chess.applyMove(move("e1g1")));
    }

    @Test
    void enPassantOnlyWorksImmediatelyAndRemovesThePassedPawn() {
        ChessEngine chess = new ChessEngine();
        play(chess, "e2e4", "a7a6", "e4e5", "d7d5");
        assertTrue(chess.applyMove(move("e5d6")));
        assertEquals(ChessEngine.PAWN, chess.snapshot().pieceAt(3, 2));
        assertEquals(0, chess.snapshot().pieceAt(3, 3));
        assertTrue(chess.undo());
        play(chess, "h2h3", "h7h6");
        assertFalse(chess.applyMove(move("e5d6")));
    }

    @Test
    void allFourPromotionChoicesRoundTripAndAChoiceIsRequired() {
        ChessEngine chess = new ChessEngine();
        play(chess, "a2a4", "h7h5", "a4a5", "h5h4", "a5a6", "h4h3", "a6b7", "h3g2");
        BoardMove target = move("b7a8");
        assertFalse(chess.applyMove(target));
        for (int kind : ChessEngine.PROMOTIONS) {
            BoardMove promotion = BoardMove.promoteTo(target.fromX, target.fromY, target.toX, target.toY, kind);
            assertEquals(promotion, BoardMove.decode(promotion.encode()));
            assertTrue(chess.applyMove(promotion));
            assertEquals(kind, chess.snapshot().pieceAt(0, 0));
            assertTrue(chess.undo());
        }
        assertNull(BoardMove.decode("M:0,0:1,1:Pbogus"));
        assertEquals(BoardMove.move(1, 2, 3, 4, true), BoardMove.decode("M:1,2:3,4:P"));
    }

    @Test
    void checkmateAndThreefoldClaimsAreDifferentTerminalStates() {
        ChessEngine chess = new ChessEngine();
        play(chess, "f2f3", "e7e5", "g2g4", "d8h4");
        assertEquals(1, chess.snapshot().winner);
        assertTrue(chess.snapshot().inCheck);
        assertEquals("checkmate", chess.snapshot().statusText);
        assertFalse(chess.applyMove(move("a2a3")));
        chess.reset();
        assertFalse(chess.claimDraw());
        for (int i = 0; i < 2; i++) play(chess, "g1f3", "g8f6", "f3g1", "f6g8");
        assertTrue(chess.claimDraw());
        assertEquals(2, chess.snapshot().winner);
        ChessEngine restored = new ChessEngine();
        restored.deserialize(chess.serialize());
        assertEquals("repetition", restored.snapshot().statusText);
        assertTrue(restored.undo());
        assertTrue(restored.canClaimDraw());
    }

    private static long perft(ChessEngine chess, int depth) {
        long nodes = 0;
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 8; x++) {
                var moves = chess.legalMovesFrom(x, y);
                if (depth == 1) {
                    nodes += moves.size();
                } else {
                    for (BoardMove move : moves) {
                        assertTrue(chess.applyMove(move));
                        nodes += perft(chess, depth - 1);
                        assertTrue(chess.undo());
                    }
                }
            }
        }
        return nodes;
    }

    private static void play(ChessEngine chess, String... moves) {
        for (String coordinates : moves) assertTrue(chess.applyMove(move(coordinates)), coordinates);
    }

    private static BoardMove move(String coordinates) {
        return BoardMove.move(coordinates.charAt(0) - 'a', '8' - coordinates.charAt(1),
                coordinates.charAt(2) - 'a', '8' - coordinates.charAt(3));
    }
}
