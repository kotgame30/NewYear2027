package fw.market;

import groundwork.QuestBridge;
import groundwork.TailorBridge;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.*;

/** One counter at the existing NPC. Discovery and quests belong to the atlas. */
final class Resident {
    private static Method discover,talk;
    private static boolean tried;
    private static final Map<ServerPlayer,Map<String,Long>> seen=new WeakHashMap<>();
    private static final List<String> FACES=List.of("grinch","yeti","crow","walrus","beaver","sable");
    static final int INK=0x48392c, GREEN=0x155345, RED=0x923728;

    static boolean quick(Entity e,ItemStack held){
        ShopRole role=ShopRole.identify(e);
        // Only the counter can perform the original exchange. Clicking the
        // seated keeper opens the market even with his currency in hand.
        return role!=null&&role.face.equals("crow")&&e.getUUID().equals(SitePlan.COUNTER)&&
            QuestBridge.acceptsCrowPayment(held)&&
            ItemStack.isSameItemSameComponents(held,new ItemStack(held.getItem()));
    }
    private static boolean atlas(){
        if(!tried){
            tried=true;
            try{
                var a=Class.forName("northatlas.AtlasMod").getDeclaredMethod("discover",ServerPlayer.class,Entity.class,boolean.class);
                var b=Class.forName("northatlas.QuestSystem").getDeclaredMethod("talk",ServerPlayer.class,Entity.class,InteractionHand.class);
                a.setAccessible(true);b.setAccessible(true);
                discover=a;talk=b;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError absent){
                System.err.println("[FrostMarket] Original atlas conversation unavailable.");
            }
        }
        return talk!=null;
    }
    static void enter(ServerPlayer p,Entity npc,ShopRole role){
        if(!role.resident())return;
        if(atlas())try{discover.invoke(null,p,npc,true);}catch(ReflectiveOperationException e){talk=null;}
        if(role.face.equals("sable"))TailorBridge.converse(p,npc);
        Long previous=seen.computeIfAbsent(p,k->new HashMap<>()).put(role.face,Ledger.now());
        if(previous!=null&&Ledger.now()-previous<200)return;
        String id=p.getStringUUID()+"/"+role.face;
        var book=Ledger.data().getCompound("meetings");
        boolean first=!book.contains(id);
        // Only selects a greeting. Piggyback on the next save, never stall all visitors
        // on a forced disk write. A crash may replay a greeting, never a transaction.
        if(first&&Ledger.idle()){
            book.putBoolean(id,true);
            Ledger.data().put("meetings",book);
        }
        MarketEvents.cue(p,role.face,first?"first_meeting":"return_visit");
    }
    static boolean session(ServerPlayer p,Entity npc,ShopRole role){
        if(!atlas()||!Market.near(p,npc)||ShopRole.identify(npc)!=role)return false;
        try{
            return role.face.equals("grinch")?QuestBridge.merchantConversation.test(p,npc):
                (boolean)talk.invoke(null,p,npc,InteractionHand.MAIN_HAND);
        }catch(ReflectiveOperationException e){return false;}
    }
    private static void conversation(ServerPlayer p,Entity npc,ShopRole role){
        if(!Market.near(p,npc)||ShopRole.identify(npc)!=role)return;
        Page.close(p);
        if(session(p,npc,role))return;
        // Preserve the old reach and skill gates even if another module has changed them.
        Page.open(p,()->Market.near(p,npc)&&ShopRole.identify(npc)==role,false,
            ()->Shops.browse(p,npc,role,0,0,"Разговор пока недоступен. Попробуй с пустой рукой.",true));
    }
    static void tabs(Page u,ServerPlayer p,Entity npc,ShopRole role,int tab){
        if(!role.resident())return;
        if(role.face.equals("beaver"))
            u.button(222,43,70,19,"Обход","Проверить для Бобра три подхода к завалам",()->JobCounter.survey(p,npc,tab));
        else u.button(222,43,70,19,"Дела","Узнать, где нужна помощь",
            atlas()?()->conversation(p,npc,role):null);
        String label=switch(role.face){
            case "grinch"->"Припасы";
            case "beaver"->"Подъёмник";
            case "sable"->"Пошив";
            case "walrus"->"У причала";
            case "crow"->"Находки";
            default->"Баня";
        };
        u.button(296,43,88,19,label,()->service(p,npc,role,tab));
    }
    static void service(ServerPlayer p,Entity npc,ShopRole role,int tab){
        if(!Market.near(p,npc)||ShopRole.identify(npc)!=role)return;
        MarketEvents.cue(p,role.face,"service");
        if(role.face.equals("grinch")){Legacy.grinch(p,npc);return;}
        Runnable back=()->Shops.browse(p,npc,role,tab,0,"",false);
        if(role.face.equals("sable")){
            if(groundwork.TailorBridge.hasBackpack(p))Legacy.tailor(p,npc,true);
            else Legacy.tailor(p,npc,false);
            return;
        }
        if(role.face.equals("beaver")){Winch.open(p,npc,tab);return;}
        String id=role.face;
        if(id.equals("crow")){
            ArchiveLens.offer(p,npc,role,back,()->{
                Page.close(p);QuestBridge.service(p,FACES.indexOf(id),npc);
            });
            return;
        }
        if(id.equals("yeti")){
            Flue.offer(p,npc,role,back,()->{
                Page.close(p);QuestBridge.service(p,FACES.indexOf(id),npc);
            });
            return;
        }
        Galley.offer(p,npc,role,back,()->{
            Page.close(p);QuestBridge.service(p,FACES.indexOf(id),npc);
        });
    }
    static void repairs(ServerPlayer p,Entity npc,ShopRole role,int tab){
        workshop(p,npc,role,()->Winch.open(p,npc,tab));
    }
    private static void workshop(ServerPlayer p,Entity npc,ShopRole role,Runnable back){
        var bag=Bag.of(p);int slot=p.getInventory().selected;var held=bag.get(slot);
        var u=new Page("beaver","Бобёр  ·  Мастерская",bag.funds());u.skin("letter");
        String stage=DriveBench.title(p);
        u.bigIcon(23,50,24,"create:cogwheel",stage);
        u.text(56,53,192,stage,GREEN);
        u.text(56,66,192,"Личная проверка · без оплаты");
        u.primary(250,51,127,23,"К приводу",()->DriveBench.open(p,npc,()->workshop(p,npc,role,back)));
        u.panel(16,88,368,49);
        boolean tool=MarketEvents.service(p,"beaver.repair")&&repairable(held)&&!MarketEvents.personal(p,Cash.id(held));
        int cost=tool&&held.is(Items.DIAMOND_PICKAXE)?3:1;
        u.bigIcon(24,100,23,tool?Cash.id(held):"minecraft:anvil","Прочность восстанавливается на половину максимума.");
        u.text(56,97,186,tool?"Прочность  "+(held.getMaxDamage()-held.getDamageValue())+" → "+
            (held.getMaxDamage()-damage(held)):"Ремонт инструмента",INK);
        u.text(56,113,188,tool?"Вещь из основной руки":"Возьми изношенную кирку");
        u.button(250,100,127,23,MarketEvents.service(p,"beaver.repair")?"Починить · "+cost:"Ремонт закрыт",tool&&bag.balance()>=cost?()->repair(p,npc,role,held,slot,cost,back):null);
        u.bigIcon(24,150,22,"minecraft:minecart","Лебёдка у кресла Бобра.");
        u.text(56,157,184,"Руда этой смены",INK);
        u.button(250,149,127,23,"К подъёмнику",back);
        u.button(16,191,158,22,"В лавку",()->Shops.browse(p,npc,role,0,0,"",false));
        u.button(180,191,204,22,"Обмен материалами",()->Shops.browse(p,npc,role,2,0,"",false));
        u.hint("Сначала возьми инструмент в руку.");u.show(p);
    }
    private static boolean repairable(ItemStack s){
        return s.getCount()==1&&s.isDamaged()&&(s.is(Items.IRON_AXE)||s.is(Items.IRON_PICKAXE)||s.is(Items.IRON_SHOVEL)||
            s.is(Items.DIAMOND_PICKAXE))&&Cash.blocked(s)==null;
    }
    private static int damage(ItemStack s){return Math.max(0,s.getDamageValue()-(s.getMaxDamage()+1)/2);}
    private static void repair(ServerPlayer p,Entity npc,ShopRole role,ItemStack seen,int slot,int cost,Runnable back){
        var u=new Page(role.face,"Ремонт",Bag.of(p).funds());u.skin("letter");
        u.bigIcon(33,66,30,Cash.id(seen),Cash.describe(seen));
        u.wrap(79,66,288,3,Cash.describe(seen));
        u.wrap(25,111,347,3,"Прочность после ремонта · "+(seen.getMaxDamage()-damage(seen))+" из "+seen.getMaxDamage()+
            ". Зачарования и название сохранятся.");
        String debit=Shops.debit(Bag.of(p),cost);
        u.text(25,157,345,debit,INK);
        u.button(16,191,125,22,"Назад",()->workshop(p,npc,role,back));
        u.primary(147,191,237,22,"Починить за "+cost+" мон.",()->{
            String reason=Ledger.commit(p,(root,bag)->{
                if(!Market.near(p,npc)||ShopRole.identify(npc)!=role||p.getInventory().selected!=slot||
                    !ItemStack.matches(seen,bag.get(slot))||!repairable(bag.get(slot))||MarketEvents.personal(p,Cash.id(seen)))return "Вещь изменилась.";
                if(!MarketEvents.service(p,"beaver.repair"))return "Сейчас ремонт недоступен.";
                if(!debit.equals(Shops.debit(bag,cost))||!bag.pay(cost))return "Оплата изменилась. Проверь ещё раз.";
                bag.get(slot).setDamageValue(damage(seen));
                var shops=root.getCompound("shops");shops.putLong("spent",shops.getLong("spent")+cost);root.put("shops",shops);
                MarketEvents.record(root,UUID.randomUUID(),p.getUUID(),"repair","beaver",Cash.id(seen),1,"sink",cost,0);
                return null;
            });
            Shops.browse(p,npc,role,1,0,reason==null?"Готово. Инструмент в руке.":reason,reason!=null);
        });
        u.show(p);
    }
}
