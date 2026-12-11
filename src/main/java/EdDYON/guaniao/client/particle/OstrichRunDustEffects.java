package EdDYON.guaniao.client.particle;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.content.bird.ostrich.OstrichEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = GuaniaoMod.MOD_ID, value = Dist.CLIENT)
public final class OstrichRunDustEffects {
    private static final Map<OstrichEntity, Stride> STRIDES = new WeakHashMap<>();

    private OstrichRunDustEffects() { }

    @SubscribeEvent public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof OstrichEntity bird) || !bird.level().isClientSide) return;
        Vec3 networkPosition = bird.getPositionCodec().decode(0, 0, 0);
        Stride stride = STRIDES.computeIfAbsent(bird, ignored -> new Stride(bird.position(), networkPosition, bird.tickCount));
        // Teleports and large tracking corrections are interpolated over several client ticks.
        if (networkPosition.distanceToSqr(stride.networkPosition) > 4.0D) stride.suppressUntilTick = bird.tickCount + 4;
        stride.networkPosition = networkPosition;
        Vec3 movement = bird.position().subtract(stride.previous);
        int elapsed = bird.tickCount - stride.tick;
        stride.previous = bird.position();
        stride.tick = bird.tickCount;
        double distance = movement.horizontalDistance();
        Minecraft minecraft = Minecraft.getInstance();
        ParticleStatus setting = minecraft.options.particles().get();
        if (elapsed != 1 || bird.tickCount < stride.suppressUntilTick
                || !Double.isFinite(distance) || movement.lengthSqr() > 4.0D
                || !bird.isAlive() || bird.isRemoved() || bird.isInvisible()
                || !bird.onGround() || bird.isPassenger() || bird.isInWaterOrBubble() || bird.isInLava()
                || bird.isResting() || bird.isWakingUp() || bird.isGuidePreviewActive()
                || minecraft.level != bird.level() || minecraft.getCameraEntity() == null
                || minecraft.getCameraEntity().distanceToSqr(bird) > 48.0D * 48.0D
                || setting == ParticleStatus.MINIMAL) {
            stride.reset();
            return;
        }
        // Match the run animation's hysteresis, but require real travel, even when frightened.
        stride.running = distance > (stride.running ? 0.20D : 0.26D);
        if (!stride.running) {
            stride.travelled = 0.0D;
            return;
        }
        float scale = bird.getModelRenderScale();
        stride.travelled += distance;
        double stepLength = 0.76D * scale;
        if (stride.travelled < stepLength || bird.tickCount < stride.nextBurstTick) return;
        stride.travelled %= stepLength;
        stride.nextBurstTick = bird.tickCount + 2;
        stride.leftFoot = !stride.leftFoot;
        if (setting == ParticleStatus.DECREASED && !stride.leftFoot) return;
        emitFootstep(bird, movement, stride.leftFoot, scale);
    }

    @SubscribeEvent public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ClientLevel) STRIDES.clear();
    }

    private static void emitFootstep(OstrichEntity bird, Vec3 movement, boolean leftFoot, float scale) {
        float yaw = bird.yBodyRot * Mth.DEG_TO_RAD;
        double side = (leftFoot ? 1.0D : -1.0D) * bird.getBbWidth() * 0.24D;
        double x = bird.getX() + Mth.cos(yaw) * side + Mth.sin(yaw) * 0.12D * scale;
        double z = bird.getZ() + Mth.sin(yaw) * side - Mth.cos(yaw) * 0.12D * scale;
        double y = bird.getY() + 0.04D;
        BlockPos groundPos = BlockPos.containing(x, bird.getY() - 0.08D, z);
        BlockState ground = bird.level().getBlockState(groundPos);
        if (!ground.getFluidState().isEmpty() || ground.getCollisionShape(bird.level(), groundPos).isEmpty()) return;
        Surface surface = surface(ground);
        var random = bird.getRandom();
        var particles = Minecraft.getInstance().particleEngine;
        double backwardsX = -movement.x * 0.12D;
        double backwardsZ = -movement.z * 0.12D;
        for (int i = 0; i < surface.puffs; i++) {
            Particle puff = particles.createParticle(ParticleTypes.CLOUD,
                    x + (random.nextDouble() - 0.5D) * 0.18D * scale, y,
                    z + (random.nextDouble() - 0.5D) * 0.18D * scale, 0, 0, 0);
            if (puff == null) continue;
            float shade = 0.88F + random.nextFloat() * 0.12F;
            puff.setColor(surface.red * shade, surface.green * shade, surface.blue * shade);
            puff.scale(surface.size * scale);
            int lifetime = 18 + random.nextInt(7);
            puff.setLifetime(lifetime);
            // Native cloud drag is 0.96: keep the visible plume around half a leg high.
            double rise = (0.55D + random.nextDouble() * 0.10D) * scale;
            double upwards = rise * 0.04D / (1.0D - Math.pow(0.96D, lifetime));
            puff.setParticleSpeed(backwardsX + (random.nextDouble() - 0.5D) * 0.035D,
                    upwards,
                    backwardsZ + (random.nextDouble() - 0.5D) * 0.035D);
        }
        Particle fleck = particles.createParticle(surface == Surface.SNOW ? ParticleTypes.SNOWFLAKE
                        : new BlockParticleOption(ParticleTypes.BLOCK, ground), x, y, z,
                backwardsX, 0.06D, backwardsZ);
        if (fleck != null) {
            fleck.scale(0.55F * scale);
            fleck.setLifetime(10 + random.nextInt(6));
        }
    }

    private static Surface surface(BlockState ground) {
        if (ground.is(Blocks.RED_SAND)) return Surface.RED_SAND;
        if (ground.is(BlockTags.SAND)) return Surface.SAND;
        if (ground.is(BlockTags.SNOW) || ground.is(Blocks.POWDER_SNOW)) return Surface.SNOW;
        if (ground.is(BlockTags.DIRT) || ground.is(Blocks.FARMLAND) || ground.is(Blocks.DIRT_PATH)) return Surface.DIRT;
        if (ground.is(BlockTags.PLANKS) || ground.is(BlockTags.LOGS)) return Surface.WOOD;
        return Surface.STONE;
    }

    private enum Surface {
        SAND(0.90F, 0.81F, 0.56F, 7, 0.95F),
        RED_SAND(0.80F, 0.43F, 0.23F, 7, 0.95F),
        DIRT(0.53F, 0.39F, 0.24F, 5, 0.90F),
        SNOW(0.96F, 0.98F, 1.00F, 7, 0.90F),
        WOOD(0.64F, 0.49F, 0.31F, 3, 0.70F),
        STONE(0.63F, 0.63F, 0.61F, 3, 0.65F);

        final float red, green, blue, size;
        final int puffs;

        Surface(float red, float green, float blue, int puffs, float size) {
            this.red = red;
            this.green = green;
            this.blue = blue;
            this.puffs = puffs;
            this.size = size;
        }
    }

    private static final class Stride {
        Vec3 previous, networkPosition;
        int tick, nextBurstTick, suppressUntilTick;
        double travelled;
        boolean running, leftFoot;

        Stride(Vec3 position, Vec3 networkPosition, int tick) {
            this.previous = position;
            this.networkPosition = networkPosition;
            this.tick = tick;
        }

        void reset() {
            running = false;
            travelled = 0.0D;
            nextBurstTick = 0;
        }
    }
}
