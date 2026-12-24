package shelterchecks;

import frostbases.*;
import static shelterchecks.Scenario.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/** Synthetic border crossing with the real Create 6.0.10 mechanisms.
 * Runs on the same restricted two-client harness as NightPair, never in the game JAR. */
final class CargoTrip {
    private static final BlockPos HUB=new BlockPos(96,10,96);
    private static final BlockPos EDGE=HUB.west(16);
    private static final BlockPos FAR=EDGE.west(4).north(4),NEAR=EDGE.west(2);
    private static final BlockPos CHEST=EDGE.south(2).west(), DRILL=EDGE.south(5).west(), HAND=EDGE.south(8).west(2);
    private final Scenario q;
    private final ServerLevel w;
    private IItemHandler chest;
    private int age;
    private float old;
    private boolean frozen;
    CargoTrip(Scenario scenario,ServerLevel world){q=scenario;w=world;}
    private BlockState part(String name,Direction facing){
        var b=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:"+name));
        check(b!=Blocks.AIR,"missing fixture "+name);
        var state=b.defaultBlockState();
        for(var property:state.getProperties()){
            if(property instanceof DirectionProperty d && property.getName().equals("facing"))state=state.setValue(d,facing);
            if(property instanceof BooleanProperty a && property.getName().equals("axis_along_first"))state=state.setValue(a,true);
        }
        return state;
    }
    private void lay(BlockPos at,BlockState state){
        check(w.setBlockAndUpdate(at,state),"place "+state+" "+at);
    }
    private void rig(BlockPos at,int contents){
        lay(at,part("mechanical_piston",Direction.EAST));
        for(int i=1;i<=5;i++)lay(at.west(i),part("piston_extension_pole",Direction.EAST));
        lay(at.above(),part("hand_crank",Direction.UP));
        lay(at.east(),Blocks.BARREL.defaultBlockState());
        ((Container)w.getBlockEntity(at.east())).setItem(0,new ItemStack(Items.EMERALD,contents));
    }
    private void turn(BlockPos at){
        boolean reverse=at.equals(FAR.above()) || at.equals(NEAR.above());
        q.guest.setShiftKeyDown(reverse);
        try{q.use(q.guest,at);}finally{q.guest.setShiftKeyDown(false);}
    }
    private Object drive(BlockPos at){return Objects.requireNonNull(w.getBlockEntity(at));}
    private Entity convoy(BlockPos at) throws Exception {
        Object b=drive(at);
        return (Entity)b.getClass().getField("movedContraption").get(b);
    }
    private float travel(BlockPos at) throws Exception {
        Object b=drive(at);
        return b.getClass().getField("offset").getFloat(b);
    }
    private int cargo(BlockPos at) throws Exception {
        var car=convoy(at);
        if(car==null || !car.isAlive())return 0;
        var contraption=car.getClass().getMethod("getContraption").invoke(car);
        var storage=contraption.getClass().getMethod("getStorage").invoke(contraption);
        var all=(IItemHandler)storage.getClass().getMethod("getAllItems").invoke(storage);
        int amount=0;
        for(int i=0;i<all.getSlots();i++)if(all.getStackInSlot(i).is(Items.EMERALD))amount+=all.getStackInSlot(i).getCount();
        return amount;
    }
    private boolean openBarrel(BlockPos at) throws Exception {
        var car=Objects.requireNonNull(convoy(at));
        var train=car.getClass().getMethod("getContraption").invoke(car);
        var storage=train.getClass().getMethod("getStorage").invoke(train);
        var parts=(Map<?,?>)storage.getClass().getMethod("getAllItemStorages").invoke(storage);
        check(parts.size()==1,"one inventory per arm");
        return (boolean)car.getClass().getMethod("handlePlayerInteraction",net.minecraft.world.entity.player.Player.class,
            BlockPos.class,Direction.class,net.minecraft.world.InteractionHand.class)
            .invoke(car,q.guest,parts.keySet().iterator().next(),Direction.NORTH,net.minecraft.world.InteractionHand.MAIN_HAND);
    }
    private int stored(BlockPos at){
        int amount=0;
        for(int x=1;x<8;x++){
            var be=w.getBlockEntity(at.east(x));
            if(be instanceof Container c && c.getItem(0).is(Items.EMERALD))amount+=c.getItem(0).getCount();
        }
        return amount;
    }
    private int count(BlockPos at) throws Exception {return cargo(at)+stored(at);}
    private void trace(String label) throws Exception {
        for(var at:List.of(FAR,NEAR)){
            var b=drive(at);var c=convoy(at);
            System.out.printf("FROSTBASES TRANSIT %s x=%d speed=%s travel=%s mobile=%d landed=%d bounds=%s%n",
                label,at.getX(),b.getClass().getMethod("getSpeed").invoke(b),travel(at),cargo(at),stored(at),
                c==null?"-":c.getBoundingBox());
        }
    }
    private boolean anyLoose(){
        return !w.getEntitiesOfClass(ItemEntity.class,new AABB(EDGE).inflate(14),e->e.getItem().is(Items.EMERALD)).isEmpty();
    }
    private void lineUp(){
        q.guest.teleportTo(w,77.6,10,94.36,180,12);
        q.hand(q.guest,ItemStack.EMPTY);
    }
    private int units(BlockPos at){
        var h=w.getCapability(Capabilities.ItemHandler.BLOCK,at,Direction.NORTH);
        if(h==null)return -1;
        int n=0;
        for(int i=0;i<h.getSlots();i++)if(h.getStackInSlot(i).is(Items.OAK_PLANKS))n+=h.getStackInSlot(i).getCount();
        return n;
    }
    private void motors(){
        turn(DRILL.west());turn(HAND.above());
    }
    void step() throws Exception {
        var v=q.guest;
        switch(q.phase){
            case 1->{
                q.place(q.owner,HUB,"core_standard");q.use(q.owner,HUB);
                check(panel(q.owner).view().title().equals("Новое убежище"),"register before crossing");
                q.next(1);
            }
            case 2->{
                if(!RaidPolicy.permits(q.owner,HUB,RaidPolicy.Action.READ_CONTROLLER))return;
                q.owner.closeContainer();
                for(var at:BlockPos.betweenClosed(EDGE.offset(-13,-1,-9),EDGE.offset(5,-1,10)))
                    w.setBlockAndUpdate(at,Blocks.STONE_BRICKS.defaultBlockState());
                lineUp();
                rig(FAR,7);rig(NEAR,11);
                lay(DRILL,part("mechanical_drill",Direction.EAST));
                lay(DRILL.west(),part("hand_crank",Direction.WEST));
                lay(DRILL.east(),Blocks.STONE.defaultBlockState());
                lay(HAND,part("deployer",Direction.EAST));lay(HAND.above(),part("hand_crank",Direction.UP));
                lay(HAND.east(3),Blocks.STONE_BRICKS.defaultBlockState());
                var half=Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING,Direction.NORTH);
                w.setBlock(CHEST,half.setValue(ChestBlock.TYPE,ChestType.LEFT),18);
                w.setBlock(CHEST.east(),half.setValue(ChestBlock.TYPE,ChestType.RIGHT),18);
                ((Container)w.getBlockEntity(CHEST.east())).setItem(0,new ItemStack(Items.EMERALD,5));
                q.next(22);
            }
            case 3->{
                check(w.getBlockState(CHEST).getValue(ChestBlock.TYPE)==ChestType.LEFT,"linked chest");
                chest=w.getCapability(Capabilities.ItemHandler.BLOCK,CHEST,Direction.NORTH);
                check(chest!=null && chest.getSlots()==54,"warm double inventory");
                var loader=w.getCapability(Capabilities.ItemHandler.BLOCK,HAND,Direction.NORTH);
                check(loader!=null && loader.insertItem(0,new ItemStack(Items.OAK_PLANKS),false).isEmpty(),"load one oak plank");
                trace("ready");age=0;q.next(1);
            }
            case 4->{
                turn(FAR.above());turn(NEAR.above());
                if(age++%5==1)trace("turning");
                check(age<=16,"actuators failed to carry");
                if(travel(NEAR)<1.25){q.delay=3;return;}
                trace("crossing");
                check(cargo(FAR)==7 && cargo(NEAR)==11 && !anyLoose(),"both real mounted stores");
                check(openBarrel(NEAR) && v.containerMenu!=v.inventoryMenu,"guest opens moving barrel while online");
                System.out.println("FROSTBASES SWITCH");
                q.owner.connection.disconnect(Component.literal("Cargo shift"));age=0;q.next(7);
            }
            case 5->{
                check(RaidPolicy.frozen(w,EDGE) && !RaidPolicy.frozen(w,EDGE.west()),"right at the boundary");
                trace("offline");old=travel(NEAR);
                check(chest.getSlots()==0 || chest.extractItem(27,1,false).isEmpty(),"cached external half drained");
                check(RaidPolicy.closedInventory(w,CHEST) && w.getCapability(Capabilities.ItemHandler.BLOCK,CHEST,Direction.NORTH)==null,
                    "far side right through border");
                check(v.containerMenu==v.inventoryMenu && !openBarrel(NEAR) && v.containerMenu==v.inventoryMenu,
                    "held or newly opened moving barrel leaked");
                check(!w.destroyBlock(NEAR,true) && !w.setBlockAndUpdate(NEAR,Blocks.AIR.defaultBlockState()),
                    "losing drive would orphan protected store");
                pass("both halves, live carriage and retained menus closed, controller intact");
                q.next(1);
            }
            case 6->{
                if(age++<33){
                    turn(FAR.above());turn(NEAR.above());
                    if(age%10==0)trace("outside");
                    q.delay=3;return;
                }
                trace("halt");
                frozen=travel(NEAR)==old && travel(FAR)<2.51;
                check(count(FAR)==7 && count(NEAR)==11 && !anyLoose(),"missing or copied cargo");
                v.teleportTo(w,77.3,10,102.64,0,9);age=0;q.next(10);
            }
            case 7->{
                if(age++<43){motors();q.delay=3;return;}
                System.out.println("FROSTBASES TOOLS offline "+w.getBlockState(DRILL.east())+" "+w.getBlockState(HAND.east(2))+" stock="+units(HAND));
                check(w.getBlockState(DRILL.east()).is(Blocks.STONE) && w.isEmptyBlock(HAND.east(2)) &&
                    units(HAND)==1,"drill or deployer bypassed embargo or lost a plank");
                check(frozen,"carrier continued through held cells");
                pass("moving store kept in escrow, outside line blocked, drill and deployer left wall and stock alone");
                System.out.println("FROSTBASES EXPECT REJOIN");q.next(16);
            }
            case 8->{
                q.owner=w.getServer().getPlayerList().getPlayerByName("LuckyLocal1");
                if(q.owner==null || q.owner.tickCount<22)return;
                check(!RaidPolicy.frozen(w,EDGE),"unfrozen at return");
                age=0;q.next(4);
            }
            case 9->{
                if(age++<43){motors();q.delay=3;return;}
                System.out.println("FROSTBASES TOOLS return "+w.getBlockState(DRILL.east())+" "+w.getBlockState(HAND.east(2))+" stock="+units(HAND));
                check(w.isEmptyBlock(DRILL.east()) && w.getBlockState(HAND.east(2)).is(Blocks.OAK_PLANKS) &&
                    units(HAND)==0,"normal online automation disabled");
                check(((Container)w.getBlockEntity(CHEST.east())).getItem(0).getCount()==5,"chest changed");
                lineUp();age=0;q.next(10);
            }
            case 10->{
                if(age++<35){turn(FAR.above());turn(NEAR.above());q.delay=3;return;}
                q.next(20);
            }
            case 11->{
                trace("home");
                check(stored(FAR)==7 && stored(NEAR)==11 && cargo(FAR)+cargo(NEAR)==0 && !anyLoose(),
                    "barrels not delivered intact");
                check(w.getBlockState(FAR.east(6)).is(Blocks.BARREL) && w.getBlockState(NEAR.east(6)).is(Blocks.BARREL),
                    "wrong resting place");
                check(w.getEntitiesOfClass(Entity.class,new AABB(EDGE).inflate(14),e->
                    e.isAlive() && e instanceof CreateBridge.Carriage).isEmpty(),"stranded moving storage");
                pass("both physical loads delivered exactly once, ordinary automation resumed");
                q.finish();
            }
            default->throw new AssertionError("cargo phase");
        }
    }
}
