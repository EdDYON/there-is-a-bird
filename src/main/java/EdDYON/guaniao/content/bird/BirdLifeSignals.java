package EdDYON.guaniao.content.bird;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;

/** Transient cosmetic state. Gameplay remains in the owning server goal/motor. */
public final class BirdLifeSignals {
    public enum Phase {
        NONE(0), TEST_WATER(24), SPLASH(66), SHAKE(30), PREEN(90),
        SEARCH(26), PECK(20), TUG(40), HANDLE_FOOD(70),
        WOOL_APPROACH(180), WOOL_PLUCK(38), CARRY_WOOL(200),
        PHOTO_LOOK(70), PHOTO_PECK(24), MOBBING(130), VILLAGER_PERCH(120);
        public final int ticks;
        Phase(int ticks) { this.ticks = ticks; }
        public byte event() { return (byte)(110 + ordinal()); }
    }
    // Network IDs can be reused after changing worlds or reconnecting. Keep each level's state separate.
    private static final Map<Level, Map<Entity, State>> LEVELS = Collections.synchronizedMap(new WeakHashMap<>());
    private static Map<Entity, State> states(Entity bird) {
        return LEVELS.computeIfAbsent(bird.level(), ignored -> Collections.synchronizedMap(new WeakHashMap<>()));
    }
    private static State state(Entity bird) { return states(bird).computeIfAbsent(bird, ignored -> new State()); }
    private BirdLifeSignals() { }

    public static Phase phase(Entity bird) {
        State s = states(bird).get(bird);
        return s == null || bird.tickCount >= s.until ? Phase.NONE : s.phase;
    }
    public static float age(Entity bird, float partial) {
        State s = states(bird).get(bird);
        return s == null ? 0 : Math.max(0, bird.tickCount - s.started + partial);
    }
    public static void play(Mob bird, Phase phase) {
        if (bird.level().isClientSide || phase(bird) == phase) return;
        apply(bird, phase);
        bird.level().broadcastEntityEvent(bird, phase.event());
    }
    private static void apply(Entity bird, Phase phase) {
        State s = state(bird);
        s.phase = phase; s.started = bird.tickCount; s.until = bird.tickCount + phase.ticks;
    }
    public static void clear(Mob bird) { play(bird, Phase.NONE); }
    public static boolean handle(Entity bird, byte event) {
        if (event >= 100 && event <= 103) {
            State s = state(bird);
            s.wetUntil = bird.tickCount + (event - 100) * 200;
            return true;
        }
        int phase = event - 110;
        if (phase < 0 || phase >= Phase.values().length) return false;
        apply(bird, Phase.values()[phase]);
        return true;
    }
    public static float wetness(Entity bird) {
        State s = states(bird).get(bird);
        return s == null ? 0 : Math.min(1, Math.max(0, s.wetUntil - bird.tickCount) / 600F);
    }
    public static void wet(Mob bird) {
        State s = state(bird);
        s.wetUntil = bird.tickCount + 600;
        s.sentWet = 3;
        bird.level().broadcastEntityEvent(bird, (byte)103);
    }
    public static void tick(Mob bird) {
        State s = states(bird).get(bird);
        if (s == null || bird.level().isClientSide) return;
        int wet = Math.max(0, (s.wetUntil - bird.tickCount + 199) / 200);
        if (s.sentWet != wet) {
            s.sentWet = wet;
            bird.level().broadcastEntityEvent(bird, (byte)(100 + wet));
        }
    }
    public static void sendSnapshot(Entity bird, ServerPlayer viewer) {
        State s = states(bird).get(bird);
        if (s == null) return;
        Phase phase = phase(bird);
        if (phase != Phase.NONE) viewer.connection.send(new ClientboundEntityEventPacket(bird, phase.event()));
        int wet = Math.max(0, Math.min(3, (s.wetUntil - bird.tickCount + 199) / 200));
        if (wet > 0) viewer.connection.send(new ClientboundEntityEventPacket(bird, (byte)(100 + wet)));
    }
    private static final class State {
        Phase phase = Phase.NONE;
        int started, until, wetUntil, sentWet;
    }
}
