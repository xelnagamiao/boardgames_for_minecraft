package cn.salasasa.boardgames.client.render;

import cn.salasasa.boardgames.BoardGamesMod;
import cn.salasasa.boardgames.block.BoardTableBlock;
import cn.salasasa.boardgames.blockentity.BoardGameBlockEntity;
import cn.salasasa.boardgames.client.ClientBoardSelection;
import cn.salasasa.boardgames.client.SeatedBoardCamera;
import cn.salasasa.boardgames.engine.BoardGameEngine;
import cn.salasasa.boardgames.engine.BoardGameType;
import cn.salasasa.boardgames.engine.BoardMove;
import cn.salasasa.boardgames.engine.BoardState;
import cn.salasasa.boardgames.engine.OpeningDraw;
import cn.salasasa.boardgames.engine.go.GoGomokuEngine;
import cn.salasasa.boardgames.engine.shogi.ShogiEngine;
import cn.salasasa.boardgames.engine.chess.ChessEngine;
import cn.salasasa.boardgames.engine.xiangqi.XiangqiEngine;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
//? if <1.21.9 {
import net.minecraft.client.renderer.MultiBufferSource;
//?}
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.client.Minecraft;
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

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.WeakHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Renders the 3D Shogiban with subtle Hon-Kaya wood grain, two authentic wrap-around Komadai (駒台)
 * side tables flush beside the board holding clickable 3D captured pieces,
 * realistically proportioned natural Tsuge-wood Shogi Koma pieces (with textured wood cross-sections,
 * 256x256 carved calligraphy tops, and ZERO colored rings on the piece model — only crisp bottom square frames).
 */
//? if >=1.21.9 {
/*public class BoardTableBlockEntityRenderer implements BlockEntityRenderer<BoardGameBlockEntity, BoardTableBlockEntityRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        BoardGameBlockEntity be;
        float partialTick;
    }
*///?} else {
public class BoardTableBlockEntityRenderer implements BlockEntityRenderer<BoardGameBlockEntity> {
//?}
    private record ShogiMobility(BoardState position, boolean[][] movable) {}
    private final WeakHashMap<BoardGameBlockEntity, ShogiMobility> shogiMobility = new WeakHashMap<>();

    private boolean[][] movableShogi(BoardGameBlockEntity table, BoardState state) {
        var cached = shogiMobility.get(table);
        if (cached != null && cached.position() == state) return cached.movable();
        boolean[][] movable = new boolean[state.height][state.width];
        var engine = table.getEngine();
        for (int y = 0; y < state.height; y++) for (int x = 0; x < state.width; x++) {
            int piece = state.pieceAt(x, y);
            movable[y][x] = piece != 0 && BoardState.ownerOf(piece) == state.turn && !engine.legalMovesFrom(x, y).isEmpty();
        }
        shogiMobility.put(table, new ShogiMobility(state, movable));
        return movable;
    }
    private static final ResourceLocation WHITE_TEX = BoardGamesMod.id("textures/misc/white.png");
    private static final ResourceLocation SHOGI_BOARD_TEX = BoardGamesMod.id("textures/shogi/shogi_board.png");
    static final ResourceLocation CHESS_BOARD_TEX = BoardGamesMod.id("textures/block/chess_board.png");
    private static final ResourceLocation KOMA_SIDE_TEX = BoardGamesMod.id("textures/shogi/koma_wood_side.png");
    private static final ResourceLocation KOMADAI_TEX = BoardGamesMod.id("textures/shogi/komadai_wood.png");
    private static final ResourceLocation GO_BOARD_19_TEX = BoardGamesMod.id("textures/go/go_board_19.png");
    private static final ResourceLocation GO_BOARD_13_TEX = BoardGamesMod.id("textures/go/go_board_13.png");
    private static final ResourceLocation GO_BOARD_9_TEX = BoardGamesMod.id("textures/go/go_board_9.png");
    private static final ResourceLocation GOMOKU_BOARD_15_TEX = BoardGamesMod.id("textures/go/gomoku_board_15.png");
    private static final ResourceLocation XIANGQI_BOARD_TEX = BoardGamesMod.id("textures/xiangqi/xiangqi_board.png");
    private static final Map<String, ResourceLocation> KOMA_TEX_CACHE = new HashMap<>();
    private static final Map<String, ResourceLocation> XIANGQI_TEX_CACHE = new HashMap<>();

    private static final float KOMA_H_TIP = 0.017f;
    private static final float KOMA_H_MID = 0.021f;
    private static final float KOMA_H_BACK = 0.029f;
    private static final float KOMADAI_TOP_Y = -0.004f;

    // Precomputed high-resolution 24-segment biconvex lenticular ("flying saucer" / 蛤碁石 & 那智黒石) Go stone profile
    // Matches Japanese No. 34 tournament proportions: thickness / diameter = 0.43 (half-height h = 0.43 * radius)
    private static final int GO_RADIAL_SEGS = 24;
    private static final int GO_EQUATOR_RING = 4;
    private static final int XIANGQI_SEGMENTS = 48;
    private static final float XIANGQI_FACE_RADIUS = 0.94f;
    // The single engraved ring lies at 83 px from the center of the 256 px cap texture.
    private static final float XIANGQI_GLYPH_UV_RADIUS = 107f / 256f;
    private static final float[] XIANGQI_COS = new float[XIANGQI_SEGMENTS + 1];
    private static final float[] XIANGQI_SIN = new float[XIANGQI_SEGMENTS + 1];
    private static final float GO_HALF_H_RATIO = 0.43f;
    private static final float[] GO_COS = new float[GO_RADIAL_SEGS + 1];
    private static final float[] GO_SIN = new float[GO_RADIAL_SEGS + 1];
    private static final float[] GO_RING_R;
    private static final float[] GO_RING_Y;
    private static final float[] GO_RING_NR;
    private static final float[] GO_RING_NY;

    static {
        for (int i = 0; i <= XIANGQI_SEGMENTS; i++) {
            double angle = i * 2.0 * Math.PI / XIANGQI_SEGMENTS;
            XIANGQI_COS[i] = (float) Math.cos(angle);
            XIANGQI_SIN[i] = (float) Math.sin(angle);
        }
        for (int i = 0; i <= GO_RADIAL_SEGS; i++) {
            double ang = (i * 2.0 * Math.PI) / GO_RADIAL_SEGS;
            GO_COS[i] = (float) Math.cos(ang);
            GO_SIN[i] = (float) Math.sin(ang);
        }
        // Exact intersecting-spheres biconvex lens math for unit radius a = 1.0, half-height h = 0.43
        double h = GO_HALF_H_RATIO;
        double sphR = (1.0 + h * h) / (2.0 * h); // ~1.3778
        double d = sphR - h;                      // ~0.9478

        // 12 latitude rings from bottom pole -> micro-beveled equator -> smooth upper dome -> top pole
        double[] sampleR = {0.0, 0.48, 0.80, 0.96, 1.00, 1.00, 0.96, 0.84, 0.65, 0.42, 0.18, 0.0};
        boolean[] isUpper = {false, false, false, false, false, true, true, true, true, true, true, true};
        int n = sampleR.length;
        GO_RING_R = new float[n];
        GO_RING_Y = new float[n];
        GO_RING_NR = new float[n];
        GO_RING_NY = new float[n];
        for (int k = 0; k < n; k++) {
            double rr = sampleR[k];
            GO_RING_R[k] = (float) rr;
            if (k == 4) {
                // Micro-rounded lower equator edge (prevents razor-sharp aliasing)
                GO_RING_Y[k] = (float) (h - 0.016);
                GO_RING_NR[k] = 0.985f;
                GO_RING_NY[k] = -0.172f;
            } else if (k == 5) {
                // Micro-rounded upper equator edge
                GO_RING_Y[k] = (float) (h + 0.016);
                GO_RING_NR[k] = 0.985f;
                GO_RING_NY[k] = 0.172f;
            } else {
                double capY = Math.sqrt(Math.max(0.0, sphR * sphR - rr * rr)) - d;
                if (isUpper[k]) {
                    GO_RING_Y[k] = (float) (h + capY);
                    GO_RING_NR[k] = (float) (rr / sphR);
                    GO_RING_NY[k] = (float) ((capY + d) / sphR);
                } else {
                    GO_RING_Y[k] = (float) (h - capY);
                    GO_RING_NR[k] = (float) (rr / sphR);
                    GO_RING_NY[k] = (float) (-(capY + d) / sphR);
                }
            }
        }
    }

    private final Font font;

    public BoardTableBlockEntityRenderer(BlockEntityRendererProvider.Context ctx) {
        //? if >=1.21.9 {
        /*this.font = ctx.font();
        *///?} else {
        this.font = ctx.getFont();
        //?}
    }

    public static ResourceLocation getKomaTexture(int piece) {
        String mode = ClientBoardSelection.doubleCharMode ? "d" : "s";
        int code = Math.abs(piece);
        String key = (piece == -ShogiEngine.KING) ? "8g" : String.valueOf(code);
        String cacheKey = mode + "_" + key;
        return KOMA_TEX_CACHE.computeIfAbsent(cacheKey, k ->
                BoardGamesMod.id("textures/shogi/koma_" + k + ".png"));
    }

    public static ResourceLocation getXiangqiPieceTexture(int piece) {
        String key = (piece > 0 ? "r" : "b") + Math.abs(piece);
        return XIANGQI_TEX_CACHE.computeIfAbsent(key, k ->
                BoardGamesMod.id("textures/xiangqi/xq_" + k + ".png"));
    }

    //? if >=1.21.9 {
    /*@Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BoardGameBlockEntity be, State state, float partialTick,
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
    public void render(BoardGameBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        renderBoard(be, partialTick, poseStack, buffers::getBuffer, packedLight, packedOverlay);
    }

    @Override
    public boolean shouldRenderOffScreen(BoardGameBlockEntity be) {
        return be.getGameType() == BoardGameType.SHOGI || be.getGameType().isGoOrGomoku();
    }
    //?}

    private void renderBoard(BoardGameBlockEntity be, float partialTick, PoseStack poseStack,
                             RenderBuffers buffers, int packedLight, int packedOverlay) {
        BoardState state = be.getBoardState();
        BoardGameType type = state.type;
        BoardGameEngine engine = be.getEngine();
        var blockState = be.getBlockState();
        Direction facing = be.boardFacing();
        boolean mounted = blockState.getValue(BoardTableBlock.MOUNTED);
        double distanceSquared = be.getBlockPos().distToCenterSqr(RenderCompat.camPos(RenderCompat.mainCamera(Minecraft.getInstance())));
        double topY = (blockState.getBlock() instanceof BoardTableBlock tb)
                ? tb.getTableTopY(blockState)
                : BoardTableBlock.TABLE_TOP_Y;
        float accessoryFloorY = (float) -(topY + 0.001);

        poseStack.pushPose();
        poseStack.translate(0.5, topY + 0.001, 0.5);
        float rotY = switch (facing) {
            case SOUTH -> 0f;
            case WEST -> -90f;
            case NORTH -> 180f;
            case EAST -> 90f;
            default -> 0f;
        };
        poseStack.mulPose(Axis.YP.rotationDegrees(rotY));
        poseStack.translate(-0.5, 0.0, -0.5);

        Matrix4f mat = poseStack.last().pose();
        float pulse = 0.55f + 0.45f * (float) Math.sin(System.currentTimeMillis() / 320.0);

        // 1. Textured Hon-Kaya Shogiban or larger 1.30x1.30 Goban surface + side tables/bowls
        if (type == BoardGameType.SHOGI) {
            VertexConsumer boardVc = buffers.getBuffer(RenderCompat.entitySolid(SHOGI_BOARD_TEX));
            drawQuadY(boardVc, mat, 0.0625f, 0.0625f, 0.9375f, 0.9375f, 0.0015f, 0xFFFFFFFF, packedLight);

            VertexConsumer komadaiVc = buffers.getBuffer(RenderCompat.entitySolid(KOMADAI_TEX));
            drawWrapKomadaiTable(komadaiVc, mat,
                    ClientBoardSelection.SENTE_KD_X0, ClientBoardSelection.SENTE_KD_Z0,
                    ClientBoardSelection.SENTE_KD_X1, ClientBoardSelection.SENTE_KD_Z1,
                    accessoryFloorY, KOMADAI_TOP_Y, mounted, packedLight);
            drawWrapKomadaiTable(komadaiVc, mat,
                    ClientBoardSelection.GOTE_KD_X0, ClientBoardSelection.GOTE_KD_Z0,
                    ClientBoardSelection.GOTE_KD_X1, ClientBoardSelection.GOTE_KD_Z1,
                    accessoryFloorY, KOMADAI_TOP_Y, mounted, packedLight);
        } else if (type == BoardGameType.CHESS) {
            float edge = (float) BoardTableBlock.CHESS_BOARD_EDGE;
            drawQuadY(buffers.getBuffer(RenderCompat.entitySolid(CHESS_BOARD_TEX)), mat,
                    edge, edge, 1 - edge, 1 - edge, 0.0015f, 0xFFFFFFFF, ChessPieces.displayLight(packedLight));
        } else if (type.isGoOrGomoku()) {
            ResourceLocation goTex = switch (type) {
                case GO_19, GOMOKU_LEGACY -> GO_BOARD_19_TEX;
                case GOMOKU -> GOMOKU_BOARD_15_TEX;
                case GO_13 -> GO_BOARD_13_TEX;
                case GO_9 -> GO_BOARD_9_TEX;
                default -> GO_BOARD_19_TEX;
            };
            VertexConsumer goVc = buffers.getBuffer(RenderCompat.entitySolid(goTex));
            drawQuadY(goVc, mat, -0.15f, -0.15f, 1.15f, 1.15f, 0.0015f, 0xFFFFFFFF, packedLight);

            float bowlX = mounted ? 1.326f : 1.36f;
            boolean detailed = distanceSquared < 64;
            GoBowls.draw(poseStack, buffers, bowlX, accessoryFloorY, 0.96f, true, detailed, packedLight);
            GoBowls.draw(poseStack, buffers, 1 - bowlX, accessoryFloorY, 0.04f, false, detailed, packedLight);
        } else if (type == BoardGameType.XIANGQI) {
            VertexConsumer xqBoardVc = buffers.getBuffer(XiangqiFaceRenderType.face(XIANGQI_BOARD_TEX));
            drawQuadY(xqBoardVc, mat, -0.075f, -0.075f, 1.075f, 1.075f, 0.0015f, 0xFFFFFFFF, packedLight);
            drawQuadY(buffers.getBuffer(XiangqiFaceRenderType.boardGrain()), mat,
                    -0.075f, -0.075f, 1.075f, 1.075f, 0.0019f, 0x46FFF5E8, packedLight);
        }

        if (be.isGuessingFirst() || be.openingElapsed(partialTick) < OpeningDraw.REVEAL_TICKS - 1) {
            drawOpening(be, partialTick, poseStack, buffers, packedLight);
            poseStack.popPose();
            return;
        }

        // 2. Translucent overlay pass (board overlays, active-turn frames, legal paths, hover)
        VertexConsumer vc = buffers.getBuffer(RenderCompat.entityTranslucent(WHITE_TEX));

        float cellHalf = cellHalfSize(type);
        float r = pieceRadius(type);
        int markerLight = type == BoardGameType.CHESS ? ChessPieces.displayLight(packedLight) : packedLight;
        if (type == BoardGameType.SHOGI || type == BoardGameType.CHESS) {
            if (state.lastFromX >= 0 && state.lastFromY >= 0) {
                drawCellQuad(vc, mat, type, state.lastFromX, state.lastFromY, cellHalf, 0.0024f, 0x44FFE082, markerLight);
            }
            if (state.lastToX >= 0 && state.lastToY >= 0) {
                drawCellQuad(vc, mat, type, state.lastToX, state.lastToY, cellHalf, 0.0026f, 0x77FFD54F, markerLight);
            }
            if (state.inCheck && state.winner < 0) {
                int king = type == BoardGameType.SHOGI ? ShogiEngine.KING : ChessEngine.KING;
                int kingCode = state.turn == 0 ? king : -king;
                for (int y = 0; y < state.height; y++) {
                    for (int x = 0; x < state.width; x++) {
                        if (state.pieceAt(x, y) == kingCode) {
                            drawCellQuad(vc, mat, type, x, y, cellHalf, 0.0029f, 0x99E53935, markerLight);
                        }
                    }
                }
            }
            if (ClientBoardSelection.hoverPos != null && ClientBoardSelection.hoverPos.equals(be.getBlockPos())
                    && ClientBoardSelection.hoverX >= 0 && ClientBoardSelection.hoverY >= 0) {
                drawCellQuad(vc, mat, type, ClientBoardSelection.hoverX, ClientBoardSelection.hoverY,
                        cellHalf * 0.86f, 0.0027f, 0x48FFFFFF, markerLight);
            }
        } else if (type == BoardGameType.XIANGQI) {
            // Circular last-move markers
            if (state.lastFromX >= 0 && state.lastFromY >= 0) {
                float fx = (float) ClientBoardSelection.gridToBoardX(type, state.lastFromX);
                float fz = (float) ClientBoardSelection.gridToBoardZ(type, state.lastFromY);
                drawCircleRing(vc, mat, fx, fz, r * 0.45f, r * 0.62f, 0.0023f, 0xAAFFE082, packedLight);
            }
            if (state.lastToX >= 0 && state.lastToY >= 0) {
                float tx = (float) ClientBoardSelection.gridToBoardX(type, state.lastToX);
                float tz = (float) ClientBoardSelection.gridToBoardZ(type, state.lastToY);
                drawCircleRing(vc, mat, tx, tz, r * 1.02f, r * 1.16f, 0.0025f, 0xDDFFD54F, packedLight);
            }
            // Check warning ring around General (将军)
            if (state.inCheck && state.winner < 0) {
                int kingCode = state.turn == 0 ? XiangqiEngine.GENERAL : -XiangqiEngine.GENERAL;
                for (int y = 0; y < state.height; y++) {
                    for (int x = 0; x < state.width; x++) {
                        if (state.pieceAt(x, y) == kingCode) {
                            float kx = (float) ClientBoardSelection.gridToBoardX(type, x);
                            float kz = (float) ClientBoardSelection.gridToBoardZ(type, y);
                            drawCircleRing(vc, mat, kx, kz, r * 1.00f, r * 1.24f, 0.0028f, 0xDDE53935, packedLight);
                        }
                    }
                }
            }
            // Subtle circular hover ring
            if (ClientBoardSelection.hoverPos != null && ClientBoardSelection.hoverPos.equals(be.getBlockPos())
                    && ClientBoardSelection.hoverX >= 0 && ClientBoardSelection.hoverY >= 0) {
                float hx = (float) ClientBoardSelection.gridToBoardX(type, ClientBoardSelection.hoverX);
                float hz = (float) ClientBoardSelection.gridToBoardZ(type, ClientBoardSelection.hoverY);
                drawCircleRing(vc, mat, hx, hz, r * 0.94f, r * 1.10f, 0.0026f, 0x88FFFFFF, packedLight);
            }
        }

        // Active-turn pieces bottom square frame for Shogi
        if (type == BoardGameType.SHOGI && state.winner < 0) {
            boolean[][] movable = movableShogi(be, state);
            int glowAlpha = (int) (135 + 100 * pulse);
            int movableOutline = state.turn == 0
                    ? ((glowAlpha << 24) | 0x4FC3F7)
                    : ((glowAlpha << 24) | 0xFF7070);
            int immovableOutline = state.turn == 0
                    ? 0xCC356DB5   // Soft muted medium-blue for immovable Sente pieces
                    : 0xCCB03A42;  // Soft muted medium-red for immovable Gote pieces
            for (int y = 0; y < state.height; y++) {
                for (int x = 0; x < state.width; x++) {
                    int p = state.pieceAt(x, y);
                    if (p == 0 || BoardState.ownerOf(p) != state.turn) continue;
                    drawCellOutline(vc, mat, type, x, y, cellHalf * 0.96f, 0.0044f, 0.0043f,
                            movable[y][x] ? movableOutline : immovableOutline, packedLight);
                }
            }
        }

        // Selection + legal move / drop path highlights on main 3D board
        boolean isThisBoardSelected = ClientBoardSelection.selectedPos != null
                && ClientBoardSelection.selectedPos.equals(be.getBlockPos());
        if (isThisBoardSelected) {
            if (ClientBoardSelection.selectedX >= 0 && ClientBoardSelection.selectedY >= 0) {
                List<BoardMove> legal = engine.legalMovesFrom(
                        ClientBoardSelection.selectedX, ClientBoardSelection.selectedY);
                Set<Integer> seen = new HashSet<>();
                if (type == BoardGameType.XIANGQI) {
                    for (BoardMove m : legal) {
                        if (!seen.add(m.toY * 32 + m.toX)) continue;
                        float tx = (float) ClientBoardSelection.gridToBoardX(type, m.toX);
                        float tz = (float) ClientBoardSelection.gridToBoardZ(type, m.toY);
                        boolean capture = state.pieceAt(m.toX, m.toY) != 0;
                        if (capture) {
                            drawCircleRing(vc, mat, tx, tz, r * 1.00f, r * 1.22f, 0.0036f, 0xFFFF5252, packedLight);
                        } else {
                            drawCircleRing(vc, mat, tx, tz, 0.0f, r * 0.34f, 0.0035f, 0xDD2E7D32, packedLight);
                            drawCircleRing(vc, mat, tx, tz, r * 0.34f, r * 0.46f, 0.0034f, 0xAA81C784, packedLight);
                        }
                    }
                } else {
                    drawCellQuad(vc, mat, type, ClientBoardSelection.selectedX, ClientBoardSelection.selectedY,
                            cellHalf, 0.0034f, 0xAAFFB300, markerLight);
                    for (BoardMove m : legal) {
                        if (!seen.add(m.toY * 32 + m.toX)) continue;
                        boolean capture = state.pieceAt(m.toX, m.toY) != 0
                                || (type == BoardGameType.CHESS && Math.abs(state.pieceAt(m.fromX, m.fromY)) == ChessEngine.PAWN
                                && m.fromX != m.toX);
                        if (capture) {
                            drawCellQuad(vc, mat, type, m.toX, m.toY, cellHalf, 0.0036f, 0x99E53935, markerLight);
                            drawCellOutline(vc, mat, type, m.toX, m.toY, cellHalf, 0.0052f, 0.0039f, 0xFFFF5252, markerLight);
                        } else {
                            drawCellQuad(vc, mat, type, m.toX, m.toY, cellHalf, 0.0034f, 0x664CAF50, markerLight);
                            drawCellQuad(vc, mat, type, m.toX, m.toY, cellHalf * 0.34f, 0.0040f, 0xEE1B5E20, markerLight);
                        }
                    }
                }
            } else if (ClientBoardSelection.selectedDropPiece > 0 && type == BoardGameType.SHOGI) {
                List<BoardMove> drops = engine.legalDrops(ClientBoardSelection.selectedDropPiece);
                int dropFill = state.turn == 0 ? 0x6629B6F6 : 0x66EF5350;
                int dropDot = state.turn == 0 ? 0xEE01579B : 0xEEB71C1C;
                for (BoardMove d : drops) {
                    drawCellQuad(vc, mat, type, d.toX, d.toY, cellHalf, 0.0034f, dropFill, packedLight);
                    drawCellQuad(vc, mat, type, d.toX, d.toY, cellHalf * 0.32f, 0.0040f, dropDot, packedLight);
                }
            }
        }

        // Xiangqi 3D turned-wood chessmen & Go/Gomoku 3D biconvex lenticular stones
        if (type == BoardGameType.XIANGQI) {
            // 1. Soft 24-segment circular contact shadows under all Xiangqi pieces
            for (int y = 0; y < state.height; y++) {
                for (int x = 0; x < state.width; x++) {
                    if (state.pieceAt(x, y) == 0) continue;
                    float cx = (float) ClientBoardSelection.gridToBoardX(type, x);
                    float cz = (float) ClientBoardSelection.gridToBoardZ(type, y);
                    boolean lifted = ClientBoardSelection.isSelected(be.getBlockPos(), x, y);
                    drawGoStoneContactShadow(vc, mat, cx, cz, r * (lifted ? 1.06f : 1.00f), lifted ? 0.55f : 0.95f, packedLight);
                }
            }
            // 2. Opaque 3D turned-wood cylindrical beveled piece bodies
            VertexConsumer xqSolidVc = buffers.getBuffer(RenderCompat.entitySolid(WHITE_TEX));
            for (int y = 0; y < state.height; y++) {
                for (int x = 0; x < state.width; x++) {
                    int piece = state.pieceAt(x, y);
                    if (piece == 0) continue;
                    float cx = (float) ClientBoardSelection.gridToBoardX(type, x);
                    float cz = (float) ClientBoardSelection.gridToBoardZ(type, y);
                    boolean lifted = ClientBoardSelection.isSelected(be.getBlockPos(), x, y);
                    float yBase = ClientBoardSelection.roundPieceBase(type, lifted);
                    drawXiangqiPiece3DBody(xqSolidVc, mat, cx, cz, r, yBase, ClientBoardSelection.XIANGQI_THICKNESS, piece > 0, packedLight);
                }
            }
            // 3. Carved 256x256 KaiTi calligraphy wooden tops (facing each player's seat!)
            for (int y = 0; y < state.height; y++) {
                for (int x = 0; x < state.width; x++) {
                    int piece = state.pieceAt(x, y);
                    if (piece == 0) continue;
                    float cx = (float) ClientBoardSelection.gridToBoardX(type, x);
                    float cz = (float) ClientBoardSelection.gridToBoardZ(type, y);
                    boolean lifted = ClientBoardSelection.isSelected(be.getBlockPos(), x, y);
                    float yTop = ClientBoardSelection.roundPieceBase(type, lifted) + ClientBoardSelection.XIANGQI_THICKNESS;
                    VertexConsumer topVc = buffers.getBuffer(XiangqiFaceRenderType.face(getXiangqiPieceTexture(piece)));
                    drawXiangqiPieceTexturedTop(topVc, mat, cx, cz, r, yTop, piece < 0, packedLight);
                }
            }
        } else if (type == BoardGameType.CHESS) {
            VertexConsumer shadows = buffers.getBuffer(RenderCompat.entityTranslucent(ChessPieces.shadowTexture()));
            int chessLight = ChessPieces.displayLight(packedLight);
            for (int y = 0; y < state.height; y++) {
                for (int x = 0; x < state.width; x++) {
                    int code = state.pieceAt(x, y);
                    if (code == 0) continue;
                    float cx = (float) ClientBoardSelection.gridToBoardX(type, x);
                    float cz = (float) ClientBoardSelection.gridToBoardZ(type, y);
                    boolean selected = ClientBoardSelection.isSelected(be.getBlockPos(), x, y);
                    ChessPieces.drawShadow(shadows, mat, code, cx, cz, selected, chessLight);
                }
            }
            VertexConsumer pieces = buffers.getBuffer(RenderCompat.entitySolid(WHITE_TEX));
            for (int y = 0; y < state.height; y++) {
                for (int x = 0; x < state.width; x++) {
                    int code = state.pieceAt(x, y);
                    if (code == 0) continue;
                    float cx = (float) ClientBoardSelection.gridToBoardX(type, x);
                    float cz = (float) ClientBoardSelection.gridToBoardZ(type, y);
                    boolean selected = ClientBoardSelection.isSelected(be.getBlockPos(), x, y);
                    float base = ChessPieces.BASE_Y + (selected ? ChessPieces.SELECTED_LIFT : 0);
                    if (ClientBoardSelection.flatChessPieces) {
                        drawXiangqiPiece3DBody(pieces, mat, cx, cz, ClientBoardSelection.CHESS_DISC_RADIUS,
                                ClientBoardSelection.roundPieceBase(type, selected), ClientBoardSelection.CHESS_DISC_THICKNESS, code > 0, chessLight);
                    } else {
                        ChessPieces.draw(pieces, mat, code, cx, base, cz, chessLight);
                    }
                }
            }
            if (ClientBoardSelection.flatChessPieces) {
                for (int y = 0; y < state.height; y++) {
                    for (int x = 0; x < state.width; x++) {
                        int code = state.pieceAt(x, y);
                        if (code == 0) continue;
                        float cx = (float) ClientBoardSelection.gridToBoardX(type, x);
                        float cz = (float) ClientBoardSelection.gridToBoardZ(type, y);
                        boolean selected = ClientBoardSelection.isSelected(be.getBlockPos(), x, y);
                        float top = ClientBoardSelection.roundPieceBase(type, selected) + ClientBoardSelection.CHESS_DISC_THICKNESS;
                        drawChessDiscFace(buffers, mat, code, cx, cz, ClientBoardSelection.CHESS_DISC_RADIUS, top, chessLight,
                                SeatedBoardCamera.isViewingFromSecondSide(be.getBlockPos())
                                        ^ (be.physicalSeatFor(0) == 1));
                    }
                }
            }
        } else if (type.isGoOrGomoku()) {
            GoGomokuEngine go = (engine instanceof GoGomokuEngine g) ? g : null;
            boolean scoring = go != null && go.isScoringMode();
            boolean showTerritory = go != null && type.isGoFamily() && (scoring || ClientBoardSelection.goEstimateMode);

            // 1. Territory squares for 形势判断 (Score Estimator) or 数子 (Scoring Phase)
            if (showTerritory) {
                GoGomokuEngine.ScoreSummary sum = go.computeTerritory(!scoring);
                float tr = r * 0.44f;
                for (int y = 0; y < state.height; y++) {
                    for (int x = 0; x < state.width; x++) {
                        int t = sum.territory()[y][x];
                        if (t == 0) continue;
                        float cx = (float) ClientBoardSelection.gridToBoardX(type, x);
                        float cz = (float) ClientBoardSelection.gridToBoardZ(type, y);
                        int col = t > 0 ? 0xCC141820 : 0xDDF8F6EE;
                        drawQuadY(vc, mat, cx - tr, cz - tr, cx + tr, cz + tr, 0.0032f, col, packedLight);
                        if (t < 0) {
                            drawSquareOutline(vc, mat, cx, cz, tr, tr * 0.18f, 0.0035f, 0x99444444, packedLight);
                        }
                    }
                }
            }

            // 2. Soft 24-segment circular contact shadows under all stones (NO square shadow quads!)
            for (int y = 0; distanceSquared < 144 && y < state.height; y++) {
                for (int x = 0; x < state.width; x++) {
                    int piece = state.pieceAt(x, y);
                    if (piece == 0) continue;
                    boolean dead = go != null && go.isDeadMark(x, y);
                    float cx = (float) ClientBoardSelection.gridToBoardX(type, x);
                    float cz = (float) ClientBoardSelection.gridToBoardZ(type, y);
                    float stoneR = piece > 0 ? r : r * 0.986f;
                    drawGoStoneContactShadow(vc, mat, cx, cz, stoneR, dead ? 0.35f : 1.0f, packedLight);
                }
            }

            // 3. Opaque true 3D biconvex lenticular ("flying saucer") Go stones with smooth analytical lighting
            VertexConsumer solidStoneVc = buffers.getBuffer(RenderCompat.entitySolid(WHITE_TEX));
            for (int y = 0; y < state.height; y++) {
                for (int x = 0; x < state.width; x++) {
                    int piece = state.pieceAt(x, y);
                    if (piece == 0) continue;
                    if (go != null && go.isDeadMark(x, y)) continue;
                    float cx = (float) ClientBoardSelection.gridToBoardX(type, x);
                    float cz = (float) ClientBoardSelection.gridToBoardZ(type, y);
                    boolean isBlack = piece > 0;
                    float stoneR = isBlack ? r : r * 0.986f; // Authentic optical sizing (22.2mm vs 21.9mm)
                    drawGoStoneMesh(solidStoneVc, mat, cx, cz, stoneR, isBlack, 255, packedLight,
                            distanceSquared < 36 ? 1 : distanceSquared < 144 ? 2 : 3);
                }
            }

            // 4. Translucent dead stones, 3D ghost hover stone, and crisp circular markers
            VertexConsumer transVc = buffers.getBuffer(RenderCompat.entityTranslucent(WHITE_TEX));
            if (scoring) {
                for (int y = 0; y < state.height; y++) {
                    for (int x = 0; x < state.width; x++) {
                        int piece = state.pieceAt(x, y);
                        if (piece == 0 || !go.isDeadMark(x, y)) continue;
                        float cx = (float) ClientBoardSelection.gridToBoardX(type, x);
                        float cz = (float) ClientBoardSelection.gridToBoardZ(type, y);
                        boolean isBlack = piece > 0;
                        float stoneR = isBlack ? r : r * 0.986f;
                        drawGoStoneBiconvex3D(transVc, mat, cx, cz, stoneR, isBlack, 108, packedLight);
                        float crownY = 0.0022f + stoneR * (GO_HALF_H_RATIO * 2.0f) + 0.0010f;
                        drawCircleRing(transVc, mat, cx, cz, stoneR * 0.32f, stoneR * 0.50f, crownY, 0xFFE53935, packedLight);
                    }
                }
            } else {
                // Translucent 3D biconvex hover ghost preview
                if (state.winner < 0 && ClientBoardSelection.hoverPos != null
                        && ClientBoardSelection.hoverPos.equals(be.getBlockPos())
                        && ClientBoardSelection.hoverX >= 0 && ClientBoardSelection.hoverY >= 0
                        && state.pieceAt(ClientBoardSelection.hoverX, ClientBoardSelection.hoverY) == 0) {
                    float cx = (float) ClientBoardSelection.gridToBoardX(type, ClientBoardSelection.hoverX);
                    float cz = (float) ClientBoardSelection.gridToBoardZ(type, ClientBoardSelection.hoverY);
                    boolean isBlack = state.turn == 0;
                    float stoneR = isBlack ? r : r * 0.986f;
                    drawGoStoneBiconvex3D(transVc, mat, cx, cz, stoneR, isBlack, 118, packedLight);
                }
                // Crisp circular last-move indicator ring on the crown of the last stone
                if (state.lastToX >= 0 && state.lastToY >= 0 && state.pieceAt(state.lastToX, state.lastToY) != 0) {
                    float cx = (float) ClientBoardSelection.gridToBoardX(type, state.lastToX);
                    float cz = (float) ClientBoardSelection.gridToBoardZ(type, state.lastToY);
                    boolean isBlack = state.pieceAt(state.lastToX, state.lastToY) > 0;
                    float stoneR = isBlack ? r : r * 0.986f;
                    float crownY = 0.0022f + stoneR * (GO_HALF_H_RATIO * 2.0f) + 0.0008f;
                    int markCol = isBlack ? 0xECFFFFFF : 0xECD32F2F;
                    drawCircleRing(transVc, mat, cx, cz, stoneR * 0.30f, stoneR * 0.44f, crownY, markCol, packedLight);
                }
            }
        }

        // 3. Shogi 3D pieces (pure natural wood sides + carved calligraphy top — ZERO colored bottom rings!)
        if (type == BoardGameType.SHOGI) {
            VertexConsumer sideVc = buffers.getBuffer(RenderCompat.entitySolid(KOMA_SIDE_TEX));
            for (int y = 0; y < state.height; y++) {
                for (int x = 0; x < state.width; x++) {
                    int piece = state.pieceAt(x, y);
                    if (piece == 0) continue;
                    float cx = (float) ClientBoardSelection.gridToBoardX(type, x);
                    float cz = (float) ClientBoardSelection.gridToBoardZ(type, y);
                    boolean lifted = ClientBoardSelection.isSelected(be.getBlockPos(), x, y);
                    float yBase = lifted ? 0.026f : 0.0038f;
                    drawShogiKomaTexturedSides(sideVc, mat, piece, cx, cz, r * shogiPieceScale(piece), yBase, packedLight);
                }
            }
            for (int y = 0; y < state.height; y++) {
                for (int x = 0; x < state.width; x++) {
                    int piece = state.pieceAt(x, y);
                    if (piece == 0) continue;
                    float cx = (float) ClientBoardSelection.gridToBoardX(type, x);
                    float cz = (float) ClientBoardSelection.gridToBoardZ(type, y);
                    boolean lifted = ClientBoardSelection.isSelected(be.getBlockPos(), x, y);
                    float yBase = lifted ? 0.026f : 0.0038f;
                    VertexConsumer komaVc = buffers.getBuffer(RenderCompat.entityCutoutNoCull(getKomaTexture(piece)));
                    drawShogiKomaTexturedTop(komaVc, mat, piece, cx, cz, r * shogiPieceScale(piece), yBase, packedLight);
                }
            }

            // 4. Captured 3D pieces on both flush Komadai tables (with bottom square frames, hover & lift!)
            renderKomadaiPieces(be, buffers, mat, state, engine, true, pulse, packedLight);
            renderKomadaiPieces(be, buffers, mat, state, engine, false, pulse, packedLight);
        }

        poseStack.popPose();
    }

    /**
     * Authentic Japanese wrap-around Komadai (外包裙板式驹台) sitting nearly flush beside the Shogiban,
     * with a thick wooden top slab, wrap-around side apron, and 4 matching corner feet.
     */
    private void drawWrapKomadaiTable(VertexConsumer vc, Matrix4f mat,
                                      float x0, float z0, float x1, float z1,
                                      float floorY, float topY, boolean mounted, int light) {
        float footH = 0.085f;
        float bodyBot = mounted ? floorY : floorY + footH;
        // Main wrap-around wooden table body (top slab + flush enclosing apron)
        drawBox(vc, mat, x0, bodyBot, z0, x1, topY, z1, 0xFFFFFFFF, 0xFFE5DDD0, light);
        if (mounted) return;

        // 4 short carved corner feet matching the Ashitsuki Shogiban
        float fw = 0.048f;
        float inset = 0.022f;
        drawBox(vc, mat, x0 + inset, floorY, z0 + inset, x0 + inset + fw, bodyBot, z0 + inset + fw, 0xFFD0C4B0, 0xFFC2B49E, light);
        drawBox(vc, mat, x1 - inset - fw, floorY, z0 + inset, x1 - inset, bodyBot, z0 + inset + fw, 0xFFD0C4B0, 0xFFC2B49E, light);
        drawBox(vc, mat, x0 + inset, floorY, z1 - inset - fw, x0 + inset + fw, bodyBot, z1 - inset, 0xFFD0C4B0, 0xFFC2B49E, light);
        drawBox(vc, mat, x1 - inset - fw, floorY, z1 - inset - fw, x1 - inset, bodyBot, z1 - inset, 0xFFD0C4B0, 0xFFC2B49E, light);
    }

    /**
     * Renders captured 3D Shogi pieces laid out flat sequentially (ZERO stacking!) on the square dark-wood Komadai
     * in 3 safe RenderType passes:
     * Pass 1: Bottom square frames (active-turn drop-ready outline, golden selected square, white hover square)
     * Pass 2: Natural Tsuge-wood textured side walls (lifted when selected!)
     * Pass 3: 256x256 carved calligraphy top faces
     */
    private void renderKomadaiPieces(BoardGameBlockEntity be, RenderBuffers buffers, Matrix4f mat,
                                     BoardState state, BoardGameEngine engine, boolean sente, float pulse, int light) {
        int side = sente ? 0 : 1;
        int[] hand = sente ? state.hand0 : state.hand1;
        List<Integer> flat = ClientBoardSelection.flattenHand(hand);
        if (flat.isEmpty()) return;

        int total = flat.size();
        int cols = ClientBoardSelection.komadaiGridCols(total);
        float kr = cols <= 4 ? 0.029f : (cols == 5 ? 0.024f : 0.020f);
        float sqHalf = cols <= 4 ? 0.036f : (cols == 5 ? 0.029f : 0.024f);
        boolean isActiveTurn = (state.winner < 0 && state.turn == side);
        int glowAlpha = (int) (150 + 95 * pulse);
        int droppableOutline = sente ? ((glowAlpha << 24) | 0x4FC3F7) : ((glowAlpha << 24) | 0xFF7070);
        int blockedOutline = sente ? 0xCC356DB5 : 0xCCB03A42;

        // Cache legal drop availability per kind (1..7)
        boolean[] canDropKind = new boolean[ShogiEngine.HAND_SIZE];
        if (isActiveTurn) {
            for (int k = ShogiEngine.PAWN; k <= ShogiEngine.ROOK; k++) {
                if (k < hand.length && hand[k] > 0) {
                    canDropKind[k] = !engine.legalDrops(k).isEmpty();
                }
            }
        }

        // Pass 1: Hover/selection fills inside & below the 4-sided square outline so edges never disappear
        VertexConsumer uiVc = buffers.getBuffer(RenderCompat.entityTranslucent(WHITE_TEX));
        for (int i = 0; i < total; i++) {
            int kind = flat.get(i);
            float[] pos = ClientBoardSelection.komadaiFlatSlotPos(sente, i, total);
            float px = pos[0], pz = pos[1];

            boolean selected = ClientBoardSelection.isDropIndexSelected(be.getBlockPos(), side, i);
            boolean hovered = ClientBoardSelection.isKomadaiIndexHovered(be.getBlockPos(), side, i);

            float innerHalf = sqHalf * 0.86f;
            if (selected) {
                drawQuadY(uiVc, mat, px - innerHalf, pz - innerHalf, px + innerHalf, pz + innerHalf, KOMADAI_TOP_Y + 0.0018f, 0xAAFFB300, light);
            } else if (hovered) {
                drawQuadY(uiVc, mat, px - innerHalf, pz - innerHalf, px + innerHalf, pz + innerHalf, KOMADAI_TOP_Y + 0.0018f, 0x48FFFFFF, light);
            }
            if (isActiveTurn) {
                int col = canDropKind[kind] ? droppableOutline : blockedOutline;
                drawSquareOutline(uiVc, mat, px, pz, sqHalf, 0.0046f, KOMADAI_TOP_Y + 0.0028f, col, light);
            }
        }

        // Pass 2: Textured Tsuge-wood side walls (all pieces sit flat side-by-side, never stacked)
        VertexConsumer sideVc = buffers.getBuffer(RenderCompat.entitySolid(KOMA_SIDE_TEX));
        for (int i = 0; i < total; i++) {
            int kind = flat.get(i);
            float[] pos = ClientBoardSelection.komadaiFlatSlotPos(sente, i, total);
            int signed = sente ? kind : -kind;
            float scaleR = kr * shogiPieceScale(signed);
            boolean selected = ClientBoardSelection.isDropIndexSelected(be.getBlockPos(), side, i);
            float yBase = KOMADAI_TOP_Y + 0.002f + (selected ? 0.020f : 0.0f);
            drawShogiKomaTexturedSides(sideVc, mat, signed, pos[0], pos[1], scaleR, yBase, light);
        }

        // Pass 3: Carved calligraphy top faces
        for (int i = 0; i < total; i++) {
            int kind = flat.get(i);
            float[] pos = ClientBoardSelection.komadaiFlatSlotPos(sente, i, total);
            int signed = sente ? kind : -kind;
            float scaleR = kr * shogiPieceScale(signed);
            boolean selected = ClientBoardSelection.isDropIndexSelected(be.getBlockPos(), side, i);
            float yBase = KOMADAI_TOP_Y + 0.002f + (selected ? 0.020f : 0.0f);
            VertexConsumer topVc = buffers.getBuffer(RenderCompat.entityCutoutNoCull(getKomaTexture(signed)));
            drawShogiKomaTexturedTop(topVc, mat, signed, pos[0], pos[1], scaleR, yBase, light);
        }
    }

    /** Draws all 5 side walls / cross-sections of the 3D Shogi Koma mapped with natural Tsuge wood-grain texture. */
    private static void drawShogiKomaTexturedSides(VertexConsumer vc, Matrix4f mat, int piece,
                                            float cx, float cz, float r, float y0, int light) {
        boolean sente = piece > 0;
        float dir = sente ? -1f : 1f;

        int flankTint = 0xFFFFFFFF;
        int bevelTint = 0xFFEAE2D4;
        int heelTint = 0xFFF2ECE0;

        float tipX = cx;                  float tipZ = cz + dir * r * 1.08f;
        float shLX = cx - r * 0.74f;      float shLZ = cz + dir * r * 0.34f;
        float shRX = cx + r * 0.74f;      float shRZ = cz + dir * r * 0.34f;
        float bkLX = cx - r * 0.88f;      float bkLZ = cz - dir * r * 0.96f;
        float bkRX = cx + r * 0.88f;      float bkRZ = cz - dir * r * 0.96f;

        drawOrientedQuad(vc, mat, shLX, y0, shLZ, tipX, y0, tipZ, tipX, y0 + KOMA_H_TIP, tipZ, shLX, y0 + KOMA_H_MID, shLZ,
                -0.7f, 0, dir * 0.7f, bevelTint, light);
        drawOrientedQuad(vc, mat, tipX, y0, tipZ, shRX, y0, shRZ, shRX, y0 + KOMA_H_MID, shRZ, tipX, y0 + KOMA_H_TIP, tipZ,
                0.7f, 0, dir * 0.7f, bevelTint, light);
        drawOrientedQuad(vc, mat, bkLX, y0, bkLZ, shLX, y0, shLZ, shLX, y0 + KOMA_H_MID, shLZ, bkLX, y0 + KOMA_H_BACK, bkLZ,
                -1, 0, 0, flankTint, light);
        drawOrientedQuad(vc, mat, shRX, y0, shRZ, bkRX, y0, bkRZ, bkRX, y0 + KOMA_H_BACK, bkRZ, shRX, y0 + KOMA_H_MID, shRZ,
                1, 0, 0, flankTint, light);
        drawOrientedQuad(vc, mat, bkRX, y0, bkRZ, bkLX, y0, bkLZ, bkLX, y0 + KOMA_H_BACK, bkLZ, bkRX, y0 + KOMA_H_BACK, bkRZ,
                0, 0, -dir, heelTint, light);
    }

    /** Maps the 256x256 pale Tsuge-wood carved calligraphy PNG directly onto the realistic sloped 3D wedge top. */
    private static void drawShogiKomaTexturedTop(VertexConsumer vc, Matrix4f mat, int piece,
                                          float cx, float cz, float r, float y0, int light) {
        boolean sente = piece > 0;
        float dir = sente ? -1f : 1f;

        float hTip = KOMA_H_TIP + 0.0004f;
        float hMid = KOMA_H_MID + 0.0004f;
        float hBack = KOMA_H_BACK + 0.0004f;

        float tipX = cx;                  float tipZ = cz + dir * r * 1.08f;
        float shLX = cx - r * 0.74f;      float shLZ = cz + dir * r * 0.34f;
        float shRX = cx + r * 0.74f;      float shRZ = cz + dir * r * 0.34f;
        float bkLX = cx - r * 0.88f;      float bkLZ = cz - dir * r * 0.96f;
        float bkRX = cx + r * 0.88f;      float bkRZ = cz - dir * r * 0.96f;

        float uTip = 0.50f, vTip = 0.04f;
        float uShL = sente ? 0.14f : 0.86f, vSh = 0.34f;
        float uShR = sente ? 0.86f : 0.14f;
        float uBkL = sente ? 0.06f : 0.94f, vBk = 0.96f;
        float uBkR = sente ? 0.94f : 0.06f;

        emitTexturedQuad(vc, mat,
                shLX, y0 + hMid, shLZ, uShL, vSh,
                tipX, y0 + hTip, tipZ, uTip, vTip,
                tipX, y0 + hTip, tipZ, uTip, vTip,
                shRX, y0 + hMid, shRZ, uShR, vSh,
                light);
        emitTexturedQuad(vc, mat,
                bkLX, y0 + hBack, bkLZ, uBkL, vBk,
                shLX, y0 + hMid, shLZ, uShL, vSh,
                shRX, y0 + hMid, shRZ, uShR, vSh,
                bkRX, y0 + hBack, bkRZ, uBkR, vBk,
                light);
    }

    private static void emitTexturedQuad(VertexConsumer vc, Matrix4f mat,
                                         float ax, float ay, float az, float au, float av,
                                         float bx, float by, float bz, float bu, float bv,
                                         float cx, float cy, float cz, float cu, float cv,
                                         float dx, float dy, float dz, float du, float dv,
                                         int light) {
        vc.addVertex(mat, ax, ay, az).setColor(255, 255, 255, 255).setUv(au, av).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        vc.addVertex(mat, bx, by, bz).setColor(255, 255, 255, 255).setUv(bu, bv).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        vc.addVertex(mat, cx, cy, cz).setColor(255, 255, 255, 255).setUv(cu, cv).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        vc.addVertex(mat, dx, dy, dz).setColor(255, 255, 255, 255).setUv(du, dv).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
    }

    private static float shogiPieceScale(int piece) {
        int base = ShogiEngine.unpromote(piece);
        return switch (base) {
            case ShogiEngine.KING -> 1.04f;
            case ShogiEngine.ROOK, ShogiEngine.BISHOP -> 1.01f;
            case ShogiEngine.GOLD, ShogiEngine.SILVER -> 0.96f;
            case ShogiEngine.KNIGHT, ShogiEngine.LANCE -> 0.91f;
            default -> 0.86f;
        };
    }

    private void drawCellQuad(VertexConsumer vc, Matrix4f mat, BoardGameType type, int gx, int gy,
                              float half, float y, int argb, int light) {
        float cx = (float) ClientBoardSelection.gridToBoardX(type, gx);
        float cz = (float) ClientBoardSelection.gridToBoardZ(type, gy);
        drawQuadY(vc, mat, cx - half, cz - half, cx + half, cz + half, y, argb, light);
    }

    private void drawCellOutline(VertexConsumer vc, Matrix4f mat, BoardGameType type, int gx, int gy,
                                 float half, float thickness, float y, int argb, int light) {
        float cx = (float) ClientBoardSelection.gridToBoardX(type, gx);
        float cz = (float) ClientBoardSelection.gridToBoardZ(type, gy);
        drawSquareOutline(vc, mat, cx, cz, half, thickness, y, argb, light);
    }

    private void drawSquareOutline(VertexConsumer vc, Matrix4f mat, float cx, float cz,
                                   float half, float thickness, float y, int argb, int light) {
        float x0 = cx - half, x1 = cx + half, z0 = cz - half, z1 = cz + half;
        drawQuadY(vc, mat, x0, z0, x1, z0 + thickness, y, argb, light);
        drawQuadY(vc, mat, x0, z1 - thickness, x1, z1, y, argb, light);
        drawQuadY(vc, mat, x0, z0, x0 + thickness, z1, y, argb, light);
        drawQuadY(vc, mat, x1 - thickness, z0, x1, z1, y, argb, light);
    }

    private static float cellHalfSize(BoardGameType type) {
        float m = (float) ClientBoardSelection.margin(type);
        float span = 1.0f - 2.0f * m;
        if (!type.intersectionGrid) {
            return (span / type.width) * 0.48f;
        }
        return pieceRadius(type) * 1.08f;
    }

    private void drawPieceBox(VertexConsumer vc, Matrix4f mat, BoardGameType type, int piece,
                              float cx, float cz, float r, float y0, float h, int light) {
        int topColor;
        int sideColor;
        if (type.isGoOrGomoku()) {
            if (piece > 0) {
                topColor = 0xFF202226;
                sideColor = 0xFF101114;
            } else {
                topColor = 0xFFF5F5F0;
                sideColor = 0xFFD0CFC8;
            }
        } else {
            topColor = 0xFFF7E4BC;
            sideColor = piece > 0 ? 0xFFB71C1C : 0xFF263238;
        }
        drawBox(vc, mat, cx - r, y0, cz - r, cx + r, y0 + h, cz + r, topColor, sideColor, light);
    }

    private void drawGrid(VertexConsumer vc, Matrix4f mat, BoardGameType type, int light) {
        float m = (float) ClientBoardSelection.margin(type);
        float span = 1.0f - 2.0f * m;
        float lineHalf = type == BoardGameType.GO_19 ? 0.0022f : 0.0028f;
        int lineColor = 0xFF2B2118;
        float y = 0.0022f;

        int cols = type.width;
        int rows = type.height;
        for (int r = 0; r < rows; r++) {
            float z = m + span * r / (rows - 1f);
            drawQuadY(vc, mat, m, z - lineHalf, 1f - m, z + lineHalf, y, lineColor, light);
        }
        for (int c = 0; c < cols; c++) {
            float x = m + span * c / (cols - 1f);
            if (type == BoardGameType.XIANGQI && c > 0 && c < cols - 1) {
                float riverTop = m + span * 4f / (rows - 1f);
                float riverBot = m + span * 5f / (rows - 1f);
                drawQuadY(vc, mat, x - lineHalf, m, x + lineHalf, riverTop, y, lineColor, light);
                drawQuadY(vc, mat, x - lineHalf, riverBot, x + lineHalf, 1f - m, y, lineColor, light);
            } else {
                drawQuadY(vc, mat, x - lineHalf, m, x + lineHalf, 1f - m, y, lineColor, light);
            }
        }
    }

    /** Soft 24-segment circular contact shadow with radial alpha falloff (zero square edges or striping). */
    private void drawGoStoneContactShadow(VertexConsumer vc, Matrix4f mat, float cx, float cz,
                                          float r, float intensity, int light) {
        float sx = cx + r * 0.06f;
        float sz = cz + r * 0.06f;
        float y = 0.0017f;
        float rMid = r * 0.60f;
        float rOut = r * 1.06f;
        int aCenter = (int) (96 * intensity);
        int aMid = (int) (54 * intensity);

        for (int i = 0; i < GO_RADIAL_SEGS; i++) {
            float c0 = GO_COS[i], s0 = GO_SIN[i];
            float c1 = GO_COS[i + 1], s1 = GO_SIN[i + 1];
            // Inner disc (center -> rMid)
            vc.addVertex(mat, sx, y, sz).setColor(0, 0, 0, aCenter).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
            vc.addVertex(mat, sx, y, sz).setColor(0, 0, 0, aCenter).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
            vc.addVertex(mat, sx + c1 * rMid, y, sz + s1 * rMid).setColor(0, 0, 0, aMid).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
            vc.addVertex(mat, sx + c0 * rMid, y, sz + s0 * rMid).setColor(0, 0, 0, aMid).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
            // Soft penumbra ring (rMid -> rOut, fading to 0 alpha)
            vc.addVertex(mat, sx + c0 * rMid, y, sz + s0 * rMid).setColor(0, 0, 0, aMid).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
            vc.addVertex(mat, sx + c1 * rMid, y, sz + s1 * rMid).setColor(0, 0, 0, aMid).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
            vc.addVertex(mat, sx + c1 * rOut, y, sz + s1 * rOut).setColor(0, 0, 0, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
            vc.addVertex(mat, sx + c0 * rOut, y, sz + s0 * rOut).setColor(0, 0, 0, 0).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        }
    }

    /**
     * Renders a true 3D 24-segment biconvex lenticular ("flying saucer") Go stone (Nachiguro slate / Hamaguri clamshell)
     * with exact spherical-cap geometry, micro-beveled equator, and smooth per-vertex Blinn-Phong + Fresnel shading.
     */
    private static void drawGoStoneBiconvex3D(VertexConsumer vc, Matrix4f mat, float cx, float cz, float r,
                                       boolean isBlack, int alpha, int light) {
        drawGoStoneMesh(vc, mat, cx, cz, r, isBlack, alpha, light, 1);
    }

    static void drawGoBowlStone(VertexConsumer vc, Matrix4f mat, float radius, boolean isBlack, int light) {
        drawGoStoneMesh(vc, mat, 0, 0, radius, isBlack, 255, light, 3);
    }

    private static void drawOpening(BoardGameBlockEntity be, float partialTick, PoseStack poses,
                                    RenderBuffers buffers, int light) {
        var type = be.getGameType();
        float age = be.openingElapsed(partialTick);
        if (be.isGuessingFirst()) {
            GoBowls.drawLid(poses, buffers, light);
            return;
        }
        if (type.isGoFamily()) {
            // Use playing dimensions on every board. Reveal in two rows without tossing or scaling.
            var stones = buffers.getBuffer(RenderCompat.entitySolid(WHITE_TEX));
            float radius = pieceRadius(type);
            float spacing = radius * 2.25f;
            for (int i = 0; i < be.openingFaces(); i++) {
                int row = i / 5;
                int inRow = Math.min(5, be.openingFaces() - row * 5);
                float x = .5f + (i % 5 - (inRow - 1) * .5f) * spacing;
                drawGoStoneMesh(stones, poses.last().pose(), x, .5f + (row - .75f) * spacing,
                        radius * .986f, false, 255, light, 1);
            }
            for (int i = 0; i < be.openingGuess(); i++) {
                float x = .5f + (i - (be.openingGuess() - 1) * .5f) * spacing;
                drawGoStoneMesh(stones, poses.last().pose(), x, .5f + 1.75f * spacing, radius, true, 255, light, 1);
            }
            return;
        }
        int count = type == BoardGameType.SHOGI ? 5 : 1;
        for (int i = 0; i < count; i++) {
            float t = Math.clamp((age - i * 1.4f) / 26f, 0f, 1f);
            float x = count == 1 ? 0.5f : 0.5f + (i % 4 - (Math.min(count, 4) - 1) * 0.5f) * 0.14f;
            float z = count <= 4 ? 0.5f : 0.43f + i / 4 * 0.14f;
            poses.pushPose();
            poses.translate(x, Math.sin(t * Math.PI) * 0.26 + (type == BoardGameType.CHESS ? .085 * .215 + .002 : 0), z);
            poses.mulPose(Axis.XP.rotationDegrees(720f * t));
            var matrix = poses.last().pose();
            if (type == BoardGameType.SHOGI) {
                int pawn = (be.openingFaces() & (1 << i)) != 0
                        ? ShogiEngine.PAWN : ShogiEngine.PAWN + ShogiEngine.PROMOTE_OFFSET;
                drawDisplayPiece(buffers, matrix, type, pawn, 0.055f, light);
            } else if (type == BoardGameType.CHESS) {
                float radius = .085f;
                float halfHeight = radius * .215f;
                int face = be.physicalSeatFor(0) == 0 ? ChessEngine.KING : -ChessEngine.KING;
                // Rotate about the mid-plane. Each side has its own outward-facing king.
                poses.translate(0, -halfHeight, 0);
                drawDisplayPiece(buffers, matrix, type, face, radius, light);
                poses.mulPose(Axis.XP.rotationDegrees(180));
                drawChessDiscFace(buffers, poses.last().pose(), -face, 0, 0, radius, 0, light, false);
            } else {
                drawGoStoneMesh(buffers.getBuffer(RenderCompat.entitySolid(WHITE_TEX)), matrix, 0, 0,
                        pieceRadius(type), be.physicalSeatFor(0) == 0, 255, light, 2);
            }
            poses.popPose();
        }
    }

    private static void drawGoStoneMesh(VertexConsumer vc, Matrix4f mat, float cx, float cz, float r,
                                        boolean isBlack, int alpha, int light, int step) {
        drawGoStoneMesh(vc, mat, cx, cz, r, isBlack, alpha, light, step, false);
    }

    static void drawMagneticGoStone(RenderBuffers buffers, Matrix4f mat, int code, float radius, int light) {
        drawGoStoneMesh(buffers.getBuffer(RenderCompat.entitySolid(WHITE_TEX)), mat, 0, 0, radius,
                code > 0, 255, light, 1, true);
    }

    private static void drawGoStoneMesh(VertexConsumer vc, Matrix4f mat, float cx, float cz, float r,
                                        boolean isBlack, int alpha, int light, int step, boolean magnetic) {
        int firstRing = magnetic ? GO_EQUATOR_RING : 0;
        float flatten = magnetic ? 0.52f : 1f;
        float yBase = magnetic ? -GO_RING_Y[firstRing] * r * flatten : 0.0018f;
        int rings = GO_RING_R.length;
        // Key light (upper-left-front), view vector (angled seated camera), and half-vector
        final float lx = -0.422f, ly = 0.804f, lz = -0.422f;
        final float vx = 0.000f, vy = 0.860f, vz = 0.510f;
        final float hx = -0.244f, hy = 0.964f, hz = 0.051f; // normalize(L + V)
        float grainPhase = cx * 19.0f + cz * 13.0f;

        for (int k = firstRing; k < rings - 1; k++) {
            float r0 = GO_RING_R[k] * r;
            float y0 = yBase + GO_RING_Y[k] * r * flatten;
            float nr0 = GO_RING_NR[k];
            float ny0 = GO_RING_NY[k];

            float r1 = GO_RING_R[k + 1] * r;
            float y1 = yBase + GO_RING_Y[k + 1] * r * flatten;
            float nr1 = GO_RING_NR[k + 1];
            float ny1 = GO_RING_NY[k + 1];

            for (int i = 0; i < GO_RADIAL_SEGS; i += step) {
                float c0 = GO_COS[i], s0 = GO_SIN[i];
                float c1 = GO_COS[i + step], s1 = GO_SIN[i + step];

                // Outward CCW winding: p00 -> p01 -> p11 -> p10
                emitGoStoneVertex(vc, mat, cx + c0 * r0, y0, cz + s0 * r0,
                        nr0 * c0, ny0, nr0 * s0, GO_RING_R[k] * c0, GO_RING_R[k] * s0,
                        isBlack, alpha, light, lx, ly, lz, vx, vy, vz, hx, hy, hz, grainPhase);
                emitGoStoneVertex(vc, mat, cx + c0 * r1, y1, cz + s0 * r1,
                        nr1 * c0, ny1, nr1 * s0, GO_RING_R[k + 1] * c0, GO_RING_R[k + 1] * s0,
                        isBlack, alpha, light, lx, ly, lz, vx, vy, vz, hx, hy, hz, grainPhase);
                emitGoStoneVertex(vc, mat, cx + c1 * r1, y1, cz + s1 * r1,
                        nr1 * c1, ny1, nr1 * s1, GO_RING_R[k + 1] * c1, GO_RING_R[k + 1] * s1,
                        isBlack, alpha, light, lx, ly, lz, vx, vy, vz, hx, hy, hz, grainPhase);
                emitGoStoneVertex(vc, mat, cx + c1 * r0, y0, cz + s1 * r0,
                        nr0 * c1, ny0, nr0 * s1, GO_RING_R[k] * c1, GO_RING_R[k] * s1,
                        isBlack, alpha, light, lx, ly, lz, vx, vy, vz, hx, hy, hz, grainPhase);
            }
        }
    }

    private static void emitGoStoneVertex(VertexConsumer vc, Matrix4f mat,
                                          float px, float py, float pz,
                                          float nx, float ny, float nz,
                                          float ux, float uz,
                                          boolean isBlack, int alpha, int light,
                                          float lx, float ly, float lz,
                                          float vx, float vy, float vz,
                                          float hx, float hy, float hz,
                                          float grainPhase) {
        float ndotl = nx * lx + ny * ly + nz * lz;
        float wrap = Math.max(0.0f, (ndotl + 0.35f) / 1.35f);
        float ndoth = Math.max(0.0f, nx * hx + ny * hy + nz * hz);
        float ndotv = Math.max(0.0f, nx * vx + ny * vy + nz * vz);
        float fresnel = (1.0f - ndotv);
        fresnel = fresnel * fresnel * fresnel;
        float bounce = Math.max(0.0f, -ny);

        int cr, cg, cb;
        if (isBlack) {
            // Nachiguro slate: deep matte-satin obsidian with soft cool specular crown & rim definition
            float spec = (float) Math.pow(ndoth, 24.0) * 0.44f;
            float diff = 0.46f + 0.54f * wrap;
            float rf = 24f * diff + 115f * spec + 44f * fresnel * 0.35f + 22f * bounce;
            float gf = 27f * diff + 122f * spec + 50f * fresnel * 0.35f + 16f * bounce;
            float bf = 33f * diff + 134f * spec + 62f * fresnel * 0.35f + 10f * bounce;
            cr = Math.min(255, Math.max(0, (int) rf));
            cg = Math.min(255, Math.max(0, (int) gf));
            cb = Math.min(255, Math.max(0, (int) bf));
        } else {
            // Hamaguri clamshell: warm ivory pearl with delicate Shimame grain, porcelain gloss, and warm underside
            float grain = (float) Math.sin(grainPhase + (ux * 0.82f + uz * 0.57f) * 9.5f) * 0.016f;
            float spec = (float) Math.pow(ndoth, 34.0) * 0.22f;
            float diff = 0.68f + 0.32f * wrap + grain;
            float under = bounce * 0.16f;
            float rf = (246f * diff) * (1f - under) + 196f * under + 255f * spec;
            float gf = (242f * diff) * (1f - under) + 186f * under + 255f * spec;
            float bf = (232f * diff) * (1f - under) + 166f * under + 255f * spec;
            cr = Math.min(255, Math.max(0, (int) rf));
            cg = Math.min(255, Math.max(0, (int) gf));
            cb = Math.min(255, Math.max(0, (int) bf));
        }
        vc.addVertex(mat, px, py, pz)
                .setColor(cr, cg, cb, alpha)
                .setUv(0.5f, 0.5f)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(nx, ny, nz);
    }

    /** Crisp 24-segment circular ring marker on top of a Go stone (last-move or dead-stone indicator). */
    private static void drawCircleRing(VertexConsumer vc, Matrix4f mat, float cx, float cz,
                                float rIn, float rOut, float y, int argb, int light) {
        int a = (argb >>> 24) & 0xFF;
        int cr = (argb >>> 16) & 0xFF;
        int cg = (argb >>> 8) & 0xFF;
        int cb = argb & 0xFF;
        for (int i = 0; i < GO_RADIAL_SEGS; i++) {
            float c0 = GO_COS[i], s0 = GO_SIN[i];
            float c1 = GO_COS[i + 1], s1 = GO_SIN[i + 1];
            vc.addVertex(mat, cx + c0 * rIn, y, cz + s0 * rIn).setColor(cr, cg, cb, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
            vc.addVertex(mat, cx + c1 * rIn, y, cz + s1 * rIn).setColor(cr, cg, cb, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
            vc.addVertex(mat, cx + c1 * rOut, y, cz + s1 * rOut).setColor(cr, cg, cb, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
            vc.addVertex(mat, cx + c0 * rOut, y, cz + s0 * rOut).setColor(cr, cg, cb, a).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        }
    }

    /** Draws a turned wooden Xiangqi piece with a single rounded edge. */
    private static void drawXiangqiPiece3DBody(VertexConsumer vc, Matrix4f mat, float cx, float cz,
                                        float r, float yBase, float h, boolean isRed, int light) {
        // 4-ring lathe profile: bottom micro-bevel -> vertical turned wall -> upper chamfer
        float[] ringR = {r * 0.93f, r, r, r * XIANGQI_FACE_RADIUS};
        float[] ringY = {yBase, yBase + h * 0.16f, yBase + h * 0.84f, yBase + h};
        float[] ringNr = {0.72f, 1.00f, 1.00f, 0.72f};
        float[] ringNy = {-0.69f, 0.00f, 0.00f, 0.69f};
        final float lx = -0.45f, ly = 0.78f, lz = -0.43f;
        // Warm turned boxwood / jujube side tone
        float baseR = isRed ? 210f : 198f;
        float baseG = isRed ? 174f : 165f;
        float baseB = isRed ? 126f : 122f;

        for (int k = 0; k < 3; k++) {
            for (int i = 0; i < XIANGQI_SEGMENTS; i++) {
                float c0 = XIANGQI_COS[i], s0 = XIANGQI_SIN[i];
                float c1 = XIANGQI_COS[i + 1], s1 = XIANGQI_SIN[i + 1];
                emitWoodCylVertex(vc, mat, cx + c0 * ringR[k], ringY[k], cz + s0 * ringR[k],
                        ringNr[k] * c0, ringNy[k], ringNr[k] * s0, baseR, baseG, baseB, lx, ly, lz, light);
                emitWoodCylVertex(vc, mat, cx + c0 * ringR[k + 1], ringY[k + 1], cz + s0 * ringR[k + 1],
                        ringNr[k + 1] * c0, ringNy[k + 1], ringNr[k + 1] * s0, baseR, baseG, baseB, lx, ly, lz, light);
                emitWoodCylVertex(vc, mat, cx + c1 * ringR[k + 1], ringY[k + 1], cz + s1 * ringR[k + 1],
                        ringNr[k + 1] * c1, ringNy[k + 1], ringNr[k + 1] * s1, baseR, baseG, baseB, lx, ly, lz, light);
                emitWoodCylVertex(vc, mat, cx + c1 * ringR[k], ringY[k], cz + s1 * ringR[k],
                        ringNr[k] * c1, ringNy[k], ringNr[k] * s1, baseR, baseG, baseB, lx, ly, lz, light);
            }
        }
    }

    private static void emitWoodCylVertex(VertexConsumer vc, Matrix4f mat,
                                          float px, float py, float pz,
                                          float nx, float ny, float nz,
                                          float baseR, float baseG, float baseB,
                                          float lx, float ly, float lz, int light) {
        float wrap = Math.max(0f, (nx * lx + ny * ly + nz * lz + 0.45f) / 1.45f);
        float shade = 0.54f + 0.48f * wrap;
        int cr = Math.min(255, Math.max(0, (int) (baseR * shade)));
        int cg = Math.min(255, Math.max(0, (int) (baseG * shade)));
        int cb = Math.min(255, Math.max(0, (int) (baseB * shade)));
        vc.addVertex(mat, px, py, pz).setColor(cr, cg, cb, 255).setUv(0.5f, 0.5f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
    }

    /** Fit the carved glyph and its single inner engraving to the circular wooden cap. */
    private static void drawXiangqiPieceTexturedTop(VertexConsumer vc, Matrix4f mat,
                                                    float cx, float cz, float radius, float y,
                                                    boolean flip180, int light) {
        drawXiangqiPieceTexturedTop(vc, mat, cx, cz, radius, y, XIANGQI_GLYPH_UV_RADIUS, flip180, light);
    }

    private static void drawXiangqiPieceTexturedTop(VertexConsumer vc, Matrix4f mat,
                                                    float cx, float cz, float radius, float y, float uvRadius,
                                                    boolean flip180, int light) {
        float faceRadius = radius * XIANGQI_FACE_RADIUS;
        float uv = flip180 ? -uvRadius : uvRadius;
        for (int i = 0; i < XIANGQI_SEGMENTS; i++) {
            float x0 = XIANGQI_COS[i], z0 = XIANGQI_SIN[i];
            float x1 = XIANGQI_COS[i + 1], z1 = XIANGQI_SIN[i + 1];
            emitTexturedQuad(vc, mat,
                    cx, y, cz, 0.5f, 0.5f,
                    cx + x1 * faceRadius, y, cz + z1 * faceRadius, 0.5f + x1 * uv, 0.5f + z1 * uv,
                    cx + x0 * faceRadius, y, cz + z0 * faceRadius, 0.5f + x0 * uv, 0.5f + z0 * uv,
                    cx + x0 * faceRadius, y, cz + z0 * faceRadius, 0.5f + x0 * uv, 0.5f + z0 * uv, light);
        }
    }

    static void drawDisplayPiece(RenderBuffers buffers, Matrix4f mat, BoardGameType type,
                                 int code, float radius, int light) {
        if (type == BoardGameType.SHOGI) {
            float size = radius * shogiPieceScale(code);
            drawShogiKomaTexturedSides(buffers.getBuffer(RenderCompat.entitySolid(KOMA_SIDE_TEX)), mat, code, 0, 0, size, 0, light);
            drawShogiKomaTexturedTop(buffers.getBuffer(RenderCompat.entityCutoutNoCull(getKomaTexture(code))), mat, code, 0, 0, size, 0, light);
        } else if (type == BoardGameType.XIANGQI) {
            float thickness = radius * 0.53f;
            drawXiangqiPiece3DBody(buffers.getBuffer(RenderCompat.entitySolid(WHITE_TEX)), mat, 0, 0, radius, 0, thickness, code > 0, light);
            drawXiangqiPieceTexturedTop(buffers.getBuffer(XiangqiFaceRenderType.face(getXiangqiPieceTexture(code))), mat,
                    0, 0, radius, thickness, false, light);
        } else if (type == BoardGameType.CHESS) {
            float height = radius * 0.43f;
            drawXiangqiPiece3DBody(buffers.getBuffer(RenderCompat.entitySolid(WHITE_TEX)), mat,
                    0, 0, radius, 0, height, code > 0, light);
            drawChessDiscFace(buffers, mat, code, 0, 0, radius, height, light, false);
        } else {
            drawGoStoneBiconvex3D(buffers.getBuffer(RenderCompat.entitySolid(WHITE_TEX)), mat, 0, 0, radius, code > 0, 255, light);
        }
    }

    private static void drawChessDiscFace(RenderBuffers buffers, Matrix4f mat, int code,
                                         float x, float z, float radius, float top, int light, boolean flip) {
        drawXiangqiPieceTexturedTop(buffers.getBuffer(XiangqiFaceRenderType.face(ChessPieces.discFace(code))),
                mat, x, z, radius, top, 0.49f, flip, light);
    }

    private static float pieceRadius(BoardGameType type) {
        return switch (type) {
            case GO_19, GOMOKU_LEGACY -> 0.030f;
            case GOMOKU -> 0.037f;
            case GO_13 -> 0.044f;
            case GO_9 -> 0.062f;
            case XIANGQI -> ClientBoardSelection.XIANGQI_RADIUS;
            case SHOGI -> 0.0365f;
            case CHESS -> 0.036f;
        };
    }

    private static void drawOrientedQuad(VertexConsumer vc, Matrix4f mat,
                                         float ax, float ay, float az,
                                         float bx, float by, float bz,
                                         float cx, float cy, float cz,
                                         float dx, float dy, float dz,
                                         float nx, float ny, float nz,
                                         int argb, int light) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;

        float ux = bx - ax, uy = by - ay, uz = bz - az;
        float vx = dx - ax, vy = dy - ay, vz = dz - az;
        float crossX = uy * vz - uz * vy;
        float crossY = uz * vx - ux * vz;
        float crossZ = ux * vy - uy * vx;
        float dot = crossX * nx + crossY * ny + crossZ * nz;
        if (dot >= 0f) {
            vc.addVertex(mat, ax, ay, az).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
            vc.addVertex(mat, bx, by, bz).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
            vc.addVertex(mat, cx, cy, cz).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
            vc.addVertex(mat, dx, dy, dz).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
        } else {
            vc.addVertex(mat, ax, ay, az).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
            vc.addVertex(mat, dx, dy, dz).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
            vc.addVertex(mat, cx, cy, cz).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
            vc.addVertex(mat, bx, by, bz).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
        }
    }

    private static void drawBox(VertexConsumer vc, Matrix4f mat,
                                float x0, float y0, float z0, float x1, float y1, float z1,
                                int topArgb, int sideArgb, int light) {
        drawQuadY(vc, mat, x0, z0, x1, z1, y1, topArgb, light);
        drawSide(vc, mat, x0, y0, z1, x1, y1, z1, 0, 0, 1, sideArgb, light);
        drawSide(vc, mat, x1, y0, z0, x0, y1, z0, 0, 0, -1, sideArgb, light);
        drawSide(vc, mat, x1, y0, z1, x1, y1, z0, 1, 0, 0, sideArgb, light);
        drawSide(vc, mat, x0, y0, z0, x0, y1, z1, -1, 0, 0, sideArgb, light);
    }

    private static void drawQuadY(VertexConsumer vc, Matrix4f mat, float x0, float z0, float x1, float z1,
                                  float y, int argb, int light) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        vc.addVertex(mat, x0, y, z1).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        vc.addVertex(mat, x1, y, z1).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        vc.addVertex(mat, x1, y, z0).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
        vc.addVertex(mat, x0, y, z0).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
    }

    private static void drawSide(VertexConsumer vc, Matrix4f mat,
                                 float x0, float y0, float z0, float x1, float y1, float z1,
                                 float nx, float ny, float nz, int argb, int light) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8) & 0xFF;
        int b = argb & 0xFF;
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
        vc.addVertex(mat, x1, y0, z1).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
        vc.addVertex(mat, x0, y1, z0).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
    }

    @Override
    public int getViewDistance() {
        return 48;
    }
}
