package shelterchecks;

import frostbases.*;
import static shelterchecks.PowerTrial.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import static frostbases.TrapGeometry.*;

/** A second physical entrance on the practice copy, finishing by the original safe.
 * Touching the controls here sends the same requests as an ordinary player. */
final class AisleTrial {
    final PowerTrial t;
    final ReleaseTrial r;
    static final BlockPos ink=new BlockPos(156,51,25), first=new BlockPos(157,50,22), second=first.north(),
        bars=new BlockPos(157,51,18),plate=new BlockPos(156,51,15),teeth=new BlockPos(157,51,11),
        battery=new BlockPos(161,51,21), joint=battery.south();
    static final Vec3 tread=new Vec3(0,.445,0), sill=new Vec3(0,-.478,0), edge=new Vec3(.463,0,0);
    static volatile boolean up,back,jump,dash,pull;
    static volatile double stopAt;
    AisleTrial(PowerTrial t){this.t=t;r=new ReleaseTrial(t);}
    void look(double z,BlockPos at){
        t.view(157.5,51,z,at.getX()+.5,at.getY()+.5,at.getZ()+.5);
    }
    void install(BlockPos root,Direction side,String kit,boolean follow){
        var at=root.relative(side.getOpposite());
        var point=side==Direction.UP?new Vec3(0,.462,0):
            new Vec3(.473,root.getY()==50?.375:-.468,0);
        if(!follow)t.hand(t.kit(kit));
        check(t.p.getMainHandItem().getCount()==(root==second?2:1),"supplied kit "+kit);
        t.p.setShiftKeyDown(true);
        try{
            var hit=r.pick(at,point);
            check(hit.getDirection()==side,"real mounting surface "+root+" "+hit.getDirection());
            r.tap(hit);
        }finally{t.p.setShiftKeyDown(false);}
        var n=t.node(root);
        check(n.type().id().equals(kit.substring(0,kit.lastIndexOf('_'))),"placed "+kit+" "+n.type());
        check((n.dial()&1)==0,"new kit cannot be born armed");
    }
    void block(BlockPos root,Vec3 p){
        t.hand(ItemStack.EMPTY);r.tap(r.pick(root,p));
        check(t.p.containerMenu instanceof StationMenu,"control present "+root);
    }
    void arm(BlockPos pos,Vec3 aim){
        block(pos,aim);
        check(t.p.containerMenu.clickMenuButton(t.p,StationMenu.SWITCH),"arm "+pos);
        t.p.closeContainer();
    }
    void install(){
        t.run(()->{
            t.select(0);
            t.hand(ItemStack.EMPTY);
            t.view(157.61,51,23.24,157.5,50.93,21.5);t.delay=13;
        });
        t.run(()->{
            check(t.w.getBlockState(first.below()).isAir() && t.w.getBlockState(second.below()).isAir(),"prepared undercroft clear");
            install(second,Direction.EAST,"drop_floor_standard",false);
            install(first,Direction.EAST,"drop_floor_standard",true);
            check(t.p.getMainHandItem().isEmpty(),"used both leaves");
            check(t.node(first).front()==t.node(second).front(),"same pivot direction");
            t.hand(new ItemStack(Items.SPRUCE_PLANKS));
            for(var p:new BlockPos[]{first,second})r.tap(r.pick(p,tread));
            t.hand(ItemStack.EMPTY);t.delay=9;
        });
        t.run(()->{arm(first,tread);arm(second,tread);t.view(158.48,51,24.54,156.21,51.25,25.55);t.delay=5;});
        t.run(()->{
            install(ink,Direction.EAST,"paint_jet_phineas",false);
            t.hand(new ItemStack(Items.RED_DYE,8));
            r.tap(r.pick(ink,Vec3.ZERO));
            check(t.p.getMainHandItem().isEmpty(),"paid red cartridge");t.delay=9;
        });
        t.run(()->{arm(ink,Vec3.ZERO);look(20.24,bars);t.delay=6;});
        t.run(()->{install(bars,Direction.UP,"cut_gate_standard",false);t.delay=8;});
        t.run(()->{arm(bars,edge);t.view(157.86,51,15.51,156.22,51.45,15.5);t.delay=6;});
        t.run(()->{install(plate,Direction.EAST,"shove_despicable",false);t.delay=8;});
        t.run(()->{arm(plate,Vec3.ZERO);look(12.88,teeth);t.delay=6;});
        t.run(()->{install(teeth,Direction.UP,"tines_phineas",false);t.delay=8;});
        t.run(()->{arm(teeth,sill);t.delay=20;});
        t.run(()->{
            for(var at:new BlockPos[]{ink,plate,first,second,bars,teeth}){
                check((t.node(at).dial()&3)==3,"live "+at+" "+t.node(at).dial()+" "+t.node(at).status());
            }
            check(t.node(first).swatch().is(Blocks.SPRUCE_PLANKS) && t.node(second).swatch().is(Blocks.SPRUCE_PLANKS),"matching floor");
            check(stock()==8,"eight portions of dye");
            pass("six actual survival installations, all armed through controls with an independent battery");
            t.view(144.5,61,1.25,145,62,12);t.hand(ItemStack.EMPTY);t.delay=12;
        });
    }
    int phase(BlockPos pos){return TrapGeometry.phase(t.node(pos).dial());}
    int stock(){return t.node(ink).dial()>>14&15;}
    void expect(BlockPos pos,int wanted){
        check(phase(pos)==wanted,"phase "+pos+" want "+wanted+" got "+phase(pos)+" packed "+t.node(pos).dial()+" player "+t.p.position());
    }
    // Only the isolated copy is observed. No diagnostic accessor in the release jar.
    private boolean painted(){
        try{
            var areas=DyeTrail.class.getDeclaredField("AREAS");areas.setAccessible(true);
            var room=((java.util.Map<?,?>)areas.get(null)).get(t.w);
            if(room==null)return false;
            var soles=room.getClass().getDeclaredField("soles");soles.setAccessible(true);
            return ((java.util.Map<?,?>)soles.get(room)).containsKey(t.p);
        }catch(ReflectiveOperationException e){throw new AssertionError(e);}
    }
    private void path(double z,double y,double focus){
        t.view(157.5,51,z,157.5,y,focus);
    }
    private float health;
    private boolean gripMiss;
    private void clearFloor(){
        for(var p:new BlockPos[]{ink,plate,first,second,bars,teeth})expect(p,REST);
    }
    private void releaseFrom(double z){
        t.view(157.49,51,z,157.945,51.57,18.58);
    }
    void gameplay(){
        if(Boolean.getBoolean("frostbases.coupling")){
            t.run(()->{t.select(0);t.delay=70;});
            t.run(()->{t.badge(true);t.delay=18;});
            coupling();
            return;
        }
        t.run(()->{
            t.p.setGameMode(GameType.SURVIVAL);
            t.w.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_NATURAL_REGENERATION).set(false,t.w.getServer());
            t.select(0);t.hand(ItemStack.EMPTY);
            t.p.getFoodData().setFoodLevel(15);
            t.p.getInventory().armor.clear();
            t.p.setHealth(20);
            t.view(155.44,61,35.65,157.31,62.78,29.31);
            t.delay=38;
        });
        t.run(()->{
            clearFloor();check(stock()==8,"eight portions survived save");
            for(var p:new BlockPos[]{ink,plate,first,second,bars,teeth})
                check((t.node(p).dial()&3)==3,"live after restart "+p+" "+t.node(p).status());
            shot="aisle-hoist";
        });
        t.photo("aisle-intake",157.54,51,29.67,157.5,52.15,27.15);
        t.run(()->{
            r.tap(r.pick(new BlockPos(157,51,27),new Vec3(0,0,-.46)));t.delay=13;
        });
        t.photo("aisle-paint",157.67,51,26.86,156.93,51.74,24.78);
        t.run(()->{path(25.46,51.2,22);t.delay=14;});
        t.run(()->{
            expect(ink,REST);check(stock()==8 && !painted(),"owner clean");
            t.view(157.5,51,25.48,156.94,51.47,25.5);block(ink,new Vec3(.455,-.03,0));shot="ui-aisle-ink";
        });
        t.run(()->{
            t.p.closeContainer();path(23.37,50.9,21.5);t.delay=6;
        });
        t.run(()->{block(first,tread);shot="ui-aisle-floor";});
        t.run(()->{path(22.54,51.75,18.35);t.delay=15;});
        t.run(()->{expect(first,REST);expect(second,REST);path(18.47,52.05,15);t.delay=22;});
        t.run(()->{expect(bars,REST);path(15.52,51.4,11);t.delay=15;});
        t.run(()->{expect(plate,REST);path(11.50,51.2,9);t.delay=22;});
        t.run(()->{
            clearFloor();check(t.p.getHealth()==20,"owner passed without harm");
            pass("six arms recognize their owner in a persisted mixed system");
            path(26.72,51.29,24);t.delay=12;
        });
        t.run(()->{t.badge(true);t.delay=11;});
        t.run(()->{path(25.49,51.1,23.1);t.delay=6;});
        t.run(()->{
            check(stock()==7 && painted(),"one paid colour burst "+stock()+" wet="+painted());
            // Walk on actual oak under control of the client's movement keys.
            stopAt=24.38;up=true;t.delay=23;
        });
        t.run(()->{up=false;t.delay=3;});
        t.run(()->{
            check(t.p.getZ()<24.7 && t.p.getZ()>23.32,"real footsteps "+t.p.position());
            check(painted(),"ink still present");
            t.view(t.p.getX(),51,t.p.getZ(),157.5,50.95,25.39);
            shot="aisle-ink";
        });
        t.run(()->{t.view(159.5,50.18,24.5,157.26,51.45,25.2);t.delay=13;});
        t.run(()->{
            check(!painted() && t.p.isInWaterOrBubble(),"washed in a real basin "+t.p.position());
            pass("red tracks, one cartridge, ordinary water washed feet");shot="aisle-wash";
        });
        t.run(()->{path(23.51,50.91,21.83);t.delay=6;});
        t.run(()->{shot="aisle-slats";});
        t.run(()->{path(22.53,50.86,20.78);t.delay=4;});
        t.run(()->{expect(first,WIND_UP);expect(second,WIND_UP);t.delay=19;});
        t.run(()->{
            expect(first,STRIKE);check(t.p.getY()<48,"fell naturally "+t.p.position());
            t.view(157.52,47,22.58,158.36,49.05,20.13);shot="aisle-ladder";
        });
        t.run(()->{
            t.view(157.44,47,20.57,157.45,51.65,22.2);shot="aisle-bottom";
        });
        t.run(()->{
            t.view(157.44,51,20.57,157.5,52.12,18.22);t.delay=12;
        });
        t.run(()->{expect(bars,REST);shot="aisle-bars";});
        t.run(()->{releaseFrom(19.77);t.delay=5;});
        t.run(()->{expect(bars,WIND_UP);t.delay=12;});
        t.run(()->{expect(bars,DOWN);shot="aisle-separated";});
        t.run(()->{
            expect(bars,DOWN);
            check(t.p.getMainHandItem().isEmpty(),"empty hand at grip");
            pointer=useHeld=tap=pull=true;t.delay=28;
        });
        t.run(()->{
            pointer=useHeld=pull=false;
            gripMiss=phase(bars)!=RETURN && phase(bars)!=REST;
            t.delay=gripMiss?63:10;
        });
        t.run(()->{
            expect(bars,REST);
            if(!gripMiss)pass("lowering completed, grip held from inside and the real wicket released");
            t.view(157.55,51,17.2,156.88,51.57,15.48);t.delay=6;
        });
        t.run(()->{shot="aisle-piston";});
        t.run(()->{health=t.p.getHealth();look(15.52,plate);t.delay=4;});
        t.run(()->{expect(plate,WIND_UP);t.delay=21;});
        t.run(()->{
            check(t.p.getX()>=158.33 && t.p.getX()<=159.77 && t.p.getY()<50.1,
                    "physical push off beam into landing "+t.p.position());
            check(t.p.getHealth()==health,"ram is not a damage source");
            pass("physical ram travelled "+(t.p.getX()-157.5)+" blocks without damage");
            t.view(t.p.getX(),49,t.p.getZ(),156.8,51.76,15.5);shot="aisle-fall";
        });
        t.run(()->{t.view(159.42,51,22.96,161.47,52.13,22.63);shot="aisle-coupling";});
        t.run(()->{path(12.88,51.06,11.44);t.delay=16;});
        t.run(()->{shot="aisle-tines";});
        t.run(()->{
            health=t.p.getHealth();path(11.54,51.22,10);t.delay=5;
        });
        t.run(()->{
            expect(teeth,WIND_UP);check(health==t.p.getHealth(),"safe warning");t.delay=9;
        });
        t.run(()->{
            expect(teeth,STRIKE);check(health-t.p.getHealth()==4,"exactly one hit before armour "+(health-t.p.getHealth()));t.delay=21;
        });
        t.run(()->{
            check(health-t.p.getHealth()==4,"no punishment per tick "+health+" -> "+t.p.getHealth());
            pass("one ordinary threshold hit and no control lock");
            t.view(157.49,51,10.45,154.82,52.09,9.86);shot="aisle-exit";
        });
        t.photo("aisle-stair",153.52,51,10.13,153.5,53.42,12.84);
        t.photo("aisle-hatch",153.44,56,15.46,150.5,58.33,15.56);
        t.photo("aisle-vault",150.55,61,15.48,150.41,61.76,17.75);
        repeat();
    }
    // The second pass is deliberately different. Arm a stroke, leave it,
    // go over a live threshold and finally interrupt the line at its source.
    void repeat(){
        t.run(()->{
            path(23.59,50.9,21.5);t.delay=35;
        });
        t.run(()->{
            path(22.94,51.2,21.5);t.delay=3;
        });
        t.run(()->{
            expect(first,WIND_UP);back=true;t.delay=9;
        });
        t.run(()->{
            back=false;
            expect(first,STRIKE);expect(second,STRIKE);
            check(t.p.getY()>50.96 && t.p.getZ()>23.32,"dodged losing support "+t.p.position());
            pass("a retreat after the pawl click clears both falling leaves");
            shot="snap-aisle-evade";t.delay=21;
        });
        t.run(()->{
            path(16.73,51.4,15.25);t.delay=14;
        });
        t.run(()->{
            path(16.16,51.52,15.28);t.delay=4;
        });
        t.run(()->{expect(plate,WIND_UP);back=true;t.delay=10;});
        t.run(()->{
            back=false;
            check(t.p.getX()<157.63 && t.p.getY()>50.95 && t.p.getZ()>16.36,
                "ram can miss after withdrawal "+t.p.position());
            pass("withdrew after pressure, bridge still underfoot");t.delay=10;
        });
        t.run(()->{
            // A second approach tests a real jump over already visible teeth.
            path(12.126,51.06,11.44);t.delay=3;
        });
        t.run(()->{
            expect(teeth,WIND_UP);health=t.p.getHealth();
            stopAt=10.63;up=true;jump=true;t.delay=3;
        });
        t.run(()->{
            jump=false;t.delay=4;
        });
        t.run(()->{
            expect(teeth,STRIKE);
            check(t.p.getY()>51.42,"airborne at extension "+t.p.position());
            t.delay=8;
        });
        t.run(()->{
            up=false;
            check(t.p.getZ()<11.00 && t.p.getHealth()==health,"clear threshold on jump "+t.p.position());
            pass("jumped a live threshold, no contact");
 // Backing away from the ram can trip the adjacent shutter. Let its
 // normal reset finish while we wait in the recess at the stair.
 t.view(155.52,51,10.48,153.4,52.4,10.16);t.delay=222;
        });
        t.run(()->{
            // No movement keys while the grate is over the intruder.
            path(18.47,52.4,19.5);t.delay=5;
        });
        t.run(()->{expect(bars,WIND_UP);t.delay=7;});
        t.run(()->{
            expect(bars,BOUNCE);
            check(t.p.getHealth()==health,"bounce is nonlethal");t.delay=7;
        });
        t.run(()->{
            expect(bars,REST);pass("occupied opening vetoed the moving shutter without damage");
        });
        coupling();
    }
    void coupling(){
        t.run(()->{
            t.view(159.49,51,22.89,161.36,51.51,22.89);
            t.hand(Part.CUTTERS.stack());t.delay=16;
        });
        t.run(()->{
            check(!t.node(joint).lined() && !t.node(joint.south()).lined(),"reachable cable arms");
            pointer=useHeld=tap=pull=true;t.delay=14;
        });
        t.run(()->{
            t.view(159.49,51,22.89,161.36,51.47,23.18);
            t.delay=69;
        });
        t.run(()->{
            check(t.p.getMainHandItem().getDamageValue()==0,"no spill onto next collar");
            pointer=useHeld=pull=false;
            t.view(159.49,51,22.89,161.36,51.51,22.89);t.delay=14;
        });
        t.run(()->{
            pointer=useHeld=tap=pull=true;t.delay=21;
        });
        t.run(()->{pointer=useHeld=pull=false;t.delay=47;});
        t.run(()->{
            check(t.p.getMainHandItem().getDamageValue()==0,"release cancelled the cut");
            pass("moving the cutters or lifting the button cancels held use");
            pointer=useHeld=tap=pull=true;t.delay=39;
        });
        t.run(()->{
            check(t.p.getMainHandItem().getDamageValue()==0,"no instant cutting");
            for(var p:new BlockPos[]{ink,plate,first,second,bars,teeth})
                check((t.node(p).dial()&2)==2,"still serving at two seconds "+p);
            t.delay=34;
        });
        t.run(()->{
            pointer=useHeld=pull=false;
            check(t.p.getMainHandItem().getDamageValue()==4,"one cut of the bare coupling");
            t.delay=25;
        });
        t.run(()->{
            check(!t.w.getBlockState(joint).isAir() && !t.w.getBlockState(joint.south()).isAir(),"joint still on the wall");
            t.hand(ItemStack.EMPTY);
            for(var p:new BlockPos[]{ink,plate,first,second,bars,teeth})
                check((t.node(p).dial()&2)==0,"power gone "+p+" "+t.node(p).status());
            path(22.42,50.94,21.03);t.delay=20;
        });
        t.run(()->{
            clearFloor();check(t.p.getY()>50.96,"unpowered floor kept the raider safe");
            pass("supply cut on the bypass, six mechanical parts at rest");
            t.badge(false);t.delay=11;
            check(!gripMiss,"no grip release");
        });
        t.run(()->{
            t.view(159.49,51,22.51,161.41,51.48,22.52);
            t.hand(Part.CUTTERS.stack());t.delay=9;
        });
        t.run(()->{pointer=useHeld=tap=pull=true;t.delay=27;});
        t.run(()->{
            pointer=useHeld=pull=false;
            for(var p:new BlockPos[]{ink,plate,first,second,bars,teeth})
                check((t.node(p).dial()&2)==2,"restored coupling "+p+" "+t.node(p).status());
            pass("a click on the same collar restores the line as owner");
            t.hand(ItemStack.EMPTY);t.badge(true);t.delay=11;
        });
        walkOut();
    }
    void walkOut(){
        // Walk from the landing to the old safe. Rotations between runs use
        // the CURRENT feet position. There is no warp over a stair or a lid.
        t.run(()->{t.view(153.5,51,10.17,153.5,53.79,13.3);t.delay=7;});
        t.run(()->{stopAt=-1e9;up=true;t.delay=35;});
        t.run(()->{up=false;t.delay=4;});
        t.run(()->{
            var at=t.p.position();
            check(at.y>=55.99 && at.z>=15.1,"stairs "+at);
            t.view(at.x,at.y,at.z,150.46,57.52,15.14);t.delay=4;
        });
        t.run(()->{up=true;t.delay=18;});
        t.run(()->{up=false;t.delay=5;});
        t.run(()->{
            var at=t.p.position();
            check(at.x<151 && at.y>=55.98,"ladder foot "+at);
            t.view(at.x,at.y,at.z,150.48,60.94,15.59);t.delay=6;
        });
        t.run(()->{pointer=tap=true;t.delay=9;});
        t.run(()->{
            pointer=false;
            check(t.w.getBlockState(new BlockPos(150,60,15)).getValue(BlockStateProperties.OPEN),"wooden lid opened");
            var at=t.p.position();
            t.view(at.x,at.y,at.z,at.x,62,16.9);t.delay=5;
        });
        t.run(()->{up=jump=true;t.delay=40;});
        t.run(()->{jump=false;t.delay=10;});
        t.run(()->{
            var at=t.p.position();
            up=false;
            check(at.y>=60.96 && at.z>=16.20,"climbed into original safe room "+at);
            pass("five real stairs, bare hand on the ceiling lid, up the ladder to the strongroom");
            t.view(at.x,at.y,at.z,150.41,61.76,17.75);t.delay=6;
        });
        t.run(()->{
            shot="aisle-arrival";
        });
    }
}
