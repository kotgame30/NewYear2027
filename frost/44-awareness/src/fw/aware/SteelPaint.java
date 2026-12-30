package fw.aware;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Small depth-tested, camera-relative mesh. Every blade in the scene shares
 * this batch. The penumbra is vertex colour, so the palette survives both
 * daylight on snow and unlit rooms without a shader pack or a bloom pass.
 */
final class SteelPaint {
 static final Vec3 Y=new Vec3(0,1,0),X=new Vec3(1,0,0);
 static final int IVORY=0xfff9df,WHITE=0xf5ffff,INK=0x152642,
  CYAN=0x68e8fb,BLUE=0x2176d7,NAVY=0x194887,
  GOLD=0xffca58,RUST=0xca5021,COPPER=0xff8540,
  JADE=0x54f3b2,GREEN=0x16877d,VIOLET=0xada5ff;
 final Vec3 eye,right,up;
 // Interleaving builders on one Tesselator would flush the other builder's
 // vertices into the wrong batch. Share this second buffer between frames.
 private static final class Opaque { static final Tesselator BUFFER=new Tesselator(65536); }
 private final boolean separate;
 private Tesselator source(){return separate?Opaque.BUFFER:Tesselator.getInstance();}
 private BufferBuilder mesh;
 private int vertices;
 SteelPaint(RenderLevelStageEvent e){this(e,false);}
 SteelPaint(RenderLevelStageEvent e,boolean separate){
  this.separate=separate;
  var cam=e.getCamera();
  eye=cam.getPosition();right=new Vec3(cam.getLeftVector()).reverse();up=new Vec3(cam.getUpVector());
 }
 static double sat(double v){return Math.clamp(v,0,1);}
 static double ease(double v){double t=sat(v);return t*t*(3-2*t);}
 static double out(double v){double t=1-sat(v);return 1-t*t*t;}
 static double noise(int k){int a=k*0x27d4eb2d;a^=a>>>15;a*=0x85ebca6b;return ((a^(a>>>13))&65535)/65535.;}
 static int tint(int rgb,double a){return (rgb&0xffffff)|((int)(255*sat(a))<<24);}
 static Vec3 side(Vec3 axis){Vec3 s=axis.cross(Y);return s.lengthSqr()<1.e-5?X:s.normalize();}
 private void v(Vec3 p,int c){
  mesh.addVertex((float)(p.x-eye.x),(float)(p.y-eye.y),(float)(p.z-eye.z)).setColor(c);
 }
 void quad(Vec3 a,Vec3 b,Vec3 c,Vec3 d,int ca,int cb,int cc,int cd){
  if(vertices>=98000||((ca|cb|cc|cd)>>>24)==0)return;
  if(mesh==null)mesh=source().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
  v(a,ca);v(b,cb);v(c,cc);v(d,cd);vertices+=4;
 }
 void finish(RenderLevelStageEvent event){finish(event,false);}
 void finish(RenderLevelStageEvent event,boolean solid){
  if(mesh==null)return;
  var data=mesh.build();if(data==null)return;
  var shader=RenderSystem.getShader();var stack=RenderSystem.getModelViewStack();
  stack.pushMatrix().set(event.getModelViewMatrix());RenderSystem.applyModelViewMatrix();
  RenderSystem.enableDepthTest();RenderSystem.depthMask(solid);RenderSystem.disableCull();
  RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
  try{RenderSystem.setShader(GameRenderer::getPositionColorShader);BufferUploader.drawWithShader(data);}
  finally{
   stack.popMatrix();RenderSystem.applyModelViewMatrix();RenderSystem.setShader(()->shader);
   RenderSystem.enableCull();RenderSystem.disableBlend();RenderSystem.depthMask(true);
  }
 }
 // The ends of each stroke are interpolated independently, including alpha.
 void line(Vec3 a,Vec3 b,double w0,double w1,int color,double a0,double a1){
  if((a0<=.001&&a1<=.001)||a.distanceToSqr(b)<.0000001)return;
  Vec3 n=b.subtract(a).cross(eye.subtract(a)).normalize();
  if(n.lengthSqr()<.5)n=right;
  Vec3 lo=n.scale(w0),hi=n.scale(w1);
  int c=tint(color,a0),d=tint(color,a1);
  quad(a.subtract(lo),b.subtract(hi),b.add(hi),a.add(lo),c,d,d,c);
 }
 void flash(Vec3 at,double r,int color,double alpha){
  if(r<.002||alpha<.004)return;
  Vec3 last=at.add(right.scale(r));
  int a=tint(color,alpha),b=tint(color,0);
  for(int j=1;j<=10;j++){
   double t=.62831853*j;Vec3 next=at.add(right.scale(r*Math.cos(t))).add(up.scale(r*Math.sin(t)));
   quad(at,last,next,at,a,b,b,a);last=next;
  }
 }
 void star(Vec3 pos,double r,int color,double power,double angle){
  if(power<.01||r<.002)return;
  if(r>.048)flash(pos,1.66*r,color,.32*power);
  for(int j=0;j<2;j++){
   double a=angle+j*Math.PI/2;
   Vec3 t=right.scale(Math.cos(a)).add(up.scale(Math.sin(a))).scale(r*(j==0?1:.71));
   line(pos,pos.add(t),r*.145,0,color,power,.35*power);
   line(pos,pos.subtract(t),r*.145,0,color,power,.35*power);
  }
  Vec3 h=right.scale(.18*r),u=up.scale(.22*r);int c=tint(WHITE,power);
  quad(pos.subtract(h),pos.add(u),pos.add(h),pos.subtract(u),c,c,c,c);
 }
 void facet(Vec3 pos,Vec3 along,double radius,int bright,int base,double power){
  if(radius<.001||power<.01)return;
  Vec3 n=along.cross(eye.subtract(pos)).normalize().scale(radius);
  Vec3 a=pos.subtract(along.scale(.38)),b=pos.add(along.scale(.62));
  Vec3 c=pos.add(n),d=pos.subtract(n);
  quad(a,c,b,a,tint(base,.68*power),tint(bright,power),tint(WHITE,power),tint(base,.68*power));
  quad(a,d,b,a,tint(INK,.61*power),tint(base,power),tint(bright,power),tint(INK,.61*power));
 }
 void plume(Vec3 pos,Vec3 normal,double age,int seed,int n,double scale,int bright,int base,boolean frost){
  if(age<0||age>14||pos.distanceToSqr(eye)>40*40)return;
  var side=side(normal);var lift=side.cross(normal).normalize();
  if(pos.distanceToSqr(eye)>225)n=(n+1)/2;
  for(int j=0;j<n;j++){
   int k=seed+79*j;double t=age-noise(k+5)*.8,life=4.5+noise(k+8)*8;
   if(t<0||t>=life)continue;
   double phase=t/life,a=6.283*noise(k);
   var dir=side.scale(Math.cos(a)).add(lift.scale(Math.sin(a))).add(normal.scale(.18-.86*noise(k+2))).normalize();
   double vel=(.055+.16*noise(k+3))*scale;
   var d=dir.scale(vel).add(0,scale*(.024+.065*noise(k+6)),0);
   var q=pos.add(d.scale(t*(1-.025*t))).add(0,-.0085*t*t*scale,0);
   Vec3 tail=d.scale((1-.05*t)*(.44+.68*noise(k+4))).add(0,-.017*t*scale,0);
   double power=(1-ease((phase-.28)/.72))*.94;
   double w=(.009+.016*noise(k+7))*scale*(1-phase*.65);
   if(frost&&j%3==0)facet(q,tail.scale(1.7),w*2,bright,base,power);
   else{
    line(q.subtract(tail),q,0,w*1.52,base,0,power*.85);
    line(q.subtract(tail.scale(.7)),q,0,w*.64,bright,.12*power,power);
   }
   if(j%4==0)star(q,w*2.7,bright,power,.23+.08*t);
  }
  if(age<5){
   flash(pos,.42*scale,base,.38*(1-ease(age/4)));
   star(pos,scale*(.29-.035*age),bright,1-ease(age/5),.15+.09*age);
  }
 }
 // One broad gradient wake, a thin cutting edge and a separated accent.
 // The mesh shares endpoints, so extreme close-up diagonals have no seams.
 interface Path { Vec3 at(double phase); }
 void cut(Path path,double tail,double head,double width,int bright,int shade,double alpha,int steps){
  if(head-tail<.003||alpha<=.004||vertices>=95000)return;
  Vec3 last=null,offset=null;
  double prev=0;
  Vec3 next=path.at(tail),p;
  for(int i=0;i<=steps;i++){
   double f=i/(double)steps,u=tail+(head-tail)*f;
   p=next;next=path.at(Math.min(head,u+(head-tail)/steps));
   Vec3 tang=next.subtract(i==0?p:last);
   Vec3 n=tang.cross(eye.subtract(p)).normalize();
   if(offset!=null&&offset.dot(n)<0)n=n.reverse();
   double k=Math.pow(Math.max(.00001,Math.sin(Math.PI*Math.pow(f,1.46))),.73);
   double glow=Math.min(1,4*f)*Math.min(1,10*(1-f))*alpha;
   Vec3 delta=n.scale(width*k);
   if(i>0){
    strip(last,p,offset,delta,-1.88,-.09,shade,0,.56,prev,glow);
    strip(last,p,offset,delta,.04,.22,INK,.73,.01,prev,glow);
    strip(last,p,offset,delta,-.09,.75,shade,.5,0,prev,glow);
    strip(last,p,offset,delta,-.96,-.16,bright,.02,.67,prev,glow);
    strip(last,p,offset,delta,-.16,.045,bright,.74,.98,prev,glow);
    strip(last,p,offset,delta,.045,.105,shade,.78,.36,prev,glow);
    strip(last,p,offset,delta,-.13,.027,WHITE,.99,.96,prev,glow);
    if(i>steps*.16&&i<steps*.88)strip(last,p,offset,delta,-1.32,-1.27,bright,.55,.13,prev,glow);
   }
   last=p;offset=delta;prev=glow;
  }
 }
 void strip(Vec3 a,Vec3 b,Vec3 x,Vec3 y,double lo,double hi,int color,double ca,double cb,double prev,double glow){
  // This is the hot path for crossed trails. Write edge offsets straight to
  // the batch rather than allocating eight temporary vectors per strip.
  if(vertices>=98000||Math.max(prev,glow)*Math.max(ca,cb)<1./255)return;
  if(mesh==null)mesh=source().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_COLOR);
  edge(a,x,lo,tint(color,ca*prev));edge(b,y,lo,tint(color,ca*glow));
  edge(b,y,hi,tint(color,cb*glow));edge(a,x,hi,tint(color,cb*prev));vertices+=4;
 }
 private void edge(Vec3 p,Vec3 offset,double scale,int color){
  mesh.addVertex((float)(p.x-eye.x+offset.x*scale),(float)(p.y-eye.y+offset.y*scale),(float)(p.z-eye.z+offset.z*scale)).setColor(color);
 }
}
