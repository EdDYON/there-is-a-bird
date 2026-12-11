package EdDYON.guaniao.event;

import EdDYON.guaniao.GuaniaoMod;
import EdDYON.guaniao.content.figurine.AvianHarmonyItem;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Local offers are added after ordinary offers initialize; no null entries alter global trade pools. */
@Mod.EventBusSubscriber(modid=GuaniaoMod.MOD_ID)
public final class GuardianTradeEvents {
    private GuardianTradeEvents(){}
    public static ItemStack notes(){
        var stack=new ItemStack(Items.WRITTEN_BOOK);var tag=stack.getOrCreateTag();tag.putString("title","Forest Notes");tag.putString("author","Guardian");tag.putBoolean("GuaniaoGuardianNotes",true);
        var pages=new ListTag();for(int i=0;i<3;i++)pages.add(StringTag.valueOf(Component.Serializer.toJson(Component.translatable("book.guaniao.guardian.page."+i))));tag.put("pages",pages);
        stack.setHoverName(Component.translatable("item.guaniao.guardian_notes"));return stack;
    }
    public static void append(Villager villager){
        if(!villager.getTags().contains("guaniao.guardian")||villager.isBaby())return;
        var profession=villager.getVillagerData().getProfession();
        if(villager.getOffers().stream().anyMatch(offer->profession==VillagerProfession.MASON?offer.getResult().is(EdDYON.guaniao.registry.GuaniaoItems.AVIAN_HARMONY.get())
                :offer.getResult().getTag()!=null&&offer.getResult().getTag().getBoolean("GuaniaoGuardianNotes")))return;
        if(profession==VillagerProfession.MASON){
            var offers=villager.getOffers();offers.add(new MerchantOffer(new ItemStack(Items.EMERALD,12),new ItemStack(Items.STONE,16),AvianHarmonyItem.create(Math.floorMod(villager.getUUID().hashCode(),4)),3,10,.05F));
        }else if(profession==VillagerProfession.LIBRARIAN||profession==VillagerProfession.CARTOGRAPHER){
            villager.getOffers().add(new MerchantOffer(new ItemStack(Items.EMERALD,2),notes(),8,3,.05F));
        }else return;
        villager.getPersistentData().putBoolean("GuaniaoGuardianOffers",true);
    }
    public static int supply(Villager villager,Player player,ItemStack seeds){
        if(!villager.getTags().contains("guaniao.guardian")||!EdDYON.guaniao.content.village.GuardianBirdBehavior.seed(seeds))return 0;
        int offered=Math.min(8,seeds.getCount());var copy=seeds.copyWithCount(offered);var left=villager.getInventory().addItem(copy);int accepted=offered-left.getCount();
        if(!player.getAbilities().instabuild)seeds.shrink(accepted);return accepted;
    }
    @SubscribeEvent public static void interact(PlayerInteractEvent.EntityInteract event){
        if(!event.getLevel().isClientSide&&event.getHand()==InteractionHand.MAIN_HAND&&!event.getEntity().isSpectator()&&event.getTarget() instanceof Villager villager){
            if(event.getEntity().isShiftKeyDown()&&EdDYON.guaniao.content.village.GuardianBirdBehavior.seed(event.getItemStack())&&villager.getTags().contains("guaniao.guardian")){
                int count=supply(villager,event.getEntity(),event.getItemStack());event.getEntity().displayClientMessage(Component.translatable("message.guaniao.guardian.supplied",count),true);
                event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);event.setCanceled(true);return;
            }
            append(villager);
        }
    }
}
