package fw.ll;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Vector3f;
import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import static fw.ll.Nocturne.*;
import static fw.ll.Actor.*;
import static java.lang.Math.*;
final class Visual extends EntityRenderer<Actor>{
 static ResourceLocation tex(String n){return ResourceLocation.fromNamespaceAndPath(ID,"textures/"+n+".png");}
 static void register(EntityRenderersEvent.RegisterRenderers e){
  e.registerEntityRenderer(SPOT.get(),ctx->new EntityRenderer<WeakSpot>(ctx){public ResourceLocation getTextureLocation(WeakSpot spot){return tex("white");}});
  for(int i=0;i<6;i++){int j=i;e.registerEntityRenderer(types.get(i).get(),ctx->new Visual(ctx,j));}}
 record Clip(int count,float[] v,float[] fx){
  Vec3 at(float frame,int point){
   int stride=fx.length/count,j=min(count-1,max(0,(int)frame));int t=j*stride+point*3;
   return new Vec3(fx[t],fx[t+1],fx[t+2]);
  }
 }
 static class Bank{
  float[][] parts,medium,far;String[] names;float[] ink;int stride;
  Map<String,Clip> anim=new HashMap<>();
  static float[] read(DataInputStream d)throws IOException{float[] a=new float[d.readInt()];for(int i=0;i<a.length;i++)a[i]=d.readFloat();return a;}
  Bank(int kind){
   try(var d=new DataInputStream(new BufferedInputStream(new GZIPInputStream(file(kind+".bin"))))){
    int n=d.readInt();parts=new float[n][];names=new String[n];stride=n*12;
    if(n==0){ink=read(d);stride=d.readInt()*3;}
    for(int j=0;j<n;j++){names[j]=d.readUTF();parts[j]=read(d);}
    medium=kind==5?parts:Surface.build(parts,.029f);
    far=kind==5?parts:Surface.build(parts,.056f);
    for(int j=d.readInt();j>0;j--){
     String key=d.readUTF();Clip c=new Clip(d.readInt(),read(d),read(d));
     if(c.v.length!=stride*c.count||duration.get(kind+key)!=c.count-1)throw new IOException(key);
     if(ink==null)RigidPose.encode(c.v);
     anim.put(key,c);
    }
    System.out.println("NOCTURNE loaded "+kind+" clips="+anim.size());
   }catch(IOException e){throw new UncheckedIOException(e);}
  }
 }
 static final Bank[] banks=new Bank[6];
 final Bank bank;final GlassTrim trim;final ResourceLocation skin;
 final float[] pose;final Surface surface=new Surface();
 Visual(EntityRendererProvider.Context c,int i){super(c);skin=tex(switch(i){case 0->"sprigs";case 1->"terracotta";case 2->"crossbill";case 3->"putty";default->"m"+i;});shadowRadius=width[i]*.55f;bank=banks[i]!=null?banks[i]:(banks[i]=new Bank(i));pose=new float[bank.stride];trim=new GlassTrim(i,bank);}
 public ResourceLocation getTextureLocation(Actor a){return skin;}
 static final class Blend{
  String k="";float[] current,prev;float start;float angle;
  Light.Sight sight;
  Vec3 lastPosition;
  float stride;
  float travel(Actor a,float partial,float fallback,int count){
   var pos=a.getPosition(partial);
   double d=lastPosition==null?0:pos.subtract(lastPosition).horizontalDistance();
   lastPosition=pos;
   boolean walking=a.clip().equals("walk");
   double length=switch(a.kind){
    case 0 -> walking?.46:.67;
    case 1 -> walking?.54:.93;
    case 4 -> walking?.78:1.26;
    case 5 -> walking?1.49:2.21;
    default -> 0;
   };
   if(length==0||!(walking||a.clip().equals("run")||a.clip().equals("rush")||a.clip().equals("hunt")))return fallback;
   if(d<1.6)stride=(float)((stride+d/length)%1);
   return stride*(count-1);
  }
  Blend(int n){current=new float[n];prev=new float[n];}
 }
 final WeakHashMap<Actor,Blend> blends=new WeakHashMap<>();
 @Override public boolean shouldRender(Actor e,net.minecraft.client.renderer.culling.Frustum frustum,double x,double y,double z){
  if(e.kind==5&&(e.clip().equals("reflect")||e.clip().equals("delay")||e.clip().equals("smash")||Hunt.dash(e)>0))return true;
  return (super.shouldRender(e,frustum,x,y,z)||(e.distanceToSqr(x,y,z)<400&&frustum.isVisible(e.getBoundingBox().inflate(e.kind==5?4.5:2.4)))) && !Shelter.blocked(e,x,y,z);
 }
 @Override public void render(Actor e,float yaw,float partial,PoseStack ps,MultiBufferSource buffers,int light){
  if(e.isInvisible())return;
  Clip clip=bank.anim.get(e.clip());if(clip==null)return;
  boolean looping=loop(e.clip());float t=Hunt.frame(e,partial);
  float f=looping?t%(clip.count-1):min(clip.count-1,t);
  Blend blend=blends.computeIfAbsent(e,x->new Blend(pose.length));
  f=blend.travel(e,partial,f,clip.count);
  int a=(int)f*pose.length,b=min(clip.count-1,(int)f+1)*pose.length;
  float h=f-(int)f;
  if(!blend.k.equals(e.clip())){
   boolean continuous=blend.k.isEmpty()||e.clip().equals("miss")||e.clip().equals("breach")||e.clip().equals("sever");
   System.arraycopy(blend.current,0,blend.prev,0,pose.length);blend.start=e.tickCount+partial-(continuous?6:0);
   if(continuous)blend.angle=e.angle();blend.k=e.clip();
  }
  float w=min(1,max(0,(e.tickCount+partial-blend.start)/(looping?4:2.5f)));w=w*w*(3-2*w);
  if(bank.ink==null)RigidPose.sample(clip.v,a,b,h,blend.prev,w,blend.current,pose);
  else for(int j=0;j<pose.length;j++){
   float next=clip.v[a+j]+(clip.v[b+j]-clip.v[a+j])*h;
   pose[j]=blend.current[j]=blend.prev[j]+(next-blend.prev[j])*w;
  }
  float ang=net.minecraft.util.Mth.rotLerp(w,blend.angle,e.angle());blend.angle=ang;
  ps.pushPose();
  try{
   if(e.kind==5&&Hunt.dash(e)>0){
    Vec3 correction=e.point(Actor.ORIGIN).add(Combat.dir(e.angle()).scale(Hunt.dash(e)*Hunt.glide(f))).subtract(e.getPosition(partial));
    ps.translate(correction.x,0,correction.z);
   }
   ps.mulPose(Axis.YP.rotationDegrees(-ang));
   if(e.kind==2)ps.translate(0,-Combat.height(e.clip(),f),0);
   var p=ps.last();var vc=buffers.getBuffer(RenderType.entityCutoutNoCull(skin));
   // Preserve the silhouette in the unlit wet channel without flattening the whole creature.
   light=LightTexture.pack(max(LightTexture.block(light),e.kind==3?14:e.kind==4||e.kind==5?12:9),max(LightTexture.sky(light),e.kind==3?10:4));
   int over=OverlayTexture.pack(0,e.hurtTime>=8);
   double dist=entityRenderDispatcher.distanceToSqr(e);
   float[][] meshes=dist>36*36?bank.far:dist>17*17?bank.medium:bank.parts;
   if(bank.ink!=null){
    float[] m=bank.ink;
    for(int j=0;j<m.length;j+=9){
     int l=(int)m[j]*3,u=(int)m[j+3]*3,v=(int)m[j+6]*3;
     float x=pose[u]-pose[l],y=pose[u+1]-pose[l+1],z=pose[u+2]-pose[l+2],X=pose[v]-pose[l],Y=pose[v+1]-pose[l+1],Z=pose[v+2]-pose[l+2];
     float nx=y*Z-z*Y,ny=z*X-x*Z,nz=x*Y-y*X,r=(float)(1/max(.0000001,sqrt(nx*nx+ny*ny+nz*nz)));
     for(int q=0;q<4;q++){int o=j+min(2,q)*3,k=(int)m[o]*3;
      vc.addVertex(p.pose(),pose[k],pose[k+2],-pose[k+1]).setColor(-1).setUv(m[o+1],m[o+2]).setOverlay(over).setLight(light).setNormal(p,nx*r,nz*r,-ny*r);}
    }
   }else for(int part=0;part<bank.parts.length;part++){
    float[] g=meshes[part];int s=part*12;
    String bone=bank.names[part];
    int lum=light;
    if(e.kind==4&&bone.equals("Lancet")){
     lum=e.clip().equals("flash")||e.clip().equals("charge")&&f>22?LightTexture.FULL_BRIGHT:
        LightTexture.pack(max(LightTexture.block(light),14),max(LightTexture.sky(light),8));
    }else if(e.kind==5&&(bone.equals("Mask")||bone.startsWith("Pane.")))lum=LightTexture.FULL_BRIGHT;
    surface.draw(p,vc,pose,s,g,over,lum);
   }
   if(e.kind==5||dist<23*23)trim.draw(e,p,buffers,surface,pose,over,light);
  }finally{ps.popPose();}
  var lightFx=new Light(e,f,partial,clip,ps.last(),buffers,blend);
  if(e.kind==5&&(e.clip().equals("reflect")||e.clip().equals("delay")))reflection(lightFx,ang);
  lightFx.draw();
 }
 // Project the virtual double onto the inclined pane from the active camera.
 void reflection(Light l,float angle){
  int i=l.a.getEntityData().get(MIRROR);if(i<0)return;
  Vec3 n=Combat.normal(i),base=Combat.plane(i),forward=Combat.dir(angle),side=Combat.across(i);
  Vec3 eye=l.eye;double a=eye.subtract(base).dot(n);if(a<.16)return;
  var out=l.buffers.getBuffer(RenderType.entityTranslucent(skin));Vec3[] projected=new Vec3[3];
  for(int part=0;part<bank.parts.length;part++){
   float[] g=bank.parts[part];int s=part*12;
   triangle:for(int j=0;j<g.length;j+=24){
    for(int q=0;q<3;q++){
     int k=j+q*8;float x=g[k],y=g[k+1],z=g[k+2];
     Vec3 r=Combat.local(l.p,forward,dot(s,x,y,z)+pose[s+3],dot(s+4,x,y,z)+pose[s+7],dot(s+8,x,y,z)+pose[s+11]);
     double b=r.subtract(base).dot(n);if(b<=0)continue triangle;
     Vec3 virtual=r.subtract(n.scale(2*b)),m=eye.lerp(virtual,a/(a+b)),d=m.subtract(base);
     if(d.y<.14||d.y>7.23||abs(d.x*side.z-d.z*side.x)>1.99)continue triangle;
     projected[q]=m.add(n.scale(.077+.033/(1+b)));
    }
    for(int q=0;q<4;q++){int u=min(2,q);l.vertex(out,projected[u],0xad98dcff,g[j+8*u+6],g[j+8*u+7]);}
   }
  }
 }
 float dot(int s,float x,float y,float z){return pose[s]*x+pose[s+1]*y+pose[s+2]*z;}
}