package EdDYON.guaniao.mixin;
import net.minecraft.world.level.levelgen.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(RandomState.class)
public interface AvianBasinRandomStateAccess {
    @Mutable @Accessor("router") void guaniao$basinRouter(NoiseRouter router);
}
