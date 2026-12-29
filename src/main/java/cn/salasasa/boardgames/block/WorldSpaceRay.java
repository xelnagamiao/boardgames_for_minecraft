package cn.salasasa.boardgames.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Position;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;

/**
 * Projects sub-level / shipyard coordinates (Sable / Create Aeronautics, Valkyrien Skies 2)
 * back into main-world coordinates and enforces hard finite distance bounds on raycasts.
 */
public final class WorldSpaceRay {
    public static final double MAX_PICK_REACH = 64.0;

    private static volatile Bridge bridge;

    private WorldSpaceRay() {}

    public static boolean isFinite(Vec3 v) {
        return v != null && Double.isFinite(v.x) && Double.isFinite(v.y) && Double.isFinite(v.z);
    }

    public static double sanitizeReach(double reach) {
        if (!Double.isFinite(reach) || reach <= 0.0) return 0.0;
        return Math.min(reach, MAX_PICK_REACH);
    }

    public static Vec3 clampRayEnd(Vec3 start, Vec3 end, double maxDistance) {
        if (!isFinite(start)) return Vec3.ZERO;
        double limit = sanitizeReach(maxDistance);
        if (!isFinite(end) || limit <= 0.0) return start;
        Vec3 delta = end.subtract(start);
        double lenSq = delta.lengthSqr();
        if (!Double.isFinite(lenSq)) return start;
        if (lenSq <= limit * limit) return end;
        return start.add(delta.scale(limit / Math.sqrt(lenSq)));
    }

    public static boolean hasSubLevelSupport() {
        return bridge().hasProjection();
    }

    public static Vec3 toWorld(Level level, Vec3 pos) {
        if (level == null || !isFinite(pos)) return pos;
        return bridge().toWorld(level, pos);
    }

    public static Vec3 centerInWorld(Level level, BlockPos pos) {
        if (pos == null) return Vec3.ZERO;
        return toWorld(level, Vec3.atCenterOf(pos));
    }

    public static Vec3 eyePosition(Entity entity, float partialTick) {
        if (entity == null) return Vec3.ZERO;
        return bridge().eyePosition(entity, partialTick);
    }

    public static double distanceSqrInWorld(Level level, Vec3 a, Vec3 b) {
        Vec3 wa = toWorld(level, a);
        Vec3 wb = toWorld(level, b);
        if (!isFinite(wa) || !isFinite(wb)) return Double.POSITIVE_INFINITY;
        return wa.distanceToSqr(wb);
    }

    public static double hitDistance(Level level, Vec3 worldStart, Vec3 rawHitLocation) {
        if (!isFinite(worldStart) || !isFinite(rawHitLocation)) return Double.NaN;
        Vec3 worldHit = toWorld(level, rawHitLocation);
        if (!isFinite(worldHit)) return Double.NaN;
        return worldStart.distanceTo(worldHit);
    }

    public static double clampedHitDistance(Level level, Vec3 worldStart, Vec3 rawHitLocation, double maxReach) {
        double cappedReach = sanitizeReach(maxReach);
        double dist = hitDistance(level, worldStart, rawHitLocation);
        if (!Double.isFinite(dist)) return cappedReach;
        return Math.max(0.0, Math.min(cappedReach, dist));
    }

    public static double occlusionLimit(Level level, Vec3 worldStart, HitResult vanillaHit, double blockReach) {
        double cappedReach = Math.min(sanitizeReach(blockReach), FurnitureLayout.MAX_OVERHANG_PICK_DISTANCE);
        if (cappedReach <= 0.0) return 0.0;
        if (vanillaHit == null || vanillaHit.getType() == HitResult.Type.MISS) return cappedReach;
        double dist = hitDistance(level, worldStart, vanillaHit.getLocation());
        if (!Double.isFinite(dist)) return cappedReach;
        return Math.min(cappedReach, dist - 0.0001);
    }

    private static Bridge bridge() {
        Bridge b = bridge;
        if (b != null) return b;
        synchronized (WorldSpaceRay.class) {
            if (bridge == null) {
                bridge = Bridge.resolve();
            }
            return bridge;
        }
    }

    private record Bridge(MethodHandle sableProjectOut, MethodHandle sableEyePos, MethodHandle vsToWorld) {
        boolean hasProjection() {
            return sableProjectOut != null || vsToWorld != null;
        }

        Vec3 toWorld(Level level, Vec3 pos) {
            Vec3 current = pos;
            if (sableProjectOut != null) {
                try {
                    Vec3 projected = (Vec3) sableProjectOut.invokeExact(level, current);
                    if (isFinite(projected)) current = projected;
                } catch (Throwable ignored) {}
            }
            if (vsToWorld != null) {
                try {
                    Vec3 projected = (Vec3) vsToWorld.invokeExact(level, current);
                    if (isFinite(projected)) current = projected;
                } catch (Throwable ignored) {}
            }
            return current;
        }

        Vec3 eyePosition(Entity entity, float partialTick) {
            if (sableEyePos != null) {
                try {
                    Vec3 eye = (Vec3) sableEyePos.invokeExact(entity, partialTick);
                    if (isFinite(eye)) return eye;
                } catch (Throwable ignored) {}
            }
            return partialTick == 1.0f ? entity.getEyePosition() : entity.getEyePosition(partialTick);
        }

        static Bridge resolve() {
            ClassLoader loader = WorldSpaceRay.class.getClassLoader();
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            MethodHandle sableProject = null;
            MethodHandle sableEye = null;
            try {
                Class<?> sableClass = Class.forName("dev.ryanhcode.sable.Sable", true, loader);
                Field helperField = sableClass.getField("HELPER");
                Object helper = helperField.get(null);
                if (helper != null) {
                    Class<?> helperClass = helper.getClass();
                    try {
                        sableProject = lookup.findVirtual(helperClass, "projectOutOfSubLevel",
                                        MethodType.methodType(Vec3.class, Level.class, Vec3.class))
                                .bindTo(helper)
                                .asType(MethodType.methodType(Vec3.class, Level.class, Vec3.class));
                    } catch (NoSuchMethodException e) {
                        sableProject = lookup.findVirtual(helperClass, "projectOutOfSubLevel",
                                        MethodType.methodType(Vec3.class, Level.class, Position.class))
                                .bindTo(helper)
                                .asType(MethodType.methodType(Vec3.class, Level.class, Vec3.class));
                    }
                    try {
                        sableEye = lookup.findVirtual(helperClass, "getEyePositionInterpolated",
                                        MethodType.methodType(Vec3.class, Entity.class, float.class))
                                .bindTo(helper)
                                .asType(MethodType.methodType(Vec3.class, Entity.class, float.class));
                    } catch (Throwable ignored) {}
                }
            } catch (Throwable ignored) {}

            MethodHandle vsProject = null;
            try {
                Class<?> vsClass = Class.forName("org.valkyrienskies.mod.common.VSGameUtilsKt", true, loader);
                try {
                    vsProject = lookup.findStatic(vsClass, "toWorldCoordinates",
                                    MethodType.methodType(Vec3.class, Level.class, Vec3.class))
                            .asType(MethodType.methodType(Vec3.class, Level.class, Vec3.class));
                } catch (NoSuchMethodException e) {
                    vsProject = lookup.findStatic(vsClass, "toWorldCoordinates",
                                    MethodType.methodType(Vec3.class, Level.class, Position.class))
                            .asType(MethodType.methodType(Vec3.class, Level.class, Vec3.class));
                }
            } catch (Throwable ignored) {}

            return new Bridge(sableProject, sableEye, vsProject);
        }
    }
}
