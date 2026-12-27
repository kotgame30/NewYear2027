package lynx.qa;

import java.nio.file.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/** Camera paths wholly in the isolated game world, with the original resource pack,
 * lighting, animated props and regular actors. No offline model render or image warp. */
final class Traverse {
    final List<String> cuts;
    final Recorder recorder=new Recorder();
    int index,t,start;
    String key;
    double[] path;
    Traverse(){
        try{cuts=Files.readAllLines(Path.of("film.csv"));}
        catch(Exception e){throw new IllegalStateException(e);}
    }
    void tick(Minecraft m){
        var srv=m.getSingleplayerServer();
        if(index>=cuts.size()){recorder.close();System.out.println("LYS DONE");m.stop();return;}
        if(++t==1){
            var row=cuts.get(index).split(",");
            key=row[0];
            path=Arrays.stream(row,1,row.length).mapToDouble(Double::parseDouble).toArray();
            if(path.length!=12)throw new IllegalArgumentException(key);
            start=index==0?130:52;
            m.options.hideGui=true;
            System.out.println("LYS FOCUS "+key);
            srv.execute(()->{
                ServerPlayer p=srv.getPlayerList().getPlayers().getFirst();
                p.setGameMode(GameType.SPECTATOR);
                srv.overworld().setDayTime((long)path[11]);
                p.teleportTo(srv.overworld(),path[0],path[1],path[2],(float)path[3],(float)path[4]);
            });
        }
        if(t<start)return;
        if(m.screen!=null||!m.level.hasChunkAt(m.player.blockPosition())){start++;return;}
        int f=t-start,n=(int)path[10];
        double u=(double)f/n;
        double amount=u*.42+.58*u*u*(3-2*u);
        double[] pose=Arrays.copyOf(path,5);
        for(int i=0;i<5;i++)pose[i]+=(path[5+i]-path[i])*amount;
        var p=m.player;
        p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        p.setPos(pose[0],pose[1],pose[2]);
        p.setYRot((float)pose[3]);p.setXRot((float)pose[4]);
        recorder.write(m,"view-"+key);
        if(f==n/2)Survey.frame(m,"hero-"+key);
        if(f>=n-1){recorder.close();t=0;index++;}
    }
}
