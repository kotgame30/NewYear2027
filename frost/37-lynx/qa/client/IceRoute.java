package lynx.qa;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Drive by the visible light, with momentum on packed ice. A plate can only
 * refreeze when the entire 3x3 cell is free. Don't stand inside a hole and
 * wait forever for a prompt. Leave the field and wait on the solid rim. */
final class IceRoute {
    private int clearSince=-1;
    private boolean leaving;
    private BlockPos last;
    static Vec3 aim(Player p,Vec3 q){
        return q.subtract(p.position()).subtract(p.getDeltaMovement().scale(3));
    }
    static Vec3 standby(Player p,BlockPos hub){
        int side=p.getX()>hub.getX()+.5?1:-1;
        return aim(p,Vec3.atBottomCenterOf(hub.offset(side*7,0,3)));
    }
    Vec3 input(Player p,BlockPos hub,int t){
        BlockPos at=null;
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
            var q=hub.offset(dx*3,-1,dz*3);
            if(p.level().getBlockState(q).is(Blocks.OCHRE_FROGLIGHT))at=q;
        }
        if(at==null&&!leaving){
            leaving=true;clearSince=-1;
            System.out.println("LYS RIM "+t+" clear the occupied ice at "+p.position());
        }
        if(leaving){
            if(p.getX()<hub.getX()+5.32||p.getY()<98.95)clearSince=-1;
            else if(clearSince<0)clearSince=t;
            if(clearSince<0||t-clearSince<130||at==null)
                return aim(p,Vec3.atBottomCenterOf(hub.offset(6,0,0)));
            leaving=false;
            System.out.println("LYS RIM "+t+" visible again "+at.toShortString());
        }
        if(!at.equals(last)){
            last=at;
            System.out.println("LYS ICE "+t+" "+at.toShortString()+" from "+p.position());
        }
        return aim(p,Vec3.atBottomCenterOf(at.above()));
    }
}
