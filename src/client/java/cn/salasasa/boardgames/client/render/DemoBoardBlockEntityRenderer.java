package cn.salasasa.boardgames.client.render;

import cn.salasasa.boardgames.BoardGamesMod;
import cn.salasasa.boardgames.block.DemoBoardBlock;
import cn.salasasa.boardgames.block.DemoBoardTarget;
import cn.salasasa.boardgames.client.DemoBoardInput;
import cn.salasasa.boardgames.engine.DemoBoardLayout;
import cn.salasasa.boardgames.blockentity.DemoBoardBlockEntity;
import cn.salasasa.boardgames.engine.BoardGameType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
//? if <1.21.9 {
import net.minecraft.client.renderer.MultiBufferSource;
//?}
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
//? if >=1.21.9 {
/*import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
*///?}

import static cn.salasasa.boardgames.engine.DemoBoardLayout.*;

/**
 * Renders a light-grain demonstration board with a clean rear easel and room for complete side racks.
 */
//? if >=1.21.9 {
/*public class DemoBoardBlockEntityRenderer implements BlockEntityRenderer<DemoBoardBlockEntity, DemoBoardBlockEntityRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        DemoBoardBlockEntity be;
        float partialTick;
    }
*///?} else {
public class DemoBoardBlockEntityRenderer implements BlockEntityRenderer<DemoBoardBlockEntity> {
//?}
    private static final ResourceLocation WHITE_TEX = BoardGamesMod.id("textures/misc/white.png");
    private static final ResourceLocation SHOGI_BOARD_TEX = BoardGamesMod.id("textures/shogi/shogi_board.png");
    private static final ResourceLocation KOMA_SIDE_TEX = BoardGamesMod.id("textures/shogi/koma_wood_side.png");
    private static final ResourceLocation GO_BOARD_19_TEX = BoardGamesMod.id("textures/go/go_board_19.png");
    private static final ResourceLocation GO_BOARD_13_TEX = BoardGamesMod.id("textures/go/go_board_13.png");
    private static final ResourceLocation GO_BOARD_9_TEX = BoardGamesMod.id("textures/go/go_board_9.png");
    private static final ResourceLocation XIANGQI_BOARD_TEX = BoardGamesMod.id("textures/xiangqi/xiangqi_board.png");

    private static final float BOARD_HALF_W = 1.00f;

    public DemoBoardBlockEntityRenderer(BlockEntityRendererProvider.Context ctx) {}

    //? if >=1.21.9 {
    /*@Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(DemoBoardBlockEntity be, State state, float partialTick,
                                   Vec3 cameraPos, @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        state.be = be;
        state.partialTick = partialTick;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState cameraState) {
        if (state.be == null) return;
        var buffers = new SubmitBufferSource();
        renderBoard(state.be, state.partialTick, poseStack, buffers, state.lightCoords, OverlayTexture.NO_OVERLAY);
        buffers.flush(collector);
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }
    *///?} else {
    @Override
    public void render(DemoBoardBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        renderBoard(be, partialTick, poseStack, buffers::getBuffer, packedLight, packedOverlay);
    }

    @Override
    public boolean shouldRenderOffScreen(DemoBoardBlockEntity be) {
        return true;
    }
    //?}

    private void renderBoard(DemoBoardBlockEntity be, float partialTick, PoseStack poseStack,
                             RenderBuffers buffers, int packedLight, int packedOverlay) {
        BoardGameType type = be.getActiveType();
        int[][] board = be.getActiveBoard();
        Direction facing = be.getBlockState().getValue(DemoBoardBlock.FACING);

        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        float rotY = switch (facing) {
            case SOUTH -> 0f;
            case WEST -> -90f;
            case NORTH -> 180f;
            case EAST -> 90f;
            default -> 0f;
        };
        poseStack.mulPose(Axis.YP.rotationDegrees(rotY));
        Matrix4f mat = poseStack.last().pose();

        // Pale timber back panel, without a front ledge or dark side panels.
        VertexConsumer wood = buffers.getBuffer(RenderCompat.entitySolid(KOMA_SIDE_TEX));
        int panelColor = 0xFFD7BD96;
        int panelSide = 0xFFC5A77C;
        int standColor = 0xFFC9AC80;
        int standSide = 0xFFB99A6C;
        drawBox(wood, mat, -PANEL_HALF_W, PANEL_BOTTOM, PANEL_BACK, PANEL_HALF_W, PANEL_TOP, PANEL_FRONT,
                panelColor, panelSide, packedLight);
        for (float center : new float[] {-POST_X, POST_X}) {
            float left = center - POST_HALF_WIDTH, right = center + POST_HALF_WIDTH;
            drawBox(wood, mat, left, 0, POST_BACK, right, POST_TOP, POST_FRONT,
                    standColor, standSide, packedLight);
            drawBox(wood, mat, left, 0, FOOT_BACK, right, FOOT_TOP, POST_BACK,
                    standColor, standSide, packedLight);
            drawBrace(poseStack, wood, center, standColor, standSide, packedLight);
        }
        drawBox(wood, mat, -POST_X, 0.68f, POST_BACK + 0.025f, POST_X, 0.77f, POST_FRONT - 0.025f,
                standColor, standSide, packedLight);

        // 2. Vertical textured board face (+Z front)
        ResourceLocation boardTex = switch (type) {
            case SHOGI -> SHOGI_BOARD_TEX;
            case XIANGQI -> XIANGQI_BOARD_TEX;
            case CHESS -> BoardTableBlockEntityRenderer.CHESS_BOARD_TEX;
            case GO_13 -> GO_BOARD_13_TEX;
            case GO_9 -> GO_BOARD_9_TEX;
            default -> GO_BOARD_19_TEX;
        };
        var boardRenderType = type == BoardGameType.XIANGQI || type.isGoOrGomoku()
                ? XiangqiFaceRenderType.face(boardTex) : RenderCompat.entitySolid(boardTex);
        drawFrontQuad(buffers.getBuffer(boardRenderType), mat, -BOARD_HALF_W, BOTTOM, BOARD_HALF_W, TOP,
                FACE_Z, 0f, 0f, 1f, 1f, 0xFFFFFFFF, packedLight);
        if (type == BoardGameType.XIANGQI) {
            drawFrontQuad(buffers.getBuffer(XiangqiFaceRenderType.boardGrain()), mat,
                    -BOARD_HALF_W, BOTTOM, BOARD_HALF_W, TOP, FACE_Z + 0.0004f,
                    0f, 0f, 1f, 1f, 0x46FFF5E8, packedLight);
        }

        var client = Minecraft.getInstance();
        var player = client.player;
        int held = player == null ? 0 : be.visibleCarry(player.getUUID());
        var hover = DemoBoardInput.hoveredFor(be);
        float hoverLift = type == BoardGameType.XIANGQI && held == 0 ? 0.025f : 0;
        int[] rack = DemoBoardLayout.rack(type);
        float rackRadius = DemoBoardLayout.rackRadius(type);
        for (int row = 0; row < rack.length; row++) {
            float y = DemoBoardLayout.rackY(type, row);
            for (int side = 0; side < 2; side++) {
                boolean right = side == 1;
                float x = DemoBoardLayout.rackX(right);
                float lift = hover != null && hover.x() == x && hover.y() == y ? hoverLift : 0;
                piece(poseStack, buffers, type, right ? -rack[row] : rack[row], x, y, rackRadius, lift, packedLight);
            }
        }

        for (int row = 0; row < type.height; row++) {
            for (int col = 0; col < type.width; col++) {
                int code = board[row][col];
                if (code == 0) continue;
                float x = DemoBoardLayout.x(type, col), y = DemoBoardLayout.y(type, row);
                float radius = DemoBoardLayout.radius(type);
                boolean hovered = hover != null && hover.x() == x && hover.y() == y && held == 0;
                piece(poseStack, buffers, type, code, x, y, radius, hovered ? hoverLift : 0, packedLight);
                if (type == BoardGameType.SHOGI) {
                    int color = hovered ? 0xE6FFE09A : code > 0 ? 0xCC3D6489 : 0xCC8A3E3B;
                    drawSquareOutline(buffers.getBuffer(RenderCompat.entityTranslucent(WHITE_TEX)), mat, x, y,
                            radius * 1.17f, FACE_Z + 0.001f, color, packedLight);
                }
            }
        }
        if (hover != null && held == 0 && type.isGoOrGomoku()) {
            drawSquareOutline(buffers.getBuffer(RenderCompat.entityTranslucent(WHITE_TEX)), mat, hover.x(), hover.y(),
                    hover.radius() * 1.10f, FACE_Z + 0.002f, 0xE6FFE09A, packedLight);
        }
        if (held != 0 && RenderCompat.getScreen(client) == null && client.getCameraEntity() == player) {
            var aim = DemoBoardTarget.intersect(be, player.getEyePosition(partialTick), player.getViewVector(partialTick));
            if (aim != null && aim.distance() <= player.blockInteractionRange()) {
                var cell = DemoBoardLayout.cellAt(type, aim.x(), aim.y());
                if (cell != null && be.pieceAt(cell.column(), cell.row()) == 0) {
                    float x = DemoBoardLayout.x(type, cell.column()), y = DemoBoardLayout.y(type, cell.row());
                    var markers = buffers.getBuffer(RenderCompat.entityTranslucent(WHITE_TEX));
                    drawSquareOutline(markers, mat, x, y, DemoBoardLayout.placementOutlineHalf(type),
                            FACE_Z + 0.003f, 0xFF90FFD4, packedLight);
                    piece(poseStack, buffers, type, held, x, y, DemoBoardLayout.radius(type),
                            type.isGoOrGomoku() ? 0.001f : 0.025f, packedLight);
                } else {
                    piece(poseStack, buffers, type, held, (float) aim.x(), (float) aim.y(),
                            DemoBoardLayout.radius(type), 0.075f, packedLight);
                }
            }
        }
        poseStack.popPose();
    }

    private static void drawSquareOutline(VertexConsumer vc, Matrix4f mat, float x, float y,
                                          float half, float z, int color, int light) {
        float edge = Math.max(0.005f, half * 0.12f);
        drawFrontQuad(vc, mat, x - half, y - half, x + half, y - half + edge, z,
                0, 0, 1, 1, color, light);
        drawFrontQuad(vc, mat, x - half, y + half - edge, x + half, y + half, z,
                0, 0, 1, 1, color, light);
        drawFrontQuad(vc, mat, x - half, y - half + edge, x - half + edge, y + half - edge, z,
                0, 0, 1, 1, color, light);
        drawFrontQuad(vc, mat, x + half - edge, y - half + edge, x + half, y + half - edge, z,
                0, 0, 1, 1, color, light);
    }

    private static void piece(PoseStack pose, RenderBuffers buffers, BoardGameType type, int code,
                              float x, float y, float radius, float lift, int light) {
        pose.pushPose();
        pose.translate(x, y, DemoBoardLayout.FACE_Z + lift);
        pose.mulPose(Axis.XP.rotationDegrees(90));
        if (type.isGoOrGomoku()) {
            BoardTableBlockEntityRenderer.drawMagneticGoStone(buffers, pose.last().pose(), code, radius, light);
        } else {
            BoardTableBlockEntityRenderer.drawDisplayPiece(buffers, pose.last().pose(), type, code, radius, light);
        }
        pose.popPose();
    }

    private static void drawBrace(PoseStack pose, VertexConsumer wood, float center, int top, int side, int light) {
        float rise = BRACE_TOP_Y - BRACE_BOTTOM_Y, run = BRACE_TOP_Z - BRACE_BOTTOM_Z;
        pose.pushPose();
        pose.translate(center, BRACE_BOTTOM_Y, BRACE_BOTTOM_Z);
        pose.mulPose(Axis.XP.rotation((float) Math.atan2(run, rise)));
        drawBox(wood, pose.last().pose(), -POST_HALF_WIDTH, 0, -BRACE_HALF_DEPTH,
                POST_HALF_WIDTH, (float) Math.hypot(rise, run), BRACE_HALF_DEPTH, top, side, light);
        pose.popPose();
    }

    private static void drawFrontQuad(VertexConsumer vc, Matrix4f mat,
                                      float x0, float y0, float x1, float y1, float z,
                                      float u0, float v0, float u1, float v1, int argb, int light) {
        int a = (argb >>> 24) & 0xFF, r = (argb >>> 16) & 0xFF, g = (argb >>> 8) & 0xFF, b = argb & 0xFF;
        vc.addVertex(mat, x0, y0, z).setColor(r, g, b, a).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, 1);
        vc.addVertex(mat, x1, y0, z).setColor(r, g, b, a).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, 1);
        vc.addVertex(mat, x1, y1, z).setColor(r, g, b, a).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, 1);
        vc.addVertex(mat, x0, y1, z).setColor(r, g, b, a).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, 1);
    }

    private static void drawBox(VertexConsumer vc, Matrix4f mat,
                                float x0, float y0, float z0, float x1, float y1, float z1,
                                int topArgb, int sideArgb, int light) {
        int a = (topArgb >>> 24) & 0xFF, r = (topArgb >>> 16) & 0xFF, g = (topArgb >>> 8) & 0xFF, b = topArgb & 0xFF;
        // Top
        vc.addVertex(mat, x0, y1, z1).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        vc.addVertex(mat, x1, y1, z0).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        vc.addVertex(mat, x0, y1, z0).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        // Bottom
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, -1, 0);
        vc.addVertex(mat, x1, y0, z0).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, -1, 0);
        vc.addVertex(mat, x1, y0, z1).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, -1, 0);
        vc.addVertex(mat, x0, y0, z1).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, -1, 0);
        // Sides
        drawFrontQuad(vc, mat, x0, y0, x1, y1, z1, 0, 0, 1, 1, sideArgb, light);
        int sa = (sideArgb >>> 24) & 0xFF, sr = (sideArgb >>> 16) & 0xFF, sg = (sideArgb >>> 8) & 0xFF, sb = sideArgb & 0xFF;
        // Back (-Z)
        vc.addVertex(mat, x1, y0, z0).setColor(sr, sg, sb, sa).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, -1);
        vc.addVertex(mat, x0, y0, z0).setColor(sr, sg, sb, sa).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, -1);
        vc.addVertex(mat, x0, y1, z0).setColor(sr, sg, sb, sa).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, -1);
        vc.addVertex(mat, x1, y1, z0).setColor(sr, sg, sb, sa).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 0, -1);
        // Right (+X)
        vc.addVertex(mat, x1, y0, z1).setColor(sr, sg, sb, sa).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(1, 0, 0);
        vc.addVertex(mat, x1, y0, z0).setColor(sr, sg, sb, sa).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(1, 0, 0);
        vc.addVertex(mat, x1, y1, z0).setColor(sr, sg, sb, sa).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(1, 0, 0);
        vc.addVertex(mat, x1, y1, z1).setColor(sr, sg, sb, sa).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(1, 0, 0);
        // Left (-X)
        vc.addVertex(mat, x0, y0, z0).setColor(sr, sg, sb, sa).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(-1, 0, 0);
        vc.addVertex(mat, x0, y0, z1).setColor(sr, sg, sb, sa).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(-1, 0, 0);
        vc.addVertex(mat, x0, y1, z1).setColor(sr, sg, sb, sa).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(-1, 0, 0);
        vc.addVertex(mat, x0, y1, z0).setColor(sr, sg, sb, sa).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(-1, 0, 0);
    }

    @Override
    public int getViewDistance() {
        return 64;
    }
}
