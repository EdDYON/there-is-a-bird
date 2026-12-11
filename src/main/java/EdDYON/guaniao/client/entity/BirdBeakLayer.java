package EdDYON.guaniao.client.entity;

import EdDYON.guaniao.content.bird.BirdLifeSignals;
import EdDYON.guaniao.content.earthworm.EarthwormEntity;
import EdDYON.guaniao.client.entity.earthworm.EarthwormRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/** Held live prey and a tiny visual tuft follow the model's animated beak. */
public final class BirdBeakLayer<T extends Mob & GeoEntity> extends GeoRenderLayer<T> {
    private static final ItemStack WOOL = new ItemStack(Items.WHITE_WOOL);
    public BirdBeakLayer(GeoRenderer<T> renderer) { super(renderer); }
    @Override
    public void renderForBone(PoseStack pose, T bird, GeoBone bone, RenderType type, MultiBufferSource buffers,
            VertexConsumer vertices, float partial, int light, int overlay) {
        EarthwormEntity worm = EarthwormEntity.carriedBy(bird);
        boolean wool = BirdLifeSignals.phase(bird) == BirdLifeSignals.Phase.CARRY_WOOL;
        boolean harvest = EdDYON.guaniao.content.village.GuardianBirdBehavior.carrying(bird.getMainHandItem());
        if (worm == null && !wool && !harvest) return;
        // A separate beak bone (woodcock) includes its long bill; other models put bill cubes on the head.
        if (!bone.getName().equals("beak") && (!bone.getName().equals("head") || hasBeak(bone))) return;
        float front = Float.POSITIVE_INFINITY, y = 0, x = 0;
        for (var cube : bone.getCubes()) for (var quad : cube.quads()) if (quad != null) for (var vertex : quad.vertices()) {
            var point = vertex.position();
            if (point.z < front - .0001F) { front = point.z; y = point.y; x = point.x; }
        }
        // The frontmost face's center is a stable attachment, including authored bone rotations.
        float maxY = -Float.MAX_VALUE, minY = Float.MAX_VALUE, minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE;
        for (var cube : bone.getCubes()) for (var quad : cube.quads()) if (quad != null) for (var vertex : quad.vertices()) {
            var point = vertex.position();
            if (Math.abs(point.z - front) < .0001F) {
                minY = Math.min(minY, point.y); maxY = Math.max(maxY, point.y);
                minX = Math.min(minX, point.x); maxX = Math.max(maxX, point.x);
            }
        }
        if (!Float.isFinite(front)) return;
        x = (minX + maxX) * .5F; y = (minY + maxY) * .5F;
        pose.pushPose();
        try {
            pose.translate(x, y, front - .015);
            if (worm != null) EarthwormRenderer.renderHeld(worm, partial, pose, buffers, light);
            else {
                pose.scale(.10F, .07F, .09F);
                Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer().renderItem(
                        bird, harvest ? bird.getMainHandItem() : WOOL, ItemDisplayContext.FIXED, false, pose, buffers, light);
            }
        } finally { pose.popPose(); buffers.getBuffer(type); }
    }
    private static boolean hasBeak(GeoBone bone) {
        return bone.getChildBones().stream().anyMatch(child -> child.getName().equals("beak") || hasBeak(child));
    }
}
