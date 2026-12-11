package EdDYON.guaniao.content.bird.ostrich;

import EdDYON.guaniao.GuaniaoMod;
import net.minecraft.resources.ResourceLocation;

public final class OstrichDefinition {
    public static final String ENTITY_ID = "ostrich";
    public static final String SPAWN_EGG_ID = "ostrich_spawn_egg";
    public static final int SPAWN_EGG_BASE_COLOR = 0x272425;
    public static final int SPAWN_EGG_SPOT_COLOR = 0xD3B9A7;
    public static final float WIDTH = 1.1F;
    public static final float HEIGHT = 2.7F;
    public static final double MAX_HEALTH = 40.0D;
    public static final double WALK_SPEED = 0.30D;
    public static final double PANIC_SPEED = 1.65D;
    public static final ResourceLocation MODEL = resource("geo/ostrich.geo.json");
    public static final ResourceLocation TEXTURE = resource("textures/entity/ostrich.png");
    public static final ResourceLocation ANIMATION = resource("animations/ostrich.animation.json");

    private OstrichDefinition() { }

    private static ResourceLocation resource(String path) {
        return new ResourceLocation(GuaniaoMod.MOD_ID, path);
    }
}
