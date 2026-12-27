package fw.market;

import com.tiviacz.travelersbackpack.init.ModDataComponents;
import com.tiviacz.travelersbackpack.inventory.BackpackWrapper;
import groundwork.Integrated;
import groundwork.SableTailor;
import groundwork.TailorBridge;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/** Existing dialogue routes. The NPCs, quest state, original offers and animations stay in Groundwork. */
public final class Legacy {
    private Legacy() {}
    private static final int GREEN=0x165740, RED=0x943522, INK=0x48392c;
    private static final String BAG="travelersbackpack:standard", EXPANDED="frost_sable_expanded";
    private static final String FULL="Освободи ячейку в инвентаре. Оплату не взяли.";
    private static final String CHANGED="Средства изменились. Проверь оплату ещё раз.";
    private static final List<Supply> goods=new ArrayList<>();
    private static final Map<ServerPlayer,Integer> cooldown=new WeakHashMap<>();
    private static boolean loading;

    private record Supply(int price,ItemStack item) {
        // Groundwork uses literal names from the world's offer.* rows. The underlying
        // vanilla translations are English on a dedicated server, even for Russian clients.
        private String type(){
            if(item.is(Items.DIAMOND_PICKAXE))return "Алмазная кирка";
            if(item.is(Items.GOLDEN_APPLE))return "Золотое яблоко";
            if(item.is(Items.ENDER_PEARL))return "Жемчуг Эндера";
            if(item.is(Items.POTION))return "Зелье";
            return "";
        }
        String name(){
            var title=item.get(DataComponents.CUSTOM_NAME);
            String label=title==null?type():Cash.plain(title.getString());
            if(label.isBlank())label=Cash.plain(item.getHoverName().getString());
            return label+(item.getCount()>1?" × "+item.getCount():"");
        }
        String description(){
            if(type().isEmpty())return Cash.describe(item);
            String result=name()+"\n"+type();
            if(item.isDamageableItem())
                result+=" · Прочность "+(item.getMaxDamage()-item.getDamageValue())+" / "+item.getMaxDamage();
            var potion=item.get(DataComponents.POTION_CONTENTS);
            if(potion!=null)for(var effect:potion.getAllEffects()){
                String label=effect.getEffect().equals(MobEffects.MOVEMENT_SPEED)
                    ?"Скорость":Cash.plain(effect.getEffect().value().getDisplayName().getString());
                result+=" · "+label+" "+(effect.getAmplifier()+1)+" · "+effect.getDuration()/20+" с";
            }
            return result;
        }
    }

    public static void beginStock() { goods.clear(); cooldown.clear(); loading=true; }
    public static void stock(int price,ItemStack item) { if(loading)goods.add(new Supply(price,item.copy())); }
    public static void finishStock() { loading=false; }
    static boolean sells(Item i) { return goods.stream().anyMatch(g->g.item.is(i)); }

    private static boolean valid(ServerPlayer p,Entity npc,String face) {
        ShopRole role=ShopRole.identify(npc);
        return role!=null && role.face.equals(face) && p.level().dimension()==Level.OVERWORLD
            && Market.ready(p) && Market.near(p,npc) && Integrated.questAvailable(p)
            && !Integrated.freezes(p.level()) && p.level().getWorldBorder().isWithinBounds(p.blockPosition());
    }

    private static void spent(CompoundTag root,int amount){
        CompoundTag shops=root.getCompound("shops");
        shops.putLong("spent",shops.getLong("spent")+amount);
        root.put("shops",shops);
    }

    public static void grinch(ServerPlayer p,Entity npc){
        Page.open(p,()->valid(p,npc,"grinch"),false,()->pantry(p,npc,0,"",false));
    }

    private static void pantry(ServerPlayer p,Entity npc,int page,String status,boolean error){
        Bag bag=Bag.of(p);
        Page u=new Page("grinch","Гринч  ·  Лавка",bag.funds());
        u.text(18,46,364,status.isEmpty()?"Кирку? Чай? Сперва покажи монеты.":status,status.isEmpty()?INK:error?RED:GREEN);
        for(int i=0;i<4 && page*4+i<goods.size();i++){
            Supply supply=goods.get(page*4+i);
            int y=61+i*31;
            u.panel(16,y,368,28);
            u.icon(24,y+6,Cash.id(supply.item),supply.description());
            u.text(47,y+10,176,supply.name());
            u.text(225,y+10,66,supply.price+" мон.",bag.balance()<supply.price?RED:GREEN);
            Runnable check=()->preview(p,npc,page,supply);
            if(bag.balance()>=supply.price)u.primary(295,y+4,83,20,"Купить",check);
            else u.button(295,y+4,83,20,"Условия",check);
        }
        if(goods.isEmpty())u.wrap(23,94,345,2,"Утреннюю партию ещё не привезли. Загляни пока в сменные товары.");
        u.button(16,190,191,23,"Заказы и редкости",()->Shops.open(p,npc));
        if(goods.size()>4)u.button(214,190,170,23,page==0?"Другие товары":"К началу",()->pantry(p,npc,1-page,"",false));
        else u.text(218,198,161,"Постоянные товары");
        u.hint("Смена товаров и заказы доступны и через Shift + ПКМ.");
        u.show(p);
    }

    private static void preview(ServerPlayer p,Entity npc,int page,Supply supply){
        Bag b=Bag.of(p);
        boolean enough=b.balance()>=supply.price;
        String debit=enough?Shops.debit(b,supply.price):"Не хватает монет: "+(supply.price-b.balance())+".";
        Page u=new Page("grinch","Гринч  ·  Покупка",b.funds());
        u.panel(16,46,368,57);
        String description=supply.description();
        u.icon(26,65,Cash.id(supply.item),description);
        u.text(52,54,322,supply.name(),GREEN);
        int detail=description.indexOf('\n');
        u.wrap(52,71,322,2,detail<0?"Постоянный товар из лавки Гринча.":description.substring(detail+1).replace('\n',' '));
        u.icon(21,113,"frostmarket:coin","Монета удачи");
        u.text(45,117,322,"Цена за всё: "+supply.price+" мон.");
        u.wrap(21,139,356,2,debit);
        u.text(21,168,356,enough?"Останется при себе: "+(b.balance()-supply.price)+" мон.":"Заработай на поставках для поселения.",enough?GREEN:RED);
        u.button(16,191,110,23,"Назад",()->pantry(p,npc,page,"",false));
        u.primary(133,191,251,23,"Купить за "+supply.price+" мон.",!enough?null:()->{
            String reason=Ledger.commit(p,(root,bag)->{
                if(!valid(p,npc,"grinch")||!goods.contains(supply))return "Лавка закрыта.";
                if(p.tickCount<cooldown.getOrDefault(p,0))return "Погоди, я ещё считаю сдачу!";
                if(bag.balance()<supply.price||!Shops.debit(bag,supply.price).equals(debit))return CHANGED;
                if(!bag.pay(supply.price)||!bag.add(supply.item))return FULL;
                spent(root,supply.price);
                return null;
            });
            if(reason==null){cooldown.put(p,p.tickCount+8);Page.chime(p);}
            pantry(p,npc,page,reason==null?"Куплено: "+supply.name()+"  ·  −"+supply.price+" мон.":reason,reason!=null);
        });
        u.hint("Покупка попадёт в инвентарь. Вещи в сундуках и рюкзаках не трогаем.");
        u.show(p);
    }

    private record Material(Item item,String name,int amount){}
    private static List<Material> cost(ShopCatalog.Tailor fee,boolean upgrade){
        return List.of(new Material(Items.LEATHER,"Кожа",fee.leather()),
                       new Material(Items.STRING,"Нить",fee.thread()),
                       new Material(upgrade?Items.IRON_INGOT:Items.CHEST,upgrade?"Железо":"Сундук",fee.extra()));
    }

    public static void tailor(ServerPlayer p,Entity npc,boolean upgrade){
        if(npc instanceof SableTailor tailor)
            Page.open(p,()->valid(p,tailor,"sable"),false,()->workshop(p,tailor,upgrade,""));
    }

    private static String qualification(ServerPlayer p,boolean upgrade,ItemStack held){
        if(!BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(BAG)))return "Мастерская рюкзаков сейчас недоступна.";
        if(!upgrade)return TailorBridge.hasBackpack(p)?"У тебя уже есть походный рюкзак.":null;
        if(!TailorBridge.upgradeAllowed.test(p))return "Сначала закончи моё второе задание.";
        if(!Cash.backpack(held)||held.getCount()!=1)return "Возьми обычный походный рюкзак в основную руку.";
        return held.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getBoolean(EXPANDED)
            ?"У этого рюкзака уже есть дополнительный ряд.":null;
    }

    private static void workshop(ServerPlayer p,SableTailor npc,boolean upgrade,String error){
        ShopCatalog.Tailor fee=Shops.fee(upgrade);
        Bag bag=Bag.of(p);
        var u=new Page("sable",upgrade?"Соболь  ·  Расширение":"Соболь  ·  Пошив",bag.funds());
        u.icon(19,47,BAG,upgrade?"Содержимое останется внутри.":"Походный рюкзак");
        u.wrap(43,46,337,2,upgrade?"Пришью ещё один ряд. Получишь девять новых ячеек в рюкзаке из руки.":"Сошью тебе походный рюкзак. Принеси всё для выкройки и оплати работу.");
        int slot=p.getInventory().selected;
        ItemStack held=bag.get(slot);
        String problem=qualification(p,upgrade,held);
        boolean enough=bag.balance()>=fee.coins();
        int col=0;
        for(var mat:cost(fee,upgrade)){
            int x=16+124*col++, have=bag.count(new ItemStack(mat.item));
            u.panel(x,74,120,40);
            u.icon(x+6,86,BuiltInRegistries.ITEM.getKey(mat.item).toString(),mat.name+" × "+mat.amount);
            u.text(x+28,82,87,mat.name);
            u.text(x+28,96,87,have+" / "+mat.amount,have>=mat.amount?GREEN:RED);
            if(have<mat.amount)enough=false;
        }
        u.icon(19,120,"frostmarket:coin","Монета удачи");
        u.text(42,124,336,"Работа: "+fee.coins()+" мон.",bag.balance()>=fee.coins()?INK:RED);
        String debit=bag.balance()<fee.coins()?"Не хватает монет: "+(fee.coins()-bag.balance())+".":Shops.debit(bag,fee.coins());
        u.wrap(19,143,358,2,debit);
        String status=!error.isEmpty()?error:problem!=null?problem:enough?"Материалы на месте. Начинаем?":"Принеси недостающие материалы и монеты.";
        u.text(19,171,360,status,problem!=null||!error.isEmpty()||!enough?RED:GREEN);
        u.button(16,191,112,23,"Отказаться",()->Page.close(p));
        u.primary(135,191,249,23,upgrade?"Добавить девять ячеек":"Сшить рюкзак",problem!=null||!enough?null:
            ()->stitch(p,npc,upgrade,fee,slot,held,debit));
        u.hint("Материалы бери обычные, без меток. Кошельки годятся для оплаты.");
        u.show(p);
    }

    private static void stitch(ServerPlayer p,SableTailor npc,boolean upgrade,ShopCatalog.Tailor fee,
                               int slot,ItemStack original,String debit){
        String reason=Ledger.commit(p,(root,bag)->{
            if(!valid(p,npc,"sable")||!fee.equals(Shops.fee(upgrade)))return "Подойди к портному ещё раз.";
            if(upgrade&&(p.getInventory().selected!=slot||!ItemStack.matches(original,bag.get(slot))))
                return "Рюкзак в руке изменился. Проверь заказ.";
            String problem=qualification(p,upgrade,bag.get(slot));
            if(problem!=null)return problem;
            ItemStack result=upgrade?bag.get(slot).copy():new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(BAG)));
            BackpackWrapper.initializeSize(result);
            if(upgrade){
                var size=ModDataComponents.STORAGE_SLOTS.get();
                int normal=result.getOrDefault(size,0);
                if(normal<=0||normal>63)return "У этого рюкзака необычный размер.";
                result.set(size,normal+9);
                CustomData.update(DataComponents.CUSTOM_DATA,result,t->t.putBoolean(EXPANDED,true));
            }
            if(bag.balance()<fee.coins()||!debit.equals(Shops.debit(bag,fee.coins()))||!bag.pay(fee.coins()))return CHANGED;
            for(var mat:cost(fee,upgrade))if(!bag.take(new ItemStack(mat.item),mat.amount))return "Не хватает материалов.";
            if(upgrade)bag.set(slot,result);
            else if(!bag.add(result))return FULL;
            spent(root,fee.coins());
            return null;
        });
        if(reason!=null){workshop(p,npc,upgrade,reason);return;}
        Page.close(p);
        npc.present(p,upgrade);
        Page.message(p,upgrade?"Соболь добавил девять ячеек. Содержимое осталось внутри.":"Соболь сшил походный рюкзак.");
    }
}
