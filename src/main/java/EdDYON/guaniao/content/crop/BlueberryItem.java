package EdDYON.guaniao.content.crop;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

public final class BlueberryItem extends ItemNameBlockItem {
    public BlueberryItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("item.guaniao.blueberry.effect").withStyle(ChatFormatting.BLUE));
        tooltip.add(Component.translatable("item.guaniao.blueberry.observation_hint").withStyle(ChatFormatting.GRAY));
    }
}
