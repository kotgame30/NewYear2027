package shelterchecks;

import frostbases.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import static shelterchecks.PowerTrial.check;
import static shelterchecks.PowerTrial.pass;

/** Temporary rigs in PowerTrial's private, disposable world. No calls to
 * private air logic. Read material counters from real saves and public dials. */
final class AirTrial {
    private final PowerTrial t;
    private static final BlockPos HUB=new BlockPos(145,80,40);
    private static final Direction SOUTH=Direction.SOUTH;
    private AirTrial(PowerTrial t){this.t=t;}
    static void schedule(PowerTrial t,String mode){
        var lab=new AirTrial(t);
        t.run(()->{
            t.select(0);
            t.view(142.5,79,40.5,145.5,80.5,40.5);
            for(int x=-7;x<=7;x++)for(int z=-6;z<=10;z++){
                var p=HUB.offset(x,-2,z);
                check(t.w.hasChunkAt(p) && t.w.getBlockState(p).isAir(),"clean elevated rig "+p);
                t.w.setBlockAndUpdate(p,Blocks.POLISHED_TUFF.defaultBlockState());
            }
            t.delay=14;
        });
        switch(mode){
            case "air"->lab.room();
            case "airgear"->lab.drive();
            case "duct"->lab.duct();
            case "flush13"->lab.flush();
            default->throw new IllegalArgumentException(mode);
        }
    }
    private static ItemStack item(String id){
        var stack=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("frostbases:"+id)));
        check(!stack.isEmpty(),"registered "+id);return stack;
    }
    private static BlockState create(String id){
        var state=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:"+id)).defaultBlockState();
        check(!state.isAir(),"Create "+id);return state;
    }
    private void mount(BlockPos at,String name,Direction face){
        var kit=item(name);
        var block=((BlockItem)kit.getItem()).getBlock();
        var state=block.defaultBlockState();
        if(state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))state=state.setValue(BlockStateProperties.HORIZONTAL_FACING,face);
        if(state.hasProperty(BlockStateProperties.FACING))state=state.setValue(BlockStateProperties.FACING,face);
        if(name.equals("cell"))CustomData.update(DataComponents.CUSTOM_DATA,kit,n->n.putInt("remaining_fe",64000));
        check(t.w.setBlockAndUpdate(at,state),"mount "+name);
        block.setPlacedBy(t.w,at,state,t.p,kit);
        check(t.node(at).type().id().equals(name),"node "+name);
    }
    private void bench(){
        mount(HUB.below(),"cable",SOUTH);
        mount(HUB.below().west(),"cell",SOUTH);
        mount(HUB.below().east(),"cell",SOUTH);
        mount(HUB,"blower",SOUTH);
        t.delay=10;
    }
    private void tap(ItemStack stack,boolean shell){
        t.view(142.5,79,40.5,145,80.5,40.5);t.hand(stack);
        Vec3 point=HUB.getCenter().add(-.5,shell?.38:0,0);
        var result=t.p.gameMode.useItemOn(t.p,t.w,t.p.getMainHandItem(),InteractionHand.MAIN_HAND,
            new BlockHitResult(point,Direction.WEST,HUB,false));
        check(result.consumesAction(),"use side "+stack);
        t.delay=8;
    }
    private void menu(int button){
        tap(ItemStack.EMPTY,true);
        check(t.p.containerMenu instanceof StationMenu,"cabinet opens");
        check(t.p.containerMenu.clickMenuButton(t.p,button),"air button "+button);
        t.p.closeContainer();
    }
    private void load(String id){
        tap(item(id),false);
        check(t.p.getMainHandItem().isEmpty(),"accepted "+id);
    }
    private CompoundTag tank(){
        return t.node(HUB).saveWithoutMetadata(t.w.registryAccess()).getCompound("post").getCompound("air");
    }
    private void north(BlockPos pos){
        var at=pos.getCenter();t.view(at.x,79,at.z-2.85,at.x,at.y,at.z);t.hand(ItemStack.EMPTY);
    }
    private void settings(BlockPos pos){
        north(pos);t.p.setShiftKeyDown(true);
        try{t.use(pos);}finally{t.p.setShiftKeyDown(false);}
        check(t.p.containerMenu instanceof StationMenu,"cabinet "+pos);
    }
    private void set(BlockPos pos,int button){
        settings(pos);
        check(t.p.containerMenu.clickMenuButton(t.p,button),"setting "+button+" "+pos);
        t.p.closeContainer();t.delay=9;
    }
    private void pull(BlockPos handle,boolean down){
        north(handle);
        Vec3 at=handle.getCenter().add(0,ControlFace.handleOffset(down)/16,-.5);
        var hit=new BlockHitResult(at,Direction.NORTH,handle,false);
        check(ControlFace.pick(t.node(handle),t.p.getEyePosition(),hit)!=null,"reachable grip");
        t.p.gameMode.useItemOn(t.p,t.w,t.p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        check(t.p.containerMenu==t.p.inventoryMenu,"one physical command");t.delay=11;
    }
    private void flush(){
        var handle=HUB.east(4);var box=handle.east();var hatch=handle.west();
        var lamp=hatch.above(2);var dock=box.above().north();
        var jet=HUB.east();var unused=HUB.east(2);
        int[] left={0};
        var feeds=new BlockPos[]{HUB.below().west(),HUB.below().north(2),box.south().east()};
        t.run(()->{
            for(int x=-3;x<=2;x++)for(int y=-1;y<=2;y++)for(int z=1;z<=6;z++){
                if(x>-3 && x<2 && y<2 && z>1 && z<6)continue;
                t.w.setBlockAndUpdate(HUB.offset(x,y,z),Blocks.GLASS.defaultBlockState());
            }
            for(int i=0;i<5;i++)mount(HUB.east(i).north().below(),"cable",SOUTH);
            for(var p:new BlockPos[]{HUB.below(),jet.below(),unused.below(),handle.below(),handle.south(),
                box.south(),box.above()})mount(p,"cable",SOUTH);
            for(var feed:feeds)mount(feed,"cell",SOUTH);
            mount(HUB,"blower",SOUTH);mount(HUB.south(),"grille",SOUTH);
            mount(jet,"diffuser",SOUTH);mount(jet.south(),"grille",SOUTH);
            mount(unused,"blower",Direction.WEST);mount(handle,"escape",Direction.NORTH);
            mount(box,"distributor",Direction.NORTH);mount(dock,"charger",Direction.NORTH);
            t.w.setBlockAndUpdate(hatch.below(),Blocks.POLISHED_TUFF.defaultBlockState());
            north(hatch);t.hand(t.kit("hatch_standard"));
            t.p.gameMode.useItemOn(t.p,t.w,t.p.getMainHandItem(),InteractionHand.MAIN_HAND,
                new BlockHitResult(hatch.below().getCenter().add(0,.5,0),Direction.UP,hatch.below(),false));
            check(t.node(hatch).type()==PowerType.HATCH,"mechanical exit");
            mount(lamp.south(),"cell",SOUTH);mount(lamp,"lamp",Direction.NORTH);
            t.delay=16;
        });
        t.run(()->{
            north(dock);t.hand(Part.PACK.stack());t.use(dock);
            check(t.p.getMainHandItem().isEmpty(),"real portable battery");t.delay=14;
        });
        t.run(()->{
            check(t.node(dock).localRate()>0 && t.node(lamp).localRate()==2,"workshop and independent lamp");
            set(unused,SettingDial.LINE+1);
        });
        t.run(()->set(handle,SettingDial.FUNCTION+3));
        t.run(()->{
            north(jet);t.hand(item("mist_dose"));t.use(jet);
            check(t.p.getMainHandItem().isEmpty(),"valve loaded");t.delay=10;
        });
        t.run(()->set(jet,StationMenu.SWITCH));
        t.run(()->load("mist_dose"));
        t.run(()->load("mist_dose"));
        t.run(()->load("air_filter"));
        t.run(()->{menu(SettingDial.FUNCTION+1);t.delay=11;});
        t.run(()->{set(jet,StationMenu.PUFF);t.delay=3;});
        t.run(()->{
            left[0]=tank().getInt("cells");
            check(left[0]>48 && left[0]<96 && (t.node(HUB).dial()&1<<17)!=0,"actual injection "+tank());
            check((t.node(jet).dial()&4)!=0 && t.node(jet).dial()>>>23==1,"pending valve warning");
            pull(handle,false);t.delay=44;
        });
        t.run(()->{
            check((t.node(handle).dial()&4)!=0 && t.node(dock).localRate()==0 && t.node(lamp).localRate()==2,
                "upper workshop branch off, independent lamp on");
            check(tank().getInt("cells")==left[0] && tank().getInt("filter")==384-(96-left[0]),
                "metered extraction, no spray or refund "+tank());
            check(t.node(jet).dial()>>>23==1 && (t.node(jet).dial()&4)==0,"cancel before debit");
            check((t.node(unused).dial()&5)==0,"other channel remains idle");
            settings(handle);t.delay=13;
        });
        t.run(()->{
            var r=PowerTrial.reading;
            check(r.getBoolean("washing") && r.getInt("washFans")==1 && r.getInt("washClosed")==1 &&
                r.getBoolean("washed"),"purge report "+r);
            PowerTrial.shot="ui-flush";
            pass("manual handle cancels pending atomizer, cuts the charger, pays to clear the occupied volume");
        });
        t.run(()->menu(SettingDial.FUNCTION+1));
        t.run(()->{
            check((t.node(HUB).dial()&1<<17)==0 && tank().getInt("cells")==left[0],"handle blocks rearming");
            pull(handle,true);
        });
        t.run(()->{
            check(t.node(dock).localRate()==0 && tank().getInt("cells")==left[0],"no automatic restart");
            for(var at:feeds)t.w.removeBlock(at,false);
            t.delay=16;
        });
        t.run(()->{
            check(t.node(HUB).localRate()==0 && t.node(lamp).localRate()==2,"independent egress lighting");
            north(hatch);t.use(hatch);
            check(GateBlock.open(t.w.getBlockState(hatch)),"physical hatch with dead main circuit");
            pass("other line isolated, manual return, light and door without main power");
        });
    }
    private void room(){
        t.run(()->{
            for(int x=-3;x<=2;x++)for(int y=-1;y<=2;y++)for(int z=0;z<=5;z++){
                if(x>-3 && x<2 && y<2 && z>0 && z<5)continue;
                if(x==0 && z==0 && y==0)continue;
                t.w.setBlockAndUpdate(HUB.offset(x,y,z+1),Blocks.GLASS.defaultBlockState());
            }
            bench();mount(HUB.south(),"grille",SOUTH);
        });
        t.run(()->load("mist_dose"));
        t.run(()->{
            check(tank().getInt("cells")==48 && (t.node(HUB).dial()&4)==0,"loading does not release");
            tap(ItemStack.EMPTY,false);
        });
        t.run(()->{
            check((t.node(HUB).dial()&4)!=0 && (t.node(HUB).dial()&(1<<11))==0,"first touch is exhaust "+t.node(HUB).status()+" dial "+t.node(HUB).dial()+" fe "+t.node(HUB).localRate());
            menu(SettingDial.FUNCTION+1);t.delay=13;
        });
        t.run(()->{
            int n=tank().getInt("cells");
            check(n>0 && n<48 && n%6==0,"front progresses in metered steps "+n);
            pass("front in sealed room, tank "+n);t.delay=35;
        });
        t.run(()->{
            check(tank().getInt("cells")==0,"one portion used");
            load("air_filter");
        });
        t.run(()->{menu(105);t.delay=28;});
        t.run(()->{
            check(tank().getInt("filter")==336 && tank().getInt("cells")==0,"48 cells filtered once, no positive loop "+tank());
            pass("4x4x3 supply and exhaust, filter wear and dry stock");
            for(int x=-5;x<=4;x++)for(int y=-1;y<=2;y++)for(int z=1;z<=10;z++){
                if(z==1 && x==0 && y==0)continue;
                boolean rim=x==-5 || x==4 || y==2 || z==1 || z==10;
                t.w.setBlockAndUpdate(HUB.offset(x,y,z),(rim?Blocks.GLASS:Blocks.AIR).defaultBlockState());
            }
            t.delay=10;
        });
        t.run(()->load("mist_dose"));
        t.run(()->{menu(SettingDial.FUNCTION+1);t.delay=45;});
        t.run(()->tap(ItemStack.EMPTY,true));
        t.run(()->{
            check(PowerTrial.reading.getInt("airCount")==48 && tank().getInt("cells")==0,
                "one fourth of large chamber "+PowerTrial.reading);
            t.p.closeContainer();t.delay=8;
        });
        for(int i=0;i<3;i++)t.run(()->load("mist_dose"));
        t.run(()->menu(101));t.run(()->menu(101));
        t.run(()->{menu(SettingDial.FUNCTION+1);t.delay=126;});
        t.run(()->tap(ItemStack.EMPTY,true));
        t.run(()->{
            check(PowerTrial.reading.getInt("airCount")==192 && tank().getInt("cells")==0,
                "four portions in 8x8x3 "+PowerTrial.reading);
            check(t.p.containerMenu.clickMenuButton(t.p,105),"emergency exhaust");
            t.delay=100;
        });
        t.run(()->{
            check(PowerTrial.reading.getInt("airCount")==0 && tank().getInt("cells")==48 &&
                tank().getInt("sealed")==0 && tank().getInt("filter")==144,"no new sealed packs "+tank());
            pass("8x8x3 requires four portions, single 1/4 recovery, no sealed packet");t.p.closeContainer();t.delay=7;
        });
        var door=HUB.offset(0,-1,5);
        t.run(()->{
            for(int x=-4;x<=3;x++)for(int y=-1;y<=1;y++)t.w.setBlockAndUpdate(HUB.offset(x,y,5),Blocks.GLASS.defaultBlockState());
            var state=Blocks.OAK_DOOR.defaultBlockState();
            t.w.setBlock(door,state,2);
            t.w.setBlockAndUpdate(door.above(),state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
            check(t.w.getBlockState(door).is(Blocks.OAK_DOOR),"ordinary partition door");t.delay=10;
        });
        for(int i=0;i<2;i++)t.run(()->load("mist_dose"));
        t.run(()->{menu(SettingDial.FUNCTION+1);t.delay=72;});
        t.run(()->{
            check(tank().getInt("cells")==72,"closed door holds back new supply "+tank());
            change(door,true);t.delay=19;
        });
        int[] before={0};
        t.run(()->{
            before[0]=tank().getInt("cells");
            check(before[0]>0 && before[0]<72,"open door admits fresh front");
            change(door,false);t.delay=21;
        });
        t.run(()->{
            check(tank().getInt("cells")==before[0],"new supply stops at the leaf");
            tap(ItemStack.EMPTY,true);check(t.p.containerMenu.clickMenuButton(t.p,105),"extract near side only");t.delay=52;
        });
        t.run(()->{
            int behind=PowerTrial.reading.getInt("airCount");
            check(behind>0 && behind==72-before[0]-2,"pocket remains beyond closed door "+PowerTrial.reading);
            change(door,true);t.delay=32;
        });
        t.run(()->{
            check(PowerTrial.reading.getInt("airCount")==0,"extract after reopening");
            pass("moving door isolates old mist and stops fresh supply");
            t.p.closeContainer();t.delay=9;
        });
        legacy();
    }
    private void legacy(){
        var flask=HUB.west(2);
        int[] previous={0,0};
        t.run(()->{
            previous[0]=tank().getInt("filter");previous[1]=tank().getInt("cells");
            for(int x=-4;x<=3;x++)for(int y=-1;y<=1;y++)t.w.removeBlock(HUB.offset(x,y,5),false);
            mount(flask.below(),"cable",SOUTH);mount(flask.below().west(),"cell",SOUTH);
            mount(flask,"diffuser",SOUTH);
            mount(flask.south(),"duct",SOUTH);
            for(var side:new Direction[]{Direction.EAST,Direction.WEST}){
                mount(flask.relative(side).south(),"duct",SOUTH);
                mount(flask.relative(side).south(2),"grille",SOUTH);
            }
            t.view(143.5,79,38.5,143.5,80.5,40.5);t.delay=13;
        });
        for(int i=0;i<3;i++)t.run(()->{
            t.hand(item("mist_dose"));t.use(flask);check(t.p.getMainHandItem().isEmpty(),"load direct valve");t.delay=9;
        });
        t.run(()->{
            check(t.node(flask).dial()>>>23==3,"three direct charges");
            t.hand(ItemStack.EMPTY);t.p.setShiftKeyDown(true);
            try{t.use(flask);}finally{t.p.setShiftKeyDown(false);}
            check(t.p.containerMenu instanceof StationMenu && t.p.containerMenu.clickMenuButton(t.p,StationMenu.SWITCH),
                "ordinary direct valve armed");t.delay=12;
        });
        t.run(()->{
            check(t.p.containerMenu.clickMenuButton(t.p,StationMenu.PUFF),"detached jets");t.delay=38;
        });
        t.run(()->{
            check(t.node(flask).dial()>>>23==1,"one portion on each of two active nozzles "+t.node(flask).dial());
            t.delay=49;
        });
        t.run(()->{
            check(tank().getInt("filter")<previous[0] && tank().getInt("cells")==previous[1],
                "extractor removes old plume without credit "+tank());
            pass("two direct nozzles spend two portions, legacy mist wears filter without recovery");t.p.closeContainer();
        });
    }
    private void change(BlockPos at,boolean open){
        var state=t.w.getBlockState(at);
        ((net.minecraft.world.level.block.DoorBlock)state.getBlock()).setOpen(t.p,t.w,state,at,open);
    }
    private void drive(){
        var fan=HUB.north();var shift=fan.north();var motor=shift.north();
        var cold=HUB.south().east(2);var lamp=HUB.south().west(2);
        t.run(()->{
            bench();
            mount(HUB.south(),"duct",SOUTH);
            mount(HUB.south().west(),"grille",Direction.WEST);mount(HUB.south().east(),"grille",Direction.EAST);
            t.w.setBlockAndUpdate(lamp.above(),Blocks.SEA_LANTERN.defaultBlockState());
            t.w.setBlockAndUpdate(fan,create("encased_fan").setValue(BlockStateProperties.FACING,SOUTH));
            t.w.setBlockAndUpdate(shift,create("gearshift").setValue(BlockStateProperties.AXIS,Direction.Axis.Z));
            t.w.setBlockAndUpdate(motor,create("creative_motor").setValue(BlockStateProperties.FACING,SOUTH));
            t.delay=36;
        });
        t.run(()->{
            // The test motor uses Create's own public speed control.
            try{
                var be=t.w.getBlockEntity(motor);
                var setting=be.getClass().getField("generatedSpeed").get(be);
                setting.getClass().getMethod("setValue",int.class).invoke(setting,64);
            }catch(ReflectiveOperationException error){throw new AssertionError(error);}
            t.delay=14;
        });
        t.run(()->tap(ItemStack.EMPTY,false));
        long[] snow={0};
        int[] direction={0},charge={0};
        t.run(()->{
            int dial=t.node(HUB).dial();direction[0]=dial&(1<<11);
            check((dial&(1<<19))!=0 && (dial&4)!=0 && t.node(HUB).localRate()==0,"real fan coupled "+dial);
            charge[0]=t.node(HUB.below().east()).charge()+t.node(HUB.below().west()).charge();
            t.w.setBlockAndUpdate(shift.above(),Blocks.REDSTONE_BLOCK.defaultBlockState());t.delay=26;
        });
        t.run(()->{
            int dial=t.node(HUB).dial();
            check((dial&4)!=0 && (dial&(1<<11))!=direction[0],"actual gearshift reverses airflow "+dial);
            check(charge[0]==t.node(HUB.below().east()).charge()+t.node(HUB.below().west()).charge(),"motor cannot bill FE");
            check(!t.node(HUB).saveWithoutMetadata(t.w.registryAccess()).getCompound("post").contains("airSnow"),
                "no snow without winter inlet");
            t.w.setBlockAndUpdate(cold.below(2),Blocks.PACKED_ICE.defaultBlockState());
            t.w.setBlockAndUpdate(cold.below(),Blocks.SNOW_BLOCK.defaultBlockState());t.delay=15;
        });
        t.run(()->{t.w.removeBlock(shift.above(),false);t.delay=42;});
        t.run(()->{
            snow[0]=t.node(HUB).saveWithoutMetadata(t.w.registryAccess()).getCompound("post").getLong("airSnow");
            check(snow[0]>0 && t.node(cold.west()).saveWithoutMetadata(t.w.registryAccess()).getCompound("post").getLong("airSnow")==snow[0],
                "actual outdoor frost and lamp "+t.node(HUB).status()+" light "+t.w.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,lamp)+" rain "+t.w.isRaining());
            t.w.setBlockAndUpdate(shift.above(),Blocks.REDSTONE_BLOCK.defaultBlockState());t.delay=42;
        });
        t.run(()->{
            check(t.node(HUB).saveWithoutMetadata(t.w.registryAccess()).getCompound("post").getLong("airSnow")==snow[0],
                "first snow is rate limited");
            pass("first snow needs strong reversal, lamp and outdoor snow, both cooldowns persisted");
            t.w.removeBlock(motor,false);t.delay=25;
        });
        t.run(()->{
            check((t.node(HUB).dial()&4)==0 && t.node(HUB).localRate()==0,"stopped shaft blocks FE fallback");
            t.w.setBlockAndUpdate(fan,create("encased_fan").setValue(BlockStateProperties.FACING,Direction.EAST));t.delay=15;
        });
        t.run(()->{
            check((t.node(HUB).dial()&8)!=0 && t.node(HUB).localRate()==0,"wrong orientation is a fault");
            t.w.removeBlock(fan,false);t.delay=16;
        });
        t.run(()->{
            int dial=t.node(HUB).dial();
            check((dial&4)!=0 && (dial&(1<<11))==0 && t.node(HUB).localRate()>0,"safe electrical exhaust on decouple");
            pass("Create drive, gearshift, mechanical stop and safe FE return");
        });
    }
    private void duct(){
        var junction=HUB.south(2);var left=junction.west();var right=junction.east();
        t.run(()->{
            bench();
            mount(junction,"duct",SOUTH);mount(left,"damper",Direction.WEST);
            mount(left.west(),"grille",Direction.WEST);mount(right,"duct",SOUTH);
            mount(right.east(),"grille",Direction.EAST);
            mount(HUB.south(),"duct",SOUTH);t.delay=14;
        });
        t.run(()->load("mist_dose"));
        t.run(()->{menu(SettingDial.FUNCTION+1);t.delay=13;});
        t.run(()->{
            check((t.node(left.west()).dial()&4)!=0 && (t.node(right.east()).dial()&4)!=0,"both outlets flow");
            t.delay=32;
        });
        t.run(()->{
            check(tank().getInt("cells")==0,"only one total charge");
            t.p.setItemSlot(EquipmentSlot.HEAD,ItemStack.EMPTY);
            t.hand(item("respirator"));
            t.p.gameMode.useItem(t.p,t.w,t.p.getMainHandItem(),InteractionHand.MAIN_HAND);
            t.delay=6;
        });
        t.run(()->{
            var mask=t.p.getItemBySlot(EquipmentSlot.HEAD);
            check(mask.getItem() instanceof Respirator && Respirator.left(mask)==0,"ordinary head slot");
            t.hand(item("air_filter"));
            t.p.gameMode.useItem(t.p,t.w,t.p.getMainHandItem(),InteractionHand.MAIN_HAND);
            check(Respirator.left(mask)==384 && t.p.getMainHandItem().isEmpty(),"filter actually installed");
            pass("two duct branches, common charge, survival mask and filter");
            t.view(148.5,79,42.5,145.5,79.7,42.5);t.badge(true);t.delay=25;
        });
        t.run(()->{
            var mask=t.p.getItemBySlot(EquipmentSlot.HEAD);
            int old=Respirator.left(mask),used=Respirator.CAPACITY-old;
            check(used>=8 && used<=12 && used%4==0,"hostile breaths metered once per ten ticks "+used);
            t.badge(false);
            t.hand(t.kit("air_filter"));
            check(t.p.getMainHandItem().getCount()==3,"three clean cartridges per craft");
            t.p.gameMode.useItem(t.p,t.w,t.p.getMainHandItem(),InteractionHand.MAIN_HAND);
            int returned=0;
            var bag=t.p.getInventory();
            for(int i=0;i<bag.getContainerSize();i++){
                var item=bag.getItem(i);
                if(item.getItem() instanceof Respirator.Cartridge && Respirator.left(item)==old)returned+=item.getCount();
            }
            check(Respirator.left(mask)==Respirator.CAPACITY && t.p.getMainHandItem().getCount()==2 &&
                returned==1,"one used cartridge recovered, one new installed "+returned);
            pass("hostile smoke consumes the fitted cartridge in intervals, swapping conserves the remaining charge");
            // Turn the left end round a corner and lay a walkway level with
            // both openings. Only the approaches use a test teleport.
            for(int x=-5;x<=5;x++)for(int z=2;z<=7;z++)
                t.w.setBlockAndUpdate(HUB.offset(x,-1,z),Blocks.POLISHED_TUFF.defaultBlockState());
            mount(left.west(),"duct",SOUTH);mount(left.west().south(),"grille",SOUTH);t.delay=13;
        });
        t.run(()->grip(right.east(),Direction.EAST));
        t.run(()->grip(left.west().south(),SOUTH));
        t.run(()->{
            t.view(148.43,80,42.5,143.5,80.8,42.5);t.delay=8;
        });
        t.run(()->{drive=1;t.delay=106;});
        t.run(()->{
            check(drive==2 && t.p.getPose()==net.minecraft.world.entity.Pose.SWIMMING &&
                t.p.getX()>144 && t.p.getX()<144.98,"physical entry, T branch and damper "+drive+" "+t.p.position()+" "+t.p.getPose());
            t.w.setBlockAndUpdate(left.above(),Blocks.REDSTONE_BLOCK.defaultBlockState());t.delay=11;
        });
        t.run(()->{
            check(t.w.getBlockState(left).getValue(BlockStateProperties.OPEN),"cannot shut on a crawling player");
            drive=3;t.delay=92;
        });
        t.run(()->{
            check(drive==5 && t.p.getZ()>44.45 && t.p.getX()<144 && t.p.getForcedPose()==null &&
                t.p.getPose()!=net.minecraft.world.entity.Pose.SWIMMING,"normal exit round corner "+drive+" "+t.p.position()+" "+t.p.getPose());
            check(!t.w.getBlockState(left).getValue(BlockStateProperties.OPEN),"closes after exit");
            pass("key-driven survival crawl, junction, held damper, right-angle turn and pose release");drive=0;
        });
    }
    private void grip(BlockPos at,Direction face){
        var from=at.getCenter().relative(face,2.1);
        var target=at.getCenter().relative(face,.5).add(0,.388,0);
        t.view(from.x,80,from.z,target.x,target.y,target.z);t.hand(ItemStack.EMPTY);
        t.p.gameMode.useItemOn(t.p,t.w,t.p.getMainHandItem(),InteractionHand.MAIN_HAND,new BlockHitResult(target,face,at,false));
        check(t.w.getBlockState(at).getValue(BlockStateProperties.OPEN),"actual grille grip "+at);
        t.delay=10;
    }
    private static volatile int drive;
    @net.neoforged.fml.common.EventBusSubscriber(modid="frostbases_checks",value=net.neoforged.api.distmarker.Dist.CLIENT)
    public static final class Keys {
        @net.neoforged.bus.api.SubscribeEvent
        public static void crawl(net.neoforged.neoforge.client.event.ClientTickEvent.Post e){
            if(drive==0 || !"duct".equals(System.getProperty("frostbases.check")))return;
            var mc=net.minecraft.client.Minecraft.getInstance();
            if(mc.player==null || !mc.hasSingleplayerServer())return;
            var p=mc.player;
            if(drive==1 && p.getX()<144.78)drive=2;
            if(drive==3 && p.getX()<143.53)drive=4;
            if(drive==4 && p.getZ()>44.82)drive=5;
            if(drive!=5)p.setYRot(drive==4?0:90);
            mc.options.keyShift.setDown(drive==1 && p.getX()>147.53);
            mc.options.keyUp.setDown(drive==1 || drive==3 || drive==4);
        }
    }
}
