package shelterchecks;

import static shelterchecks.PowerTrial.*;
import frostbases.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.minecraft.world.InteractionHand;

/** Only used on disposable prebuilt Yard 13 or Field 14. Live shots use
 * actual equipment. Chapters prefixed booth- show the field's own viewer. */
final class ReelTrial {
    record Move(long start,double duration,float yaw,float pitch){}
    static volatile boolean started,stop,done,forward,left,right,shield,hands;
    static volatile boolean back,jump;
    static volatile double stopZ=-1e9;
    static volatile String mark="";
    static volatile Move pan;
    static volatile boolean sawLid,sawClose;
    final PowerTrial t;
    final FirstVisit tour;
    private void cut(String name){mark=name;pan=null;}
    private void spin(String name,float yaw,float pitch,int duration){
        cut(name);
        pan=new Move(System.nanoTime(),duration*50_000_000.0,yaw,pitch);
        t.delay=duration;
    }
    private void still(String name,int delay){cut(name);t.delay=delay;}
    private void camera(double x,double y,double z,double tx,double ty,double tz) {
        t.view(x,y,z,tx,ty,tz);
        t.delay=9;
    }
    private void study(String id,int length,float pan,float pitch,double x,double y,double z,double tx,double ty,double tz){
        t.run(()->camera(x,y,z,tx,ty,tz));
        t.run(()->spin(id,pan,pitch,length));
    }
    ReelTrial(PowerTrial t){this.t=t;tour=new FirstVisit(t);}
    static void schedule(PowerTrial t){
        var r=new ReelTrial(t);
        t.run(()->{
            t.select(0);
            check(t.p.getMainHandItem().isEmpty() && !t.p.isSpectator() && !t.p.isCreative(),"survival");
            t.delay=100;
        });
        t.run(()->{mark="preroll";started=true;t.delay=36;});
        switch(System.getProperty("frostbases.reel","")){
            case "street"->r.street();
            case "labs"->r.labs();
            case "mill"->r.mill();
            case "end"->r.end();
            case "trap"->r.lowerWay();
            case "pole"->r.polar();
            case "field"->r.field();
            default->throw new IllegalArgumentException("named scene required");
        }
        t.run(()->{r.cut("end");stop=true;t.delay=45;});
        t.run(()->{check(done && t.p.isAlive(),"finished film");pass("survival reel complete");});
    }
    private void booth(String id,int length){
        t.run(()->{cut("booth-"+id);shot="show14-"+id+"-"+length;t.delay=9;});
    }
    private void field(){
        study("lineup",96,18,-2,144.5,61,-38.12,144.5,61.93,-31.5);
        study("polar",64,7,-9,149.13,61,-33.5,148.5,62,-31.5);
        study("staff",77,-8,12,145.21,61,-33.5,144.5,62,-31.5);
        study("office",67,8,-11,141.17,61,-33.5,140.5,62,-31.5);
        t.run(()->camera(140.55,61,-33.81,140.5,61.7,-31.5));
        t.run(()->still("button",16));
        t.run(()->{prop(new BlockPos(140,61,-32));still("hat",91);});
        study("lathe",55,8,-4,166.34,61,-42.08,166,61.58,-39.55);
        t.run(()->camera(162.25,61,-34.2,162,61.61,-31.6));
        t.run(()->still("capacitor",16));
        t.run(()->{prop(new BlockPos(162,61,-32));still("escape",96);});
        study("lenses",63,18,3,103.5,61,6.17,103.5,61.5,.5);
        study("eye",54,-7,4,96.22,61,2.38,96.5,61.56,.5);
        study("sign",58,7,-4,108.23,61,2.38,108.5,61.56,.5);
        study("assembly",70,12,-4,103.5,61,-24.63,103.5,61.62,-17.5);
        study("press",57,10,-7,129,61,-2,125,62.15,-6);
        study("weapons",59,-9,4,138.5,61,14.4,138.5,62,21);
        study("battery",58,8,2,122,61,-50.21,122,62,-47.47);
        // Silent-resource variant of the field. Only standard mechanical
        // sounds from the mod are heard. Never open a personal recording.
        booth("moon",78);
        booth("gnome",80);
        booth("clockwork",83);
        booth("drum",110);
        booth("paper",71);
        booth("reel",72);
        booth("branches",74);
        booth("pit",78);
        booth("barrel",58);
        booth("snow",64);
        booth("turbo",68);
        booth("spring",87);
        study("finish",77,-8,-4,143.84,61,-38.4,144.5,61.82,-31.5);
    }
    private void click(int after){
        pointer=true;
        tap=true;
        t.delay=after;
    }
    private boolean dodged;
    private void street(){
        t.run(()->spin("yard",9,2,106));
        t.run(()->{cut("steps");forward=true;t.delay=29;});
        t.run(()->{forward=false;t.delay=12;});
        study("front",75,-10,8,143.45,61,-4.75,138.9,63.9,3.8);
        t.run(()->camera(138.47,61,.05,138.5,62.09,2.26));
        t.run(()->still("owner",23));
        t.run(()->{hands=true;click(13);});
        t.run(()->{
            pointer=false;hands=false;
            check(tour.open(tour.entry) && !tour.marked() && !tour.bell() && retracted(),"owner quiet and open");
            forward=true;t.delay=17;
        });
        t.run(()->{forward=false;t.delay=7;});
        t.run(()->{
            System.out.println("FROSTBASES OWNER reached "+t.p.position());
            check(tour.rounds()==4 && t.p.getZ()>2.2,"no owner shot");
            spin("inside",14,18,63);
        });
        study("steel",65,-10,-6,138.45,61,4.84,138.5,61.64,7.4);
        study("trigger",63,8,-3,139.54,61,5.91,138.53,61.74,7.42);
        t.run(()->camera(138.47,61,.05,138.5,62.09,2.26));
        t.run(()->tour.door(tour.entry));
        t.run(()->{
            check(!tour.open(tour.entry) && !retracted(),"reclose");
            t.badge(true);
            var kit=t.p.getInventory();
            check(kit.getItem(19).is(Items.SHIELD),"equipment");
            t.hand(kit.removeItemNoUpdate(19));
            pass("changed to guest with the yard token");
            t.delay=14;
        });
        t.run(()->still("knock",26));
        t.run(()->click(4));
        t.run(()->{
            pointer=false;
            check(tour.open(tour.entry) && tour.marked() && tour.bell() && retracted(),"guest triggers bell");
            t.view(138.55,61,.33,139.33,62.79,1.96);
            still("alarm",5);
        });
        t.run(()->{
            t.view(138.50,61,3.18,137.16,61.76,7.6);
            hands=true;shield=true;
            still("block",12);
        });
        t.run(()->{
            System.out.println("FROSTBASES BRACE "+t.p.isBlocking()+" phase "+(t.node(tour.a.gun).dial()>>7&7));
            t.delay=30;
        });
        t.run(()->{
            System.out.println("FROSTBASES BLOCK remaining "+tour.rounds()+" wear "+t.p.getMainHandItem().getDamageValue()+" health "+t.p.getHealth());
            shield=false;hands=false;t.delay=9;
        });
        t.run(()->{
            cut("watch");
            t.view(138.48,61,3.47,138.52,61.76,7.6);
        });
        // React to the actual latch rather than a guessed moment after a cut.
        for(int i=0;i<115;i++)t.run(()->{
            t.delay=0;
            if(!dodged && (t.node(tour.a.gun).dial()>>7&7)==2){
                cut("step-out");left=true;dodged=true;t.delay=8;
            }else if(left)left=false;
        });
        t.run(()->{left=false;t.delay=9;});
        t.run(()->{
            check(dodged && t.p.getHealth()==20 && t.p.getX()>139 && t.p.getMainHandItem().getDamageValue()>0,"survival rush");
            System.out.println("FROSTBASES SIDESTEP reached "+t.p.position()+" hp "+t.p.getHealth()+" rounds "+tour.rounds());
            t.p.getInventory().setItem(19,t.p.getInventory().removeItemNoUpdate(0));
            t.p.inventoryMenu.broadcastChanges();
            t.view(137.35,61,3.64,138.13,61.52,6.52);
            t.badge(false);
            pass("back to owner with the same token");t.delay=17;
        });
        study("tray",83,10,6,139.2,61,8.48,138.36,61.51,7.44);
        study("stall",85,9,-7,144.97,61,-2.61,149.5,63.2,2.4);
    }
    private boolean retracted(){
        return t.w.getBlockState(tour.seal).toString().contains("retracted=true");
    }
    private void prop(BlockPos at){
        var be=t.w.getBlockEntity(at);var cap=InatorButton.fitting(be);
        var eye=t.p.getEyePosition();
        var tip=Vec3.atLowerCornerOf(at).add(1-cap.x()/16,cap.y()/16,(cap.z()-1.89*cap.size())/16);
        var pos=eye.lerp(tip,(at.getZ()-eye.z)/(tip.z-eye.z));
        var h=new BlockHitResult(pos,Direction.NORTH,at,false);
        check(InatorButton.pointsAt(be,eye,h),"cap alignment");
        t.p.gameMode.useItemOn(t.p,t.w,ItemStack.EMPTY,InteractionHand.MAIN_HAND,h);
        check(t.p.containerMenu==t.p.inventoryMenu,"prop click");
    }
    private void labs(){
        study("gru",77,11,-11,126.6,61,-8.75,121.45,66.12,-18.6);
        study("tall",81,-9,-8,138.42,61,-10.22,140.5,65.35,-17.35);
        study("workshop",66,15,4,120.7,61,-20.56,121.38,62.5,-25.5);
        study("control",80,9,-3,122.46,61,-26.44,122.43,62.33,-24.4);
        var caseAt=new BlockPos(120,61,-25);
        t.run(()->camera(120.21,61,-27.25,120.04,62.05,-24.6));
        t.run(()->still("vault",26));
        t.run(()->{click(11);});
        t.run(()->{
            pointer=false;
            check(t.w.getBlockEntity(caseAt) instanceof Node n && !n.open() &&
                t.p.containerMenu==t.p.inventoryMenu,"unbound shell only");
            spin("swing",8,5,74);
        });
        t.run(()->{
            check(sawLid && sawClose && t.p.containerMenu==t.p.inventoryMenu,"real client saw the dry run without storage");
            pass("installer tested two empty doors, no inventory opened");
        });
        var button=new BlockPos(123,62,-32);
        var horn=new BlockPos(116,62,-22);
        t.run(()->camera(122.51,61,-30.13,122.55,62.34,-31.32));
        t.run(()->still("make",20));
        t.run(()->{tour.lever(button);t.delay=105;});
        t.run(()->{
            var box=(net.minecraft.world.Container)t.w.getBlockEntity(button.below().west(2));
            check(Part.BOARD.is(box.getItem(0)),"boards");
            tour.lever(button);
        });
        t.run(()->camera(118.65,61,-21.03,116.39,62.54,-21.19));
        t.run(()->still("bell",16));
        t.run(()->tour.lever(horn.south()));
        t.run(()->{
            check((t.node(horn).dial()&4)!=0,"audible lever");
            t.view(118.31,61,-21.12,116.35,62.57,-21.67);spin("horn",7,1,86);
        });
        t.run(()->tour.lever(horn.south()));
        study("work",64,11,-5,118.9,61,-26.4,117.5,61.76,-28.9);
        study("dash",69,-12,6,140.55,61,-20.62,141.37,62.21,-25.54);
        study("twin",86,10,11,142.17,61,-26.33,140.78,62,-29.25);
        study("office",81,13,16,142.53,61,-27.5,142.51,61.98,-24.6);
        t.run(()->camera(142.47,61,-26.33,142.5,61.5,-24.57));
        t.run(()->still("lid",24));
        t.run(()->{prop(new BlockPos(142,61,-25));still("hat",104);});
        t.run(()->camera(141.51,61,-27.35,140.5,62.17,-24.5));
        t.run(()->still("drawer",19));
        t.run(()->{prop(new BlockPos(140,61,-25));still("flag",90);});
        // Real release from the cold-drinks counter; the serving bell is not an actuator.
        var tapAt=new BlockPos(146,62,-32);
        t.run(()->camera(144.58,61,-30.21,146.17,62.51,-31.31));
        t.run(()->still("frost",26));
        t.run(()->{
            check(t.node(tapAt).dial()>>>23==6,"filled cold dispenser");
            tour.r.tap(tour.r.pick(tapAt,new Vec3(-.327,.0125,.184375)));t.delay=7;
        });
        t.run(()->{
            t.view(142.36,61,-30.41,145.11,62.43,-31.44);
            spin("cold",9,2,73);
        });
        t.run(()->check(t.node(tapAt).dial()>>>23==5,"one serving"));
    }
    private void reverse(){
        var pos=tour.reverse;
        var centre=t.w.getBlockState(pos).getShape(t.w,pos).bounds().getCenter();
        tour.r.tap(tour.r.pick(pos,centre.subtract(.5,.5,.5)));
    }
    private int air(){
        return t.node(tour.a.drive).saveWithoutMetadata(t.w.registryAccess())
                .getCompound("post").getCompound("air").getInt("cells");
    }
    private int airBefore;
    private void mill(){
        study("press",80,9,-12,135.62,61,8.52,134.24,62.59,6.43);
        t.run(()->camera(134.82,61,3.27,135.52,62.02,4.67));
        t.run(()->still("fence",18));
        t.run(()->{tour.door(tour.guardDoor);t.delay=30;});
        t.run(()->{
            check(t.rpm(tour.press)==0 && Math.abs(t.rpm(tour.fan))==64,"press interlock");
            tour.door(tour.guardDoor);t.delay=24;
        });
        study("gear",79,12,-7,133.42,61,6.42,134.47,63.81,8.31);
        t.run(()->camera(134.58,61,8.23,133.54,63.68,8.52));
        t.run(()->{
            if((t.node(tour.a.drive).dial()&2048)==0)reverse();
            still("release",24);
        });
        t.run(()->{
            var at=tour.a.drive;
            check((t.node(at).dial()&2048)!=0,"supply at motor");
            t.view(135.44,61,7.36,135.45,64.4,8.4);
            t.p.setShiftKeyDown(true);
            try{tour.r.tap(tour.r.pick(at,new Vec3(0,-.17,-.35)));}
            finally{t.p.setShiftKeyDown(false);}
            check(t.p.containerMenu instanceof StationMenu,"physical blower");
            airBefore=air();t.delay=7;
        });
        t.run(()->{
            check(t.p.containerMenu.clickMenuButton(t.p,SettingDial.FUNCTION+1),"metered injection");
            t.p.closeContainer();
            t.view(138.65,61,4.42,139.43,64.10,7.4);still("smoke",56);
        });
        t.run(()->{
            check(air()<airBefore,"discharged "+air());
            t.view(134.58,61,8.23,133.54,63.68,8.52);
            still("switch",17);
        });
        t.run(()->{hands=true;click(18);});
        t.run(()->{
            pointer=false;hands=false;
            check((t.node(tour.a.drive).dial()&2048)==0 && t.rpm(tour.press)!=0,"reverse");
            t.view(138.65,61,4.42,139.43,64.10,7.4);still("suction",81);
        });
        study("walk",58,-16,3,138.16,61,3.96,138.87,61.92,7.7);
        study("handle",58,-11,5,133.25,61,6.38,134.75,63.25,5.78);
    }
    // Each slate begins at the real mixer's current sample. Feet, hand,
    // doors and reactions between slates are the ordinary survival client.
    private void lowerWay(){
        var run=new AisleTrial(t);
        study("walkway",83,-12,-6,155.44,61,35.65,157.31,62.94,29.31);
        study("shaft",56,6,36,157.44,61,28.46,157.51,57.22,29.51);
        t.run(()->camera(157.49,51,29.38,157.51,52.13,27.04));
        t.run(()->still("intake",24));
        t.run(()->{hands=true;click(16);});
        t.run(()->{
            hands=pointer=false;
            check(t.w.getBlockState(new BlockPos(157,51,27)).getValue(BlockStateProperties.OPEN),"opened lower door");
            camera(157.5,51,26.78,157.5,50.57,22.72);
        });
        t.run(()->{still("foreman",12);});
        t.run(()->{forward=true;stopZ=20.96;t.delay=49;});
        t.run(()->{
            forward=false;
            check(t.p.getY()>50.96 && t.p.getZ()<21.32 && run.stock()==8,"owner passed leaves");
            t.badge(true);
            camera(157.52,51,26.94,157.52,51,24.13);
        });
        t.run(()->still("splash",18));
        t.run(()->{forward=true;stopZ=24.38;t.delay=25;});
        t.run(()->{
            forward=false;
            check(run.stock()==7,"one real burst");
            // Look at the first two actual marks by the boots. Looking at the
            // nozzle hides both of them under the lower edge at 16:9.
            camera(t.p.getX(),51,t.p.getZ(),157.48,50.98,t.p.getZ()+.51);
        });
        t.run(()->spin("soles",-6,5,61));
        study("basin",49,-12,7,157.67,51,23.64,159.34,50.95,24.59);
        t.run(()->{cut("wash");t.view(159.5,50.18,24.5,157.26,51.45,25.2);t.delay=35;});
        t.run(()->{
            check(t.p.isInWaterOrBubble(),"real wash");
            camera(157.5,51,23.58,157.5,50.72,21.86);
        });
        t.run(()->still("slats",38));
        t.run(()->{forward=true;stopZ=22.51;t.delay=43;});
        t.run(()->{
            forward=false;
            check(t.p.getY()<48,"fell into service vault");
            camera(157.52,47,22.58,158.36,49.05,20.13);
        });
        t.run(()->spin("under",-12,-13,40));
        study("shut",39,5,-11,157.44,47,20.57,157.45,51.65,22.2);
        t.run(()->camera(157.47,51,20.57,157.55,52.05,18.3));
        t.run(()->still("gate",21));
        t.run(()->{cut("bars");t.view(157.49,51,19.77,157.945,51.57,18.58);t.delay=35;});
        t.run(()->{
            run.expect(AisleTrial.bars,TrapGeometry.DOWN);
            hands=pointer=tap=useHeld=shield=true;t.delay=26;
        });
        t.run(()->{hands=pointer=tap=useHeld=shield=false;t.delay=15;});
        t.run(()->{
            run.expect(AisleTrial.bars,TrapGeometry.REST);
            camera(157.59,51,17.1,156.71,51.54,15.51);
        });
        t.run(()->spin("flank",-5,6,47));
        t.run(()->{cut("recoil");t.view(157.49,51,15.52,156.85,51.38,15.44);t.delay=40;});
        t.run(()->{
            check(t.p.getY()<50.1 && t.p.getX()>158.33,"actual ram off the beam");
            camera(t.p.getX(),49,t.p.getZ(),156.8,51.76,15.5);
        });
        t.run(()->spin("pit",10,-5,37));
        study("grate",52,4,7,157.5,51,12.88,157.5,50.97,11.44);
        t.run(()->{cut("touch");t.view(157.5,51,11.92,157.5,51.19,11.66);t.delay=37;});
        study("bend",49,10,3,157.49,51,10.45,154.84,52.13,9.95);
        study("try",51,23,3,157.56,51,24,157.29,51,21.27);
        t.run(()->{cut("evade");t.view(157.5,51,22.94,157.5,51.11,21.51);t.delay=3;});
        t.run(()->{run.expect(AisleTrial.first,TrapGeometry.WIND_UP);back=true;t.delay=6;});
        t.run(()->{back=false;t.delay=42;});
        t.run(()->{
            check(t.p.getZ()>23.32 && t.p.getY()>50.95,"withdrew in time");
            camera(157.51,51,16.76,157.5,50.72,14.61);
        });
        t.run(()->still("wait",21));
        t.run(()->{cut("lure");t.view(157.5,51,16.16,157.5,51.16,14.17);t.delay=4;});
        t.run(()->{run.expect(AisleTrial.plate,TrapGeometry.WIND_UP);back=true;t.delay=3;});
        t.run(()->{back=false;t.delay=30;});
        t.run(()->{
            check(t.p.getX()<157.63 && t.p.getY()>50.95 && t.p.getZ()>16.36,"missed physical shove");
            camera(157.5,51,12.82,157.5,51.04,11.14);
        });
        t.run(()->{still("spring",26);});
        t.run(()->{cut("skip");t.view(157.5,51,12.126,157.5,51.07,11.44);t.delay=3;});
        t.run(()->{
            run.expect(AisleTrial.teeth,TrapGeometry.WIND_UP);
            stopZ=10.63;forward=jump=true;t.delay=3;
        });
        t.run(()->{jump=false;t.delay=20;});
        t.run(()->{
            forward=false;
            check(t.p.getZ()<11,"beyond the live threshold");
            camera(159.97,51,24.47,160.29,51.86,21.87);
        });
        t.run(()->spin("bypass",22,0,55));
        study("collar",62,-7,11,159.49,51,22.93,161.4,52.07,22.78);
        t.run(()->{
            camera(159.49,51,22.89,161.36,51.51,22.89);
            t.hand(Part.CUTTERS.stack());hands=true;
        });
        t.run(()->still("handle",10));
        t.run(()->{pointer=tap=useHeld=shield=true;t.delay=71;});
        t.run(()->{
            pointer=tap=useHeld=shield=false;
            check(t.p.getMainHandItem().getDamageValue()==4,"cut exposed bypass as raider");t.delay=19;
        });
        t.run(()->{
            hands=false;t.hand(ItemStack.EMPTY);
            check((t.node(AisleTrial.first).dial()&2)==0,"power gone");
            camera(157.5,51,23.66,157.5,50.97,20.87);
        });
        t.run(()->{still("cross",8);});
        t.run(()->{forward=true;stopZ=20.37;t.delay=32;});
        t.run(()->{
            forward=false;
            check(t.p.getY()>50.96 && t.p.getZ()<20.65,"unpowered planks underfoot");
            camera(153.5,51,10.17,153.5,53.79,13.3);
        });
        t.run(()->{still("escape",15);});
        t.run(()->{forward=true;stopZ=-1e9;t.delay=35;});
        t.run(()->{forward=false;t.delay=4;});
        t.run(()->{
            var at=t.p.position();
            check(at.y>=55.99 && at.z>=15.1,"stairs "+at);
            camera(at.x,at.y,at.z,150.46,57.52,15.14);
        });
        t.run(()->still("well",25));
        t.run(()->{forward=true;t.delay=18;});
        t.run(()->{forward=false;t.delay=5;});
        t.run(()->{
            var at=t.p.position();
            check(at.x<151 && at.y>=55.98,"ladder "+at);
            camera(at.x,at.y,at.z,150.48,60.94,15.59);
        });
        t.run(()->still("cover",19));
        t.run(()->{hands=true;click(17);});
        t.run(()->{
            pointer=hands=false;
            check(t.w.getBlockState(new BlockPos(150,60,15)).getValue(BlockStateProperties.OPEN),"opened lid");
            var at=t.p.position();
            t.view(at.x,at.y,at.z,at.x,62,16.9);t.delay=5;
        });
        t.run(()->{still("rungs",5);});
        t.run(()->{forward=jump=true;t.delay=40;});
        t.run(()->{jump=false;t.delay=10;});
        // Look only after landing. The open lid's top edge is three pixels wide.
        t.run(()->{forward=false;t.delay=13;});
        t.run(()->{
            var at=t.p.position();
            check(t.p.onGround() && at.y>=60.96 && at.z>=16.20,"through the ceiling "+at);
            t.view(at.x,at.y,at.z,150.48,61.0,15.91);t.delay=8;
        });
        t.run(()->still("returnlid",15));
        t.run(()->{hands=true;click(17);});
        t.run(()->{
            hands=pointer=false;
            check(!t.w.getBlockState(new BlockPos(150,60,15)).getValue(BlockStateProperties.OPEN),"closed behind the guest");
        });
        t.run(()->camera(150.55,61,15.48,150.41,61.76,17.75));
        t.run(()->spin("strongroom",10,-8,92));
    }
    // The first shots are from the existing checkpoint. The final row is
    // the same daylight installation as PolarTrial, without the UI.
    private void polar(){
        var outside=new BlockPos(144,61,10);
        var inside=new BlockPos(144,61,14);
        t.run(()->camera(144.5,61,7.65,144.5,62.11,10.47));
        t.run(()->still("return",37));
        t.run(()->{hands=true;click(33);});
        t.run(()->{
            hands=pointer=false;check(GateBlock.open(t.w.getBlockState(outside)),"power on at the airlock");
            camera(144.5,61,11.76,144.5,62,14.49);
        });
        t.run(()->still("entry",22));
        t.run(()->{hands=true;click(28);});
        t.run(()->{
            hands=pointer=false;check(GateBlock.open(t.w.getBlockState(inside)),"crossing the vestibule");
            camera(144.5,61,15.92,144.5,62.05,14.42);
        });
        t.run(()->still("departure",94));
        t.run(()->check(!GateBlock.open(t.w.getBlockState(inside)),"closed behind the owner"));
        var s=PolarTrial.install(t);
        var motor=s.base.east(3);var safe=s.base.east();var door=s.base.west(6);
        t.run(()->camera(169.5,77,47.65,169.5,77.5,50.5));
        t.run(()->still("coldstart",35));
        t.run(()->{s.start(motor);t.delay=60;});
        t.run(()->check(t.node(motor).moving(),"real coal start"));
        study("lineup",98,-12,-1,164.12,77,45.55,166.56,77.97,50.43);
        study("motor",72,12,10,168.13,77,48.34,169,77.57,50.35);
        study("service",57,10,-10,167.97,77,52.89,169.06,77.64,50.6);
        study("desk",71,10,3,163.81,77,48.32,164.46,78.07,50.46);
        study("instrument",56,-7,7,164.38,77,49.05,164.46,78.27,50.41);
        t.run(()->camera(165.72,77,48,167.04,77.96,50.4));
        t.run(()->still("bolts",23));
        t.run(()->{t.use(safe);t.delay=57;});
        t.run(()->check(t.p.containerMenu==t.p.inventoryMenu,"unbound vault movement"));
        t.run(()->camera(159.91,77,48.47,160.51,78.02,50.5));
        t.run(()->still("frontleaf",23));
        t.run(()->{click(21);});
        t.run(()->{
            pointer=false;
            check(GateBlock.open(t.w.getBlockState(door)),"energized lock");
            camera(160.97,77,52.77,160.51,77.96,50.45);
        });
        t.run(()->still("rearleaf",105));
        t.run(()->check(!GateBlock.open(t.w.getBlockState(door)),"latched"));
        study("turbo",65,-10,-9,172.17,77,48.08,173,77.71,50.37);
        t.run(()->camera(169.5,77,47.65,169.5,77.5,50.5));
        t.run(()->still("shutdown",25));
        t.run(()->{
            t.p.setShiftKeyDown(true);
            try{t.use(motor);}finally{t.p.setShiftKeyDown(false);}
            check(t.p.containerMenu instanceof PowerMenu && t.p.containerMenu.clickMenuButton(t.p,0),"stop switch");
            t.p.closeContainer();t.delay=58;
        });
        t.run(()->check(!t.node(motor).moving(),"quiet motor"));
        study("nightwatch",69,8,2,169.12,77,45.38,166.55,77.87,50.42);
    }
    private void end(){
        new IceTrial(t).alarm();
    }
}
