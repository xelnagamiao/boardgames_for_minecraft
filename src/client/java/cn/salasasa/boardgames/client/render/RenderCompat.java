package cn.salasasa.boardgames.client.render;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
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
}
