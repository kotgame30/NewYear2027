package bench;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.Vec3;
import java.util.*;

final class Stations {
    private static final String[] keys={"sunWest","sunSouth","sunEast"};
    private static final int[] periods={92,78,66};
    private static final Vec3[] beds={new Vec3(2154.5,150,-2815.5),new Vec3(2168.5,150,-2812.5),new Vec3(2182.5,150,-2815.5)};
    private static final Vec3[] vents={new Vec3(2127.5,103,-2840.5),new Vec3(2133.5,103,-2833.5),new Vec3(2134.5,103,-2845.5)};
    private static final BlockPos mark=new BlockPos(2168,123,-2824);
    private final int[] tried=new int[3];
    private int startAt=-1,steamAt=-1;
    private List<Block> preflight;
    private static List<Block> snapshot(ServerLevel w){
        List<Block> state=new ArrayList<>();
        for(var p:BlockPos.betweenClosed(2162,90,-2827,2174,140,-2817))state.add(w.getBlockState(p).getBlock());
        return state;
    }
    private static void at(ServerPlayer p,Vec3 v){
        p.setPos(v.x,v.y,v.z);p.setDeltaMovement(Vec3.ZERO);p.setOnGround(true);
    }
    private static int received(GlassBench b,int n){return ((GlassBench.Defender)b.players.get(n)).contacts;}
    void tick(GlassBench b)throws Exception{
        int tick=b.tick;
        if(tick>1220)throw new AssertionError("station timeout");
        var w=b.w;
        int now=(int)w.getGameTime();
        if(tick==15){
            b.check(w.getBlockState(mark).isAir(),"original optical axis");
            w.setBlockAndUpdate(mark,Blocks.GOLD_BLOCK.defaultBlockState());
            preflight=snapshot(w);
            for(int i=0;i<3;i++)at(b.players.get(i),beds[i]);
            b.set("vent",1);
        }
        if(tick==41){
            b.check(b.value("llglass","well")==0,"lens hidden on a custom save");
            b.check(preflight.equals(snapshot(w)),"custom block cancels the entire skylight plan");
            startAt=now;
        }
        if(startAt<0)return;
        if(steamAt<0){
            int ok=0;
            for(int i=0;i<3;i++){
                var p=b.players.get(i);
                int t=Math.floorMod(now+1,periods[i]);
                at(p,beds[i]);
                // A failed attempt held through the next aligned interval never auto-fires.
                if(tried[i]==0&&t==21){tried[i]=1;p.setShiftKeyDown(true);}
                else if(tried[i]==1&&t==4){
                    b.check(b.value("llglass",keys[i])==0,"holding crouch through the window does not solve bed "+i);
                    p.setShiftKeyDown(false);tried[i]=2;
                }else if(tried[i]==2&&t==7){p.setShiftKeyDown(true);tried[i]=3;}
                else if(tried[i]==3&&t==10){
                    b.check(b.value("llglass",keys[i])==1,"new in-window key press solves bed "+i);
                    p.setShiftKeyDown(false);tried[i]=4;
                }
                if(tried[i]==4)ok++;
            }
            if(ok<3)return;
            b.check(true,"three separate players shared one gallery");
            b.load(2130,-2842,1);b.set("heat",0);
            for(var p:b.players){
                var immunity=ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
                immunity.setAccessible(true);immunity.setInt(p,0);
                p.setInvulnerable(false);
                ((GlassBench.Defender)p).scald=true;
            }
            steamAt=now+(100-Math.floorMod(now,100))+100;
        }
        // Each person takes a turn on a different grate. One stays, one jumps,
        // the last takes the adjacent pressure-free strip. Then suppress the whole line.
        int elapsed=now-steamAt;
        if(elapsed==-1){
            b.check(b.players.stream().allMatch(p->((GlassBench.Defender)p).contacts==0),"no unheated steam damage");
            b.set("heat",1);
        }
        int i=Math.max(0,Math.min(2,(elapsed+8)/33));
        Vec3 v=vents[i];
        at(b.players.get(i),v);at(b.players.get((i+1)%3),v.add(0,1.12,0));at(b.players.get((i+2)%3),v.add(i==0?0:1,0,i==0?1:0));
        for(int j=0;j<3;j++){
            if(elapsed==33*j+23)b.check(received(b,j)==0,"24 tick warning before grate "+j);
            if(elapsed==33*j+25)b.check(received(b,j)==1,"one steam contact on grate "+j);
        }
        if(elapsed==93){
            for(int j=0;j<3;j++)b.check(received(b,j)==1,"jump and sidestep spare player "+j);
            b.set("purge",121);
        }
        if(elapsed==204){
            for(int j=0;j<3;j++)b.check(received(b,j)==1,"purge cancels pressure "+j);
            b.set("purge",0);b.set("drain",1);
        }
        if(elapsed>=204)for(int j=0;j<3;j++)at(b.players.get(j),vents[j]);
        if(elapsed==316){
            for(int j=0;j<3;j++)b.check(received(b,j)==1,"drain prevents restart "+j);
            b.stores();b.end();
        }
    }
}
