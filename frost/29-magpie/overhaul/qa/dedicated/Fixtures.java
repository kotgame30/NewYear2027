package fw.theatre;

import java.io.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.level.block.*;
import static fw.theatre.Pilot.*;

/** Read, never place, the original fixtures. Check a support update on the state
 * value both before and after the approach has ticked for ten in-game minutes.
 */
final class Fixtures {
    private static final Map<BlockPos,Integer> lamps=new LinkedHashMap<>();
    private static int checked;
    private static void read()throws Exception{
        try(var in=new DataInputStream(new BufferedInputStream(Objects.requireNonNull(
            Fixtures.class.getResourceAsStream("/assets/frosttheatre/decor/lanterns.bin"))))){
            if(in.readInt()!=0x474c4f31)throw new IOException("Wrong index");
            int n=in.readUnsignedShort();
            for(int i=0;i<n;i++){
                var pos=SnowPlay.at(in.readShort(),in.readShort(),in.readShort());
                if(lamps.put(pos,in.readUnsignedByte())!=null)throw new IOException("Duplicate "+pos);
            }
            if(in.read()!=-1||n!=375)throw new IOException("Incomplete index");
        }
    }
    private static void audit(){
        int warm=0,cold=0,hanging=0,problems=0;
        for(var item:lamps.entrySet()){
            var pos=item.getKey();
            int style=item.getValue();
            boolean soul=(style&1)!=0,chain=(style&2)!=0;
            if(soul)cold++;else warm++;
            if(chain)hanging++;
            var state=w.getBlockState(pos);
            var side=chain?Direction.UP:Direction.DOWN;
            var support=pos.relative(side);
            var other=w.getBlockState(support);
            if(!state.is(soul?Blocks.SOUL_LANTERN:Blocks.LANTERN)||
                state.getValue(LanternBlock.HANGING)!=chain||
                state.getLightEmission()!=(soul?10:15)||!state.canSurvive(w,pos)
                ||state.updateShape(side,other,w,pos,support)!=state){
                log("fixture problem "+pos.subtract(SnowPlay.BASE)+" style="+style+" "+state+" support="+other);
                problems++;
            }
        }
        log("fixtures t="+t+" warm="+warm+" soul="+cold+" hanging="+hanging+" mismatch="+problems);
        if(problems>0)throw new IllegalStateException("Unstable support or wrong fixture");
        checked++;
    }
    static void step()throws Exception{
        if(t==45){
            read();
            p.teleportTo(-428.5,72.,-3291.5);
            p.setDeltaMovement(0,0,0);p.fallDistance=0;
            audit();
        }
        if(t==6045||t==12045)audit();
        if(t==12045)exit(checked==3&&p.isAlive(),"lamps 375 stayed supported, no light map changes");
    }
}
