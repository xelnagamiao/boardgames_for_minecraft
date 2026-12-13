package cn.salasasa.boardgames.engine;

import java.util.random.RandomGenerator;

/** The revealed pieces and the physical seat that receives the first-moving colour. */
public record OpeningDraw(int firstSeat, int faces) {
    public static final int REVEAL_TICKS = 68;
    public static final int MAX_NIGIRI = 10;

    public static OpeningDraw nigiri(int whiteCount, boolean guessOdd) {
        if (whiteCount < 1 || whiteCount > MAX_NIGIRI) throw new IllegalArgumentException("Invalid stone count");
        return new OpeningDraw(((whiteCount & 1) != 0) == guessOdd ? 1 : 0, whiteCount);
    }

    public static OpeningDraw nigiriForGuesser(int whiteCount, boolean guessOdd, int guesserSeat) {
        if (guesserSeat < 0 || guesserSeat > 1) throw new IllegalArgumentException("guesserSeat must be 0 or 1");
        OpeningDraw draw = nigiri(whiteCount, guessOdd);
        int firstSeat = draw.firstSeat() == 1 ? guesserSeat : 1 - guesserSeat;
        return new OpeningDraw(firstSeat, draw.faces());
    }

    public static OpeningDraw toss(BoardGameType type, RandomGenerator random) {
        if (type == BoardGameType.SHOGI) {
            int pawns = random.nextInt(32);
            return new OpeningDraw(Integer.bitCount(pawns) >= 3 ? 0 : 1, pawns);
        }
        return new OpeningDraw(random.nextInt(2), 0);
    }
}
