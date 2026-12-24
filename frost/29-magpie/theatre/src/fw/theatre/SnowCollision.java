package fw.theatre;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Each physical box is a cube from the baked visible mesh. Flexible fabric,
 * soft details, hanging ornaments and the backdrop stay permeable. The collision
 * proxy stays in its cell and intersects only the current bone pose. */
final class SnowCollision {
    private static final int SIDE=11, R=SIDE/2, H=9;
    static final int TOTAL=SIDE*SIDE*H;
    static final int ROOT=R*SIDE+R;
    static int dx(int n){return n%SIDE-R;}
    static int dz(int n){return n/SIDE%SIDE-R;}
    static int dy(int n){return n/(SIDE*SIDE);}

    private record Body(double x0,double y0,double z0,double x1,double y1,double z1,int bone){
        Body pose(float[] pose){
            if(bone<0||pose==null)return this;
            int k=12*bone;
            double x=(x0+x1)*.5,y=(y0+y1)*.5,z=(z0+z1)*.5;
            double a=x1-x,b=y1-y,c=z1-z;
            double cx=pose[k]*x+pose[k+1]*y+pose[k+2]*z+pose[k+3];
            double cy=pose[k+4]*x+pose[k+5]*y+pose[k+6]*z+pose[k+7];
            double cz=pose[k+8]*x+pose[k+9]*y+pose[k+10]*z+pose[k+11];
            double rx=Math.abs(pose[k])*a+Math.abs(pose[k+1])*b+Math.abs(pose[k+2])*c;
            double ry=Math.abs(pose[k+4])*a+Math.abs(pose[k+5])*b+Math.abs(pose[k+6])*c;
            double rz=Math.abs(pose[k+8])*a+Math.abs(pose[k+9])*b+Math.abs(pose[k+10])*c;
            return new Body(cx-rx,cy-ry,cz-rz,cx+rx,cy+ry,cz+rz,bone);
        }
        Body rotate(int turn,double k){
            // Minecraft yaw is clockwise around Y when viewed from above.
            return switch(turn){
                case 1->new Body(.5-z1*k,y0*k,.5+x0*k,.5-z0*k,y1*k,.5+x1*k,bone);
                case 2->new Body(.5-x1*k,y0*k,.5-z1*k,.5-x0*k,y1*k,.5-z0*k,bone);
                case 3->new Body(.5+z0*k,y0*k,.5-x1*k,.5+z1*k,y1*k,.5-x0*k,bone);
                default->new Body(.5+x0*k,y0*k,.5+z0*k,.5+x1*k,y1*k,.5+z1*k,bone);
            };
        }
        Body extend(Body b){return new Body(Math.min(x0,b.x0),Math.min(y0,b.y0),Math.min(z0,b.z0),
            Math.max(x1,b.x1),Math.max(y1,b.y1),Math.max(z1,b.z1),bone);}
    }
    private static Body[] fixtures(SnowRig rig){
        var shapes=new ArrayList<Body>();
        for(int i=0;i<rig.bones.length;i++){
            boolean moves=false;
            motion:for(var clip:rig.clips.values())for(var row:clip.frames())
                for(int k=12*i;k<12*(i+1);k++)if(row[k]!=rig.rest[k]){moves=true;break motion;}
            // The three sheets of the playbill are clickable even though the cloth
            // has no collision. Use their broad faces, not a box around the chain.
            for(SnowRig.Box box:rig.bones[i].boxes())if(box.solid()
                    || rig.code.equals("03_05") && box.x1()-box.x0()>.65 && box.y1()-box.y0()>.8)
                shapes.add(new Body(box.x0(),box.y0(),box.z0(),box.x1(),box.y1(),box.z1(),moves?i:-1));
        }
        return shapes.toArray(Body[]::new);
    }
    final boolean outlineOnly;
    private final Body[] solids;
    private final int turn;
    private final float scale;
    final int[] slots;
    private final VoxelShape[] values;
    private final VoxelShape[] base;
    private final float[] scratch;
    private double frame=Double.NaN;
    private SnowRig.Clip sampled;
    private static final double E=.00001;

    SnowCollision(SnowRig rig,int turn,float scale) {
        this.turn=turn;this.scale=scale;
        outlineOnly=rig.code.equals("03_05");
        solids=fixtures(rig);
        List<Integer> ids=new ArrayList<>();
        boolean animated=false;
        for(Body solid:solids){
            Body sweep=solid;
            if(solid.bone>=0){
                animated=true;
                for(var clip:rig.clips.values())for(var m:clip.frames()){
                    sweep=sweep.extend(solid.pose(m));
                }
            }
            sweep=sweep.rotate(turn,scale);
            if(sweep.x0 < -R-E || sweep.x1 > R+1+E || sweep.z0 < -R-E || sweep.z1 > R+1+E
                   || sweep.y0 < -E || sweep.y1>H+E)
                throw new IllegalArgumentException("Prop out of proxy range "+rig.code+" at "+scale);
            for(int i=0;i<TOTAL;i++){
                if(sweep.x0+E>=dx(i)+1||sweep.x1-E<=dx(i)||sweep.y0+E>=dy(i)+1||sweep.y1-E<=dy(i)
                        ||sweep.z0+E>=dz(i)+1||sweep.z1-E<=dz(i))continue;
                if(!ids.contains(i))ids.add(i);
            }
        }
        slots=ids.stream().mapToInt(Integer::intValue).sorted().toArray();
        base=new VoxelShape[slots.length];
        Arrays.fill(base,Shapes.empty());
        for(Body body:solids)if(body.bone<0)clip(body.rotate(turn,scale),base);
        scratch=animated ? new float[rig.rest.length] : null;
        values=animated ? base.clone() : base;
    }

    private void clip(Body box,VoxelShape[] shapes){
        for(int i=0;i<slots.length;i++){
            int n=slots[i],x=dx(n),y=dy(n),z=dz(n);
            double a=Math.max(0,box.x0-x),b=Math.max(0,box.y0-y),c=Math.max(0,box.z0-z);
            double d=Math.min(1,box.x1-x),e=Math.min(1,box.y1-y),f=Math.min(1,box.z1-z);
            if(a+E<d && b+E<e && c+E<f)shapes[i]=Shapes.joinUnoptimized(shapes[i],Shapes.box(a,b,c,d,e,f),net.minecraft.world.phys.shapes.BooleanOp.OR);
        }
    }

    VoxelShape shape(int index,SnowRig.Clip clip,double age){
        int slot=Arrays.binarySearch(slots,index);
        if(slot<0)return Shapes.empty();
        if(scratch!=null){
            double t=clip==null?0:clip.index(age);
            if(sampled!=clip||frame!=t){
                sampled=clip;frame=t;
                float[] pose=clip==null?null:clip.sample(age,scratch);
                System.arraycopy(base,0,values,0,base.length);
                for(Body body:solids)if(body.bone>=0){
                    Body moved=body.pose(pose);
                    clip(moved.rotate(turn,scale),values);
                }
            }
        }
        return values[slot];
    }
}
