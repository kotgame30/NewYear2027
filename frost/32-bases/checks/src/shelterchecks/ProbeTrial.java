package shelterchecks;

import frostbases.*;
import static shelterchecks.PowerTrial.check;
import static shelterchecks.PowerTrial.pass;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

/** A disposable high gallery. Build and sheath one conductor, turn around
 * the inner wall and rise to the ceiling. Probe the actually allocated FE. */
final class ProbeTrial {
    private static final BlockPos ROOT=new BlockPos(142,84,20), BANK=ROOT.west(3);
    private static final BlockPos LIGHT=new BlockPos(138,87,17);
    private final PowerTrial t;
    private final ServerPlayer p;
    private BlockPos darkLamp;
    private ProbeTrial(PowerTrial t){this.t=t;p=t.p;}
    static void schedule(PowerTrial t,String mode){
        check(mode.equals("probe13"),"private wraparound probe");
        new ProbeTrial(t).run();
    }
    private void face(BlockPos a,Direction side){
        double x=a.getX()+.5+side.getStepX()*2.75;
        double z=a.getZ()+.5+side.getStepZ()*2.75;
        t.view(x,83,z,a.getX()+.5,a.getY()+.5,a.getZ()+.5);
    }
    private void press(BlockPos at,Direction side,Vec3 hit){
        var use=p.gameMode.useItemOn(p,t.w,p.getMainHandItem(),InteractionHand.MAIN_HAND,
            new BlockHitResult(hit,side,at,false));
        check(use.consumesAction(),"physical contact at "+at+" result "+use);
    }
    private void part(BlockPos at,Direction face,String id){
        face(at,face);
        var stack=t.kit(id+"_standard").copyWithCount(1);
        if(id.equals("cell"))CustomData.update(DataComponents.CUSTOM_DATA,stack,n->n.putInt("remaining_fe",60000));
        t.hand(stack);
        var back=at.relative(face.getOpposite());
        press(back,face,back.getCenter().add(Vec3.atLowerCornerOf(face.getNormal()).scale(.5)));
        check(t.w.getBlockEntity(at) instanceof PowerNode && p.getMainHandItem().isEmpty(),"placed "+id+" "+at);
    }
    private void wire(BlockPos at,Direction face,boolean clad){
        part(at,face,"cable");
        if(!clad)return;
        t.hand(Part.SPANNER.stack());
        press(at,face,at.getCenter().add(Vec3.atLowerCornerOf(face.getNormal()).scale(.1875)));
        check(p.containerMenu instanceof FittingMenu m && m.clickMenuButton(p,FittingMenu.INSERT+14) &&
            m.paid() && t.node(at).lined(),"paid lining "+at+" from "+p.position()+" menu "+p.containerMenu);
        p.closeContainer();
    }
    private void gallery(){
        t.select(0);
        for(int x=136;x<=145;x++)for(int z=10;z<=21;z++)for(int y=82;y<=88;y++){
            var at=new BlockPos(x,y,z);
            check(t.w.hasChunkAt(at) && t.w.getBlockState(at).isAir(),"free upper gallery "+at);
            if(y==82 || y==88 || z==21 || x==145)
                t.w.setBlockAndUpdate(at,(y==82?Blocks.POLISHED_TUFF:Blocks.DEEPSLATE_TILES).defaultBlockState());
        }
        part(BANK,Direction.NORTH,"cell");
        p.getInventory().setItem(14,new ItemStack(Blocks.POLISHED_ANDESITE,16));
        for(int x=140;x<=144;x++)wire(new BlockPos(x,84,20),Direction.NORTH,x>=142);
        for(int z=19;z>=17;z--)wire(new BlockPos(144,84,z),Direction.WEST,true);
        for(int y=87;y>=85;y--)wire(new BlockPos(144,y,17),Direction.WEST,true);
        for(int x=143;x>=139;x--)wire(new BlockPos(x,87,17),Direction.DOWN,true);
        check(p.getInventory().getItem(14).getCount()==2,"paid fourteen real blocks");
        // This pair is under actual masonry, adjacent to the paid flush liner.
        for(int x=140;x<=141;x++){
            var wire=new BlockPos(x,84,20);
            for(var at:new BlockPos[]{wire.north(),wire.above(),wire.below()})
                t.w.setBlockAndUpdate(at,Blocks.STONE_BRICKS.defaultBlockState());
        }
        part(LIGHT,Direction.WEST,"lamp");
        face(ROOT,Direction.NORTH);t.hand(Part.TESTER.stack());t.delay=28;
    }
    private void cut(boolean open){
        face(ROOT,Direction.NORTH);t.hand(Part.CUTTERS.stack());
        press(ROOT,Direction.NORTH,ROOT.getCenter().add(.42,0,-.5));
        check((t.node(ROOT).saveWithoutMetadata(t.w.registryAccess()).getInt("sleeves")!=0)==open,"physical east sleeve "+open);
        t.delay=14;
    }
    private void inspect(String id,int flow,double x,double z,double tx,double ty,double tz){
        t.run(()->{
            face(ROOT,Direction.NORTH);t.hand(Part.TESTER.stack());t.delay=45;
        });
        t.run(()->{
            check(t.node(ROOT).localRate()==flow && (flow==8 || t.node(LIGHT).localRate()==(flow==0?0:2)),
                "actual delivery "+id+" root "+t.node(ROOT).localRate()+" lamp "+t.node(LIGHT).localRate());
            press(ROOT,Direction.NORTH,ROOT.getCenter().add(0,0,-.5));t.delay=30;
        });
        t.run(()->{
            if(flow==8)t.view(x,83,z,darkLamp.getX()+.5,87.5,darkLamp.getZ()+.5);
            else t.view(x,83,z,tx,ty,tz);
            t.delay=6;
        });
        t.run(()->{PowerTrial.shot="field-probe-"+id;pass("private trace "+id+" "+flow+" FE/t");});
    }
    private void run(){
        t.run(this::gallery);
        inspect("wall",2,143.05,15.90,142.50,84.50,20.0);
        inspect("corner",2,141.55,16.55,144.0,84.50,19.5);
        inspect("ceiling",2,140.35,16.45,142.50,87,17.50);
        t.run(()->cut(true));
        inspect("wall-broken",0,142.55,16.35,142.84,84.50,20);
        t.run(()->cut(false));
        t.run(()->{
            for(int x=139;x<=142;x++)part(new BlockPos(x,87,16),Direction.NORTH,"lamp");
            t.delay=12;
        });
        t.run(()->{
            int shorted=0;
            for(int x=138;x<=142;x++){
                var at=x==138?LIGHT:new BlockPos(x,87,16);
                if(t.node(at).localRate()==0){shorted++;darkLamp=at;}
            }
            check(shorted==1,"one of five lamps starved on a real eight FE cell");
        });
        inspect("demand",8,140.30,13.95,142.50,87.30,16.0);
        t.run(()->{t.hand(ItemStack.EMPTY);t.delay=13;});
        t.run(()->{PowerTrial.shot="field-probe-dismissed";pass("tool switch clears all overlays");});
        t.run(()->{face(ROOT,Direction.NORTH);t.badge(true);t.hand(Part.TESTER.stack());t.delay=49;});
        t.run(()->{press(ROOT,Direction.NORTH,ROOT.getCenter().add(0,0,-.5));t.delay=15;});
        t.run(()->{PowerTrial.shot="field-probe-visitor-dismissed";pass("no snapshot for visitor with an identical tester");});
        t.run(()->t.badge(false));
    }
}
