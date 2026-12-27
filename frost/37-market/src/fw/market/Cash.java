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
    public static boolean isCoin(ItemStack s){
        return !s.isEmpty()&&s.is(Items.GOLD_NUGGET)&&tag(s).getBoolean("lucky_coin");
    }
    public static ItemStack coin(int n){
        if(n<1||n>64)throw new IllegalArgumentException("Invalid coin stack");
        ItemStack stack=new ItemStack(Items.GOLD_NUGGET,n);
        CustomData.update(DataComponents.CUSTOM_DATA,stack,t->t.putBoolean("lucky_coin",true));
        stack.set(DataComponents.CUSTOM_NAME,Component.literal("Монета удачи"));
        return stack;
    }
    /** For transport/storage integrations. Only the exact stock coin, no extra attributes or payloads. */
    public static boolean standard(ItemStack s){
        return isCoin(s)&&s.getCount()<=64&&ItemStack.isSameItemSameComponents(s,coin(1));
    }
    public static boolean wallet(ItemStack s){return !s.isEmpty()&&s.is(Market.WALLET.get())&&s.getCount()==1;}
    public static int inside(ItemStack s){if(!wallet(s))return 0;int n=tag(s).getInt("frost_coins");return n>=0&&n<=CAP?n:0;}
    static void put(ItemStack s,int n){
        if(!wallet(s)||n<0||n>CAP)throw new IllegalArgumentException("Wallet");
        CustomData.update(DataComponents.CUSTOM_DATA,s,t->t.putInt("frost_coins",n));
    }
    public static String id(ItemStack s){return BuiltInRegistries.ITEM.getKey(s.getItem()).toString();}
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
        if(wallet(s))return "Вынь деньги из кошелька";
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
            if(k==null||!k.getNamespace().equals("minecraft"))return "Неизвестные свойства. Передача закрыта.";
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
        if(sheet(s))return "Печатный лист · 1 экземпляр";
        if(wallet(s))return "Кошелёк · "+inside(s);
        if(isCoin(s))return "Монета удачи";
        if(backpack(s)){
            int filled=0;for(var component:s.getComponents())if(component.value() instanceof BackpackContainerContents c)
                for(var item:c.getItems())if(!item.isEmpty())filled++;
            return "Походный рюкзак · занято ячеек "+filled+"\nСодержимое передаётся вместе с ним";
        }
        String text=label(s.getItem().getDescription());
        if(s.has(DataComponents.CUSTOM_NAME))text+=" · «"+plain(s.getHoverName().getString())+"»";
        if(s.isDamageableItem())text+="\nПрочность "+(s.getMaxDamage()-s.getDamageValue())+" / "+s.getMaxDamage();
        for(var entry:s.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS,ItemAttributeModifiers.EMPTY).modifiers()){
            var m=entry.modifier();boolean percent=m.operation()!=AttributeModifier.Operation.ADD_VALUE;
            text+="\n"+label(Component.translatable(entry.attribute().value().getDescriptionId()))+
                " "+(m.amount()>0?"+":"")+ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(m.amount()*(percent?100:1))+(percent?"%":"");
        }
        for(var k:List.of(DataComponents.ENCHANTMENTS,DataComponents.STORED_ENCHANTMENTS)){
            var ench=s.get(k);
            if(ench!=null)for(var e:ench.entrySet())
                text+="\n"+label(e.getKey().value().description())+" "+e.getIntValue();
        }
        var pot=s.get(DataComponents.POTION_CONTENTS);
        if(pot!=null)for(var effect:pot.getAllEffects())text+="\n"+label(effect.getEffect().value().getDisplayName())+
            " "+(effect.getAmplifier()+1)+" · "+effect.getDuration()/20+" с";
        if(text.length()>1680)return text.substring(0,Math.max(0,text.lastIndexOf('\n',1676)))+"\n…";
        return text;
    }
}
