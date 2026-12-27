package fw.snowroot;

import java.io.UncheckedIOException;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.*;

/**
 * Preserve a safe foothold on the player's own side of every door.
 * Floor sample heights include the 1/8 block snow, half steps and custom treads.
 * This only runs in the marked map, outside creative/spectator mode.
 */
final class Footing {
    private static final Set<Long> floor=new HashSet<>(65536);
    private static final Map<ServerPlayer,Footing> local=new WeakHashMap<>();
    private static long key(int x,int y,int z){return ((long)(x&65535)<<32)|((long)(z&65535)<<16)|(y&65535);}
    static{
        try(var in=Snowroot.stream("floors.bin")){
            for(int count=in.readInt();count>0;count--){
                int x=in.readShort(),y=in.readShort(),z=in.readShort();
                floor.add(key(x+Site.X,y+8*Site.Y,z+Site.Z));
            }
        }catch(java.io.IOException e){throw new UncheckedIOException(e);}
    }
    static boolean known(double x,double y,double z){
        int yr=(int)Math.round(y*8);
        for(int a=(int)Math.floor(x-.29);a<=(int)Math.floor(x+.29);a++)
            for(int b=(int)Math.floor(z-.29);b<=(int)Math.floor(z+.29);b++)
                if(floor.contains(key(a,yr,b))||floor.contains(key(a,yr+1,b))||floor.contains(key(a,yr-1,b)))return true;
        return false;
    }
    Vec3 last,previous;
    long saved;
    int caught;
    static void reset(ServerPlayer p){local.remove(p);}
    static boolean check(ServerPlayer p,ServerLevel l,Ritual.State state,long tick){
        if(p.getY()>Site.Y+185.75||p.isPassenger()||p.getAbilities().flying)return false;
        return local.computeIfAbsent(p,a->new Footing()).probe(p,l,state,tick);
    }
    boolean probe(ServerPlayer p,ServerLevel l,Ritual.State state,long tick){
        Vec3 v=p.position();String abyss=Ritual.fall(v.x,v.y,v.z);
        if(p.onGround()&&known(v.x,v.y,v.z)){
            if(tick-saved>12){
                if(last!=null&&v.distanceToSqr(last)>100)previous=null;
                else previous=last;
                last=v;saved=tick;
            }
            caught=0;return false;
        }
        if(abyss==null||p.fallDistance<2.8f){
            if(!p.onGround())return false;
            if(v.y>Site.Y+175||last!=null&&v.y>last.y-1.10)return false;
            if(++caught<50)return false;
        }
        Vec3 pos=previous!=null&&previous.distanceToSqr(v)<40*40?previous:last;
        if(pos!=null&&v.subtract(pos).horizontalDistance()<40&&l.hasChunkAt(BlockPos.containing(pos))&&
            l.noCollision(p,p.getBoundingBox().move(pos.subtract(v)).deflate(.005))){
            p.teleportTo(l,pos.x,pos.y,pos.z,p.getYRot(),p.getXRot());
            p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;p.hurtMarked=true;
        }else Ritual.warp(p,Ritual.recall(p,state));
        caught=0;
        Ritual.sound(l,p.position(),SoundEvents.AMETHYST_BLOCK_CHIME,.62f,.72f);return true;
    }
}
