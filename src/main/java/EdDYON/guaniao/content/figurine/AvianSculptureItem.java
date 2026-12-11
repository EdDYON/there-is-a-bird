package EdDYON.guaniao.content.figurine;

import EdDYON.guaniao.client.figurine.AvianSculptureItemRenderer;
import EdDYON.guaniao.config.BirdSpecies;
import EdDYON.guaniao.registry.GuaniaoItems;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public final class AvianSculptureItem extends BlockItem {
    public AvianSculptureItem(Block block,Properties properties){super(block,properties);}
    public static AvianSculptureData data(ItemStack stack){
        var tag=stack.getTagElement("BlockEntityTag");return AvianSculptureData.read(tag==null?new CompoundTag():tag);
    }
    public static ItemStack create(String species){
        var stack=new ItemStack(GuaniaoItems.BIRD_SCULPTURE.get());
        stack.addTagElement("BlockEntityTag",new AvianSculptureData("stone",-1,32,0,0,species).write());return stack;
    }
    @Override public Component getName(ItemStack stack){
        var tag=stack.getTagElement("BlockEntityTag");
        return Component.translatable(tag!=null&&tag.getBoolean("MoonRelic")?"item.guaniao.moon_relic_sculpture":"item.guaniao.bird_sculpture.named",Component.translatable(BirdSpecies.fromId(data(stack).species()).translationKey()));
    }
    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flags){
        var tag=stack.getTagElement("BlockEntityTag");if(tag!=null&&tag.getBoolean("MoonRelic"))lines.add(Component.translatable("tooltip.guaniao.sculpture.moon_relic").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.guaniao.sculpture.controls").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(AvianSculptureData.canFly(data(stack).species())?"tooltip.guaniao.sculpture.floating":"tooltip.guaniao.sculpture.grounded").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.guaniao.sculpture.inlay").withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack,level,lines,flags);
    }
    @Override public void initializeClient(Consumer<IClientItemExtensions> consumer){
        consumer.accept(new IClientItemExtensions(){
            private BlockEntityWithoutLevelRenderer renderer;
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer(){
                if(renderer==null)renderer=new AvianSculptureItemRenderer();return renderer;
            }
        });
    }
}
