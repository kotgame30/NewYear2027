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

    record Supply(int price,ItemStack item) {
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
            String label=title==null?(item.is(Items.ENDER_PEARL)?"Жемчуг для экспедиции":type()):Cash.plain(title.getString());
            if(label.isBlank())label=Cash.plain(item.getHoverName().getString());
            return label+(item.getCount()>1?" × "+item.getCount():"");
        }
        String manifest(){
            String label=name();int count=item.getCount();
            return count<=1?label:"×"+count+" "+label.substring(0,label.length()-(" × "+count).length());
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
    private static ItemStack namedPearl(){var s=new ItemStack(Items.ENDER_PEARL);s.set(DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Жемчуг для экспедиции"));return s;}
    public static void stock(int price,ItemStack item) { if(loading){var copy=item.copy();if(ItemStack.isSameItemSameComponents(namedPearl(),copy))copy.remove(DataComponents.CUSTOM_NAME);goods.add(new Supply(price,copy));} }
    public static void finishStock() { loading=false; Shops.invalidateStock(); }
    static boolean sells(Item i) { return goods.stream().anyMatch(g->g.item.is(i)); }

    private static boolean valid(ServerPlayer p,Entity npc,String face) {
        ShopRole role=ShopRole.identify(npc);
        return role!=null && role.face.equals(face) && p.level().dimension()==Level.OVERWORLD
            && Market.ready(p) && Market.near(p,npc) && SiteBook.visible(face)
            && !Integrated.freezes(p.level()) && p.level().getWorldBorder().isWithinBounds(p.blockPosition());
    }

    private static void spent(CompoundTag root,int amount){
        CompoundTag shops=root.getCompound("shops");
        shops.putLong("spent",shops.getLong("spent")+amount);
        root.put("shops",shops);
    }

    public static void grinch(ServerPlayer p,Entity npc){
        Page.open(p,()->valid(p,npc,"grinch"),false,()->{Page.locate(p,"grinch");pantry(p,npc,0,"",false);});
    }

    static void pantry(ServerPlayer p,Entity npc,int page,String status,boolean error){
        Bag bag=Bag.of(p);
        Page u=new Page("grinch","Гринч  ·  Лавка",bag.funds());
        if(status.isEmpty()&&bag.count(namedPearl())>0)u.button(20,40,211,20,"Обменять старый жемчуг", "Бесплатно: именной жемчуг для экспедиции в обычный, 1:1",()->{
            String result=Ledger.commit(p,(root,b)->{if(!valid(p,npc,"grinch"))return "Лавка закрыта.";var old=namedPearl();int n=b.count(old);if(n<=0||!b.take(old,n))return "Именной жемчуг не найден.";while(n>0){int amount=Math.min(16,n);if(!b.add(new ItemStack(Items.ENDER_PEARL,amount)))return FULL;n-=amount;}return null;});
            pantry(p,npc,page,result==null?"Жемчуг обменян без потерь.":result,result!=null);
        });
        else u.text(20,47,218,status.isEmpty()?"Поштучно или всё за раз?":status,status.isEmpty()?INK:error?RED:GREEN);
        u.button(241,40,143,20,"Собрать посылку","Несколько припасов с одной оплатой",goods.isEmpty()?null:()->ParcelDesk.open(p,npc));
        int pages=Math.max(1,(goods.size()+3)/4);
        for(int i=0;i<4 && page*4+i<goods.size();i++){
            Supply supply=goods.get(page*4+i);
            int y=61+i*31;
            u.panel(16,y,368,28);
            u.icon(24,y+6,Cash.icon(supply.item),supply.description());
            u.text(47,y+10,176,supply.name());
            u.icon(226,y+6,"frostmarket:coin","Цена за партию · "+supply.price+" мон.");
            u.text(247,y+10,43,""+supply.price,bag.balance()<supply.price?RED:GREEN);
            Runnable check=()->preview(p,npc,page,supply);
            if(bag.balance()>=supply.price)u.primary(295,y+4,83,20,"Купить",check);
            else u.button(295,y+4,83,20,"Условия",check);
        }
        if(goods.isEmpty()){
            u.panel(16,86,368,38);
            u.wrap(23,94,345,2,"Утреннюю партию ещё не привезли. Загляни пока в сменные товары.");
        }
        u.button(16,190,191,23,"Заказы и редкости",()->Shops.open(p,npc));
        if(goods.size()>4)u.button(214,190,170,23,page==pages-1?"К началу":"Другие товары",()->pantry(p,npc,(page+1)%pages,"",false));
        else u.text(218,198,161,"Постоянные товары");
        u.hint("Расходники и заказы ждут на первом прилавке.");
        u.show(p);
    }

    private static void preview(ServerPlayer p,Entity npc,int page,Supply supply){
        Bag b=Bag.of(p);
        boolean enough=b.balance()>=supply.price;
        String debit=enough?Shops.debit(b,supply.price):"Не хватает монет: "+(supply.price-b.balance())+".";
        Page u=new Page("grinch","Гринч  ·  Покупка",b.funds());
        u.skin("letter");
        u.panel(16,46,368,57);
        String description=supply.description();
        u.icon(26,65,Cash.icon(supply.item),description);
        u.text(52,54,322,supply.name(),GREEN);
        int detail=description.indexOf('\n');
        u.wrap(52,71,322,2,detail<0?"Постоянный товар из лавки Гринча.":description.substring(detail+1).replace('\n',' '));
        u.note(16,108,368,25,"supply");
        u.icon(26,112,"frostmarket:coin","Монета удачи");
        u.text(52,117,322,"К оплате · "+supply.price+" мон.",enough?INK:RED);
        u.wrap(23,140,354,2,debit);
        u.text(23,168,354,enough?"Останется при себе · "+(b.balance()-supply.price)+" мон.":"Заработай на поставках для поселения.",enough?GREEN:RED);
        u.button(16,191,110,23,"Назад",()->pantry(p,npc,page,"",false));
        u.primary(133,191,251,23,"Купить за "+supply.price+" мон.",!enough?null:()->{
            String reason=purchase(p,npc,List.of(supply),supply.price,debit,false);
            pantry(p,npc,page,reason==null?"Куплено: "+supply.name()+"  ·  −"+supply.price+" мон.":reason,reason!=null);
        });
        u.hint("Покупка попадёт в инвентарь. Вещи в сундуках и рюкзаках не трогаем.");
        u.show(p);
    }

    static List<Supply> pantryStock(){return List.copyOf(goods);}

    // One financial decision for the entire counter. No parcel item, NBT
    // envelope or duplicate claim ticket. Uncommitted rows live on Page only.
    static String purchase(ServerPlayer p,Entity npc,List<Supply> order,int total,String debit,boolean parcel){
        String reason=Ledger.commit(p,(root,bag)->{
            if(!valid(p,npc,"grinch")||order.isEmpty()||order.size()>4||new HashSet<>(order).size()!=order.size()
                ||!goods.containsAll(order))return "Лавка закрыта.";
            if(p.tickCount<cooldown.getOrDefault(p,0))return "Погоди, я ещё считаю сдачу!";
            long due=0;
            for(var supply:order){
                if(supply.item.isEmpty()||supply.price<1)return "Изменился товар.";
                due+=supply.price;
            }
            if(due!=total||bag.balance()<total||!Shops.debit(bag,total).equals(debit))return CHANGED;
            if(!bag.pay(total))return CHANGED;
            for(var supply:order)if(!bag.add(supply.item))return FULL;
            spent(root,total);
            for(var supply:order)MarketEvents.record(root,UUID.randomUUID(),p.getUUID(),"purchase","grinch.pantry",
                Cash.id(supply.item),supply.item.getCount(),"sink",supply.price,0);
            return null;
        });
        if(reason==null){cooldown.put(p,p.tickCount+8);MarketAsides.purchased(p,npc.blockPosition());}
        MarketEvents.cue(p,"grinch",reason!=null?"denied":parcel?"packed":"completed");
        return reason;
    }

    private record Material(Item item,String name,int amount){}
    private static List<Material> cost(ShopCatalog.Tailor fee,boolean upgrade){
        return List.of(new Material(Items.LEATHER,"Кожа",fee.leather()),
                       new Material(Items.STRING,"Нить",fee.thread()),
                       new Material(upgrade?Items.IRON_INGOT:Items.CHEST,upgrade?"Железо":"Сундук",fee.extra()));
    }

    public static void tailor(ServerPlayer p,Entity npc,boolean upgrade){
        if(npc instanceof SableTailor tailor)
            Page.open(p,()->valid(p,tailor,"sable"),false,()->{Page.locate(p,"sable");workshop(p,tailor,upgrade,"");});
    }

    /** The iron sewing machine offers the same service without leaving
     * the counter. Keep the physical guard from the initiating block. */
    static void machine(ServerPlayer p,Entity npc){
        if(!(npc instanceof SableTailor tailor)||!valid(p,npc,"sable"))return;
        if(hasPack(p))fitting(p,tailor,0,"");
        else workshop(p,tailor,TailorBridge.hasBackpack(p),"");
    }

    // A fitting borrows the appearance only. Keep the actual backpack on its
    // owner until the irreversible, revalidated operation. Worn storage is never
    // searched for money or loose materials.
    private record Garment(int slot,ItemStack seen){
        static Garment capture(ServerPlayer p,Bag bag){
            int slot=p.getInventory().selected;
            var worn=Outfit.worn(p);
            if(!worn.isEmpty())return new Garment(-1,worn.copy());
            return new Garment(slot,bag.get(slot).copy());
        }
        boolean worn(){return slot==-1;}
        boolean actual(){return Cash.backpack(seen);}
        boolean matches(ServerPlayer p,Bag bag){
            return worn()?Outfit.nativeWearer(p)&&ItemStack.matches(seen,Outfit.worn(p)):
                p.getInventory().selected==slot&&ItemStack.matches(seen,bag.get(slot));
        }
        void finish(Bag b,ItemStack after){
            if(worn())b.tailor(seen,after);
            else b.set(slot,after);
        }
        String available(ServerPlayer p){
            if(!actual()||seen.getCount()!=1)return "Надень обычный рюкзак или возьми его в руку.";
            if(!Cash.singlePack(p))return "Оставь при себе только один походный рюкзак.";
            if(worn()&&!Outfit.nativeWearer(p))return "Для этой застёжки возьми рюкзак в руку.";
            if(MarketEvents.personal(p,BAG))return "Хозяин запретил переделку этой модели.";
            return null;
        }
    }
    static boolean hasPack(ServerPlayer p){
        return Cash.backpack(p.getMainHandItem())||!Outfit.worn(p).isEmpty();
    }

    private static String qualification(ServerPlayer p,boolean upgrade,Garment garment){
        if(!BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(BAG)))return "Мастерская рюкзаков сейчас недоступна.";
        if(!MarketEvents.service(p,upgrade?"sable.expand":"sable.sew"))return "Эта работа пока недоступна.";
        if(!upgrade)return hasPack(p)||TailorBridge.hasBackpack(p)?"У тебя уже есть походный рюкзак.":null;
        if(!TailorBridge.upgradeAllowed.test(p))return "Сначала пройди вылазку «По швам».";
        String why=garment.available(p);if(why!=null)return why;
        return garment.seen.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getBoolean(EXPANDED)
            ?"У этого рюкзака уже есть дополнительный ряд.":null;
    }

    private static void workshop(ServerPlayer p,SableTailor npc,boolean upgrade,String error){
        ShopCatalog.Tailor fee=Shops.fee(upgrade);
        Bag bag=Bag.of(p);
        var u=new Page("sable",upgrade?"Соболь  ·  Расширение":"Соболь  ·  Пошив",bag.funds());
        u.skin("letter");
        u.icon(19,47,BAG,upgrade?"Содержимое останется внутри.":"Походный рюкзак");
        u.wrap(43,46,337,2,upgrade?"Пришью ещё один ряд. Девять новых ячеек. Карманы и снаряжение останутся на месте.":"Сошью тебе походный рюкзак. Принеси всё для выкройки и оплати работу.");
        Garment garment=Garment.capture(p,bag);
        String problem=qualification(p,upgrade,garment);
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
        u.note(16,117,368,23,"supply");
        u.icon(26,120,"frostmarket:coin","Монета удачи");
        u.text(52,124,322,"За работу · "+fee.coins()+" мон.",bag.balance()>=fee.coins()?INK:RED);
        String debit=bag.balance()<fee.coins()?"Не хватает монет: "+(fee.coins()-bag.balance())+".":Shops.debit(bag,fee.coins());
        u.wrap(19,143,358,2,debit);
        String status=!error.isEmpty()?error:problem!=null?problem:enough?"Материалы на месте. Начинаем?":"Принеси недостающие материалы и монеты.";
        u.text(19,171,360,status,problem!=null||!error.isEmpty()||!enough?RED:GREEN);
        if(upgrade){
            u.button(16,191,91,23,"Назад",()->Shops.browse(p,npc,ShopRole.identify(npc),1,0,"",false));
            u.button(111,191,110,23,"Примерка","Цвет без изменения ячеек",()->fitting(p,npc,0,""));
        }else u.button(16,191,112,23,"Отказаться",()->Page.close(p));
        u.primary(upgrade?225:135,191,upgrade?159:249,23,upgrade?"Добавить девять ячеек":"Сшить рюкзак",problem!=null||!enough?null:
            ()->stitch(p,npc,upgrade,fee,garment,debit));
        u.hint("Материалы бери обычные, без меток. Кошельки годятся для оплаты.");
        u.show(p);
    }

    private record Cloth(String name,int color) {}
    private static final List<Cloth> THREADS=List.of(new Cloth("Морошка",0xd07930),
        new Cloth("Лёд",0x559ac2),new Cloth("Хвоя",0x396551));
    private static String fittingProblem(ServerPlayer p,Garment garment,Cloth target){
        if(!MarketEvents.service(p,"sable.fitting"))return "Пока нет ткани на подгонку.";
        var why=garment.available(p);if(why!=null)return why;
        var old=garment.seen.get(DataComponents.DYED_COLOR);
        if(old!=null&&(old.rgb()&0xffffff)==target.color)return "Этот цвет уже на тебе.";
        return null;
    }
    private static void fitting(ServerPlayer p,SableTailor npc,int index,String note){
        if(!valid(p,npc,"sable")){Page.close(p);return;}
        var bag=Bag.of(p);var garment=Garment.capture(p,bag);
        var seen=garment.seen;int cost=Shops.catalog.fitting();var target=THREADS.get(index);
        String problem=fittingProblem(p,garment,target);
        if(problem==null&&bag.balance()<cost)problem="Сейчас не хватает монет.";
        String debit=Shops.debit(bag,cost);
        var u=new Page("sable","Примерочная Соболя",note.isBlank()?problem==null?"":problem:note);u.skin("fitter");
        var pattern=u.form();pattern.addProperty("mode","dye");
        pattern.addProperty("option",index);pattern.addProperty("price",cost);pattern.addProperty("cash",bag.balance());
        var dye=seen.get(DataComponents.DYED_COLOR);
        pattern.addProperty("old",dye==null?-1:dye.rgb()&0xffffff);
        pattern.addProperty("actual",garment.actual());pattern.addProperty("worn",garment.worn());
        pattern.addProperty("sewn",seen.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getBoolean(EXPANDED));
        int slots=seen.getOrDefault(ModDataComponents.STORAGE_SLOTS.get(),0);
        var inside=seen.get(ModDataComponents.BACKPACK_CONTAINER.get());
        int filled=0;
        if(inside!=null)for(var item:inside.getItems())if(!item.isEmpty())filled++;
        pattern.addProperty("slots",slots);pattern.addProperty("filled",filled);
        var swatches=new com.google.gson.JsonArray();
        for(int i=0;i<THREADS.size();i++){
            int k=i;var cloth=THREADS.get(i);swatches.add(cloth.color);
            u.button(270,53+i*28,108,25,cloth.name,"Примерить бесплатно",()->fitting(p,npc,k,""));
        }
        pattern.add("swatches",swatches);
        u.button(20,201,87,24,"Уйти","Рюкзак останется у тебя",()->{
            MarketEvents.cue(p,"sable","decline");Page.close(p);
        });
        u.button(111,201,87,24,"+9 ячеек","Узнать цену расширения",()->workshop(p,npc,true,""));
        u.primary(202,201,178,24,"Окрасить · "+target.name+" · "+cost+" мон.",problem==null?()->{
            String reason=Ledger.commit(p,(root,next)->{
                if(!valid(p,npc,"sable")||!garment.matches(p,next)||Shops.catalog.fitting()!=cost)
                    return "Рюкзак или цена изменились.";
                String why=fittingProblem(p,garment,target);if(why!=null)return why;
                if(!debit.equals(Shops.debit(next,cost))||!next.pay(cost))return CHANGED;
                var after=seen.copy();
                after.set(DataComponents.DYED_COLOR,new net.minecraft.world.item.component.DyedItemColor(target.color,true));
                garment.finish(next,after);
                spent(root,cost);
                MarketEvents.record(root,UUID.randomUUID(),p.getUUID(),"fitting","sable",BAG,1,"sink",cost,0);
                return null;
            });
            if(reason==null){if(Settlement.active("sable"))npc.stitch(p);MarketEvents.cue(p,"sable","completed");}
            else MarketEvents.cue(p,"sable","denied");
            fitting(p,npc,index,reason==null?"Готово · "+target.name+". Все карманы на месте.":reason);
        }:null);
        u.show(p);
    }

    private static void stitch(ServerPlayer p,SableTailor npc,boolean upgrade,ShopCatalog.Tailor fee,
                               Garment garment,String debit){
        String reason=Ledger.commit(p,(root,bag)->{
            if(!valid(p,npc,"sable")||!fee.equals(Shops.fee(upgrade)))return "Подойди к портному ещё раз.";
            if(upgrade&&!garment.matches(p,bag))
                return "Рюкзак изменился. Проверь заказ.";
            String problem=qualification(p,upgrade,garment);
            if(problem!=null)return problem;
            ItemStack result=upgrade?garment.seen.copy():new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(BAG)));
            if(!upgrade||!result.has(ModDataComponents.STORAGE_SLOTS.get()))BackpackWrapper.initializeSize(result);
            if(upgrade){
                var size=ModDataComponents.STORAGE_SLOTS.get();
                int normal=result.getOrDefault(size,0);
                if(normal<=0||normal>63)return "У этого рюкзака необычный размер.";
                result.set(size,normal+9);
                CustomData.update(DataComponents.CUSTOM_DATA,result,t->t.putBoolean(EXPANDED,true));
            }
            if(bag.balance()<fee.coins()||!debit.equals(Shops.debit(bag,fee.coins()))||!bag.pay(fee.coins()))return CHANGED;
            for(var mat:cost(fee,upgrade))if(!bag.take(new ItemStack(mat.item),mat.amount))return "Не хватает материалов.";
            if(upgrade)garment.finish(bag,result);
            else if(!bag.add(result))return FULL;
            spent(root,fee.coins());
            MarketEvents.record(root,UUID.randomUUID(),p.getUUID(),upgrade?"alteration":"tailoring","sable",BAG,1,"sink",fee.coins(),0);
            return null;
        });
        if(reason!=null){MarketEvents.cue(p,"sable","denied");workshop(p,npc,upgrade,reason);return;}
        Page.close(p);
        npc.present(p,upgrade);
        MarketEvents.cue(p,"sable","completed");
        Page.message(p,upgrade?"Соболь добавил девять ячеек. Содержимое осталось внутри.":"Соболь сшил походный рюкзак.");
    }
}
