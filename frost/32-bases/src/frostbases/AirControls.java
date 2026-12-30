package frostbases;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.*;
import static frostbases.PowerType.*;

/** Local coordinates in six mount orientations, shared by the outline and
 * the server. A rim reachable round a wall does not expose a hidden lever. */
public final class AirControls {
    private AirControls(){}
    public static final int SWING=7;
    public enum Touch { GRIP, PANEL, FILTER, DOSE, POTION, INVALID }
    /** Same decision for the cursor and the owner's actual press. A flask
     * rejected by the meter cannot accidentally start or stop the motor. */
    public static Touch touch(PowerType type,ItemStack held,boolean handle,boolean crouch){
        if(!handle || crouch || type==DUCT)return Touch.PANEL;
        if(type==BLOWER && !held.isEmpty()){
            if(held.getItem() instanceof Respirator.Cartridge)return Touch.FILTER;
            if(FrostBases.portion(held))return held.getComponentsPatch().isEmpty()?Touch.DOSE:Touch.INVALID;
            if(held.is(Items.POTION))return Still.ingredient(held)==Still.EMPTY?Touch.INVALID:Touch.POTION;
            if(held.is(Items.SPLASH_POTION) || held.is(Items.LINGERING_POTION) ||
                    held.is(Items.GLASS_BOTTLE) || Still.externalVial(held))return Touch.INVALID;
        }
        return ControlFace.canGrip(held)?Touch.GRIP:Touch.PANEL;
    }
    // The stowed leaf must clear a centred player's shoulders in a riser too.
    public static final double HINGE_Y=13.8,HINGE_Z=1;
    public static boolean branch(PowerNode n,Direction side){
        return n.type()==DUCT && AirBlock.port(n.getBlockState(),side);
    }
    // The opening and the bevelled corners contain air. Test the player's own
    // ray first, then the four mid-rim points on the nearest plausible face.
    // The second pass keeps a menu usable while the player's gaze wanders.
    static boolean reaches(PowerNode n,ServerPlayer p,double max){
        var pos=n.getBlockPos();
        Vec3 eye=p.getEyePosition(),centre=pos.getCenter();
        if(touches(p,pos,eye,eye.add(p.getLookAngle().scale(max)),max))return true;
        if(touches(p,pos,eye,centre,max))return true;
        for(var face:PowerGrid.SIDES){
            Vec3 normal=Vec3.atLowerCornerOf(face.getNormal());
            if(eye.subtract(centre).dot(normal)<.39)continue;
            var plane=centre.add(normal.scale(.421875));
            for(var side:PowerGrid.SIDES)if(side.getAxis()!=face.getAxis() &&
                touches(p,pos,eye,plane.relative(side,.399),max))return true;
        }
        return false;
    }
    private static boolean touches(ServerPlayer p,BlockPos pos,Vec3 eye,Vec3 target,double max){
        if(eye.distanceToSqr(target)>(max+.02)*(max+.02))return false;
        var level=p.serverLevel();
        var from=BlockPos.containing(eye);
        var to=BlockPos.containing(target);
        if(!level.hasChunkAt(from) || !level.hasChunkAt(to) ||
            !level.hasChunkAt(new BlockPos(from.getX(),from.getY(),to.getZ())) ||
            !level.hasChunkAt(new BlockPos(to.getX(),to.getY(),from.getZ())))return false;
        var ray=level.clip(new ClipContext(eye,target,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        return ray.getType()==HitResult.Type.BLOCK && ray.getBlockPos().equals(pos) &&
            ray.getLocation().distanceToSqr(eye)<=max*max;
    }
    public static boolean handle(PowerNode n,BlockHitResult hit){
        if(hit==null || !hit.getBlockPos().equals(n.getBlockPos()))return false;
        Vec3 point=hit.getLocation().subtract(n.getBlockPos().getCenter());
        if(!(Math.abs(point.x)<=.502 && Math.abs(point.y)<=.502 && Math.abs(point.z)<=.502))return false;
        Direction side=hit.getDirection(),face=n.front();
        double depth=point.dot(Vec3.atLowerCornerOf(side.getNormal()));
        boolean centre=Math.max(Math.abs(point.x-side.getStepX()*depth),
            Math.max(Math.abs(point.y-side.getStepY()*depth),Math.abs(point.z-side.getStepZ()*depth)))<=.25;
        if(n.type()==BLOWER)return side!=Direction.DOWN && side.getAxis()!=face.getAxis() && centre && depth>.46;
        if(n.type()==DUCT)return centre && depth>.372 && !AirBlock.port(n.getBlockState(),side);
        if(n.type()!=GRILLE && n.type()!=DAMPER)return false;
        if(n.type()==DAMPER && side.getAxis()!=face.getAxis() && centre && depth>.372)return true;
        double across=face.getAxis()==Direction.Axis.X?point.z:point.x;
        double up=face==Direction.UP?point.z:face==Direction.DOWN?-point.z:point.y;
        double front=point.dot(Vec3.atLowerCornerOf(face.getNormal()));
        return Math.abs(across)<=.26 && up>=.30 && front>=.36;
    }
    static boolean visible(PowerNode n,ServerPlayer p,BlockHitResult target){
        if(!handle(n,target) || !n.inReach(p))return false;
        Vec3 eye=p.getEyePosition(),to=target.getLocation(),ray=to.subtract(eye);
        if(ray.lengthSqr()>Math.pow(Math.min(p.blockInteractionRange()+.5,Rules.REACH.get()),2))return false;
        for(int i=1;i<Math.ceil(ray.length()*2);i++)
            if(!n.station.here(BlockPos.containing(eye.add(ray.normalize().scale(.5*i)))))return false;
        var hit=p.level().clip(new ClipContext(eye,to.add(ray.normalize().scale(.045)),ClipContext.Block.OUTLINE,
            ClipContext.Fluid.NONE,p));
        return hit.getType()==HitResult.Type.BLOCK && handle(n,hit) && hit.getLocation().distanceToSqr(to)<.012;
    }
}
