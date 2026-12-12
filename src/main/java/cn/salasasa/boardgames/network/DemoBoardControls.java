package cn.salasasa.boardgames.network;

import cn.salasasa.boardgames.block.DemoBoardTarget;
import cn.salasasa.boardgames.blockentity.DemoBoardBlockEntity;
import cn.salasasa.boardgames.engine.DemoBoardLayout;
import cn.salasasa.boardgames.engine.DemoBoardLayout.Cell;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Validates world-space clicks and keeps each player's carried piece server-side. */
public final class DemoBoardControls {
    private record Held(DemoBoardBlockEntity board, int revision, int code, Cell origin) {}
    private static final Map<UUID, Held> HELD = new HashMap<>();

    private DemoBoardControls() {}

    public static void register() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            var held = HELD.remove(handler.player.getUUID());
            if (held != null) held.board().cancelCarry(handler.player.getUUID(), held.revision());
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> HELD.entrySet().removeIf(entry -> {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            var held = entry.getValue();
            if (player != null && current(player, held)) return false;
            held.board().cancelCarry(entry.getKey(), held.revision());
            if (player != null) sendHeld(player, null);
            return true;
        }));
        ServerPlayNetworking.registerGlobalReceiver(BoardGamePayloads.DemoClickPayload.TYPE, (click, context) ->
                context.server().execute(() -> click(context.player(), click)));
    }

    private static void click(ServerPlayer player, BoardGamePayloads.DemoClickPayload click) {
        if (player.isSpectator() || !player.mayBuild() || !Float.isFinite(click.yaw())
                || !Float.isFinite(click.pitch()) || Math.abs(click.pitch()) > 90) return;
        UUID id = player.getUUID();
        var held = HELD.get(id);
        if (held != null && !current(player, held)) {
            held.board().cancelCarry(id, held.revision());
            update(player, null);
            return;
        }
        if (!click.left() && held != null) {
            held.board().finishCarry(id, null);
            update(player, null);
            return;
        }
        var target = DemoBoardTarget.pick(player, Vec3.directionFromRotation(click.pitch(), click.yaw()));
        if (target == null || !(player.level().getBlockEntity(target.pos()) instanceof DemoBoardBlockEntity board)) return;
        if (!click.left()) {
            board.cyclePrimaryType();
            return;
        }
        var type = board.getActiveType();
        var cell = DemoBoardLayout.cellAt(type, target.x(), target.y());
        if (held != null) {
            if (held.board() == board && cell != null && board.finishCarry(id, cell)) {
                update(player, null);
            }
            return;
        }
        int rackCode = cell == null ? DemoBoardLayout.rackPiece(type, target.x(), target.y()) : 0;
        int code = board.pickUp(id, cell, rackCode);
        if (code != 0) update(player, new Held(board, board.modeRevision(), code, cell));
    }

    private static boolean current(ServerPlayer player, Held held) {
        var board = held.board();
        var pos = board.getBlockPos();
        return player.isAlive() && player.mayBuild() && !player.isSpectator()
                && board.getLevel() == player.level() && !board.isRemoved() && player.level().isLoaded(pos)
                && board.modeRevision() == held.revision() && player.position().closerThan(Vec3.atCenterOf(pos), 8);
    }

    private static void update(ServerPlayer player, Held held) {
        var id = player.getUUID();
        if (held == null) HELD.remove(id);
        else HELD.put(id, held);
        sendHeld(player, held);
    }

    private static void sendHeld(ServerPlayer player, Held held) {
        if (held == null) {
            ServerPlayNetworking.send(player, new BoardGamePayloads.DemoHeldPayload(BlockPos.ZERO, 0, 0, -1, -1));
        } else {
            var cell = held.origin();
            ServerPlayNetworking.send(player, new BoardGamePayloads.DemoHeldPayload(held.board().getBlockPos(),
                    held.revision(), held.code(), cell == null ? -1 : cell.column(), cell == null ? -1 : cell.row()));
        }
    }
}
