package shelterchecks;

import static shelterchecks.PowerTrial.*;
import static shelterchecks.StreetTrial.pt;
import frostbases.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;

/** Reopen the ordinary finished street. No extra item or block is placed. */
final class FirstVisit {
    final PowerTrial t;
    final StreetTrial a;
    final ReleaseTrial r;
    final BlockPos entry,seal,guardDoor=pt(-9,61,4),press=pt(-10,63,6),clutch=pt(-9,63,6),
        fan=pt(-10,64,8),gear=pt(-11,64,8),reverse=gear.below();
    float initial;
    FirstVisit(PowerTrial t){
        this.t=t;a=new StreetTrial(t);r=a.r;entry=a.entry;seal=entry.above().north();
    }
    static void schedule(PowerTrial t,String mode){
        var test=new FirstVisit(t);
        if(mode.equals("tour13")){test.promenade();test.entrance();test.mill();test.clearLane();}
        else if(mode.equals("lab13")){test.labs();test.shift();}
        else if(mode.equals("starter13"))test.market();
        else throw new IllegalArgumentException(mode);
    }
    void promenade(){
        t.run(()->{
            t.select(0);
            check(t.p.getMainHandItem().isEmpty() && t.p.getInventory().getItem(7).is(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("frostbases:pass"))) &&
                t.p.getInventory().getItem(8).is(Items.WRITTEN_BOOK),"hand, badge and field journal at spawn");
            check(Math.abs(t.p.getX()-143.91)<.5 && Math.abs(t.p.getZ()+8.6)<.5,"actual first view "+t.p.position());
            check(t.p.getHealth()>=18,"healthy and equipped on first entry");
            t.delay=46;
        });
        t.run(()->{shot="first-look";});
        t.photo("street-front",143.45,61,-4.75,138.9,63.9,3.8);
        t.photo("street-stalls",144.97,61,-2.61,149.5,63.2,2.4);
        t.photo("street-press",134.4,61,-1.23,134.3,63.29,4.35);
        t.photo("street-court",135.6,61,-1.95,139.43,62.63,2.19);
        t.photo("street-alley",141.9,61,3.7,140.68,62.57,6.1);
        t.photo("street-pump",133.25,61,6.38,134.75,63.25,5.78);
        t.photo("street-back",139.2,61,8.48,138.36,61.51,7.44);
        t.photo("street-pressroom",135.62,61,8.52,134.24,62.59,6.43);
        t.photo("street-reverse",133.42,61,6.42,134.47,63.81,8.31);
        t.photo("street-watch",138.57,61,3.02,138.88,61.93,7.39);
        t.photo("street-stairs",142.18,61,2.52,144.23,63.21,10.15);
    }
    boolean open(BlockPos pos){return t.w.getBlockState(pos).getValue(BlockStateProperties.OPEN);}
    void door(BlockPos pos){
        var bounds=t.w.getBlockState(pos).getShape(t.w,pos).bounds();
        var hit=r.pick(pos,bounds.getCenter().subtract(.5,.5,.5));
        r.tap(hit);t.delay=7;
    }
    int rounds(){return t.node(a.gun).dial()>>4&7;}
    boolean stowed(){
        var state=t.w.getBlockState(seal);
        boolean stowed=state.toString().contains("retracted=true");
        var shape=state.getShape(t.w,seal);
        var spot=Vec3.atCenterOf(seal);
        check((shape.clip(spot,spot.add(0,0,1),seal)==null)==stowed,"the outline follows the cord");
        return stowed;
    }
    boolean marked(){return t.w.getBlockState(seal).toString().contains("broken=true");}
    boolean bell(){return (t.node(a.bell).dial()&4)!=0;}
    void entrance(){
        t.run(()->{
            t.view(138.47,61,.05,138.5,62.09,2.26);t.delay=10;
            check(!open(entry) && !stowed() && !marked() && !bell() && rounds()==4,"closed door and 4 rounds");
        });
        t.run(()->{shot="street-knock";});
        t.run(()->door(entry));
        t.run(()->{
            check(open(entry) && stowed() && !marked() && !bell() && rounds()==4,"quiet door, owner has not torn the seal");
            pass("opening from the street identifies the owner without ringing");
            shot="street-quiet";
        });
        t.run(()->door(entry));
        t.run(()->{check(!open(entry) && !stowed(),"reclose");t.badge(true);t.delay=6;});
        t.run(()->door(entry));
        t.run(()->{
            check(open(entry) && stowed() && marked() && bell(),"guest breaks the seal and rings the street bell");
            check(t.node(a.bell).localRate()==0,"no hidden bell power");
            pass("guest through same fir door left evidence and triggered passive bell");
            t.view(138.55,61,.33,139.33,62.79,1.96);shot="snap-alarm";
        });
        t.run(()->{
            t.view(138.5,61,3.44,a.gun.getX()+.5,61.51,7.6);t.delay=12;
        });
        t.run(()->{shot="snap-guard";t.delay=28;});
        t.run(()->{
            check(rounds()==3 && t.p.getHealth()>0 && t.p.getHealth()<20,
                "one costly shot with a survivable outcome, ammo "+rounds()+" health "+t.p.getHealth());
            pass("first visitor survives, ammo and health "+rounds()+" / "+t.p.getHealth());
            t.view(137.35,61,3.64,138.13,61.52,6.52);
            t.badge(false);t.delay=8;
        });
    }
    void mill(){
        t.run(()->{
            t.view(134.82,61,3.27,135.52,62.02,4.67);
            initial=t.rpm(fan);
            check(Math.abs(initial)>=16 && Math.abs(t.rpm(press))>=16,"genuine running mill");
            t.delay=15;
        });
        t.run(()->door(guardDoor));
        t.run(()->{
            check(t.w.hasNeighborSignal(clutch) && t.rpm(press)==0 && t.rpm(fan)==initial,"contact cut only kinetic press");
            pass("open guard stops press and leaves air independent");
            shot="street-clutch";
        });
        t.run(()->door(guardDoor));
        t.run(()->{
            check(Math.abs(t.rpm(press))>=16,"closing guard restarts production");
            t.view(134.58,61,8.23,133.54,63.68,8.52);t.delay=8;
        });
        t.run(()->{
            check(t.w.getBlockState(reverse).is(Blocks.LEVER),"ceiling lever");
            var point=t.w.getBlockState(reverse).getShape(t.w,reverse).bounds().getCenter();
            r.tap(r.pick(reverse,point.subtract(.5,.5,.5)));
            t.delay=20;
        });
        t.run(()->{
            check(t.rpm(fan)==-initial && Math.abs(t.rpm(press))>=16,"visible switch reverses shaft "+initial+" -> "+t.rpm(fan));
            pass("gearshift and actual reverse, "+initial+" -> "+t.rpm(fan));
            shot="street-gear";
        });
    }
    void clearLane(){
        var back=pt(-10,61,9);
        t.run(()->{
            t.view(134.55,61,7.38,134.55,62,9.42);
            if(!open(back))door(back);
        });
        t.run(()->{
            check(open(back),"rear door opened from production floor");
            for(int[] at:new int[][]{{-9,5},{-9,6},{-9,7},{-9,8},{-10,8},{-10,9},{-10,10},{-9,10},{-8,10},{-8,11},{-8,12}}){
                int x=144+at[0],z=at[1];
                var walk=new AABB(x+.19,61.01,z+.19,x+.81,62.82,z+.81);
                check(t.w.noCollision(t.p,walk),"clear headroom along service passage "+x+" / "+z);
            }
            t.view(134.51,61,8.52,134.62,62.11,10.43);shot="mill-open";
            pass("a two-block high passage from the moving press to the rear stair");
        });
        t.run(()->{t.view(135.43,61,10.42,136.72,62.24,11.44);shot="mill-out";});
    }
    void lever(BlockPos pos){
        var box=t.w.getBlockState(pos).getShape(t.w,pos).bounds();
        r.tap(r.pick(pos,box.getCenter().subtract(.5,.5,.5)));
        t.delay=8;
    }
    void shift(){
        var jig=pt(-22,62,-32);
        var brake=jig.east();
        var out=jig.below().west();
        var horn=pt(-28,62,-22);
        var nozzle=pt(2,62,-32);
        var tv=pt(-8,62,-32);
        t.run(()->{
            t.view(122.51,61,-30.13,122.55,62.34,-31.32);t.delay=21;
        });
        t.run(()->{
            check(t.w.hasNeighborSignal(jig),"bench held by guard");
            check(((net.minecraft.world.Container)t.w.getBlockEntity(out)).isEmpty(),"empty output");
            shot="lab-brake";
        });
        t.run(()->lever(brake));
        t.run(()->{
            check(!t.w.hasNeighborSignal(jig),"solder released");
            t.delay=104;shot="lab-board";
        });
        t.run(()->{
            var output=(net.minecraft.world.Container)t.w.getBlockEntity(out);
            check(Part.BOARD.is(output.getItem(0)) && output.getItem(0).getCount()>=3,"three boards in barrel "+output.getItem(0));
            pass("real batch from the upper hopper into a barrel, relay and collection");
            lever(brake);
        });
        t.run(()->{t.view(118.65,61,-21.03,116.39,62.54,-21.19);t.delay=10;});
        t.run(()->lever(horn.south()));
        t.run(()->{check((t.node(horn).dial()&4)!=0,"audible lever");
            t.view(118.31,61,-21.02,116.35,62.57,-21.67);shot="snap-lab-alarm";});
        t.run(()->lever(horn.south()));
        t.run(()->{
            t.view(136.86,61,-29.77,136.49,62.67,-31.33);t.delay=12;
        });
        t.run(()->{r.tap(r.pick(tv,new Vec3(0,0,-.08)));
            check(t.p.containerMenu instanceof StationMenu,"view station");t.delay=24;});
        t.run(()->{shot="ui-aperitif";});
        t.run(()->{
            t.p.closeContainer();
            t.view(144.58,61,-30.21,146.17,62.51,-31.31);t.delay=11;
        });
        t.run(()->{
            check((t.node(nozzle).dial()>>>23)==6,"frost at the bar");
            shot="lab-snow";
        });
        t.run(()->{
            var target=r.pick(nozzle,new Vec3(-.327,.0125,.184375));
            r.tap(target);t.delay=7;
        });
        t.run(()->{
            check((t.node(nozzle).dial()&4)!=0,"live frost head");
            t.view(142.36,61,-30.41,145.11,62.43,-31.44);
            t.delay=27;
        });
        t.run(()->{shot="snap-bar";t.delay=14;});
        t.run(()->{
            check(t.node(nozzle).dial()>>>23==5,"one dose spent");
            pass("the drinks counter uses a real finite cold dose");
        });
    }
    net.minecraft.nbt.CompoundTag post(BlockPos at){return t.node(at).saveWithoutMetadata(t.w.registryAccess()).getCompound("post");}
    void take(BlockPos pos,int slot,Item wanted){
        var ray=r.pick(pos,new Vec3(0,.15,-.35));r.tap(ray);
        var menu=t.p.containerMenu;
        check(menu instanceof ChestMenu && menu.getSlot(slot).getItem().is(wanted),"take "+wanted+" at "+pos);
        check(t.p.getMainHandItem().isEmpty(),"empty slot to take "+wanted);
        menu.clicked(slot,0,ClickType.SWAP,t.p);
        check(t.p.getMainHandItem().is(wanted) && !menu.getSlot(slot).hasItem(),"real exchange");
        t.p.closeContainer();
    }
    void market(){
        var board=pt(3,62,1);var delivery=pt(7,62,1);var shelf=pt(5,61,6);
        t.run(()->{
            t.select(0);
            t.view(147.61,61,-1.62,147.45,62.5,1.08);t.delay=28;
        });
        t.photo("stall-prices",149.34,61,-2.61,149.5,62.09,1.08);
        t.run(()->{t.view(147.61,61,-1.62,147.45,62.5,1.08);t.delay=5;});
        t.run(()->{
            r.tap(r.pick(board,new Vec3(0,.04,.493)));
            check(t.p.containerMenu instanceof StationMenu && post(board).getInt("stock")==3,"public counter with three notices");
            var slips=post(board).getList("notices",10);
            check(slips.size()==3 && slips.getCompound(0).getLong("expires")==post(delivery).getLong("until")
                && !slips.getCompound(0).getUUID("author").equals(t.p.getUUID()),"current offer deadline");
            shot="ui-market-board";
        });
        t.run(()->{
            t.p.closeContainer();t.view(150.65,61,-.95,150.5,61.6,1.39);
            t.badge(true);t.delay=9;
        });
        t.run(()->{
            take(delivery.west().below(),0,Items.SNOWBALL);
            check(t.p.getMainHandItem().getCount()==3 && post(delivery).hasUUID("permit") && t.w.getGameTime()<=post(delivery).getLong("until"),"available task at "+t.w.getGameTime());
            t.view(150.85,61,-.94,151.5,62.54,1.33);t.delay=7;
        });
        t.run(()->{shot="stall-delivery";});
        t.run(()->{
            r.tap(r.pick(delivery,new Vec3(0,0,.485)));t.delay=7;
        });
        t.run(()->{
            check(t.p.getMainHandItem().isEmpty() && post(delivery).getInt("stock")==3 && !post(delivery).hasUUID("permit"),"one commission spent as a visitor "+post(delivery));
            pass("a visitor at the stall completed the actual one-off delivery");
            t.view(150.65,61,-.95,150.5,61.6,1.39);t.delay=6;
        });
        t.run(()->{
            take(delivery.west().below(),1,Items.IRON_INGOT);
            t.view(149.34,61,-1.37,149.5,61.38,1.38);t.delay=7;
        });
        t.run(()->{
            r.tap(r.pick(pt(5,61,1),new Vec3(0,.15,-.35)));
            var menu=t.p.containerMenu;
            check(menu instanceof ChestMenu && menu.getSlot(9).getItem().is(Items.IRON_AXE),"axe for exchange");
            menu.clicked(9,0,ClickType.SWAP,t.p);
            check(t.p.getMainHandItem().is(Items.IRON_AXE) && menu.getSlot(9).getItem().is(Items.IRON_INGOT),
                "manual sale with the ordinary barrel");
            t.p.closeContainer();t.select(4);t.delay=5;
        });
        t.run(()->{t.p.gameMode.useItem(t.p,t.w,t.p.getMainHandItem(),InteractionHand.MAIN_HAND);t.delay=7;});
        t.run(()->{
            var rx=(ReceiverMenu)t.p.containerMenu;
            for(int key:new int[]{ReceiverMenu.BAG,ReceiverMenu.SCAN,ReceiverMenu.SELECT})
                check(rx.clickMenuButton(t.p,key),"scan on purchased axe "+key);
            check(rx.found(0),"visible tag in slot 0");shot="ui-stall-found";
        });
        t.run(()->{
            var rx=(ReceiverMenu)t.p.containerMenu;
            check(rx.clickMenuButton(t.p,ReceiverMenu.REMOVE),"remove tag before departure");
            check(!t.p.getInventory().getItem(0).has(net.minecraft.core.component.DataComponents.CUSTOM_DATA),"detached tag");
            t.p.closeContainer();pass("axe in the actual stall can be checked and unmarked");
            t.badge(false);t.select(4);t.view(149.46,61,3.54,148.49,62.48,5.94);
            t.delay=9;
        });
        t.run(()->{shot="market-office";});
        t.run(()->{
            var frames=t.w.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class,new AABB(shelf).inflate(2));
            check(frames.size()==1 && frames.getFirst().getItem().is(Items.RED_TULIP),"pull by the shelf");
            var item=frames.getFirst();
            check(t.p.hasLineOfSight(item),"can see the pull");
            t.p.interactOn(item,InteractionHand.MAIN_HAND);
            check(GateBlock.open(t.w.getBlockState(shelf)),"camouflaged shop exit");
            pass("one turn of the flower opens the shop exit");t.delay=11;
        });
        t.run(()->{shot="market-exit";t.select(4);});
        t.run(()->{
            t.view(146.53,61,8.77,146.52,62.08,7.53);t.delay=8;
        });
        var button=pt(2,62,7);
        var lane=new AABB(button.below()).expandTowards(6.9,1,0);
        t.run(()->{
            var train=t.w.getEntitiesOfClass(net.minecraft.world.entity.vehicle.Minecart.class,lane);
            check(train.size()==1 && train.getFirst().getX()<148.5,"actual cart at west end "+train);
            var point=t.w.getBlockState(button).getShape(t.w,button).bounds().getCenter();
            r.tap(r.pick(button,point.subtract(.5,.5,.5)));
            t.delay=5;
        });
        t.run(()->{
            t.view(148.34,61,8.55,150.35,61.51,7.57);shot="snap-cart";t.delay=37;
        });
        t.run(()->{
            var train=t.w.getEntitiesOfClass(net.minecraft.world.entity.vehicle.Minecart.class,lane);
            check(train.size()==1 && train.getFirst().getX()>150.5,"cart at other side "+train);
            pass("working button across rail "+train.getFirst().getX());
        });
    }
    void labs(){
        t.run(()->{t.select(0);t.view(132.5,61,-10.65,132.5,65,-21);t.delay=62;});
        t.run(()->t.p.setGameMode(net.minecraft.world.level.GameType.SPECTATOR));
        t.photo("lab-workshops",131.54,67,0.17,131.54,66.1,-19);
        t.photo("lab-seats",125.94,63.5,-1.47,131.07,65.6,-19);
        t.run(()->{t.view(126.6,61,-8.75,121.45,66.12,-18.6);t.p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);t.delay=12;});
        t.photo("lab-gru",126.6,61,-8.75,121.45,66.12,-18.6);
        t.photo("lab-doors",138.42,61,-10.22,140.5,65.35,-17.35);
        t.photo("lab-banner",138.11,61,-13.6,140.5,65.48,-18.45);
        t.photo("lab-day",120.7,61,-20.56,121.38,62.5,-25.5);
        t.photo("lab-day-west",122.42,61,-27.72,122.47,62.24,-24.4);
        t.photo("lab-safe",120.04,61,-27.83,120.46,62.19,-24.5);
        t.photo("lab-crew",122.52,61,-26.9,125.45,62,-28.3);
        t.photo("lab-chemist",121.92,61,-25.9,125.6,62.19,-25.43);
        t.photo("lab-alarm",118.5,61,-22.71,116.5,62.52,-21.58);
        t.photo("lab-turbine",118.9,61,-26.4,117.5,61.76,-28.9);
        t.photo("lab-night",140.55,61,-20.62,141.37,62.21,-25.54);
        t.photo("lab-night-east",142.49,61,-27.51,142.54,62.13,-24.62);
        t.photo("lab-twin",142.17,61,-26.33,140.78,62,-29.25);
        t.photo("lab-cabinet",141.6,61,-27.35,140.5,62.17,-24.5);
        t.photo("lab-east-rear",142.78,61,-23.28,141.5,62.1,-25.4);
    }
}
