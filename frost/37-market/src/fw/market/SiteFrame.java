package fw.market;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;

/** Positive angle as seen on a north-up map is clockwise. Points rotate about the
 * centre of the anchor cell. Groundwork actors use MC yaw, Course stores its inverse. */
public record SiteFrame(String id,BlockPos origin,BlockPos anchor,int degrees,long revision,String mode,String design) {
    public SiteFrame {
        if(id==null||!id.matches("[a-z0-9._-]{1,32}")||degrees<0||degrees>=360||degrees%90!=0||revision<0)
            throw new IllegalArgumentException("Проверь ID, поворот и ревизию");
        origin=origin.immutable();anchor=anchor.immutable();Objects.requireNonNull(mode);Objects.requireNonNull(design);
    }
    public Rotation spin(){return Rotation.values()[degrees/90];}
    public Rotation undo(){return Rotation.values()[(4-degrees/90)%4];}
    public BlockPos local(int x,int y,int z){return anchor.offset(new BlockPos(x,y,z).rotate(spin()));}
    public BlockPos map(BlockPos p){return anchor.offset(p.subtract(origin).rotate(spin()));}
    public BlockPos source(BlockPos p){return origin.offset(p.subtract(anchor).rotate(undo()));}
    private static Vec3 turn(double x,double y,double z,BlockPos a,BlockPos b,int angle){
        double u=x-(a.getX()+.5),v=z-(a.getZ()+.5);
        double dx=switch(angle){case 90->-v;case 180->-u;case 270->v;default->u;};
        double dz=switch(angle){case 90->u;case 180->-v;case 270->-u;default->v;};
        return new Vec3(b.getX()+.5+dx,b.getY()+y-a.getY(),b.getZ()+.5+dz);
    }
    public Vec3 map(double x,double y,double z){return turn(x,y,z,origin,anchor,degrees);}
    public Vec3 local(double x,double y,double z){return turn(x,y,z,BlockPos.ZERO,anchor,degrees);}
    public Vec3 source(Vec3 p){return turn(p.x,p.y,p.z,anchor,origin,(360-degrees)%360);}
    public float yaw(float yaw){return net.minecraft.util.Mth.wrapDegrees(yaw+degrees);}
    public boolean same(SiteFrame other){
        return other!=null&&id.equals(other.id)&&anchor.equals(other.anchor)&&degrees==other.degrees
            &&mode.equals(other.mode)&&design.equals(other.design);
    }
    public boolean road(){return id.startsWith("foma.");}
    public String line(){return id+" minecraft:overworld "+anchor.toShortString().replace(",","")+" "+degrees+" "+mode+" "+design;}
}
