package cn.salasasa.boardgames.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;

final class FurnitureWood {
    private FurnitureWood() {}

    static void box(VertexConsumer wood, Matrix4f mat, float x0, float y0, float z0,
                    float x1, float y1, float z1, int light) {
        surface(wood, mat, x0, z0, x1, z1, y1, 0, 0, 1, 1, light);
        underside(wood, mat, x0, z0, x1, z1, y0, 0, 0, 1, 1, light);
        side(wood, mat, x0, y0, z1, x1, y1, z1, 0, 1, light);
        side(wood, mat, x1, y0, z0, x0, y1, z0, 0, -1, light);
        side(wood, mat, x1, y0, z1, x1, y1, z0, 1, 0, light);
        side(wood, mat, x0, y0, z0, x0, y1, z1, -1, 0, light);
    }

    static void surface(VertexConsumer wood, Matrix4f mat, float x0, float z0, float x1, float z1,
                        float y, float u0, float v0, float u1, float v1, int light) {
        vertex(wood, mat, x0, y, z1, u0, v1, 0, 1, 0, 255, light);
        vertex(wood, mat, x1, y, z1, u1, v1, 0, 1, 0, 255, light);
        vertex(wood, mat, x1, y, z0, u1, v0, 0, 1, 0, 255, light);
        vertex(wood, mat, x0, y, z0, u0, v0, 0, 1, 0, 255, light);
    }

    static void underside(VertexConsumer wood, Matrix4f mat, float x0, float z0, float x1, float z1,
                          float y, float u0, float v0, float u1, float v1, int light) {
        vertex(wood, mat, x0, y, z0, u0, v0, 0, -1, 0, 205, light);
        vertex(wood, mat, x1, y, z0, u1, v0, 0, -1, 0, 205, light);
        vertex(wood, mat, x1, y, z1, u1, v1, 0, -1, 0, 205, light);
        vertex(wood, mat, x0, y, z1, u0, v1, 0, -1, 0, 205, light);
    }

    static void side(VertexConsumer wood, Matrix4f mat, float x0, float y0, float z0, float x1, float y1,
                     float z1, int nx, int nz, int light) {
        boolean tall = y1 - y0 > Math.abs(x1 - x0) + Math.abs(z1 - z0);
        vertex(wood, mat, x0, y0, z0, 0, 1, nx, 0, nz, 224, light);
        vertex(wood, mat, x1, y0, z1, tall ? 1 : 0, tall ? 1 : 0, nx, 0, nz, 224, light);
        vertex(wood, mat, x1, y1, z1, 1, 0, nx, 0, nz, 224, light);
        vertex(wood, mat, x0, y1, z0, tall ? 0 : 1, tall ? 0 : 1, nx, 0, nz, 224, light);
    }

    private static void vertex(VertexConsumer wood, Matrix4f mat, float x, float y, float z, float u, float v,
                               int nx, int ny, int nz, int tint, int light) {
        wood.addVertex(mat, x, y, z).setColor(tint, tint, tint, 255).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
    }
}
