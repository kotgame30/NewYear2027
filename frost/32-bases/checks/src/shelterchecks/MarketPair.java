package shelterchecks;

import frostbases.*;
import static frostbases.RaidPolicy.Action.*;
import static frostbases.StationMenu.*;
import static shelterchecks.Scenario.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.BlockHitResult;

/** A real shared power run in a disposable two-client home. The installer
 * owns the middle cable. The customer owns the collar and both instruments. */
final class MarketPair {
    private static final BlockPos CORE=new BlockPos(96,10,96);
    private static final BlockPos POST=CORE.east(4).south(3), SOCKET=POST.south();
    private static final BlockPos WIRE=SOCKET.west(), CELL=WIRE.west(), EYE=WIRE.north();
    private static final BlockPos LOOP=POST.east(2);
    private final Scenario q;
    private final ServerLevel w;
    private final ServerPlayer master,worker;
    private int power;
    MarketPair(Scenario q,ServerLevel w){
        this.q=q;this.w=w;
        master=q.owner;worker=q.guest;
    }
    private PowerNode node(BlockPos at){return (PowerNode)w.getBlockEntity(at);}
    private CompoundTag state(BlockPos at){return node(at).saveWithoutMetadata(w.registryAccess());}
    private CompoundTag panelState(){
        return panelState(master);
    }
    private CompoundTag panelState(ServerPlayer who){
        try{
            var last=StationMenu.class.getDeclaredField("last");
            last.setAccessible(true);
            who.containerMenu.broadcastChanges();
            return (CompoundTag)last.get(who.containerMenu);
        }catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
    }
    private void closed(){
        check(worker.containerMenu==worker.inventoryMenu && !RaidPolicy.permits(worker,CORE,CONFIGURE) &&
            !RaidPolicy.permits(worker,CORE,READ_CONTROLLER),"no post, controller or administration rights");
    }
    private void positions(){
        q.position(master,POST);
        q.position(worker,POST.east());
    }
    private void setup(){
        q.position(master,CELL);
        var battery=q.recipe("cell_standard");
        CustomData.update(DataComponents.CUSTOM_DATA,battery,t->t.putInt("remaining_fe",60000));
        q.hand(master,battery);
        var foot=CELL.below();
        master.gameMode.useItemOn(master,w,battery,InteractionHand.MAIN_HAND,
            new BlockHitResult(foot.getCenter().add(0,.5,0),Direction.UP,foot,false));
        check(node(CELL).charge()==60000,"actual charged cell");
        q.position(worker,WIRE);q.place(worker,WIRE,"cable_standard");
        q.position(master,SOCKET);q.place(master,SOCKET,"cable_standard");
        q.position(worker,POST.east(2));
        q.position(master,EYE);q.place(master,EYE,"beam_standard");
        q.position(master,POST);q.place(master,POST,"sentry_standard");
        positions();
    }
    private void collar(boolean open){
        tap(open?-.33:-.08);
        check((state(SOCKET).getInt("sleeves")!=0)==open,"physical collar open="+open);
    }
    private void tap(double x){
        master.teleportTo(w,SOCKET.getX()+.5,10,SOCKET.getZ()+2.85,180,25);
        q.hand(master,Part.CUTTERS.stack());
        var point=SOCKET.getCenter().add(x,0,.1875);
        var hit=new BlockHitResult(point,Direction.SOUTH,SOCKET,false);
        master.gameMode.useItemOn(master,w,master.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
    }
    private void open(){
        positions();q.hand(master,Part.SPANNER.stack());q.use(master,POST);
        check(master.containerMenu instanceof StationMenu,"customer opens the post");
    }
    private void key(int id){
        check(master.containerMenu instanceof StationMenu m && m.clickMenuButton(master,id),"customer button "+id);
    }
    private void order(){
        if(master.containerMenu==master.inventoryMenu)open();
        positions();key(PERMIT);
        check(panelState().getString("near").equals(worker.getGameProfile().getName()),"visible named customer choice");
    }
    private void issue(){
        var view=panelState();
        check(view.getString("joint").contains("запад") && !view.getBoolean("unavailable"),"exact collar "+view);
        key(DELIVERY+9);
        check(!state(POST).getCompound("post").hasUUID("permit"),"temporary mounting right not saved as read access");
    }
    private int stock(){return state(POST).getCompound("post").getInt("stock");}
    private void use(ItemStack stack){
        q.hand(worker,stack);q.use(worker,POST);closed();
    }
    private void unchanged(){
        check(node(POST).dial()%2==0 && stock()==3 && state(SOCKET).getInt("sleeves")!=0 &&
            state(WIRE).getInt("sleeves")==0 && state(WIRE).getUUID("owner").equals(worker.getUUID()) &&
            state(POST).getUUID("owner").equals(master.getUUID()),"stock and ownership remain personal");
    }
    void step(){
        switch(q.phase){
            case 1->{
                q.place(master,CORE,"core_standard");q.use(master,CORE);
                check(panel(master).view().title().equals("Новое убежище"),"registration");
                q.next(1);
            }
            case 2->{
                if(!RaidPolicy.permits(master,CORE,READ_CONTROLLER))return;
                check(!master.isCreative() && !worker.isCreative(),"two survival players");
                master.closeContainer();setup();q.next(16);
            }
            case 3->{
                check((node(EYE).dial()&3)==3 && state(WIRE).getUUID("owner").equals(worker.getUUID()),"guest cable carries power");
                q.position(master,EYE);q.hand(master,ItemStack.EMPTY);master.setShiftKeyDown(true);
                try{q.use(master,EYE);}finally{master.setShiftKeyDown(false);}
                check(master.containerMenu instanceof StationMenu && panelState().getString("mount").contains("Чужая опора"),
                    "foreign support identified locally without a player name");
                master.closeContainer();
                q.position(worker,EYE);q.hand(worker,ItemStack.EMPTY);q.use(worker,EYE);closed();
                positions();q.next(10);
            }
            case 4->{order();q.next(3);}
            case 5->{key(ASSIGN);q.next(3);}
            case 6->{
                key(DELIVERY+2);
                use(ItemStack.EMPTY);
                check(stock()==0 && worker.getMainHandItem().isEmpty(),"empty hand identifies the tray without a debit");
                check(state(POST).getCompound("post").getString("delivery").equals("SNOWBALLS"),"existing supply format");
                q.next(9);
            }
            case 7->{
                use(new ItemStack(Items.BRICK,2));
                check(worker.getMainHandItem().getCount()==2 && stock()==0,"wrong item untouched");
                q.next(9);
            }
            case 8->{
                check(panelState().getString("status").contains("Не принято"),"local failure receipt");
                use(new ItemStack(Items.SNOWBALL,3));q.next(9);
            }
            case 9->{
                check(worker.getMainHandItem().isEmpty() && stock()==3 && panelState().getString("status").contains("принято") &&
                    !state(POST).getCompound("post").hasUUID("permit"),"single paid delivery and customer receipt");
                check(!state(POST).getCompound("post").contains("markEnd") &&
                    state(POST).getCompound("post").getList("log",10).isEmpty(),"safe delivery leaves no raid or powered log");
                use(new ItemStack(Items.SNOWBALL));
                check(stock()==3 && worker.getMainHandItem().getCount()==1,"second attempt refused");
                master.closeContainer();collar(true);
                pass("one order, two visible receipts, no controller, repeated deposit blocked");
                q.next(12);
            }
            case 10->{order();q.next(3);}
            case 11->{key(ASSIGN);q.next(3);}
            case 12->{key(ASSIGN);q.next(3);}
            case 13->{issue();q.next(3);}
            case 14->{
                key(PERMIT);use(Part.REPAIR_KIT.stack());
                check(worker.getMainHandItem().getCount()==1,"withdrawn work order");unchanged();q.next(10);
            }
            case 15->{order();q.next(3);}
            case 16->{key(ASSIGN);q.next(3);}
            case 17->{key(ASSIGN);q.next(3);}
            case 18->{issue();master.closeContainer();collar(false);q.next(9);}
            case 19->{collar(true);positions();q.next(10);}
            case 20->{
                use(Part.REPAIR_KIT.stack());
                check(worker.getMainHandItem().getCount()==1,"stale collar revision refused");unchanged();
                pass("withdrawal and remade joint both reject old work orders");q.next(9);
            }
            case 21->{order();q.next(3);}
            case 22->{key(ASSIGN);q.next(3);}
            case 23->{key(ASSIGN);q.next(3);}
            case 24->{issue();q.next(9);}
            case 25->{
                use(Part.SPANNER.stack());unchanged();
                for(int i=0;i<36;i++)if(worker.getInventory().getItem(i).isEmpty())
                    worker.getInventory().setItem(i,new ItemStack(Items.COBBLESTONE,64));
                q.next(9);
            }
            case 26->{
                use(Part.REPAIR_KIT.stack().copyWithCount(2));
                check(worker.getMainHandItem().getCount()==1 && worker.getInventory().getFreeSlot()<0 &&
                    state(SOCKET).getInt("sleeves")==0 && stock()==3 && (node(POST).dial()&1)==0,
                    "one collar restored, no arming, personal ammunition unchanged");
                q.next(10);
            }
            case 27->{
                check(!panelState().contains("guest") && panelState().getString("status").contains("Муфта соединена"),
                    "work permit exhausted");
                use(Part.REPAIR_KIT.stack());
                check(worker.getMainHandItem().getCount()==1,"work cannot repeat");
                power=node(CELL).charge();key(SWITCH);master.closeContainer();q.next(14);
            }
            case 28->{
                check((node(POST).dial()&3)==3 && node(CELL).charge()<power && stock()==3 &&
                    state(WIRE).getUUID("owner").equals(worker.getUUID()),"owner starts real load across shared cable");
                use(Part.SPANNER.stack());closed();
                pass("one paid repair with full bag, owner's switch, actual power restored through foreign support");
                open();
                check(!panelState().contains("mark"),"no false alarm from crew");
                key(SettingDial.FUNCTION+2);q.next(5);
            }
            case 29->{
                key(SWITCH);master.closeContainer();
                q.position(master,POST.west(3));q.position(worker,POST);
                q.next(49);
            }
            case 30->{
                check(stock()==3 && !state(POST).getCompound("post").contains("markEnd") &&
                    (node(POST).dial()&8)!=0, "8 FE cell cannot run a 1 FE beam and an 8 FE thrower together");
                q.position(master,EYE);
                q.hand(master,ItemStack.EMPTY);master.setShiftKeyDown(true);
                try{q.use(master,EYE);}finally{master.setShiftKeyDown(false);}
                key(SWITCH);master.closeContainer();
                check((node(POST).dial()&1)==1,"only the sensor was disconnected");
                q.position(master,POST.west(3));q.next(92);
            }
            case 31->{
                check(stock()==2 && state(POST).getCompound("post").getLong("markEnd")>0 &&
                    !node(POST).getUpdateTag(w.registryAccess()).contains("markEnd"),"spent snow in the private housing");
                open();key(SWITCH);q.next(9);
            }
            case 32->{
                check(panelState().getString("mark").contains("Снег"),"snow clue remains with the switch open");
                order();q.next(4);
            }
            case 33->{
                key(ISSUE);q.hand(worker,ItemStack.EMPTY);q.use(worker,POST);q.next(7);
            }
            case 34->{
                check(worker.containerMenu instanceof StationMenu && !panelState(worker).contains("mark"),
                    "read-only guest sees no private inspection detail");
                worker.closeContainer();key(PERMIT);master.closeContainer();
                q.hand(master,Part.TESTER.stack());q.use(master,POST);
                check(!state(POST).getCompound("post").contains("markEnd") && stock()==2,"tester kept the other rounds");
                q.position(worker,POST.west(2));q.position(master,LOOP);q.place(master,LOOP,"snare_standard");
                q.next(8);
            }
            case 35->{
                q.hand(master,new ItemStack(Items.STRING,2));q.use(master,LOOP);
                q.hand(master,Part.SPANNER.stack());q.use(master,LOOP);
                key(SWITCH);master.closeContainer();q.position(worker,LOOP.east());
                q.next(8);
            }
            case 36->{
                q.hand(worker,Part.CUTTERS.stack());q.use(worker,LOOP);closed();
                var post=state(LOOP).getCompound("post");
                check(post.getInt("stock")==1 && post.getBoolean("cutThread") && !post.getBoolean("on"),
                    "one physical loop clipped while the snare was armed");
                q.use(master,LOOP);q.next(6);
            }
            case 37->{
                check(panelState().getString("mark").contains("Срез нити") && !panelState().contains("by"),
                    "cut thread, no inferred actor");
                master.closeContainer();q.hand(master,Part.TESTER.stack());q.use(master,LOOP);
                check(!state(LOOP).getCompound("post").contains("markEnd") &&
                    state(LOOP).getCompound("post").getInt("stock")==1,"no free thread on inspection");
                pass("discharged snow and a clipped snare are distinct, owner-only and clear without material gain");
                q.position(worker,POST.west(2));
                q.position(master,SOCKET.east());q.place(master,SOCKET.east(),"cable_standard");q.next(12);
            }
            case 38->{collar(true);q.next(10);}
            case 39->{
                tap(.33);
                check(Integer.bitCount(state(SOCKET).getInt("sleeves"))==2,"two open collars on one socket");
                q.next(10);
            }
            case 40->{order();q.next(4);}
            case 41->{key(ASSIGN);q.next(4);}
            case 42->{key(ASSIGN);q.next(4);}
            case 43->{
                var first=panelState();
                check(first.getString("joint").contains("запад") && first.getInt("confirm")==DELIVERY+9,
                    "first open arm on the shared cable");
                key(ASSIGN);q.next(4);
            }
            case 44->{
                var second=panelState();
                check(second.getString("joint").contains("восток") && second.getInt("confirm")!=DELIVERY+9 &&
                    !master.containerMenu.clickMenuButton(master,DELIVERY+9),"stale first choice cannot issue second repair");
                q.next(4);
            }
            case 45->{key(panelState().getInt("confirm"));q.next(8);}
            case 46->{
                use(Part.REPAIR_KIT.stack());
                check(worker.getMainHandItem().isEmpty() && state(SOCKET).getInt("sleeves")==1<<Direction.WEST.ordinal()
                    && stock()==2 && (node(POST).dial()&1)==0,"only the chosen eastern arm reconnected");
                pass("two selectable collars, old confirmation refused, one paid junction changed");
                q.finish();
            }
            default->throw new AssertionError("market pair phase "+q.phase);
        }
    }
}
