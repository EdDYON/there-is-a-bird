package EdDYON.guaniao.content.bird.scale;

import EdDYON.guaniao.content.bird.flight.BirdPerchSupport;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;

/** Extends native ray picking to the normal visual body without changing physical collisions. */
public final class BirdModelPicking {
    private static final float PICK_TOLERANCE = 0.025F;

    private BirdModelPicking() { }

    public static float pickRadius(Entity bird, ScalableBirdModel model, float inheritedRadius) {
        // An inflated head passenger can contain its owner's eyes and intercept
        // every ground click. Keep its original selectable box while mounted.
        if (bird.isPassenger()) return inheritedRadius;
        BirdModelScaleProfile profile = model.modelScaleProfile();
        float visibleHeight = profile.targetHeightBlocks()
                * BirdModelScale.sanitize(model.getIndividualModelScale(), profile);
        // Use the normal authored size, not the temporary April Fools multiplier.
        float heightDifference = Math.max(0.0F, visibleHeight - bird.getBbHeight());
        return Math.max(inheritedRadius, heightDifference + PICK_TOLERANCE);
    }

    /** Follow the visible perch position without inflating empty space on every side. */
    public static AABB raycastBox(Entity entity) {
        AABB physical = entity.getBoundingBox();
        double drop = BirdPerchSupport.visibleDrop(entity);
        return drop > 0 ? physical.move(0, -drop, 0) : physical;
    }
}
