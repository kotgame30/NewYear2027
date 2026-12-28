package frostfield;

import frostbases.EquipmentSeries;
import frostbases.PracticeBench;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import static frostfield.Stops.*;

/** Server thread owns the entire visit. Only the small, immutable status
 * line is read by the integrated client. The campaign never loads this mod. */
public final class Exercises {
    private Exercises(){}
    static final boolean ENABLED=Boolean.getBoolean("frostbases.field15");
    static final boolean EMERGENCY=Boolean.getBoolean("frostbases.sealCopy");

    public enum Path { LOOK, CROSS, ADVANCE, PILLARS, WALK, BEHIND, WET, PASS, BRIDGE, RUN_BRIDGE }
    record Readout(String key,int series,boolean guest,Path route,boolean armour,int guard,
                   String score,String note,boolean active){}
    private static volatile Readout display=initial();
    private static Readout initial(){return new Readout("alarm",2,true,Path.LOOK,false,0,"","",false);}
    static Readout read(){return display;}
    private static ServerPlayer visitor;
    private static Stop current;
    private static int finish=2;
    static volatile int episode;
    private static Path route=Path.LOOK;
    private static boolean reinforced,away;
    private static boolean horn=true,battery=true;
    private static int ring,late,prime;

    private static String memo="";
    private static long release;
    private static final Set<String> TRAPS=Set.of("tines","shove","cut_gate","drop_floor","paint_jet");
    private static final Set<String> DESKS=Set.of("base","secure","board");
    private static final Set<String> ALERT=Set.of("alarm","near_horn","screen");
    static boolean gun(String id){return id.startsWith("gun_");}
    static boolean scored(String id){return gun(id) && !Set.of("gun_snare","gun_sentry","gun_dummy").contains(id);}
    static boolean first(String id){return ALERT.contains(id);}
    static boolean proposed(String key){
        return key.equals("alarm") || key.equals("watching") || key.startsWith("test_") ||
            Set.of("gun_snare","gun_sentry").contains(key);
    }
    static String plan(String id){
        if(ALERT.contains(id))return "entry";
        if(id.startsWith("test_"))return id.substring(5);
        if(gun(id))return "lane";
        if(DESKS.contains(id))return "square";
        return switch(id){
            case "doorbell","hidden","gate"->"doors";
            case "joinery"->"locks";
            case "press","handle"->"press";
            case "fan","chamber","ductrun","fog"->"air";
            case "side","fill"->"flood";
            case "paper","solder"->"shop";
            case "seal","watching","motors","locks"->id;
            default->"";
        };
    }
    static EquipmentSeries skin(int style){return EquipmentSeries.values()[Math.clamp(style,1,3)-1];}
    private static void stage(ServerPlayer p,UUID home,String key,int style,boolean active,Path path){
        var name=plan(key);
        if(name.isEmpty())return;
        if(name.equals("square")){PracticeBench.finish(p,skin(style));return;}
        if(name.equals("lane")){
            var parts=new ArrayList<String>();
            String kind=key.substring(4);
            if(path==Path.PILLARS)parts.add("cover");
            if(path==Path.BRIDGE || path==Path.RUN_BRIDGE)parts.add("bridge");
            if(path==Path.PASS || path==Path.WET)parts.add("vestibule");
            if(path==Path.WET)parts.add("douse");
            parts.add(kind);
            Plots.set(p,home,skin(style),active,path==Path.CROSS || path==Path.ADVANCE || path==Path.RUN_BRIDGE,name,parts.toArray(String[]::new));
        }else{
            Plots.set(p,home,skin(style),active,false,name);
        }
    }
    static ItemStack item(String id,int count){
        var key=ResourceLocation.parse(id.indexOf(':')>=0?id:"frostbases:"+id);
        return new ItemStack(BuiltInRegistries.ITEM.get(key),count);
    }
    static ItemStack key(){
        var v=new ItemStack(Items.COMPASS);
        v.set(DataComponents.CUSTOM_NAME,Component.literal("Полигон · F6"));
        CustomData.update(DataComponents.CUSTOM_DATA,v,t->t.putBoolean("field14",true));
        return v;
    }
    private static ItemStack badge(){
        var v=item("pass",1);
        CustomData.update(DataComponents.CUSTOM_DATA,v,t->t.putBoolean("yard_badge",true));
        return v;
    }
    static ItemStack receiver(){
        var v=item("finder",1);
        CustomData.update(DataComponents.CUSTOM_DATA,v,t->{
            t.putInt("fe",1600);t.putInt("capacity",1600);t.putInt("band",1);t.putInt("watch",1);
        });
        return v;
    }
    static ItemStack bore(){
        var v=item("drill",1);
        CustomData.update(DataComponents.CUSTOM_DATA,v,t->{t.putInt("charge",6000);t.putInt("capacity",6000);});
        return v;
    }
    static ItemStack draft(ServerPlayer p){
        var note=new ItemStack(Items.WRITTEN_BOOK);
        note.set(DataComponents.WRITTEN_BOOK_CONTENT,new net.minecraft.world.item.component.WrittenBookContent(
            net.minecraft.server.network.Filterable.passThrough("Черновик"),p.getGameProfile().getName(),0,
            List.of(net.minecraft.server.network.Filterable.passThrough(
                Component.literal("Проверить пломбу. Перед закрытием мастерской уничтожить эту записку."))),true));
        return note;
    }
    private static void supply(ServerPlayer p,String id,boolean guest,boolean armour){
        var inv=p.getInventory();
        var book=inv.items.stream().filter(s->s.is(Items.WRITTEN_BOOK) &&
            s.has(DataComponents.WRITTEN_BOOK_CONTENT) && s.get(DataComponents.WRITTEN_BOOK_CONTENT).generation()>0)
            .findFirst().orElse(ItemStack.EMPTY).copy();
        // Keep withdrawn money and neighbouring ordinary nuggets distinct on
        // repeated visits. Never replenish the safe, warp time or forgive a pick.
        var cash=new ArrayList<ItemStack>();
        for(int i=0;i<inv.getContainerSize();i++){
            var stack=inv.getItem(i);
            if(!stack.is(Items.GOLD_NUGGET) && !stack.is(Items.DIAMOND))continue;
            var saved=stack.copy();
            for(var held:cash){
                if(!ItemStack.isSameItemSameComponents(held,saved))continue;
                int move=Math.min(saved.getCount(),held.getMaxStackSize()-held.getCount());
                if(move>0){held.grow(move);saved.shrink(move);}
                if(saved.isEmpty())break;
            }
            if(!saved.isEmpty())cash.add(saved);
        }
        inv.clearContent();
        // Keep split and offhand currency through role changes. The additional
        // slots also cover oversized trial inventories without discarding change.
        int slot=26;
        for(var saved:cash){
            if(slot==36)slot=13;
            if(slot==22)slot++;
            if(inv.getItem(slot).isEmpty())inv.setItem(slot++,saved);else p.drop(saved,false);
        }
        if(!book.isEmpty())inv.setItem(22,book);
        inv.setItem(0,ItemStack.EMPTY);
        inv.setItem(1,item("spanner",1));inv.setItem(2,item("tester",1));
        inv.setItem(3,item("cutters",1));inv.setItem(4,receiver());
        inv.setItem(5,new ItemStack(Items.BREAD,8));inv.setItem(6,item("repair_kit",2));
        inv.setItem(7,badge());inv.setItem(8,key());
        if(id.equals("secure") || id.equals("base")){
            inv.setItem(1,item("lock_probe",1));inv.setItem(2,bore());inv.setItem(3,item("pass",1));
            inv.setItem(5,item("pass",1));
        }else if(gun(id)){
            inv.setItem(2,new ItemStack(Items.SHIELD));
            inv.setItem(5,item("round",12));inv.setItem(6,new ItemStack(Items.FIRE_CHARGE,8));
            inv.setItem(9,new ItemStack(Items.SNOWBALL,12));inv.setItem(10,new ItemStack(Items.STRING,5));
            inv.setItem(11,item("tuner",1));inv.setItem(12,new ItemStack(Items.WATER_BUCKET));
        }else if(plan(id).equals("air")){
            inv.setItem(1,new ItemStack(Items.PAPER,16));inv.setItem(2,item("respirator",1));
            inv.setItem(5,item("air_filter",2));inv.setItem(6,item("mist_dose",5));inv.setItem(9,item("create:wrench",1));
        }else if(plan(id).equals("flood")){
            inv.setItem(1,new ItemStack(Items.BUCKET,4));inv.setItem(5,new ItemStack(Items.WATER_BUCKET));
        }else if(plan(id).equals("press")){
            inv.setItem(1,new ItemStack(Items.COPPER_INGOT,12));inv.setItem(3,item("create:wrench",1));
            inv.setItem(5,new ItemStack(Items.IRON_INGOT,6));
        }else if(plan(id).equals("shop")){
            inv.setItem(1,draft(p));inv.setItem(2,item("pack",1));
            inv.setItem(3,item("finder",1));inv.setItem(6,new ItemStack(Items.PAPER,8));
        }else if(id.equals("seal")){
            inv.setItem(2,draft(p));
            if(EMERGENCY){
                inv.setItem(1,item("cassette",1));
                inv.setItem(7,ItemStack.EMPTY);inv.setItem(8,ItemStack.EMPTY);
            }
        }else if(TRAPS.contains(plan(id)))inv.setItem(5,new ItemStack(Items.RED_DYE,8));
        if(armour && gun(id) && guest){
            p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
            p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
            p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));
            p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));
        }
        inv.selected=0;
        inv.setChanged();p.connection.send(new ClientboundSetCarriedItemPacket(0));
        p.inventoryMenu.sendAllDataToRemote();
    }
    static void backToStart(ServerPlayer p){
        if(current!=null)open(p,current,finish,PracticeBench.visitor(p),route,reinforced,true);
    }
    static void select(Stop row,int style,boolean guest,Path path,boolean armour,boolean repeat){
        if(!ENABLED || row==null || row.section()!=VISIT || !ALL.contains(row))return;
        FieldTravel.use(p->open(p,row,style,guest,path,armour,repeat));
    }
    static boolean linked(String here,String there){
        String zone=plan(here);
        return !here.equals(there) && zone.equals(plan(there))
            && Set.of("flood","air","press","shop","doors","locks").contains(zone);
    }
    static void moveAlong(Stop row,int style,boolean guest){
        if(!ENABLED || EMERGENCY || row==null || !ALL.contains(row) || row.section()!=VISIT)return;
        FieldTravel.use(p->{
            if(visitor!=p || away || current==null || !linked(current.key(),row.key())
                || finish!=style || PracticeBench.visitor(p)!=guest || PracticeBench.shelter(p)==null)return;
            // Do not reinstall devices or refill reservoirs to change the view.
            // Keep the actual gas, pressure, circuit state and inventory.
            FieldTravel.move(p,new Vec3(row.x(),row.y(),row.z()),row.yaw(),row.pitch());
            current=row;remember(p,row.key());
            memo=row.title()+"  ·  F6";late=5;publish(p);
        });
    }
    static void flip(){
        FieldTravel.use(p->{
            if(current!=null)open(p,current,finish,!PracticeBench.visitor(p),route,reinforced,true);
        });
    }
    private static boolean sameLane(String a,String b){
        return a.equals(b) || Set.of("entry","watching").contains(a) && Set.of("entry","watching").contains(b)
            || Set.of("press","motors","seal").contains(a) && Set.of("press","motors","seal").contains(b)
            || Set.of("air","flood").contains(a) && Set.of("air","flood").contains(b)
            || Set.of("locks","doors").contains(a) && Set.of("locks","doors").contains(b);
    }
    private static void fresh(ServerPlayer p){
        p.stopRiding();p.stopUsingItem();p.setSprinting(false);p.setShiftKeyDown(false);
        p.setHealth(p.getMaxHealth());p.removeAllEffects();p.clearFire();p.setTicksFrozen(0);
        p.getFoodData().setFoodLevel(20);p.getFoodData().setSaturation(8);
        p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
    }
    static void leave(ServerPlayer p){
        if(!ENABLED || current==null || away)return;
        var home=PracticeBench.shelter(p);
        if(home==null)return;
        RangeRun.stop(p);
        if(!plan(current.key()).isEmpty() && !plan(current.key()).equals("square"))
            stage(p,home,current.key(),finish,false,Path.LOOK);
        PracticeBench.role(p,false,false);
        remember(p,null);
        away=true;ring=prime=0;episode++;memo="";
        publish(p);
    }
    private static final String PLOT="field15:plot/";
    private static void remember(ServerPlayer p,String id){
        for(var tag:new ArrayList<>(p.getTags()))if(tag.startsWith(PLOT))p.removeTag(tag);
        if(id!=null && !plan(id).isEmpty() && !plan(id).equals("square"))p.addTag(PLOT+finish+"/"+id);
    }
    private static void parkPrevious(ServerPlayer p,UUID home){
        for(var tag:new ArrayList<>(p.getTags())){
            if(!tag.startsWith(PLOT))continue;
            String[] parts=tag.substring(PLOT.length()).split("/");
            if(parts.length==2 && parts[0].matches("[123]") && lookup(VISIT,parts[1])!=null &&
                !first(parts[1]) && !plan(parts[1]).isEmpty() && !plan(parts[1]).equals("square"))
                stage(p,home,parts[1],Integer.parseInt(parts[0]),false,Path.LOOK);
        }
        remember(p,null);
    }
    private static void open(ServerPlayer p,Stop row,int style,boolean guest,Path path,boolean armour,boolean repeat){
        if(!ENABLED || !FieldTravel.permitted(p.serverLevel().getServer(),p) || !p.getTags().contains("field15"))return;
        if(p.isCreative())p.setGameMode(GameType.SURVIVAL);
        var home=PracticeBench.shelter(p);
        if(home==null){
            p.displayClientMessage(Component.literal("Нужна новая копия поля № 15 с закреплённым убежищем."),true);
            return;
        }
        if(EMERGENCY && (!row.key().equals("seal") || visitor!=null))return;
        if(Boolean.getBoolean("frostbases.clientCheck"))
            System.out.println("FIELD15 VISIT "+row.key()+" "+style+" "+guest+" "+path+" repeat="+repeat);
        fresh(p);
        RangeRun.stop(p);
        String id=row.key();
        boolean same=current!=null && !away && plan(current.key()).equals("entry") && first(id);
        boolean keepSwitches=repeat && same;
        if(!keepSwitches){horn=true;battery=true;}
        if(!away && current!=null && !sameLane(plan(current.key()),plan(id)) && !plan(current.key()).equals("square"))
            stage(p,home,current.key(),finish,false,Path.LOOK);
        current=row;route=path;finish=Math.clamp(style,1,3);reinforced=armour;
        visitor=p;away=false;memo="";episode++;
        remember(p,id);
        stage(p,home,id,finish,true,path);
        if(id.equals("seal"))PracticeBench.installedSeal(p);
        if(first(id)){
            if(!horn)PracticeBench.power(p,true,false);
            if(!battery)PracticeBench.power(p,false,false);
        }
        if(path==Path.CROSS || path==Path.ADVANCE || path==Path.BEHIND || path==Path.RUN_BRIDGE)guest=false;
        if(path==Path.PILLARS || path==Path.PASS || path==Path.WALK || path==Path.BRIDGE || path==Path.WET)guest=true;
        supply(p,id,guest,armour);
        PracticeBench.role(p,guest,repeat);
        ring=id.equals("near_horn")?50:0;
        prime=id.equals("side")?20:0;
        if(gun(id)){
            switch(path){
                case CROSS,ADVANCE,LOOK -> {
                    double x=id.equals("gun_railgun")?140.5:id.equals("gun_lancer")?149.2:153.4;
                    FieldTravel.move(p,new Vec3(x,61,10.7),id.equals("gun_railgun")?-30:-12,8);
                }
                case RUN_BRIDGE -> FieldTravel.move(p,new Vec3(159.76,64,15.61),74,23);
                case BEHIND -> FieldTravel.move(p,new Vec3(158.9,61,19.65),125,24);
                case BRIDGE,WALK,PILLARS -> FieldTravel.move(p,new Vec3(124.5,61,18.3),-48,5);
                case WET,PASS -> FieldTravel.move(p,new Vec3(147.65,61,17.5),-90,7);
            }
            if(path==Path.CROSS || path==Path.ADVANCE || path==Path.RUN_BRIDGE)RangeRun.start(p,id,path==Path.CROSS,armour);
        }else FieldTravel.move(p,new Vec3(row.x(),row.y(),row.z()),row.yaw(),row.pitch());
        if(EMERGENCY){
            p.setRespawnPosition(p.level().dimension(),new BlockPos(144,61,-38),0,true,false);
            memo="Кассета во второй ячейке · после пуска покинь укрытие";
        }else if(id.equals("alarm"))memo=guest?"Иди по меди через луч  ·  F6 повторить":"Хозяин  ·  пересечение луча разрешено";
        else if(id.equals("secure"))memo=guest?"Вторая ячейка · резонатор. Две вещи на всех.":"ПКМ по сейфу · вклад и выдача";
        else if(id.startsWith("test_"))memo=guest?"Беги прямо · повтор на кнопке за ловушкой":"Проход хозяина · F6 сменить роль";
        else if(!id.equals("near_horn"))memo=row.title()+"  ·  F6";
        late=9;
        release=p.level().getGameTime()+16;
        publish(p);
    }
    static void power(boolean which){
        FieldTravel.use(p->{
            if(!away && current!=null && first(current.key())){
                if(which){if(PracticeBench.power(p,true,!horn))horn=!horn;}
                else if(PracticeBench.power(p,false,!battery))battery=!battery;
                publish(p);
            }
        });
    }
    private static void publish(ServerPlayer p){
        int bits=current!=null && !away && first(current.key())?PracticeBench.guard(p,false):0;
        display=new Readout(current==null?"alarm":current.key(),finish,PracticeBench.visitor(p),
            route,reinforced,bits,RangeRun.score(),memo,!away);
    }
    public static boolean running(){return visitor!=null;}
    static void clear(){
        visitor=null;current=null;away=false;ring=prime=late=0;memo="";episode=0;
        RangeRun.clear();display=initial();
    }
    public static void tick(ServerPlayer p){
        if(!ENABLED || !p.getTags().contains("field15"))return;
        if(visitor!=p){
            var home=PracticeBench.shelter(p);
            if(home==null || p.tickCount<5)return;
            if(!p.getTags().contains("field15_built")){
                for(var id:List.of("doorbell","press","solder","fill","gun_lancer",
                    "test_drop_floor","test_shove","test_cut_gate","test_tines","test_paint_jet"))
                    stage(p,home,id,1,false,Path.LOOK);
                p.addTag("field15_built");
            }
            if(visitor==null)parkPrevious(p,home);
            RangeRun.purge(p);
            Stop row=EMERGENCY?lookup(VISIT,"seal"):current!=null?current:lookup(VISIT,"alarm");
            boolean dead=visitor!=null && current!=null;
            if(EMERGENCY && dead){visitor=p;away=true;return;}
            open(p,row,dead?finish:2,dead?display.guest():!EMERGENCY,dead?route:Path.LOOK,dead && reinforced,true);
            return;
        }
        if(away)return;
        if(prime>0 && --prime==0)PracticeBench.primeSpillway(p);
        if(ring>0){
            int bits=PracticeBench.guard(p,false);
            if((bits&4)!=0 && ring<=45){
                PracticeBench.guard(p,true);ring=0;
                memo=(bits&16)!=0?"Сигнал отправлен на пост":"Пост принял сигнал · рупор выключен";
                late=0;
            }else if(--ring==0){
                memo="Пост без питания или связи · проверь линию в F6";
                p.displayClientMessage(Component.literal(memo),true);
            }
        }
        if(late>0 && --late==0 && !memo.isBlank())p.displayClientMessage(Component.literal(memo),true);
        RangeRun.tick(p);
        if(p.tickCount%4==0)publish(p);
    }
    static boolean repeatAt(ServerPlayer p,BlockPos pos){
        if(EMERGENCY || away || current==null || p!=visitor || p.level().getGameTime()<release)return false;
        String id=plan(current.key());
        if(id.isEmpty() || id.equals("square") || !Plots.get(id).has(pos))return false;
        if(!p.level().getBlockState(pos).is(net.minecraft.world.level.block.Blocks.STONE_BUTTON))return false;
        backToStart(p);return true;
    }
    static boolean gallery(ServerPlayer p,BlockPos at){
        if(p!=visitor || !p.getTags().contains("field15") || at.getY()<61 || at.getY()>62)return false;
        for(String k:List.of("core","vault")){
            var row=lookup(CATALOGUE,k);
            if(at.getZ()!=Math.floor(row.z()))continue;
            for(int style=1;style<=3;style++){
                int dx=(int)Math.floor(row.x())+4*(2-style)-at.getX();
                if(dx==0 || k.equals("vault") && dx==1){
                    open(p,example(row),style,false,Path.LOOK,false,false);
                    return true;
                }
            }
        }
        return false;
    }
}
