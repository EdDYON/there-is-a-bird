package EdDYON.guaniao.content.bird.javasparrow;

import EdDYON.guaniao.GuaniaoMod;
import net.minecraft.resources.ResourceLocation;

public final class JavaSparrowDefinition {
    public static final String ENTITY_ID = "java_sparrow";
    public static final String SPAWN_EGG_ID = "java_sparrow_spawn_egg";
    public static final int SPAWN_EGG_BASE_COLOR = 0x777780;
    public static final int SPAWN_EGG_SPOT_COLOR = 0xE18A93;
    public static final float WIDTH = 0.20F;
    public static final float HEIGHT = 0.24F;
    public static final ResourceLocation MODEL = resource("geo/java_sparrow.geo.json");
    public static final ResourceLocation ANIMATION = resource("animations/java_sparrow.animation.json");
    private static final ResourceLocation[] TEXTURES = {
            resource("textures/entity/java_sparrow_1.png"),
            resource("textures/entity/java_sparrow_2.png"),
            resource("textures/entity/java_sparrow_3.png")
    };

    private JavaSparrowDefinition() { }

    public static ResourceLocation texture(int variant) {
        return TEXTURES[Math.max(0, Math.min(TEXTURES.length - 1, variant))];
    }

    private static ResourceLocation resource(String path) {
        return new ResourceLocation(GuaniaoMod.MOD_ID, path);
    }
}
