//? if >=1.21.9 {
/*package cn.salasasa.boardgames.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
//? if >=1.21.11 {
/^import net.minecraft.client.renderer.rendertype.RenderType;
^///?} else {
import net.minecraft.client.renderer.RenderType;
//?}

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

// Lightweight RenderBuffers shim that records pre-transformed vertices per RenderType
// into flat primitive arrays and replays them into 1.21.9+/26.x SubmitNodeCollector.submitCustomGeometry.
// Allows all 3D board/piece/furniture geometry code to remain shared across 1.21.1, 1.21.11, and 26.x.
public final class SubmitBufferSource implements RenderBuffers {
    private static final int FLAG_COLOR = 1;
    private static final int FLAG_UV = 2;
    private static final int FLAG_UV1 = 4;
    private static final int FLAG_UV2 = 8;
    private static final int FLAG_UV3 = 16;
    private static final int FLAG_NORMAL = 32;
    private static final int FLAG_LINE_WIDTH = 64;
    private static final int INT_STRIDE = 6;
    //? if >=26.3 {
    /^private static final int FLOAT_STRIDE = 11;
    ^///?} else {
    private static final int FLOAT_STRIDE = 9;
    //?}

    private final Map<RenderType, RecordingConsumer> consumers = new LinkedHashMap<>();

    @Override
    public VertexConsumer getBuffer(RenderType renderType) {
        return consumers.computeIfAbsent(renderType, k -> new RecordingConsumer());
    }

    public void flush(SubmitNodeCollector collector) {
        PoseStack identity = new PoseStack();
        for (var entry : consumers.entrySet()) {
            RecordingConsumer consumer = entry.getValue();
            int count = consumer.count;
            if (count == 0) continue;
            int[] ints = consumer.ints;
            float[] floats = consumer.floats;
            collector.submitCustomGeometry(identity, entry.getKey(), (pose, out) -> {
                for (int i = 0; i < count; i++) {
                    int ib = i * INT_STRIDE;
                    int fb = i * FLOAT_STRIDE;
                    int flags = ints[ib];
                    out.addVertex(floats[fb], floats[fb + 1], floats[fb + 2]);
                    if ((flags & FLAG_COLOR) != 0) {
                        int argb = ints[ib + 1];
                        out.setColor((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF);
                    }
                    if ((flags & FLAG_UV) != 0) out.setUv(floats[fb + 3], floats[fb + 4]);
                    if ((flags & FLAG_UV1) != 0) out.setUv1(ints[ib + 2], ints[ib + 3]);
                    if ((flags & FLAG_UV2) != 0) out.setUv2(ints[ib + 4], ints[ib + 5]);
                    //? if >=26.3 {
                    /^if ((flags & FLAG_UV3) != 0) out.setUv3(floats[fb + 9], floats[fb + 10]);
                    ^///?}
                    if ((flags & FLAG_NORMAL) != 0) out.setNormal(floats[fb + 5], floats[fb + 6], floats[fb + 7]);
                    if ((flags & FLAG_LINE_WIDTH) != 0) out.setLineWidth(floats[fb + 8]);
                }
            });
        }
    }

    private static final class RecordingConsumer implements VertexConsumer {
        int capacity = 32;
        int count;
        int[] ints = new int[32 * INT_STRIDE];
        float[] floats = new float[32 * FLOAT_STRIDE];
        private int last = -1;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (count == capacity) {
                capacity <<= 1;
                ints = Arrays.copyOf(ints, capacity * INT_STRIDE);
                floats = Arrays.copyOf(floats, capacity * FLOAT_STRIDE);
            }
            last = count++;
            ints[last * INT_STRIDE] = 0;
            int fb = last * FLOAT_STRIDE;
            floats[fb] = x;
            floats[fb + 1] = y;
            floats[fb + 2] = z;
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            if (last >= 0) {
                int ib = last * INT_STRIDE;
                ints[ib] |= FLAG_COLOR;
                ints[ib + 1] = ((a & 0xFF) << 24) | ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
            }
            return this;
        }

        @Override
        public VertexConsumer setColor(int argb) {
            if (last >= 0) {
                int ib = last * INT_STRIDE;
                ints[ib] |= FLAG_COLOR;
                ints[ib + 1] = argb;
            }
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            if (last >= 0) {
                ints[last * INT_STRIDE] |= FLAG_UV;
                int fb = last * FLOAT_STRIDE;
                floats[fb + 3] = u;
                floats[fb + 4] = v;
            }
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            if (last >= 0) {
                int ib = last * INT_STRIDE;
                ints[ib] |= FLAG_UV1;
                ints[ib + 2] = u;
                ints[ib + 3] = v;
            }
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            if (last >= 0) {
                int ib = last * INT_STRIDE;
                ints[ib] |= FLAG_UV2;
                ints[ib + 4] = u;
                ints[ib + 5] = v;
            }
            return this;
        }

        //? if >=26.3 {
        /^@Override
        public VertexConsumer setUv3(float u, float v) {
            if (last >= 0) {
                ints[last * INT_STRIDE] |= FLAG_UV3;
                int fb = last * FLOAT_STRIDE;
                floats[fb + 9] = u;
                floats[fb + 10] = v;
            }
            return this;
        }
        ^///?}

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            if (last >= 0) {
                ints[last * INT_STRIDE] |= FLAG_NORMAL;
                int fb = last * FLOAT_STRIDE;
                floats[fb + 5] = x;
                floats[fb + 6] = y;
                floats[fb + 7] = z;
            }
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            if (last >= 0) {
                ints[last * INT_STRIDE] |= FLAG_LINE_WIDTH;
                floats[last * FLOAT_STRIDE + 8] = width;
            }
            return this;
        }
    }
}
*///?}
