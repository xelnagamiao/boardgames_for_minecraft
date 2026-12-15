package cn.salasasa.boardgames.client.render;

import cn.salasasa.boardgames.BoardGamesMod;
//? if >=1.21.11 {
/*import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.ResourceLocation;

final class XiangqiFaceRenderType {
    private static final RenderType BOARD_GRAIN = RenderTypes.entityTranslucent(
            BoardGamesMod.id("textures/shogi/koma_wood_side.png"));

    private XiangqiFaceRenderType() {}

    static RenderType face(ResourceLocation texture) {
        return RenderTypes.entitySolid(texture);
    }

    static RenderType boardGrain() {
        return BOARD_GRAIN;
    }
}
*///?} else {
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.Util;
import java.util.function.Function;

/** Use linear filtering for fine strokes on the turned wooden caps. */
abstract class XiangqiFaceRenderType extends RenderType {
    private static final Function<ResourceLocation, RenderType> FACE = Util.memoize(texture ->
            create("boardgames_xiangqi_face", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536,
                    true, false, CompositeState.builder()
                            .setShaderState(RENDERTYPE_ENTITY_SOLID_SHADER)
                            .setTextureState(new TextureStateShard(texture, true, false))
                            .setLightmapState(LIGHTMAP)
                            .setOverlayState(OVERLAY)
                            .createCompositeState(true)));
    private static final RenderType BOARD_GRAIN = create("boardgames_xiangqi_grain",
            DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, true,
            CompositeState.builder().setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_SHADER)
                    .setTextureState(new TextureStateShard(
                            BoardGamesMod.id("textures/shogi/koma_wood_side.png"), true, false))
                    .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                    .setLightmapState(LIGHTMAP)
                    .setOverlayState(OVERLAY)
                    .setWriteMaskState(COLOR_WRITE)
                    .createCompositeState(false));

    private XiangqiFaceRenderType() {
        super("boardgames_xiangqi", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536,
                false, false, () -> {}, () -> {});
    }

    static RenderType face(ResourceLocation texture) {
        return FACE.apply(texture);
    }

    static RenderType boardGrain() {
        return BOARD_GRAIN;
    }
}
//?}
