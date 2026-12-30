package fw.market;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import com.tiviacz.travelersbackpack.components.BackpackContainerContents;

public final class Cash {
    public static final int CAP=512;
    private static CompoundTag tag(ItemStack s){return s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();}
    /** Keep damaged/personalised tokens out of nugget recipes as well. */
    public static boolean marked(ItemStack s){
        if(s.isEmpty()||!s.is(Items.GOLD_NUGGET))return false;
        var data=s.get(DataComponents.CUSTOM_DATA);
        return data!=null&&data.getUnsafe().contains("lucky_coin");
    }
    private static final class Standard {
        // Lazily created, read only. Rendering never makes a copy of every visible coin.
        static final ItemStack COIN=coin(1);
    }
    public static boolean isCoin(ItemStack s){return standard(s);}
    public static ItemStack coin(int n){
        if(n<1||n>64)throw new IllegalArgumentException("Invalid coin stack");
        ItemStack stack=new ItemStack(Items.GOLD_NUGGET,n);
        CustomData.update(DataComponents.CUSTOM_DATA,stack,t->t.putBoolean("lucky_coin",true));
        stack.set(DataComponents.CUSTOM_NAME,Component.literal("Монета удачи"));
        return stack;
    }
    /** For transport/storage integrations. Only the exact stock coin, no extra attributes or payloads. */
    public static boolean standard(ItemStack s){
        return marked(s)&&s.getCount()<=64&&ItemStack.isSameItemSameComponents(s,Standard.COIN);
    }
    public static boolean wallet(ItemStack s){
        if(s.isEmpty()||!s.is(Market.WALLET.get())||s.getCount()!=1)return false;
        var data=s.get(DataComponents.CUSTOM_DATA);
        if(data==null)return s.getComponentsPatch().isEmpty();
        var t=data.getUnsafe();
        if(t.size()!=1||!t.contains("frost_coins",Tag.TAG_INT)||s.getComponentsPatch().size()!=1)return false;
        int n=t.getInt("frost_coins");
        return n>=0&&n<=CAP;
    }
    public static int inside(ItemStack s){
        if(!wallet(s))return 0;
        var data=s.get(DataComponents.CUSTOM_DATA);
        return data==null?0:data.getUnsafe().getInt("frost_coins");
    }
    /** Shared art tiers for the inventory, wallet and trade screen. */
    public static int fullness(int n){return n<=0?0:n==1?1:n<8?2:n<64?3:4;}
    static void put(ItemStack s,int n){
        if(!wallet(s)||n<0||n>CAP)throw new IllegalArgumentException("Wallet");
        CustomData.update(DataComponents.CUSTOM_DATA,s,t->t.putInt("frost_coins",n));
    }
    public static String id(ItemStack s){return BuiltInRegistries.ITEM.getKey(s.getItem()).toString();}
    /** Display keys only. Never persist them in place of registry identifiers. */
    static String icon(ItemStack s){
        if(isCoin(s))return "frostmarket:coin";
        if(id(s).equals("tacz:ammo")&&ammo(s))return id(s)+"#"+tag(s).getString("AmmoId");
        return id(s);
    }
    static boolean ammo(ItemStack s){
        if(!id(s).equals("tacz:ammo")||s.getCount()>s.getMaxStackSize())return false;
        String variant=tag(s).getString("AmmoId");
        if(!Set.of("tacz:9mm","tacz:762x39","tacz:12g").contains(variant))return false;
        var sample=CatalogIcon.stack("tacz:ammo#"+variant);
        return !sample.isEmpty()&&ItemStack.isSameItemSameComponents(sample,s);
    }
    static boolean singlePack(net.minecraft.server.level.ServerPlayer p){
        int n=0;
        var inv=p.getInventory();
        for(int i=0;i<inv.getContainerSize();i++)if(backpack(inv.getItem(i)))n++;
        var equipped=com.tiviacz.travelersbackpack.capability.AttachmentUtils.getWearingBackpack(p);
        if(equipped!=null&&backpack(equipped))n++;
        return n==1;
    }
    static boolean protectedGoods(net.minecraft.server.level.ServerPlayer p,ItemStack s){
        if(MarketEvents.personal(p,icon(s)))return true;
        if(backpack(s))for(var component:s.getComponents())
            if(component.value() instanceof BackpackContainerContents c)
                for(var item:c.getItems())if(!item.isEmpty()&&MarketEvents.personal(p,icon(item)))return true;
        return false;
    }
    static boolean sheet(ItemStack s){return id(s).equals("frost_private_atlas:field_sheet");}
    static boolean backpack(ItemStack s){return id(s).equals("travelersbackpack:standard");}
    private static boolean sensitive(CompoundTag t){
        for(String key:t.getAllKeys()){
            String k=key.toLowerCase(Locale.ROOT);
            if(k.contains("bound")||k.contains("owner")||k.contains("soul")||k.contains("seal")||
                k.contains("binding")||k.contains("legend")||k.contains("quest")||k.contains("atlas"))return true;
        }
        return false;
    }
    public static String blocked(ItemStack s){return blocked(s,false);}
    private static String blocked(ItemStack s,boolean nested){
        if(s.isEmpty()||s.getCount()>s.getMaxStackSize())return "Вещь недоступна";
        if(isCoin(s))return nested?null:"Монеты укажи отдельной суммой";
        if(marked(s))return "Форма монеты изменена. Она останется у тебя.";
        if(s.is(Market.WALLET.get()))return "Кошелёк не участвует в обмене";
        if(id(s).equals("tacz:ammo"))return ammo(s)?null:"Не удалось проверить точный калибр или свойства патронов.";
        if(Haul.bale(s))return !nested&&Haul.active(s)?null:"Тюк без целой пломбы или внутри другой сумки";
        if(id(s).equals(RavenPress.NOTE))return "Перепродажа листа без подписи — у Ворона.";
        if(id(s).equals("frostmarket:sealed_gift"))return "Личный свёрток. Открывает только получатель.";
        if(Keepsakes.known(id(s)))return Keepsakes.exact(s)?null:"Особый экземпляр. Убери изменения перед передачей.";
        if(sheet(s))return !nested&&tag(s).hasUUID("frost_carrier")?null:"Печатный лист передавай отдельно";
        if(s.has(DataComponents.CONTAINER)||s.has(DataComponents.BUNDLE_CONTENTS)||s.has(DataComponents.BLOCK_ENTITY_DATA)||
            s.has(DataComponents.ENTITY_DATA)||s.has(DataComponents.BUCKET_ENTITY_DATA)||s.has(DataComponents.CHARGED_PROJECTILES)||
            s.is(Items.WRITTEN_BOOK)||s.is(Items.WRITABLE_BOOK)||s.is(Items.FILLED_MAP)||s.is(Items.BUNDLE))
            return "Вложенное имущество или личная запись. Передай разрешённые вещи отдельно.";
        var d=tag(s);
        if(sensitive(d))return "Вещь с привязкой или печатью";
        if(backpack(s)){
            if(nested)return "Вложенный рюкзак не принимается";
            if(!Set.of("frost_sable_expanded").containsAll(d.getAllKeys()))return "Свойства рюкзака требуют проверки";
            if(s.getCount()!=1||d.contains("frost_sable_expanded")&&(!d.contains("frost_sable_expanded",Tag.TAG_BYTE)
                ||d.getByte("frost_sable_expanded")!=1))return "Нештатная оболочка рюкзака.";
            for(var patch:s.getComponentsPatch().entrySet()){
                var key=BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(patch.getKey());
                if(key==null||patch.getValue().isEmpty())return "Свойства рюкзака требуют проверки";
                if(key.getNamespace().equals("travelersbackpack")){
                    if(!Set.of("storage_slots","upgrade_slots","tool_slots","tier","backpack_container","tools_container","upgrades",
                        "sleeping_bag_color","sort_type","tab_open","render_info","is_visible","show_tool_slots","show_more_buttons",
                        "shift_click_to_backpack","ability_enabled").contains(key.getPath()))return "Сними особые модули рюкзака перед передачей.";
                }else if(!Set.of("minecraft:custom_data","minecraft:custom_name","minecraft:dyed_color").contains(key.toString()))
                    return "Неизвестные свойства рюкзака.";
            }
            for(var component:s.getComponents()){
                if(component.value() instanceof BackpackContainerContents c)
                    for(ItemStack item:c.getItems())if(!item.isEmpty()&&blocked(item,true)!=null)
                        return "В рюкзаке есть защищённая вещь. Вынь её перед обменом.";
            }
            return null;
        }
        if(!d.isEmpty())return "Особые метки. Такой предмет пока нельзя передать.";
        String key=id(s),mod=key.substring(0,key.indexOf(':'));
        if(!Set.of("minecraft","create","naturalist","windswept","frostbases").contains(mod)||
            key.contains("atlas")||key.contains("backpack")||key.contains("schematic")||key.contains("package")
            ||key.contains("linked")||key.contains("pass")&&mod.equals("frostbases"))
            return "Личный или особый предмет. Для маршрута напечатай отдельный лист.";
        for(var entry:s.getComponentsPatch().entrySet()){
            var k=BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(entry.getKey());
            if(k==null||entry.getValue().isEmpty()||!k.getNamespace().equals("minecraft")||!Set.of("custom_name","damage","enchantments","stored_enchantments","trim","dyed_color","repair_cost","potion_contents","attribute_modifiers","unbreakable").contains(k.getPath()))return "Неизвестные свойства. Передача закрыта.";
        }
        return null;
    }
    static String plain(String s){
        StringBuilder out=new StringBuilder();s.codePoints().filter(c->!Character.isISOControl(c)
            &&Character.getType(c)!=Character.FORMAT&&c!=167).limit(64).forEach(out::appendCodePoint);
        return out.toString();
    }
    // Localize registry labels only. No raw components. Control characters are forbidden in user text.
    static String label(Component c){
        if(c.getContents() instanceof TranslatableContents t&&t.getArgs().length==0
            &&t.getKey().matches("[a-zA-Z0-9._/-]{1,120}"))
            return "\001"+t.getKey()+"\002"+plain(c.getString())+"\003";
        return plain(c.getString());
    }
    static String describe(ItemStack s){
        String text=properties(s);
        if(text.length()>1680)return text.substring(0,Math.max(0,text.lastIndexOf('\n',1676)))+"\n…";
        return text;
    }
    static String properties(ItemStack s){
        if(sheet(s))return "Печатный лист · 1 экземпляр";
        if(wallet(s))return "Кошелёк · "+inside(s);
        if(isCoin(s))return "Монета удачи";
        if(ammo(s))return switch(tag(s).getString("AmmoId")){
            case "tacz:9mm"->"Патроны 9 мм · Glock 17";
            case "tacz:12g"->"Патроны 12 калибра · M870";
            default->"Патроны 7,62 × 39 · СКС";
        };
        if(backpack(s)){
            var contents=s.get(com.tiviacz.travelersbackpack.init.ModDataComponents.BACKPACK_CONTAINER.get());
            int size=s.getOrDefault(com.tiviacz.travelersbackpack.init.ModDataComponents.STORAGE_SLOTS.get(),0);
            int filled=0,extra=0;
            for(var component:s.getComponents())if(component.value() instanceof BackpackContainerContents c)
                for(var item:c.getItems())if(!item.isEmpty()){if(contents==c)filled++;else extra++;}
            String result="Походный рюкзак"+(s.has(DataComponents.CUSTOM_NAME)?" «"+plain(s.getHoverName().getString())+"»":"");
            result+="\nЗанято "+filled+(size>0?" из "+size:"")+" ячеек"+(extra>0?" · снаряжение "+extra:"");
            var dye=s.get(DataComponents.DYED_COLOR);
            if(dye!=null)result+="\nЦвет #"+String.format(Locale.ROOT,"%06X",dye.rgb()&0xffffff);
            if(tag(s).getBoolean("frost_sable_expanded"))result+="\nДополнительный ряд Соболя";
            return result+"\nСодержимое передаётся вместе с ним";
        }
        String text=label(s.getItem().getDescription());
        if(s.has(DataComponents.CUSTOM_NAME))text+=" · «"+plain(s.getHoverName().getString())+"»";
        if(s.isDamageableItem())text+="\nПрочность "+(s.getMaxDamage()-s.getDamageValue())+" / "+s.getMaxDamage();
        if(s.has(DataComponents.UNBREAKABLE))text+="\nНе ломается";
        if(s.getOrDefault(DataComponents.REPAIR_COST,0)>0)text+="\nШтраф наковальни "+s.get(DataComponents.REPAIR_COST);
        for(var entry:s.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS,ItemAttributeModifiers.EMPTY).modifiers()){
            var m=entry.modifier();boolean percent=m.operation()!=AttributeModifier.Operation.ADD_VALUE;
            text+="\n"+label(Component.translatable(entry.attribute().value().getDescriptionId()))+
                " "+(m.amount()>0?"+":"")+ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(m.amount()*(percent?100:1))+(percent?"%":"");
        }
        for(var k:List.of(DataComponents.ENCHANTMENTS,DataComponents.STORED_ENCHANTMENTS)){
            var ench=s.get(k);
            if(ench!=null&&!ench.isEmpty())text+="\nЗачарования";
            if(ench!=null)for(var e:ench.entrySet())
                text+="\n"+label(e.getKey().value().description())+" "+e.getIntValue();
        }
        var pot=s.get(DataComponents.POTION_CONTENTS);
        if(pot!=null)for(var effect:pot.getAllEffects())text+="\n"+label(effect.getEffect().value().getDisplayName())+
            " "+(effect.getAmplifier()+1)+" · "+effect.getDuration()/20+" с";
        // Bound exceptional command-created effects well below the view packet limit.
        if(text.length()>28000)return text.substring(0,Math.max(0,text.lastIndexOf('\n',27980)))+"\n…";
        return text;
    }
}
