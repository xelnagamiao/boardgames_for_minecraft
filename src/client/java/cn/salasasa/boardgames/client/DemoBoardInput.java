package cn.salasasa.boardgames.client;

import cn.salasasa.boardgames.block.DemoBoardTarget;
import cn.salasasa.boardgames.blockentity.DemoBoardBlockEntity;
import cn.salasasa.boardgames.engine.DemoBoardLayout;
import cn.salasasa.boardgames.network.BoardGamePayloads;
import cn.salasasa.boardgames.client.platform.BoardGamesClientPlatform;
import cn.salasasa.boardgames.client.render.RenderCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.HitResult;

public final class DemoBoardInput {
    private static BoardGamePayloads.DemoHeldPayload carried;
    private static Hover hovered;
    private static boolean useClicked;

    public record Hover(DemoBoardBlockEntity board, float x, float y, float radius) {}

    private DemoBoardInput() {}

    public static void tick(Minecraft client) {
        if (!client.options.keyUse.isDown()) useClicked = false;
        if (client.player == null || client.level == null) {
            carried = null;
            hovered = null;
            return;
        }
        if (RenderCompat.getScreen(client) != null || !available(client) || client.player.isShiftKeyDown()
                || client.hitResult != null && client.hitResult.getType() == HitResult.Type.ENTITY) {
            hovered = null;
            return;
        }
        var target = DemoBoardTarget.pick(client.player, client.player.getLookAngle());
        if (target == null || !(client.level.getBlockEntity(target.pos()) instanceof DemoBoardBlockEntity board)) {
            hovered = null;
            return;
        }
        var type = board.getActiveType();
        var cell = DemoBoardLayout.cellAt(type, target.x(), target.y());
        var rackPiece = cell == null ? DemoBoardLayout.rackPieceAt(type, target.x(), target.y()) : null;
        hovered = null;
        if (cell != null && board.pieceAt(cell.column(), cell.row()) != 0) {
            hovered = new Hover(board, DemoBoardLayout.x(type, cell.column()),
                    DemoBoardLayout.y(type, cell.row()), DemoBoardLayout.radius(type));
        } else if (rackPiece != null) {
            hovered = new Hover(board, rackPiece.x(), rackPiece.y(), DemoBoardLayout.rackRadius(type));
        }
    }

    public static void accept(BoardGamePayloads.DemoHeldPayload held) {
        carried = held.code() == 0 ? null : held;
    }

    public static Hover hoveredFor(DemoBoardBlockEntity board) {
        return hovered != null && hovered.board() == board ? hovered : null;
    }

    static void renderHint(GuiGraphics graphics) {
        var client = Minecraft.getInstance();
        if (RenderCompat.getScreen(client) != null || client.player == null || client.level == null) return;
        Component hint = carried != null
                ? Component.translatable("boardgames_for_minecraft.msg.demo_carry")
                : hovered != null ? Component.translatable("boardgames_for_minecraft.msg.demo_pick") : null;
        if (hint == null) return;
        int x = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() - 54;
        int width = client.font.width(hint);
        graphics.fill(x - width / 2 - 5, y - 3, x + width / 2 + 5, y + 13, 0x99000000);
        graphics.drawCenteredString(client.font, hint, x, y, 0xFFF3E4C9);
    }

    public static boolean consumesAttack(Minecraft client) {
        return available(client) && (carried != null || !client.player.isShiftKeyDown() && aimedAtBoard(client));
    }

    public static boolean click(Minecraft client, boolean left) {
        if (!left && useClicked) return true;
        boolean intercept = left ? consumesAttack(client) : available(client) && (carried != null || aimedAtBoard(client));
        if (!intercept) return false;
        BoardGamesClientPlatform.get().sendToServer(new BoardGamePayloads.DemoClickPayload(left,
                client.player.getYRot(), client.player.getXRot()));
        if (!left) useClicked = true;
        return true;
    }

    private static boolean available(Minecraft client) {
        return client.player != null && !client.player.isSpectator() && client.player.mayBuild()
                && client.getCameraEntity() == client.player && BoardGamesClientPlatform.get().canSendToServer(
                        //? if >=1.20.5 {
                        BoardGamePayloads.DemoClickPayload.TYPE
                        //?} else {
                        /*BoardGamePayloads.DEMO_CLICK_ID
                        *///?}
                );
    }

    private static boolean aimedAtBoard(Minecraft client) {
        if (client.hitResult != null && client.hitResult.getType() == HitResult.Type.ENTITY) return false;
        return DemoBoardTarget.pick(client.player, client.player.getLookAngle()) != null;
    }
}
