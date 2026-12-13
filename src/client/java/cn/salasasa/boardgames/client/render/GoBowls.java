package cn.salasasa.boardgames.client.render;

import cn.salasasa.boardgames.BoardGamesMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

final class GoBowls {
    private static final ResourceLocation WOOD = BoardGamesMod.id("textures/go/goke_wood.png");
    private static final ResourceLocation STONE_SURFACE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final int SEGMENTS = 40;
    private static final float[] COS = new float[SEGMENTS + 1];
    private static final float[] SIN = new float[SEGMENTS + 1];

    private record Ring(float radius, float height, int tint) {}

    // Closed profile from the bottom, over the rolled rim, and down into the cavity.
    private static final Ring[] PROFILE = {
            new Ring(0, 0, 178), new Ring(0.082f, 0, 178),
            new Ring(0.090f, 0.006f, 187), new Ring(0.092f, 0.017f, 187),
            new Ring(0.114f, 0.032f, 216), new Ring(0.134f, 0.054f, 235),
            new Ring(0.146f, 0.079f, 250), new Ring(0.151f, 0.102f, 255),
            new Ring(0.150f, 0.123f, 255), new Ring(0.146f, 0.140f, 255),
            new Ring(0.142f, 0.153f, 255), new Ring(0.136f, 0.158f, 255),
            new Ring(0.126f, 0.158f, 255), new Ring(0.121f, 0.152f, 239),
            new Ring(0.116f, 0.135f, 212), new Ring(0.109f, 0.109f, 184),
            new Ring(0.096f, 0.081f, 158), new Ring(0.073f, 0.060f, 143),
            new Ring(0.050f, 0.052f, 136), new Ring(0, 0.052f, 136)
    };

    private static final Ring[] LID = {
            new Ring(0, 0, 145), new Ring(.141f, 0, 162), new Ring(.151f, .006f, 192),
            new Ring(.151f, .018f, 216), new Ring(.147f, .023f, 250), new Ring(.141f, .025f, 196),
            new Ring(.137f, .030f, 229), new Ring(.113f, .044f, 248), new Ring(.070f, .057f, 255),
            new Ring(.026f, .061f, 253), new Ring(.020f, .066f, 210), new Ring(.021f, .073f, 222),
            new Ring(.017f, .078f, 255), new Ring(0, .078f, 249)
    };

    private record Stone(float x, float y, float z, float radius, float tiltX, float tiltZ) {}

    private static final Stone[] STONES = {
            new Stone(-0.062f, 0.089f, -0.029f, 0.030f, -13, -19),
            new Stone(-0.011f, 0.087f, -0.062f, 0.030f, 18, 6),
            new Stone(0.050f, 0.094f, -0.040f, 0.030f, 18, 25),
            new Stone(0.063f, 0.095f, 0.017f, 0.031f, -5, 26),
            new Stone(0.022f, 0.087f, 0.067f, 0.030f, -18, 4),
            new Stone(-0.037f, 0.093f, 0.051f, 0.029f, 25, -18),
            new Stone(0.001f, 0.083f, 0.001f, 0.031f, -10, 10),
            new Stone(-0.030f, 0.121f, -0.035f, 0.029f, 16, 33),
            new Stone(0.025f, 0.126f, -0.017f, 0.030f, -14, -19),
            new Stone(-0.009f, 0.119f, 0.030f, 0.031f, 21, -14),
            new Stone(0.044f, 0.120f, 0.041f, 0.029f, 25, 13),
            new Stone(-0.070f, 0.126f, 0.013f, 0.027f, 11, -17),
            new Stone(0.080f, 0.125f, -0.022f, 0.027f, -14, 12),
            new Stone(-0.008f, 0.145f, -0.003f, 0.028f, -7, 25),
            new Stone(0.001f, 0.125f, 0.071f, 0.026f, 19, -8)
    };

    static {
        for (int i = 0; i <= SEGMENTS; i++) {
            double angle = i * 2 * Math.PI / SEGMENTS;
            COS[i] = (float) Math.cos(angle);
            SIN[i] = (float) Math.sin(angle);
        }
    }

    private GoBowls() {}

    static void draw(PoseStack pose, MultiBufferSource buffers, float x, float y, float z,
                     boolean black, boolean detailed, int light) {
        pose.pushPose();
        pose.translate(x, y, z);
        drawWood(PROFILE, buffers.getBuffer(RenderType.entitySolid(WOOD)), pose.last().pose(), detailed ? 1 : 2, light);
        VertexConsumer stones = buffers.getBuffer(RenderType.entitySolid(STONE_SURFACE));
        if (!black) pose.mulPose(Axis.YP.rotationDegrees(123));
        for (int i = detailed ? 0 : 7; i < STONES.length; i++) {
            Stone stone = STONES[i];
            pose.pushPose();
            pose.translate(stone.x, stone.y, stone.z);
            pose.mulPose(Axis.XP.rotationDegrees(stone.tiltX));
            pose.mulPose(Axis.ZP.rotationDegrees(stone.tiltZ));
            BoardTableBlockEntityRenderer.drawGoBowlStone(stones, pose.last().pose(), stone.radius, black, light);
            pose.popPose();
        }
        pose.popPose();
    }

    static void drawLid(PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(.5, .003, .5);
        drawWood(LID, buffers.getBuffer(RenderType.entitySolid(WOOD)), pose.last().pose(), 1, light);
        pose.popPose();
    }

    private static void drawWood(Ring[] profile, VertexConsumer vc, Matrix4f mat, int step, int light) {
        for (int row = 0; row < profile.length - 1; row++) {
            Ring a = profile[row], b = profile[row + 1];
            float dr = b.radius - a.radius, dy = b.height - a.height;
            float length = (float) Math.hypot(dr, dy);
            float nr = dy / length, ny = -dr / length;
            for (int i = 0; i < SEGMENTS; i += step) {
                vertex(vc, mat, a, i, nr, ny, light);
                vertex(vc, mat, b, i, nr, ny, light);
                vertex(vc, mat, b, i + step, nr, ny, light);
                vertex(vc, mat, a, i + step, nr, ny, light);
            }
        }
    }

    private static void vertex(VertexConsumer vc, Matrix4f mat, Ring ring, int i, float nr, float ny, int light) {
        float x = ring.radius * COS[i], z = ring.radius * SIN[i];
        vc.addVertex(mat, x, ring.height, z).setColor(ring.tint, ring.tint, ring.tint, 255)
                .setUv(0.5f + x * 2.9f, 0.36f + z * 1.65f + ring.height * 1.45f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nr * COS[i], ny, nr * SIN[i]);
    }
}
