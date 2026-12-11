package EdDYON.guaniao.mixin;

import EdDYON.guaniao.content.bird.flight.BirdFlightAware;
import EdDYON.guaniao.content.bird.flight.BirdLandingApproach;
import EdDYON.guaniao.config.BirdConfigManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BlockBehaviour.BlockStateBase.class, priority = 500)
public class BlockStateBaseMixin {
    @Unique
    private static final VoxelShape guaniao$LEAVES_PERCH_SHAPE = Shapes.box(0.0D, 0.0D, 0.0D, 1.0D, 0.75D, 1.0D);
    @Unique
    private static final VoxelShape guaniao$LEAVES_LANDING_SHAPE = Shapes.box(0, 0, 0, 1, 1, 1);

    @Inject(
            method = "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void guaniao$birdLeavesCollision(BlockGetter level, BlockPos pos, CollisionContext context, CallbackInfoReturnable<VoxelShape> cir) {
        if (!BirdConfigManager.birdsPassThroughLeaves()
                || !(context instanceof EntityCollisionContext entityContext)) {
            return;
        }
        Entity entity = entityContext.getEntity();
        if (!(entity instanceof BirdFlightAware bird)) {
            return;
        }
        BlockState state = (BlockState)(Object)this;
        if (!(state.getBlock() instanceof LeavesBlock)) {
            return;
        }
        boolean activelyFlying = bird.shouldPassThroughLeaves()
                || (bird.isBirdFlightActive() && (!entity.onGround() || entity.isNoGravity()));
        boolean slowApproach = entity.getDeltaMovement().horizontalDistanceSqr() < .05
                && entity.getDeltaMovement().y <= .01 && !bird.isBirdEscaping();
        if (entity instanceof Mob mob && BirdLandingApproach.profile(mob) != null
                && (!activelyFlying || bird.isBirdLanding() || slowApproach)
                && entityContext.isAbove(guaniao$LEAVES_LANDING_SHAPE, pos, true)) {
            cir.setReturnValue(guaniao$LEAVES_LANDING_SHAPE);
            return;
        }
        if (!activelyFlying && entityContext.isAbove(guaniao$LEAVES_PERCH_SHAPE, pos, true)) {
            cir.setReturnValue(guaniao$LEAVES_PERCH_SHAPE);
            return;
        }
        cir.setReturnValue(Shapes.empty());
    }
}
