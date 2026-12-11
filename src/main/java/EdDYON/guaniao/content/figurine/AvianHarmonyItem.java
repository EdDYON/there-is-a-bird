package EdDYON.guaniao.content.figurine;

import EdDYON.guaniao.registry.GuaniaoItems;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public final class AvianHarmonyItem extends BlockItem {
    public AvianHarmonyItem(Block block,Properties properties){super(block,properties);}
    public static int pose(ItemStack stack){var tag=stack.getTagElement("BlockStateTag");if(tag==null)return 0;return switch(tag.getString("pose")){case "1"->1;case "2"->2;case "3"->3;default->0;};}
    public static ItemStack create(int pose){var stack=new ItemStack(GuaniaoItems.AVIAN_HARMONY.get());var tag=new CompoundTag();tag.putString("pose",Integer.toString(Mth.clamp(pose,0,3)));stack.addTagElement("BlockStateTag",tag);return stack;}
    @Override public Component getName(ItemStack stack){return Component.translatable("block.guaniao.avian_harmony."+pose(stack));}
    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flags){lines.add(Component.translatable("tooltip.guaniao.harmony.controls").withStyle(ChatFormatting.GRAY));}
    @Override public void initializeClient(Consumer<IClientItemExtensions> consumer){consumer.accept(new IClientItemExtensions(){
        private BlockEntityWithoutLevelRenderer renderer;
        @Override public BlockEntityWithoutLevelRenderer getCustomRenderer(){if(renderer==null)renderer=new EdDYON.guaniao.client.figurine.AvianHarmonyItemRenderer();return renderer;}
    });}
}
