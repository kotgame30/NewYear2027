package fw.market;

import com.google.gson.JsonObject;
import java.lang.reflect.Method;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;

/** There is only one stove, even when the bathhouse is moved. Public lighting,
 * the first Atlas firing and the occupied bench stay in Groundwork's world.
 * The ledger holds the two ingredients, not another weather simulation. */
final class Banya {
    private static final String ROLE="yeti",TAG="samovar",FIRST="bathKindling";
    private static final int COLD=0,EMBER=1,HOT=2,COALS=1800,STEAM=3600;
    private static final String OLD="Уже поддали. Припасы остались у тебя.";
    private static final ShopRole KEEPER=ShopRole.values().stream().filter(r->ROLE.equals(r.face)).findFirst().orElseThrow();
    private static final ItemStack LOG=new ItemStack(Items.SPRUCE_LOG),COAL=new ItemStack(Items.CHARCOAL),
        FRUIT=new ItemStack(Items.SWEET_BERRIES),HONEY=new ItemStack(Items.HONEY_BOTTLE);
    private static final Method MARKS=quest();
    private static Method quest(){
        try{
            var m=Class.forName("northatlas.QuestSystem").getDeclaredMethod("marks",ServerPlayer.class,int.class);
            m.setAccessible(true);return m;
        }catch(ReflectiveOperationException|LinkageError|RuntimeException absent){return null;}
    }
    private static int fuelMarks(ServerPlayer p){
        if(MARKS!=null)try{return ((Integer)MARKS.invoke(null,p,2))&3;}
        catch(ReflectiveOperationException|RuntimeException ignored){}
        return 0;
    }
    // Read only. The original handler consumes the exact coal/log pair and
    // remains solely responsible for setting the quest bits and its reward.
    private static boolean first(ServerPlayer p,CompoundTag root){
        return !root.getCompound(FIRST).getBoolean(p.getStringUUID())&&fuelMarks(p)==3;
    }
    private static CompoundTag batch(){return Ledger.data().getCompound(TAG);}
    static String greeting(ServerPlayer p){
        if(!loaded(p.serverLevel(),SiteBook.here(ROLE)))return "";
        var row=batch();
        return switch(state(row)){
            case HOT -> "warm";
            case EMBER -> mine(p,row)?"":"ember";
            default -> "";
        };
    }
    private static int state(CompoundTag row){
        return row.getLong("end")<=Ledger.now()||!row.hasUUID("stoker")?COLD:row.hasUUID("cook")?HOT:EMBER;
    }
    private static boolean mine(ServerPlayer p,CompoundTag row){
        return row.hasUUID("stoker")&&row.getUUID("stoker").equals(p.getUUID());
    }
    private static boolean guest(ServerPlayer p,CompoundTag row){
        return mine(p,row)||row.hasUUID("cook")&&row.getUUID("cook").equals(p.getUUID());
    }
    private static int seconds(CompoundTag row){return (int)Math.max(0,(row.getLong("end")-Ledger.now()+19)/20);}
    private static boolean loaded(ServerLevel w,SiteFrame f){
        return f!=null&&f==SiteBook.here(ROLE)&&SiteBook.visible(ROLE)&&w.dimension()==Level.OVERWORLD
            &&w.hasChunkAt(f.local(-2,0,-2))&&w.getBlockState(f.local(-2,0,-2)).is(Blocks.CAMPFIRE)&&!w.getBlockState(f.local(-2,0,-2)).getValue(CampfireBlock.WATERLOGGED);
    }
    static boolean grate(SiteFrame f,BlockPos pos){
        return f!=null&&!f.mode().equals("off")&&f.local(-2,0,-2).equals(pos);
    }
    private static boolean local(ServerPlayer p,SiteFrame f,Entity npc){
        if(!Market.ready(p)||!loaded(p.serverLevel(),f))return false;
        if(npc!=null)return ShopRole.identify(npc)==KEEPER&&Market.near(p,npc);
        var pos=f.local(-2,0,-2);
        if(!pos.closerToCenterThan(p.getEyePosition(),Math.min(4.85,p.blockInteractionRange()+.45)))return false;
        var hit=p.level().clip(new ClipContext(p.getEyePosition(),Vec3.atCenterOf(pos).add(0,-.24,0),
            ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        return hit.getType()==HitResult.Type.BLOCK&&pos.equals(hit.getBlockPos());
    }
    static boolean click(ServerPlayer p,BlockPos pos){
        var f=SiteBook.here(ROLE);
        if(!grate(f,pos)||!local(p,f,null)||p.isShiftKeyDown())return false;
        // Leave fuel clicks during the original quest entirely to Atlas.
        var hand=p.getMainHandItem();
        if((hand.is(Items.COAL)||hand.is(Items.SPRUCE_LOG))&&JobCounter.lighting(p))return false;
        if(!Page.busy(p))Page.open(p,()->local(p,f,null),false,()->{
            Page.locate(p,ROLE);show(p,f,null,0,hand.is(Items.HONEY_BOTTLE),false,"");
        });
        return true;
    }
    private static boolean fit(Bag b,boolean solo,boolean honey){
        return b.count(honey?HONEY:FRUIT)>=(solo?2:1)&&(!solo||b.count(COAL)+b.count(LOG)>0);
    }
    private static boolean dry(Bag b,int cost){
        int n=Math.min(cost,b.count(COAL));return b.take(COAL,n)&&b.take(LOG,cost-n);
    }
    private static void kindle(ServerPlayer p,SiteFrame f,Entity npc,int tab,long revision,boolean voucher){
        String error=Ledger.commit(p,(root,b)->{
            var row=root.getCompound(TAG);
            if(!local(p,f,npc)||!MarketEvents.service(p,"yeti.steam")||state(row)!=COLD||revision!=row.getLong("rev"))return OLD;
            if(voucher){
                if(!first(p,root))return "Эти дрова уже сгорели.";
                var used=root.getCompound(FIRST);used.putBoolean(p.getStringUUID(),true);root.put(FIRST,used);
            }else if(!dry(b,2))return "Два еловых бревна или древесный уголь.";
            var fresh=new CompoundTag();fresh.putLong("rev",Math.incrementExact(revision));
            fresh.putUUID("stoker",p.getUUID());fresh.putLong("end",Ledger.now()+COALS);
            var real=p.level().getBlockState(f.local(-2,0,-2));
            fresh.putBoolean("smoke",real.getValue(CampfireBlock.SIGNAL_FIRE));
            root.put(TAG,fresh);return null;
        });
        if(error==null){
            ignite(p.serverLevel(),f,EMBER,batch());fire(p.serverLevel(),f,EMBER);
            MarketEvents.cue(p,ROLE,"approved");
        }
        show(p,f,npc,tab,false,false,error==null?"Занялось. Кто за ягодами?":error);
    }
    private static void steep(ServerPlayer p,SiteFrame f,Entity npc,int tab,long revision,boolean solo,boolean honey){
        String error=Ledger.commit(p,(root,b)->{
            var row=root.getCompound(TAG);
            if(!local(p,f,npc)||!MarketEvents.service(p,"yeti.steam")||state(row)!=EMBER||
                revision!=row.getLong("rev")||mine(p,row)!=solo)return OLD;
            int n=solo?2:1;
            if(!fit(b,solo,honey)||!b.take(honey?HONEY:FRUIT,n)||solo&&!dry(b,1))return "Проверь припасы.";
            if(honey&&!b.add(new ItemStack(Items.GLASS_BOTTLE,n)))return "Нужно место для пустой тары.";
            row.putUUID("cook",p.getUUID());row.putLong("end",Ledger.now()+STEAM);
            row.putBoolean("honey",honey);row.putLong("rev",Math.incrementExact(revision));
            return null;
        });
        if(error==null){
            ignite(p.serverLevel(),f,HOT,batch());fire(p.serverLevel(),f,HOT);
            MarketEvents.cue(p,ROLE,"completed");
        }
        show(p,f,npc,tab,honey,false,error==null?"Готово. Пар пошёл на полок.":error);
    }
    private static void fire(ServerLevel w,SiteFrame f,int state){
        boolean hot=state==HOT;
        var at=f.local(-2,0,-2);var v=f.local(-1.5,.51,-1.5);
        w.playSound(null,at,hot?SoundEvents.FIRE_EXTINGUISH:SoundEvents.FIRECHARGE_USE,SoundSource.BLOCKS,.56f,hot?1.54f:.84f);
        w.sendParticles(hot?ParticleTypes.CLOUD:ParticleTypes.FLAME,v.x,v.y,v.z,18,.24,.14,.24,.049);
    }
    private static void ignite(ServerLevel w,SiteFrame f,int stage,CompoundTag row){
        if(!loaded(w,f))return;
        var at=f.local(-2,0,-2);var block=w.getBlockState(at);
        if(block.getValue(CampfireBlock.WATERLOGGED))return;
        // Never extinguish an already lit public or quest hearth. A first
        // lighting works on a cold stove too. Hot steam raises the real flue.
        boolean signal=stage==HOT||stage==COLD&&row.getBoolean("smoke");
        if(stage==COLD&&(!row.contains("rev")||!row.contains("smoke")))return;
        var next=block.setValue(CampfireBlock.SIGNAL_FIRE,signal);
        if(stage!=COLD)next=next.setValue(CampfireBlock.LIT,true);
        if(next!=block)w.setBlock(at,next,Block.UPDATE_ALL);
    }
    private record View(ServerPlayer p,Page screen,SiteFrame f,Entity npc,int tab,long rev,int stage){}
    private static final Map<UUID,View> menus=new HashMap<>();
    private static int previous=-1;
    private static SiteFrame anchor;
    static void stop(){menus.clear();previous=-1;anchor=null;}
    private static boolean sheltered(ServerPlayer p,SiteFrame f){
        Vec3 at=f.source(p.position()).subtract(Vec3.atLowerCornerOf(f.origin()));
        return at.x> -2.72&&at.x<2.69&&at.z> -3.64&&at.z<3.86&&at.y>-.36&&at.y<2.26;
    }
    static boolean cabin(ServerPlayer p){
        if(!(p.getVehicle() instanceof Gelik car)||car.seat(p)<=0)return false;
        var driver=Foma.live;
        if(driver==null||!driver.isAlive()||!driver.engine()||car!=Gelik.cabin(driver)||driver.door()>.04)return false;
        for(int i=0;i<4;i++)if(car.doorOpen(i)||car.opening(i,1)>.05)return false;
        return true;
    }
    private static void thaw(ServerPlayer p){
        // Vanilla progress from powder snow only. No ticks added, no cold
        // immunity in snow or water, no guessed Cold Sweat temperature.
        if(!p.isInPowderSnow&&!p.isEyeInFluid(FluidTags.WATER))
            p.setTicksFrozen(Math.max(0,p.getTicksFrozen()-12));
    }
    static void tick(ServerLevel w){
        long now=Ledger.now();if(now%4!=0)return;
        var row=batch();var f=SiteBook.here(ROLE);
        int phase=state(row);boolean present=loaded(w,f);
        if(present&&(previous!=phase||anchor!=f||now%80==0)){
            ignite(w,f,phase,row);previous=phase;anchor=f;
        }else if(!present)previous=-1;
        if(!menus.isEmpty())for(var open:List.copyOf(menus.values())){
            var p=open.p;
            if(!Page.showing(p,open.screen)||open.f!=f||!present){
                menus.remove(p.getUUID());continue;
            }
            if(open.stage!=phase||open.rev!=row.getLong("rev")){
                if(local(p,f,open.npc))show(p,f,open.npc,open.tab,false,false,
                    phase==COLD?"Пар вышел.":phase==HOT?"Слышишь? Закипело.":"Кто-то растопил печь.");
                else Page.close(p);
            }
        }
        boolean heat=present&&phase!=COLD&&w.getBlockState(f.local(-2,0,-2)).getValue(CampfireBlock.LIT);
        if(heat&&now%20==0){
            var v=f.local(-1.5,.57,-1.5);
            w.sendParticles(ParticleTypes.FLAME,v.x,v.y,v.z,phase==HOT?4:2,.21,.15,.23,.012);
            if(phase==HOT){
                var air=f.local(-.35,1.58,2.52);
                w.sendParticles(ParticleTypes.CLOUD,air.x,air.y,air.z,4,1.09,.26,.41,.023);
                if(now%140==0)w.playSound(null,f.local(-2,0,-2),SoundEvents.BUBBLE_COLUMN_BUBBLE_POP,SoundSource.BLOCKS,.38f,.69f);
            }
        }
        String frame=null;
        for(var p:w.players()){
            if(p.getTicksFrozen()>0&&Market.active(p)){
                if(cabin(p)||heat&&sheltered(p,f)||phase==HOT&&guest(p,row)&&row.getLong("end")-now>STEAM-1800)
                    thaw(p);
            }
            // Only neighbours see the machinery. No payer names, position or
            // UUIDs are sent. The client discards stale heat on leaving.
            if(now%20!=0||!present||!f.anchor().closerToCenterThan(p.position(),38))continue;
            if(frame==null){
                var packet=new JsonObject();packet.addProperty("steam",heat?phase:0);frame=packet.toString();
            }
            Wire.send(p,frame);
        }
    }
    static void offer(ServerPlayer p,Entity npc,int tab){
        var f=SiteBook.here(ROLE);
        if(!loaded(p.serverLevel(),f)){flue(p,npc,tab);return;}
        show(p,f,npc,tab,p.getMainHandItem().is(Items.HONEY_BOTTLE),false,"");
    }
    private static void flue(ServerPlayer p,Entity npc,int tab){
        Flue.offer(p,npc,KEEPER,()->Shops.browse(p,npc,KEEPER,tab,0,"",false),
            ()->JobCounter.letters(p,npc,tab));
    }
    private static void show(ServerPlayer p,SiteFrame f,Entity npc,int tab,boolean honey,boolean explicit,String message){
        if(!local(p,f,npc)){Page.close(p);return;}
        var row=batch();var b=Bag.of(p);int phase=state(row);
        boolean solo=mine(p,row),pair=phase==HOT&&!row.getUUID("cook").equals(row.getUUID("stoker"));
        boolean voucher=phase==COLD&&first(p,Ledger.data());
        boolean drink=phase==HOT?row.getBoolean("honey"):explicit?honey:
            honey&&fit(b,solo,true)||!fit(b,solo,false)&&fit(b,solo,true);
        int fuel=b.count(COAL)+b.count(LOG);
        var u=new Page(ROLE,phase==COLD?"Дежурный по бане":phase==EMBER?"Поддать пару":
            drink?"Медовый пар":"Ягодный пар",message);u.skin("steam");
        var form=u.form();form.addProperty("stage",phase);form.addProperty("alone",solo);
        form.addProperty("pair",pair);form.addProperty("seconds",seconds(row));
        form.addProperty("own",guest(p,row));form.addProperty("voucher",voucher);
        form.addProperty("honey",drink);form.addProperty("fruit",b.count(drink?HONEY:FRUIT));
        form.addProperty("fuel",fuel);form.addProperty("coal",b.count(COAL));
        form.addProperty("frost",p.getTicksFrozen()>0);
        long revision=row.getLong("rev");
        boolean allowed=MarketEvents.service(p,"yeti.steam");
        if(phase==COLD){
            u.primary(177,130,179,25,voucher?"Пустить свои дрова":"Растопить",
                voucher?"Уголь и бревно уже в очаге":"Еловые брёвна и древесный уголь можно смешать",
                allowed&&(voucher||fuel>=2)?()->kindle(p,f,npc,tab,revision,voucher):null);
        }else if(phase==EMBER){
            u.button(165,130,90,25,drink?"На ягоды":"На мёд",()->show(p,f,npc,tab,!drink,true,""));
            u.primary(259,130,109,25,"Поддать",allowed&&fit(b,solo,drink)?()->steep(p,f,npc,tab,revision,solo,drink):null);
        }else u.primary(177,130,179,25,"На полок",()->Page.close(p));
        if(npc!=null){
            u.button(24,193,101,25,"К прилавку",()->Shops.browse(p,npc,KEEPER,tab,0,"",false));
            u.button(128,193,116,25,"Заслонка",()->flue(p,npc,tab));
            u.button(247,193,129,25,"Первая топка",()->JobCounter.letters(p,npc,tab));
        }else u.button(110,193,180,25,"Отойти от печи",()->Page.close(p));
        u.show(p);
        menus.put(p.getUUID(),new View(p,u,f,npc,tab,revision,phase));
    }
}
