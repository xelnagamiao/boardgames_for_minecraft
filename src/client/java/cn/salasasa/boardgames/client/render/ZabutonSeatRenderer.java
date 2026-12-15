package cn.salasasa.boardgames.client.render;

import cn.salasasa.boardgames.BoardGamesMod;
import cn.salasasa.boardgames.block.FurnitureLayout;
import cn.salasasa.boardgames.entity.BoardSeatEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
//? if <1.21.9 {
import net.minecraft.client.renderer.MultiBufferSource;
//?}
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
//? if >=1.21.9 {
/*import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
*///?}

/**
 * Renders a traditional Japanese silk brocade Zabuton (蒲团) floor cushion for Shogi seats.
 * Side 0 (先手): indigo brocade with gold corner tassels.
 * Side 1 (後手): crimson brocade with gold corner tassels.
 */
//? if >=1.21.9 {
/*public class ZabutonSeatRenderer extends EntityRenderer<BoardSeatEntity, ZabutonSeatRenderer.State> {
    public static final class State extends EntityRenderState {
        BoardSeatEntity entity;
    }
*///?} else {
public class ZabutonSeatRenderer extends EntityRenderer<BoardSeatEntity> {
//?}
    private static final ResourceLocation WHITE_TEX = cn.salasasa.boardgames.BoardGamesMod.id("textures/misc/white.png");
    private static final ResourceLocation ZABUTON_BLUE = BoardGamesMod.id("textures/shogi/zabuton_blue.png");
    private static final ResourceLocation ZABUTON_RED = BoardGamesMod.id("textures/shogi/zabuton_red.png");
    private static final ResourceLocation CHAIR_WOOD = ResourceLocation.withDefaultNamespace("textures/block/spruce_planks.png");

    public ZabutonSeatRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        //? if <1.21.2 {
        this.shadowRadius = 0.0f;
        //?}
    }

    //? if >=1.21.9 {
    /*@Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BoardSeatEntity entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.entity = entity;
        state.shadowRadius = 0.0f;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState cameraState) {
        if (state.entity == null) return;
        var buffers = new SubmitBufferSource();
        renderSeat(state.entity, poseStack, buffers, state.lightCoords);
        buffers.flush(collector);
    }
    *///?} else {
    @Override
    public void render(BoardSeatEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        renderSeat(entity, poseStack, buffers::getBuffer, packedLight);
    }
    //?}

    private void renderSeat(BoardSeatEntity entity, PoseStack poseStack, RenderBuffers buffers, int packedLight) {
        if (!entity.isPersistentSeat()) return;

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-entity.getYRot()));

        if (entity.isChair()) {
            renderWoodenChair(poseStack.last().pose(), buffers, packedLight);
            poseStack.popPose();
            return;
        }

        boolean sente = entity.getSide() == 0;
        ResourceLocation tex = sente ? ZABUTON_BLUE : ZABUTON_RED;
        VertexConsumer texVc = buffers.getBuffer(RenderCompat.entitySolid(tex));
        Matrix4f mat = poseStack.last().pose();

        // Outer plush brocade cushion base + raised pillow
        drawBox(texVc, mat, -0.36f, 0.002f, -0.36f, 0.36f, 0.095f, 0.36f, 0xFFFFFFFF, 0xFFD8D8D8, packedLight);
        drawBox(texVc, mat, -0.27f, 0.095f, -0.27f, 0.27f, 0.125f, 0.27f, 0xFFFFFFFF, 0xFFE8E8E8, packedLight);

        // Gold center stitch knot + 4 corner tassels
        VertexConsumer vc = buffers.getBuffer(RenderCompat.entitySolid(WHITE_TEX));
        int goldTrim = 0xFFD9B25F;
        drawBox(vc, mat, -0.025f, 0.125f, -0.025f, 0.025f, 0.132f, 0.025f, goldTrim, goldTrim, packedLight);

        float c = 0.355f;
        float t = 0.045f;
        drawBox(vc, mat, -c - t, 0.005f, -c - t, -c + 0.01f, 0.045f, -c + 0.01f, goldTrim, goldTrim, packedLight);
        drawBox(vc, mat,  c - 0.01f, 0.005f, -c - t,  c + t, 0.045f, -c + 0.01f, goldTrim, goldTrim, packedLight);
        drawBox(vc, mat, -c - t, 0.005f,  c - 0.01f, -c + 0.01f, 0.045f,  c + t, goldTrim, goldTrim, packedLight);
        drawBox(vc, mat,  c - 0.01f, 0.005f,  c - 0.01f,  c + t, 0.045f,  c + t, goldTrim, goldTrim, packedLight);

        poseStack.popPose();
    }

    private void renderWoodenChair(Matrix4f mat, RenderBuffers buffers, int light) {
        var wood = buffers.getBuffer(RenderCompat.entitySolid(CHAIR_WOOD));
        float edge = (float) FurnitureLayout.CHAIR_WIDTH / 2;
        float seatTop = (float) FurnitureLayout.CHAIR_SEAT_TOP;
        float seatBottom = seatTop - 0.09375f;
        float apronBottom = seatBottom - 0.11f;
        float backTop = (float) FurnitureLayout.CHAIR_HEIGHT;
        for (int side = -1; side <= 1; side += 2) {
            float x = 0.34f * side;
            FurnitureWood.box(wood, mat, x - 0.065f, 0, -0.445f, x + 0.065f, backTop - 0.10f, -0.315f, light);
            FurnitureWood.box(wood, mat, x - 0.065f, 0, 0.265f, x + 0.065f, seatBottom, 0.395f, light);
            FurnitureWood.box(wood, mat, x - 0.054f, apronBottom, -0.316f, x + 0.054f, seatBottom, 0.266f, light);
        }
        FurnitureWood.box(wood, mat, -0.276f, apronBottom, 0.286f, 0.276f, seatBottom, 0.374f, light);
        FurnitureWood.box(wood, mat, -0.276f, apronBottom, -0.387f, 0.276f, seatBottom, -0.299f, light);
        FurnitureWood.box(wood, mat, -edge, seatBottom, -0.308f, edge, seatTop, edge, light);
        FurnitureWood.box(wood, mat, -0.405f, backTop - 0.12f, -0.45f, 0.405f, backTop, -0.304f, light);
        FurnitureWood.box(wood, mat, -0.276f, seatTop + 0.15f, -0.423f,
                0.276f, seatTop + 0.24f, -0.33f, light);
        for (int slat = -1; slat <= 1; slat++) {
            float x = slat * 0.16f;
            FurnitureWood.box(wood, mat, x - 0.045f, seatTop + 0.24f, -0.412f,
                    x + 0.045f, backTop - 0.119f, -0.343f, light);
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

    //? if <1.21.2 {
    @Override
    public ResourceLocation getTextureLocation(BoardSeatEntity entity) {
        return WHITE_TEX;
    }
    //?}
}
