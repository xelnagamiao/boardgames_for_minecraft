package cn.salasasa.boardgames.client.render;

import cn.salasasa.boardgames.BoardGamesMod;
import cn.salasasa.boardgames.client.ClientBoardSelection;
import cn.salasasa.boardgames.engine.BoardGameType;
import cn.salasasa.boardgames.engine.BoardState;
import cn.salasasa.boardgames.engine.chess.ChessEngine;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;

/** Staunton shapes in block-local coordinates, shared by rendering and mouse picking. */
public final class ChessPieces {
    public static final float BASE_Y = 0.002f;
    public static final float SELECTED_LIFT = 0.011f;
    private static final int SEGMENTS = 36;
    private static final float UNIT = 0.043f;
    private static final float[] BASE_WIDTH = {0, 0.80f, 0.91f, 0.86f, 0.97f, 0.94f, 1.00f};
    private static final ResourceLocation[][] DISC_FACES = new ResourceLocation[2][ChessEngine.KING + 1];
    private static final ResourceLocation SHADOW = BoardGamesMod.id("textures/chess/contact_shadow.png");
    private static final Mesh[] MESHES = new Mesh[ChessEngine.KING + 1];

    static {
        for (int kind = ChessEngine.PAWN; kind <= ChessEngine.KING; kind++) {
            DISC_FACES[0][kind] = BoardGamesMod.id("textures/chess/disc_light_" + kind + ".png");
            DISC_FACES[1][kind] = BoardGamesMod.id("textures/chess/disc_dark_" + kind + ".png");
            MESHES[kind] = mesh(kind);
        }
    }

    private ChessPieces() {}

    static ResourceLocation discFace(int piece) { return DISC_FACES[piece > 0 ? 0 : 1][Math.abs(piece)]; }
    static ResourceLocation shadowTexture() { return SHADOW; }

    static int displayLight(int light) {
        return LightTexture.pack(Math.max(10, LightTexture.block(light)), LightTexture.sky(light));
    }

    static void draw(VertexConsumer vc, Matrix4f mat, int code, float x, float y, float z, int light) {
        Mesh mesh = MESHES[Math.abs(code)];
        int side = code > 0 ? 0 : 1;
        for (Face face : mesh.faces) {
            face.a.draw(vc, mat, side, x, y, z, light);
            face.b.draw(vc, mat, side, x, y, z, light);
            face.c.draw(vc, mat, side, x, y, z, light);
            face.d.draw(vc, mat, side, x, y, z, light);
        }
    }

    static void drawShadow(VertexConsumer vc, Matrix4f mat, int code, float x, float z, boolean lifted, int light) {
        float base = BASE_WIDTH[Math.abs(code)] * UNIT;
        float halfX = base * 1.35f, halfZ = base * 1.54f;
        float cx = x + base * 0.12f, cz = z + base * 0.22f;
        int color = lifted ? 0x95201918 : 0xFF201918;
        shadowVertex(vc, mat, cx - halfX, cz + halfZ, 0, 1, color, light);
        shadowVertex(vc, mat, cx + halfX, cz + halfZ, 1, 1, color, light);
        shadowVertex(vc, mat, cx + halfX, cz - halfZ, 1, 0, color, light);
        shadowVertex(vc, mat, cx - halfX, cz - halfZ, 0, 0, color, light);
    }

    private static void shadowVertex(VertexConsumer vc, Matrix4f mat, float x, float z, int u, int v, int color, int light) {
        vc.addVertex(mat, x, 0.0019f, z).setColor(color).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0);
    }

    /** Returns the frontmost piece struck by a board-local ray, if any. */
    public static int[] pick(BoardState board, Vec3 eye, Vec3 ray, int selectedX, int selectedY) {
        double nearest = 16;
        int hitColumn = -1, hitRow = -1;
        Vec3 end = eye.add(ray.scale(nearest));
        for (int row = 0; row < board.height; row++) {
            double z = ClientBoardSelection.gridToBoardZ(BoardGameType.CHESS, row);
            for (int column = 0; column < board.width; column++) {
                int piece = board.pieceAt(column, row);
                if (piece == 0) continue;
                double x = ClientBoardSelection.gridToBoardX(BoardGameType.CHESS, column);
                double y = BASE_Y + (column == selectedX && row == selectedY ? SELECTED_LIFT : 0);
                Mesh mesh = MESHES[Math.abs(piece)];
                var bounds = new AABB(x - mesh.radius, y, z - mesh.radius,
                        x + mesh.radius, y + mesh.height, z + mesh.radius);
                if (bounds.clip(eye, end).isEmpty()) continue;
                Vec3 local = eye.add(-x, -y, -z);
                double distance = mesh.hit(local, ray);
                if (distance < nearest) {
                    nearest = distance;
                    hitColumn = column;
                    hitRow = row;
                    end = eye.add(ray.scale(nearest));
                }
            }
        }
        return hitColumn < 0 ? null : new int[] {hitColumn, hitRow};
    }

    private enum Surface { WOOD, BASE_RIM, CARVED }

    private record Vertex(Vec3 point, Vec3 normal, int lightWood, int darkWood) {
        void draw(VertexConsumer vc, Matrix4f mat, int side, float x, float y, float z, int light) {
            vc.addVertex(mat, x + (float) point.x, y + (float) point.y, z + (float) point.z)
                    .setColor(side == 0 ? lightWood : darkWood).setUv(0.5f, 0.5f)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                    .setNormal((float) normal.x, (float) normal.y, (float) normal.z);
        }
    }

    private record Triangle(Vec3 origin, Vec3 ab, Vec3 ac) {
        Triangle(Vertex a, Vertex b, Vertex c) {
            this(a.point, b.point.subtract(a.point), c.point.subtract(a.point));
        }

        double hit(Vec3 eye, Vec3 ray) {
            Vec3 p = ray.cross(ac);
            double det = ab.dot(p);
            if (Math.abs(det) < 1e-10) return Double.POSITIVE_INFINITY;
            Vec3 t = eye.subtract(origin);
            double u = t.dot(p) / det;
            if (u < 0 || u > 1) return Double.POSITIVE_INFINITY;
            Vec3 q = t.cross(ab);
            double v = ray.dot(q) / det;
            if (v < 0 || u + v > 1) return Double.POSITIVE_INFINITY;
            double distance = ac.dot(q) / det;
            return distance > 0 ? distance : Double.POSITIVE_INFINITY;
        }
    }

    private record Face(Vertex a, Vertex b, Vertex c, Vertex d, Triangle first, Triangle second) {
        Face(Vertex a, Vertex b, Vertex c, Vertex d) {
            this(a, b, c, d, new Triangle(a, b, c), new Triangle(a, c, d));
        }
    }

    private record Mesh(List<Face> faces, double radius, double height) {
        double hit(Vec3 eye, Vec3 ray) {
            double nearest = Double.POSITIVE_INFINITY;
            for (Face face : faces) nearest = Math.min(nearest, Math.min(face.first.hit(eye, ray), face.second.hit(eye, ray)));
            return nearest;
        }
    }

    private static Mesh mesh(int kind) {
        Builder mesh = new Builder();
        float width = BASE_WIDTH[kind];
        mesh.lathe(Surface.BASE_RIM, 0, 0, 0.78f * width, 0, 0.94f * width, 0.036f,
                1.00f * width, 0.094f, 1.00f * width, 0.16f);
        mesh.lathe(Surface.WOOD, 1.00f * width, 0.16f, 1.00f * width, 0.23f,
                0.90f * width, 0.33f, 0.69f * width, 0.39f, 0.53f * width, 0.51f);
        switch (kind) {
            case ChessEngine.PAWN -> {
                mesh.lathe(Surface.WOOD, 0.53f * width, 0.51f, 0.32f, 0.80f, 0.30f, 0.96f,
                        0.47f, 1.02f, 0.48f, 1.10f, 0.31f, 1.15f);
                mesh.ball(0, 1.49f, 0, 0.44f, 0.46f, Surface.WOOD);
            }
            case ChessEngine.ROOK -> {
                mesh.lathe(Surface.WOOD, 0.53f * width, 0.51f, 0.55f, 0.67f, 0.47f, 1.36f,
                        0.51f, 1.48f, 0.73f, 1.58f, 0.78f, 1.70f);
                mesh.turret();
            }
            case ChessEngine.KNIGHT -> {
                mesh.lathe(Surface.WOOD, 0.53f * width, 0.51f, 0.60f, 0.60f, 0.61f, 0.74f, 0, 0.74f);
                mesh.horse();
            }
            case ChessEngine.BISHOP -> {
                mesh.stem(width, 1.56f);
                mesh.mitre();
                mesh.ball(0, 2.66f, 0, 0.11f, 0.12f, Surface.WOOD);
            }
            case ChessEngine.QUEEN -> {
                mesh.stem(width, 1.70f);
                mesh.coronet();
                mesh.ball(0, 2.74f, 0, 0.20f, 0.21f, Surface.WOOD);
            }
            case ChessEngine.KING -> {
                mesh.stem(width, 1.83f);
                mesh.lathe(Surface.WOOD, 0.53f, 1.83f, 0.43f, 1.94f, 0.58f, 2.10f,
                        0.58f, 2.32f, 0.34f, 2.52f, 0.24f, 2.66f, 0, 2.66f);
                mesh.box(-0.13f, 2.64f, -0.14f, 0.13f, 3.35f, 0.14f, Surface.WOOD);
                mesh.box(-0.49f, 2.91f, -0.14f, -0.13f, 3.14f, 0.14f, Surface.WOOD);
                mesh.box(0.13f, 2.91f, -0.14f, 0.49f, 3.14f, 0.14f, Surface.WOOD);
            }
        }
        return new Mesh(List.copyOf(mesh.faces), mesh.radius, mesh.top);
    }

    private static final class Builder {
        private final List<Face> faces = new ArrayList<>();
        private double top;
        private double radius;

        void stem(float width, float shoulder) {
            lathe(Surface.WOOD, 0.53f * width, 0.51f, 0.48f, 0.62f, 0.31f, 1.0f,
                    0.29f, shoulder - 0.30f, 0.37f, shoulder - 0.21f,
                    0.54f, shoulder - 0.14f, 0.54f, shoulder - 0.04f, 0.53f, shoulder);
        }

        void lathe(Surface surface, float... profile) {
            for (int k = 0; k + 3 < profile.length; k += 2) {
                float r0 = profile[k], y0 = profile[k + 1], r1 = profile[k + 2], y1 = profile[k + 3];
                float dr = r1 - r0, dy = y1 - y0;
                Vec3 normal = new Vec3(dy, -dr, 0).normalize();
                for (int i = 0; i < SEGMENTS; i++) {
                    double a = angle(i), b = angle(i + 1);
                    face(polar(r0, y0, a), polar(r1, y1, a), polar(r1, y1, b), polar(r0, y0, b),
                            radial(normal, a), radial(normal, a), radial(normal, b), radial(normal, b), surface);
                }
            }
        }

        void ball(double x, double y, double z, double radius, double height, Surface surface) {
            Vec3 offset = new Vec3(x, y, z);
            for (int row = 0; row < 8; row++) {
                double a = Math.PI * (row / 8.0 - 0.5), b = a + Math.PI / 8;
                for (int i = 0; i < SEGMENTS; i += 2) {
                    Vec3 p = polar(Math.cos(a), Math.sin(a), angle(i));
                    Vec3 q = polar(Math.cos(b), Math.sin(b), angle(i));
                    Vec3 r = polar(Math.cos(b), Math.sin(b), angle(i + 2));
                    Vec3 s = polar(Math.cos(a), Math.sin(a), angle(i + 2));
                    face(ellipsoid(p, offset, radius, height), ellipsoid(q, offset, radius, height),
                            ellipsoid(r, offset, radius, height), ellipsoid(s, offset, radius, height),
                            p, q, r, s, surface);
                }
            }
        }

        void turret() {
            lathe(Surface.WOOD, 0.78f, 1.70f, 0.78f, 1.82f, 0.52f, 1.82f);
            lathe(Surface.CARVED, 0.52f, 1.82f, 0.49f, 1.57f, 0, 1.57f);
            for (int i = 0; i < SEGMENTS; i++) {
                int slot = i % 9;
                if (slot < 2 || slot > 6) continue;
                double a = angle(i), b = angle(i + 1);
                Vec3 outerA = polar(0.78, 1.82, a), outerB = polar(0.78, 1.82, b);
                Vec3 innerA = polar(0.52, 1.82, a), innerB = polar(0.52, 1.82, b);
                Vec3 rise = new Vec3(0, 0.39, 0);
                Vec3 topOuterA = outerA.add(rise), topOuterB = outerB.add(rise);
                Vec3 topInnerA = innerA.add(rise), topInnerB = innerB.add(rise);
                quad(outerA, topOuterA, topOuterB, outerB, Surface.WOOD);
                quad(topOuterA, topInnerA, topInnerB, topOuterB, Surface.WOOD);
                quad(topInnerA, innerA, innerB, topInnerB, Surface.CARVED);
                if (slot == 2) quad(outerA, innerA, topInnerA, topOuterA, Surface.WOOD);
                if (slot == 6) quad(outerB, topOuterB, topInnerB, innerB, Surface.WOOD);
            }
        }

        void coronet() {
            lathe(Surface.WOOD, 0.53f, 1.70f, 0.43f, 1.80f, 0.56f, 2.00f, 0.69f, 2.20f);
            for (int i = 0; i < SEGMENTS; i++) {
                double a = angle(i), b = angle(i + 1);
                double ya = 2.47 + 0.24 * Math.cos(6 * a);
                double yb = 2.47 + 0.24 * Math.cos(6 * b);
                Vec3 outerA = polar(0.73, ya, a), outerB = polar(0.73, yb, b);
                Vec3 innerA = polar(0.54, ya - 0.05, a), innerB = polar(0.54, yb - 0.05, b);
                quad(polar(0.69, 2.20, a), outerA, outerB, polar(0.69, 2.20, b), Surface.WOOD);
                quad(outerA, innerA, innerB, outerB, Surface.WOOD);
                quad(innerA, polar(0.37, 2.12, a), polar(0.37, 2.12, b), innerB, Surface.CARVED);
                quad(polar(0.37, 2.12, a), new Vec3(0, 2.12, 0),
                        new Vec3(0, 2.12, 0), polar(0.37, 2.12, b), Surface.CARVED);
            }
            lathe(Surface.WOOD, 0.23f, 2.11f, 0.18f, 2.57f);
        }

        void mitre() {
            lathe(Surface.WOOD, 0.53f, 1.56f, 0.38f, 1.66f, 0.53f, 1.89f, 0.52f, 2.02f);
            double[] radius = {0.52, 0.47, 0.30, 0.10, 0};
            double[] height = {2.02, 2.20, 2.47, 2.64, 2.66};
            // Split the cap into bevelled halves, cutting a diagonal slot into both sides.
            for (int side : new int[] {-1, 1}) {
                for (int row = 0; row + 1 < radius.length; row++) {
                    for (int i = 0; i < SEGMENTS / 2; i++) {
                        Vec3 a = mitrePoint(side, radius[row], height[row], i);
                        Vec3 b = mitrePoint(side, radius[row + 1], height[row + 1], i);
                        Vec3 c = mitrePoint(side, radius[row + 1], height[row + 1], i + 1);
                        Vec3 d = mitrePoint(side, radius[row], height[row], i + 1);
                        if (side > 0) quad(d, c, b, a, Surface.WOOD);
                        else quad(a, b, c, d, Surface.WOOD);
                    }
                    Vec3 a = mitrePoint(side, radius[row], height[row], 0);
                    Vec3 b = mitrePoint(side, radius[row + 1], height[row + 1], 0);
                    Vec3 c = mitrePoint(side, radius[row + 1], height[row + 1], SEGMENTS / 2);
                    Vec3 d = mitrePoint(side, radius[row], height[row], SEGMENTS / 2);
                    if (side > 0) quad(a, b, c, d, Surface.CARVED);
                    else quad(d, c, b, a, Surface.CARVED);
                }
            }
        }

        private Vec3 mitrePoint(int side, double radius, double y, int index) {
            double slot = Math.min(radius, Math.min((y - 2.02) * 1.15, (2.66 - y) * 1.10));
            double angle = angle(index);
            double z = Math.sqrt(radius * radius - slot * slot) * Math.cos(angle);
            double x = side * (slot + (radius - slot) * Math.sin(angle));
            return new Vec3(x * 0.82 + z * 0.57, y, z * 0.82 - x * 0.57);
        }

        void horse() {
            double[][] outline = {{-0.56, 0.73}, {0.51, 0.73}, {0.45, 0.91}, {0.31, 1.17},
                    {0.17, 1.37}, {0.29, 1.46}, {0.62, 1.44}, {0.76, 1.55}, {0.77, 1.69},
                    {0.64, 1.85}, {0.48, 2.01}, {0.29, 2.12}, {0.16, 2.22}, {0.11, 2.62},
                    {0.02, 2.55}, {-0.12, 2.37}, {-0.31, 2.52}, {-0.38, 2.27},
                    {-0.54, 2.17}, {-0.66, 1.96}, {-0.75, 1.71}, {-0.74, 1.43}, {-0.68, 1.08}};
            double[] thickness = {0.36, 0.33, 0.33, 0.32, 0.30, 0.26, 0.22, 0.23, 0.24,
                    0.26, 0.29, 0.32, 0.31, 0.11, 0.15, 0.25, 0.12, 0.32, 0.36, 0.35, 0.36, 0.37, 0.36};
            for (int i = 0; i < outline.length; i++) {
                int j = (i + 1) % outline.length;
                Vec3 a = horsePoint(outline[i][0], outline[i][1], thickness[i]);
                Vec3 b = horsePoint(outline[j][0], outline[j][1], thickness[j]);
                Vec3 c = horsePoint(outline[j][0], outline[j][1], -thickness[j]);
                Vec3 d = horsePoint(outline[i][0], outline[i][1], -thickness[i]);
                Surface edge = i >= 17 && i <= 21 ? Surface.CARVED : Surface.WOOD;
                quad(a, d, c, b, edge);
                horseCheek(outline[i], outline[j], a, b, 1);
                horseCheek(outline[j], outline[i], c, d, -1);
            }
            // The eye follows the two cheeks, with a recessed-looking dark center.
            for (int side : new int[] {-1, 1}) {
                Vec3 a = horsePoint(0.32, 1.99, side * 0.327);
                Vec3 b = horsePoint(0.42, 1.98, side * 0.321);
                Vec3 c = horsePoint(0.39, 1.90, side * 0.330);
                Vec3 d = horsePoint(0.30, 1.90, side * 0.340);
                if (side > 0) quad(a, d, c, b, Surface.BASE_RIM);
                else quad(a, b, c, d, Surface.BASE_RIM);
            }
        }

        private void horseCheek(double[] from, double[] to, Vec3 outerA, Vec3 outerB, int side) {
            Vec3 center = horsePoint(-0.10, 1.67, side * 0.44);
            Vec3 innerA = horsePoint(from[0] * 0.77 - 0.023, from[1] * 0.77 + 0.384, side * 0.40);
            Vec3 innerB = horsePoint(to[0] * 0.77 - 0.023, to[1] * 0.77 + 0.384, side * 0.40);
            quad(innerA, outerA, outerB, innerB, Surface.WOOD);
            quad(center, innerA, innerB, innerB, Surface.WOOD);
        }

        private Vec3 horsePoint(double x, double y, double z) {
            return new Vec3(x * 0.93 + z * 0.37, y, z * 0.93 - x * 0.37);
        }

        void box(float x0, float y0, float z0, float x1, float y1, float z1, Surface surface) {
            Vec3 a = new Vec3(x0, y0, z0), b = new Vec3(x1, y0, z0), c = new Vec3(x1, y1, z0), d = new Vec3(x0, y1, z0);
            Vec3 e = new Vec3(x0, y0, z1), f = new Vec3(x1, y0, z1), g = new Vec3(x1, y1, z1), h = new Vec3(x0, y1, z1);
            quad(d, h, g, c, surface);
            quad(e, f, g, h, surface);
            quad(b, a, d, c, surface);
            quad(a, e, h, d, surface);
            quad(f, b, c, g, surface);
            quad(a, b, f, e, surface);
        }

        void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, Surface surface) {
            Vec3 normal = b.subtract(a).cross(c.subtract(a)).normalize();
            if (normal.lengthSqr() > 0) face(a, b, c, d, normal, normal, normal, normal, surface);
        }

        private void face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 na, Vec3 nb, Vec3 nc, Vec3 nd, Surface surface) {
            top = Math.max(top, UNIT * Math.max(Math.max(a.y, b.y), Math.max(c.y, d.y)));
            radius = Math.max(radius, UNIT * Math.max(Math.max(horizontalExtent(a), horizontalExtent(b)),
                    Math.max(horizontalExtent(c), horizontalExtent(d))));
            faces.add(new Face(vertex(a, na, surface), vertex(b, nb, surface),
                    vertex(c, nc, surface), vertex(d, nd, surface)));
        }

        private static double horizontalExtent(Vec3 point) {
            return Math.max(Math.abs(point.x), Math.abs(point.z));
        }

        private static Vec3 radial(Vec3 norm, double angle) { return polar(norm.x, norm.y, angle); }
        private static Vec3 polar(double radius, double y, double angle) {
            return new Vec3(radius * Math.cos(angle), y, radius * Math.sin(angle));
        }

        private static double angle(int index) { return index * Math.PI * 2 / SEGMENTS; }

        private static Vec3 ellipsoid(Vec3 direction, Vec3 offset, double radius, double height) {
            return offset.add(direction.multiply(radius, height, radius));
        }

        private static Vertex vertex(Vec3 point, Vec3 normal, Surface surface) {
            double key = Math.max(0, -0.47 * normal.x + 0.79 * normal.y + 0.39 * normal.z);
            double fill = Math.max(0, 0.50 * normal.x + 0.47 * normal.y - 0.72 * normal.z);
            double gloss = Math.pow(Math.max(0, 0.21 * normal.x + 0.92 * normal.y - 0.32 * normal.z), 12);
            double tint = surface == Surface.CARVED ? 0.72 : 1;
            int pale = surface == Surface.BASE_RIM ? 0x986337 : 0xDFAB65;
            int dark = surface == Surface.BASE_RIM ? 0x3D3432 : 0x464B55;
            return new Vertex(point.scale(UNIT), normal,
                    shade(pale, tint * (0.72 + 0.32 * key + 0.17 * fill), 17 * gloss * tint),
                    shade(dark, tint * (0.63 + 0.48 * key + 0.32 * fill), 29 * gloss * tint));
        }

        private static int shade(int color, double factor, double gloss) {
            int rgba = 0xFF000000;
            for (int shift = 0; shift <= 16; shift += 8) {
                int channel = (color >> shift) & 255;
                rgba |= Math.min(255, (int) (channel * factor + gloss)) << shift;
            }
            return rgba;
        }
    }
}
