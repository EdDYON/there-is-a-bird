package EdDYON.guaniao.registry;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.content.effect.QuietObservationEffect;
import net.minecraft.world.effect.MobEffect;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class GuaniaoMobEffects {
    public static final DeferredRegister<MobEffect> MOB_EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, GuaniaoMod.MOD_ID);
    public static final RegistryObject<MobEffect> QUIET_OBSERVATION = MOB_EFFECTS.register("quiet_observation", QuietObservationEffect::new);

    private GuaniaoMobEffects() {}
}
