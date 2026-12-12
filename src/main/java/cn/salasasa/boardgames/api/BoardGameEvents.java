package cn.salasasa.boardgames.api;

import cn.salasasa.boardgames.engine.BoardGameType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Extension hook for companion mods (e.g. parlor shop mod) to reward or log finished matches.
 */
public final class BoardGameEvents {
    @FunctionalInterface
    public interface MatchFinishedListener {
        void onMatchFinished(ServerLevel level, BlockPos pos, BoardGameType type, int winnerSide,
                             UUID side0Player, UUID side1Player, String statusText);
    }

    private static final List<MatchFinishedListener> LISTENERS = new CopyOnWriteArrayList<>();

    public static void registerMatchFinished(MatchFinishedListener listener) {
        if (listener != null) LISTENERS.add(listener);
    }

    public static void fireMatchFinished(ServerLevel level, BlockPos pos, BoardGameType type, int winnerSide,
                                         UUID side0Player, UUID side1Player, String statusText) {
        for (MatchFinishedListener listener : LISTENERS) {
            try {
                listener.onMatchFinished(level, pos, type, winnerSide, side0Player, side1Player, statusText);
            } catch (Exception ignored) {
            }
        }
    }
}
