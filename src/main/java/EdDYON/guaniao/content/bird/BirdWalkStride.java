package EdDYON.guaniao.content.bird;

import net.minecraft.world.entity.PathfinderMob;
import net.minecraftforge.registries.ForgeRegistries;

/** Walking foot travel or hopping stride, in model pixels per animation tick, before render scale. */
public final class BirdWalkStride {
    public enum Gait { WALK, HOP, RUN, TROT, SPRINT, COURTSHIP }
    private BirdWalkStride() { }

    public static double pixelsPerTick(PathfinderMob bird, Gait gait) {
        return pixelsPerTick(ForgeRegistries.ENTITY_TYPES.getKey(bird.getType()).getPath(), gait);
    }

    public static double maximumAnimationTicksPerTick(PathfinderMob bird, Gait gait) {
        return maximumAnimationTicksPerTick(ForgeRegistries.ENTITY_TYPES.getKey(bird.getType()).getPath(), gait);
    }

    static double maximumAnimationTicksPerTick(String species, Gait gait) {
        if (gait == Gait.COURTSHIP) return 1.35;
        // Each authored gait includes coordinated feet, head and body motion.
        // Short strides or small models must not accelerate that whole clip without
        // a limit. Slow travel still uses the distance clock; faster travel reaches
        // the authored rate without building up steps to replay after stopping.
        if (gait != Gait.HOP) return 1.0;
        // Sparrow has two hops in ten ticks; Java sparrow uses a gentler cadence.
        // Long-tailed tit has one hop in four ticks.
        return switch (species) {
            case "sparrow" -> 1.0;
            case "java_sparrow", "plumbeous_water_redstart" -> 0.65;
            case "long_tailed_tit" -> 0.8;
            default -> throw new IllegalArgumentException("Missing hop cadence for bird: " + species);
        };
    }

    static double pixelsPerTick(String species, Gait gait) {
        // The dove's wider display steps sweep 4.345 pixels during a 4.667-tick stance.
        if (species.equals("spotted_dove") && gait == Gait.COURTSHIP) return 0.9310;
        // Measured from the baked walk clips and geometry: average backwards foot travel
        // during stance, including parent transforms and Woodcock's authored 0.45 scale.
        // Body size (including individual/April Fools scale) is applied by the distance clock.
        if (species.equals("night_heron") && gait == Gait.RUN) return 1.4175;
        // Authored foot travel, including parent transforms: 12.154 px in 2.5 run ticks.
        if (species.equals("ostrich") && gait == Gait.RUN) return 4.8616;
        if (species.equals("cassowary")) {
            if (gait == Gait.TROT) return 0.6432;
            if (gait == Gait.SPRINT) return 1.9515;
        }
        return switch (species) {
            case "night_heron" -> 0.4887;
            // Both feet leave the ground together; tiny backwards foot motion is
            // not a walking stance. Each hop covers 6.4 model pixels instead.
            case "sparrow", "java_sparrow", "plumbeous_water_redstart" -> 1.28;
            case "long_tailed_tit" -> 1.6;
            case "cockatiel" -> 0.7136;
            case "macaw" -> 0.6667;
            case "budgerigar" -> 0.7754;
            case "pigeon", "spotted_dove" -> 0.3285;
            case "crow" -> 0.4787;
            case "seagull" -> 0.5091;
            case "myna" -> 0.4706;
            case "woodcock" -> 0.3549;
            case "kestrel" -> 0.4328;
            case "umbrella_cockatoo" -> 0.35;
            // The authored one-second walk translates its root by ten model pixels.
            // Runtime movement supplies that travel; the clip only supplies the gait.
            case "cockatoo" -> 0.5;
            case "kiwi" -> 3.0174;
            case "cassowary" -> 0.857;
            // Walk support phase travels 16.647 px in twenty ticks.
            case "ostrich" -> 0.8324;
            default -> throw new IllegalArgumentException("Missing walk stride for bird: " + species);
        };
    }
}
