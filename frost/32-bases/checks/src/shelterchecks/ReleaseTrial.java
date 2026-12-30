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

/** Private, disposable scenarios. No fixture hooks in the production devices. */
final class ReleaseTrial {
    final PowerTrial t;
    ReleaseTrial(PowerTrial t){this.t=t;}
    static void schedule(PowerTrial t,String mode){
        var r=new ReleaseTrial(t);
        switch(mode){
            case "crossing"->r.crossing();
            case "guidebare","guide13"->GuideTrial.schedule(t,mode);
            case "stage13","gear13"->StageTrial.schedule(t,mode);
            case "polar13"->PolarTrial.schedule(t);
            case "details13"->PolarDetails.schedule(t);
            case "floor13"->new FloorTrial(t).sequence();
            case "traps13"->new AisleTrial(t).gameplay();
            case "foley13"->FoleyTrial.schedule(t);
            case "private13"->PrivateTrial.schedule(t);
            case "roof13"->RoofTrial.schedule(t);
            case "workshop13"->MotorTrial.schedule(t);
            case "shift13"->KeyTrial.schedule(t);
            case "user13"->new CitySample(t).schedule();
            case "finish13","yard13"->new CitySample(t).upgraded(mode.equals("yard13"));
            case "flow13"->IceTrial.schedule(t);
            case "clip13"->ReelTrial.schedule(t);
            case "tour13","lab13","starter13"->FirstVisit.schedule(t,mode);
            case "props13"->r.survey();
            case "show13"->{
                for(String part:java.util.List.of("lancer","blower","trip","sluice","tester"))
                    t.run(()->{shot="lesson-"+part;});
            }
            default->throw new IllegalArgumentException(mode);
        }
    }

    void survey(){
        t.run(()->{t.select(0);t.hand(ItemStack.EMPTY);t.view(148.7,61,16.3,148.7,62.2,17.4);t.delay=65;});
        t.photo("iron-safe",148.7,61,16.3,148.7,62.32,18.55);
        t.photo("iron-core",147.4,61,15.1,147.5,62.0,17.55);
        t.photo("iron-plant",163.8,61,10.1,165.1,61.76,12.46);
        t.photo("iron-work",171.2,61,-4.7,171.1,62.2,-7.7);
        t.photo("iron-shelf",121.5,61,6.7,121.5,62.6,10.7);
        t.photo("iron-grille",157.7,61,5,157.7,61.7,8);
        t.photo("iron-gate",161.6,61,7.3,161.4,62.65,11.8);
    }

    ItemStack item(String id,int count){
        var stack=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id.contains(":")?id:"frostbases:"+id)),count);
        check(!stack.isEmpty(),"missing item "+id);
        return stack;
    }
    void install(BlockPos at,String name,Direction face){
        var kit=item(name,1);
        var block=((BlockItem)kit.getItem()).getBlock();
        var state=block.defaultBlockState();
        if(state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))state=state.setValue(BlockStateProperties.HORIZONTAL_FACING,face);
        if(state.hasProperty(BlockStateProperties.FACING))state=state.setValue(BlockStateProperties.FACING,face);
        if(name.equals("cell"))CustomData.update(DataComponents.CUSTOM_DATA,kit,n->n.putInt("remaining_fe",70000));
        check(t.w.hasChunkAt(at) && t.w.setBlockAndUpdate(at,state),"place "+name+" "+at);
        block.setPlacedBy(t.w,at,state,t.p,kit);
        check(t.node(at).type().id().equals(name),"node "+name);
    }
    BlockHitResult pick(BlockPos at,Vec3 relative){
        var eye=t.p.getEyePosition();
        var hit=t.w.clip(new ClipContext(eye,at.getCenter().add(relative),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,t.p));
        check(hit.getType()==HitResult.Type.BLOCK && hit.getBlockPos().equals(at),"actual ray to "+at+" hit "+hit.getBlockPos()+" "+hit.getLocation());
        return hit;
    }
    void tap(BlockHitResult hit){
        var result=t.p.gameMode.useItemOn(t.p,t.w,t.p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        check(result.consumesAction(),"hit "+hit.getBlockPos()+" with "+t.p.getMainHandItem());
    }
    void operation(BlockPos at,Vec3 panel,int... buttons){
        t.hand(ItemStack.EMPTY);tap(pick(at,panel));
        check(t.p.containerMenu instanceof StationMenu,"cabinet "+at+" "+t.p.containerMenu);
        for(int button:buttons)check(t.p.containerMenu.clickMenuButton(t.p,button),"control "+button+" "+at);
        t.p.closeContainer();
    }

    private static final BlockPos GUN=new BlockPos(160,61,11), FAN=new BlockPos(158,61,8);
    int rounds(){return t.node(GUN).dial()>>4&7;}
    float before;
    void line(){t.view(161.2,61,5.75,160.5,61.65,11.4);}
    void fan(){t.view(158.5,61,5.96,158.5,61.55,8);}
    // The amber lesson, beam and gate stay in place. Temporary side service hatch only on this copy.
    private void crossing(){
        t.run(()->{
            t.p.setGameMode(GameType.SURVIVAL);
            t.select(0);line();t.delay=45;
        });
        t.run(()->{
            for(int y=0;y<2;y++){
                t.w.setBlockAndUpdate(GUN.south().above(y),Blocks.AIR.defaultBlockState());
                for(int z=5;z<=7;z++)t.w.setBlockAndUpdate(new BlockPos(158,61+y,z),Blocks.AIR.defaultBlockState());
            }
            install(GUN.below(),"cable",Direction.NORTH);
            install(GUN.below().west(),"cell",Direction.NORTH);
            install(GUN.below().east(),"cell",Direction.NORTH);
            install(GUN.below().north(),"cell",Direction.NORTH);
            install(GUN,"lancer",Direction.NORTH);
            install(FAN.below(),"cable",Direction.EAST);
            install(FAN.below().north(),"cell",Direction.NORTH);
            install(FAN.below().south(),"cell",Direction.SOUTH);
            install(FAN,"blower",Direction.EAST);
            install(FAN.east(),"grille",Direction.EAST);
            t.view(160.67,61,13.8,160.67,61.32,11.9);t.delay=20;
        });
        t.run(()->{
            t.hand(item("round",4));
            var h=pick(GUN,new Vec3(.17,-.35,.20));
            var target=TurretHandle.pick(t.node(GUN),t.p.getEyePosition(),h);
            check(target!=null && target.x()>=8,"rear tray "+h.getDirection()+" "+h.getLocation());
            tap(h);check(t.p.getMainHandItem().isEmpty(),"loaded 4 measured cartridges");
            t.delay=8;
        });
        t.run(()->{
            operation(GUN,new Vec3(0,.15,0),SettingDial.FUNCTION+2);t.delay=8;
        });
        t.run(()->{
            operation(GUN,new Vec3(0,.15,0),StationMenu.SWITCH);
            line();t.delay=50;
        });
        t.run(()->{
            check(rounds()==4 && (t.node(GUN).dial()&3)==3,"live sentry in corridor "+t.node(GUN).dial());
            before=t.p.getHealth();t.badge(true);t.delay=51;
        });
        t.run(()->{
            check(rounds()==3 && t.p.getHealth()<before,"single hit at beam room "+rounds()+" health "+t.p.getHealth()+" dial "+t.node(GUN).dial());
            pass("hit, owner exempt, health "+before+" -> "+t.p.getHealth());
            t.hand(new ItemStack(Items.SHIELD));pointer=true;useHeld=true;t.delay=20;
        });
        t.run(()->{
            check(t.p.isBlocking(),"real client held shield");
            before=t.p.getHealth();t.delay=119;
        });
        t.run(()->{
            check(rounds()==2 && t.p.getMainHandItem().getDamageValue()>0 && t.p.getHealth()>=before,"shield intercept "+rounds()+" health "+t.p.getHealth()+" wear "+t.p.getMainHandItem().getDamageValue());
            pass("actual shield intercepted second shot, wear "+t.p.getMainHandItem().getDamageValue());
            useHeld=false;t.delay=5;
        });
        t.run(()->{pointer=false;t.badge(false);fan();t.delay=14;});
        t.run(()->{
            t.hand(item("mist_dose",1));tap(pick(FAN,new Vec3(0,-.10,-.43)));
            check(t.p.getMainHandItem().isEmpty(),"mist loaded from service aisle");t.delay=7;
        });
        t.run(()->{
            operation(FAN,new Vec3(0,.36,-.45),SettingDial.FUNCTION+1);
            line();t.delay=31;
        });
        t.run(()->{before=t.p.getHealth();t.badge(true);t.delay=47;});
        t.run(()->{
            check(rounds()==2 && t.p.getHealth()>=before,"mist interrupts target at same coordinates");
            pass("grille obscured firing lane, exit via side passage");
            t.view(158.5,61,5.96,158.5,62,8);t.delay=8;
        });
        t.run(()->{t.badge(false);pass("left beam room with two charges remaining");});
    }
}
