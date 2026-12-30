package fw.market;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** One dispatch per person and market shift. The waybill travels with the
 * parcel. It is not a coin, a remotely accessible container, or a reservation
 * of the other shop's stock. Deliver OR recover the goods, once per seal. */
final class Haul {
    private static final String STOCK="freight.tsv",KEY="haul",STAMP="fw_bale",USED="departed",LOADS="loads";
    private static final String CHANGED="Эту пломбу уже сняли.",LATER="Цех закрыт. Груз останется у тебя.";
    private static final List<String> FACES=List.of("grinch","sable","beaver","crow","yeti","walrus");
    private static final Map<String,DeferredHolder<Item,Bale>> types=new HashMap<>();
    private static final Map<String,Lane> lanes=new LinkedHashMap<>();
    private Haul(){}
    static void register(DeferredRegister<Item> items){
        for(String id:FACES)types.put(id,items.register("bale_"+id,()->new Bale(id)));
    }
    private static String thanks(String face){
        return switch(face){
            case "walrus"->"Уголь сухой. Уже лучше, чем моя борода.";
            case "yeti"->"На всех хватит. Хотя… кто-то только что попросил пятую порцию.";
            case "crow"->"У бумаги одна беда. На неё сразу просятся слухи.";
            case "grinch"->"Вот теперь все письма снова будут с печатью.";
            case "sable"->"На пряжки хватит. Сосчитать бы ещё все лапы.";
            default->"Свяжу канат для клети. Старый уже дважды уходил на пенсию.";
        };
    }
    private static String name(String face){
        for(var role:ShopRole.values())if(role.face.equals(face))return role.name;
        return "";
    }
    private static final class Bale extends Item {
        final String origin;
        Bale(String id){super(new Properties().stacksTo(1));origin=id;}
        @Override public void appendHoverText(ItemStack s,TooltipContext c,List<Component> info,TooltipFlag f){
            var dest=tag(s).getString("fw_stop");
            if(FACES.contains(dest))info.add(Component.literal(name(origin)+"  →  "+name(dest)).withColor(0xffda8d));
            info.add(Component.translatable("tooltip.frostmarket.bale").withColor(0xc9dcca));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level w,Player player,InteractionHand hand){
            var stack=player.getItemInHand(hand);
            if(player instanceof ServerPlayer p&&Market.ready(p)&&!Page.busy(p)){
                var seen=stack.copy();
                Page.open(p,()->ItemStack.matches(seen,p.getItemInHand(hand)),false,
                    ()->held(p,hand,seen,false));
            }
            return InteractionResultHolder.sidedSuccess(stack,w.isClientSide);
        }
    }
    private record Lane(String from,String to,String good,int qty,int pay){
        ItemStack unit(){
            ResourceLocation id=ResourceLocation.tryParse(good);
            return id==null?ItemStack.EMPTY:BuiltInRegistries.ITEM.getOptional(id)
                .filter(i->i!=Items.AIR).map(ItemStack::new).orElse(ItemStack.EMPTY);
        }
        boolean plain(){
            if(!FACES.contains(from)||!FACES.contains(to)||from.equals(to)||qty<=0||pay<1||pay>4)return false;
            var raw=unit();
            return !raw.isEmpty()&&qty<=raw.getMaxStackSize()&&raw.getMaxStackSize()>1&&
                !good.startsWith("frostmarket:")&&Cash.blocked(raw)==null;
        }
        boolean serving(){
            var a=SiteBook.here(from);var b=SiteBook.here(to);
            return a!=null&&b!=null&&SiteBook.visible(from)&&SiteBook.visible(to)&&!a.anchor().closerThan(b.anchor(),192);
        }
        CompoundTag save(){
            var t=new CompoundTag();
            t.putString("from",from);t.putString("to",to);t.putString("good",good);t.putInt("qty",qty);t.putInt("pay",pay);
            return t;
        }
        ItemStack issue(UUID id){
            var load=new ItemStack(types.get(from).get());
            CustomData.update(DataComponents.CUSTOM_DATA,load,t->{t.putUUID(STAMP,id);t.putString("fw_stop",to);});
            return load;
        }
    }

    static void config(Path folder){
        lanes.clear();
        try{
            var dest=folder.resolve(STOCK);
            if(!Files.exists(dest)){
                try(var in=Haul.class.getResourceAsStream("/catalog/"+STOCK)){
                    if(in==null)throw new IOException("Missing default freight catalogue");
                    Files.copy(in,dest);
                }
            }
            if(Files.size(dest)>65536)throw new IOException("Freight catalogue too large");
            int line=0;
            for(var text:Files.readAllLines(dest,StandardCharsets.UTF_8)){
                line++;text=text.replace("\uFEFF","").strip();
                if(text.isEmpty()||text.startsWith("#"))continue;
                try{
                    var x=text.split("\\s+");
                    if(x.length!=5)throw new IllegalArgumentException();
                    var lane=new Lane(x[0],x[1],x[2],Integer.parseInt(x[3]),Integer.parseInt(x[4]));
                    if(!lane.plain()||lanes.putIfAbsent(lane.from,lane)!=null)throw new IllegalArgumentException();
                }catch(IllegalArgumentException ex){
                    System.err.println("[FrostMarket] Ignoring freight.tsv row "+line+" (check material, quantity, fee and origin)");
                }
            }
        }catch(IOException|RuntimeException ex){
            lanes.clear();System.err.println("[FrostMarket] Freight desk unavailable. Check freight.tsv");
        }
    }
    private static CompoundTag tag(ItemStack stack){
        return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
    }
    private record Shipment(int slot,UUID id,Lane lane,ItemStack seen){}
    private static Shipment check(CompoundTag root,int slot,ItemStack seen){
        if(root==null||!(seen.getItem() instanceof Bale bale)||seen.getCount()!=1)return null;
        var custom=tag(seen);if(!custom.hasUUID(STAMP))return null;
        var id=custom.getUUID(STAMP);
        var row=root.getCompound(KEY).getCompound(LOADS).getCompound(id.toString());
        if(!bale.origin.equals(row.getString("from")))return null;
        var lane=new Lane(bale.origin,row.getString("to"),row.getString("good"),row.getInt("qty"),row.getInt("pay"));
        if(!FACES.contains(lane.to)||lane.pay<1||lane.pay>4||!ItemStack.matches(seen,lane.issue(id)))return null;
        return new Shipment(slot,id,lane,seen.copy());
    }
    static boolean bale(ItemStack s){return s.getItem() instanceof Bale;}
    static boolean active(ItemStack s){return check(Ledger.data(),-1,s)!=null;}
    private static boolean sent(CompoundTag root,ServerPlayer p,long shift){
        return root.getCompound(KEY).getCompound(USED).getLong(p.getStringUUID())>shift;
    }
    private static boolean allowed(ServerPlayer p,Lane lane){
        return lane.serving()&&MarketEvents.service(p,lane.from+".haul")&&MarketEvents.service(p,lane.to+".haul")
            &&!MarketEvents.personal(p,lane.good);
    }
    private static Shipment find(ServerPlayer p,String face){
        int hand=p.getInventory().selected;
        for(int i=-1;i<=36;i++){
            int slot=i<0?hand:i;
            if(i==hand)continue;
            var load=check(Ledger.data(),slot,p.getInventory().getItem(Bag.real(slot)));
            if(load!=null&&load.lane.to.equals(face))return load;
        }
        return null;
    }
    static boolean receive(ServerPlayer p,Entity npc,ShopRole role){
        if(!role.resident()||!bale(p.getMainHandItem()))return false;
        int hand=p.getInventory().selected;var job=check(Ledger.data(),hand,p.getMainHandItem());
        if(job==null||!job.lane.to.equals(role.face))return false;
        arrive(p,npc,role,job);return true;
    }
    static boolean tab(Page u,ServerPlayer p,Entity npc,ShopRole role,int tab,long shift){
        if(tab!=0||!role.resident())return false;
        var item=find(p,role.face);
        if(item!=null){
            u.primary(214,190,166,22,"Передать тюк · +"+item.lane.pay+" мон.","Оплата тому, кто довёз груз",
                ()->arrive(p,npc,role,item));
            return true;
        }
        var lane=lanes.get(role.face);
        if(lane==null||!allowed(p,lane)||sent(Ledger.data(),p,shift))return false;
        u.button(214,190,166,22,"Рейс → "+name(lane.to)+" · "+lane.pay+" мон.",
            "Собрать груз из своих вещей. Платят на другом конце пути.",
            ()->depart(p,npc,role,lane,shift,""));
        return true;
    }

    private static Page docket(String face,String view,Lane lane,String words,String message,int have){
        var u=new Page(face,"Рейс мастерской",name(lane.from)+" → "+name(lane.to));
        u.skin("freight");
        var data=u.form();
        data.addProperty("mode",view);
        data.addProperty("from",lane.from);data.addProperty("to",lane.to);
        data.addProperty("sender",name(lane.from));data.addProperty("receiver",name(lane.to));
        data.addProperty("goods",lane.good);data.addProperty("qty",lane.qty);data.addProperty("pay",lane.pay);
        data.addProperty("held",have);data.addProperty("text",message.isBlank()?words:message);
        data.addProperty("error",!message.isBlank());
        var a=SiteBook.here(lane.from);var b=SiteBook.here(lane.to);
        if(a!=null&&b!=null&&SiteBook.visible(lane.from)&&SiteBook.visible(lane.to)){
            var delta=b.anchor().subtract(a.anchor());
            data.addProperty("pace",Math.max(1,(int)Math.round(Math.hypot(delta.getX(),delta.getZ())/100)));
            data.addProperty("notch",Math.floorMod((int)Math.round(Math.atan2(delta.getX(),-delta.getZ())*32/Math.PI),64));
        }
        return u;
    }
    private static void back(Page u,ServerPlayer p,Entity npc,ShopRole role){
        u.button(26,190,126,24,"К прилавку",()->Shops.browse(p,npc,role,0,0,"",false));
    }
    private static void depart(ServerPlayer p,Entity npc,ShopRole role,Lane lane,long shift,String error){
        if(!Shops.present(p,npc,role)){Page.close(p);return;}
        if(shift!=Shops.active()||lanes.get(role.face)!=lane||sent(Ledger.data(),p,shift)||!allowed(p,lane)){
            Shops.browse(p,npc,role,0,0,"Заказ изменился. Материалы у тебя.",true);return;
        }
        var have=Bag.of(p).count(lane.unit());
        var u=docket(role.face,"send",lane,
            "Одна отправка за смену. Монеты получит тот, кто принесёт тюк адресату.",error,have);
        back(u,p,npc,role);
        u.primary(161,190,212,24,have>=lane.qty?"Стянуть ремни":"Нужно ещё "+(lane.qty-have),
            have>=lane.qty?()->{
                UUID id=UUID.randomUUID();
                String reason=Ledger.commit(p,(root,b)->{
                    if(!Shops.present(p,npc,role)||shift!=Shops.active()||lanes.get(role.face)!=lane
                         ||sent(root,p,shift)||!allowed(p,lane))return LATER;
                    if(!b.take(lane.unit(),lane.qty))return "Не хватает обычных материалов.";
                    if(!b.add(lane.issue(id)))return "Освободи одно место для тюка.";
                    var desk=root.getCompound(KEY);var log=desk.getCompound(USED);var loads=desk.getCompound(LOADS);
                    log.putLong(p.getStringUUID(),shift+1);loads.put(id.toString(),lane.save());
                    desk.put(USED,log);desk.put(LOADS,loads);root.put(KEY,desk);
                    return null;
                });
                if(reason!=null){depart(p,npc,role,lane,shift,reason);return;}
                MarketEvents.cue(p,role.face,"completed");
                var receipt=docket(role.face,"sealed",lane,
                    Semaphore.index(lane.from)>=0&&Semaphore.index(lane.to)>=0&&Journey.crossing()!=null?
                        "Тюк у тебя. У выхода потяни за красную ручку под машинкой. Может, Фома подбросит.":
                        "Тюк в инвентаре. Передай в руки адресату или найми попутчика. Срока нет.","",0);
                back(receipt,p,npc,role);
                receipt.primary(161,190,212,24,"В путь",()->Page.close(p));receipt.show(p);
            }:null);
        u.show(p);
    }
    private static boolean same(CompoundTag root,Bag b,Shipment job){
        var seen=b.get(job.slot);
        return ItemStack.matches(seen,job.seen)&&check(root,job.slot,seen)!=null;
    }
    private static void cancel(CompoundTag root,Shipment job){
        root.getCompound(KEY).getCompound(LOADS).remove(job.id.toString());
    }
    private static void arrive(ServerPlayer p,Entity npc,ShopRole role,Shipment job){
        Lane lane=job.lane;
        if(!Shops.present(p,npc,role)||!role.face.equals(lane.to)){Page.close(p);return;}
        var good=same(Ledger.data(),Bag.of(p),job);
        var u=docket(role.face,"arrive",lane,
            "Пломба цела. Оплата за весь тюк, без доплат и залога.",good?"":CHANGED,0);
        back(u,p,npc,role);
        u.primary(161,190,212,24,"Сдать груз · +"+lane.pay+" мон.",good?()->{
            String reason=Ledger.commit(p,(root,b)->{
                if(!Shops.present(p,npc,role)||!MarketEvents.service(p,lane.to+".haul"))return LATER;
                if(!same(root,b,job))return CHANGED;
                b.set(job.slot,ItemStack.EMPTY);b.reuseOffhand();
                if(!b.credit(lane.pay))return "Нужно место для оплаты.";
                cancel(root,job);
                MarketEvents.record(root,job.id,p.getUUID(),"haul",role.face+".haul",lane.good,lane.qty,"delivered",lane.pay,0);
                return null;
            });
            if(reason!=null){Shops.browse(p,npc,role,0,0,reason,true);return;}
            MarketEvents.cue(p,role.face,"completed");
            var receipt=docket(role.face,"paid",lane,
                thanks(role.face),"",0);
            back(receipt,p,npc,role);
            receipt.primary(161,190,212,24,"Готово",()->Page.close(p));
            receipt.show(p);
        }:null);
        u.show(p);
    }
    private static void held(ServerPlayer p,InteractionHand hand,ItemStack seen,boolean undo){
        var job=check(Ledger.data(),hand==InteractionHand.OFF_HAND?36:p.getInventory().selected,seen);
        if(job==null){Page.close(p);Page.message(p,CHANGED);return;}
        var lane=job.lane;
        var u=docket("","held",lane,undo?
            "Пломба исчезнет. Получишь исходные материалы. Новую отправку эта распаковка не даст.":
            "Курс от места отправки. Распустишь ремни — получишь сырьё вместо платы.","",0);
        u.button(26,190,126,24,undo?"Оставить тюк":"Свернуть",()->Page.close(p));
        u.primary(161,190,212,24,undo?"Вернуть материалы":"Распустить ремни",lane.plain()?()->{
            if(!undo){held(p,hand,seen,true);return;}
            String reason=Ledger.commit(p,(root,b)->{
                if(!same(root,b,job)||!lane.plain())return CHANGED;
                b.set(job.slot,lane.unit().copyWithCount(lane.qty));
                cancel(root,job);
                return null;
            });
            Page.close(p);
            if(reason!=null)Page.message(p,reason);
            else Page.receipt(p,"Тюк распакован","Пломба снята","Материалы × "+lane.qty);
        }:null);
        u.show(p);
    }
}
