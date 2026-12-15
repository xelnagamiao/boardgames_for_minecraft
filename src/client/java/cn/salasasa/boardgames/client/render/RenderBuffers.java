package cn.salasasa.boardgames.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
//? if >=1.21.11 {
/*import net.minecraft.client.renderer.rendertype.RenderType;
*///?} else {
import net.minecraft.client.renderer.RenderType;
//?}

/**
 * Version-independent buffer provider (bridges MultiBufferSource on 1.21.1 and SubmitBufferSource on 1.21.9+/26.x).
 */
@FunctionalInterface
public interface RenderBuffers {
    VertexConsumer getBuffer(RenderType renderType);
}
