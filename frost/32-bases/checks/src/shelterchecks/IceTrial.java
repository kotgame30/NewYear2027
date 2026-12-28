package shelterchecks;

import frostbases.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import static shelterchecks.PowerTrial.*;

/** Operate the actual gallery, then evacuate its registered upper storey.
 * Only for PowerTrial's private disposable copy. No block writes, item grants,
 * creative flight, simulated controller state or skips of the warning clock. */
final class IceTrial {
    private static BlockPos at(int x,int y,int z){return new BlockPos(144+x,y,z);}
    private static final BlockPos HUB=at(0,51,21),HIGH=at(3,52,21),LOW=at(-4,51,16),
        FAN=at(0,52,25),MOUTH=at(-1,53,24),VALVE=at(-6,51,18),
        HANDLE=at(3,51,26),BREAK=at(2,51,26),
        BENCH=at(1,52,25),DOCK=at(1,53,25),SHOP=at(2,53,25),
        HATCH=at(4,51,26),LIGHT=HATCH.above(2),STORE=LIGHT.south(),CRANK=STORE.south(),
        DIMMER=STORE.west(),SEAL=at(5,61,12),EXIT=at(4,61,10),
        BOX=at(6,61,17),CRATE=at(6,61,14);
    private final PowerTrial t;
    private int paused,remaining,slot;
    private long started;
    IceTrial(PowerTrial t){this.t=t;}
    static void schedule(PowerTrial t){
        var test=new IceTrial(t);
        test.water();test.air();test.alarm();
    }
    private void look(double x,int y,double z,double tx,double ty,double tz){
        t.view(144+x,y,z,144+tx,ty,tz);
    }
    private void picture(String name,double x,int y,double z,double tx,double ty,double tz){
        t.run(()->{look(x,y,z,tx,ty,tz);t.delay=12;});
        t.run(()->{shot=name;});
    }
    private void click(BlockPos pos,double x,int y,double z,Vec3 target,boolean crouch){
        t.view(144+x,y,z,target.x,target.y,target.z);
        var eye=t.p.getEyePosition();
        var hit=t.w.clip(new ClipContext(eye,target.add(target.subtract(eye).normalize().scale(.48)),
            ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,t.p));
        check(t.w.noCollision(t.p,t.p.getBoundingBox()) && hit.getType()==HitResult.Type.BLOCK &&
            hit.getBlockPos().equals(pos) && eye.distanceTo(hit.getLocation())<=4.5,
            "clear approach to "+pos+" from "+eye+" hit "+hit.getBlockPos()+" "+t.w.getBlockState(hit.getBlockPos()));
        t.p.setShiftKeyDown(crouch);
        try{t.p.gameMode.useItemOn(t.p,t.w,t.p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);}
        finally{t.p.setShiftKeyDown(false);}
    }
    private void tap(BlockPos pos,double x,int y,double z,boolean crouch){
        var shape=t.w.getBlockState(pos).getShape(t.w,pos);
        check(!shape.isEmpty(),"outline "+pos);
        click(pos,x,y,z,shape.bounds().move(pos).getCenter(),crouch);
    }
    private void press(int control,int delay){
        check(t.p.containerMenu instanceof StationMenu && t.p.containerMenu.clickMenuButton(t.p,control),
            "station "+control+" "+reading);
        t.delay=delay;
    }
    private CompoundTag post(BlockPos at){return data(at).getCompound("post");}
    private int stock(){return post(HUB).getInt("tank")+post(HUB.west()).getInt("tank");}
    private int waterCount(){
        int n=0;
        for(var p:BlockPos.betweenClosed(at(-4,51,12),at(5,53,22))){
            var f=t.w.getFluidState(p);
            if(f.isEmpty())continue;
            check(f.is(FluidTags.WATER) && !f.isSource() && p.getX()>=141 && p.getX()<=148 &&
                p.getZ()>=13 && p.getZ()<=20 && p.getY()<53,"non-source in the measured hall "+p);
            n++;
        }
        var valve=post(HUB);
        check(n==valve.getLongArray("recover").length && (n+valve.getInt("lost"))*1000+stock()==152000,
            "supply balance, real cells "+n+" mB "+stock()+" lost "+valve.getInt("lost"));
        return n;
    }
    private void battery(int x){
        var cell=at(x,51,28);
        click(cell,x+.5,51,27.45,cell.getCenter().add(0,-.19,-.28),true);
        check(t.p.containerMenu instanceof PowerMenu && t.p.containerMenu.clickMenuButton(t.p,0),"isolate battery "+x);
        t.p.closeContainer();t.delay=9;
    }
    private void path(BlockPos door){
        check(GateBlock.open(t.w.getBlockState(door)),"manual door opens "+door);
        for(int i=-4;i<=4;i++){
            var p=Vec3.atBottomCenterOf(door).add(0,0,i*.38);
            check(t.w.noCollision(t.p,new AABB(p.x-.3,p.y+.04,p.z-.3,p.x+.3,p.y+1.84,p.z+.3)),
                "standing clearance "+p);
        }
    }
    private void clearedRoute(){
        check(!(t.w.getBlockEntity(EXIT) instanceof PowerNode),"the signed door was removed");
        // A fallen machine can leave a low heap. Test both a full-sized body
        // and footing across the whole threshold, including any such step.
        double previous=0;
        for(int i=-8;i<=8;i++){
            var p=Vec3.atBottomCenterOf(EXIT).add(0,0,i*.24);
            var body=new AABB(p.x-.3,p.y+.01,p.z-.3,p.x+.3,p.y+1.81,p.z+.3);
            double rise=0;
            for(var obstacle:t.w.getBlockCollisions(t.p,body))
                rise=Math.max(rise,obstacle.max(Direction.Axis.Y)-p.y);
            check(rise<=.5 && Math.abs(rise-previous)<=.5 && t.w.noCollision(t.p,body.move(0,rise,0)) &&
                !t.w.noCollision(t.p,body.move(0,rise-.04,0)),"clear former threshold and footing "+p+" step "+rise);
            previous=rise;
        }
    }
    private void vents(boolean immersed){
        var low=at(-4,51,18);
        var high=at(-4,54,19);
        check(t.w.getFluidState(low.east()).is(FluidTags.WATER)==immersed &&
            t.w.getFluidState(high.east()).isEmpty(),"waterline at the lower grille");
        check(((t.node(low).dial()&4)==0)==immersed && (t.node(high).dial()&4)!=0 &&
            (t.node(at(-5,51,22)).dial()&4)!=0 && (t.node(MOUTH).dial()&4)!=0,"only dry branches run "+immersed);
    }
    private void water(){
        t.run(()->{
            check(!t.p.isCreative() && !t.p.isSpectator(),"survival only");
            for(slot=0;slot<7 && !t.p.getInventory().getItem(slot).isEmpty();slot++);
            check(slot<7,"free hand");t.select(slot);
            look(-4.5,51,24.5,.5,52,21.5);t.delay=30;
        });
        t.run(()->{
            check(t.node(HUB).front()==Direction.NORTH && stock()==152000 && waterCount()==0,"dry start");
            branch(true,false);
            check(!t.w.getBlockState(LOW).getValue(DoorBlock.OPEN) && !t.w.getBlockState(HIGH).getValue(DoorBlock.OPEN),
                "both real doors are shut");
            vents(false);shot="ice-service";
        });
        picture("ice-watch",-4.6,51,14.4,1.9,52.4,16.3);
        t.run(()->{
            tap(HUB,.5,51,23.8,true);
            press(StationMenu.ROOM,20);
        });
        t.run(()->{
            check(reading.getInt("measure")==120 && reading.getInt("reserve")==152 &&
                reading.getInt("boosters")==1 && reading.getInt("cisterns")==1,"initial survey "+reading);
            shot="ui-ice-volume";
        });
        t.run(()->{press(StationMenu.FLOOD,57);t.p.closeContainer();});
        t.run(()->{
            int n=waterCount();check(n>0 && n<120,"moving water "+n);
            battery(0);
        });
        t.run(()->battery(1));
        t.run(()->{
            paused=waterCount();
            routeLights();
            check(paused>0 && paused<120 && t.node(HUB).localRate()==0 &&
                t.node(LIGHT).localRate()==2 && t.node(SHOP).localRate()==0,"held under power loss "+paused);
            tap(HATCH,4.5,51,23.9,false);t.delay=26;
        });
        t.run(()->{
            path(HATCH);
            routeLights();
            check(waterCount()==paused,"reserve and stored head under power loss");
            look(4.55,51,22.72,3.7,52.45,26.30);t.delay=10;
            pass("three independent lamps and a passable manual hatch while both batteries are off");
        });
        t.run(()->{shot="ice-reserve";});
        t.run(()->battery(0));
        t.run(()->{battery(1);t.delay=135;});
        t.run(()->{
            check(waterCount()==120 && stock()==32000,"two courses after resumption "+waterCount());
            vents(true);look(.5,51,23.5,.5,52.3,18.3);t.delay=12;
        });
        t.run(()->{shot="ice-head";});
        t.run(()->{
            tap(HIGH,3.5,51,24,false);
            check(t.w.getBlockState(HIGH).getValue(DoorBlock.OPEN),"upper door open");t.delay=9;
        });
        picture("ice-pressure",3.5,52,21.08,.35,52.46,16.75);
        t.run(()->{t.delay=10;});
        t.run(()->{
            check(waterCount()==120 && stock()<32000,"paid pump counterflow "+stock());
            tap(HUB.east(),1.5,51,23.8,true);press(StationMenu.SWITCH,340);t.p.closeContainer();
        });
        t.run(()->{
            check(waterCount()==60,"sill retained exactly one course "+waterCount());
            for(var p:BlockPos.betweenClosed(at(-3,52,13),at(4,52,20)))
                check(t.w.getFluidState(p).isEmpty(),"empty upper course "+p);
            vents(true);look(3.5,52,21.08,.35,52.46,16.75);t.delay=12;
        });
        t.run(()->{shot="ice-sill";});
        t.run(()->{
            tap(HIGH,3.5,51,24,false);
            check(!t.w.getBlockState(HIGH).getValue(DoorBlock.OPEN),"close high door");t.delay=9;
        });
        t.run(()->{
            var wheel=HUB.getCenter().add(0,ControlFace.REAR_Y/16-.5,.5);
            click(HUB,.5,51,23.9,wheel,false);t.delay=44;
        });
        t.run(()->{
            check(waterCount()==0 && post(HUB).getInt("returned")==60,"gravity return by physical wheel");
            vents(false);
            pass("only the submerged grille stopped and it resumed after draining");
            pass("real 8x8 chamber, 120 buckets, outage, finite counterflow, upper sill and 60 returned");
        });
    }
    // The machine, blower, handle and breaker are all in reach without
    // moving. Keep the same stance and clip each ray against the room.
    private static final double X=1.89,Z=23.18;
    private CompoundTag data(BlockPos p){return t.node(p).saveWithoutMetadata(t.w.registryAccess());}
    private CompoundTag job(BlockPos p){return data(p).getCompound("workshop");}
    private int charge(){
        return job(DOCK).getCompound("bin0").getCompound("components").getCompound("minecraft:custom_data").getInt("fe");
    }
    private int solder(){
        var j=job(BENCH);
        int batches=j.getCompound("bin3").getInt("count")/Pattern.LOGIC.batch;
        for(int i=0;i<3;i++)check(j.getCompound("bin"+i).getInt("count")==16-batches,"real stock for board batch "+batches);
        return batches*Pattern.LOGIC.work+j.getInt("work");
    }
    private void priority(BlockPos p,boolean allow){
        tap(p,X,51,Z,true);
        check(t.p.containerMenu instanceof PlantMenu,"machine panel "+p);
        var menu=(PlantMenu)t.p.containerMenu;
        check(menu.saving()==allow && menu.clickMenuButton(t.p,PlantMenu.KEEP),"switch use of reserve "+p);
        t.p.closeContainer();
        check(job(p).getBoolean("keepReserve")!=allow,"persisted reserve policy "+p);
        t.delay=9;
    }
    private void routeLights(){
        for(var lamp:new BlockPos[]{LIGHT,at(5,54,23),at(5,54,28)})
            check(t.node(lamp).localRate()==2,"paid independent light "+lamp);
    }
    private void grip(boolean down){
        var grip=HANDLE.getCenter().add(0,ControlFace.handleOffset(down)/16,-.5+1.36/16);
        click(HANDLE,X,51,Z,grip,false);
        check(t.p.containerMenu==t.p.inventoryMenu,"held the physical bar");
        t.delay=12;
    }
    private void branch(boolean on,boolean wash){
        routeLights();
        check(((t.node(HANDLE).dial()&4)!=0)==wash && ((t.node(BREAK).contacts()&2)!=0)==on &&
            t.node(SHOP).localRate()==(on?2:0),"workshop cut "+!on+" wash "+wash);
        if(!on)check(t.node(BENCH).localRate()==0 && t.node(DOCK).localRate()==0,"no hidden second feed");
    }
    private void active(boolean second){
        branch(true,false);
        int work=t.node(BENCH).localRate(),power=t.node(DOCK).localRate();
        check(second?work==0 && power>0:work>0 && power==0,"priority on "+(second?"charger":"bench")+
            " paid bench "+work+" dock "+power);
    }
    private int frozen,stored,backup;
    private void lightingSwitch(boolean on){
        var upper=DIMMER.getCenter().add(0,((on?5.84:4.65)-8)/16,.5-.43/16);
        click(DIMMER,3.5,51,29.42,upper,false);t.delay=12;
    }
    private void reduced(){
        check((t.node(DIMMER).contacts()&2)==0 && t.node(LIGHT).localRate()==2 &&
            t.node(at(5,54,23)).localRate()==0 && t.node(at(5,54,28)).localRate()==0,
            "only the lintel stays lit with the upper lighting circuit off");
    }
    private void stopped(){
        branch(false,true);
        check(solder()==frozen && charge()==stored,"paid progress held behind the cut");
        int bits=t.node(MOUTH).dial();
        check((bits&4)!=0 && (bits&1<<11)==0 && t.node(FAN).localRate()>0,"exhaust at the local grille "+bits);
    }
    private void round(boolean second){
        // The unselected job is still physically present. Its switch, on
        // the machine itself, now decides whether it may use the batteries.
        t.run(()->{
            active(second);
            check(second?solder()==frozen && charge()>stored:solder()>=Pattern.LOGIC.work && charge()==0,
                "work metered on just the selected job "+solder()+" / "+charge());
            check(!GateBlock.open(t.w.getBlockState(HATCH)),"manual hatch completed ordinary timed return");
            tap(HATCH,4.5,51,23.9,false);t.delay=9;
        });
        t.run(()->{
            path(HATCH);
            tap(FAN,X,51,Z,true);
            check(post(FAN).getCompound("air").getInt("cells")==remaining,"metered tank before pulse "+remaining);
            press(SettingDial.FUNCTION+1,19);t.p.closeContainer();
            if(!second)look(X,51,Z,-.33,53.35,24.38);
        });
        t.run(()->{
            int left=post(FAN).getCompound("air").getInt("cells");
            check(left>0 && left<remaining && (t.node(FAN).dial()&1<<17)!=0 &&
                (t.node(MOUTH).dial()&1<<17)!=0,"physical duct flow beside the machines "+left);
            remaining=left;active(second);grip(false);
            if(!second){look(X,51,Z,-.33,53.35,24.38);shot="ice-smoke";}
        });
        t.run(()->{
            path(HATCH);
            frozen=solder();stored=charge();stopped();
            look(1.94,51,22.34,1.96,52.46,25.55);t.delay=8;
        });
        t.run(()->{shot=second?"ice-flush-charge":"ice-flush";t.delay=8;});
        for(int i=0;i<16;i++)t.run(()->{stopped();t.delay=0;});
        if(!second){
            t.run(()->{
                tap(VALVE,-5.5,51,19.5,true);
                check(data(VALVE).getInt("brew")==4 && data(VALVE).getInt("packets")==2 &&
                    t.node(VALVE).localRate()>0,"powered, stocked spare diffuser");
                press(StationMenu.PUFF,39);t.p.closeContainer();
            });
            t.run(()->{
                stopped();
                check(post(VALVE).getInt("stock")==2 && data(VALVE).getInt("packets")==2 &&
                    (t.node(VALVE).dial()&4)==0,"manual release blocked before debit during the wash");
                pass("stocked spare valve remained shut for the entire release interval");
            });
        }
        t.run(()->{
            tap(HANDLE,X,51,Z,true);
            check(t.p.containerMenu instanceof StationMenu,"read the wash indicator");
            t.delay=22;
        });
        t.run(()->{
            var tank=post(FAN).getCompound("air");
            check(reading.getBoolean("washing") && reading.getBoolean("washed") &&
                reading.getInt("washFans")==1 && reading.getInt("washTurns")==1 && reading.getInt("washClosed")==1,
                "owner can verify extraction and closed valve "+reading);
            check(tank.getInt("cells")==remaining && tank.getInt("filter")==384-(96-remaining),
                "actual filtration "+tank+" unspent "+remaining);
            stopped();
            pass((second?"charger":"bench")+" powered alone, manual cut, paid exhaust, three independent lights, held "+
                frozen+" FE of solder work and "+stored+" FE in the actual pack");
            if(!second)shot="ui-ice-purge";
        });
        t.run(()->{t.p.closeContainer();grip(true);});
        t.run(()->{
            branch(false,false);
            check(solder()==frozen && charge()==stored,"reset is not a restart");
            priority(second?DOCK:BENCH,false);
        });
        if(!second)t.run(()->{branch(false,false);priority(DOCK,true);});
        t.run(()->{
            branch(false,false);
            // Centre toggle on the standard board, in its lowered position.
            var upper=BREAK.getCenter().add(0,(4.65-8)/16,-.5+.43/16);
            click(BREAK,X,51,Z,upper,false);t.delay=27;
        });
        t.run(()->{
            branch(true,false);
            check(solder()==frozen,"the unused bench did not restart");
            if(second)check(charge()==stored,"both jobs now preserve reserve");
            else active(true);
            t.delay=12;
        });
    }
    private void air(){
        t.run(()->{
            check(solder()==0 && charge()==0 && job(BENCH).getBoolean("keepReserve") &&
                job(DOCK).getBoolean("keepReserve"),"ready, both machines preserve reserve");
            remaining=96;
            priority(BENCH,true);t.delay=42;
        });
        picture("ice-priority",1.94,51,22.34,1.96,52.46,25.55);
        round(false);
        picture("ice-priority-charge",1.94,51,22.34,1.96,52.46,25.55);
        round(true);
        t.run(()->{branch(true,false);lightingSwitch(true);});
        t.run(()->{
            reduced();backup=data(STORE).getInt("fe");
            tap(CRANK,5.56,51,28.5,false);
            check(data(CRANK).getInt("fe")>0,"manual top-up beside the exit ladder");
            t.delay=3;
        });
        t.run(()->{
            reduced();int gain=data(STORE).getInt("fe")-backup;
            check(gain>0,"dynamo pays the lintel and increases stored FE "+gain);
            pass("one real stroke kept the lintel lit and added "+gain+" FE to the independent battery");
            lightingSwitch(false);
        });
        t.run(()->{
            branch(true,false);
            tap(STORE,5.65,51,27.5,true);
            check(t.p.containerMenu instanceof PowerMenu,"unobstructed reserve battery");
            t.p.closeContainer();
            pass("a deliberate restart with changed priorities, two flushes, manual recharge on the independent line");
        });
        picture("ice-backup",6.56,51,27.61,4.43,53.38,28.04);
    }
    private void cartridge(){
        tap(CRATE,4.35,61,14.5,false);
        var menu=t.p.containerMenu;
        check(menu instanceof ChestMenu && menu.stillValid(t.p),"open the real supplies barrel");
        int found=-1;
        for(int i=0;i<27;i++)if(Part.CASSETTE.clean(menu.getSlot(i).getItem())){found=i;break;}
        check(found>=0 && t.p.getMainHandItem().isEmpty(),"cassette on the shelf");
        menu.clicked(found,slot,ClickType.SWAP,t.p);
        check(Part.CASSETTE.clean(t.p.getMainHandItem()),"take one cassette");
        t.p.closeContainer();
    }
    private int walls(){
        int n=0;
        for(var p:BlockPos.betweenClosed(at(-7,61,10),at(7,66,20)))
            if(!t.w.isEmptyBlock(p))n++;
        return n;
    }
    private int standing,workshop;
    private int neighbour(){
        var motor=t.node(at(-9,64,8));
        int dial=motor.dial();
        check(motor.type()==PowerType.BLOWER && motor.localRate()==0 && (dial&1<<19)!=0 &&
            (dial&4)!=0 && ((dial>>>4)&127)>0,"neighbouring Create workshop under real shaft power "+dial);
        return (dial>>>4)&255;
    }
    void alarm(){
        t.run(()->{cartridge();t.delay=12;});
        t.run(()->{
            standing=walls();workshop=neighbour();
            tap(SEAL,5.5,61,14.65,false);
            check(t.p.containerMenu instanceof StationMenu && t.p.getMainHandItem().isEmpty(),"insert the cassette");
            t.delay=28;
        });
        t.run(()->{
            check(reading.getInt("stage")==4 && reading.getBoolean("manual") && reading.getInt("guides")>=3 &&
                reading.getInt("walls")>100 && reading.getBoolean("horn"),"signed house and actual emergency branch "+reading);
            press(StationMenu.CENSUS,12);
        });
        t.run(()->{
            check(reading.getBoolean("released") && reading.getBoolean("current"),"under real load "+reading);
            press(StationMenu.ACCEPT,22);started=t.w.getGameTime();
        });
        t.run(()->{
            check(reading.getInt("stage")==2 && reading.getInt("seconds")>=42,"notice "+reading);
            int step=0;
            for(int z=12;z>=10;z--){
                var lamp=t.node(at(3,61,z));
                check(lamp.evacuation()==1 && lamp.evacuationStep()>step,"guide at "+z+" phase "+lamp.evacuationStep());
                step=lamp.evacuationStep();
            }
            t.p.closeContainer();look(4.7,61,13.55,3.7,61.8,10.7);t.delay=10;
        });
        t.run(()->{
            if(ReelTrial.started){ReelTrial.mark="escape";t.delay=66;}
            else shot="ice-route";
        });
        t.run(()->{
            if(ReelTrial.started)ReelTrial.mark="open";
            tap(EXIT,4.5,61,12.7,false);t.delay=18;
        });
        t.run(()->{
            path(EXIT);
            pass("three successive lamp taps on the installed line, hand door to the street, full standing clearance");
            if(ReelTrial.started){look(4.5,61,12.7,4.5,62.4,8);ReelTrial.forward=true;ReelTrial.mark="out";t.delay=24;}
            else {look(4.5,61,8.5,4.5,62.15,11);t.delay=12;}
        });
        t.run(()->{
            if(ReelTrial.started){
                ReelTrial.forward=false;
                System.out.println("FROSTBASES EXIT at "+t.p.position());
                check(t.p.getZ()<10,"walked through the gate");
                ReelTrial.mark="gate";look(4.5,61,8.5,4.5,62.15,11);t.delay=67;
            }else shot="ice-open";
        });
        t.run(()->{
            for(int x=2;x>=-5;x--){
                var stair=at(x,64-x,28);
                check(t.w.getBlockState(stair).getBlock() instanceof net.minecraft.world.level.block.StairBlock &&
                    t.w.noCollision(t.p,new AABB(stair.above()).expandTowards(0,1.1,0).deflate(.14,.002,.14)),
                    "continuous hill stair "+stair);
            }
            if(ReelTrial.started)ReelTrial.mark="before";
            t.view(140.52,71.5,26.49,144.25,63.85,16.9);
            check(t.w.noCollision(t.p,t.p.getBoundingBox()) && !t.w.noCollision(t.p,t.p.getBoundingBox().move(0,-.0625,0)),"real observation platform");
            t.delay=(int)Math.max(0,started+850-t.w.getGameTime());
        });
        t.run(()->{
            check(t.w.getBlockEntity(SEAL) instanceof PowerNode && t.p.isAlive(),"standing before ignition");
            if(ReelTrial.started)ReelTrial.mark="overlook";else shot="ice-overlook";
            t.delay=(int)Math.max(0,started+1130-t.w.getGameTime());
        });
        t.run(()->{
            check(t.p.isAlive() && !t.p.isSpectator() && !t.p.isCreative(),"survived at the overlook");
            check(!(t.w.getBlockEntity(SEAL) instanceof PowerNode) && standing-walls()>150,
                "signed structure was removed "+standing+" -> "+walls());
            check(t.w.getBlockEntity(BOX)!=null && t.node(HUB).type()==PowerType.SLUICE &&
                t.node(LIGHT).localRate()==2 && waterCount()==0,"vault and independent lower gallery survive");
            check(neighbour()==workshop,"neighbour kept the same drive speed and direction");
            pass("independent Create workshop still turns while the signed bunker lies in ruins");
            if(ReelTrial.started){ReelTrial.mark="after";t.delay=42;}else shot="ice-after";
        });
        if("clip13".equals(System.getProperty("frostbases.check"))){
            t.run(()->{look(4.45,61,7.44,4.4,62.15,15);ReelTrial.mark="back";t.delay=64;});
        }else picture("ice-street",4.45,61,7.44,4.4,62.15,15);
        t.run(()->{
            look(4.5,61,7.5,4.5,62,13);
            check(t.p.isAlive(),"survived the return to the street");
            clearedRoute();
            pass("full warning without clock skips, survived on the hill, safe and lower gallery retained");
        });
    }
}
