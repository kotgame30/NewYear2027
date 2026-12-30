package shelterchecks;

import frostbases.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.*;
import static shelterchecks.PowerTrial.*;

/** Disposable rigs above the private workshop. The tests operate the public
 * controls and count actual non-source water, independently of the meter. */
final class WaterTrial {
    private static final BlockPos HUB=new BlockPos(145,80,40);
    private static final BlockPos PUMP=HUB.east(),TANK=HUB.west();
    private static final BlockPos LOW=HUB.west(4).south(3),HIGH=HUB.east(5).south(3).above();
    private final PowerTrial t;
    private final boolean hall;
    private int saved;
    private WaterTrial(PowerTrial t,boolean hall){this.t=t;this.hall=hall;}
    static void schedule(PowerTrial t,String mode){
        var lab=new WaterTrial(t,mode.equals("flood13"));
        t.run(lab::build);
        if(lab.hall)lab.hall();else lab.step();
    }
    private void mount(BlockPos at,String name,int buckets){
        var kit=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("frostbases:"+name)));
        var block=((BlockItem)kit.getItem()).getBlock();
        var state=block.defaultBlockState();
        if(state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
            state=state.setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.SOUTH);
        if(state.hasProperty(BlockStateProperties.FACING))state=state.setValue(BlockStateProperties.FACING,Direction.SOUTH);
        if(name.equals("cell"))CustomData.update(DataComponents.CUSTOM_DATA,kit,n->n.putInt("remaining_fe",64000));
        if(buckets>0)CustomData.update(DataComponents.CUSTOM_DATA,kit,n->n.putInt("tank",buckets*1000));
        check(t.w.setBlockAndUpdate(at,state),"mount "+name);
        block.setPlacedBy(t.w,at,state,t.p,kit);
        check(t.node(at).type().id().equals(name),"node "+name);
    }
    private void door(BlockPos pos,Direction face){
        var s=Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,face);
        t.w.setBlock(pos,s,2);
        t.w.setBlockAndUpdate(pos.above(),s.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER));
        check(t.w.getBlockState(pos).is(Blocks.OAK_DOOR),"ordinary door "+pos);
    }
    private void openDoor(BlockPos pos,boolean open){
        var s=t.w.getBlockState(pos);
        ((DoorBlock)s.getBlock()).setOpen(t.p,t.w,s,pos,open);
        check(t.w.getBlockState(pos).getValue(DoorBlock.OPEN)==open,"door state");
    }
    private void build(){
        t.select(0);
        t.view(145.5,80,37.5,145.5,80.5,40.5);
        for(int x=-7;x<=7;x++)for(int z=-6;z<=11;z++){
            var p=HUB.offset(x,-1,z);
            check(t.w.hasChunkAt(p) && t.w.getBlockState(p).isAir(),"empty rig "+p);
            t.w.setBlockAndUpdate(p,Blocks.POLISHED_TUFF.defaultBlockState());
        }
        int left=hall?-4:-2,right=hall?5:2,back=hall?9:8;
        for(int x=left;x<=right;x++)for(int z=0;z<=back;z++)for(int y=0;y<4;y++){
            var pos=HUB.offset(x,y,z);
            boolean pillar=hall && (x==-1 || x==2) && (z==3 || z==6);
            boolean sill=!hall && (z>=4 && y==0 || z==4 && x!=0);
            if(x==left || x==right || z==0 || z==back || y==3 || pillar || sill)
                t.w.setBlockAndUpdate(pos,(pillar || sill?Blocks.PRISMARINE_BRICKS:Blocks.GLASS).defaultBlockState());
        }
        if(hall){door(LOW,Direction.WEST);door(HIGH,Direction.EAST);}
        else door(HUB.west(2).south(2),Direction.WEST);
        mount(HUB.below(),"cable",0);mount(PUMP.below(),"cable",0);
        mount(TANK.below(),"cell",0);mount(PUMP.below().east(),"cell",0);
        mount(HUB.below().north(),"cell",0);
        mount(HUB,"sluice",hall?96:40);
        t.delay=14;
    }
    private void panel(BlockPos pos,boolean wet){
        double x=pos.getX()+.5;
        t.view(x,80,wet?42.5:37.5,x,80.65,40.5);
        t.hand(ItemStack.EMPTY);
        var side=wet?Direction.SOUTH:Direction.NORTH;
        var hit=new BlockHitResult(pos.getCenter().add(0,0,wet?.5:-.5),side,pos,false);
        t.p.setShiftKeyDown(true);
        try{t.p.gameMode.useItemOn(t.p,t.w,t.p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);}
        finally{t.p.setShiftKeyDown(false);}
        check(t.p.containerMenu instanceof StationMenu,"read "+pos);
    }
    private void button(int id,int after){
        check(t.p.containerMenu.clickMenuButton(t.p,id),"panel "+id);t.delay=after;
    }
    private CompoundTag post(BlockPos at){
        return t.node(at).saveWithoutMetadata(t.w.registryAccess()).getCompound("post");
    }
    private int wet(){
        int n=0;
        for(var at:BlockPos.betweenClosed(HUB.offset(-4,0,0),HUB.offset(5,2,9))){
            var state=t.w.getFluidState(at);
            if(state.isEmpty())continue;
            check(state.is(FluidTags.WATER) && !state.isSource(),"unbucketable at "+at);
            n++;
        }
        check(n==post(HUB).getLongArray("recover").length,"meter "+n+" vs "+post(HUB));
        return n;
    }
    private int stock(){
        return post(HUB).getInt("tank")+(hall?post(TANK).getInt("tank"):0);
    }
    private void account(){
        int held=wet(),loss=post(HUB).getInt("lost"),mB=stock();
        check((held+loss)*1000+mB==(hall?152000:40000),"balance wet="+held+" lost="+loss+" stock="+mB);
    }
    private void hall(){
        t.run(()->{panel(HUB,false);button(StationMenu.HEIGHT,16);});
        t.run(()->{
            check(reading.getInt("measure")==120 && reading.getInt("reserve")==96 &&
                reading.getString("shortfall").contains("24"),"two rows with columns "+reading);
            shot="ui-water-deficit";pass("120 buckets measured, 24 missing");t.delay=9;
        });
        t.run(()->{button(StationMenu.FLOOD,15);});
        t.run(()->{
            check(wet()==0 && !reading.getBoolean("flood"),"insufficient stock stops before release");
            openDoor(LOW,true);button(StationMenu.ROOM,14);
        });
        t.run(()->{
            check(reading.getString("result").contains("нижнего порога"),"lower opening "+reading);
            openDoor(LOW,false);mount(TANK,"cistern",56);mount(PUMP,"booster",0);t.delay=14;
        });
        t.run(()->{button(StationMenu.FLOOD,20);});
        t.run(()->{check(wet()==0 && reading.getBoolean("flood"),"audible warning "+reading);t.delay=40;});
        t.run(()->{check(wet()>0 && wet()<120,"pressure rising "+wet());account();t.delay=96;});
        t.run(()->{
            check(wet()==120 && stock()==32000,"two full courses "+wet()+" "+post(HUB));
            account();openDoor(HIGH,true);t.delay=32;
        });
        t.run(()->{
            check(wet()==120 && stock()<32000 && post(HUB).getInt("lost")>0,"paid counterflow "+post(HUB));
            account();panel(PUMP,false);button(StationMenu.SWITCH,58);
        });
        t.run(()->{
            saved=wet();check(saved<120 && saved>60,"finite overflow "+saved);
            account();openDoor(HIGH,false);t.delay=15;
        });
        t.run(()->{
            check(wet()==saved,"closing door stops leak");account();
            panel(HUB,false);button(StationMenu.TOP_UP,82);
        });
        t.run(()->{
            check(wet()==120,"only missing water replenished "+wet()+" "+reading);account();
            pass("pressure counterflow, power cut, closure and metered refill");openDoor(HIGH,true);t.delay=340;
        });
        t.run(()->{
            check(wet()==60,"one course below the sill "+wet());
            account();shot="ui-water-sill";t.delay=13;
        });
        t.run(()->button(StationMenu.FLOOD,40));
        t.run(()->{
            check(wet()==0 && post(HUB).getInt("returned")==60,"rear recovers only remaining water");
            account();pass("raised door retains one course, exact recovery");
        });
    }
    private void turn(boolean wet,boolean lie,ItemStack held){
        Direction side=wet&&!lie?Direction.SOUTH:Direction.NORTH;
        var target=new Vec3(HUB.getX()+(side==Direction.NORTH?ControlFace.REAR_X:ControlFace.WHEEL_X)/16,
            HUB.getY()+(side==Direction.NORTH?ControlFace.REAR_Y:ControlFace.WHEEL_Y)/16,
            HUB.getZ()+(side==Direction.NORTH?0:1));
        t.view(145.5,80,wet?42.5:37.5,target.x,target.y,target.z);t.hand(held);
        t.p.gameMode.useItemOn(t.p,t.w,t.p.getMainHandItem(),InteractionHand.MAIN_HAND,new BlockHitResult(target,side,HUB,false));
    }
    private void step(){
        var door=HUB.west(2).south(2);
        t.run(()->{panel(HUB,false);button(StationMenu.HEIGHT,16);});
        t.run(()->{
            check(reading.getInt("measure")==28,"raised room "+reading);
            button(StationMenu.FLOOD,100);
        });
        t.run(()->{
            check(wet()==28,"9 low and 19 upper buckets "+wet());account();
            panel(HUB,true);button(StationMenu.FLOOD,16);
        });
        t.run(()->{
            check(wet()==28 && !reading.getBoolean("drain"),"wet side cannot return");account();
            turn(true,true,new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("frostbases:cutters"))));t.delay=11;
        });
        t.run(()->{
            check(wet()==28 && t.p.getMainHandItem().getDamageValue()==0,"false rear hit from wet side rejected");
            turn(true,false,ItemStack.EMPTY);t.delay=12;
        });
        t.run(()->{
            check(wet()==28 && !post(HUB).getBoolean("on"),"front wheel stops inlet without draining");
            panel(HUB,false);openDoor(door,true);t.delay=39;
        });
        t.run(()->{
            saved=wet();check(saved>9 && saved<28,"door spills without draining "+saved);
            account();openDoor(door,false);t.delay=15;
        });
        t.run(()->{
            check(wet()==saved,"partial course remains");
            turn(false,false,new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("frostbases:cutters"))));t.delay=39;
        });
        t.run(()->{
            check(wet()==0 && post(HUB).getInt("returned")==saved,"recovered actual balance");account();
            check(t.p.getMainHandItem().getDamageValue()==1,"physical rear cutter used once");
            pass("wet-side rejection, stepped floor and exact dry-side recovery");
            panel(HUB,false);button(StationMenu.SWITCH,13);
        });
        t.run(()->{
            button(StationMenu.LOWER,15);
        });
        t.run(()->{check(reading.getInt("measure")==9,"small vestibule");button(StationMenu.FLOOD,66);});
        t.run(()->{check(wet()==9,"lowest room only");openDoor(door,true);t.delay=65;});
        t.run(()->{
            check(wet()==0 && post(HUB).getInt("lost")==9 && post(HUB).getInt("returned")==0,"ordinary door drains to floor");
            pass("nine buckets spill through an ordinary floor door, none returned");
        });
    }
}
