package fw.market;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import static fw.market.WinchRig.*;

/** One shared track. Personal manifests survive disconnect, shift, relocation
 * and chunk loss. A visible cart never contains a second, lootable inventory. */
final class Winch {
    private static final String ROLE="beaver",STOCK="winchLoads",RAIL="winchRail";
    private static final UUID MINER=UUID.fromString("c87ef1b9-c79f-4773-8db6-31c8adaf8622");
    private static WinchRig handle,cart;
    private static long rejected,lastBeat;
    private static final int STROKE=37;
    private Winch(){}
    static CompoundTag row(CompoundTag root,ServerPlayer p){return root.getCompound(STOCK).getCompound(p.getStringUUID());}
    private static long now(){return Ledger.now();}
    private static boolean railBusy(CompoundTag root){return root.getCompound(RAIL).getLong("clear")>now();}
    static boolean occupied(){return Ledger.data()!=null&&railBusy(Ledger.data());}
    static boolean waiting(ServerPlayer p){return ClaimTray.open(row(Ledger.data(),p));}
    static void stop(){
        if(handle!=null)handle.discard();
        if(cart!=null)cart.discard();
        handle=cart=null;rejected=0;lastBeat=-1;
        Sounding.stop();
    }
    private static Entity miner(ServerLevel w){
        var e=w.getEntity(MINER);
        return e instanceof groundwork.BeaverMiner b&&b.isAlive()&&SiteBook.visible(ROLE)&&
            ShopRole.identify(e)!=null?b:null;
    }
    static boolean ready(ServerPlayer p,Entity e){
        return Market.ready(p)&&e!=null&&e==miner(p.serverLevel())&&Market.near(p,e);
    }
    private static WinchRig rig(ServerLevel w,SiteFrame f,WinchRig part,boolean wagon,int flags,long age){
        if(part!=null&&(part.isRemoved()||part.level()!=w||!f.same(part.frame))){
            part.discard();part=null;
        }
        if(part==null){
            part=(wagon?Foma.ORE_CART:Foma.HANDLE).get().create(w);
            if(part==null)return null;
            part.align(f,flags,age,wagon);
            if(wagon&&part.obstructed(Vec3.ZERO))return null;
            part.setOldPosAndRot();
            if(!w.addFreshEntity(part))return null;
        }else part.align(f,flags,age,wagon);
        return part;
    }
    static void tick(ServerLevel w){
        if(handle==null&&now()%10!=0)return;
        var f=SiteBook.here(ROLE);
        var e=miner(w);
        if(f==null||e==null||!w.hasChunkAt(f.local(0,0,1))||!w.hasChunkAt(f.local(4,0,5))){
            stop();return;
        }
        long clock=now();
        var rail=Ledger.data().getCompound(RAIL);
        long age=0;
        int flags=0;
        if(rail.getLong("clear")>clock){
            int travel=rail.getInt("duration");
            long elapsed=Math.max(0,clock-rail.getLong("started"));
            flags=rail.getBoolean("full")?FAST:0;
            if(clock>=rail.getLong("clear")-STROKE){flags|=RETURN;age=clock-rail.getLong("clear")+STROKE;}
            else if(elapsed>=travel){flags|=LOADED;age=elapsed-travel;}
            else{flags|=TURN;age=elapsed;}
            if(clock!=lastBeat){
                lastBeat=clock;beats(w,f,flags,age);
            }
        }
        if(rejected>clock)flags|=RED;
        // The miner leaves his stool to light the charge. The siding stays
        // clear of all three paths, including the retreat from the centre.
        if(((groundwork.BeaverMiner)e).phase()!=0)flags|=RED;
        cart=rig(w,f,cart,true,flags,age);
        if(cart==null||cart.blocked())flags|=RED;
        handle=rig(w,f,handle,false,flags,age);
        Sounding.tick(w,f);
    }
    private static void sound(ServerLevel w,BlockPos pos,SoundEvent effect,float gain,float tone){
        if(Settlement.sounds(ROLE))w.playSound(null,pos,effect,SoundSource.BLOCKS,gain,tone);
    }
    private static void beats(ServerLevel w,SiteFrame f,int bits,long t){
        boolean full=(bits&FAST)!=0;
        var track=BlockPos.containing(location(f,true,reach(bits,t)));
        if((bits&LOADED)!=0){
            if(t==0)sound(w,track,SoundEvents.IRON_TRAPDOOR_OPEN,.72f,.72f);
            if(t==9)sound(w,track,SoundEvents.CHAIN_FALL,.57f,1.26f);
            if(t<34&&t%17==0&&cart!=null&&cart.delivered())w.sendParticles(ParticleTypes.WAX_OFF,track.getX()+.5,track.getY()+.94,track.getZ()+.5,3,.18,.07,.17,.02);
            return;
        }
        if((bits&TURN)!=0){
            if(t==20)sound(w,f.local(4,1,5),SoundEvents.LEVER_CLICK,.65f,.73f);
            if(t==29&&full)alarm(w,f);
            if(t<31)return;
        }
        if((bits&RETURN)!=0&&t==1)sound(w,track,SoundEvents.IRON_TRAPDOOR_CLOSE,.53f,.83f);
        if(t%(full?5:9)==0)sound(w,track,SoundEvents.CHAIN_HIT,full?.77f:.32f,.74f+.038f*(t%11));
        if(full&&(bits&TURN)!=0&&t%3==0){
            var chimney=f.local(-2.5,13.4,1.5);
            w.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE,chimney.x,chimney.y,chimney.z,5,.3,.2,.3,.033);
            w.sendParticles(ParticleTypes.CLOUD,track.getX()+.5,track.getY()+.2,track.getZ()+.5,3,.38,.07,.22,.025);
        }
    }
    private static void alarm(ServerLevel w,SiteFrame f){
        var bell=f.local(0,3,5);
        sound(w,bell,SoundEvents.BELL_BLOCK,3.8f,.59f);
        // Existing hostiles can investigate the noise. Never mint mobs or drops.
        Vec3 door=f.local(.5,0.,8.5);
        int attracted=0;
        for(var mob:w.getEntitiesOfClass(Monster.class,new AABB(bell).inflate(23,5,23),
            m->m.isAlive()&&!m.isPassenger()&&!m.isNoAi()&&m.getTarget()==null&&m.getNavigation().isDone())){
            if(mob.distanceToSqr(door)>23*23||!w.hasChunkAt(mob.blockPosition()))continue;
            if(mob.getNavigation().moveTo(door.x,door.y,door.z,1.0)&&++attracted>=3)break;
        }
    }
    static void touch(ServerPlayer p,WinchRig rig){
        if(rig!=handle&&rig!=cart||!rig.isAlive()||Page.busy(p))return;
        var f=rig.frame;
        var e=miner(p.serverLevel());
        if(!ready(p,e)||p.distanceToSqr(rig)>25||!p.hasLineOfSight(rig)){
            deny(p,rig);return;
        }
        Page.open(p,()->ready(p,e)&&f.same(SiteBook.here(ROLE)),false,()->{
            Page.locate(p,ROLE);
            Resident.enter(p,e,ShopRole.identify(e));
            open(p,e,0);
        });
    }
    static void brake(WinchRig rig){
        if(now()<rejected-12)return;
        rejected=now()+18;
        sound((ServerLevel)rig.level(),rig.blockPosition(),SoundEvents.GRINDSTONE_USE,.53f,.78f);
    }
    private static void deny(ServerPlayer p,WinchRig hit){
        if(now()<rejected-12)return;
        rejected=now()+18;
        if(hit!=null)sound(p.serverLevel(),hit.blockPosition(),SoundEvents.IRON_TRAPDOOR_CLOSE,.4f,1.49f);
    }

    /** Preview and withdrawal use the same physical assortment. No coin, book
     * or unique first-opening prize is generated by a repeated shift. */
    private static List<ItemStack> goods(long shift){
        return switch(Math.floorMod(shift-1,4)){
            case 0->List.of(new ItemStack(Items.RAW_COPPER,4),new ItemStack(Items.RAW_IRON,2),new ItemStack(Items.REDSTONE,3));
            case 1->List.of(new ItemStack(Items.CLAY_BALL,6),new ItemStack(Items.LAPIS_LAZULI,4),new ItemStack(Items.RAW_COPPER,5));
            case 2->List.of(new ItemStack(Items.FLINT,3),new ItemStack(Items.RAW_IRON,2),new ItemStack(Items.AMETHYST_SHARD,2));
            default->List.of(new ItemStack(Items.REDSTONE,4),new ItemStack(Items.RAW_COPPER,3),new ItemStack(Items.RAW_GOLD));
        };
    }
    private static ItemStack fuel(Bag bag){
        for(var i:List.of(Items.CHARCOAL,Items.COAL)){
            var stack=new ItemStack(i);if(bag.count(stack)>0)return stack;
        }
        return ItemStack.EMPTY;
    }
    private static void launch(ServerPlayer p,Entity e,long shift,int tab,ItemStack burn){
        launch(p,e,shift,tab,burn,null);
    }
    static void special(ServerPlayer p,Entity e,int tab,UUID order){
        launch(p,e,Shops.active(),tab,ItemStack.EMPTY,order);
    }
    private static void launch(ServerPlayer p,Entity e,long shift,int tab,ItemStack burn,UUID order){
        boolean extra=order!=null;
        boolean full=extra||!burn.isEmpty();
        String error=Ledger.commit(p,(root,bag)->{
            if(!ready(p,e)||((groundwork.BeaverMiner)e).phase()!=0||!MarketEvents.service(p,"beaver.winch"))return "На рельсах работают.";
            if(Shops.active()!=shift)return "Уже другая смена. Сверь новую партию.";
            if(railBusy(root))return "На пути другая вагонетка.";
            var old=row(root,p);
            if(ClaimTray.open(old))return "Твой груз уже на складе.";
            if(extra){
                String denied=Freight.takeRide(root,p,order);
                if(denied!=null)return denied;
            }else{
                if(old.hasUUID("job")&&old.getLong("shift")>=shift)return "Ты уже разгрузил эту смену.";
                if(full&&!bag.take(burn,1))return "В топке пусто. Нужен кусок угля.";
            }
            var load=ClaimTray.seal(root,p,goods(shift),!full);
            int length=full?76:93;
            // A sponsored run neither spends nor resets this player's regular shift.
            load.putLong("shift",extra?(old.hasUUID("job")?old.getLong("shift"):-1L):shift);
            if(extra)load.putUUID("freight",order);
            load.putLong("ready",now()+length);
            var all=root.getCompound(STOCK);all.put(p.getStringUUID(),load);root.put(STOCK,all);
            var rail=new CompoundTag();
            rail.putUUID("job",load.getUUID("job"));rail.putBoolean("full",full);
            rail.putLong("started",now());rail.putInt("duration",length);
            rail.putLong("clear",now()+length+107+STROKE);root.put(RAIL,rail);
            MarketEvents.record(root,load.getUUID("job"),p.getUUID(),"winch_started",ROLE,
                burn.isEmpty()?"":Cash.id(burn),burn.isEmpty()?0:1,extra?"freight":full?"motor":"hand",0,0);
            return null;
        });
        if(error!=null){
            deny(p,handle);
            if(extra)Freight.show(p,e,tab,error);else present(p,e,tab,error);
            return;
        }
        Page.close(p);
        MarketEvents.cue(p,ROLE,"run");
    }
    private static void claim(ServerPlayer p,Entity e,int tab,UUID expected,int index){
        String error=Ledger.commit(p,(root,b)->{
            var load=row(root,p);
            if(!ready(p,e)||load.getLong("ready")>now())return "Вагонетка ещё в пути.";
            String problem=ClaimTray.take(root,p,b,load,expected,index,ROLE,"winch_collected");
            if(problem==null){
                var rail=root.getCompound(RAIL);
                if(rail.hasUUID("job")&&rail.getUUID("job").equals(expected))
                    rail.putLong("clear",Math.min(rail.getLong("clear"),now()+STROKE+5));
            }
            return problem;
        });
        MarketEvents.cue(p,ROLE,error==null?"completed":"denied");
        if(error==null)sound(p.serverLevel(),p.blockPosition(),SoundEvents.BUNDLE_INSERT,.65f,.89f);
        present(p,e,tab,error,error==null);
    }
    static void open(ServerPlayer p,Entity e,int tab){present(p,e,tab,null);}
    private static void present(ServerPlayer p,Entity e,int tab,String feedback){present(p,e,tab,feedback,false);}
    private static void present(ServerPlayer p,Entity e,int tab,String feedback,boolean receipt){
        if(!ready(p,e)){Page.close(p);return;}
        var role=ShopRole.identify(e);
        long shift=Shops.active();
        var root=Ledger.data();var load=row(root,p);
        boolean own=ClaimTray.belongs(load,p),pending=own&&ClaimTray.open(load);
        boolean taken=own&&!pending&&(receipt||load.getLong("shift")>=shift);
        boolean regular=taken&&load.getLong("shift")<shift;
        long remaining=pending?load.getLong("ready")-now():root.getCompound(RAIL).getLong("clear")-now();
        boolean busy=!pending&&!taken&&(remaining>0||((groundwork.BeaverMiner)e).phase()!=0);
        var burn=fuel(Bag.of(p));
        String state=pending?remaining>0?"approach":"loaded":taken?"receipt":busy?"queue":"select";
        var u=new Page(ROLE,"Шахтный подъёмник",Shops.time());u.skin("winch");
        var form=u.form();
        form.addProperty("regular",regular);form.addProperty("mode",state);form.addProperty("duration",Math.max(0,remaining));
        form.addProperty("shift",shift+1);form.addProperty("err",feedback==null?"":feedback);
        form.addProperty("coal",burn.isEmpty()?"":Cash.id(burn));
        if(pending||taken)ClaimTray.view(form,p,load);
        else ClaimTray.describe(form,goods(shift));
        if(state.equals("select")){
            u.button(27,139,145,36,"Вручную","Одна корзина на выбор. В округе тихо.",()->launch(p,e,shift,tab,ItemStack.EMPTY));
            u.primary(191,139,181,36,"Дать пару","Весь кузов. Гудок и дым выдадут шахту.",()->{
                if(burn.isEmpty()){
                    deny(p,handle);MarketEvents.cue(p,ROLE,"denied");
                    present(p,e,tab,"Нужен уголь. Ручная лебёдка свободна.");
                }else launch(p,e,shift,tab,burn);
            });
        }else if(pending&&remaining<=0){
            UUID expected=load.getUUID("job");
            if(load.getBoolean("choice")){
                for(int i=0;i<load.getInt("size");i++){
                    int cell=i;
                    var item=ClaimTray.load(p,load,i);
                    u.primary(31+i*115,68,108,102,"Взять "+(i+1),item.getHoverName().getString(),()->claim(p,e,tab,expected,cell));
                }
            }else u.primary(74,141,252,31,"Забрать всю партию",()->claim(p,e,tab,expected,-1));
        }else if(!taken){
            u.button(75,143,250,27,"Проверить путь",()->open(p,e,tab));
        }
        if(regular)u.button(85,139,230,31,"Начать обычную смену",()->open(p,e,tab));
        boolean urgent=Freight.active();
        u.button(20,201,urgent?71:87,24,"В лавку",()->Shops.browse(p,e,role,tab,0,"",false));
        u.button(urgent?94:111,201,urgent?73:119,24,urgent?"Ремонт":"Мастерская","Ремонт инструмента и проверка привода",()->Resident.repairs(p,e,role,tab));
        u.button(urgent?170:234,201,urgent?97:146,24,"Три штольни",()->Seam.map(p,e,tab));
        if(urgent)u.primary(270,201,110,24,Freight.label(p),"Груз для подъёмника",()->Freight.show(p,e,tab,null));
        u.hint("Новая партия придёт в начале смены.");u.show(p);
    }
}
