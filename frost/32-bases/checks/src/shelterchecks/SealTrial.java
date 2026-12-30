package shelterchecks;

import frostbases.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import static frostbases.StationMenu.*;
import static shelterchecks.PowerTrial.*;

/** Isolated emergency branch over the already registered yard. No container,
 * stamp, job, claim, circuit, clock or menu state is forged. Both countdowns
 * must stop with the same cassette, leaving the inhabited house intact. */
final class SealTrial {
    private static final BlockPos PANEL=new BlockPos(139,72,17),BATTERY=PANEL.west().south(),
        DOOR=PANEL.east(12),BOX=new BlockPos(150,61,17),WALL=PANEL.east(4).south(3);
    private static final int[] TAPS={2,5,8,11};
    private final PowerTrial t;
    private StationMenu old;
    private SealTrial(PowerTrial t){this.t=t;}
    static void schedule(PowerTrial t,String mode){new SealTrial(t).plan();}
    private void face(BlockPos pos){
        var c=pos.getCenter();t.view(c.x,72,c.z-2.85,c.x,c.y,c.z);
    }
    private void build(BlockPos at,ItemStack kit,Direction side){
        face(at);t.hand(kit);
        var block=((BlockItem)kit.getItem()).getBlock();
        var support=at.relative(side.getOpposite());
        var hit=new BlockHitResult(support.getCenter().relative(side,.5),side,support,false);
        t.p.setShiftKeyDown(true);
        try{
            var result=t.p.gameMode.useItemOn(t.p,t.w,kit,InteractionHand.MAIN_HAND,hit);
            check(result.consumesAction() && t.w.getBlockState(at).is(block),"real placement "+at+" "+block+" has "+t.w.getBlockState(at));
        }finally{t.p.setShiftKeyDown(false);}
    }
    private void kit(BlockPos at,String name,Direction side){build(at,t.kit(name+"_standard"),side);}
    private void vault(){
        t.view(149.62,61,15.46,150.5,61.66,17.5);t.hand(ItemStack.EMPTY);t.delay=12;
    }
    private void deck(){
        t.select(0);
        check(!t.p.isCreative() && RaidPolicy.permits(t.p,BOX,RaidPolicy.Action.WITHDRAW),"existing survival owner");
        face(PANEL);
        for(var at:BlockPos.betweenClosed(PANEL.offset(-3,-1,-5),DOOR.offset(0,2,4))){
            check(t.w.hasChunkAt(at),"loaded test deck "+at);
            var state=t.w.getBlockState(at);
            // The disposable bench touches two snow-covered pines. This
            // scenario alone trims their crowns inside the measured box.
            check(state.isAir() || state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) ||
                state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK),"clear test deck "+at+" got "+state);
            if(at.getY()==71)t.w.setBlockAndUpdate(at,Blocks.POLISHED_TUFF.defaultBlockState());
            else if(!state.isAir())t.w.removeBlock(at,false);
        }
        t.delay=14;
    }
    private void install(){
        var pack=t.kit("battery_standard");
        CustomData.update(DataComponents.CUSTOM_DATA,pack,tag->tag.putInt("remaining_fe",382000));
        build(BATTERY,pack,Direction.UP);
        for(int i=0;i<12;i++)kit(PANEL.east(i).south(),"cable",Direction.UP);
        kit(PANEL,"last_seal",Direction.UP);
        kit(PANEL.east(),"horn",Direction.NORTH);
        for(var i:TAPS)kit(PANEL.east(i),"lamp",Direction.NORTH);
        kit(DOOR,"hatch",Direction.UP);
        for(int i=0;i<4;i++)build(WALL.east(i),new ItemStack(Items.STONE_BRICKS),Direction.UP);
        t.p.setItemInHand(InteractionHand.OFF_HAND,t.kit("builders_chalk"));
        build(WALL.east(4),new ItemStack(Items.BRICKS),Direction.UP);
        t.p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
        face(PANEL);t.hand(ItemStack.EMPTY);t.delay=32;
    }
    private void panel(ItemStack hand){
        face(PANEL);t.hand(hand);t.use(PANEL);
        check(t.p.containerMenu instanceof StationMenu,"seal menu");t.delay=14;
    }
    private void button(int id){check(t.p.containerMenu.clickMenuButton(t.p,id),"press "+id+" "+reading);}
    private void battery(){
        face(BATTERY);t.hand(ItemStack.EMPTY);t.p.setShiftKeyDown(true);
        try{t.use(BATTERY);}finally{t.p.setShiftKeyDown(false);}
        check(t.p.containerMenu instanceof PowerMenu && t.p.containerMenu.clickMenuButton(t.p,0),"battery isolator");
        t.p.closeContainer();
    }
    private void lamps(boolean running,boolean guide){
        int previous=0;
        for(int i:TAPS){
            var n=t.node(PANEL.east(i));
            check(n.evacuation()==(running?1:0),"alarm "+i+" got "+n.evacuation()+" mode "+n.status());
            check(guide?n.evacuationStep()>previous:n.evacuationStep()==0,
                "physical pulse "+i+" phase="+n.evacuationStep()+" previous="+previous);
            previous=n.evacuationStep();
        }
    }
    private void intact(){
        int dial=t.node(PANEL).dial();
        check((dial&1<<22)!=0 && (dial&4)==0,"cassette survives "+dial);
        check(t.w.getBlockState(WALL).is(Blocks.STONE_BRICKS) && t.w.getBlockState(WALL.east(4)).is(Blocks.BRICKS) &&
            t.w.getBlockEntity(BOX)!=null && !RaidPolicy.permits(t.p,BOX,RaidPolicy.Action.WITHDRAW),
            "private work, chalk and no remote vault rights");
    }
    private void plan(){
        t.run(this::vault);
        t.run(this::deck);
        t.run(this::install);
        t.run(()->{
            check(t.node(PANEL).face()==PowerNode.Face.LIVE,"charged reserve");
            panel(new ItemStack(Items.ENDER_EYE,6));
        });
        t.run(()->{
            check(reading.getInt("stage")==0 && reading.getInt("walls")>=4 && reading.getInt("excluded")>0 &&
                reading.getByteArray("map").length==81 && !reading.contains("impact"),"private survey "+reading);
            check(reading.getBoolean("manual") && reading.getInt("guides")==4 && reading.getBoolean("horn"),
                "escape branch "+reading);
            check(!t.p.containerMenu.clickMenuButton(t.p,CENSUS) && t.p.getMainHandItem().getCount()==6,"no old tender");
            panel(Part.CASSETTE.stack());
        });
        t.run(()->{
            check(reading.getBoolean("loaded") && reading.getInt("stage")==4 && t.p.getMainHandItem().isEmpty(),"seated");
            shot="ui-seal-plan";
        });
        t.run(()->{
            button(CENSUS);
            check(!t.p.containerMenu.clickMenuButton(t.p,ACCEPT),"same tick rejected");
            t.delay=1;
        });
        t.run(()->{
            check(!t.p.containerMenu.clickMenuButton(t.p,ACCEPT),"guard still moving");
            t.delay=11;
        });
        t.run(()->{
            check(reading.getBoolean("released") && reading.getBoolean("current") && reading.getInt("stage")==1,"armed "+reading);
            shot="ui-seal-ready";
        });
        t.run(()->{
            old=(StationMenu)t.p.containerMenu;t.p.closeContainer();
            check(!old.clickMenuButton(t.p,ACCEPT),"stale console");
            t.w.setBlockAndUpdate(PANEL.west(),Blocks.REDSTONE_BLOCK.defaultBlockState());t.delay=25;
        });
        t.run(()->{
            intact();lamps(false,false);
            t.w.removeBlock(PANEL.west(),false);
            pass("private map, fresh menu, duplicate guard, no redstone trigger or retained arm");
            panel(ItemStack.EMPTY);
        });
        t.run(()->{button(CENSUS);t.delay=9;});
        t.run(()->{button(ACCEPT);t.delay=18;});
        t.run(()->{
            check(reading.getInt("stage")==2 && reading.getInt("seconds")>=42,"real notice "+reading);
            lamps(true,true);
            shot="ui-seal-escape";
        });
        t.run(()->{
            t.p.closeContainer();
            t.view(137.5,72,13.4,145.5,72.9,17.4);t.delay=12;
        });
        t.run(()->{shot="seal-branch";});
        t.run(()->{
            check(t.w.setBlockAndUpdate(DOOR.south(),Blocks.SMOOTH_STONE.defaultBlockState()),"block the escape");
            t.delay=19;
        });
        t.run(()->{
            lamps(true,false);
            t.w.removeBlock(DOOR.south(),false);t.delay=19;
        });
        t.run(()->{
            lamps(true,true);
            face(PANEL);t.hand(ItemStack.EMPTY);t.use(PANEL);t.delay=20;
        });
        t.run(()->{
            intact();lamps(false,false);
            pass("actual load, lamps follow the open threshold and stop pointing at a blocked door, empty hand abort");
            panel(ItemStack.EMPTY);
        });
        t.run(()->{button(CENSUS);t.delay=10;});
        t.run(()->{button(ACCEPT);t.p.closeContainer();t.delay=18;});
        t.run(()->{lamps(true,true);battery();t.delay=12;});
        t.run(()->{
            lamps(false,false);face(DOOR);t.hand(ItemStack.EMPTY);t.use(DOOR);
            check(GateBlock.open(t.w.getBlockState(DOOR)),"manual escape works without electricity");
            t.delay=65;
        });
        t.run(()->{battery();t.delay=22;});
        t.run(()->{intact();lamps(false,false);panel(ItemStack.EMPTY);});
        t.run(()->{
            check(reading.getInt("stage")==4 && reading.getBoolean("loaded"),"auto cancellation "+reading);
            button(CARTRIDGE);t.delay=12;
        });
        t.run(()->{
            int count=0;
            for(int i=0;i<36;i++)if(Part.CASSETTE.clean(t.p.getInventory().getItem(i)))count++;
            check(count==1 && !reading.getBoolean("loaded") && reading.getInt("stage")==0,"single cartridge returned");
            t.p.closeContainer();
            vault();
        });
        t.run(()->{
            check(RaidPolicy.permits(t.p,BOX,RaidPolicy.Action.WITHDRAW),"local owner rights still valid");
            pass("manual hatch, automatic power-loss cancellation, safe remains, one cartridge recovered");
        });
    }
}
