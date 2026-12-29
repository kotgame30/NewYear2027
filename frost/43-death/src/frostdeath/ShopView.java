package frostdeath;

import java.util.*;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.FrustumIntersection;
import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Vector3f;
import org.joml.Quaternionf;
import static frostdeath.Metal.*;
import static frostdeath.Blocking.*;
import static java.lang.Math.*;

/** Draw only from vanilla entity tracking. No packet containing an out-of-view garage position. */
final class ShopView extends EntityRenderer<BayProp> {
    static final ResourceLocation SURFACES=ResourceLocation.fromNamespaceAndPath("frostdeath","textures/entity/workshop.png");
    private static final RenderType SOLID=RenderType.entityCutoutNoCull(SURFACES);
    private static final RenderType CLEAR=RenderType.entityTranslucent(SURFACES);
    ShopView(EntityRendererProvider.Context context){super(context);shadowRadius=0;}
    @Override public ResourceLocation getTextureLocation(BayProp prop){return SURFACES;}
    @Override public boolean shouldRender(BayProp prop,Frustum frustum,double x,double y,double z){
        return prop.part()==0&&prop.shouldRenderAtSqrDistance(prop.distanceToSqr(x,y,z))&&frustum.isVisible(prop.getBoundingBox().inflate(13,7,13));
    }
    private final Paint paint=new Paint();
    private final Lead actor=new Lead();
    @Override public void render(BayProp e,float ignored,float partial,PoseStack pose,MultiBufferSource buffers,int light){
        if(e.part()!=0)return;
        var origin=e.position();var eye=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        pose.pushPose();
        try{
            pose.mulPose(Axis.YP.rotationDegrees(-e.turn()));pose.translate(-CAR_X,0,-CAR_Z);
            paint.begin(pose,buffers,e.relative(eye),e,light);
            double now=e.level().getGameTime()+partial;
            var path=DirectionView.apply(e,e.motion(),now);
            var movement=DirectionView.pose(e,path,now);
            var at=movement.feet();
            double d=eye.distanceTo(origin);
            actor.tick(e,path,movement,now);
            if(!e.bare()){
                ShopSet.draw(paint,actor,now);
                if(e.furnished()){
                    ShopDecor.draw(paint,actor,now,d);
                    Joinery.draw(paint,d);
                    ToolWall.draw(paint,d);
                    if(d<26)Machining.draw(paint,e,now,d);
                }else paint.add(ShopSet.BAYS);
            }
            paint.lamp(CAR_X,1.3,CAR_Z,6);
            BlackCar.draw(paint,actor,now,d);
            paint.lamp(at.x,1.54,at.z,8);
            actor.draw(paint,e,now,partial,d);
            paint.glass();
        }finally{pose.popPose();}
    }
    static final class Paint {
        PoseStack pose;
        private VertexConsumer out;
        private MultiBufferSource buffers;
        private int light,fallback;
        private BayProp anchor;
        private final Matrix4f root=new Matrix4f(),part=new Matrix4f();
        private final Vector3f eye=new Vector3f(),relative=new Vector3f();
        private final Vector3f sun=new Vector3f(),normal=new Vector3f(),point=new Vector3f();
        private final Matrix4f view=new Matrix4f(),product=new Matrix4f();
        private final FrustumIntersection clip=new FrustumIntersection();
        private int depth;
        private int transparent;
        private final ArrayList<Glass> panes=new ArrayList<>(16);
        private static final class Glass {
            final Matrix4f matrix=new Matrix4f();
            final Vector3f normal=new Vector3f();
            int light,colour;
            Metal.Side face;
        }
        void begin(PoseStack pose,MultiBufferSource source,Vec3 view,BayProp base,int incoming){
            this.pose=pose;this.buffers=source;
            out=source.getBuffer(SOLID);fallback=light=incoming;anchor=base;
            root.set(pose.last().pose()).invertAffine();
            this.view.set(RenderSystem.getProjectionMatrix()).mul(RenderSystem.getModelViewMatrix());
            eye.set((float)view.x,(float)view.y,(float)view.z);
            depth=0;transparent=0;
            daylight=1f-.055f*base.level().getSkyDarken();
        }
        double eyeX(){return eye.x;}
        double eyeZ(){return eye.z;}
        boolean near(double x,double y,double z,double distance){
            return eye.distanceSquared((float)x,(float)y,(float)z)<distance*distance;
        }
        void lamp(double x,double y,double z,int min){
            var cell=BlockPos.containing(anchor.local(new Vec3(x,y,z)));
            int incoming=anchor.level().hasChunkAt(cell)?LevelRenderer.getLightColor(anchor.level(),cell):fallback;
            light=LightTexture.pack(max(min,LightTexture.block(incoming)),LightTexture.sky(incoming));
        }
        Paint push(){pose.pushPose();depth++;return this;}
        Paint pop(){pose.popPose();depth--;return this;}
        Paint at(double x,double y,double z){pose.translate(x,y,z);return this;}
        Paint at(Vec3 p){return at(p.x,p.y,p.z);}
        Paint x(double d){pose.mulPose(Axis.XP.rotationDegrees((float)d));return this;}
        Paint y(double d){pose.mulPose(Axis.YP.rotationDegrees((float)d));return this;}
        Paint z(double d){pose.mulPose(Axis.ZP.rotationDegrees((float)d));return this;}
        Paint scale(double w,double h,double d){pose.scale((float)w,(float)h,(float)d);return this;}
        Paint aim(Vec3 a,Vec3 b){
            var d=b.subtract(a).normalize();
            pose.mulPose(new Quaternionf().rotationTo(0,1,0,(float)d.x,(float)d.y,(float)d.z));
            return this;
        }
        // Sample a very small analytic reflection of the bay. Cold daylight
        // enters through the open front and upper windows; warmer pendants
        // light the top edges. No second view or texture capture is involved.
        // The directions are in garage space even if the whole shop is turned.
        private final Vector3f up=new Vector3f(),entrance=new Vector3f();
        private float daylight;
        private static float clamp01(float x){return min(1f,max(0f,x));}
        private static float band(float x,float centre,float width){
            float v=clamp01(1-abs(x-centre)*width);
            return v*v*(3-2*v);
        }
        private int reflection(Metal.Side s,int base,float x,float y,float z){
            float dx=relative.x-x,dy=relative.y-y,dz=relative.z-z;
            float len2=max(.00001f,dx*dx+dy*dy+dz*dz);
            if(len2>900f)return base;
            float inv=1f/(float)sqrt(len2);
            float dot=dx*s.x()+dy*s.y()+dz*s.z();
            float rx=(2*dot*s.x()-dx)*inv;
            float ry=(2*dot*s.y()-dy)*inv;
            float rz=(2*dot*s.z()-dz)*inv;
            float height=rx*up.x+ry*up.y+rz*up.z;
            float zDir=rx*entrance.x+ry*entrance.y+rz*entrance.z;
            float side=clamp01(1-height*height-zDir*zDir);
            float edge=clamp01(1-abs(dot)*inv);edge*=edge;
            float street=clamp01(zDir*1.52f-.21f);
            float snow=.22f*band(height,-.19f,3.8f)*street;
            float sky=band(height,.21f,2.4f)*street;
            float window=side*(.42f*band(height,.20f,4.0f)+.28f*band(height,.33f,15f));
            float cold=(sky+snow+window+.15f*edge)*daylight;
            float warm=band(height,.84f,4.9f)*(.23f+.77f*band(zDir,.13f,2.8f));
            float strength=clamp01((900f-len2)/480f);
            int kind=s.material();
            float tint=(kind==ENAMEL?.91f:kind==POLISH?1.35f:.85f)*strength;
            float chrome=kind==POLISH?strength*(.75f+height)*.10f:0;
            float amount=1+chrome;
            float line=band(height,.061f,15f)*(.46f*street+.36f*side)*daylight;
            float gleam=(6*edge+24*line)*tint;
            int r=min(255,(int)((base>>16&255)*amount+gleam+tint*(19*cold+31*warm)));
            int g=min(255,(int)((base>>8&255)*amount+gleam+tint*(24*cold+23*warm)));
            int b=min(255,(int)((base&255)*amount+gleam+tint*(32*cold+12*warm)));
            return (base&0xff000000)|(r<<16)|(g<<8)|b;
        }
        Paint add(Metal model){
            var matrix=pose.last();
            if(model.faces().length==0)return this;
            // Test exactly the matrices sent to the shader, including third person,
            // camera bob, zoom, mount pitch and each hinged part's local rotation.
            clip.set(view.mulAffineR(matrix.pose(),product),false);
            if(!model.body().visible(clip))return this;
            part.set(root).mul(matrix.pose()).invertAffine();
            part.transformPosition(eye,relative);
            if(model.coated){
                part.transformDirection(0,1,0,up);
                part.transformDirection(0,0,1,entrance);
            }
            part.transformDirection(.23f,.90f,.37f,sun).normalize();
            float distance=max(1.0f,relative.length());
            for(var group:model.groups()){
                if(group!=model.body()&&!group.visible(clip))continue;
                for(int i=group.from();i<group.to();i++){
                    var side=model.faces()[i];
                    float visible=relative.x*side.x()+relative.y*side.y()+relative.z*side.z()-side.plane();
                    if(visible<-.001f&&!side.both())continue;
                    int l=side.material()==LAMP?LightTexture.FULL_BRIGHT:light;
                    if((side.color()>>>24)!=255){
                        if(transparent==panes.size())panes.add(new Glass());
                        Glass pane=panes.get(transparent++);
                        pane.matrix.set(matrix.pose());
                        matrix.transformNormal(side.x(),side.y(),side.z(),pane.normal);
                        if(side.both()&&visible<0)pane.normal.negate();
                        pane.face=side;pane.light=l;pane.colour=side.color();
                        if(side.material()==WINDSCREEN){
                            float[] a=side.v();
                            pane.colour=reflection(side,side.color(),(a[0]+a[10])*.5f,(a[1]+a[11])*.5f,(a[2]+a[12])*.5f);
                        }
                        continue;
                    }
                    int color=side.color();
                    if(side.material()==STEEL||side.material()==SHINE||side.material()==PAINT||side.material()==SATIN||side.material()==ENAMEL||side.material()==POLISH){
                        float dot=side.x()*sun.x+side.y()*sun.y+side.z()*sun.z;
                        if(side.both()&&visible<0)dot=-dot;
                        float spec=(side.both()?abs(visible):max(0,visible))/distance;
                        float amt=.98f+dot*.085f+.09f*spec;
                        if(side.material()==STEEL||side.material()==SHINE||side.material()==POLISH)amt+=max(0,dot)*.16f;
                        color=Metal.light(color,amt);
                    }
                    matrix.transformNormal(side.x(),side.y(),side.z(),normal);
                    // Mirrored cloth and skin panels expose their reverse winding.
                    // Shade the visible side, including through a rotated garage.
                    if(side.both()&&visible<0)normal.negate();
                    emit(side,matrix.pose(),normal,color,l);
                }
            }
            return this;
        }
        private void emit(Metal.Side f,Matrix4f p,Vector3f n,int c,int l){
            float[] a=f.v();
            boolean finish=f.material()==ENAMEL||f.material()==POLISH;
            for(int i=0;i<20;i+=5){
                p.transformPosition(a[i],a[i+1],a[i+2],point);
                int colour=finish?reflection(f,c,a[i],a[i+1],a[i+2]):c;
                out.addVertex(point.x,point.y,point.z,colour,a[i+3],a[i+4],OverlayTexture.NO_OVERLAY,l,n.x,n.y,n.z);
            }
        }
        void glass(){
            if(depth!=0)throw new IllegalStateException("Shop transform balance "+depth);
            if(transparent==0)return;
            out=buffers.getBuffer(CLEAR);
            for(int i=0;i<transparent;i++){
                var pane=panes.get(i);
                emit(pane.face,pane.matrix,pane.normal,pane.colour,pane.light);
            }
        }
    }
}
