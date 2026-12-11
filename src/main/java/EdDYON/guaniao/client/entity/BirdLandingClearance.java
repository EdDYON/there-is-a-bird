package EdDYON.guaniao.client.entity;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.WallBlock;
import EdDYON.guaniao.content.bird.flight.BirdPerchSupport;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Measures the actual posed surface during contact, including authored animation transitions. */
final class BirdLandingClearance implements VertexConsumer {
    private final Mob bird;
    private final Matrix4f toEntity;
    private final Vec3 origin;
    private final double supportRise;
    private final double supportDepth;
    private final double[] faceVertices = new double[12], clipA = new double[30], clipB = new double[30];
    private double minX, minY, minZ, maxX, maxY, maxZ, lift;
    private int vertices;

    BirdLandingClearance(Mob bird, Matrix4f toEntity, float partial) {
        this(bird, toEntity, partial, .12);
    }

    BirdLandingClearance(Mob bird, Matrix4f toEntity, float partial, double supportRise) {
        this.bird = bird;
        this.toEntity = toEntity;
        this.supportRise = supportRise;
        this.supportDepth = .6 + BirdPerchSupport.visibleDrop(bird);
        this.origin = new Vec3(Mth.lerp(partial, bird.xo, bird.getX()), Mth.lerp(partial, bird.yo, bird.getY()),
                Mth.lerp(partial, bird.zo, bird.getZ()));
    }

    double lift() { return Math.min(.40, this.lift); }

    @Override
    public VertexConsumer vertex(double x, double y, double z) {
        Vector4f point = toEntity.transform(new Vector4f((float)x, (float)y, (float)z, 1));
        x = point.x + origin.x; y = point.y + origin.y; z = point.z + origin.z;
        faceVertices[vertices * 3] = x;
        faceVertices[vertices * 3 + 1] = y;
        faceVertices[vertices * 3 + 2] = z;
        if (vertices == 0) { minX = maxX = x; minY = maxY = y; minZ = maxZ = z; }
        else {
            minX = Math.min(minX, x); minY = Math.min(minY, y); minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x); maxY = Math.max(maxY, y); maxZ = Math.max(maxZ, z);
        }
        return this;
    }

    @Override
    public void endVertex() {
        if (++vertices < 4) return;
        vertices = 0;
        if (minY > origin.y + supportRise || maxY < origin.y - supportDepth) return;
        AABB face = new AABB(minX, minY, minZ, maxX, maxY, maxZ).inflate(.001);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = Mth.floor(minX); x <= Mth.floor(maxX); x++)
            for (int z = Mth.floor(minZ); z <= Mth.floor(maxZ); z++) {
                if (!bird.level().hasChunk(x >> 4, z >> 4)) continue;
                // Bath rims and fence collision shapes can extend above their block cell.
                for (int y = Mth.floor(Math.max(minY, origin.y - supportDepth)) - 1; y <= Mth.floor(Math.min(maxY, origin.y + supportRise)); y++) {
                    pos.set(x, y, z);
                    var state = bird.level().getBlockState(pos);
                    var shape = state.getBlock() instanceof FenceBlock || state.getBlock() instanceof WallBlock
                            ? state.getShape(bird.level(), pos) : state.getCollisionShape(bird.level(), pos);
                    for (AABB local : shape.toAabbs()) {
                        AABB solid = local.move(pos);
                        if (solid.maxY <= origin.y + supportRise && face.intersects(solid)) {
                            double lowest = clippedLowest(solid);
                            if (Double.isFinite(lowest)) lift = Math.max(lift, solid.maxY - lowest + .003);
                        }
                    }
                }
            }
    }

    /** Clip a posed face to the support footprint; an overhanging tail tip is not on the post. */
    private double clippedLowest(AABB solid) {
        System.arraycopy(faceVertices, 0, clipA, 0, 12);
        int count = clip(clipA, 4, clipB, 0, solid.minX, true);
        count = clip(clipB, count, clipA, 0, solid.maxX, false);
        count = clip(clipA, count, clipB, 2, solid.minZ, true);
        count = clip(clipB, count, clipA, 2, solid.maxZ, false);
        double low = Double.POSITIVE_INFINITY, high = Double.NEGATIVE_INFINITY;
        for (int i = 0; i < count; i++) { low = Math.min(low, clipA[i * 3 + 1]); high = Math.max(high, clipA[i * 3 + 1]); }
        return high >= solid.minY - .001 && low <= solid.maxY + .001 ? low : Double.POSITIVE_INFINITY;
    }

    private static int clip(double[] input, int count, double[] output, int axis, double boundary, boolean above) {
        if (count == 0) return 0;
        int written = 0, previous = count - 1;
        for (int current = 0; current < count; previous = current++) {
            double a = input[previous * 3 + axis], b = input[current * 3 + axis];
            boolean inA = above ? a >= boundary : a <= boundary;
            boolean inB = above ? b >= boundary : b <= boundary;
            if (inA != inB) {
                double t = (boundary - a) / (b - a);
                if (t > 1.0E-9 && t < 1 - 1.0E-9) {
                    for (int component = 0; component < 3; component++)
                        output[written * 3 + component] = input[previous * 3 + component]
                                + t * (input[current * 3 + component] - input[previous * 3 + component]);
                    written++;
                }
            }
            if (inB) {
                System.arraycopy(input, current * 3, output, written * 3, 3);
                written++;
            }
        }
        return written;
    }

    @Override public VertexConsumer color(int r, int g, int b, int a) { return this; }
    @Override public VertexConsumer uv(float u, float v) { return this; }
    @Override public VertexConsumer overlayCoords(int u, int v) { return this; }
    @Override public VertexConsumer uv2(int u, int v) { return this; }
    @Override public VertexConsumer normal(float x, float y, float z) { return this; }
    @Override public void defaultColor(int r, int g, int b, int a) { }
    @Override public void unsetDefaultColor() { }
}
