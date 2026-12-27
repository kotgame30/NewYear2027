package magpieqa;

import java.nio.file.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/** Camera takes on a disposable demo world. The empty copper deck gets an
 * authentic call from below. No gate/slider writes or transport commands. */
final class Landing {
    static void call(ServerPlayer p)throws Exception{
        var w=p.serverLevel();
        if(!w.getServer().isSingleplayer()||!Files.isRegularFile(Path.of("gallery.qa"))||
                !Gallery.run.startsWith("plates")||!p.isSpectator())throw new IllegalStateException("profile");
        var start=p.position();
        float yaw=p.getYRot(),pitch=p.getXRot();
        var action=Class.forName("fw.theatre.SnowLift").getDeclaredMethod("use",ServerPlayer.class,boolean.class);
        action.setAccessible(true);
        try{
            p.teleportTo(w,-401.5,-18,-3364.5,0,0);
            p.setGameMode(GameType.SURVIVAL);
            if(!(boolean)action.invoke(null,p,false))throw new IllegalStateException("lift call");
        }finally{
            p.setGameMode(GameType.SPECTATOR);
            p.teleportTo(w,start.x,start.y,start.z,yaw,pitch);
        }
    }
    static int step()throws Exception{
        var field=Class.forName("fw.theatre.Scenery$Hoist").getDeclaredField("step");
        field.setAccessible(true);
        return (int)field.get(null);
    }
    static void check(String id)throws Exception{
        int pos=step();
        System.out.println("GALLERY HOIST "+id+" seen="+pos);
        boolean good=switch(id){
            case "plate_top","plate_gear","plate_well","plate_apex","plate_scale"->pos==42;
            case "plate_descent"->pos>26&&pos<42;
            case "plate_half"->pos>10&&pos<=26;
            case "plate_below","plate_low","plate_ceiling","plate_tapes","plate_landing"->pos==0;
            default->true;
        };
        if(!good)throw new IllegalStateException(id+" hoist at "+pos);
    }
}
