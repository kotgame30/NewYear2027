package fw.ll;

import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** A ticket is earned by walking in from the glassworks, never by loading
 * a player save at the seam shared by two adjacent command selectors. */
final class GlassThreshold {
    private static final String TAG="aurora_arena";
    private static final WeakHashMap<ServerPlayer,GlassThreshold> approaches=new WeakHashMap<>();
    private boolean armed;
    private double lastX,lastY,lastZ;
    private long time=-1;

    static boolean lane(double x,double y,double z){
        return x>=2198.5&&x<2205.5&&y>=64.85&&y<=67.65&&z>=-2834&&z< -2829;
    }
    boolean cross(long now,double x,double y,double z,boolean feet){
        boolean continuous=now==time+1&&Math.abs(lastX-x)<=1.65&&Math.abs(lastZ-z)<=1.65
            &&Math.abs(lastY-y)<=1.35;
        if(!continuous||!lane(x,y,z))armed=false;
        if(lane(x,y,z)&&x>=2201.5&&feet)armed=true;
        boolean pass=armed&&continuous&&lastX>=2200&&x<2200;
        if(pass)armed=false;
        time=now;lastX=x;lastY=y;lastZ=z;
        return pass;
    }
    private static void reset(ServerPlayer player){
        player.removeTag(TAG);
        approaches.remove(player);
    }
    static void forget(){approaches.clear();}
    static void register(){
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p)reset(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p)reset(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent e)->{
            if(e.getEntity() instanceof ServerPlayer p)reset(p);
        });
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post e)->{
            if(!(e.getLevel() instanceof ServerLevel w)||w!=w.getServer().overworld())return;
            for(ServerPlayer p:w.players()){
                if(!p.isAlive()||p.isCreative()||p.isSpectator()||p.getAbilities().flying||
                    p.isPassenger()||p.isFallFlying()||!p.getTags().contains("aurora_init")){
                    if(p.getTags().contains(TAG)||approaches.containsKey(p))reset(p);
                    continue;
                }
                if(p.getTags().contains(TAG))continue;
                double x=p.getX(), y=p.getY(), z=p.getZ();
                if(!lane(x,y,z)||Nocturne.get(w,"llglass","gateTravel")<36||
                    Nocturne.get(w,"llglass","solved")!=1||Nocturne.get(w,"llglass","vent")!=1||
                    Nocturne.get(w,"llglass","heat")!=1){
                    approaches.remove(p);
                    continue;
                }
                GlassThreshold a=approaches.computeIfAbsent(p,k->new GlassThreshold());
                if(a.cross(w.getGameTime(),x,y,z,p.onGround())){
                    p.addTag(TAG);
                    approaches.remove(p);
                }
            }
        });
    }
}
