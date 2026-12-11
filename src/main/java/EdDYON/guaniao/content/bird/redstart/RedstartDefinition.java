package EdDYON.guaniao.content.bird.redstart;

import net.minecraft.resources.ResourceLocation;

public final class RedstartDefinition {
    public static final String ENTITY_ID = "plumbeous_water_redstart";
    public static final String SPAWN_EGG_ID = ENTITY_ID + "_spawn_egg";
    public static final int SPAWN_EGG_BASE_COLOR = 0x596F94;
    public static final int SPAWN_EGG_SPOT_COLOR = 0xC5654E;
    public static final float WIDTH = 0.26F, HEIGHT = 0.36F;
    public static final ResourceLocation MODEL = resource("geo/" + ENTITY_ID + ".geo.json");
    public static final ResourceLocation ANIMATION = resource("animations/" + ENTITY_ID + ".animation.json");
    public static final ResourceLocation TEXTURE = resource("textures/entity/" + ENTITY_ID + ".png");

    private RedstartDefinition() { }
    private static ResourceLocation resource(String path) { return new ResourceLocation("guaniao", path); }
}
