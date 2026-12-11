package EdDYON.guaniao.event;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.registry.GuaniaoItems;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraftforge.event.village.VillagerTradesEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = GuaniaoMod.MOD_ID)
public final class BlueberryTradeEvents {
    private BlueberryTradeEvents() { }

    @SubscribeEvent
    public static void onVillagerTrades(VillagerTradesEvent event) {
        if (event.getType() != VillagerProfession.FARMER) return;

        // Append to the normal pools; existing offers and vanilla selection stay intact.
        event.getTrades().get(1).add((trader, random) -> new MerchantOffer(
                new ItemStack(GuaniaoItems.BLUEBERRY.get(), 20), new ItemStack(Items.EMERALD),
                16, 2, 0.05F));
        event.getTrades().get(2).add((trader, random) -> new MerchantOffer(
                new ItemStack(Items.EMERALD), new ItemStack(GuaniaoItems.BLUEBERRY.get(), 4),
                12, 5, 0.05F));
    }
}
