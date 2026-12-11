package EdDYON.guaniao.content.figurine;

import EdDYON.guaniao.content.camera.PhotographData;
import EdDYON.guaniao.registry.GuaniaoItems;
import EdDYON.guaniao.registry.GuaniaoRecipeSerializers;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

/** A photograph is a reusable reference; one clay ball becomes its matching bird model. */
public final class BirdFigurineRecipe extends CustomRecipe {
    public BirdFigurineRecipe(ResourceLocation id,CraftingBookCategory category){super(id,category);}

    private ItemStack photograph(CraftingContainer grid){
        if(!canCraftInDimensions(grid.getWidth(),grid.getHeight()))return ItemStack.EMPTY;
        ItemStack photo=ItemStack.EMPTY;boolean clay=false;
        for(int slot=0;slot<grid.getContainerSize();slot++){
            var stack=grid.getItem(slot);if(stack.isEmpty())continue;
            if(stack.is(GuaniaoItems.PHOTOGRAPH.get())&&photo.isEmpty())photo=stack;
            else if(stack.is(Items.CLAY_BALL)&&!clay)clay=true;
            else return ItemStack.EMPTY;
        }
        return clay&&!BirdFigurineBlockEntity.photoChoices(photo).isEmpty()?photo:ItemStack.EMPTY;
    }
    @Override public boolean matches(CraftingContainer grid,Level level){return !photograph(grid).isEmpty();}
    @Override public ItemStack assemble(CraftingContainer grid,RegistryAccess registries){
        var photo=photograph(grid);if(photo.isEmpty())return ItemStack.EMPTY;
        String species=BirdFigurineBlockEntity.photoChoices(photo).get(0);
        var data=new BirdFigurineData(species,0,0,false,false,true,PhotographData.hasRelicStudy(photo),"");
        var result=new ItemStack(GuaniaoItems.BIRD_FIGURINE.get());var tag=new CompoundTag();
        tag.put("Figurine",data.write());result.addTagElement("BlockEntityTag",tag);return result;
    }
    @Override public NonNullList<ItemStack> getRemainingItems(CraftingContainer grid){
        var remaining=NonNullList.withSize(grid.getContainerSize(),ItemStack.EMPTY);
        if(photograph(grid).isEmpty())return remaining;
        for(int slot=0;slot<grid.getContainerSize();slot++)if(grid.getItem(slot).is(GuaniaoItems.PHOTOGRAPH.get()))
            remaining.set(slot,grid.getItem(slot).copyWithCount(1));
        return remaining;
    }
    @Override public boolean canCraftInDimensions(int width,int height){return width>=2&&height>=2;}
    @Override public ItemStack getResultItem(RegistryAccess registries){return new ItemStack(GuaniaoItems.BIRD_FIGURINE.get());}
    @Override public RecipeSerializer<?> getSerializer(){return GuaniaoRecipeSerializers.BIRD_FIGURINE_FROM_PHOTO.get();}
}
