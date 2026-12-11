package EdDYON.guaniao.registry;

import EdDYON.guaniao.content.bath.BirdBathBlock;
import EdDYON.guaniao.content.bath.BirdBathVariant;
import EdDYON.guaniao.content.dropping.BirdDroppingStainBlock;
import EdDYON.guaniao.content.feed.BreadcrumbPileBlock;
import EdDYON.guaniao.content.food.BaggedFriesBlock;
import EdDYON.guaniao.content.cage.BirdCageBlock;
import EdDYON.guaniao.content.cage.BirdCageVariant;
import EdDYON.guaniao.content.nest.CrowNestBlock;
import EdDYON.guaniao.content.camera.frame.FrameWorkbenchBlock;
import EdDYON.guaniao.content.crop.BlueberryBushBlock;
import EdDYON.guaniao.content.figurine.BirdFigurineBlock;
import EdDYON.guaniao.content.figurine.AvianAltarBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class GuaniaoBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, "guaniao");
    public static final RegistryObject<Block> NIGHT_HERON_SCULPTURE=BLOCKS.register("night_heron_sculpture",()->
            new EdDYON.guaniao.content.figurine.AvianSculptureBlock(BlockBehaviour.Properties.of().strength(3F).sound(SoundType.STONE).noOcclusion()));
    public static final RegistryObject<Block> AVIAN_HARMONY=BLOCKS.register("avian_harmony",()->new EdDYON.guaniao.content.figurine.AvianHarmonyBlock(
            BlockBehaviour.Properties.of().strength(3F).sound(SoundType.STONE).noOcclusion()));
    public static final RegistryObject<Block> BIRD_SCULPTURE=BLOCKS.register("bird_sculpture",()->
            new EdDYON.guaniao.content.figurine.AvianSculptureBlock(BlockBehaviour.Properties.of().strength(3F).sound(SoundType.STONE).noOcclusion()));
    public static final RegistryObject<Block> AVIAN_WING_RUNE=BLOCKS.register("avian_wing_rune",()->
            new EdDYON.guaniao.content.figurine.AvianWingRuneBlock(BlockBehaviour.Properties.of().strength(2.5F).sound(SoundType.STONE)
                    .lightLevel(state->state.getValue(EdDYON.guaniao.content.figurine.AvianWingRuneBlock.LIT)?7:0)));
    public static final RegistryObject<Block> AVIAN_ALTAR = BLOCKS.register("avian_altar", () ->
            new AvianAltarBlock(BlockBehaviour.Properties.of().strength(2F).sound(SoundType.STONE).noOcclusion()));
    public static final RegistryObject<Block> BIRD_FIGURINE = BLOCKS.register("bird_figurine", () ->
            new BirdFigurineBlock(BlockBehaviour.Properties.of().strength(0.5F).sound(SoundType.WOOD).noOcclusion().dynamicShape()));
    public static final RegistryObject<Block> BLUEBERRY_BUSH = BLOCKS.register("blueberry_bush", () ->
            new BlueberryBushBlock(BlockBehaviour.Properties.of().noCollission().noOcclusion()
                    .instabreak().sound(SoundType.SWEET_BERRY_BUSH).randomTicks()));
    public static final RegistryObject<Block> FRAME_WORKBENCH = BLOCKS.register("frame_workbench", () ->
            new FrameWorkbenchBlock(BlockBehaviour.Properties.of().strength(2.5F).sound(SoundType.WOOD).noOcclusion()));
    public static final RegistryObject<Block> BREADCRUMBS = BLOCKS.register("breadcrumbs", () ->
            new BreadcrumbPileBlock(BlockBehaviour.Properties.of()
                    .noCollission()
                    .instabreak()
                    .sound(SoundType.SAND)
                    .randomTicks()));
    public static final RegistryObject<Block> BAGGED_FRIES = BLOCKS.register("bagged_fries", () ->
            new BaggedFriesBlock(BlockBehaviour.Properties.of()
                    .strength(0.2F)
                    .sound(SoundType.WOOL)
                    .noOcclusion()));
    public static final RegistryObject<Block> SMALL_BIRD_CAGE = registerBirdCage(BirdCageVariant.SMALL);
    public static final RegistryObject<Block> MEDIUM_BIRD_CAGE = registerBirdCage(BirdCageVariant.MEDIUM);
    public static final RegistryObject<Block> LARGE_BIRD_CAGE = registerBirdCage(BirdCageVariant.LARGE);
    public static final RegistryObject<Block> WOODEN_BIRD_BATH = registerBirdBath(BirdBathVariant.WOODEN_BIRD_BATH);
    public static final RegistryObject<Block> STONE_BIRD_BATH = registerBirdBath(BirdBathVariant.STONE_BIRD_BATH);
    public static final RegistryObject<Block> BIRD_BATH = registerBirdBath(BirdBathVariant.BIRD_BATH);
    public static final RegistryObject<Block> WOODEN_BIRD_BATH_2 = registerBirdBath(BirdBathVariant.WOODEN_BIRD_BATH_2);
    public static final RegistryObject<Block> STONE_BIRD_BATH_2 = registerBirdBath(BirdBathVariant.STONE_BIRD_BATH_2);
    public static final RegistryObject<Block> BIRD_BATH_2 = registerBirdBath(BirdBathVariant.BIRD_BATH_2);
    public static final RegistryObject<Block> CROW_NEST = BLOCKS.register("crow_nest", () ->
            new CrowNestBlock(BlockBehaviour.Properties.of()
                    .strength(0.7F)
                    .sound(SoundType.GRASS)
                    .noOcclusion()));
    public static final RegistryObject<Block> BIRD_DROPPING_STAIN_LIGHT = BLOCKS.register("bird_dropping_stain_light", () ->
            new BirdDroppingStainBlock(BlockBehaviour.Properties.of()
                    .noCollission()
                    .instabreak()
                    .sound(SoundType.SLIME_BLOCK)
                    .randomTicks()
                    .noOcclusion()));
    public static final RegistryObject<Block> BIRD_DROPPING_STAIN_DARK = BLOCKS.register("bird_dropping_stain_dark", () ->
            new BirdDroppingStainBlock(BlockBehaviour.Properties.of()
                    .noCollission()
                    .instabreak()
                    .sound(SoundType.SLIME_BLOCK)
                    .randomTicks()
                    .noOcclusion()));

    private GuaniaoBlocks() {
    }

    private static RegistryObject<Block> registerBirdCage(BirdCageVariant variant) {
        return BLOCKS.register(variant.id(), () -> new BirdCageBlock(variant, BlockBehaviour.Properties.of()
                .strength(1.5f)
                .sound(SoundType.WOOD)
                .noOcclusion()));
    }

    private static RegistryObject<Block> registerBirdBath(BirdBathVariant variant) {
        return BLOCKS.register(variant.id(), () -> new BirdBathBlock(variant, BlockBehaviour.Properties.of()
                .strength(1.8F)
                .sound(variant.soundType())
                .randomTicks()
                .noOcclusion()));
    }
}
