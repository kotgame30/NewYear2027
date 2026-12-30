package fw.aware;

import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static fw.aware.BladeFilm.*;

/** Uncorked use-model. A bevelled flask, separate glass and inner meniscus,
 * brass rings, relief stamp, and a removable wooden stopper. */
final class Cruet {
 static final String[] STAMP={
  "0111110/1111111/1001001/1001001/0111110/0101010/0101010",
  "1001001/0101010/0011100/1111111/0011100/0101010/1001001",
  "0001100/0011000/0110000/1111111/0000110/0001100/0011000",
  "0100010/0010100/0100010/1000001/0100010/0010100/0100010"
 };
 static int blend(int first,int second,double amount){
  double a=clamp(amount,0,1);
  int r=(int)((first>>16)*(1-a)+(second>>16)*a);
  int g=(int)((first>>8&255)*(1-a)+(second>>8&255)*a);
  int b=(int)((first&255)*(1-a)+(second&255)*a);
  return r<<16|g<<8|b;
 }
 static final double[] X={-.74,.74,1,1,.74,-.74,-1,-1};
 static final double[] Z={1,1,.72,-.72,-1,-1,-.72,.72};
 static final double[] L={.77,.57,.45,.53,.73,.96,.72,1};
 final BladeFilm g;
 Cruet(BladeFilm g){this.g=g;}
 Vec3 pt(int i,double r,double h){return new Vec3(r*X[i],h,r*Z[i]*.71);}
 void band(double r,double y,double top,double height,int c,int b,double a){
  for(int j=0;j<8;j++){
   int h=(j+1)%8;
   int lo=blend(0x0b1020,c,L[j]),hi=blend(0x0b1020,b,L[j]);
   g.vertex(pt(j,r,y),lo,a);g.vertex(pt(h,r,y),lo,a);
   g.vertex(pt(h,top,height),hi,a);g.vertex(pt(j,top,height),hi,a);
  }
 }
 void metal(double r,double h,double thickness){
  band(r,h,r,h+thickness*.42,0x522228,0x8e4829,1);
  band(r,h+thickness*.42,r,h+thickness,0xcb762e,0xffd57a,1);
  band(r,h+thickness,r*.89,h+thickness+.015,0xffdd94,0x9b4922,1);
 }
 void draw(int k,double t){
  double opened=gate(t,2.1,5.3),drain=gate(t,6.7,16.3);
  int base=DEEP[k],light=color(k);
  band(.30,-.47,.36,-.4,0x253355,0x9bb7cc,1);
  band(.36,-.4,.36,.15,0x243058,0x639ebb,.48);
  band(.36,.15,.167,.26,0x8bc0d6,0xe3f6fc,.73);
  band(.167,.26,.167,.46,0x6da6b5,0xbceaea,.73);
  double fill=.116-.47*drain;
  band(.346,-.39,.346,fill,blend(base,0x130c31,.44),light,.96);
  band(.347,fill,.339,fill+.018,light,HOT[k],1);
  band(.339,fill+.018,0,fill+.019,light,base,.92);
  for(int j=0;j<8;j++){
   double u=(.09*t+.61*j)%1.;
   Vec3 p=new Vec3(.22*cos(j*22.4)+.011*sin(j+t*.34),-.384+(.37+fill)*u,.248);
   g.dot(p,A.scale(.01),B.scale(.02),HOT[k],sin(u*PI)*.83);
  }
  metal(.366,-.445,.061);metal(.375,.114,.048);
  metal(.216,.331,.074);
  band(.184,.412,.218,.44,0x6a3824,0xffde80,1);
  band(.218,.44,.121,.46,0xffe6a8,0x7d4929,1);
  band(.121,.46,0,.457,0x2d1f24,0x170d18,1);
  if(opened<1){
   double y=.408+.32*opened,rad=.145*(1-gate(opened,.46,1));
   band(rad*.84,y,rad,y+.156,0x8a421e,0xe89a47,1);
   band(rad,y+.156,0,y+.16,0xe5974b,0xffce73,1);
  }
  for(int side:new int[]{-1,1}){
   var p=new Vec3(0,-.116,side*.26);
   g.dot(p,A.scale(.231),B.scale(.231),0xfaba56,1);
   g.dot(p.add(0,0,.003*side),A.scale(.207),B.scale(.207),0x24172a,1);
   int pixel=0;
   for(int j=0;j<STAMP[k].length();j++){
    char bit=STAMP[k].charAt(j);if(bit=='/')continue;
    if(bit=='1'){
     Vec3 x=p.add((pixel%7-3)*.033,(3-pixel/7)*.033,.007*side);
     g.line(x.add(0,-.017,0),x.add(0,.017,0),A,.017,.017,HOT[k],1,1);
    }
    pixel++;
   }
   for(double s:new double[]{-.247,.245}){
    var x=new Vec3(s,0,.264*side);
    g.line(x.add(0,-.32,0),x.add(0,.086,0),A,.006,.014,0xdaffff,.45,.94);
   }
  }
 }
}
