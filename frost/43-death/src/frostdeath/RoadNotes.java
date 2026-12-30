package frostdeath;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Anonymous remarks at a fixed public desk. No tracking channel, player name, coordinates, distance,
 * height, cargo inventory, or pointer to a private marker crosses the wire. Paid remarks live with the
 * physical debit in the customer's own journalled inventory image, never on a courier's mutable lot. */
final class RoadNotes {
    static final String KEY="frost_death_road_notes_v1";
    private final Shipping road;
    private final Map<UUID,Window> windows=new HashMap<>();
    private record Entry(UUID lot,int revision,int asked,boolean buy){}
    private record Window(UUID nonce,long expiry,long placement,List<Entry> entries){}
    RoadNotes(Shipping road){this.road=road;}
    void forget(UUID id){windows.remove(id);}
    static void copy(ServerPlayer from,ServerPlayer to){
        var before=from.getPersistentData();
        if(before.contains(KEY))to.getPersistentData().put(KEY,before.getCompound(KEY).copy());
    }
    static String stamp(Lot l){
        long bits=l.id.getLeastSignificantBits()^l.id.getMostSignificantBits();
        return String.format(Locale.ROOT,"Пломба %04d",Math.floorMod(bits,10000));
    }
    private boolean eligible(ServerPlayer p,Lot l){
        return l!=null&&(Dispatch.hauled(l)||Dispatch.ground(l))&&!Dispatch.sameCourier(l,p.getUUID())&&
            !Dispatch.pending(l)&&!l.policy.contains("training_courier")&&
            Dispatch.until(l)>road.clock.now()&&road.rules.tipCount()>0;
    }
    boolean offered(ServerPlayer p){
        return road.store.active()&&road.store.all().stream().anyMatch(l->eligible(p,l));
    }
    private BlockPos visiblePlace(Lot l){
        if(Dispatch.ground(l))return l.place;
        if(l.policy.contains("left"))return null;
        var player=road.game.server.getPlayerList().getPlayer(Dispatch.uid(l,"holder"));
        if(player==null||!Campaign.present(player))return null;
        return player.blockPosition();
    }
    private static final java.lang.reflect.Method COVER=coverMethod();
    private static java.lang.reflect.Method coverMethod(){
        try{
            return Class.forName("frostbases.RaidPolicy",false,RoadNotes.class.getClassLoader())
                .getMethod("sheltered",Level.class,BlockPos.class);
        }catch(ReflectiveOperationException|LinkageError absent){return null;}
    }
    private boolean privateArea(BlockPos pos){
        var level=road.game.server.overworld();
        if(pos==null||!level.hasChunkAt(pos))return true;
        if(COVER==null)return net.neoforged.fml.ModList.get().isLoaded("frostbases");
        try{return (boolean)COVER.invoke(null,level,pos);}
        catch(ReflectiveOperationException|LinkageError failure){return true;}
    }
    String remark(Lot l){
        var at=visiblePlace(l);
        if(privateArea(at))return "";
        var desk=road.site.desk();
        long dx=(long)at.getX()-desk.getX(),dz=(long)at.getZ()-desk.getZ();
        // Always relative to the garage. Moving the observer cannot narrow down the sector.
        if(Math.max(Math.abs(dx),Math.abs(dz))<=32)return Dispatch.ground(l)?
            "Мешок заметили у гаража. Похоже, его оставили без присмотра.":
            "Курьера видели у гаража. Успей перехватить до стойки.";
        String side=Math.abs(dx)>Math.abs(dz)?dx<0?"западу":"востоку":dz<0?"северу":"югу";
        return (Dispatch.ground(l)?"Слышал, мешок оставили к ":"Курьера видели к ")+side+" от гаража.";
    }
    static int cash(ServerPlayer p){
        int n=0;var sample=Assay.coinShape();
        for(int i=0;i<36;i++){
            var stack=p.getInventory().getItem(i);
            if(ItemStack.isSameItemSameComponents(sample,stack))n+=stack.getCount();
        }
        return n;
    }
    private CompoundTag receipts(ServerPlayer p){
        return p.getPersistentData().getCompound(KEY);
    }
    void open(ServerPlayer p,String note,UUID top){
        var game=road.game;
        if(!road.here(p)||!Campaign.present(p)){game.close(p,"Подойди к стойке.");return;}
        var rows=new ArrayList<Wire.Line>();
        var offers=new ArrayList<Entry>();
        var receipt=receipts(p);
        var r=road.rules;long now=road.clock.now();
        var all=road.store.all().stream().filter(l->eligible(p,l))
            .sorted(Comparator.comparingInt((Lot l)->l.id.equals(top)?0:l.owner.equals(p.getUUID())?1:2)
                .thenComparingLong(Dispatch::until)).limit(Wire.MAX).toList();
        for(var l:all){
            var old=receipt.getCompound(l.id.toString());
            int count=old.getInt("asked");
            long left=Math.max(0,old.getLong("next")-now);
            boolean printed=old.contains("report");
            boolean buy=left==0&&count<r.tipCount();
            String hint=buy?(printed?"Обновить · ":"Спросить · ")+Wire.coins(r.tipCoins()):
                left>0?"Сводка · "+Wire.time(left):"Последняя сводка";
            String details=printed?old.getString("report")+" Запись сделана "+age(now-old.getLong("at"))+".":
                "Узнаешь, с какой стороны от гаража видели груз и несут ли его. Если следа нет, деньги останутся у тебя.";
            int k=rows.size();
            rows.add(new Wire.Line(k,printed?"minecraft:paper":"minecraft:compass",stamp(l)+(l.owner.equals(p.getUUID())?" · моя":""),hint,
                details,1,0,1,0).layout(-1,buy?0:Wire.CLOSED_ROW,"", "Осталось запросов · "+(r.tipCount()-count),k).withValue(buy?r.tipCoins():0));
            offers.add(new Entry(l.id,l.revision,count,buy));
        }
        var page=game.issue(p,Wire.REPORTS,null,List.of());
        windows.put(p.getUUID(),new Window(page.nonce(),now+20*35,road.placement,List.copyOf(offers)));
        String msg=rows.isEmpty()?"Сейчас нет сведений о чужих грузах.":
            "Наличные · "+cash(p)+"   Обновление раз в "+Wire.duration(r.tipTicks()/20)+". Чтение бесплатно.";
        Wire.send(p,new Wire.Page(page.nonce(),Wire.REPORTS,"Дорожные слухи",note.isBlank()?msg:note,
            "Спросить",0,rows).message(note.isBlank()?Wire.Page.INFO:Wire.Page.ATTENTION));
    }
    private static String age(long ticks){
        return ticks<1200?"только что":ticks/1200+" мин назад";
    }
    void handle(ServerPlayer p,Service.Session menu,Wire.Intent request){
        Window seen=windows.remove(p.getUUID());
        if(!road.here(p)||seen==null||seen.placement()!=road.placement||!seen.nonce().equals(menu.nonce())){
            road.game.close(p,"Спроси у стойки ещё раз.");return;
        }
        if(request.verb()==Wire.BACK){road.menus.counter(p,"Другие партии");return;}
        if(request.verb()==Wire.REOPEN){open(p,"",null);return;}
        if(request.verb()!=Wire.ACCEPT||request.row()<0||request.row()>=seen.entries().size()||
            request.amount()!=1||!request.basket().isEmpty()){road.game.close(p,"");return;}
        var asked=seen.entries().get(request.row());
        Lot l=road.store.get(asked.lot());
        long now=road.clock.now();
        if(!asked.buy()||seen.expiry()<=now||!eligible(p,l)||l.revision!=asked.revision()){
            open(p,"Проверь сводку. Деньги остались у тебя.",asked.lot());return;
        }
        String refusal=buy(p,l,asked.asked());
        open(p,refusal,l.id);
    }
    String buy(ServerPlayer p,Lot l,int quoted){
        var r=road.rules;
        if(!eligible(p,l)||!road.here(p)||!Campaign.present(p)||!road.store.ready()||
            p.containerMenu!=p.inventoryMenu||!p.containerMenu.getCarried().isEmpty())return "Подойди к стойке.";
        var journal=receipts(p).copy();
        var key=l.id.toString();var slip=journal.getCompound(key);
        long now=road.clock.now();
        int n=slip.getInt("asked");
        if(n!=quoted||n>=r.tipCount()||slip.getLong("next")>now)return "Старая сводка под рукой.";
        if(!Satchel.liveCash(road,p.getUUID()))return "Касса не отвечает. Монеты на месте.";
        var report=remark(l);
        if(report.isBlank())return "След потерялся. За пустой ответ денег не беру.";
        var image=new Packing(p);
        for(int i=0;i<r.tipCoins();i++)if(!image.consume(Assay.coinShape()))
            return "Для сводки нужны наличные. Переложи монеты из кошелька.";
        for(String id:List.copyOf(journal.getAllKeys())){
            UUID known;
            try{known=UUID.fromString(id);}catch(IllegalArgumentException obsolete){journal.remove(id);continue;}
            var lot=road.store.get(known);
            if(lot==null||!Dispatch.active(lot))journal.remove(id);
        }
        slip.putInt("asked",n+1);slip.putLong("next",now+r.tipTicks());slip.putLong("at",now);
        slip.putString("report",report);journal.put(key,slip);
        image.roadReceipts(journal);
        road.clock.save();
        road.store.commit(p,image);
        Contact.STAMP.only(p,.47f);
        return "";
    }
}
