package fw.market.guide;

import com.tacz.guns.api.item.builder.GunItemBuilder;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Standard JEI information pages only: existing public items, no invented recipes,
 * no rewards or player state, no server access, no changes to item components/trading. */
final class AcquisitionInfo {
    private static final String[] FORGE_ITEMS={"frosteye:last_stitch","frosteye:hush","frosteye:mercury_serpent","frosteye:north_gate","frosteye:red_thaw","frosteye:hound","frosteye:last_camp","frosteye:dawn_bell","frosteye:midnight","frosteye:lost_name","frosteye:winter_word","frosteye:kiln_heart","frosteye:ice_throne","frosteye:three_voices","frosteye:cinder_sun","frosteye:final_harvest","frosteye:afterlight","frosteye:constellation","frosteye:high_noon"};
    // Existing virtual item subtypes in the installed WinterForge Minecraft pack.
    private static final String[] FORGE_TACZ={"winterforge:caliber_seven","winterforge:whiteout","winterforge:polar_night"};
    private static final Item[] FORMS={
        Items.MAGMA_CREAM,Items.SUGAR,Items.LAPIS_LAZULI,Items.HONEYCOMB,
        Items.PHANTOM_MEMBRANE,Items.IRON_INGOT,Items.GOLDEN_CARROT,Items.SPIDER_EYE,
        Items.FERMENTED_SPIDER_EYE,Items.SNOWBALL,Items.PUFFERFISH,Items.AMETHYST_SHARD,
        Items.SLIME_BALL,Items.FIRE_CHARGE,Items.POISONOUS_POTATO,Items.GLISTERING_MELON_SLICE
    };
    private static Component forgeHint(){
        return Component.literal("Зимняя кузница: пустой основной рукой Shift + ПКМ по столу кузнеца. Выберите чертёж в книге; она покажет требования книги, навыков и материалов. Это не рецепт обычного верстака.");
    }
    private static Component alchemyHint(){
        return Component.literal("Алхимия: Shift + ПКМ по варочной стойке, обычный режим без особых предметов в руках. Выберите форму; навыки, доступность и расход проверяются в открытом окне.");
    }
    private static void info(IRecipeRegistration reg, Item item, Component... lines){
        if(item!=Items.AIR)reg.addIngredientInfo(new ItemStack(item),VanillaTypes.ITEM_STACK,lines);
    }
    private static Item item(String id){
        var key=ResourceLocation.tryParse(id);
        return key==null?Items.AIR:BuiltInRegistries.ITEM.getOptional(key).orElse(Items.AIR);
    }
    static void register(IRecipeRegistration reg){
        // No fictitious acquisition price: actual trade availability remains
        // in MarketSources' existing server-authoritative live source pages.
        info(reg,Items.SMITHING_TABLE,forgeHint());
        info(reg,Items.BREWING_STAND,alchemyHint());
        for(int i=0;i<FORMS.length;i++){
            Item input=FORMS[i];
            var ingredient=Component.literal("Основной ингредиент: ").append(input.getDescription());
            info(reg,item("frosteye:elixir_"+i),alchemyHint(),ingredient,
                Component.literal("Также нужны обычная стеклянная бутылочка и адский нарост. Топливо зависит от навыков. Источники материалов см. в JEI."));
            info(reg,input,Component.literal("Один из ингредиентов особой алхимии."),alchemyHint());
        }
        for(Item input:List.of(Items.GLASS_BOTTLE,Items.NETHER_WART,Items.BLAZE_POWDER,Items.GLOWSTONE_DUST))
            info(reg,input,Component.literal("Используется в особой алхимии; необходимость и расход показывает выбранная форма."),alchemyHint());
        for(String id:FORGE_ITEMS)info(reg,item(id),forgeHint());
        // JEI already knows TaCZ's item subtypes. Build only a display sample of
        // an existing virtual item, not an inventory award or a new ingredient.
        // On absent/late optional registry, the station hint still works.
        for(String id:FORGE_TACZ){
            try{
                var key=ResourceLocation.tryParse(id);
                if(key==null)continue;
                ItemStack sample=GunItemBuilder.create().setId(key).build();
                if(!sample.isEmpty())reg.addIngredientInfo(sample,VanillaTypes.ITEM_STACK,forgeHint());
            }catch(RuntimeException|LinkageError unavailable){
                // Optional typed sample not available. No game state affected.
            }
        }
    }
}
