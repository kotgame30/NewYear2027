package bench;

import net.minecraft.core.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.*;
import fw.ll.Rekindle;

/** A short test on the actual approach slope in a disposable W11 world.
 * Player item use places and powers real pistons. No protection events are faked.
 * Only the two external support blocks / control stack are staged at startup.
 */
final class Steps {
    static BlockPos rim=new BlockPos(2171,106,-2726),control=new BlockPos(2180,106,-2726);
    static final BlockPos grab=new BlockPos(2171,111,-2733),line=new BlockPos(2171,107,-2729),
            slime=new BlockPos(2171,103,-2723),edge=new BlockPos(2171,101,-2721);
    static boolean protectedHere(BlockPos v){return new Rekindle().inside(v);}
    static void press(GlassBench b,BlockPos v,Direction side,Item item){
        var p=b.players.getFirst();
        var hand=InteractionHand.MAIN_HAND;
        p.setItemInHand(hand,new ItemStack(item));
        Vec3 pick=Vec3.atCenterOf(v).add(Vec3.atLowerCornerOf(side.getNormal()).scale(.5));
        var hit=new BlockHitResult(pick,side,v,false);
        b.check(p.getEyePosition().distanceTo(pick)<4.5,"placement in reach "+item);
        var r=p.gameMode.useItemOn(p,b.w,p.getItemInHand(hand),hand,hit);
        b.check(r.consumesAction(),"placement allowed outside "+item+" "+v.relative(side));
    }
    static void push(GlassBench b,BlockPos v){
        var p=b.players.getFirst();
        b.check(!protectedHere(v.east())&&!protectedHere(v.east(2)),"driver and power outside "+v);
        p.setPos(v.getX()-1.6,v.getY()-1,v.getZ()+.5);
        p.setYRot(-90);p.setYHeadRot(-90);p.setXRot(14);
        press(b,v.east().below(),Direction.UP,Items.PISTON);
        var s=b.w.getBlockState(v.east());
        b.check(s.is(Blocks.PISTON)&&s.getValue(PistonBaseBlock.FACING)==Direction.WEST,"piston faces target "+v+" "+s);
        p.setPos(v.getX()+3.8,v.getY()-1,v.getZ()+.5);
        p.setYRot(90);p.setYHeadRot(90);p.setXRot(6);
        press(b,v.east(),Direction.EAST,Items.REDSTONE_BLOCK);
        b.check(b.w.hasNeighborSignal(v.east()),"piston powered "+v);
        p.setPos(v.getX()+4.4,v.getY()-1,v.getZ()+.5);
    }
    static void device(GlassBench b,BlockPos pos,Direction face,boolean sticky){
        var w=b.w;
        b.check(!protectedHere(pos)&&!protectedHere(pos.above())&&w.getBlockState(pos).isAir()&&w.getBlockState(pos.above()).isAir(),"external fixture "+pos);
        w.setBlockAndUpdate(pos,(sticky?Blocks.STICKY_PISTON:Blocks.PISTON).defaultBlockState().setValue(PistonBaseBlock.FACING,face));
        w.setBlockAndUpdate(pos.above(),Blocks.REDSTONE_BLOCK.defaultBlockState());
        b.check(w.hasNeighborSignal(pos),"powered from outside "+pos);
    }
    static void tick(GlassBench b){
        var w=b.w;
        if(b.tick==22){
            b.load(rim.getX(),rim.getZ(),1);
            b.check(protectedHere(rim)&&protectedHere(rim.above())&&!protectedHere(control),"original W11 stair footprint");
            b.check(w.getBlockState(rim).is(Blocks.OXIDIZED_CUT_COPPER)&&w.getBlockState(rim.above()).is(Blocks.LANTERN),"original rim and lantern");
            b.check(w.getBlockState(rim.west()).isAir(),"walkway clear");
            for(var pos:new BlockPos[]{rim,control}){
                b.check(!protectedHere(pos.east().below())&&w.getBlockEntity(pos.east().below())==null,"exterior test support");
                b.check(w.getBlockState(pos.east()).isAir()&&w.getBlockState(pos.east(2)).isAir(),"clear outside lane "+pos);
                w.setBlockAndUpdate(pos.east().below(),Blocks.STONE.defaultBlockState());
            }
            b.check(w.getBlockState(control).isAir()&&w.getBlockState(control.west()).isAir(),"clear control");
            w.setBlockAndUpdate(control,Blocks.COBBLESTONE.defaultBlockState());
        }
        if(b.tick==29)push(b,control);
        if(b.tick==40){
            b.check(w.getBlockState(control.west()).is(Blocks.COBBLESTONE),"outside piston actually moved its cargo");
            push(b,rim);
        }
        if(b.tick==55){
            boolean rail=w.getBlockState(rim).is(Blocks.OXIDIZED_CUT_COPPER);
            boolean lamp=w.getBlockState(rim.above()).is(Blocks.LANTERN);
            boolean path=w.getBlockState(rim.west()).isAir();
            System.out.printf("BENCH APPROACH rail=%s lamp=%s clear=%s%n",rail,lamp,path);
            if(!b.mode.equals("pistonOld"))b.check(rail&&lamp&&path,"stair rim protected against external piston");
            for(var p:new BlockPos[]{grab,line,slime,edge}){
                b.check(protectedHere(p)&&!protectedHere(p.east())&&w.getBlockState(p).is(Blocks.POLISHED_DEEPSLATE)&&w.getBlockState(p.east()).isAir(),"native rail "+p);
            }
            device(b,grab.east(2),Direction.WEST,true);
            w.setBlockAndUpdate(line.east(),Blocks.COBBLESTONE.defaultBlockState());
            w.setBlockAndUpdate(line.east(2),Blocks.COBBLESTONE.defaultBlockState());
            device(b,line.east(3),Direction.WEST,false);
            w.setBlockAndUpdate(slime.east(),Blocks.SLIME_BLOCK.defaultBlockState());
            device(b,slime.east().north(),Direction.SOUTH,false);
            device(b,edge.east(2),Direction.WEST,false);
        }
        if(b.tick==67){
            b.check(w.getBlockState(edge.east()).is(Blocks.PISTON_HEAD),"ordinary piston can touch the border");
            for(var pos:new BlockPos[]{grab.east(2),line.east(3),slime.east().north(),edge.east(2)})
                w.removeBlock(pos.above(),false);
        }
        if(b.tick==82){
            boolean sticky=w.getBlockState(grab).is(Blocks.POLISHED_DEEPSLATE)&&w.getBlockState(grab.east()).isAir();
            boolean chain=w.getBlockState(line).is(Blocks.POLISHED_DEEPSLATE)&&w.getBlockState(line.west()).isAir();
            boolean side=w.getBlockState(slime).is(Blocks.POLISHED_DEEPSLATE)&&w.getBlockState(slime.east()).is(Blocks.SLIME_BLOCK);
            System.out.printf("BENCH LATERAL sticky=%s chain=%s slime=%s%n",sticky,chain,side);
            if(!b.mode.equals("pistonOld")){
                b.check(sticky,"sticky pull cannot extract wall");
                b.check(chain,"remote push cannot shift wall");
                b.check(side,"lateral slime cannot shift rail");
            }
            b.check(w.getBlockState(edge.east()).isAir()&&w.getBlockState(edge).is(Blocks.POLISHED_DEEPSLATE),"normal border piston retracted");
            b.stores();b.end();
        }
    }
}
