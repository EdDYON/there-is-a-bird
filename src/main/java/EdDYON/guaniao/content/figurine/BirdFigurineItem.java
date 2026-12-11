package EdDYON.guaniao.content.figurine;

import EdDYON.guaniao.client.figurine.BirdFigurineItemRenderer;
import java.util.function.Consumer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public final class BirdFigurineItem extends BlockItem {
    public BirdFigurineItem(Block block, Properties properties) { super(block, properties); }

    @Override public Component getName(ItemStack stack) {
        return Component.translatable("item.guaniao.bird_figurine.blank");
    }

    @Override public void inventoryTick(ItemStack stack,Level level,Entity holder,int slot,boolean selected){
        super.inventoryTick(stack,level,holder,slot,selected);
        // Old releases stored the carved species on the carried item. Items now represent blanks only.
        if(!level.isClientSide && stack.getTagElement("BlockEntityTag")!=null){
            stack.removeTagKey("BlockEntityTag");
            stack.resetHoverName();
        }
    }

    @Override public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private BlockEntityWithoutLevelRenderer renderer;
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new BirdFigurineItemRenderer();
                return renderer;
            }
        });
    }
}
