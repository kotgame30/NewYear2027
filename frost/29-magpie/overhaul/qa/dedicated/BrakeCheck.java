package fw.theatre;

import java.lang.reflect.Field;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeverBlock;
import static net.minecraft.world.level.block.Blocks.*;
import static fw.theatre.Pilot.*;
import static fw.theatre.SnowPlay.at;

/** Two real server players. The room victories and (on a second run) the failure
 * of the Create interface are fixtures. The train clock and brake are never set.
 */
final class BrakeCheck {
    private static Bot passenger;
    private static StageBrake brake;
    private static Field train,hold,queued;
    private static int first=-1;
    private static final boolean fallback=run.startsWith("brakelever");
    private static final BlockPos rail=at(69,3,57);
    private static void go(Bot a,BlockPos v){
        a.teleportTo(v.getX()+.5,v.getY(),v.getZ()+.5);
        a.setDeltaMovement(0,0,0);a.fallDistance=0;
    }
    private static Field field(Class<?> c,String name)throws Exception{
        var f=c.getDeclaredField(name);f.setAccessible(true);return f;
    }
    private static void require(boolean valid,String name){
        if(!valid)throw new IllegalStateException(name+" t="+t);
    }
    private static void lamps(Block type){
        for(int x:new int[]{65,71})for(int d:new int[]{54,60})
            require(w.getBlockState(at(x,7,d)).is(type),"wrong signal "+type);
    }
    private static boolean lever(){
        return w.getBlockState(StageBrake.HANDLE).getValue(LeverBlock.POWERED);
    }
    static void step()throws Exception{
        if(passenger!=null){
            if(passenger.invulnerableTime>0)--passenger.invulnerableTime;
            passenger.doTick();w.getChunkSource().move(passenger);
        }
        if(t==45){
            for(String gate:new String[]{"jump","light1","light2","lights","masks"})SnowPlay.complete(gate);
            for(String id:cast)SnowPlay.complete(CastTable.clearKey(id));
            RoomFights.recast(w,1);
            train=field(SnowPlay.class,"trainTime");
            brake=(StageBrake)field(SnowPlay.class,"brake").get(null);
            hold=field(StageBrake.class,"hold");
            queued=field(StageBrake.class,"requested");
            if(fallback){
                var fail=StageBrake.class.getDeclaredMethod("manual");
                fail.setAccessible(true);fail.invoke(brake);
                require(!lever(),"lever latched before click");
            }else require(field(StageBrake.class,"rpm").get(brake)!=null,"expected Create");
            go(p,at(92,3,75));
            w.getChunk(rail);
            return;
        }
        if(t<64)return;
        if(t==64){
            require(train.getInt(null)==0,"already moving");
            passenger=spawn(1,rail);
            return;
        }
        int phase=train.getInt(null);
        int h=hold.getInt(brake);
        if(first<0){
            if(phase==1)lamps(REDSTONE_BLOCK);
            if(phase==22)go(passenger,at(73,3,57));
            if(phase==27){
                lamps(SHROOMLIGHT);
                require(use(StageBrake.HANDLE),"crank not hit");
                log("brake request on moving train phase="+phase+" fallback="+fallback);
            }
            if(phase==44){
                require(queued.getBoolean(brake)&&h==0,"must finish cycle before applying brake");
                if(fallback)require(lever(),"lever not latched");
            }
            if(phase==62)lamps(REDSTONE_LAMP);
            if(phase==76)go(passenger,rail);
            if(phase==94)require(use(StageBrake.HANDLE)&&queued.getBoolean(brake),"second request lost");
            if(h==479){
                first=t;
                require(first==173,"short train cycle or delayed brake");
                log("verified braking after full return t="+t);
            }
            require(t<185,"lost train request or failed to wind");
        }
        if(first<0)return;
        int n=t-first;
        if(n<480){
            require(h==479-n&&phase==0,"hold duration");
            lamps(n<400?SEA_LANTERN:SHROOMLIGHT);
            require(passenger.blockPosition().equals(rail)&&hits==0,"unsafe held track");
            if(n==216)require(use(StageBrake.HANDLE),"brake status click");
            if(n%20==0)for(int i=0;i<3;i++)
                require(w.getBlockState(StageBrake.HUB.offset(i-1,1,0)).is(i<3-n/160?SEA_LANTERN:WAXED_CUT_COPPER),"countdown");
        }else if(n==480){
            require(phase==1,"train did not return");
            if(fallback)require(!lever(),"lever stuck");
            lamps(REDSTONE_BLOCK);
            log("verified 480 ticks, four warning lights, controls and rearms");
        }else if(n<518){
            require(hits==0,"premature contact");
        }else if(n==518){
            require(phase==39&&passenger.getHealth()<20&&hits==1,"missing impact");
            go(passenger,at(73,3,57));
        }else if(n==580){
            require(hits==1,"duplicate impact");
            exit(true,"brake "+(fallback?"lever":"Create")+" queued, avoided, held, warned, one contact");
        }
    }
}
