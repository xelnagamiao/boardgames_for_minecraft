package cn.salasasa.boardgames.client;

import cn.salasasa.boardgames.block.BoardTableBlock;
import cn.salasasa.boardgames.client.render.RenderCompat;
import cn.salasasa.boardgames.client.screen.BoardTableScreen;
import cn.salasasa.boardgames.engine.BoardGameType;
import net.minecraft.client.Camera;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Fixed 3D world-space camera modeled after Salasasa for Minecraft's SeatedCamera.
 * - Uses a client-only Marker camera entity (zero Mixins) with smooth ease-in-out transition.
 * - Keeps the camera alive when Minecraft's ESC PauseScreen is opened and smoothly restores
 *   BoardTableScreen when resuming; Left Shift or Stand Up cleanly leaves and restores native camera.
 */
public final class SeatedBoardCamera {
    public static final int FOV = BoardGameType.BOARD_CAMERA_FOV;

    private static Marker camera;
    private static BlockPos targetPos;
    private static int viewSide = 0;
    private static double zoom = 1.0;
    private static boolean pausedInMenu = false;

    private static Vec3 fromEye = Vec3.ZERO;
    private static float fromYaw, fromPitch;
    private static long startedNanos;
    private static long transitionNanos = 450_000_000L;

    private static Vec3 currentEye = Vec3.ZERO;
    private static float currentYaw, currentPitch;

    private static int oldFov;
    private static boolean oldHideGui;
    private static CameraType oldPerspective;

    private SeatedBoardCamera() {}

    public static boolean isActive() {
        return camera != null && targetPos != null;
    }

    public static boolean isViewingFromSecondSide(BlockPos pos) {
        return viewSide == 1 && pos.equals(targetPos) && Minecraft.getInstance().getCameraEntity() == camera;
    }

    public static void markPausedInMenu() {
        pausedInMenu = true;
    }

    public static void activate(BlockPos pos, int side) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        pausedInMenu = false;
        if (camera == null) {
            oldFov = mc.options.fov().get();
            oldHideGui = RenderCompat.isHudHidden(mc);
            oldPerspective = mc.options.getCameraType();

            var mainCam = RenderCompat.mainCamera(mc);
            fromEye = RenderCompat.camPos(mainCam);
            fromYaw = RenderCompat.camYRot(mainCam);
            fromPitch = RenderCompat.camXRot(mainCam);

            //? if >=26.2 {
            /*camera = new Marker(net.minecraft.world.entity.EntityTypes.PLAYER, mc.level);
            *///?} else {
            camera = new Marker(EntityType.PLAYER, mc.level);
            //?}
            camera.setPos(fromEye.x, fromEye.y - camera.getEyeHeight(), fromEye.z);
            camera.setYRot(fromYaw);
            camera.setXRot(fromPitch);
            camera.setOldPosAndRot();

            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.fov().set(FOV);
            RenderCompat.setHudHidden(mc, true);
            mc.setCameraEntity(camera);
            transitionNanos = 450_000_000L;
        } else {
            fromEye = currentEye;
            fromYaw = currentYaw;
            fromPitch = currentPitch;
            transitionNanos = 220_000_000L;
        }
        targetPos = pos.immutable();
        viewSide = side == 1 ? 1 : 0;
        startedNanos = System.nanoTime();
        updatePoseNow();
    }

    public static void adjustZoom(double scrollDelta) {
        double next = Math.max(0.68, Math.min(1.38, zoom - scrollDelta * 0.08));
        if (Math.abs(next - zoom) < 1e-4) return;
        zoom = next;
        if (isActive()) {
            fromEye = currentEye;
            fromYaw = currentYaw;
            fromPitch = currentPitch;
            startedNanos = System.nanoTime();
            transitionNanos = 160_000_000L;
        }
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (!isActive()) return;
        if (mc.level == null || mc.player == null) {
            reset();
            return;
        }
        if (RenderCompat.getScreen(mc) instanceof BoardTableScreen) {
            pausedInMenu = false;
            updatePoseNow();
            return;
        }
        if (pausedInMenu) {
            if (RenderCompat.getScreen(mc) instanceof PauseScreen || RenderCompat.getScreen(mc) != null) {
                // Stay in fixed 3D camera while inside MC's ESC / Options menus
                updatePoseNow();
                return;
            }
            // User clicked "Back to Game" from PauseScreen -> restore BoardTableScreen seamlessly!
            pausedInMenu = false;
            RenderCompat.setScreen(mc, new BoardTableScreen(targetPos));
            updatePoseNow();
            return;
        }
        reset();
    }

    private static void updatePoseNow() {
        Minecraft mc = Minecraft.getInstance();
        if (camera == null || targetPos == null || mc.level == null) return;
        BlockState state = mc.level.getBlockState(targetPos);
        if (!(state.getBlock() instanceof BoardTableBlock tableBlock)) {
            reset();
            return;
        }

        Direction facing = state.getValue(BoardTableBlock.FACING);
        Direction seatDir = viewSide == 0 ? facing : facing.getOpposite();
        double topY = tableBlock.getTableTopY(state);

        Vec3 lookTarget = new Vec3(
                targetPos.getX() + 0.5,
                targetPos.getY() + topY,
                targetPos.getZ() + 0.5
        );

        BoardGameType gType = tableBlock.getDefaultGameType();
        double backDist = gType.cameraBack() * zoom;
        double height = gType.cameraHeight() * zoom;
        Vec3 goalEye = new Vec3(
                lookTarget.x + seatDir.getStepX() * backDist,
                lookTarget.y + height,
                lookTarget.z + seatDir.getStepZ() * backDist
        );

        Vec3 delta = lookTarget.subtract(goalEye);
        double horiz = Math.hypot(delta.x, delta.z);
        float goalYaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        float goalPitch = (float) Math.toDegrees(-Math.atan2(delta.y, horiz));

        float t = Math.max(0f, Math.min(1f, (System.nanoTime() - startedNanos) / (float) transitionNanos));
        float eased = t * t * (3f - 2f * t);

        currentEye = fromEye.lerp(goalEye, eased);
        currentYaw = fromYaw + Mth.wrapDegrees(goalYaw - fromYaw) * eased;
        currentPitch = fromPitch + (goalPitch - fromPitch) * eased;

        camera.setOldPosAndRot();
        camera.setPos(currentEye.x, currentEye.y - camera.getEyeHeight(), currentEye.z);
        camera.setYRot(currentYaw);
        camera.setXRot(currentPitch);
    }

    public record BoardRay(Vec3 eye, Vec3 direction) {
        @Nullable
        public Vec3 hitPlane(double y) {
            if (Math.abs(direction.y) < 1e-6) return null;
            double distance = (y - eye.y) / direction.y;
            return distance > 0 && distance <= 16 ? eye.add(direction.scale(distance)) : null;
        }
    }

    @Nullable
    public static BoardRay boardRay(double mouseX, double mouseY, int screenW, int screenH) {
        if (!isActive() || screenW <= 0 || screenH <= 0) return null;
        Minecraft mc = Minecraft.getInstance();
        int winW = mc.getWindow().getWidth();
        int winH = mc.getWindow().getHeight();
        if (winW <= 0 || winH <= 0) return null;

        Camera cam = RenderCompat.mainCamera(mc);
        Vec3 eye = RenderCompat.camPos(cam);
        Vector3f lookF = RenderCompat.camLook(cam);
        Vector3f leftF = RenderCompat.camLeft(cam);
        Vector3f upF = RenderCompat.camUp(cam);

        Vec3 forward = new Vec3(lookF.x(), lookF.y(), lookF.z()).normalize();
        Vec3 right = new Vec3(-leftF.x(), -leftF.y(), -leftF.z()).normalize();
        Vec3 up = new Vec3(upF.x(), upF.y(), upF.z()).normalize();

        double aspect = (double) winW / (double) winH;
        double ndcX = (2.0 * mouseX / screenW) - 1.0;
        double ndcY = 1.0 - (2.0 * mouseY / screenH);

        double fovDeg = mc.options.fov().get();
        double tanHalfY = Math.tan(Math.toRadians(fovDeg * 0.5));
        double tanHalfX = tanHalfY * aspect;

        Vec3 rayDir = forward
                .add(right.scale(ndcX * tanHalfX))
                .add(up.scale(ndcY * tanHalfY))
                .normalize();

        return new BoardRay(eye, rayDir);
    }

    public static void reset() {
        pausedInMenu = false;
        if (camera == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.getCameraEntity() == camera) {
            mc.setCameraEntity(mc.player);
        }
        mc.options.fov().set(oldFov);
        RenderCompat.setHudHidden(mc, oldHideGui);
        mc.options.setCameraType(oldPerspective);
        camera = null;
        targetPos = null;
        zoom = 1.0;
    }
}
