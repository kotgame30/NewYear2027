package frostdeath;

import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.ShulkerBoxBlock;

/** Server appraisal. Policy, not the colour displayed by the item or its merchant price.
 * Only explicit, recognised shapes can become a trophy. A refused stack stays completely intact. */
record Assay(String key,String icon,String name,String grade,String why,int cost,int portion,int tone,boolean supply) {
    static final Set<String> BREWS=Set.of("minecraft:potion","minecraft:splash_potion","minecraft:lingering_potion","minecraft:tipped_arrow");
    private static final String GUN="tacz:modern_kinetic_gun",AMMO="tacz:ammo";
    private static final Set<String> PRIVATE=Set.of("minecraft:filled_map","minecraft:written_book","minecraft:writable_book",
        "minecraft:knowledge_book","minecraft:recovery_compass","frostmarket:wallet","frostwar:northern_atlas",
        "frostmarket:claim_stamp","frostmarket:grand_box","frostmarket:rainy_pack","frostmarket:house_reserve",
        "frostbases:pass","frostbases:impression","frostbases:mark","frostbases:finder","frostbases:notices","frostbases:remote");
    private static final Set<String> GUN_DATA=Set.of("GunId","GunFireMode","GunCurrentAmmoCount","HasBulletInBarrel");
    private static final ItemStack MONEY=coinShape();
    static ItemStack coinShape(){
        ItemStack v=new ItemStack(Items.GOLD_NUGGET);
        CustomData.update(DataComponents.CUSTOM_DATA,v,t->t.putBoolean("lucky_coin",true));
        v.set(DataComponents.CUSTOM_NAME,Component.literal("Монета удачи"));
        return v;
    }
    Assay series(Rules r){
        if(!trade()||supply||!r.serial().contains(key))return this;
        return new Assay(key,icon,name,grade,why+" Серийная деталь, вклад как у припасов.",cost,portion,tone,true);
    }
    boolean volume(){return key.equals("antiqueatlas:antique_atlas");}
    boolean money(){return key.equals("minecraft:gold_nugget@lucky_coin");}
    boolean free(){return key.equals("frostdeath:owner_only");}
    static Assay privateUnit(ItemStack s){
        return new Assay("frostdeath:owner_only",Service.icon(s),"","Только хозяину",
            "Закрытая часть. Её можно забрать бесплатно до или после окончания выкупа.",1,1,0,false);
    }
    boolean special(){return key.equals("frostdeath:claim_sample");}
    boolean trade(){return cost>0;}
    int price(int count){return count<=0?0:((count-1)/portion+1)*cost;}
    // A previous save can still contain the original appraisal text. Never print its
    // internal arithmetic. The item, the frozen price and the receipt are unchanged.
    String notes(){
        String reason=why.startsWith("Основа ")?why.substring(Math.max(0,why.indexOf(". ")+2))
                .replaceAll(" \\([+−][0-9]+\\)","").replaceAll("Чары \\+[0-9]+","Чары")
                .replace("Отделка +1.","С отделкой."):why;
        return portion>1?"Порция до "+portion+" шт. "+reason:reason;
    }
    static Assay keep(String reason){return new Assay("","","","Остаётся владельцу",reason,0,1,0,false);}
    static boolean bound(ItemStack s){
        var data=s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).getUnsafe();
        return data.contains("frost_bound")||data.contains("frost_legendary")||
            s.getTags().anyMatch(t->Set.of("frostwar:legendary","frostwar:bound","frostdeath:protected","frost:legendary").contains(t.location().toString()));
    }
    static Assay assess(ItemStack s,Rates rules){
        if(s.isEmpty())return keep("Пусто");
        String id=Service.icon(s),key=id,name="";
        String extra="";
        int add=0;
        var data=s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).getUnsafe();
        if(id.equals("minecraft:ender_chest"))return keep("Эндер-сундуки отключены.");
        if(Legend.sample(s))return new Assay("frostdeath:claim_sample",id,"Образец P09","Особая процедура",
            "Только вместо всей доли. Обычная выдача и продажа закрыты.",1,1,4,false);
        if(s.is(Items.PAPER)&&s.has(DataComponents.CUSTOM_NAME))return keep("Записка. Вернётся к хозяину с надписью.");
        if(id.equals("minecraft:map")||id.equals("minecraft:book")||id.equals("minecraft:enchanted_book"))
            return keep("Карты и книги хранятся у владельца.");
        if(TrailEvents.personal(s))return keep("Личное право. Только владельцу.");
        if(id.equals("frostmarket:wallet"))return keep("Кошелёк и его баланс вернутся вместе. Отдельно берут только россыпь.");
        if(bound(s))
            return keep("Привязанный или легендарный предмет. Вернуть только хозяину.");
        if(id.startsWith("frostmarket:"))return keep("Товар рынка без трофейной ставки. Бесплатно возвращается владельцу.");
        if(SpecialStock.atlas(s))return SpecialStock.atlasPrice(s,rules);
        if(PRIVATE.contains(id)||id.equals("antiqueatlas:antique_atlas")||id.startsWith("frost_private_atlas:")||
            s.has(DataComponents.MAP_ID)||s.has(DataComponents.WRITTEN_BOOK_CONTENT)||s.has(DataComponents.WRITABLE_BOOK_CONTENT)||
            s.has(DataComponents.LODESTONE_TRACKER))return keep("Личные данные или право доступа. Остаётся у владельца.");
        var storage=s.get(DataComponents.CONTAINER);
        if(storage!=null&&storage.nonEmptyStream().findAny().isPresent()||s.has(DataComponents.BUNDLE_CONTENTS)||s.has(DataComponents.CONTAINER_LOOT)||
            s.has(DataComponents.BLOCK_ENTITY_DATA)||s.has(DataComponents.ENTITY_DATA)||s.has(DataComponents.BUCKET_ENTITY_DATA)||
            s.is(Items.BUNDLE)||s.getItem() instanceof BlockItem b&&b.getBlock() instanceof ShulkerBoxBlock)return keep("Закрытая ёмкость. Всё содержимое вернётся вместе с ней.");
        if(rules.blocked(id))return keep(rules.restriction(id));
        if(s.getItem() instanceof SpawnEggItem)return keep("Яйцо призыва. Служебная выдача вне выживания.");
        if(id.equals("tacz:attachment"))return keep(data.getString("AttachmentId").equals("tacz:oem_stock_heavy")?
            "Штатный приклад TaCZ. В этой сборке отдельно не выдаётся.":"Самостоятельная модификация не оценена.");
        if(s.getCount()>s.getMaxStackSize()||s.getCount()>99)return keep("Нестандартное количество. Нужна проверка.");
        if(Pockets.backpack(s))return TravelBags.assess(s,rules);
        boolean coin=ItemStack.isSameItemSameComponents(s,MONEY);
        if(coin){key=id+"@lucky_coin";name="Монета удачи";}
        else if(BREWS.contains(id)){
            var mix=s.get(DataComponents.POTION_CONTENTS);
            if(!data.isEmpty()||mix!=null&&(!mix.customEffects().isEmpty()||mix.customColor().isPresent()))
                return keep("Смесь с особыми эффектами или данными. Сохраняется целиком.");
            if(mix==null||mix.potion().isEmpty()||mix.potion().get().unwrapKey().isEmpty())
                return keep("Не задан состав. Заготовка без варианта не оценена.");
            key=id+"@"+mix.potion().get().unwrapKey().get().location();
            if(rules.price(key)==null)return keep("Этот состав ещё не оценён для кампании.");
        }else if(id.equals(GUN)){
            if(!GUN_DATA.containsAll(data.getAllKeys()))
                return keep("Изменённая комплектация. Вложение сохранится вместе с оружием.");
            String model=data.getString("GunId");
            var spec=rules.model(model);
            if(spec==null)return keep("Модель оружия пока не оценена.");
            if(!data.contains("GunId",Tag.TAG_STRING)||s.getCount()!=1||
                (data.contains("GunFireMode")&&(!data.contains("GunFireMode",Tag.TAG_STRING)||
                        !Set.of("SEMI","AUTO","BURST","UNKNOWN").contains(data.getString("GunFireMode"))))||
                (data.contains("GunCurrentAmmoCount")&&!data.contains("GunCurrentAmmoCount",Tag.TAG_INT))||
                (data.contains("HasBulletInBarrel")&&!data.contains("HasBulletInBarrel",Tag.TAG_BYTE)))
                return keep("Не удалось надёжно прочитать магазин.");
            int magazine=data.getInt("GunCurrentAmmoCount");
            if(magazine<0||magazine>spec.magazine())return keep("Изменённая ёмкость магазина.");
            int count=magazine+(data.getBoolean("HasBulletInBarrel")?1:0);
            var ammo=rules.price(AMMO+"@"+spec.ammo());
            if(ammo==null||rules.blocked(AMMO))return keep("Боеприпасы вне таблицы.");
            add=count==0?0:((count-1)/ammo.portion()+1)*ammo.points();
            extra=count==0?" Магазин и патронник пусты.":" Внутри "+count+" патр. Получишь вместе с оружием.";
            key=id+"@"+model;
            name=spec.name()+(count==0?" · пусто":" · "+count+" патр.");
        }else if(id.equals(AMMO)){
            if(data.size()!=1||!data.contains("AmmoId",Tag.TAG_STRING))return keep("Не задан калибр. Патрон без варианта не оценён.");
            String caliber=data.getString("AmmoId");
            key=id+"@"+caliber;
            name="Патроны "+switch(caliber){case "tacz:9mm"->"9 мм";case "tacz:762x39"->"7,62 × 39";case "tacz:12g"->"12 калибра";default->caliber;};
        }else if(!data.isEmpty()){
            String field=id.equals("frostbases:drill")?"charge":"fe";
            boolean tool=(id.equals("frostbases:pack")||id.equals("frostbases:drill"))&&data.size()==2&&
                data.contains(field,Tag.TAG_INT)&&data.contains("capacity",Tag.TAG_INT)&&data.getInt("capacity")>0&&
                data.getInt(field)>=0&&data.getInt(field)<=data.getInt("capacity");
            boolean cell=id.startsWith("frostbases:")&&data.size()==1&&data.contains("remaining_fe",Tag.TAG_INT)&&data.getInt("remaining_fe")>=0;
            if(!tool&&!cell)return keep("Особые данные или вложение. Сохраняется целиком.");
            int fe=data.getInt(tool?field:"remaining_fe");
            if(fe>0){add++;extra=" Заряд "+fe+" FE.";}
        }
        // Never send a custom name, notes or a player-defined component to a stranger.
        for(var part:s.getComponentsPatch().entrySet()){
            var k=part.getKey();
            if(part.getValue().isEmpty())return keep("Изменены базовые свойства.");
            if(k==DataComponents.POTION_CONTENTS&&BREWS.contains(id))continue;
            if(k==DataComponents.CONTAINER&&storage!=null)continue; // checked for actual contents above
            if(k==DataComponents.ENCHANTMENTS||k==DataComponents.STORED_ENCHANTMENTS||k==DataComponents.DAMAGE||
                k==DataComponents.REPAIR_COST||k==DataComponents.TRIM||k==DataComponents.DYED_COLOR||k==DataComponents.CUSTOM_DATA)continue;
            // TaCZ writes its own per-calibre stack limit on a newly built round.
            if(id.equals(AMMO)&&k==DataComponents.MAX_STACK_SIZE&&s.getMaxStackSize()<=99)continue;
            if(k==DataComponents.CUSTOM_NAME)continue;
            if(id.startsWith("frostbases:")&&(k==DataComponents.CUSTOM_MODEL_DATA||k==DataComponents.BLOCK_STATE))continue;
            return keep("Дополнительные свойства или личная надпись. Передача закрыта.");
        }
        var grade=rules.price(key,s);
        if(grade==null)return keep("Предмет ещё не оценён для этой кампании.");
        int levels=s.getEnchantments().entrySet().stream().mapToInt(e->e.getIntValue()).sum();
        var stored=s.get(DataComponents.STORED_ENCHANTMENTS);
        if(stored!=null)levels+=stored.entrySet().stream().mapToInt(e->e.getIntValue()).sum();
        if(levels>0){
            int bonus=levels>=rules.route.enchantStep()?rules.route.enchantExtra():1;
            add+=bonus;extra+=" Чары, сумма уровней — "+levels+".";
        }
        if(s.isDamageableItem()&&s.getMaxDamage()>0){
            int life=Math.max(0,(int)((long)(s.getMaxDamage()-s.getDamageValue())*100/s.getMaxDamage()));
            int discount=life<=rules.route.wornAt()?Math.min(rules.route.discount(),Math.max(0,grade.points()+add-1)):0;
            add-=discount;
            extra+=" Прочность "+(life==0&&s.getDamageValue()<s.getMaxDamage()?"<1":life)+" %"+(discount>0?". Износ учтён.":".");
        }
        if(s.has(DataComponents.TRIM)){add++;extra+=" С отделкой.";}
        String why=grade.reason()+extra;
        return new Assay(key,id,name,grade.name(),why,grade.points()+add,grade.portion(),grade.tone(),grade.bulk());
    }
    String displayIcon(){return money()||icon.startsWith("tacz:")||BREWS.contains(icon)?key:icon;}
    Wire.Line line(int index,int count){
        if(!trade())throw new IllegalStateException("Private quote");
        return new Wire.Line(index,displayIcon(),name,grade,notes(),count,cost,portion,tone);
    }
    CompoundTag save(){
        var v=new CompoundTag();
        v.putString("key",key);v.putString("icon",icon);v.putString("name",name);
        v.putString("grade",grade);v.putString("why",why);v.putInt("cost",cost);
        v.putInt("portion",portion);v.putInt("tone",tone);v.putBoolean("bulk",supply);
        return v;
    }
    static Assay read(CompoundTag v){
        int cost=v.getInt("cost"),portion=v.getInt("portion");
        if(cost<1||cost>20000||portion<1||portion>99)throw new IllegalStateException("Damaged quote");
        return new Assay(v.getString("key"),v.getString("icon"),v.getString("name"),v.getString("grade"),
            v.getString("why"),cost,portion,v.getInt("tone"),v.getBoolean("bulk"));
    }
}
