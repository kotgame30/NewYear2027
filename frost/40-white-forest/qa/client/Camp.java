package fw.forestproof;
import static fw.forestproof.ForestProof.*;
import static fw.forestproof.Probe.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec3;

final class Camp {
    static final BlockPos home=new BlockPos(1694,135,-1518);
    static int t;
    static List<String> failures=new ArrayList<>();
    static void test(boolean check,String key){
        if(!check)failures.add(key);
        log("CAMP "+(check?"OK ":"FAIL ")+key+" at="+p.position()+" bed="+p.getRespawnPosition());
    }
    static void jump(Vec3 v){
        p.setGameMode(GameType.SURVIVAL);
        p.teleportTo(l,v.x,v.y,v.z,0,0);
        p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;p.hurtMarked=true;
    }
    static void tick(){
        if(!p.isAlive())return;
        switch(++t){
            case 1->{
                for(int i=-4;i<=4;i++)for(int j=-4;j<=4;j++)l.setBlockAndUpdate(home.offset(i,-1,j),Blocks.STONE.defaultBlockState());
                var q=Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.NORTH);
                l.setBlock(home.south(),q.setValue(BedBlock.PART,BedPart.FOOT),18);
                l.setBlock(home,q.setValue(BedBlock.PART,BedPart.HEAD),18);
                p.setRespawnPosition(Level.OVERWORLD,home,12,false,false);
                log("BED ready, keepInventory="+l.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY));
                jump(at(-2.5,184,104.5));
            }
            case 45->{
                test(marked().contains("threshold"),"threshold");
                jump(spots.get("16"));
            }
            case 95->{
                test(p.position().distanceTo(spots.get("16"))<2&&home.equals(p.getRespawnPosition()),"room 16 without bed replacement");
                p.kill();
            }
            case 125->{
                test(p.position().distanceTo(spots.get("16"))<2.1,"room 16 respawn");
                test(home.equals(p.getRespawnPosition())&&!p.isRespawnForced(),"original bed retained");
                test(marked().contains("threshold"),"threshold retained");
                jump(spots.get("22"));
            }
            case 171->{
                test(p.position().distanceTo(spots.get("22"))<2.1,"room 22");
                p.kill();
            }
            case 207->{
                test(p.position().distanceTo(spots.get("22"))<2.1,"room 22 respawn");
                test(home.equals(p.getRespawnPosition()),"bed still present");jump(at(-5.5,184,122.5).add(140,-82,-12));
            }
            case 257->{
                jump(new Vec3(1691.5,135,-1515.5));
            }
            case 289->{test(p.blockPosition().distSqr(home)<30,"outside forest");p.kill();}
            case 327->{
                test(p.blockPosition().distSqr(home)<6&&home.equals(p.getRespawnPosition()),"bed respawn outside forest");
                exit("camp failures="+failures);
            }
        }
    }
}
