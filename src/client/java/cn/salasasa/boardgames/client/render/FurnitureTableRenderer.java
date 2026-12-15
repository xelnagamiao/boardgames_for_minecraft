package cn.salasasa.boardgames.client.render;

import cn.salasasa.boardgames.block.FurnitureLayout;
import cn.salasasa.boardgames.blockentity.FurnitureTableBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
//? if <1.21.9 {
import net.minecraft.client.renderer.MultiBufferSource;
//?}
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
//? if >=1.21.9 {
/*import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
*///?}

import static cn.salasasa.boardgames.block.FurnitureLayout.*;

//? if >=1.21.9 {
/*public final class FurnitureTableRenderer implements BlockEntityRenderer<FurnitureTableBlockEntity, FurnitureTableRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        FurnitureTableBlockEntity table;
    }
*///?} else {
public final class FurnitureTableRenderer implements BlockEntityRenderer<FurnitureTableBlockEntity> {
//?}
    static final ResourceLocation OAK = ResourceLocation.withDefaultNamespace("textures/block/stripped_oak_log.png");

    public FurnitureTableRenderer(BlockEntityRendererProvider.Context context) {}

    //? if >=1.21.9 {
    /*@Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(FurnitureTableBlockEntity table, State state, float partialTick,
                                   Vec3 cameraPos, @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(table, state, partialTick, cameraPos, crumblingOverlay);
        state.table = table;
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState cameraState) {
        if (state.table == null) return;
        var buffers = new SubmitBufferSource();
        renderTable(state.table, pose, buffers, state.lightCoords);
        buffers.flush(collector);
    }

    @Override
    public boolean shouldRenderOffScreen() { return true; }
    *///?} else {
    @Override
    public void render(FurnitureTableBlockEntity table, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int light, int overlay) {
        renderTable(table, pose, buffers::getBuffer, light);
    }

    @Override
    public boolean shouldRenderOffScreen(FurnitureTableBlockEntity table) { return true; }
    //?}

    private void renderTable(FurnitureTableBlockEntity table, PoseStack pose, RenderBuffers buffers, int light) {
        var level = table.getLevel();
        if (level == null) return;
        var footprint = FurnitureLayout.around(level, table.getBlockPos());
        var wood = buffers.getBuffer(RenderCompat.entitySolid(OAK));
        var mat = pose.last().pose();
        for (int z = 0; z < 4; z++) {
            for (int x = 0; x < 4; x++) {
                if (!footprint.owns(x, z)) continue;
                float x0 = (float) edge(x), z0 = (float) edge(z);
                float x1 = (float) edge(x + 1), z1 = (float) edge(z + 1);
                float u0 = x / 4f, v0 = z / 4f, u1 = (x + 1) / 4f, v1 = (z + 1) / 4f;
                float bottom = (float) SURFACE_BASE;
                FurnitureWood.surface(wood, mat, x0, z0, x1, z1, 1, u0, v0, u1, v1, light);
                FurnitureWood.underside(wood, mat, x0, z0, x1, z1, bottom, u0, v0, u1, v1, light);
                if (z == 0 || !footprint.owns(x, z - 1)) FurnitureWood.side(wood, mat, x1, bottom, z0, x0, 1, z0, 0, -1, light);
                if (z == 3 || !footprint.owns(x, z + 1)) FurnitureWood.side(wood, mat, x0, bottom, z1, x1, 1, z1, 0, 1, light);
                if (x == 0 || !footprint.owns(x - 1, z)) FurnitureWood.side(wood, mat, x0, bottom, z0, x0, 1, z1, -1, 0, light);
                if (x == 3 || !footprint.owns(x + 1, z)) FurnitureWood.side(wood, mat, x1, bottom, z1, x1, 1, z0, 1, 0, light);
            }
        }
        for (int z = 0; z < 2; z++) {
            for (int x = 0; x < 2; x++) {
                if (!footprint.hasLeg(x, z)) continue;
                FurnitureWood.box(wood, mat, (float) legStart(x), 0, (float) legStart(z),
                        (float) legEnd(x), (float) SURFACE_BASE, (float) legEnd(z), light);
            }
        }
    }
}
