package fw.ll;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraft.sounds.*;
import net.minecraft.network.chat.Component;
import java.util.*;
import static fw.ll.Nocturne.*;
import static fw.ll.Actor.*;
import static java.lang.Math.*;
final class Combat {
 static Map<String,List<double[]>> frames=new HashMap<>();
 static Map<String,double[]> bird=new HashMap<>();
 static final List<double[]> root=new ArrayList<>();
 static Vec3 weakPoint(Actor a,int f,int j){
  if(a.kind==5)return tip("breach",f,8,a.point(ORIGIN),dir(a.angle()));
  var row=root.get(min(root.size()-1,f));int t=j*3;return local(a.position(),dir(a.angle()),row[t],row[t+1],row[t+2]);
 }
 static final Map<String,List<double[]>> contacts=new HashMap<>();
 static boolean touches(Actor a,ServerPlayer q,String key){
  boolean bite=key.equals("bite");
  AABB box=q.getBoundingBox().inflate(bite?.035:.04);
  Vec3[] last=new Vec3[2];
  for(double[] row:contacts.get(key)){
   for(int j=0;j<2;j++){
    int t=j*3;Vec3 point=local(a.position(),a.heading,row[t],row[t+1],row[t+2]);
    Vec3 back=point.subtract(a.heading.scale(bite?.135:.36));
    if((box.contains(point)||box.clip(back,point).isPresent()||
        last[j]!=null&&box.clip(last[j],point).isPresent())&&
        visible(a,a.position().add(0,bite?.4:.23,0),point))return true;
    last[j]=point;
   }
  }
  return false;
 }
 static void load(){
  for(String l:lines("tips.txt")){
   String[] r=l.split(" ");contacts.computeIfAbsent(r[0],z->new ArrayList<>()).add(Arrays.stream(r,1,r.length).mapToDouble(Double::parseDouble).toArray());
  }
  for(String l:lines("root.txt"))root.add(Arrays.stream(l.split(" ")).mapToDouble(Double::parseDouble).toArray());
  for(String name:new String[]{"actions","bird"})for(String s:lines(name+".txt")){
  var t=s.split(" ");double[] a=Arrays.stream(t,1,t.length).mapToDouble(Double::parseDouble).toArray();
  if(name.equals("bird"))bird.put(t[0],a);else frames.computeIfAbsent(t[0],k->new ArrayList<>()).add(a);
 }}
 static double height(String k,float f){double[] a=bird.get(k);if(a==null)return 0;int j=Math.max(0,Math.min((int)f,a.length-1));return a[j]+(a[Math.min(j+1,a.length-1)]-a[j])*(f-j);}
 static double ease(double t){t=min(1,max(0,t));return t*t*(3-2*t);}
 static Vec3 dir(float yaw){return new Vec3(-sin(toRadians(yaw)),0,cos(toRadians(yaw)));}
 static Vec3 local(Vec3 p,Vec3 v,double x,double y,double z){return p.add(v.z*x-v.x*y,z,-v.x*x-v.z*y);}
 static Vec3 tip(String k,int i,int finger,Vec3 at,Vec3 v){
  var rows=frames.get(k);double[] a=rows.get(min(rows.size()-1,max(0,i)));int t=1+3*finger;return local(at,v,a[t],a[t+1],a[t+2]);}
 static boolean visible(Actor a,Vec3 x,Vec3 y){return a.level().clip(new ClipContext(x,y,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,a)).getType()==HitResult.Type.MISS;}
 static boolean past(Actor a,float f,int n){return a.oldFrame<n&&f>=n;}
 static boolean hit(Actor a,ServerPlayer p,float power){
  if(!a.target(p)||a.touched.contains(p.getUUID())||a.guarded.contains(p.getUUID()))return false;
  
  if(!p.hurt(a.damageSources().mobAttack(a),power))return false;
  a.touched.add(p.getUUID());if(QA)System.out.println("NOCTURNE HIT "+a.kind+" "+a.clip()+" frame="+a.frame()+" tick="+a.now()+" hp="+p.getHealth());a.impact(p.position().add(0,.84,0));a.sound(SoundEvents.GLASS_HIT,1.21f);return true;
 }
 static boolean cut(Actor a,ServerPlayer p,Vec3 x,Vec3 y,double r,float power){
  AABB box=p.getBoundingBox().inflate(r);
  return (box.contains(x)||box.contains(y)||box.clip(x,y).isPresent())&&visible(a,x,y)&&visible(a,x,p.position().add(0,.8,0))&&hit(a,p,power);
 }
 static double gap(Actor a,Entity p){return a.position().subtract(p.position()).horizontalDistance();}
 static void decide(Actor a,ServerLevel w,ServerPlayer p){
  double d=gap(a,p);boolean sight=a.hasLineOfSight(p);int i=a.kind;
  if(i==5){boss(a,w,p,d,sight);return;}
  Glasshouse.decide(a,w,p,d,sight);
 }
 static void finish(Actor a,String k){
  if(a.kind==5&&k.equals("phase")&&a.level() instanceof ServerLevel w&&a.target(a.victim)){
   // The three optional flowers discharge once in phase two, even in a party.
   if(a.phase==2&&!a.solarStun&&Conservatory.aligned(w)==3){
    a.solarStun=true;a.begin("stagger");Chimes.cue(w,a.position(),"bloom",1.3f,.72f);
    for(ServerPlayer p:w.players())if(member(p))Conservatory.hint(p,"Свет бутонов ослепил Стекольщика · атакуй!");
    if(QA)System.out.println("D03 SOLAR STUN");
    return;
   }
   if(MirrorStep.start(a,w,a.victim))return;
  }
  if(a.keeper()&&k.equals("recover")&&a.target(a.victim)&&!a.secondCast&&a.hasLineOfSight(a.victim)){
   a.secondCast=true;a.begin(a.cycle%2==0?"strafe_L":"strafe_R");return;
  }
  if(k.equals("hurt")&&a.kind==3&&a.stage==1){
   a.stage=2;Vec3 v=a.victim==null?new Vec3(1,0,0):a.position().subtract(a.victim.position()).multiply(1,0,1).normalize();
   int best=-99;
   for(int j=0;j<12;j++){
    Vec3 d=dir(j*30);int n=0;
    for(int t=1;t<=9;t++){
     Vec3 r=d.scale(t*.38);if(!a.level().noCollision(a,a.getBoundingBox().move(r))||a.level().getBlockState(BlockPos.containing(a.position().add(r).add(0,-.3,0))).isAir())break;n++;}
    int score=(int)(d.dot(v)*4)+min(n,7)+(n>=4&&n<9?4:0);if(score>best){best=score;a.goal=a.position().add(d.scale(max(0,n-1)*.38));}
   }
   a.face(a.goal);a.begin("slip");return;
  }
  if(k.equals("slip")){a.begin("mend");return;}
  if(k.equals("mend")){if(a.victim!=null)a.face(a.victim.position());a.begin("return");return;}
  if(k.equals("accelerate")){a.begin("hover");a.ready=a.tickCount+3;return;}
  if(k.equals("takeoff")){a.flying=true;a.begin("accelerate");return;}
  if(k.equals("land")){a.setNoGravity(false);a.flying=false;}
  if(a.kind==4&&k.startsWith("strafe_")){a.begin(a.rest());a.ready=a.tickCount+1;return;}
  if(k.equals("charge")){a.begin("flash");return;}
  if(k.equals("flash")){a.begin("recover");return;}
  if(k.equals("brace")&&a.target(a.victim)){a.begin("snare");return;}
  if(k.equals("snare")&&a.target(a.victim)&&a.touched.contains(a.victim.getUUID())&&gap(a,a.victim)<1.49&&a.hasLineOfSight(a.victim)){
   a.face(a.victim.position());a.begin("slam");return;
  }
  if(k.equals("sever")){a.begin("stagger");return;}
  if(k.equals("brake")&&a.target(a.victim)){Glasshouse.dive(a,a.victim);return;}
  if(a.kind==1&&a.keeper()&&k.equals("miss")&&a.target(a.victim)&&!a.secondCast&&a.hasLineOfSight(a.victim)&&gap(a,a.victim)<2.35&&Glasshouse.queue(a,(ServerLevel)a.level(),a.victim,31,true)){
   a.secondCast=true;a.face(a.victim.position());a.begin("brace");return;
  }
  if(k.equals("dive")||a.kind==2&&k.equals("miss")){a.cycle++;a.begin(a.cycle%2==0?"bank_L":"bank_R");a.ready=a.tickCount+18;return;}
  a.begin(a.rest());a.ready=a.tickCount+(a.kind==5?(k.equals("breach")||k.equals("stagger")?8:4):k.equals("wake")||k.equals("feint")?1:Glasshouse.REST[a.kind]);
 }
 static void advance(Actor a,ServerLevel w,String k,float f){
  ServerPlayer p=a.victim;
  if(a.kind==5){bossMotion(a,w,k,f);return;}
  Glasshouse.advance(a,p,k,f);
  Vec3 from=a.point(ORIGIN);Vec3 v=a.heading;
  if(a.kind==2){
   a.setDeltaMovement(Vec3.ZERO);
   Vec3 dest=from.add(0,height(k,f)-height(k,0),0);
   if(k.equals("dive")||k.equals("miss")){
    double h=ease((f-9)/27);Vec3 goal=a.goal==null?from:a.goal;
    dest=from.lerp(goal.add(0,height(k,0),0),h).add(0,height(k,f)-height(k,0),0);
   }else if(k.startsWith("bank"))dest=dest.add(new Vec3(v.z,0,-v.x).scale((k.endsWith("L")?1:-1)*ease(f/24)*1.25));
   a.move(MoverType.SELF,dest.subtract(a.position()));a.fallDistance=0;
   if(k.equals("dive")&&past(a,f,36)){
    boolean ok=false;for(var q:w.players())if(a.target(q)&&a.distanceTo(q)<1.17&&a.hasLineOfSight(q))ok|=hit(a,q,10);
    if(!ok)a.change("miss");
   }return;
  }
  if(k.startsWith("turn")){a.face(a.position().add(dir(a.angle()+(k.endsWith("L")?1:-1)*90*(min(36,f)-max(0,a.oldFrame))/36)));return;}
  if(k.equals("slip")&&a.goal!=null){Vec3 dest=from.lerp(a.goal,ease((f-24)/34));a.move(MoverType.SELF,dest.subtract(a.position()));}
  if(k.equals("mend")&&past(a,f,57)){a.heal(7);if(QA)System.out.println("INK REPAIRED "+a.getHealth());}
  if(k.equals("snare")&&f>32&&f<=46&&a.target(p)&&a.touched.contains(p.getUUID())&&a.hasLineOfSight(p)){
   p.push(-v.x*.145,.01,-v.z*.145);p.hurtMarked=true;
  }
  int contact=switch(k){case "bite"->18;case "snare"->32;case "slam"->22;case "flash"->6;case "strike"->20;default->-1;};
  if(contact<0||!past(a,f,contact))return;
  boolean ok=false;
  for(ServerPlayer q:w.players()){
   boolean flash=k.equals("flash");
   Vec3 origin=flash?a.point(END):a.position();
   if(!a.target(q)||origin.distanceToSqr(q.position())>(flash?26:25))continue;
   Vec3 delta=q.position().subtract(origin);double z=delta.dot(v),x=delta.x*v.z-delta.z*v.x;
   if(flash){
    // Once the rose opens the stained tiles stay fixed. Do not shift the area of
    // effect under a second player when the caster is struck or pushed aside.
    Vec3 upper=origin.add(0,1.51,0),feet=q.position().add(0,.2,0);
    if(Glasshouse.lit(a.keeper(),a.getEntityData().get(ECHO),x,z)&&abs(delta.y)<1.3
            &&visible(a,upper,feet)&&visible(a,a.position().add(0,1.51,0),feet))ok|=hit(a,q,11);
   }else if(a.hasLineOfSight(q)){
    if(k.equals("bite")||k.equals("snare")){
     if(touches(a,q,k))ok|=hit(a,q,k.equals("bite")?9:10);
    }else if(z>-.17&&z<(k.equals("slam")?1.68:2.48)&&abs(delta.y)<1.16&&abs(x)<(k.equals("slam")?1.17:.66))ok|=hit(a,q,k.equals("slam")?13:9);
   }
  }
  if(!ok&&Set.of("bite","strike","snare").contains(k))a.change("miss");
  if(k.equals("flash"))a.sound(SoundEvents.AMETHYST_BLOCK_CHIME,1.2f);
 }
 static final double[] mirrors={-65,55,147};
 static Vec3 across(int i){return dir((float)mirrors[i]);}
 static Vec3 plane(int i){return new Vec3(2168.5,65.35,-2831.5).subtract(across(i).scale(17));}
 static Vec3 normal(int i){return across(i).scale(cos(toRadians(12))).add(0,sin(toRadians(12)),0);}
 static boolean inGlass(int i,Vec3 m){Vec3 d=m.subtract(plane(i)),v=across(i);return abs(d.x*v.z-d.z*v.x)<2.06&&d.y>.1&&d.y<7.45;}
 static Vec3 reflect(int i,Vec3 source,Vec3 target){
  Vec3 P=plane(i),n=normal(i);double a=source.subtract(P).dot(n),b=target.subtract(P).dot(n);
  if(min(a,b)<=0)return null;
  Vec3 m=source.lerp(target.subtract(n.scale(2*b)),a/(a+b));
  return inGlass(i,m)?m:null;
 }
 static boolean openToMirror(Actor a,int i,Vec3 p,Vec3 m){
  Vec3 v=p.subtract(m);
  double thickness=Hunt.thickness(a,i,m,p);
  return v.length()>max(1,thickness+.2)&&visible(a,p,m.add(v.normalize().scale(thickness)));
 }
 static boolean aim(Actor a,ServerLevel w,ServerPlayer p,String k){
  return aimFrom(a,w,p,k,a.position(),true);
 }
 static boolean aimFrom(Actor a,ServerLevel w,ServerPlayer p,String k,Vec3 basePos,boolean commit){
  int frame=k.equals("delay")?55:36;
  for(int j=0;j<3;j++){
   int i=(j+a.cycle)%3;if(get(w,"llglass","silver"+i)>0||a.clip().equals(k)&&a.getEntityData().get(MIRROR)>=0&&a.getEntityData().get(MIRROR)!=i)continue;
   Vec3 end=p.position().add(0,1.56,0),n=normal(i),mirrored=end.subtract(n.scale(2*end.subtract(plane(i)).dot(n)));
   Vec3 yaw=mirrored.subtract(basePos).multiply(1,0,1).normalize().yRot((float)toRadians(25));
   Vec3 origin=tip(k,frame,1,basePos,yaw),m=reflect(i,origin,end);
   if(m==null||!openToMirror(a,i,origin,m)||!openToMirror(a,i,end,m)||origin.distanceTo(m)+end.distanceTo(m)>43||!visible(a,basePos.add(0,2.44,0),origin))continue;
   if(!commit)return true;
   a.face(basePos.add(yaw));a.getEntityData().set(MIRROR,i);if(QA)System.out.println("NOCTURNE BOUNCE "+i+" "+origin+" > "+m+" > "+end);a.put(BOUNCE,m);a.put(END,end);return true;
  }
  // Prefer the fixed silver surface. The articulated centre facet can also turn toward the perimeter.
  // Never switch mirrors during the wind-up or choose glass behind cover.
  int best=-1;double cost=Double.POSITIVE_INFINITY;Vec3 bestYaw=null,bestPoint=null;
  Vec3 end=p.position().add(0,1.56,0);
  for(int i=0;i<3;i++){
   if(get(w,"llglass","silver"+i)>0||a.clip().equals(k)&&a.getEntityData().get(MIRROR)>=0&&a.getEntityData().get(MIRROR)!=i)continue;
   Vec3 n=normal(i),base=plane(i),front=across(i);
   if(end.subtract(base).dot(n)<.85||basePos.subtract(base).dot(n)<1.0)continue;
   Vec3 side=new Vec3(front.z,0,-front.x);
   Vec3 middle=base.add(0,1.68,0).subtract(front.scale(1.68*tan(toRadians(12))));
   for(double lateral:new double[]{0,1.35,-1.35}){
    Vec3 m=middle.add(side.scale(lateral));
    Vec3 yaw=m.subtract(basePos).multiply(1,0,1).normalize().yRot((float)toRadians(25));
    Vec3 origin=tip(k,frame,1,basePos,yaw);
    Vec3 u=origin.subtract(m),v=end.subtract(m);
    double length=u.length()+v.length();
    if(length>43||u.dot(n)<.75||u.length()<1.25||v.length()<1.25)continue;
    double facing=u.normalize().add(v.normalize()).normalize().dot(n);
    // Both rays must stay on the silvered side. The client draws a diamond
    // tilted along this bisector, even for an oblique shot near the entrance.
    if(facing<.47||v.normalize().dot(n)<.14||u.normalize().dot(n)<.14)continue;
    double score=length+18*(1-facing)+abs(lateral)*.65;
    if(score>=cost||!openToMirror(a,i,origin,m)||!openToMirror(a,i,end,m)
       ||!visible(a,basePos.add(0,2.44,0),origin))continue;
    cost=score;best=i;bestYaw=yaw;bestPoint=m;
   }
  }
  if(best<0)return false;
  if(!commit)return true;
  a.face(basePos.add(bestYaw));a.getEntityData().set(MIRROR,best);
  a.put(BOUNCE,bestPoint);a.put(END,end);
  if(QA)System.out.println("NOCTURNE FACET "+best+" "+bestPoint+" > "+end);
  return true;
 }
 static void boss(Actor a,ServerLevel w,ServerPlayer p,double d,boolean sight){
  int intact=0;for(int j=0;j<3;j++)if(get(w,"llglass","silver"+j)==0)intact++;
  float hp=a.getHealth()/a.getMaxHealth();int ph=hp<=.3||intact==0?3:hp<=.66?2:1;
  if(a.phase<ph){a.phase=ph;a.bar.setName(Component.literal("Стекольщик · "+(ph==2?"Послесвет":"Последняя грань")));a.begin("phase");return;}
  if(a.tickCount<a.ready){Hunt.chase(a,p,d,sight);return;}
  if(intact==0)a.pathToGlass=null;
  if(a.pathToGlass!=null){
   if(a.pathToGlass.advance(a,w,p))return;
   a.pathToGlass=null;
  }
  if(intact>0&&sight&&d<3.65&&a.closeStrikes>=2&&a.tickCount>=a.nextArc&&a.tickCount>=a.restUntil){
   a.nextArc=a.tickCount+46;
   if(MirrorStep.start(a,w,p))return;
  }
  double angle=net.minecraft.util.Mth.wrapDegrees(Math.toDegrees(Math.atan2(a.getX()-p.getX(),p.getZ()-a.getZ()))-a.angle());
  if(abs(angle)>120&&d<4.2&&a.tickCount>=a.turnReady){
   a.begin(angle>0?"turn_L":"turn_R");a.turnReady=a.tickCount+46;return;
  }
  a.getEntityData().set(MIRROR,-1);String k="";
  // Introduce the glint before the first lunge, but only if both segments are clear.
  // Approaching quickly or cutting behind a trunk still denies the opening shot.
  if(a.cycle==0&&intact>0&&sight&&d>5.5&&aim(a,w,p,"reflect")){
   a.begin("reflect");a.cycle++;a.restUntil=a.tickCount+86;a.last="reflect";
   return;
  }
  boolean canRush=sight&&d>5.6&&d<12.6&&a.tickCount>=a.nextRush;
  if(canRush&&!a.last.equals("pierce")&&(a.cycle%3!=1||a.last.equals("reflect")||a.last.equals("delay"))&&Hunt.lunge(a,w,p))return;
  if(d>3.7&&(d>=5.65||a.last.equals("ram")||!sight)&&intact>0&&a.tickCount>=a.restUntil){
   String ray=ph>=2&&a.cycle%2==0?"delay":"reflect";
   if(aim(a,w,p,ray)){k=ray;a.restUntil=a.tickCount+(ph==1?70:55);}else a.restUntil=a.tickCount+5;
  }
  if(k.isEmpty()&&canRush&&Hunt.lunge(a,w,p))return;
  if(k.isEmpty()&&sight&&d<5.65){
   a.face(p.position());
   if(d<1.85&&p.isBlocking()&&!a.last.equals("clamp"))k="clamp";
   else if(d>3.54&&d<5.12&&!a.last.equals("ram"))k="ram";
   else if(d<=3.54){
    String[] choices=ph==1?new String[]{"sweep","smash","stab","reverse"}:new String[]{"duet","smash","stab","sweep","reverse"};
    k=choices[a.cycle%choices.length];if(k.equals(a.last))k=choices[(a.cycle+1)%choices.length];
   }
  }
  if(k.isEmpty()){Hunt.chase(a,p,d,sight);return;}
  if(k.equals("reflect")||k.equals("delay"))a.closeStrikes=0;
  else if(d<3.65)a.closeStrikes++;
  a.cycle++;a.last=k;a.begin(k);a.sound(SoundEvents.AMETHYST_BLOCK_CHIME,k.equals("delay")?.57f:1.1f);
 }
 static void bossMotion(Actor a,ServerLevel w,String k,float f){
  int lock=switch(k){case "sweep","duet"->11;case "reverse"->7;case "smash"->18;case "stab","clamp"->6;case "ram"->15;default->0;};
  if(Hunt.dash(a)>0)lock=0;
  if(f<lock&&a.target(a.victim)&&a.hasLineOfSight(a.victim)){
   Vec3 delta=a.victim.position().subtract(a.position());
   float target=(float)toDegrees(atan2(-delta.x,delta.z));
   float rot=net.minecraft.util.Mth.clamp(net.minecraft.util.Mth.wrapDegrees(target-a.angle()),-5f,5f);
   a.face(a.position().add(dir(a.angle()+rot)));
  }
  if(k.startsWith("turn")){float ang=a.angle()+(k.endsWith("L")?1:-1)*49.847f*(min(40,f)-max(0,a.oldFrame))/40;a.face(a.position().add(dir(ang)));return;}
  int j=a.getEntityData().get(MIRROR);Vec3 from=a.point(ORIGIN),v=a.heading;
  if(k.equals("reflect")||k.equals("delay")){
   int fire=k.equals("reflect")?36:55;if(j<0||get(w,"llglass","silver"+j)>0){a.begin("stagger");return;}
   if(past(a,f,fire))a.sound(SoundEvents.GLASS_BREAK,1.8f);
   if(f<fire){
    if(past(a,f,18))Chimes.cue(w,a.point(BOUNCE),"edge",.94f,1.35f);
    if(f<18&&a.target(a.victim)&&a.point(END).distanceTo(a.victim.position().add(0,1.56,0))>.12)aim(a,w,a.victim,k);
    return;
   }
   Vec3 start=tip(k,fire,1,from,v),m=a.point(BOUNCE),end=a.point(END);
   double prev=max(0,(a.oldFrame-fire)*Hunt.RAY),next=(f-fire)*Hunt.RAY;
   double d=start.distanceTo(m);
   boolean split=k.equals("delay");
   Hunt.ray(a,w,start,m,prev,next,split?15:14);
   if(next>d){
    if(prev<=d)a.sound(SoundEvents.AMETHYST_BLOCK_BREAK,1.56f);
    Hunt.ray(a,w,m,end,prev-d,next-d,split?15:14);
    if(split)for(int branch:new int[]{-1,1}){
     Vec3 crown=Hunt.crown(a,m),fork=Hunt.shard(a,crown,end,branch);
     if(QA&&prev<=d)System.out.println("HUNT FORK "+branch+" "+fork);
     Hunt.ray(a,w,crown,fork,prev-d,next-d,12);
    }
   }
   return;
  }
  boolean rush=Hunt.dash(a)>0;
  Vec3 previous=a.position();
  if(rush)Hunt.glide(a,f);
  if(k.equals("smash"))Hunt.wave(a,w,f);
  if(k.equals("ram")||k.equals("breach")){
   double distance=-frames.get(k).get(min((int)f,frames.get(k).size()-1))[0];
   a.move(MoverType.SELF,from.add(v.scale(distance)).subtract(a.position()));
   if(k.equals("ram")&&f>=27&&a.oldFrame<40)for(int i=0;i<3;i++){
    if(get(w,"llglass","silver"+i)!=0)continue;
    var contact=Silver.sweep(i,from,v,(int)a.oldFrame,(int)f);
    if(contact==null||a.position().distanceToSqr(contact.tip())>=4.4*4.4)continue;
    Vec3 m=contact.point();
    if(!openToMirror(a,i,a.position().add(0,2,0),m))continue;
    if(a.target(a.victim))a.blockedBy(a.victim);
    glass(w,i,true);
    if(QA)System.out.println("NOCTURNE SHATTER "+i+" "+m);
    a.impact(m);a.getEntityData().set(MIRROR,i);a.change("breach");
    Chimes.action(a,"breach");a.sound(SoundEvents.GLASS_BREAK,.62f);return;
   }
  }
  if(k.equals("breach"))return;
  if(k.equals("duet")&&past(a,f,46)){a.touched.clear();a.guarded.clear();}
  if(k.equals("smash")&&past(a,f,36))a.sound(SoundEvents.ANVIL_LAND,.65f);
  for(int m=max(1,(int)a.oldFrame+1);m<=f;m++){
   boolean active=switch(k){case "sweep"->m>=23&&m<=34;case "duet"->m>=23&&m<=34||m>=46&&m<=58;case "reverse"->m>=17&&m<=29;case "smash"->m>=34&&m<=38;case "ram"->m>=30&&m<=39;case "stab"->m>=19&&m<=25;case "clamp"->m>=17&&m<=22;default->false;};
   if(!active)continue;
   for(ServerPlayer p:w.players()){
    if(!member(p)||!a.hasLineOfSight(p)||a.distanceTo(p)>4.4)continue;
    boolean jaw=k.equals("clamp");float power=switch(k){
     case "smash"->16;case "ram"->15;case "clamp","duet"->10;
     case "stab"->rush?15:13;default->12;
    };
    Vec3 origin=rush?a.position():from;
    Vec3 before=rush?previous:from;
    for(int l=jaw?3:0;l<(jaw?5:3);l++){
     Vec3 x=tip(k,m-1,l,before,v),y=tip(k,m,l,origin,v);
     Vec3 wrist=tip(k,m,jaw?7:6,origin,v);
     if(cut(a,p,x,y,jaw?.46:.23,power)||cut(a,p,wrist,y,.25,power)||(!jaw&&cut(a,p,tip(k,m,5,origin,v),wrist,.26,power)))break;
    }
    if(k.equals("smash")&&p.position().distanceTo(tip(k,36,1,from,v))<=1.15)hit(a,p,power);
   }
  }
 }
}


