package EdDYON.guaniao.registry;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.world.CrowNestFeature;
import EdDYON.guaniao.world.AvianGiantTreeFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class GuaniaoFeatures {
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(ForgeRegistries.FEATURES, GuaniaoMod.MOD_ID);
    public static final RegistryObject<Feature<net.minecraft.world.level.levelgen.feature.configurations.RandomPatchConfiguration>> BLUEBERRY_PATCH=FEATURES.register("blueberry_patch",()->
            new EdDYON.guaniao.world.BlueberryPatchFeature(net.minecraft.world.level.levelgen.feature.configurations.RandomPatchConfiguration.CODEC));

    public static final RegistryObject<Feature<NoneFeatureConfiguration>> CROW_NEST = FEATURES.register("crow_nest", () ->
            new CrowNestFeature(NoneFeatureConfiguration.CODEC));

    public static final RegistryObject<Feature<NoneFeatureConfiguration>> AVIAN_GIANT_TREE = FEATURES.register("avian_giant_tree", () ->
            new AvianGiantTreeFeature(NoneFeatureConfiguration.CODEC));
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> AVIAN_BASIN_SPRING = FEATURES.register("avian_basin_spring", () ->
            new EdDYON.guaniao.world.AvianBasinSpringFeature(NoneFeatureConfiguration.CODEC));
    public static final RegistryObject<Feature<NoneFeatureConfiguration>> AVIAN_BASIN_GARDEN = FEATURES.register("avian_basin_garden", () ->
            new EdDYON.guaniao.world.AvianBasinGardenFeature(NoneFeatureConfiguration.CODEC));

    private GuaniaoFeatures() {
    }
}
