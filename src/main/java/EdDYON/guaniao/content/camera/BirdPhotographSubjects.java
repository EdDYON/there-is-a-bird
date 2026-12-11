package EdDYON.guaniao.content.camera;

import EdDYON.guaniao.config.BirdSpecies;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

/** Server observation at capture request time; bounded, with no pixel/album processing. */
public final class BirdPhotographSubjects {
    private BirdPhotographSubjects() { }
    public static List<String> capture(ServerPlayer player, ItemStack camera) {
        Vec3 eye = player.getEyePosition();
        Vec3 forward = player.getLookAngle();
        Vec3 right = forward.cross(new Vec3(0, 1, 0));
        if (right.lengthSqr() < .0001) right = new Vec3(1, 0, 0);
        final Vec3 axis = right.normalize();
        Vec3 up = axis.cross(forward).normalize();
        double vertical = 18 / CameraSettingsData.state(camera).focalLength();
        double horizontal = vertical * PhotoTransferLimits.IMAGE_WIDTH / PhotoTransferLimits.IMAGE_HEIGHT;
        var subjects = new java.util.ArrayList<>(player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(48),
                bird -> BirdSpecies.from(bird) != null && bird.isAlive() && !bird.isInvisible()
                        && player.hasLineOfSight(bird)).stream()
                .sorted(Comparator.comparingDouble(player::distanceToSqr))
                .filter(bird -> {
                    Vec3 delta = bird.getBoundingBox().getCenter().subtract(eye);
                    double depth = delta.dot(forward);
                    return depth > .3 && Math.abs(delta.dot(axis)) <= depth * horizontal
                            && Math.abs(delta.dot(up)) <= depth * vertical;
                }).map(bird -> ForgeRegistries.ENTITY_TYPES.getKey(bird.getType()))
                .filter(java.util.Objects::nonNull).map(Object::toString).distinct().limit(6).toList());
        // Survey a carved watcher through the same camera view, without a global scan.
        var hit=player.pick(48,1,false);
        if(hit instanceof net.minecraft.world.phys.BlockHitResult blockHit
                && player.serverLevel().getBlockEntity(blockHit.getBlockPos()) instanceof EdDYON.guaniao.content.figurine.AvianAltarBlockEntity){
            if(!subjects.contains("guaniao:night_heron"))subjects.add(0,"guaniao:night_heron");
            if(subjects.size()>4)subjects.subList(4,subjects.size()).clear();
            subjects.add(PhotographData.RELIC_STUDY);
        }
        return subjects.stream().distinct().limit(6).toList();
    }
}
