package fw.theatre;

import java.io.*;
import java.util.*;
import net.minecraft.world.phys.Vec3;

// Local matrices were computed from the exact authored GLBs at 40 Hz, in blocks.
// The same matrices drive the renderer, the severable hit target and both cord sockets.
final class Rig {
 static final Rig[] RIGS={new Rig("jumper"),new Rig("warden"),new Rig("magpie")};
 final String slug;
 final String[] name;
 final int[] arm;
 final float[][] quads;
 final Map<String,float[][]> motions=new HashMap<>();
 final int eye,left,right,chest,shoulder;
 Rig(String slug) {
  this.slug=slug;
  try(var f=new DataInputStream(new BufferedInputStream(Objects.requireNonNull(Rig.class.getResourceAsStream("/assets/frosttheatre/"+slug+".rig"))))){
   if(f.readInt()!=0x53544731)throw new IOException("rig header");
   int n=f.readInt();name=new String[n];arm=new int[n];quads=new float[n][];
   for(int j=0;j<n;j++){
    name[j]=f.readUTF();arm[j]=f.readInt();float[] v=quads[j]=new float[f.readInt()*9];
    for(int k=0;k<v.length;k++)v[k]=f.readFloat();
   }
   for(int j=f.readInt();j>0;j--){
    String key=f.readUTF();float[][] rows=new float[f.readInt()][12*n];
    for(float[] m:rows)for(int k=0;k<m.length;k++)m[k]=f.readFloat();
    motions.put(key,rows);
   }
   shoulder=Arrays.asList(name).indexOf("arm_r");
   chest=12*Arrays.asList(name).indexOf("chest");eye=Arrays.asList(name).indexOf("thread_socket");left=Arrays.asList(name).indexOf("doll_socket");right=Arrays.asList(name).indexOf("hand_r");
   if(f.read()!=-1||((eye<0)&&(left<0||right<0)))throw new IOException("socket layout");
  }catch(IOException ex){throw new ExceptionInInitializerError(ex);}
 }
 // Map the shorter pre-contact section to the original 40 Hz action. Recovery
 // keeps its original playback speed. Both the server knot and the client use it.
 static double attackTime(int part,double time,int impact){
  int authored=part==0?19:25;
  return impact<=0?time:time<=impact?time*authored/impact:authored+time-impact;
 }
 static String track(int part,String clip){
  if(part!=2)return clip;
  return switch(clip){
   case "beam","chase" -> "walk";
   case "dive","rise" -> "vault";
   case "drop","recover","stagger" -> "snapped";
   case "slash","thrust","backhand" -> "shears";
   default -> "idle";
  };
 }
 static double frame(int part,String clip,double t,int impact,int last){
  t=Math.max(0,t);
  if(part!=2)return switch(clip){
    case "attack" -> Math.min(last,2*attackTime(part,t,impact));
    case "walk","idle" -> 2*t%last;
    default -> Math.min(last,2*t);
  };
  return Math.clamp(switch(clip){
   case "beam" -> 3*t%last;
   case "chase" -> 4*t%last;
   case "dive" -> t<=6?2*t:t<=25?12+(t-6)*32/19:44+(t-25)*4;
   case "rise" -> t*72/17;
   case "drop" -> 32*t/Math.max(1,impact);
   case "stagger" -> 32+2*t;
   case "recover" -> 46+2*t;
   case "slash","thrust","backhand" -> {
    // The old integer sampler rounded the contact frame to key 35.
    int hit=Math.max(1,impact);
    yield t>=hit?35+(t-hit)*5.3:
      clip.equals("thrust")?t<10?t*2.32:t<17?23.2:23.2+(t-17)*11.8/6:
      clip.equals("backhand")?61.6-t*26.6/hit:35*t/hit;
   }
   default -> 2*t%last;
  },0,last);
 }
 static boolean ensemble(String clip,int flags){
  return clip.equals("beam")||((flags&128)!=0&&(clip.equals("dive")||clip.equals("rise")));
 }
 float[] pose(Performer p){
  int part=p.part(),tick=p.age();
  String key=p.clip();
  float[][] rows=motions.getOrDefault(track(part,key),motions.get("idle"));
  float[] result=rows[(int)Math.round(frame(part,key,tick,p.impact(),rows.length-1))];
  return part==2&&ensemble(key,p.flags())?mixed(p,tick,result):result;
 }
 // Arms inherit the CURRENT chest. Compute a single rigid basis change per
 // side instead of recomputing that matrix for every element of every bone.
 void sleeve(float[] dest,int side,float[] source){
  for(int axis=0;axis<3;axis++){
   int u=chest+axis*4;
   float x=dest[u],y=dest[u+1],z=dest[u+2];
   float a=x*source[chest]+y*source[chest+1]+z*source[chest+2];
   float b=x*source[chest+4]+y*source[chest+5]+z*source[chest+6];
   float c=x*source[chest+8]+y*source[chest+9]+z*source[chest+10];
   for(int bone=0;bone<arm.length;bone++)if(arm[bone]==side){
    int i=bone*12,o=i+axis*4;
    for(int k=0;k<3;k++)dest[o+k]=a*source[i+k]+b*source[i+4+k]+c*source[i+8+k];
    dest[o+3]=dest[u+3]+a*(source[i+3]-source[chest+3])
       +b*(source[i+7]-source[chest+7])+c*(source[i+11]-source[chest+11]);
   }
  }
 }
 float[] mixed(Performer p,int t,float[] body){
  int r=p.getEntityData().get(Performer.A),l=p.getEntityData().get(Performer.B);
  if(p.blend!=null&&p.basis==body&&p.torso==t&&p.rightPose==r&&p.leftPose==l)return p.blend;
  float[][] rows=motions.get("ensemble");
  p.basis=body;
  if(p.blend==null)p.blend=new float[body.length];
  System.arraycopy(body,0,p.blend,0,body.length);
  p.torso=t;p.rightPose=r;p.leftPose=l;
  sleeve(p.blend,1,rows[Math.clamp(r*2,0,rows.length-1)]);
  sleeve(p.blend,2,rows[Math.clamp(l*2,0,rows.length-1)]);
  return p.blend;
 }
 Vec3 socket(Performer p,int side){
  int j=eye>=0?eye:side==0?right:left;
  int off=12*j;
  float[] row=pose(p);
  return p.anchor().add(new Vec3(row[off+3],row[off+7],row[off+11]).yRot((float)-Math.toRadians(p.facing())));
 }
 // Only this low loop has a hitbox. It never needs the bird's 49-bone palette.
 static Vec3 knot(Performer puppet){
  return RIGS[puppet.part()].socket(puppet,puppet.part()).add(0,.34,0);
 }
 // The two sockets are exact. Only the routing guide and the low bend
 // move relative to them. Never draw the cuttable gem outside the actual
 // 0.55 x 0.49 target, even on a fast lunge or between two network updates.
 static Vec3[] cord(Vec3 top,double birdZ,Vec3 eye,Vec3 serverKnot,double beamY,double beamZ){
  Vec3 edge=top,guide=top;
  double extend=smooth((top.y-beamY+.32)/.72);
  if(extend>0){
   double side=smooth((beamZ-birdZ-.02)/1.02);
   double front=Math.max(beamZ+1.02,top.z),rear=Math.min(beamZ-1.02,top.z);
   double guideZ=top.z+extend*(front+side*(rear-front)-top.z);
   edge=new Vec3(top.x,top.y,guideZ);
   guide=new Vec3(top.x,top.y+extend*(beamY-.45-top.y),guideZ);
  }
  Vec3 bend=eye.add(0,.34,0);
  if(serverKnot!=null){
   double offset=bend.distanceTo(serverKnot);
   if(offset>.16)bend=serverKnot.lerp(bend,.16/offset);
  }
  return new Vec3[]{top,edge,guide,bend,eye};
 }
 private static double smooth(double value){
  double t=Math.clamp(value,0,1);
  return t*t*(3-2*t);
 }
}
