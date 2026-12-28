package shelterchecks;

import frostbases.*;
import frostbases.EquipmentSeries.Signal;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import static frostbases.EquipmentSeries.Signal.*;
import static frostbases.PowerMenu.Reading.*;
import static shelterchecks.PowerTrial.*;

/** On a fresh disposable Yard 13. The existing survival player uses the badge,
 * owner's controls, one coal from the backpack and the real gallery. No /playsound,
 * creative kits, imitated machine state, time-of-day changes or options writes. */
final class FoleyTrial {
    private static BlockPos at(int x,int y,int z){return new BlockPos(144+x,y,z);}
    private static final BlockPos GATE=at(0,61,10),DOOR=at(0,61,14),SAFE=at(6,61,17),
        MOTOR=at(-3,61,17),SUN=at(-6,67,12),TV=at(-23,62,14),HUB=at(0,51,21);
    private static final Set<BlockPos> SOURCES=Set.of(GATE,DOOR,SAFE,MOTOR,TV,HUB);
    private final PowerTrial t;
    private int camera,frames,coal;
    private FoleyTrial(PowerTrial t){this.t=t;}

    static void schedule(PowerTrial t){
        var test=new FoleyTrial(t);
        test.entrance();
        test.vault();
        test.engine();
        test.gallery();
    }

    private record Hit(BlockPos pos,Signal cue,long opened){}
    private static final List<Hit> HEARD=new CopyOnWriteArrayList<>();
    private static volatile boolean listen,motorRunning,pipeRunning;
    private static volatile long zero;
    private static void mark(String message){
        System.out.println("FROSTBASES FOLEY +"+(System.nanoTime()-zero)/1000000+" ms "+message);
    }

    /** Source events follow sound selection and decoding. A requested but missing
     * master or muted channel cannot satisfy a test. Keep client types out of the
     * common scenario and never change what the SoundManager actually plays. */
    @EventBusSubscriber(modid="frostbases_checks",value=Dist.CLIENT)
    public static final class Ear {
        private static volatile net.minecraft.client.resources.sounds.SoundInstance motor,pipe;
        @SubscribeEvent public static void played(net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent e){
            if(!listen)return;
            var instance=e.getSound();
            if(instance==null || !instance.getLocation().getNamespace().equals(FrostBases.ID))return;
            var pos=BlockPos.containing(instance.getX(),instance.getY(),instance.getZ());
            if(!SOURCES.contains(pos))return;
            Signal event=Signal.byPath(instance.getLocation().getPath());
            if(event==null)return;
            HEARD.add(new Hit(pos,event,System.nanoTime()));
            mark(instance.getLocation().getPath()+" loop="+instance.isLooping()+" gain="+instance.getVolume());
            if(event==ENGINE_WORK)motor=instance;
            if(event==SLUICE_FILL || event==SLUICE_RETURN)pipe=instance;
        }
        @SubscribeEvent public static void sample(net.neoforged.neoforge.client.event.ClientTickEvent.Post e){
            if(!listen){motor=pipe=null;return;}
            var manager=net.minecraft.client.Minecraft.getInstance().getSoundManager();
            motorRunning=motor!=null && manager.isActive(motor);
            pipeRunning=pipe!=null && manager.isActive(pipe);
        }
    }

    private static void count(BlockPos at,Signal signal,int n){
        long heard=HEARD.stream().filter(h->at.equals(h.pos) && h.cue==signal).count();
        check(heard==n,signal+" expected "+n+" source openings, heard "+heard);
    }
    private void order(BlockPos at,Signal impact){
        long travel=0;
        for(var hit:HEARD)if(hit.pos.equals(at)){
            if(hit.cue==OPEN || hit.cue==CLOSE || hit.cue==SEAL)travel=hit.opened;
            if(hit.cue==impact){
                long gap=(hit.opened-travel)/1000000;
                check(travel!=0 && gap>=160,"audible stroke before "+impact+", gap "+gap+" ms");
                mark(impact+" after "+gap+" ms");
                travel=0;
            }
        }
        check(travel==0,"no trailing travel after "+impact);
    }
    private void look(BlockPos pos,double x,int y,double z){
        var aim=pos.getCenter();
        t.view(144+x,y,z,aim.x,aim.y,aim.z);
    }
    private void use(BlockPos pos,boolean shift){
        var shape=t.w.getBlockState(pos).getShape(t.w,pos);
        check(!shape.isEmpty(),"solid control face "+pos);
        use(pos,shape.bounds().move(pos).getCenter(),shift);
    }
    private void use(BlockPos pos,Vec3 target,boolean shift){
        var eye=t.p.getEyePosition();
        var hit=t.w.clip(new ClipContext(eye,target.add(target.subtract(eye).normalize().scale(.48)),
            ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,t.p));
        check(t.p.getMainHandItem().isEmpty() && t.w.noCollision(t.p,t.p.getBoundingBox()) &&
            hit.getType()==HitResult.Type.BLOCK && hit.getBlockPos().equals(pos) &&
            eye.distanceTo(hit.getLocation())<=4.5,"actual reach "+pos+" from "+eye+" hit "+hit.getBlockPos());
        t.p.setShiftKeyDown(shift);
        try{t.p.gameMode.useItemOn(t.p,t.w,t.p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);}
        finally{t.p.setShiftKeyDown(false);}
    }
    private void press(int key){
        check(t.p.containerMenu!=t.p.inventoryMenu && t.p.containerMenu.stillValid(t.p) &&
            t.p.containerMenu.clickMenuButton(t.p,key),"available control "+key+" "+t.p.containerMenu);
    }
    private void keys(int... buttons){
        for(int key:buttons)t.run(()->{check(t.p.containerMenu instanceof AccessMenu,"keypad");press(key);t.delay=1;});
    }
    private boolean open(BlockPos pos){return GateBlock.open(t.w.getBlockState(pos));}

    private void entrance(){
        t.run(()->{
            t.select(0);
            check(!t.p.isCreative() && !t.p.isSpectator() && t.p.getMainHandItem().isEmpty() &&
                t.p.getInventory().getItem(8).is(Items.WRITTEN_BOOK),"survival hand and journal");
            HEARD.clear();motorRunning=pipeRunning=false;zero=System.nanoTime();listen=true;
            mark("outer airlock");look(GATE,.5,61,7.65);t.delay=45;
        });
        t.run(()->{
            check(!open(GATE) && t.node(GATE).localRate()>0,"closed, powered airlock");
            use(GATE,true);t.delay=5;
        });
        keys(AccessMenu.SET,2,6,0,4,AccessMenu.APPLY,2,6,0,4,AccessMenu.APPLY);
        t.run(()->{
            check(((AccessMenu)t.p.containerMenu).read(AccessMenu.Dial.PROGRAMMED)==1,"program confirmed");
            t.p.closeContainer();t.badge(true);t.delay=13;
        });
        t.run(()->{mark("visitor refused");use(GATE,false);t.delay=4;});
        keys(2,6,0,5,AccessMenu.APPLY);
        t.run(()->{
            check(!open(GATE) && t.p.containerMenu instanceof AccessMenu m &&
                m.read(AccessMenu.Dial.NOTE)==12,"rejected code");
            t.p.closeContainer();t.badge(false);t.delay=17;
        });
        t.run(()->{
            count(GATE,ACCESS_DENIED,1);count(GATE,ACCESS_GRANTED,0);count(GATE,SEAL,0);count(GATE,SEAL_STOP,0);
            mark("owner presents key");use(GATE,false);t.delay=28;
        });
        t.run(()->{
            check(open(GATE),"outer gate open");
            count(GATE,ACCESS_GRANTED,1);count(GATE,SEAL,1);count(GATE,SEAL_STOP,1);
            look(DOOR,.5,61,11.65);t.delay=8;
        });
        t.run(()->{mark("inner door");use(DOOR,false);t.delay=23;});
        t.run(()->{
            check(open(DOOR),"inner door opens");
            count(DOOR,ACCESS_GRANTED,1);count(DOOR,OPEN,1);count(DOOR,DOOR_STOP,1);
        });
    }
    private void vault(){
        t.run(()->{look(SAFE,5.62,61,15.46);t.delay=9;});
        t.run(()->{
            mark("vault opens");
            check(RaidPolicy.permits(t.p,SAFE,RaidPolicy.Action.WITHDRAW),"owner at the vault");
            use(SAFE,false);t.delay=25;
        });
        t.run(()->{
            check(t.w.getBlockEntity(SAFE) instanceof Node n && n.open() &&
                t.p.containerMenu instanceof Panel m && m.view().style()==Panel.Style.GRID,"vault fully open");
            count(SAFE,SAFE_UNLOCK,1);count(SAFE,BREACHED,0);
            mark("vault closes");t.p.closeContainer();t.delay=24;
        });
        t.run(()->{
            check(!((Node)t.w.getBlockEntity(SAFE)).open(),"vault closed");
            count(SAFE,SAFE_CLOSE,1);
            look(DOOR,.5,61,15.84);t.delay=44;
        });
        t.run(()->{
            check(!open(GATE) && !open(DOOR),"two automatic closures");
            count(GATE,SEAL,2);count(GATE,SEAL_STOP,2);
            count(DOOR,CLOSE,1);count(DOOR,DOOR_STOP,2);
            order(GATE,SEAL_STOP);order(DOOR,DOOR_STOP);
            pass("rejected access without movement, two real pairs of stops, independent safe bolts");
        });
    }

    private void roof(boolean on){
        // Isolate normal daylight with the two panel switches. No weather or
        // time override, and restore both before leaving the bunker.
        for(BlockPos panel:List.of(SUN,SUN.south())){
            t.run(()->{look(panel,-6.5,67,panel.getZ()+.5);t.delay=7;});
            t.run(()->{
                check(t.node(panel).armed()!=on,"panel starts in expected state");
                use(panel,true);
                check(t.p.containerMenu instanceof PowerMenu,"panel menu");
                press(0);t.p.closeContainer();t.delay=7;
            });
            t.run(()->check(t.node(panel).armed()==on,"roof switch"));
        }
    }
    private void engine(){
        roof(false);
        t.run(()->{look(MOTOR,-2.49,61,15.2);t.delay=19;});
        t.run(()->{
            use(MOTOR,true);
            check(t.p.containerMenu instanceof PowerMenu,"motor controls");
            var menu=(PowerMenu)t.p.containerMenu;
            coal=t.p.getInventory().countItem(Items.COAL);
            check(menu.read(USED)>0 && menu.read(BALANCE)<0 && menu.read(ENABLED)==0 &&
                menu.getSlot(30).getItem().is(Items.COAL),"battery powering the house");
            menu.clicked(30,1,ClickType.PICKUP,t.p);menu.clicked(0,1,ClickType.PICKUP,t.p);
            menu.clicked(30,0,ClickType.PICKUP,t.p);
            check(menu.getCarried().isEmpty() && menu.getSlot(0).getItem().getCount()==1,"one actual coal");
            mark("short start");press(0);t.delay=7;
        });
        t.run(()->{
            check(t.node(MOTOR).moving() && t.node(MOTOR).localRate()>0,"positive load");
            mark("stop during crank");press(0);t.delay=28;
        });
        t.run(()->{
            check(!t.node(MOTOR).moving() && !motorRunning,"short starter released");
            count(MOTOR,ENGINE_START,1);count(MOTOR,ENGINE_STOP,1);count(MOTOR,ENGINE_WORK,0);
            mark("full start");press(0);t.p.closeContainer();t.delay=63;
        });
        t.run(()->{
            check(t.node(MOTOR).localRate()>0 && motorRunning,"loaded motor reaches steady speed");
            count(MOTOR,ENGINE_WORK,1);
            mark("across the room");look(MOTOR,4.36,61,15.34);t.delay=33;
        });
        viewer();
        t.run(()->{mark("return while running");look(MOTOR,-2.49,61,15.2);t.delay=26;});
        t.run(()->{
            check(motorRunning && t.node(MOTOR).moving(),"resumed loop on re-entry");
            count(MOTOR,ENGINE_START,2);count(MOTOR,ENGINE_WORK,2);
            use(MOTOR,true);mark("normal stop");press(0);t.p.closeContainer();t.delay=37;
        });
        t.run(()->{
            count(MOTOR,ENGINE_STOP,2);
            check(!motorRunning && !t.node(MOTOR).moving() &&
                t.p.getInventory().countItem(Items.COAL)==coal-1,"motor silent on reserve, one coal spent");
            pass("quick start and cut, loaded idle, distance, return, one full stop");
        });
        roof(true);
    }

    private void viewer(){
        t.run(()->{mark("outside motor range");look(TV,-22.5,61,11.65);t.delay=33;});
        t.run(()->{
            check(!motorRunning && t.node(MOTOR).moving(),"motor unheard outside its radius");
            use(TV,true);t.delay=26;
        });
        t.run(()->{
            camera=reading.getInt("source");frames=reading.getInt("seq");
            check(t.p.containerMenu instanceof StationMenu && reading.getInt("cameras")>=2 &&
                camera>0 && frames>0 && reading.getInt("width")>0,"first live camera");
            count(TV,TUNER,0);count(TV,CRT_ON,0);
            mark("change camera");press(StationMenu.NEXT);t.delay=25;
        });
        t.run(()->{
            check(reading.getInt("source")>0 && reading.getInt("source")!=camera &&
                reading.getInt("seq")>frames && reading.getInt("width")>0,"new live camera");
            count(TV,TUNER,1);
            mark("monitor off");press(StationMenu.SWITCH);t.delay=17;
        });
        t.run(()->{
            check((t.node(TV).dial()&2)==0,"screen off");count(TV,CRT_OFF,1);
            mark("monitor on");press(StationMenu.SWITCH);t.delay=27;
        });
        t.run(()->{
            check((t.node(TV).dial()&2)!=0 && reading.getInt("width")>0,"picture restored");
            count(TV,CRT_ON,1);count(TV,TUNER,1);t.p.closeContainer();
            pass("tuning only after channel change and two real screen power transitions");
        });
    }
    private CompoundTag post(BlockPos at){
        return t.node(at).saveWithoutMetadata(t.w.registryAccess()).getCompound("post");
    }
    private int buckets(){
        var v=post(HUB);
        int n=v.getLongArray("recover").length;
        check(v.getInt("tank")+post(HUB.west()).getInt("tank")+n*1000==152000,"stock balance");
        return n;
    }
    private void gallery(){
        t.run(()->{mark("dry gallery");look(HUB,.5,51,23.8);t.delay=24;});
        t.run(()->{check(buckets()==0,"dry start");use(HUB,true);press(StationMenu.ROOM);t.delay=21;});
        t.run(()->{
            check(reading.getInt("measure")==120 && reading.getInt("reserve")==152,"real chamber and water");
            mark("warning, valve, pressure");press(StationMenu.FLOOD);t.p.closeContainer();t.delay=71;
        });
        t.run(()->{
            int n=buckets();
            check(n>0 && n<120 && pipeRunning,"delivery under load "+n);
            count(HUB,VALVE,1);count(HUB,FLOW_START,1);count(HUB,SLUICE_FILL,1);
            t.delay=95;
        });
        t.run(()->{
            check(buckets()==120 && !pipeRunning,"still water has no loop");
            mark("gravity return");
            use(HUB,HUB.getCenter().add(0,ControlFace.REAR_Y/16-.5,.5),false);t.delay=21;
        });
        t.run(()->{
            int n=buckets();
            check(n>0 && n<120 && pipeRunning,"real return "+n);
            count(HUB,DRAIN_START,1);count(HUB,SLUICE_RETURN,1);t.delay=56;
        });
        t.run(()->{
            check(buckets()==0 && post(HUB).getInt("returned")==120 && !pipeRunning,"dry and quiet");
            count(HUB,SLUICE_FILL,1);count(HUB,SLUICE_RETURN,1);
            mark("dry gallery restored");listen=false;
            pass("one supply and one return at the pipe, 120 buckets back, no hanging loop");
        });
    }
}
