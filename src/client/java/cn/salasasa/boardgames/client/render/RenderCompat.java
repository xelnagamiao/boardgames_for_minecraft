package cn.salasasa.boardgames.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;
//? if >=1.21.11 {
/*import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
*///?} else {
import net.minecraft.client.renderer.RenderType;
//?}
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Version-independent wrappers for RenderType factories and Camera getters across 1.21.1 -> 1.21.11 -> 26.x.
 */
public final class RenderCompat {
    private RenderCompat() {}

    public static RenderType entitySolid(ResourceLocation tex) {
        //? if >=1.21.11 {
        /*return RenderTypes.entitySolid(tex);
        *///?} else {
        return RenderType.entitySolid(tex);
        //?}
    }

    public static RenderType entityCutout(ResourceLocation tex) {
        //? if >=1.21.11 {
        /*return RenderTypes.entityCutout(tex);
        *///?} else {
        return RenderType.entityCutout(tex);
        //?}
    }

    public static RenderType entityCutoutNoCull(ResourceLocation tex) {
        //? if >=26.1 {
        /*return RenderTypes.entityCutout(tex);
        *///?} else if >=1.21.11 {
        /*return RenderTypes.entityCutoutNoCull(tex);
        *///?} else {
        return RenderType.entityCutoutNoCull(tex);
        //?}
    }

    public static RenderType entityTranslucent(ResourceLocation tex) {
        //? if >=1.21.11 {
        /*return RenderTypes.entityTranslucent(tex);
        *///?} else {
        return RenderType.entityTranslucent(tex);
        //?}
    }

    public static RenderType lines() {
        //? if >=1.21.11 {
        /*return RenderTypes.lines();
        *///?} else {
        return RenderType.lines();
        //?}
    }

    public static Vec3 camPos(Camera cam) {
        //? if >=1.21.11 {
        /*return cam.position();
        *///?} else {
        return cam.getPosition();
        //?}
    }

    public static float camYRot(Camera cam) {
        //? if >=1.21.11 {
        /*return cam.yRot();
        *///?} else {
        return cam.getYRot();
        //?}
    }

    public static float camXRot(Camera cam) {
        //? if >=1.21.11 {
        /*return cam.xRot();
        *///?} else {
        return cam.getXRot();
        //?}
    }

    public static Vector3f camLook(Camera cam) {
        //? if >=1.21.11 {
        /*return new Vector3f(cam.forwardVector());
        *///?} else {
        return cam.getLookVector();
        //?}
    }

    public static Vector3f camLeft(Camera cam) {
        //? if >=1.21.11 {
        /*return new Vector3f(cam.leftVector());
        *///?} else {
        return cam.getLeftVector();
        //?}
    }

    public static Vector3f camUp(Camera cam) {
        //? if >=1.21.11 {
        /*return new Vector3f(cam.upVector());
        *///?} else {
        return cam.getUpVector();
        //?}
    }

    public static Camera mainCamera(Minecraft mc) {
        //? if >=26.2 {
        /*return mc.gameRenderer.mainCamera();
        *///?} else {
        return mc.gameRenderer.getMainCamera();
        //?}
    }

    public static Screen getScreen(Minecraft mc) {
        //? if >=26.2 {
        /*return mc.gui.screen();
        *///?} else {
        return mc.screen;
        //?}
    }

    public static void setScreen(Minecraft mc, Screen screen) {
        //? if >=26.2 {
        /*mc.gui.setScreen(screen);
        *///?} else {
        mc.setScreen(screen);
        //?}
    }

    public static boolean isHudHidden(Minecraft mc) {
        //? if >=26.2 {
        /*return mc.gui.hud.isHidden();
        *///?} else {
        return mc.options.hideGui;
        //?}
    }

    public static void setHudHidden(Minecraft mc, boolean hidden) {
        //? if >=26.2 {
        /*if (mc.gui.hud.isHidden() != hidden) mc.gui.hud.toggle();
        *///?} else {
        mc.options.hideGui = hidden;
        //?}
    }

    public static void v(VertexConsumer vc, Matrix4f mat, float x, float y, float z,
                         int r, int g, int b, int a, float u, float v, int light, float nx, float ny, float nz) {
        //? if >=1.21 {
        vc.addVertex(mat, x, y, z).setColor(r, g, b, a).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(nx, ny, nz);
        //?} else {
        /*vc.vertex(mat, x, y, z).color(r, g, b, a).uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(nx, ny, nz).endVertex();
        *///?}
    }

    public static void v(VertexConsumer vc, Matrix4f mat, float x, float y, float z,
                         int argb, float u, float v, int light, float nx, float ny, float nz) {
        int a = (argb >>> 24) & 0xFF, r = (argb >>> 16) & 0xFF, g = (argb >>> 8) & 0xFF, b = argb & 0xFF;
        v(vc, mat, x, y, z, r, g, b, a, u, v, OverlayTexture.NO_OVERLAY, light, nx, ny, nz);
    }

    public static void v(VertexConsumer vc, Matrix4f mat, float x, float y, float z,
                         int r, int g, int b, int a, float u, float v, int overlay, int light, float nx, float ny, float nz) {
        //? if >=1.21 {
        vc.addVertex(mat, x, y, z).setColor(r, g, b, a).setUv(u, v)
                .setOverlay(overlay).setLight(light).setNormal(nx, ny, nz);
        //?} else {
        /*vc.vertex(mat, x, y, z).color(r, g, b, a).uv(u, v)
                .overlayCoords(overlay).uv2(light).normal(nx, ny, nz).endVertex();
        *///?}
    }
}
