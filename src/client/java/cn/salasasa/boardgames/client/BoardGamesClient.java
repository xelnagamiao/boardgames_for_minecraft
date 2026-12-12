package cn.salasasa.boardgames.client;

import cn.salasasa.boardgames.BoardGamesMod;
import cn.salasasa.boardgames.block.BoardgameFurnitureTableBlock;
import cn.salasasa.boardgames.block.FurnitureLayout;
import cn.salasasa.boardgames.blockentity.BoardGameBlockEntity;
import cn.salasasa.boardgames.client.render.BoardTableBlockEntityRenderer;
import cn.salasasa.boardgames.client.render.DemoBoardBlockEntityRenderer;
import cn.salasasa.boardgames.client.render.FurnitureTableRenderer;
import cn.salasasa.boardgames.client.render.ZabutonSeatRenderer;
import cn.salasasa.boardgames.client.screen.BoardTableScreen;
import cn.salasasa.boardgames.entity.BoardSeatEntity;
import cn.salasasa.boardgames.network.BoardGamePayloads;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Client entrypoint:
 * - Registers world-space 3D board renderer and Japanese Zabuton cushion renderer.
 * - Ticks the fixed 3D spatial tabletop camera (modeled after Salasasa for Minecraft).
 * - Opens the transparent 3D world-space interaction screen (all 2D board views removed).
 */
public final class BoardGamesClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ModelLoadingPlugin.register(context -> context.addModels(
                BoardGamesMod.id("held/boardgame_table"),
                BoardGamesMod.id("held/chess_table"),
                BoardGamesMod.id("held/go_table"),
                BoardGamesMod.id("held/shogi_table"),
                BoardGamesMod.id("held/xiangqi_table"),
                BoardGamesMod.id("held/demo_board")));
        BlockEntityRenderers.register(BoardGamesMod.BOARD_TABLE_BE, BoardTableBlockEntityRenderer::new);
        BlockEntityRenderers.register(BoardGamesMod.DEMO_BOARD_BE, DemoBoardBlockEntityRenderer::new);
        BlockEntityRenderers.register(BoardGamesMod.FURNITURE_TABLE_BE, FurnitureTableRenderer::new);
        EntityRendererRegistry.register(BoardGamesMod.BOARD_SEAT_ENTITY, ZabutonSeatRenderer::new);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            SeatedBoardCamera.tick();
            DemoBoardInput.tick(client);
        });
        HudRenderCallback.EVENT.register((graphics, tickCounter) -> DemoBoardInput.renderHint(graphics));
        HudRenderCallback.EVENT.register((graphics, tickCounter) -> renderSeatHint(graphics));

        ClientPlayNetworking.registerGlobalReceiver(BoardGamePayloads.OpenBoardScreenPayload.TYPE, (payload, context) -> {
            context.client().execute(() -> {
                context.client().setScreen(new BoardTableScreen(payload.pos()));
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(BoardGamePayloads.DemoHeldPayload.TYPE, (payload, context) ->
                context.client().execute(() -> DemoBoardInput.accept(payload)));
    }

    private static void renderSeatHint(GuiGraphics graphics) {
        var client = Minecraft.getInstance();
        var player = client.player;
        var level = client.level;
        if (player == null || level == null || client.screen != null || client.options.hideGui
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
