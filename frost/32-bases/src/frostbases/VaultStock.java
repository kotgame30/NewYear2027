package frostbases;

import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.ShulkerBoxBlock;

/** Positive list at the vault boundary. Deposits and raid candidates use the
 * same rule. A withdrawal by the owner always remains possible, including
 * after the rules change. No optional registry dependencies in saved stock. */
final class VaultStock {
    private VaultStock(){}
    private static final Set<String> STOCK=Set.of(
        "andesite_alloy","brass_ingot","zinc_ingot","brass_sheet","copper_sheet","iron_sheet",
        "golden_sheet","precision_mechanism","electron_tube","polished_rose_quartz","rose_quartz",
        "shaft","cogwheel","large_cogwheel","fluid_pipe","mechanical_pump","fluid_tank",
        "steam_engine","wheat_flour");
    static final String CASE="Вложенные хранилища не помещаются";
    static final String RECORD="Документы, карты и пропуска хранят отдельно";
    static final String OTHER="Этот предмет нельзя положить в сейф";
    static final String DATA="Особые данные предмета · хранить отдельно";
    private static final String KIT="Сними заряд и содержимое прибора";
    private static boolean cell(ItemStack s){
        var data=s.get(DataComponents.CUSTOM_DATA);
        if(data==null)return true;
        var tag=data.getUnsafe();
        String key=s.is(FrostBases.DRILL.get())?"charge":"fe";
        return s.getCount()==1 && tag.size()==2 && tag.contains(key,Tag.TAG_INT) &&
            tag.contains("capacity",Tag.TAG_INT) && tag.getInt("capacity")>0 &&
            tag.getInt(key)>=0 && tag.getInt(key)<=tag.getInt("capacity");
    }
    private static String workshop(ItemStack s){
        if(s.getItem() instanceof PowerKit kit)
            return ItemStack.isSameItemSameComponents(s,kit.stack(Equipment.Kit.series(s),0))?null:KIT;
        if(s.getItem() instanceof Equipment.Kit kit)
            return ItemStack.isSameItemSameComponents(s,kit.stack(Equipment.Kit.series(s)))?null:KIT;
        if(s.is(FrostBases.PASS.get()) || s.is(FrostBases.IMPRESSION.get()))return RECORD;
        if(Part.PACK.is(s) || s.is(FrostBases.DRILL.get())){
            if(!cell(s))return DATA;
            for(var key:s.getComponentsPatch().entrySet())if(key.getKey()!=DataComponents.CUSTOM_DATA || key.getValue().isEmpty())return DATA;
            return null;
        }
        if(Part.CUTTERS.is(s) || Part.LOCK_PROBE.is(s)){
            for(var key:s.getComponentsPatch().entrySet())if(key.getKey()!=DataComponents.DAMAGE || key.getValue().isEmpty())return DATA;
            return null;
        }
        if(!s.getComponentsPatch().isEmpty())return DATA;
        return Part.component(s) || FrostBases.portion(s) || s.is(FrostBases.WEDGE.get()) ||
            s.is(FrostBases.CHALK.get()) || Marks.newKit(s)?null:OTHER;
    }
    private static boolean plainName(ItemStack stack){
        var name=stack.get(DataComponents.CUSTOM_NAME);
        return name!=null && name.getContents() instanceof PlainTextContents && name.getSiblings().isEmpty() &&
            name.getStyle().isEmpty() && name.getString().length()<=50;
    }
    // Mirrors the physical ItemStack emitted by FrostMarket Cash.coin(1) (c9247ce).
    // Compare *all* components, not just the marker. Never mint or normalise a deposit.
    private static final class Coin {
        private static final ItemStack STANDARD = reference();
        private static ItemStack reference(){
            var item = new ItemStack(Items.GOLD_NUGGET);
            net.minecraft.world.item.component.CustomData.update(DataComponents.CUSTOM_DATA,item,
                data -> data.putBoolean("lucky_coin",true));
            item.set(DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Монета удачи"));
            return item;
        }
    }
    static boolean standardCoin(ItemStack stack){
        return stack.is(Items.GOLD_NUGGET) && stack.getCount()>=1 && stack.getCount()<=64 &&
            ItemStack.isSameItemSameComponents(stack,Coin.STANDARD);
    }
    static String refusal(ItemStack s){
        if(s.isEmpty() || s.getCount()>s.getMaxStackSize())return OTHER;
        if(s.has(DataComponents.CONTAINER) || s.has(DataComponents.BUNDLE_CONTENTS) ||
            s.has(DataComponents.BLOCK_ENTITY_DATA) || s.is(Items.BUNDLE) ||
            s.getItem() instanceof BlockItem b && b.getBlock() instanceof ShulkerBoxBlock)return CASE;
        if(RaidSeal.volume(s))return null;
        var id=BuiltInRegistries.ITEM.getKey(s.getItem());
        if(id.getNamespace().equals("frostbases"))return workshop(s);
        if(id.getNamespace().equals("create"))
            return STOCK.contains(id.getPath()) && s.getComponentsPatch().isEmpty()?null:OTHER;
        if(!id.getNamespace().equals("minecraft"))return OTHER;
        if(s.is(Items.FILLED_MAP) || s.is(Items.WRITTEN_BOOK) || s.is(Items.WRITABLE_BOOK))return RECORD;
        if(s.is(Items.GOLD_NUGGET) && s.has(DataComponents.CUSTOM_DATA))return standardCoin(s)?null:DATA;
        if(s.has(DataComponents.CUSTOM_DATA) && !Marks.clipOnly(s))return DATA;
        for(var e:s.getComponentsPatch().entrySet()){
            var key=e.getKey();
            if(e.getValue().isEmpty())return DATA;
            if(key==DataComponents.DAMAGE || key==DataComponents.ENCHANTMENTS || key==DataComponents.REPAIR_COST ||
                key==DataComponents.TRIM || key==DataComponents.DYED_COLOR || key==DataComponents.CUSTOM_DATA ||
                key==DataComponents.STORED_ENCHANTMENTS && s.is(Items.ENCHANTED_BOOK))continue;
            if(key==DataComponents.CUSTOM_NAME && Marks.candidate(s) && plainName(s))continue;
            return DATA;
        }
        return null;
    }
    // A clip still travels with the actual item. A menu thumbnail must not
    // be a free inspection of its presence or transmit its private binding.
    static ItemStack icon(ItemStack s){
        if(RaidSeal.volume(s))return new ItemStack(s.getItem());
        var copy=s.copy();
        if(Marks.clipOnly(s))copy.remove(DataComponents.CUSTOM_DATA);
        return copy;
    }
}
