package fw.aware;

import net.minecraft.world.phys.Vec3;
import static java.lang.Math.*;
import static fw.aware.DefenseGear.*;
import static fw.aware.SteelPaint.*;
import static northatlas.ArcherySkills.*;

/** A short northern recurve, built around the grip, arrow shelf and string
 * nock. The same limb geometry is used in the player's hands and in F5. */
final class BowRig {
    private static final int EBONY=0x291e28, WALNUT=0x874125, MAPLE=0xca7531,
        HORN=0x3e3734, BEVEL=0xf5c267, BLUEING=0x263953, LEATHER=0x19584e;
    private static final double[] STATIONS={.105,.173,.238,.323,.405,.479,.525,.562,.60,.625};
    private static final double[] PROFILE={.002,-.009,.002,.033,.074,.124,.173,.202,.208,.194};
    private static final double[] FLEX={0,.002,.008,.019,.042,.08,.105,.119,.122,.115};
    private static final double[] WIDTH={.026,.03,.023,.021,.019,.016,.014,.013,.012,.008};
    private final DefenseGear g;
    private final Vec3 grip,forward,up,right;
    private final double draw,scale,vibration,time;
    private final int sign,light;
    final Vec3 rest,nock;

    static int light(int technique){
        return switch(technique){
            case PIERCE->0x92eaff;case RAPID->0xffab48;case FAN->0xffda73;
            case LURE->0x9bf999;case WIRE->0xff8849;case RAIN->0xa7bfff;default->0x6aecd2;
        };
    }
    BowRig(DefenseGear gear,Vec3 grip,Vec3 look,Vec3 top,int sign,double scale,
           double draw,double vibration,double time,int mode){
        this(gear,grip,look,top,sign,scale,draw,vibration,time,mode,.407);
    }
    BowRig(DefenseGear gear,Vec3 grip,Vec3 look,Vec3 top,int sign,double scale,
           double draw,double vibration,double time,int mode,double reach){
        g=gear;this.grip=grip;forward=look.normalize();up=normal(forward,top);
        right=forward.cross(up).normalize();this.sign=sign;this.scale=scale;
        this.draw=sat(draw);this.vibration=vibration;this.time=time;light=light(mode);
        rest=local(-sign*.044,.128,0);
        nock=rest.subtract(forward.scale((.198+reach*this.draw+.046*vibration)*scale))
                .add(right.scale(sign*(.038-.035*this.draw)*scale));
    }
    // Dispatcher origin is the centre of a moving projectile.
    BowRig(DefenseGear gear,Vec3 axis,Vec3 top,double size,int mode){
        g=gear;forward=axis;up=normal(axis,top);right=forward.cross(up).normalize();
        grip=Vec3.ZERO;sign=1;scale=size;vibration=draw=time=0;
        light=light(mode);nock=axis.scale(-.43*size);rest=Vec3.ZERO;
    }
    Vec3 local(double lateral,double height,double depth){
        return grip.add(right.scale(lateral*scale)).add(up.scale(height*scale)).add(forward.scale(depth*scale));
    }
    void rod(Vec3 a,Vec3 b,Vec3 across,double radius,double end,double thickness,int base,int edge){
        Vec3 axis=b.subtract(a).normalize();if(axis.lengthSqr()<.9)return;
        Vec3 h=normal(axis,across),v=h.cross(axis).normalize();
        Vec3 l=h.scale(radius*scale),r=h.scale(end*scale),d=v.scale(thickness*scale);
        Vec3 a0=a.subtract(l),a1=a.add(l),b0=b.subtract(r),b1=b.add(r);
        g.flat(a0.add(d),a1.add(d),b1.add(d),b0.add(d),base);
        g.flat(a0.subtract(d),b0.subtract(d),b1.subtract(d),a1.subtract(d),shade(base,.8));
        g.flat(a1.add(d),a1.subtract(d),b1.subtract(d),b1.add(d),edge);
        g.flat(a0.add(d),b0.add(d),b0.subtract(d),a0.subtract(d),shade(base,.52));
        g.flat(a0.add(d),a0.subtract(d),a1.subtract(d),a1.add(d),shade(edge,.57));
        g.flat(b0.add(d),b1.add(d),b1.subtract(d),b0.subtract(d),edge);
    }
    void ferrule(Vec3 c,Vec3 dir,double length,double radius,int hue){
        Vec3 lateral=normal(dir,right);
        g.band(c,dir,lateral,dir.cross(lateral),-length*scale,length*scale,radius*scale,radius*scale,hue);
    }
    Vec3 station(int side,int i){
        double bend=draw+.075*vibration*side;
        return local(0,side*(STATIONS[i]-max(0,(STATIONS[i]-.24)*.22*bend)),-PROFILE[i]-FLEX[i]*bend);
    }
    void limb(int side){
        Vec3 a=station(side,0);
        for(int i=1;i<STATIONS.length;i++){
            Vec3 b=station(side,i);
            double w0=WIDTH[i-1],w1=WIDTH[i];
            int wood=i<3||i>=7?BLUEING:i%3==0?WALNUT:0xa55429;
            rod(a,b,right,w0,w1,i<3?.025:.014,wood,i>=7?HORN:MAPLE);
            // Narrow longitudinal laminations and a bone fillet, not a flat tint.
            Vec3 off=forward.scale(-(i<3?.026:.0148)*scale);
            g.ribbon(a.add(off),b.add(off),right.scale((i<3?.009:.004)*scale),i<3?BRASS:i>6?BEVEL:MAPLE);
            if(i>=3&&i<=6){
                Vec3 rim=right.scale(-sign*(w0+w1)*.34*scale);
                g.ribbon(a.add(rim).add(off),b.add(rim).add(off),right.scale(.00165*scale),BONE);
            }
            if(i==1||i==2||i==6||i==8){
                var axis=b.subtract(a).normalize();
                ferrule(b,axis,i<=2?.013:.007,w1*1.10+.004,i==2||i==8?BEVEL:BRASS);
                if(i==1)ferrule(b.add(axis.scale(.013*scale)),axis,.004,w1*1.14+.005,BONE);
            }
            a=b;
        }
        Vec3 tip=station(side,8);
        var centre=tip.lerp(nock,.54).add(right.scale(.018*vibration*side*scale));
        double w=.00187;
        rod(tip,centre,right,w,w,w*.75,0xe3cc9d,0xc0ad9a);
        rod(centre,nock,right,w,w,w*.75,0xffebb2,0xdfbb6d);
        rod(nock,nock.lerp(centre,.14),right,.003,.003,.0027,0x52342a,0xcd965b);
    }
    void build(boolean enchanted,boolean ready){
        limb(-1);limb(1);
        rod(local(0,-.116,0),local(0,.122,0),right,.026,.027,.024,EBONY,LEATHER);
        for(int i=0;i<8;i++){
            double y=-.098+i*.027;
            ferrule(local(0,y,0),up,.011,.0335,i%3==0?0x2a7761:LEATHER);
        }
        for(int s:new int[]{-1,1}){
            ferrule(local(0,s*.119,0),up,.009,.038,BRASS);
            ferrule(local(0,s*.11,0),up,.003,.0395,BEVEL);
        }
        Vec3 rune=local(0,.175,-.041);
        g.stud(rune,up,right,forward.reverse(),.036*scale,0xdf9139);
        g.stud(rune.subtract(forward.scale(.01*scale)),up,right,forward.reverse(),.024*scale,ready?light:0x25736e);
        g.stud(rune.subtract(forward.scale(.019*scale)),up,right,forward.reverse(),.010*scale,ready?WHITE:0x43c1a8);
        if(enchanted||ready){
            for(int j=2;j<=6;j++){
                double v=sat(.6+.4*sin(time*.27-j*.7));
                Vec3 a=station(1,j),b=station(1,j+1);
                var edge=right.scale(sign*.006*scale).subtract(forward.scale((j==2?.019:.016)*scale));
                g.ribbon(a.add(edge),b.add(edge),right.scale(.0025*scale),shade(ready?light:0xcc87ff,.56+.52*v));
            }
        }
        // Two tied feather streamers lag the bend of the upper limb.
        Vec3 c=station(1,6).add(right.scale(.016*sign*scale));
        for(int i=0;i<2;i++){
            Vec3 end=c.add(right.scale(sign*(.048+i*.015+.012*sin(time*.124+i)+.021*vibration)*scale))
                     .add(up.scale(-(.128+.035*i)*scale)).add(forward.scale((.027*i+.042*vibration)*scale));
            Vec3 neck=c.lerp(end,.39);
            rod(c,neck,right,.002,.002,.0016,BONE,BONE);
            rod(neck,neck.lerp(end,.58),right,.006,.014,.002,i==0?0x2a9e85:BRASS,BONE);
            rod(neck.lerp(end,.58),end,right,.014,.0008,.002,i==0?0x0b655e:0xdfa953,BEVEL);
        }
    }
    void arrow(double spread,int hue,double width,boolean spectral){
        Vec3 dir=rest.subtract(nock).normalize();
        dir=dir.scale(cos(spread)).add(right.scale(sin(spread))).normalize();
        Vec3 shaft=normal(dir,right),wing=dir.cross(shaft).normalize();
        Vec3 origin=nock.subtract(dir.scale(.019*scale));
        Vec3 tip=nock.add(dir.scale(.793*scale));
        rod(origin,tip,shaft,.0061*width,.0058*width,.0059*width,0xbc763f,0xf6d697);
        Vec3 neck=tip.subtract(dir.scale(.03*scale));
        rod(neck,tip,shaft,.01*width,.01*width,.01*width,BRASS,BONE);
        var apex=tip.add(dir.scale(.085*scale));
        for(int i:new int[]{1,-1}){
            Vec3 edge=neck.add(wing.scale(i*.028*scale*width));
            Vec3 ridge=tip.add(shaft.scale(.01*scale*width));
            g.tri(edge,apex,ridge,spectral?BEVEL:i==1?EDGE:STEEL);
            g.tri(edge,apex,tip.subtract(shaft.scale(.01*scale*width)),i==1?COLD:BLUEING);
            Vec3 tail=origin.add(dir.scale(.036*scale));
            Vec3 spur=tail.subtract(dir.scale(.016*scale)).add(wing.scale(.023*scale*width*i));
            Vec3 far=tail.add(dir.scale(.111*scale));
            Vec3 mid=far.subtract(dir.scale(.034*scale)).add(wing.scale(.019*scale*width*i));
            g.flat(tail,spur,mid,far,i==1?hue:shade(hue,.66));
            g.tri(spur,mid,mid.subtract(wing.scale(.009*scale*width*i)),BONE);
        }
    }
}
