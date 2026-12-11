package EdDYON.guaniao.client.entity.javasparrow;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.registry.GuaniaoSoundEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Stereo buffers bypass OpenAL distance attenuation; retain the native audible range explicitly. */
@Mod.EventBusSubscriber(modid = GuaniaoMod.MOD_ID, value = Dist.CLIENT)
public final class JavaSparrowStereoSound extends AbstractTickableSoundInstance {
    private final SoundInstance original;
    private final ClientLevel level;

    private JavaSparrowStereoSound(SoundEvent event, SoundInstance original) {
        super(event, original.getSource(), SoundInstance.createUnseededRandom());
        this.original = original;
        this.level = Minecraft.getInstance().level;
        this.x = original.getX();
        this.y = original.getY();
        this.z = original.getZ();
        this.attenuation = Attenuation.NONE;
    }

    @SubscribeEvent
    public static void onPlaySound(PlaySoundEvent event) {
        SoundInstance original = event.getSound();
        if (original == null || original instanceof JavaSparrowStereoSound || original.isRelative()
                || original.getAttenuation() != Attenuation.LINEAR
                || !original.getLocation().getNamespace().equals(GuaniaoMod.MOD_ID)) return;
        SoundEvent sound = switch (original.getLocation().getPath()) {
            case "entity.java_sparrow.ambient" -> GuaniaoSoundEvents.JAVA_SPARROW_AMBIENT.get();
            case "entity.java_sparrow.hurt" -> GuaniaoSoundEvents.JAVA_SPARROW_HURT.get();
            case "entity.java_sparrow.death" -> GuaniaoSoundEvents.JAVA_SPARROW_DEATH.get();
            case "entity.java_sparrow.interact" -> GuaniaoSoundEvents.JAVA_SPARROW_INTERACT.get();
            default -> null;
        };
        if (sound != null) event.setSound(new JavaSparrowStereoSound(sound, original));
    }

    @Override public WeighedSoundEvents resolve(SoundManager manager) {
        WeighedSoundEvents pool = original.resolve(manager);
        this.sound = original.getSound();
        return pool;
    }

    @Override public float getVolume() {
        float baseVolume = original.getVolume();
        double range = Math.max(baseVolume, 1.0F) * this.sound.getAttenuationDistance();
        Vec3 listener = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        double distance = listener.distanceTo(new Vec3(this.x, this.y, this.z));
        return baseVolume * (float)Mth.clamp(1.0D - distance / range, 0.0D, 1.0D);
    }

    @Override public float getPitch() { return original.getPitch(); }
    @Override public boolean canPlaySound() { return original.canPlaySound(); }
    @Override public void tick() {
        if (Minecraft.getInstance().level != this.level || !canPlaySound()) stop();
    }
}
