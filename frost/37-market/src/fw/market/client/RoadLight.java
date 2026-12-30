package fw.market.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fw.market.Foma;
import fw.market.Gelik;
import java.util.ArrayList;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

// Reflected light on real road surfaces. No light blocks, server work or relighting chunks.
// The short pools by the bumper are below a passenger's line of sight. The dipped beams
// have to reach beyond the bonnet. Re-use the sampled surfaces, steer every frame.
final class RoadLight {
    private record Patch(int x,double y,int z){}
    private final ArrayList<Patch> road=new ArrayList<>(128);
    private long checked=Long.MIN_VALUE;
    private double cx,cy,cz,cos,sin,amount;
    private int car=-1;
    private PoseStack.Pose matrix;
    private RenderType pass;
    private Vec3 anchor;
    private int levelId;
    void flush(){
        if(matrix==null)return;
        var pose=matrix;matrix=null;
        var client=Minecraft.getInstance();
        if(levelId!=System.identityHashCode(client.level)||road.isEmpty())return;
        var buffers=client.renderBuffers().bufferSource();
        var out=buffers.getBuffer(pass);
        for(var block:road){
            double x=block.x-anchor.x,y=block.y-anchor.y,z=block.z-anchor.z;
            point(out,pose,x,y,z);point(out,pose,x,y,z+1);
            point(out,pose,x+1,y,z+1);point(out,pose,x+1,y,z);
        }
        buffers.endBatch(pass);
    }
    private double oldHeading;
    private void sample(Foma f,Vec3 p){
        road.clear();
        var level=f.level();
        var cursor=new BlockPos.MutableBlockPos();
        double midX=p.x-9*sin,midZ=p.z-9*cos;
        Vec3 a=p.add(-.71*cos-2.37*sin,.89,.71*sin-2.37*cos);
        Vec3 b=p.add(.71*cos-2.37*sin,.89,-.71*sin-2.37*cos);
        int start=Mth.floor(p.y);
        for(int x=Mth.floor(midX)-10;x<=Mth.floor(midX)+10;x++)
        for(int z=Mth.floor(midZ)-10;z<=Mth.floor(midZ)+10;z++){
            double dx=x+.5-p.x,dz=z+.5-p.z,forward=-dx*sin-dz*cos,side=dx*cos-dz*sin;
            if(forward<2||forward>18||Math.abs(side)>2.7+.23*forward)continue;
            if(!level.hasChunk(x>>4,z>>4))continue;
            for(int y=start+1;y>=start-3;y--){
                cursor.set(x,y,z);
                var state=level.getBlockState(cursor);
                if(state.isAir()||!state.getFluidState().isEmpty())continue;
                var shape=state.is(net.minecraft.world.level.block.Blocks.SNOW)?state.getShape(level,cursor):state.getCollisionShape(level,cursor);
                if(shape.isEmpty())continue;
                var bounds=shape.bounds();
                if(bounds.getXsize()<.99||bounds.getZsize()<.99||bounds.getYsize()>1.01)break;
                double surface=y+shape.max(Direction.Axis.Y);
                if(surface-p.y>.98)break;
                var to=new Vec3(x+.5,surface+.035,z+.5);
                var ray=new ClipContext(side<0?a:b,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,f);
                if(level.clip(ray).getType()==HitResult.Type.MISS)road.add(new Patch(x,surface+.012,z));
                break;
            }
        }
        checked=level.getGameTime();car=f.getId();cx=p.x;cy=p.y;cz=p.z;
    }
    private double power(double side,double forward){
        if(forward<2.6||forward>=18.0)return 0;
        double radius=.68+.192*forward, offset=(Math.abs(side)-.79)/radius;
        double span=Math.max(0,1-offset*offset);
        double rise=Math.clamp((forward-2.6)/3.2,0,1),fall=Math.clamp((18.0-forward)/10.,0,1);
        return (span*span*.75+span*.25)*rise*fall*(.72+.28*fall);
    }
    private void point(VertexConsumer out,PoseStack.Pose matrix,double x,double y,double z){
        double side=x*cos-z*sin,forward=-x*sin-z*cos;
        int alpha=(int)Math.round(amount*power(side,forward));
        out.addVertex(matrix,(float)side,(float)y,(float)-forward).setColor(255,235,185,alpha)
            .setUv(.5f,.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(matrix,0,1,0);
    }
    void prepare(RenderType layer,PoseStack.Pose pose,Foma f,Vec3 p,float partial,double range){
        matrix=null;
        if(range>36*36)return;
        var level=f.level();
        if(level.getSkyDarken()<4&&!f.whiteout())return;
        var vehicle=Gelik.cabin(f);
        if(vehicle==null||!vehicle.lamps())return;
        double heading=f.heading(partial)*Mth.DEG_TO_RAD;
        cos=Math.cos(heading);sin=Math.sin(heading);
        if(levelId!=System.identityHashCode(level)||car!=f.getId()||Math.abs(oldHeading-heading)>.09||checked>level.getGameTime()||level.getGameTime()-checked>=(f.travelling()?2:7)||
            Math.abs(cx-p.x)+Math.abs(cz-p.z)+Math.abs(cy-p.y)>1.2){
            sample(f,p);oldHeading=heading;
        }
        amount=133*Math.min(1,(36-Math.sqrt(range))/8);
        matrix=pose.copy();pass=layer;anchor=p;levelId=System.identityHashCode(level);
    }
}
