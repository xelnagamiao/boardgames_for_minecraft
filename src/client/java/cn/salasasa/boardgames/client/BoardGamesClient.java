package cn.salasasa.boardgames.client;

import cn.salasasa.boardgames.BoardGamesMod;
import cn.salasasa.boardgames.block.BoardgameFurnitureTableBlock;
import cn.salasasa.boardgames.block.FurnitureLayout;
import cn.salasasa.boardgames.blockentity.BoardGameBlockEntity;
import cn.salasasa.boardgames.client.render.RenderCompat;
import cn.salasasa.boardgames.client.screen.BoardTableScreen;
import cn.salasasa.boardgames.entity.BoardSeatEntity;
import cn.salasasa.boardgames.network.BoardGamePayloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.List;

/**
 * Shared client logic for Fabric & NeoForge:
 * - Ticks the fixed 3D spatial tabletop camera and demo board controls.
 * - Renders crosshair hints and opens the transparent 3D world-space interaction screen.
 */
public final class BoardGamesClient {
    public static final List<ResourceLocation> HELD_MODEL_IDS = List.of(
            BoardGamesMod.id("held/boardgame_table"),
            BoardGamesMod.id("held/chess_table"),
            BoardGamesMod.id("held/go_table"),
            BoardGamesMod.id("held/shogi_table"),
            BoardGamesMod.id("held/xiangqi_table"),
            BoardGamesMod.id("held/demo_board")
    );

    private BoardGamesClient() {}

    public static void onClientTick(Minecraft client) {
        SeatedBoardCamera.tick();
        DemoBoardInput.tick(client);
    }

    public static void onRenderHud(GuiGraphics graphics) {
        DemoBoardInput.renderHint(graphics);
        renderSeatHint(graphics);
    }

    public static void handleOpenBoardScreen(Minecraft client, BoardGamePayloads.OpenBoardScreenPayload payload) {
        RenderCompat.setScreen(client, new BoardTableScreen(payload.pos()));
    }

    public static void handleDemoHeld(BoardGamePayloads.DemoHeldPayload payload) {
        DemoBoardInput.accept(payload);
    }

    private static void renderSeatHint(GuiGraphics graphics) {
        var client = Minecraft.getInstance();
        var player = client.player;
        var level = client.level;
        if (player == null || level == null || RenderCompat.getScreen(client) != null || RenderCompat.isHudHidden(client)
                || player.isPassenger() || player.isSpectator()) return;

        if (client.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof BoardSeatEntity seat) {
            if (!seat.isPersistentSeat() || seat.isVehicle()) return;
            if (seat.isChair() ? !FurnitureLayout.isTable(level, seat.getTablePos())
                    : !(level.getBlockEntity(seat.getTablePos()) instanceof BoardGameBlockEntity)) return;
        } else if (client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && level.getBlockEntity(hit.getBlockPos()) instanceof BoardGameBlockEntity board) {
            if (player.isShiftKeyDown() || board.findSeatOf(player.getUUID()) >= 0) return;
            var tablePos = hit.getBlockPos().below();
            var support = level.getBlockState(tablePos);
            boolean free = false;
            for (int side = 0; side < 2; side++) {
                if (board.getSeatUuid(side) != null) continue;
                if (support.getBlock() instanceof BoardgameFurnitureTableBlock
                        && FurnitureLayout.chairBlocked(level, tablePos,
                        FurnitureLayout.chairSide(support.getValue(BoardgameFurnitureTableBlock.FACING), side))) continue;
                free = true;
                break;
            }
            if (!free) return;
        } else {
            return;
        }

        var hint = Component.translatable("boardgames_for_minecraft.msg.sit_hint");
        int center = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() - 56;
        int w = client.font.width(hint);
        graphics.fill(center - w / 2 - 4, y - 3, center + (w + 1) / 2 + 4, y + 11, 0xB0000000);
        graphics.drawCenteredString(client.font, hint, center, y, 0xFFE7F2DE);
    }
}
