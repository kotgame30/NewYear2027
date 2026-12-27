package frostbases;

import java.util.List;
import java.util.Optional;
import mezz.jei.api.*;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.ingredients.subtypes.*;
import mezz.jei.api.recipe.*;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.recipe.transfer.*;
import mezz.jei.api.registration.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

/** Compiled only against the selected JEI API. No common class loads this
 * plugin. Create supplies its own basin, press and polishing illustrations. */
@JeiPlugin
public final class WorkshopRecipes implements IModPlugin {
    private static final RecipeType<Pattern> WORK=RecipeType.create("frostbases","soldering",Pattern.class);
    private static ResourceLocation key(String path){return ResourceLocation.fromNamespaceAndPath("frostbases",path);}
    private static ItemStack jig(EquipmentSeries series){return FrostBases.kit(PowerType.FABRICATOR).stack(series,0);}
    @Override public ResourceLocation getPluginUid(){return key("workshop");}

    @Override public void onRuntimeAvailable(mezz.jei.api.runtime.IJeiRuntime runtime){
        frostbases.client.WorkshopHelp.bind(stack->runtime.getRecipesGui().show(
            runtime.getJeiHelpers().getFocusFactory().createFocus(RecipeIngredientRole.OUTPUT,
                mezz.jei.api.constants.VanillaTypes.ITEM_STACK,stack)));
    }
    @Override public void onRuntimeUnavailable(){frostbases.client.WorkshopHelp.bind(null);}
    @Override public void registerItemSubtypes(ISubtypeRegistration r){
        // Appearance is public and relevant to crafting. Energy, names,
        // inventories and owners must never become part of a JEI identifier.
        var finish=new ISubtypeInterpreter<ItemStack>(){
            @Override public Object getSubtypeData(ItemStack stack,UidContext context){
                return Equipment.Kit.series(stack).getSerializedName();
            }
            @Override public String getLegacyStringSubtypeInfo(ItemStack stack,UidContext context){
                return Equipment.Kit.series(stack).getSerializedName();
            }
        };
        r.registerSubtypeInterpreter(FrostBases.CORE_KIT.get(),finish);
        r.registerSubtypeInterpreter(FrostBases.VAULT_KIT.get(),finish);
        for(var type:PowerType.values())r.registerSubtypeInterpreter(FrostBases.kit(type),finish);
    }
    @Override public void registerCategories(IRecipeCategoryRegistration r){r.addRecipeCategories(new Solder(r));}
    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration r){
        for(var series:EquipmentSeries.values())r.addRecipeCatalyst(jig(series),WORK);
    }
    @Override public void registerRecipes(IRecipeRegistration r){
        r.addRecipes(WORK,List.of(Pattern.values()));
    }
    @Override public void registerRecipeTransferHandlers(IRecipeTransferRegistration r){
        r.addRecipeTransferHandler(new Deliver(r.getTransferHelper()),WORK);
    }

    private record Deliver(IRecipeTransferHandlerHelper help) implements IRecipeTransferHandler<PlantMenu,Pattern> {
        @Override public Class<? extends PlantMenu> getContainerClass(){return PlantMenu.class;}
        @Override public Optional<MenuType<PlantMenu>> getMenuType(){return Optional.of(FrostBases.PLANT.get());}
        @Override public RecipeType<Pattern> getRecipeType(){return WORK;}
        @Override public IRecipeTransferError transferRecipe(PlantMenu m,Pattern jig,IRecipeSlotsView view,Player p,boolean many,boolean commit){
            var local=Minecraft.getInstance();
            if(m.type!=PowerType.FABRICATOR || local.gameMode==null || local.player!=p || p.containerMenu!=m)
                return help.createInternalError();
            String why=m.shortage(jig,many);
            if(!why.isEmpty())return help.createUserErrorWithTooltip(Component.literal(why));
            if(commit)local.gameMode.handleInventoryButtonClick(m.containerId,PlantMenu.request(jig,many));
            return null;
        }
    }

    private static final class Solder extends AbstractRecipeCategory<Pattern> {
        private static final int PAPER=0xffffedc6,BRASS=0xffe6ad65,TIN=0xffa4bebc,INK=0xff131f24;
        Solder(IRecipeCategoryRegistration r){
            super(WORK,Component.translatable("part.frostbases.solder"),
                r.getJeiHelpers().getGuiHelper().createDrawableItemStack(jig(EquipmentSeries.STANDARD)),152,57);
        }
        @Override public ResourceLocation getRegistryName(Pattern jig){return key("soldering/"+jig.product.id());}
        @Override public void setRecipe(IRecipeLayoutBuilder layout,Pattern jig,IFocusGroup focus){
            for(int i=0;i<3;i++)layout.addInputSlot(8+i*26,8).addItemStack(new ItemStack(jig.ingredient(i)));
            layout.addOutputSlot(124,8).addItemStack(jig.result());
        }
        private void socket(GuiGraphics g,int x,int rim){
            g.fill(x-2,6,x+18,26,rim);g.fill(x-1,7,x+17,25,INK);
        }
        @Override public void draw(Pattern jig,IRecipeSlotsView view,GuiGraphics g,double mx,double my){
            var font=Minecraft.getInstance().font;
            g.fill(0,0,152,57,INK);g.fill(1,1,151,56,0xff37494e);
            g.fill(2,2,150,3,TIN);g.fill(2,3,3,55,TIN);
            g.fill(9,15,140,17,BRASS);
            for(int i=0;i<3;i++)socket(g,8+i*26,TIN);
            socket(g,124,BRASS);
            for(int i=0;i<4;i++){
                int x=86+i*8;
                int c=((int)(net.minecraft.Util.getMillis()/225%5)>=i)?0xff93e7bc:0xff617779;
                g.fill(x,11,x+3,21,INK);g.fill(x,12,x+2,20,c);
            }
            g.fill(6,30,146,43,INK);
            String name=jig.result().getHoverName().getString();
            g.drawString(font,font.plainSubstrByWidth(name,130),10,33,PAPER,false);
            g.drawString(font,jig.work+" FE  →  "+jig.batch,9,46,BRASS,false);
        }
    }
}
