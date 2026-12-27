package d03;

import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

/**
 * Client only. Follow side aisles after discharging the original steam line.
 * Look at the barrel, right click the real pick result and read the container packet.
 * No server inventory access, commands, synthetic items or slot operations.
 */
final class CacheTour {
    final Walk run;
    final Map<String,BlockPos> goals=new LinkedHashMap<>();
    int settle;
    String pending;
    CacheTour(Walk actor)throws Exception{
        run=actor;
        for(var line:Files.readAllLines(Path.of("stores.txt"))){
            var v=line.split(" ");
            int[] p=Arrays.stream(v).mapToInt(Integer::parseInt).toArray();
            if(p.length<6||p.length%2!=0)throw new IllegalArgumentException(line);
            var legs=new ArrayList<Vec3>();
            for(int i=4;i<p.length;i+=2)legs.add(Walk.at(p[i],p[i+1]));
            String key=p[0]==0?"return":"box"+v[0];
            if(p[0]!=0)goals.put(key,new BlockPos(p[1],p[2],p[3]));
            run.add(key,legs);
        }
        if(goals.size()!=11||new HashSet<>(goals.values()).size()!=11)throw new IllegalArgumentException("Expected 10+1 unique caches");
    }
    boolean act(String key){
        BlockPos at=goals.get(key);
        if(at==null)return false;
        var m=run.m;
        var eye=m.player.getEyePosition();
        var center=Vec3.atCenterOf(at);
        run.q.look(center);
        m.gameRenderer.pick(1);
        if(run.hold==4)run.q.shot("approach-"+key);
        if(run.hold>102){run.fail("menu timeout "+key+" "+m.hitResult);return true;}
        if(run.hold%18==6&&m.hitResult instanceof BlockHitResult pick&&pick.getType()==HitResult.Type.BLOCK&&pick.getBlockPos().equals(at)){
            double d=eye.distanceTo(pick.getLocation());
            if(!m.level.getBlockState(at).is(Blocks.BARREL)||d>m.player.blockInteractionRange()||
               !m.player.containerMenu.getCarried().isEmpty()){
                run.fail("invalid pick "+key);return true;
            }
            pending=key;settle=0;
            var result=m.gameMode.useItemOn(m.player,InteractionHand.MAIN_HAND,pick);
            System.out.printf(Locale.US,"D03 BOX PICK %s target=%d,%d,%d range=%.3f face=%s result=%s%n",
                    key,at.getX(),at.getY(),at.getZ(),d,pick.getDirection(),result);
        }
        return true;
    }
    boolean menu(){
        var m=run.m;
        if(pending==null||!(m.player.containerMenu instanceof ChestMenu chest)||m.screen==null)return false;
        run.stop();run.age++;
        if(++settle<6)return true;
        if(!run.names.get(run.leg).equals(pending)||chest.getRowCount()!=3||!chest.getCarried().isEmpty()||
           chest.getContainer().getContainerSize()!=27||!m.player.isAlive()){
            run.fail("invalid container for "+pending);return true;
        }
        run.q.shot("menu-"+pending);
        int slots=0;
        for(int i=0;i<27;i++){
            var stack=chest.getSlot(i).getItem();
            if(stack.isEmpty())continue;
            var data=(CompoundTag)stack.save(m.player.registryAccess());
            data.putByte("Slot",(byte)i);
            System.out.println("D03 BOX ITEM "+pending+" "+data);
            slots++;
        }
        System.out.println("D03 BOX VIEW "+pending+" slots="+slots+" menu="+chest.containerId);
        m.player.closeContainer();
        settle=0;pending=null;
        run.advance();
        return true;
    }
}
