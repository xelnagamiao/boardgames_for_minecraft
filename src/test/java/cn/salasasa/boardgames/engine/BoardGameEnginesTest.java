package cn.salasasa.boardgames.engine;

import cn.salasasa.boardgames.engine.go.GoGomokuEngine;
import cn.salasasa.boardgames.engine.shogi.ShogiEngine;
import cn.salasasa.boardgames.engine.xiangqi.XiangqiEngine;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BoardGameEnginesTest {
    @Test
    void xiangqiHorseCanMoveAgainAfterCapturingCannonAndOpponentReply() {
        var engine = new XiangqiEngine();
        var opening = List.of(
                BoardMove.move(2, 6, 2, 5), BoardMove.move(1, 2, 1, 5),
                BoardMove.move(1, 9, 2, 7), BoardMove.move(8, 3, 8, 4),
                BoardMove.move(2, 7, 1, 5), BoardMove.move(8, 4, 8, 5));
        for (var move : opening) assertTrue(engine.applyMove(move), move.toString());
        var received = new XiangqiEngine();
        received.deserialize(engine.serialize());
        var repeatHorse = BoardMove.move(1, 5, 2, 7);
        assertEquals(XiangqiEngine.HORSE, received.snapshot().pieceAt(1, 5));
        assertTrue(received.legalMovesFrom(1, 5).contains(repeatHorse));
        assertTrue(engine.applyMove(repeatHorse));
        assertTrue(received.applyMove(repeatHorse));
        assertEquals(engine.serialize(), received.serialize());
    }

    @Test
    void gomokuFiveInARowWinsAndUndoRestores() {
        GoGomokuEngine engine = new GoGomokuEngine(BoardGameType.GOMOKU);
        assertEquals(15, engine.type().width);
        assertEquals(15, engine.type().height);
        assertFalse(engine.applyMove(BoardMove.place(15, 14)));
        for (int i = 0; i < 4; i++) {
            assertTrue(engine.applyMove(BoardMove.place(3 + i, 7)));
            assertTrue(engine.applyMove(BoardMove.place(3 + i, 8)));
        }
        assertEquals(-1, engine.snapshot().winner);
        assertTrue(engine.applyMove(BoardMove.place(7, 7)));
        assertEquals(0, engine.snapshot().winner);
        assertFalse(engine.applyMove(BoardMove.place(0, 0)));
        assertTrue(engine.undo());
        assertEquals(-1, engine.snapshot().winner);
        assertEquals(0, engine.snapshot().turn);
    }

    @Test
    void gomokuLegacyPositionKeepsItsOuterStones() {
        var old = new GoGomokuEngine(BoardGameType.GOMOKU_LEGACY);
        assertFalse(GoGomokuEngine.isLegacyGomokuMatch(old.serialize()));
        assertTrue(old.applyMove(BoardMove.place(18, 18)));
        assertTrue(GoGomokuEngine.isLegacyGomokuMatch(old.serialize()));
        var reloaded = new GoGomokuEngine(BoardGameType.GOMOKU_LEGACY);
        reloaded.deserialize(old.serialize());
        assertEquals(1, reloaded.snapshot().pieceAt(18, 18));
    }

    @Test
    void nigiriAwardsBlackForCorrectParityAtEitherSeat() {
        for (int count = 1; count <= 10; count++) {
            for (int seat = 0; seat < 2; seat++) {
                boolean odd = count % 2 != 0;
                assertEquals(new OpeningDraw(seat, count), OpeningDraw.nigiriForGuesser(count, odd, seat));
                assertEquals(new OpeningDraw(1 - seat, count), OpeningDraw.nigiriForGuesser(count, !odd, seat));
            }
        }
        assertThrows(IllegalArgumentException.class, () -> OpeningDraw.nigiri(0, false));
        assertThrows(IllegalArgumentException.class, () -> OpeningDraw.nigiri(11, true));
    }

    @Test
    void firstPlayerDrawUsesGuessAndMajorityOfFivePawns() {
        assertEquals(1, OpeningDraw.nigiri(7, true).firstSeat());
        assertEquals(1, OpeningDraw.nigiri(8, false).firstSeat());
        assertEquals(0, OpeningDraw.nigiri(8, true).firstSeat());
        assertEquals(1, OpeningDraw.nigiriForGuesser(7, true, 1).firstSeat());
        assertEquals(0, OpeningDraw.nigiriForGuesser(7, true, 0).firstSeat());
        assertEquals(0, OpeningDraw.nigiriForGuesser(8, true, 1).firstSeat());
        assertEquals(1, OpeningDraw.nigiriForGuesser(8, true, 0).firstSeat());
        for (int mask = 0; mask < 32; mask++) {
            int faces = mask;
            var draw = OpeningDraw.toss(BoardGameType.SHOGI, new java.util.Random(0) {
                @Override public int nextInt(int bound) { return faces; }
            });
            assertEquals(mask, draw.faces());
            assertEquals(Integer.bitCount(mask) >= 3 ? 0 : 1, draw.firstSeat());
        }
    }

    @Test
    void goCaptureSuicideAndKoRules() {
        GoGomokuEngine go = new GoGomokuEngine(BoardGameType.GO_9);
        // Surround (1,0) white stone with black at (0,0), (2,0), (1,1)
        assertTrue(go.applyMove(BoardMove.place(0, 0))); // B
        assertTrue(go.applyMove(BoardMove.place(1, 0))); // W
        assertTrue(go.applyMove(BoardMove.place(2, 0))); // B
        assertTrue(go.applyMove(BoardMove.place(8, 8))); // W elsewhere
        assertTrue(go.applyMove(BoardMove.place(1, 1))); // B captures W at (1,0)
        assertEquals(0, go.snapshot().pieceAt(1, 0));
        assertEquals(1, go.snapshot().captured0);
        // White playing at (1,0) is suicide -> rejected
        assertFalse(go.applyMove(BoardMove.place(1, 0)));
        // Consecutive passes enter interactive scoring mode until confirmed
        assertTrue(go.applyMove(BoardMove.pass()));
        assertTrue(go.applyMove(BoardMove.pass()));
        assertTrue(go.isScoringMode());
        assertEquals(-1, go.snapshot().winner);
        // Toggle dead stone group at (8,8), confirm by both sides -> winner finalized
        assertTrue(go.toggleDeadGroup(8, 8));
        assertTrue(go.isDeadMark(8, 8));
        assertTrue(go.confirmScoring(0, true));
        assertEquals(-1, go.snapshot().winner);
        assertTrue(go.confirmScoring(1, true));
        assertTrue(go.snapshot().winner == 0 || go.snapshot().winner == 1);
    }

    @Test
    void xiangqiHorseBlockCannonCaptureAndSerialization() {
        XiangqiEngine xq = new XiangqiEngine();
        // Initial red horse at (1,9) can jump to (0,7) and (2,7), not blocked
        List<BoardMove> horseMoves = xq.legalMovesFrom(1, 9);
        assertEquals(2, horseMoves.size());
        // Red cannon at (1,7) jumps over (1,2) black cannon? No, (1,2) is screen? Wait: (1,7)->(1,2) has no piece between!
        // Red cannon at (1,7) can capture black horse at (1,0) by jumping over black cannon at (1,2)
        assertTrue(xq.applyMove(BoardMove.move(1, 7, 1, 0)));
        assertEquals(XiangqiEngine.CANNON, xq.snapshot().pieceAt(1, 0));
        assertEquals(1, xq.moveHistory().size());
        assertTrue(xq.moveHistory().get(0).contains("炮八进七"));
        String saved = xq.serialize();
        XiangqiEngine restored = new XiangqiEngine();
        restored.deserialize(saved);
        assertEquals(XiangqiEngine.CANNON, restored.snapshot().pieceAt(1, 0));
        assertEquals(1, restored.snapshot().turn);
        assertEquals(1, restored.moveHistory().size());
        assertTrue(xq.undo());
        assertTrue(xq.moveHistory().isEmpty());
    }

    @Test
    void shogiCaptureDropNifuAndPromotion() {
        ShogiEngine shogi = new ShogiEngine();
        // 7g-7f (2,6 -> 2,5) and 3c-3d (6,2 -> 6,3)
        assertTrue(shogi.applyMove(BoardMove.move(2, 6, 2, 5, false)));
        assertTrue(shogi.applyMove(BoardMove.move(6, 2, 6, 3, false)));
        // Sente bishop at (1,7) captures Gote bishop at (7,1) with promotion!
        assertTrue(shogi.canPromote(1, 7, 7, 1));
        assertTrue(shogi.applyMove(BoardMove.move(1, 7, 7, 1, true)));
        assertEquals(ShogiEngine.BISHOP + ShogiEngine.PROMOTE_OFFSET, shogi.snapshot().pieceAt(7, 1));
        assertEquals(1, shogi.snapshot().hand0[ShogiEngine.BISHOP]);
        // Gote captures promoted bishop with silver (6,0 -> 7,1)
        assertTrue(shogi.applyMove(BoardMove.move(6, 0, 7, 1, false)));
        assertEquals(1, shogi.snapshot().hand1[ShogiEngine.BISHOP]);
        // Sente drops captured bishop at (4,4)
        assertTrue(shogi.applyMove(BoardMove.drop(ShogiEngine.BISHOP, 4, 4)));
        assertEquals(ShogiEngine.BISHOP, shogi.snapshot().pieceAt(4, 4));
        assertEquals(0, shogi.snapshot().hand0[ShogiEngine.BISHOP]);

        // Round-trip serialization
        String data = shogi.serialize();
        ShogiEngine copy = new ShogiEngine();
        copy.deserialize(data);
        assertEquals(ShogiEngine.BISHOP, copy.snapshot().pieceAt(4, 4));
        assertEquals(1, copy.snapshot().hand1[ShogiEngine.BISHOP]);
    }
}
