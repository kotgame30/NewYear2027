package frostdeath;

import java.util.*;
import net.minecraft.core.component.*;
import net.minecraft.world.item.ItemStack;
import com.tiviacz.travelersbackpack.components.BackpackContainerContents;
import com.tiviacz.travelersbackpack.items.TravelersBackpackItem;
import static com.tiviacz.travelersbackpack.init.ModDataComponents.*;

/** Traveler's Backpack 10.1.41 has inline contents. Never attach a live wrapper or expose filters to a buyer. */
final class TravelBags {
    private TravelBags(){}
    static boolean visible(net.minecraft.world.entity.player.Player p){
        return com.tiviacz.travelersbackpack.capability.AttachmentUtils.isWearingBackpack(p)
            &&com.tiviacz.travelersbackpack.capability.AttachmentUtils.getWearingBackpack(p).getOrDefault(IS_VISIBLE.get(),true);
    }
    static boolean isBag(ItemStack s){return s.getItem() instanceof TravelersBackpackItem;}
    private static final Set<DataComponentType<?>> SHELL=Set.of(
        BACKPACK_CONTAINER.get(),TOOLS_CONTAINER.get(),UPGRADES.get(),STORAGE_SLOTS.get(),TOOL_SLOTS.get(),
        UPGRADE_SLOTS.get(),TIER.get(),SLEEPING_BAG_COLOR.get(),DataComponents.DYED_COLOR,RENDER_INFO.get(),
        SLOTS.get(),SHOW_TOOL_SLOTS.get(),SHOW_MORE_BUTTONS.get(),ABILITY_ENABLED.get(),IS_VISIBLE.get(),
        SORT_TYPE.get(),COOLDOWN.get(),UPGRADE_TICK_INTERVAL.get(),SHIFT_CLICK_TO_BACKPACK.get());
    private static final Set<DataComponentType<?>> UNIT=Set.of(
        TAB_OPEN.get(),UPGRADE_ENABLED.get(),BACKPACK_CONTAINER.get(),COOLDOWN.get(),FILTER_TAGS.get(),
        FILTER_SETTINGS.get(),SHIFT_CLICK_TO_BACKPACK.get(),UPGRADE_TICK_INTERVAL.get());
    private static final Set<String> FILTERS=Set.of("pickup_upgrade","magnet_upgrade","feeding_upgrade","refill_upgrade","void_upgrade");
    private static final Map<String,String> TITLES=Map.ofEntries(
        Map.entry("lantern_upgrade","фонарь"),Map.entry("crafting_upgrade","верстак"),Map.entry("furnace_upgrade","печь"),
        Map.entry("smoker_upgrade","коптильня"),Map.entry("blast_furnace_upgrade","плавильня"),
        Map.entry("pickup_upgrade","подбор"),Map.entry("magnet_upgrade","магнит"),Map.entry("feeding_upgrade","питание"),
        Map.entry("refill_upgrade","пополнение"),Map.entry("void_upgrade","утилизация"),
        Map.entry("jukebox_upgrade","проигрыватель"),Map.entry("tanks_upgrade","баки"));
    private static String module(ItemStack v){return Service.icon(v).substring("travelersbackpack:".length());}
    private static boolean defined(ItemStack s,Set<DataComponentType<?>> set){
        for(var e:s.getComponentsPatch().entrySet())if(e.getValue().isEmpty()||!set.contains(e.getKey()))return false;
        return true;
    }
    private static List<ItemStack> unpack(BackpackContainerContents c){return c==null?List.of():c.getItems();}
    static List<ItemStack> contents(ItemStack s,boolean tool){
        return unpack(s.get(tool?TOOLS_CONTAINER.get():BACKPACK_CONTAINER.get()));
    }
    private static List<ItemStack> upgrades(ItemStack s){return unpack(s.get(UPGRADES.get()));}
    static void replace(ItemStack s,boolean tools,List<ItemStack> slots){
        // fromItems performs a deep copy. The component caches its hash. Never edit getItems() in place.
        s.set(tools?TOOLS_CONTAINER.get():BACKPACK_CONTAINER.get(),BackpackContainerContents.fromItems(slots.size(),slots));
        if(tools)s.remove(RENDER_INFO.get());
    }
    /** Pricing the bag and reading known physical compartments are different questions. A name,
     * crafting grid or tank can protect the shell, but must not turn a standard pack into a safe.
     * Unknown storage components, explicitly bound and scenario items never enter this path. */
    static boolean readable(ItemStack s,Rates rules){
        if(!isBag(s)||s.getCount()!=1||rules.blocked(Service.icon(s))||rules.price(Service.icon(s))==null||
           Assay.bound(s)||TrailEvents.personal(s))return false;
        int tier=s.getOrDefault(TIER.get(),0);
        if(tier<0||tier>4||contents(s,false).size()>27+18*tier||contents(s,true).size()>2+tier)return false;
        for(var e:s.getComponentsPatch().entrySet()){
            var key=e.getKey();
            if(e.getValue().isEmpty()||!SHELL.contains(key)&&key!=DataComponents.CUSTOM_NAME&&
               key!=FLUIDS.get()&&key!=FLUID_TANKS.get()&&key!=STARTER_UPGRADES.get())return false;
        }
        return true;
    }
    private static String unsafe(ItemStack s,Rates rules){
        if(!isBag(s)||s.getCount()!=1)return "Нестандартная стопка рюкзаков.";
        if(s.has(STARTER_UPGRADES.get()))return "Комплект ещё не распакован.";
        if(s.has(FLUIDS.get())||s.has(FLUID_TANKS.get()))return "В рюкзаке хранится система баков с жидкостью.";
        if(!defined(s,SHELL))return "На рюкзаке есть личная надпись или неизвестные данные.";
        int level=s.getOrDefault(TIER.get(),0);
        if(level<0||level>4)return "Неизвестный класс рюкзака.";
        int slots=27+18*level,extra=2+level;
        if(s.getOrDefault(STORAGE_SLOTS.get(),slots)!=slots||s.getOrDefault(UPGRADE_SLOTS.get(),extra)!=extra||
                s.getOrDefault(TOOL_SLOTS.get(),extra)!=extra||contents(s,false).size()>slots||
                contents(s,true).size()>extra||upgrades(s).size()>extra)return "Размер отделений отличается от штатного.";
        for(var v:upgrades(s)){
            if(v.isEmpty())continue;
            String id=Service.icon(v);
            if(!id.startsWith("travelersbackpack:")||v.getCount()!=1||!TITLES.containsKey(module(v))||
                rules.price(id)==null||rules.blocked(id))return "Внутри неоценённое улучшение.";
            if(module(v).equals("tanks_upgrade")||v.has(FLUIDS.get())||v.has(FLUID_TANKS.get()))return "Содержимое баков нельзя разделить на приёмке.";
            // FilterSlotItemHandler.isFake() is true only for the filter. Workbench/furnace slots are real items.
            if(!FILTERS.contains(module(v))&&contents(v,false).stream().anyMatch(x->!x.isEmpty()))
                return "Встроенное устройство хранит вещи. Забери их вместе с рюкзаком.";
            if(!defined(v,UNIT))return "Улучшение занято или хранит особые данные.";
        }
        return "";
    }
    static Assay assess(ItemStack s,Rates rules){
        String id=Service.icon(s);
        var grade=rules.price(id);
        if(grade==null)return Assay.keep("Модель рюкзака пока не оценена.");
        String block=unsafe(s,rules);
        if(!block.isEmpty())return Assay.keep(block+" Оболочка остаётся у хозяина.");
        int tier=s.getOrDefault(TIER.get(),0),bonus=0;
        var parts=new ArrayList<String>();
        for(var u:upgrades(s))if(!u.isEmpty()){
            // Installed units cannot be chosen individually. Their replacement cost is included once.
            String part=module(u);
            bonus+=rules.price(Service.icon(u)).points()>=4?2:1;
            parts.add(TITLES.get(part));
        }
        int cost=grade.points()+tier+bonus;
        String what=parts.isEmpty()?"":" Улучшения (+"+bonus+"): "+String.join(", ",parts)+".";
        if(parts.stream().anyMatch(x->FILTERS.stream().anyMatch(f->TITLES.get(f).equals(x))))
            what+=" Личные фильтры сбросятся. Автоматика выключена.";
        String note="Рюкзак без вещей. "+(27+18*tier)+" яч. Основа "+grade.points()+
            (tier==0?"":", ёмкость +"+tier)+"."+what+" Содержимое выбирают отдельно за те же очки.";
        return new Assay(id,id,"",grade.name(),note,cost,1,grade.tone(),false);
    }
    static ItemStack shell(ItemStack src){
        if(!isBag(src)||src.getCount()!=1)throw new IllegalArgumentException("Invalid shell");
        ItemStack result=src.copy();
        result.remove(BACKPACK_CONTAINER.get());
        result.remove(TOOLS_CONTAINER.get());
        result.remove(SLOTS.get()); // memory templates can contain a map or a named item
        result.remove(RENDER_INFO.get());
        result.remove(SORT_TYPE.get());
        result.remove(SHOW_TOOL_SLOTS.get());
        result.remove(SHOW_MORE_BUTTONS.get());
        result.remove(SHIFT_CLICK_TO_BACKPACK.get());
        result.remove(IS_VISIBLE.get());
        result.remove(UPGRADE_TICK_INTERVAL.get());
        if(src.has(UPGRADES.get())){
            var parts=new ArrayList<ItemStack>();
            for(var original:upgrades(src)){
                var installed=original.copy();
                if(!installed.isEmpty()){
                    installed.remove(TAB_OPEN.get());
                    installed.remove(FILTER_SETTINGS.get());
                    installed.remove(FILTER_TAGS.get());
                    installed.remove(SHIFT_CLICK_TO_BACKPACK.get());
                    if(FILTERS.contains(module(installed))){
                        installed.remove(BACKPACK_CONTAINER.get());
                        installed.set(UPGRADE_ENABLED.get(),false);
                    }
                }
                parts.add(installed);
            }
            result.set(UPGRADES.get(),BackpackContainerContents.fromItems(parts.size(),parts));
        }
        return result;
    }
}
