package EdDYON.guaniao.mixin;

import EdDYON.guaniao.content.village.GuardianResidentRoutine;
import EdDYON.guaniao.content.village.GuardianBirdLeading;
import com.google.common.collect.ImmutableList;
import com.mojang.datafixers.util.Pair;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.VillagerGoalPackages;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VillagerGoalPackages.class)
public class GuardianResidentScheduleMixin {
    @Inject(method={"getWorkPackage","getIdlePackage","getMeetPackage"},at=@At("RETURN"),cancellable=true,require=3)
    private static void guaniao$householdChores(VillagerProfession profession,float speed,
            CallbackInfoReturnable<ImmutableList<Pair<Integer,? extends BehaviorControl<? super Villager>>>> cir){
        var builder=ImmutableList.<Pair<Integer,? extends BehaviorControl<? super Villager>>>builder();
        builder.add(Pair.of(0,new GuardianBirdLeading(speed)));
        builder.add(Pair.of(1,new GuardianResidentRoutine(speed)));builder.addAll(cir.getReturnValue());cir.setReturnValue(builder.build());
    }
}
