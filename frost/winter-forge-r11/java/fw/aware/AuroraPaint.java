package fw.aware;

import net.minecraft.client.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import static fw.aware.Signatures.*;
import static fw.aware.SteelPaint.*;
import static java.lang.Math.*;

/** Rime, enamel and stained glass. Two depth-tested draw calls for the entire forge. */
@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class AuroraPaint {
    static final Vec3 Z=new Vec3(0,0,1);
    static final double TAU=2*PI;
    static final int[] dark=new int[22],lit=new int[22];
    static final ThreadLocal<Boolean> drawing=ThreadLocal.withInitial(()->false);
    static {
        for(int i=1;i<=21;i++){
            var p=NorthArms.plan(i);
            dark[i]=Integer.parseInt(p.tone(),16);
            lit[i]=p.color();
        }
    }
    static Vec3 radial(Vec3 x,Vec3 y,double a){return x.scale(cos(a)).add(y.scale(sin(a)));}
    static Vec3 radial(double a){return radial(X,Z,a);}
    static int blend(int a,int b,double t){return IronDance.mix(a,b,(float)t);}
    static Vec3 living(Entity e,Vec3 fallback,float dt){
        if(e==null||e.isRemoved())return fallback;
        return e.getPosition(dt).add(0,e.getBbHeight()*.52,0);
    }
    static class Frame {
        final SteelPaint m,s;
        final Minecraft mc;
        final ForgeWire.Scene f;
        final Entity actor,target;
        final Vec3 a,b,dir,right,flat,ac,tc;
        final int i,k,op,seed;
        final float dt;
        final double t,u,fade,pop,step;
        final boolean self;
        int hot,base;
        Frame(Minecraft mc,SteelPaint m,SteelPaint s,AuroraArms.Cue c,float dt){
            this.mc=mc;this.m=m;this.s=s;this.dt=dt;
            f=c.fx();i=f.weapon();op=f.act();k=f.variant();a=f.a();b=f.b();
            seed=f.actor()*89+f.target()*37+(int)c.since();
            t=AuroraArms.ticks-c.since()+dt;u=t/max(1,f.ticks());
            fade=1-ease((u-.56)/.44);pop=out(u*3.4);step=out(u);
            actor=mc.level.getEntity(f.actor());target=f.target()<0?null:mc.level.getEntity(f.target());
            self=actor==mc.getCameraEntity()&&mc.options.getCameraType().isFirstPerson();
            ac=living(actor,a,dt);tc=living(target,b,dt);
            Vec3 v=b.subtract(a);
            dir=v.lengthSqr()<.0001?(actor==null?Z:actor.getViewVector(dt)):v.normalize();
            right=side(dir);flat=Y.cross(right).normalize();
            hot=lit[i];base=dark[i];
        }
        void ray(Vec3 a,Vec3 b,double w,double p){
            m.line(a,b,w*1.9,w*2.7,base,p*.28,p*.11);
            m.line(a,b,w,w,hot,p,p*.83);
            m.line(a,b,w*.34,w*.12,WHITE,p,p*.77);
        }
        void band(Vec3 at,Vec3 x,Vec3 y,double r,double w,double angle,double part,double p){
            if(w<=.001||p<.006||r<.008||part<.001)return;
            int n=(int)(max(14,min(56,28*r))*part)+4;
            Vec3 last=null,axis=null;double prev=0;
            for(int j=0;j<=n;j++){
                double v=j/(double)n;
                Vec3 d=radial(x,y,angle+TAU*v*part);
                var pt=at.add(d.scale(r));var z=d.scale(w);
                double l=p*(part<.995?sin(PI*v):1);
                if(last!=null){
                    m.strip(last,pt,axis,z,-1.45,-.08,base,0,.65,prev,l);
                    m.strip(last,pt,axis,z,-.75,-.10,hot,.02,.47,prev,l);
                    m.strip(last,pt,axis,z,-.10,.14,hot,.99,.86,prev,l);
                    m.strip(last,pt,axis,z,.14,.95,base,.43,0,prev,l);
                }
                last=pt;axis=z;prev=l;
            }
        }
        void halo(Vec3 at,double r,double w,double p){band(at.add(0,.039,0),X,Z,r,w,0,1,p);}
        void sign(Vec3 pos,Vec3 x,Vec3 y,double r,double a,int n,double p){
            if(p<.005)return;
            band(pos,x,y,r,.042*r,0,1,p);
            for(int j=0;j<n;j++){
                double v=a+j*TAU/n;
                Vec3 d=radial(x,y,v),e=radial(x,y,v+PI*.5),q=pos.add(d.scale(r));
                Vec3 tip=q.add(d.scale(.17*r)),tail=q.subtract(d.scale(.23*r));
                Vec3 l=q.add(e.scale(.078*r)),h=q.subtract(e.scale(.078*r));
                m.quad(tail,l,tip,h,tint(base,p),tint(WHITE,p),tint(hot,p),tint(base,p));
                ray(l,tip,.009*r,p);ray(tip,h,.009*r,p);
                band(pos,x,y,r*.84,.054*r,v+.053,1./n-.021,p);
                for(int k=1;k<=3;k++){
                    Vec3 jolt=radial(x,y,v+k*TAU/(4*n));
                    m.line(pos.add(jolt.scale(.84*r)),pos.add(jolt.scale((k==2?.93:.88)*r)),.007*r,.002*r,hot,p,p);
                }
            }
        }
        void spray(Vec3 at,double radius,double height,double progress,double p,int n,int key){
            for(int j=0;j<n;j++){
                int h=key*73+j*97;double a=TAU*noise(h),v=(progress+noise(h+4))%1;
                Vec3 x=at.add(radial(a+v*.54).scale(radius*(.5+.5*noise(h+5)))).add(0,height*v,0);
                double g=p*sin(PI*v);
                if(j%3==0)m.star(x,.034+.11*noise(h+3),hot,g,a+v*.75);
                else m.facet(x,Y.scale(.13+.19*noise(h+6)),.016+.014*noise(h+2),hot,base,.98*g);
            }
        }
        void wake(Vec3 a,Vec3 b,double size,double ang,double p){
            if(p<=.01)return;
            Vec3 d=b.subtract(a).normalize(),r=side(d),y=r.cross(d);
            for(int j=0;j<3;j++){
                double h=ang+TAU*j/3;
                m.cut(v->a.lerp(b,v).add(radial(r,y,h+4*v).scale(size*sin(PI*v))),max(0,u*1.43-.66),min(1,u*2.6),.061*size+.024,hot,base,p,15);
            }
        }
        void arc(Vec3 at,Vec3 x,Vec3 y,double size,double angle,double sweep,double width,double p){
            m.cut(v->at.add(radial(x,y,angle+sweep*v).scale(size)),max(0,u*1.35-.5),min(1,u*2.6+.15),width,hot,base,p,21);
        }
        // Five actual facets round a tilted core. The dark face writes depth only while the crystal exists.
        void shard(Vec3 at,Vec3 length,double r,double p,boolean solid){
            if(p<.005||length.lengthSqr()<.0001)return;
            Vec3 n=length.normalize(),x=side(n),y=x.cross(n),tip=at.add(length);
            int steps=5;
            for(int j=0;j<steps;j++){
                double a=j*TAU/steps;
                var d=radial(x,y,a);var e=radial(x,y,a+TAU/steps);
                Vec3 l=at.add(d.scale(r*.66)),h=at.add(e.scale(r*.66));
                Vec3 q=at.add(length.scale(.56)).add(d.scale(r)),w=at.add(length.scale(.56)).add(e.scale(r));
                int c=blend(base,hot,.31+.29*sin(a)),k=blend(base,INK,.67+.2*cos(a));
                var layer=solid&&p>.96?s:m;
                layer.quad(l,h,w,q,tint(k,p),tint(k,p),tint(c,p),tint(c,p));
                layer.quad(q,w,tip,tip,tint(c,p),tint(c,p),tint(j%2==0?WHITE:hot,p),tint(hot,p));
                m.line(q,tip,r*.027,.004,WHITE,.26*p,.94*p);
                if(j%2==0)m.line(q,l,r*.024,r*.06,hot,.84*p,0);
            }
            m.star(tip,r*.64,hot,p,.3);m.flash(tip,r*1.83,hot,.24*p);
        }
        void model(int raw,Vec3 at,Vec3 x,Vec3 y,double h,double alpha,boolean plus){
            if(alpha<.04||at.distanceToSqr(m.eye)>24*24)return;
            var fig=IronDance.model(raw);double r=h/fig.radius();
            var z=x.cross(y);var v=new Vec3[4];
            for(var part:fig.parts()){
                if(!IronDance.show(part.name(),raw,plus,3,false))continue;
                for(var face:part.faces()){
                    for(int j=0;j<4;j++){
                        int d=j*3;float[] p=face.points;
                        v[j]=at.add(x.scale((p[d]-fig.cx())*r)).add(y.scale((p[d+1]-fig.cy())*r)).add(z.scale(p[d+2]*r));
                    }
                    int rgb=face.emission!=0?hot:blend(face.tint,hot,.16+.14*face.nx+.09*face.ny);
                    int c=tint(rgb,alpha);s.quad(v[0],v[1],v[2],v[3],c,c,c,c);
                }
            }
        }
        void craft(){
            if(op==1){m.plume(a,Y,t,seed,23,.82,IVORY,GOLD,false);halo(a,.73*step,.06,fade);return;}
            var at=a.add(0,.3+.6*pop+.06*sin(t*.23),0);
            model(i,at,radial(.6+t*.073),Y,.97*pop*fade,.94*fade,k==2);
            sign(a,X,Z,.84*pop,.05*t,7,fade);
            spray(a,.7,1.76,u*1.4,fade,17,seed);
            m.flash(at,.94,base,.44*fade);m.plume(a,Y,t,seed,27,1.1,hot,GOLD,true);
        }
        void start(){
            if(!self||op!=CHARGE){
                if(i==14&&k>0)hot=IronDance.stoneTint(k);
                if(i==4)hot=switch(k){case 1->0xff738c;case 2->JADE;case 3->0xff9534;default->VIOLET;};
                if(op==ALTER||op==ALERT)sign(ac.add(0,-.8,0),X,Z,.83*pop,u*2,i==2?7:4,fade);
                if(i==12&&target!=null)wake(ac,tc,.54,1,fade);
            }
            var h=ac.add(0,-.7,0);
            for(int j=0;j<(i==10?9:5);j++){
                double v=j*2.4+i;
                var q=h.add(radial(v+u*1.9).scale(.49+.33*(1-u))).add(0,u*(1+.7*noise(seed+j)),0);
                if(i==10&&op==ALERT)m.flash(q,.22,0xff7752,.52*fade);
                else if(i==20||i==19||i==8)m.star(q,.115,hot,fade,v+u);
                else m.facet(q,Y.scale(.22),.035,hot,base,fade);
            }
        }
        void impact(){
            if(i==11&&k==11){hot=0xd4caff;base=0x663fc1;}
            if(i==14&&k!=0)hot=IronDance.stoneTint(k);
            var at=b.subtract(dir.scale(.16));
            m.plume(at,dir,t,seed,10,op==IMPACT?.69:.96,hot,base,i!=1&&i!=6);
            if(i==5||i==7||i==2){
                sign(at,right,right.cross(dir),(.28+.23*step),-.35*u,i==2?7:i==5?4:3,fade);
                return;
            }
            double slant=switch(i){case 1->1.12;case 3->.11;case 8->.14;case 11->k==11?.72:-.72;case 6,14->1.36;default->-.55;};
            var x=radial(right,Y,slant);
            arc(b.add(flat.scale(.92)),x,flat,1.22,-2.36,1.61,.062+((i==6||i==14)?.067:0),fade);
            if(i==4||i==8||i==13)ray(at.subtract(dir.scale(.69)),at.add(dir.scale(.62)),.022,fade);
            if(i==17||i==6&&k>=75)spray(b.add(0,-.54,0),.57,1.6,u,fade,7,seed);
        }
        void medicine(){
            for(int j=0;j<2;j++){
                double angle=PI*j;
                m.cut(v->ac.add(radial(angle+v*5.7).scale(.63+.18*sin(PI*v))).add(0,-.8+1.86*v,0),max(0,u*1.52-.58),min(1,u*1.83),.065,j==0?hot:0xff9a9c,j==0?0x196761:base,fade,23);
            }
            if(!self){
                var pos=ac.add(0,1.31+u*.36,0);
                ray(pos.add(0,-.23,0),pos.add(0,.23,0),.046,fade);
                ray(pos.add(m.right.scale(.22)),pos.subtract(m.right.scale(.22)),.046,fade);
            }
            spray(ac.add(0,-.9,0),.64,1.91,u,fade,12,seed);
        }
        void silence(){
            if(op==END){
                sign(tc.add(0,1.12,0),m.right,m.up,.29*pop,t*.09,5,fade);
                ray(tc.add(0,.92,0).subtract(m.right.scale(.29)),tc.add(0,1.35,0).add(m.right.scale(.29)),.029,fade);return;
            }
            Vec3 at=a.lerp(b,step);
            band(at,right,right.cross(dir),.62,.16,.17+t*.09,.86,fade);
            arc(at.subtract(dir.scale(1.13)),dir,right.add(0,.31,0).normalize(),1.23,-.83,1.66,.14,fade);
            wake(a,b,.36,0,fade);
        }
        void serpent(){
            var x=a.add(0,.91,0);var h=b.add(0,.91,0);
            for(int j=0;j<2;j++){
                double k=PI*j;
                m.cut(v->x.lerp(h,v).add(radial(right,Y,k+TAU*v).scale(.42+.23*sin(PI*v))),max(0,u*1.49-.55),min(1,u*2.6),.072,j==0?JADE:IVORY,GREEN,fade,27);
            }
            ray(x,h,.036,fade);m.plume(h,flat,t,seed,19,1,hot,base,false);
        }
        void gate(){
            if(op==END){m.plume(b,dir,t,seed,18,1.26,WHITE,base,true);sign(b,right,Y,.87*pop,t*.11,4,fade);return;}
            var centre=b.add(0,.94,0);
            for(int j=-1;j<=1;j++){
                var pos=centre.add(right.scale(j*(k==0?.58:1.04))).subtract(flat.scale(abs(j)*.34));
                var x=right.subtract(flat.scale(.38*j)).normalize();
                double scale=k==1?.51:.31;
                double hh=(1.03-abs(j)*.21)*pop;
                Vec3 l=pos.subtract(x.scale(scale)),h=pos.add(x.scale(scale));
                Vec3 tip=pos.add(0,hh,0),heel=pos.add(0,-hh,0);
                int deep=tint(base,.22*fade),light=tint(hot,.65*fade);
                m.quad(l,h,h.add(0,hh*.71,0),l.add(0,hh*.71,0),deep,deep,light,light);
                m.quad(l,h,h.add(0,-hh*.71,0),l.add(0,-hh*.71,0),deep,deep,light,light);
                for(var q:new Vec3[]{l,h}){
                    ray(q.add(0,-hh*.71,0),q.add(0,hh*.71,0),.024,fade);
                    ray(q.add(0,hh*.71,0),tip,.019,fade);
                    ray(q.add(0,-hh*.71,0),heel,.019,fade);
                }
                m.star(tip,.14,hot,fade,t*.1);
                if(j==0)sign(pos,x,Y,scale,0,4,fade);
            }
            wake(a.add(0,.34,0),b.add(0,.34,0),.8,.2,fade);
        }
        void rift(){
            Vec3 prev=a.add(0,.06,0);
            for(int j=1;j<=17;j++){
                double z=j/17.,rise=out((u-.24*z)*5)*fade;
                Vec3 spot=a.lerp(b,z).add(right.scale((noise(seed+j)-.5)*.49)).add(0,.068,0);
                if(rise<=0)continue;
                double sig=(j%2==0?1:-1),h=.39+.87*noise(seed+j*10);
                var edge=spot.add(right.scale(sig*(.34+noise(j)*.52))).add(flat.scale(.24));
                if(op==REPEAT){spot=spot.add(right.scale(sig*.64));hot=0xffefa0;base=COPPER;}
                m.line(prev,spot,.16,.17,0x33192e,rise,.83*rise);
                ray(prev,spot,.089,rise);ray(spot,edge,.035,rise);prev=spot;
                if(j%2==0)shard(edge.subtract(Y.scale(.17)),Y.scale(rise*h).add(right.scale(sig*.24)),.25*rise,rise,false);
                if(j%3==0)m.plume(spot,flat,t-j*.32,seed+j,8,1.13,hot,base,true);
            }
        }
        void hound(){
            if(op==FIELD_FX){
                Vec3 h=right.scale(.113),z=flat.scale(.108);
                var p=a.subtract(flat.scale(.034));
                double alpha=.97*(1-ease((u-.52)*2.1));
                int c=tint(hot,alpha),d=tint(base,alpha);
                m.quad(p.subtract(h),p.add(z),p.add(h),p.subtract(z),d,c,d,c);
                for(int j=0;j<4;j++){
                    var n=p.add(right.scale((j-1.5)*.077)).add(flat.scale(j==0||j==3?.1:.16));
                    m.quad(n.subtract(h.scale(.26)),n.add(z.scale(.42)),n.add(h.scale(.26)),n.subtract(z.scale(.42)),d,c,c,d);
                }
            }else if(op==CAST){
                for(int j=0;j<5;j++){
                    double z=(u+j*.18)%1;
                    Vec3 pt=a.add(flat.scale(.64+z*2.68)).add(0,-.75,0);
                    for(int n:new int[]{-1,1})ray(pt.add(right.scale(n*.31)),pt.add(flat.scale(.42)),.032,fade*(1-z));
                }
            }
        }
        void firelight(){
            boolean ring=op==FIELD_FX;
            double radius=b.distanceTo(a)*step;
            for(int j=0;j<3;j++){
                double y=.15+j*.3;
                band(a.add(0,y,0),flat,right,radius*(1-.067*j),.18,ring?0:-1.22,ring?1:2.44/TAU,fade*(1-j*.22));
            }
            if(ring)spray(a,radius,1.55,u,fade,26,seed);
            else for(int j=0;j<7;j++){
                var at=a.add(radial(flat,right,(j-3)*.29).scale(radius));
                m.facet(at.add(0,.33,0),Y.scale(.57),.085,hot,base,fade);
            }
        }
        void bell(){
            if(k==1){hot=0x94f8ff;base=0x457dab;}
            if(k==2){hot=IVORY;base=0xf0ad36;}
            if(k==3){hot=0xffdfca;base=0xe25125;}
            sign(a.add(0,.052,0),X,Z,3.75,.41*k,8,.64*fade);
            halo(a,3.75*step,.22,fade);
            var p=a.add(0,1.41+.34*pop,0);
            for(int j=0;j<6;j++){
                double h=j*.12;
                band(p.add(0,h,0),X,Z,.24+.31*pow(1-j*.19,2),j==0?.13:.052,0,1,fade);
            }
            m.facet(p.add(0,-.09,0),Y.scale(.47),.14,IVORY,GOLD,fade);
            m.star(p.add(0,.71,0),.36,hot,fade,PI/4);
            for(int j=0;j<8;j++){
                Vec3 x=a.add(radial(j*PI/4+k*.41).scale(3.75*step)).add(0,.05,0);
                m.line(x,x.add(0,1.42,0),.052,.01,hot,fade,0);
            }
        }
        void crossed(){
            for(int j=0;j<=1;j++){
                var x=radial(right,Y,.77+j*1.54);
                int h=j==0?hot:0xc2b1ff;
                m.cut(v->b.add(x.scale((v-.5)*3.25)).add(dir.scale(.21*sin(PI*v)-.38)),
                    max(0,u*1.38-.6),min(1,u*2.8),.166,h,j==0?GOLD:base,fade,23);
                band(b,right,Y,.92*step,.37,t*.156+j*PI,.44,fade);
            }
            m.plume(b,dir,t,seed,23,1.23,IVORY,base,true);
        }
        void mirror(){
            var x=a.add(0,.89,0);var y=b.add(0,.89,0);
            wake(x,y,.94,1.05,fade);wake(y,x,.72,-.59,fade);
            for(Vec3 z:new Vec3[]{x,y}){
                sign(z,right,Y,1.08*pop,t*.12,5,fade);
                for(int j=0;j<7;j++){
                    double v=TAU*j/7;
                    var pt=z.add(radial(right,Y,v+t*.08).scale(.3+u*1.08));
                    m.facet(pt,radial(right,Y,v-t*.09).scale(.46),.09,hot,base,fade);
                }
            }
        }
        void rune(){
            if(k==2||k==3){
                double r=k==3?5:3.17;
                sign(a.add(0,.06,0),X,Z,r*step,t*.017,6,fade);
                for(int j=0;j<6;j++){
                    var pt=a.add(radial(t*.017+j*PI/3).scale(r*step));
                    shard(pt,Y.scale((k==3?.49:1.39)*fade),.19,.83*fade,false);
                }
                if(k==2)m.plume(a.add(0,1,0),Y,t,seed,33,1.56,hot,base,true);
            }else if(k==0){
                ray(a,b,.081,fade);
                for(int j=1;j<=3;j++)sign(a.lerp(b,.22*j+.13*step),right,right.cross(dir),.55*fade,t*.15-j*.4,4,fade);
            }else{
                var x=radial(right,right.cross(dir),.88*(k-10)-.87);
                arc(a.lerp(b,step).subtract(dir),x,dir,1.35,.47,2.19,.16,fade);wake(a,b,.25,.5*k,fade);
            }
        }
        void winter(){
            if(op==FIELD_FX){
                double h=out(t*.18)*(1-ease((u-.92)*12.5)),p=1-ease((u-.91)*11.1);
                var axis=flat.scale(.32+noise(k)*.25).add(Y.scale(1.48+noise(k+8)*.89));
                shard(a.add(0,-.17,0),axis.scale(h),.39*h,p,true);
                for(int j:new int[]{-1,1}){
                    var x=a.add(right.scale(j*.29)).add(0,-.1,0);
                    shard(x,axis.scale(.52*h).add(right.scale(j*.37*h)),.22*h,.76*p,false);
                }
                halo(a,.65*h,.048,p);
                if(k%2==0)spray(a,.72,1.94,u*2.7,p,7,k);
                if(t<9)m.plume(a,flat,t,seed,10,1.12,hot,base,true);
            }else if(op==CAST){
                sign(a.add(0,.05,0),X,Z,1.37*step,u,6,fade);
            }else{
                var x=a.add(0,.49,0);
                m.plume(x,Y,t,seed,27,1.53,hot,base,true);
                halo(a,(op==END?1.93:2.4)*step,.17,fade);
                for(int j=0;j<7;j++){
                    var n=radial(j*TAU/7);
                    var p=x.add(n.scale(1.57*step)).add(0,sin(u*PI)*noise(seed+j)*1.45,0);
                    m.facet(p,radial(n,Y,j+t*.22).scale(.65*fade),.103,hot,base,fade);
                }
            }
        }
        // A tapered lancet feather with a separate illuminated spine and cut-out barbs.
        void feather(Vec3 root,Vec3 tip,Vec3 side,double w,double p){
            if(w<.001||p<.01)return;
            var mid=root.lerp(tip,.43);var c=mid.add(side.scale(w));var d=mid.subtract(side.scale(w*.75));
            m.quad(root,c,tip,root,tint(base,.46*p),tint(hot,.97*p),tint(WHITE,.98*p),tint(base,.26*p));
            m.quad(root,d,tip,root,tint(INK,.61*p),tint(base,.93*p),tint(hot,.9*p),tint(base,.55*p));
            ray(root,tip,.09*w,.84*p);
            for(int j=0;j<4;j++){
                double v=.13+j*.14;
                Vec3 x=root.lerp(tip,v);
                m.line(x,root.lerp(tip,v+.22).add(side.scale(w*(1-abs(v-.32)))),.074*w,.008*w,WHITE,p*.86,p*.08);
            }
        }
        void totem(){
            if(op==ALTER){
                if(actor==null)return;
                Vec3 x=actor.getViewVector(dt);
                Vec3 hand=ac.add(side(x).scale(actor instanceof net.minecraft.world.entity.player.Player pl&&
                    pl.getMainArm()==HumanoidArm.LEFT?-.42:.42)).add(x.scale(.57));
                for(int j=0;j<20;j++){
                    double a=TAU*noise(j+seed),h=(u+.53*noise(seed+j+21))%1;
                    Vec3 pt=hand.add(radial(a+h*1.14).scale(.15+.34*sin(h*PI))).add(0,-.5+h*1.43,0);
                    m.flash(pt,.21+.23*h,j%3==0?IVORY:WHITE,sin(PI*h)*fade*(self?.18:.48));
                    if(j%3==0)m.star(pt,.116,hot,fade*sin(PI*h),a+t*.05);
                }
                return;
            }
            if(k==1){
                for(int j=-1;j<2;j++){
                    int n=j;
                    m.cut(v->a.lerp(b,v).add(right.scale(n*.19)).add(0,.47+sin(PI*v)*.86,0),max(0,u*1.35-.6),min(1,u*2.23),.064,hot,base,fade,17);
                }
                if(t>5)m.plume(b.add(0,.72,0),dir,t-5,seed,18,1.09,hot,base,true);
            }else if(k==3){
                double r=3.36*step;
                halo(a,r,.32,fade);halo(a,r*.79,.106,fade);
                for(int j=0;j<11;j++){
                    var d=radial(TAU*j/11);var foot=a.add(d.scale(r*.89));
                    shard(foot,d.scale(.42).add(0,.71*fade,0),.21,fade,false);
                }
                m.plume(a,Y,t,seed,24,1.67,hot,base,true);
            }else{
                base=0x6136ae;
                Vec3 mid=a.lerp(b,step);
                feather(mid.subtract(dir.scale(1.17)),mid,right,.19,fade);
                wake(a,b,.36,k*1.44,.81*fade);
            }
        }
        void sun(){
            if(op==ALTER){wake(a,b,.81,.41,fade);m.plume(b,dir,t,seed,18,1.1,IVORY,base,false);return;}
            if(op==CAST){
                var pos=a.lerp(b,out(t/6));double w=.54+.085*sin(t*.4)+.24*ease((u-.71)/.29);
                double l=out(t*.27);
                m.flash(pos,w*2.96,base,.42*l);
                for(int j=0;j<3;j++){
                    double a=t*.053+j*TAU/3;
                    Vec3 x=radial(a),y=Y.scale(.74).add(radial(a+PI/2).scale(.67));
                    band(pos,x,y,w+.19,.088,.26*t+j,.81,l);
                }
                starball(pos,w*l);
                for(int j=0;j<20;j++){
                    double v=(noise(seed+j)+u*2.3)%1;
                    Vec3 q=radial(TAU*noise(j*9)+v*1.38);
                    Vec3 h=pos.add(q.scale((1-v)*3.34+.48)).add(0,.83*sin(j)*sin(PI*v),0);
                    m.line(h.add(q.scale(.35)),h,0,.033,hot,0,sin(PI*v)*l);
                    m.star(h,.089,hot,sin(PI*v)*l,t*.054);
                }
            }else if(op==END){
                m.plume(a,Y,t,seed,46,2.1,hot,base,false);m.flash(a,2.63,base,.62*(1-ease(u*2.2)));
                for(int j=0;j<3;j++){
                    double r=(3.23+k*.21)*step;
                    band(a,radial(j*TAU/3),j==0?Z:radial(Y,radial(j*TAU/3+PI/2),1.18),r,.21,.03,1,fade);
                }
            }else{
                sign(a.add(0,.054,0),X,Z,3.22,t*.023,9,fade);
                for(int j=0;j<42;j++){
                    double z=(u*3.2+noise(seed+j))%1;
                    Vec3 x=radial(j*TAU/42);
                    Vec3 h=a.add(x.scale(3.21+.2*sin(j+t*.065)));
                    m.line(h,h.add(0,.32+(1-z)*.61,0).add(x.scale(.21*z)),.13*(1-z),0,j%2==0?hot:base,.92*fade,.06*fade);
                }
            }
        }
        void starball(Vec3 at,double r){
            if(r<.006)return;
            Vec3 n=at.subtract(m.eye).normalize(),x=side(n),y=x.cross(n);
            for(int j=0;j<18;j++){
                double h=TAU*j/18+.054*t;
                var d=radial(x,y,h);var e=radial(x,y,h+TAU/18);
                var l=at.add(d.scale(r));var q=at.add(e.scale(r));
                int c=tint(j%3==0?GOLD:base,1);
                var v=at.subtract(n.scale(r*.9));
                s.quad(l,q,v,v,c,c,tint(IVORY,1),tint(WHITE,1));
                var tip=at.add(radial(x,y,h+PI/18).scale(r*(1.28+.19*sin(t*.21+j))));
                m.quad(l,q,tip,tip,tint(hot,.87),tint(base,.82),tint(base,0),0);
            }
        }
        void reaper(){
            if(op==ALTER||op==FIELD_FX){
                Vec3 pos=op==ALTER?ac:tc;
                for(int j=0;j<3;j++){
                    int n=j;
                    m.cut(v->a.lerp(pos,v).add(radial(v*TAU+jAngle(n)).scale(sin(PI*v)*.67)).add(0,sin(PI*v)*1.6,0),
                        max(0,u*1.6-.61),min(1,u*1.88),.096,hot,base,fade,18);
                }
                m.flash(pos,.95,hot,pop*fade*.53);
                return;
            }
            Vec3 h=a.lerp(b,ease(min(1,u*1.21)));
            double angle=t*(op==CAST?.53:-.53)+k;
            Vec3 x=radial(flat,right,angle),y=radial(flat,right,angle+PI/2);
            m.cut(v->h.add(radial(x,y,3.28*v-2.85).scale(.91)),0,1,.161,hot,base,fade,17);
            ray(h.subtract(x.scale(.91)),h.add(x.scale(.86)),.031,.81*fade);
            m.facet(h.add(x.scale(.76)),y.scale(.57),.136,hot,base,fade);
            m.star(h,.25,IVORY,fade,t*.09);
            wake(a,b,.28,k,.81*fade);
        }
        double jAngle(int n){return n*TAU/3;}
        void heaven(){
            if(op==TRAIL){
                Vec3 pos=a.lerp(b,Math.min(1,t/7)*Math.min(1,t/7)).add(0,.84,0);
                if(m.eye.distanceToSqr(pos)>1.35)model(19,pos,radial(.34+t*.094),Y.reverse(),2.49*fade,.96*fade,true);
                else m.star(b.add(0,.21,0),.46,hot,fade,t*.12);
                m.line(pos,a.add(0,.46,0),.22,.016,hot,.6*fade,0);
                return;
            }
            if(op==CAST){
                if(!self){
                    Vec3 back=ac.subtract(flat.scale(.31));
                    for(int i=-1;i<=1;i+=2){
                        for(int j=0;j<3;j++){
                            double open=.81*out((t-j*1.28)*.13)*fade;
                            double v=1.36-j*.59+.16*cos(t*.27+j*1.16);
                            Vec3 arm=right.scale(i),root=back.add(0,.48-j*.34,0).add(arm.scale(.21));
                            Vec3 elbow=root.add(radial(arm,Y,v).scale((1.63-.23*j)*open)).subtract(flat.scale(.34));
                            ray(root,elbow,.052,open);
                            m.star(elbow,.18,IVORY,open,PI*.25);
                            for(int l=0;l<8;l++){
                                double w=l/7.;
                                Vec3 shaft=elbow.lerp(root,.78*w);
                                double ang=v-.63-w*1.23;
                                Vec3 tip=shaft.add(radial(arm,Y,ang).scale((2.21-.89*w-.24*j)*open))
                                    .subtract(flat.scale(.35+.52*w));
                                feather(shaft,tip,radial(arm,Y,ang+PI*.5),(.18-.064*w)*open,.95*open);
                            }
                        }
                    }
                }
                double charge=sat(t/19);
                sign(b.add(0,.069,0),X,Z,3.54*pop,-.05*t,6,fade);
                halo(b,3.54*(1-charge),.14,fade);
                spray(b,3.23,4.36,u*.88,fade,28,seed);
                var crown=b.add(0,4.42,0);
                m.star(crown,1.37*charge,IVORY,fade,t*.05);
                m.line(crown,b,.065,.028,IVORY,.83*charge,.11*charge);
            }else{
                double r=.24+.91*(1-ease(u*1.31));
                m.line(a,b,r,r*.49,IVORY,fade,fade);
                m.line(a,b,r*2.3,r*1.7,GOLD,.34*fade,.13*fade);
                for(int j=0;j<12;j++){
                    var d=radial(j*TAU/12);
                    Vec3 n=a.add(d.scale(3.54*step));
                    m.line(n,n.add(0,2.6+noise(j)*1.73,0),.19,.049,hot,fade,0);
                }
                halo(a,3.54*step,.33,fade);
                m.plume(a,Y,t,seed,42,2.1,IVORY,GOLD,true);
            }
        }
        void muzzle(){
            if(i==2&&k==7){hot=0xfffaeb;base=0xff4a29;}
            if(i==10&&k>62){hot=0xffcf7c;base=0xff5422;}
            if(self)return; // TaCZ owns the first-person barrel and muzzle.
            Vec3 from=a.add(dir.scale(i==2?.78:1.04)).add(right.scale(.156)).add(0,-.17,0);
            m.plume(from,dir.reverse(),t,seed,8,.53,hot,base,i!=2);
            if(i==2)sign(from.add(dir.scale(.26)),right,right.cross(dir),(.06+.31*step),u,7,.71*fade);
            else band(from.add(dir.scale(.51*step)),right,right.cross(dir),.42*step,.026,.26,1,fade);
            for(int j=0;j<3;j++){
                double v=TAU*j/3+u;
                var r=radial(right,right.cross(dir),v);
                m.line(from.add(r.scale(.044)),from.add(dir.scale(.91*step)).add(r.scale(.25)),.025,0,hot,fade,0);
            }
        }
        void whiteout(){
            boolean steam=op==ALTER;
            var at=a.add(0,1.08,0);var to=b.add(0,1.06,0);
            for(int j=0;j<3;j++){
                double v=out((u-j*.082)*1.59);
                band(at.lerp(to,v),right,Y,(.26+v*1.11),.154,u*.71+j*2,.87,fade);
            }
            for(int j=0;j<32;j++){
                double v=out((u-noise(j)*.25)*1.5),ang=noise(j+5)*TAU;
                var z=radial(right,Y,ang);
                var pos=at.lerp(to,v*(.62+noise(j+11)*.4)).add(z.scale((v+.3)*noise(j+9)));
                if(steam)m.flash(pos,(.1+.61*v),j%3==0?base:WHITE,.34*fade);
                else m.facet(pos,flat.scale(.64*fade),.066,hot,base,fade);
            }
        }
        void arrow(){
            if(op==TRACE||op==CAST){
                if(target==null||target.isRemoved()||t>1&&target.getDeltaMovement().lengthSqr()<.001)return;
                Vec3 end=target.getPosition(dt);
                Vec3 speed=target.getDeltaMovement().normalize();
                Vec3 tail=end.subtract(speed.scale(min(2.4,end.distanceTo(a))));
                m.line(tail,end,.026,.041,base,0,.73*fade);
                m.line(tail,end,.014,.017,hot,0,fade);
                for(int j=0;j<3;j++)m.star(end.lerp(tail,j*.33),(.135-j*.035),hot,fade,t*.09+j);
                if(op==CAST){
                    Vec3 h=a.add(b.normalize().scale(1.34));
                    sign(h,side(speed),side(speed).cross(speed),.98*pop,-.08*t,5,.79*fade);
                }
            }else if(op==FIELD_FX||op==REPEAT){
                sign(a.add(0,.082,0),X,Z,3.54*pop,-t*.032,5,fade);
                for(int j=0;j<5;j++){
                    var n=radial(j*TAU/5-t*.032);
                    var tip=a.add(n.scale(2.43)).add(0,(op==FIELD_FX?.32+2.81*step:3.98*(1-step)),0);
                    m.star(tip,.33,hot,fade,t*.075);
                    m.line(tip,tip.add(0,op==REPEAT?2:-2,0),.046,.01,hot,fade,0);
                }
            }
        }
        void night(){
            if(op==TRAIL){
                if(target==null||target.isInvisible()||!target.isAlive()||
                   target==mc.getCameraEntity()&&mc.options.getCameraType().isFirstPerson())return;
                var d=AuroraArms.status(f.actor(),21);if(d==null||d.value()<40)return;
                double clock=AuroraArms.ticks+dt;
                var pt=target.getPosition(dt).add(0,target.getBbHeight()+.28+.059*sin(clock*.13),0);
                double r=.186+min(.19,.005*pt.distanceTo(m.eye));
                for(int j=0;j<6;j++){
                    double a=j*PI/3+clock*.048;
                    var edge=radial(m.right,m.up,a);
                    ray(pt,pt.add(edge.scale(r)),.017,1);
                    for(int sign:new int[]{1,-1}){
                        var h=pt.add(edge.scale(r*.57));
                        ray(h,h.add(radial(m.right,m.up,a+.91*sign).scale(.32*r)),.01,.92);
                    }
                }
                m.star(pt,.11,hot,.93,.6);
            }else if(op==ALERT){
                if(self||a.distanceToSqr(m.eye)<1)return;
                var pt=a.add(dir.scale(.73)).add(0,-.091,0);
                double l=sin(PI*min(1,u*1.29));
                double r=min(2.3,.46+.023*pt.distanceTo(m.eye));
                m.flash(pt,r*1.43,base,.63*l);
                m.star(pt,r,hot,l,.069);m.star(pt,r*.53,WHITE,l,.79);
            }else if(op==FIELD_FX){
                if(target==null||target.isInvisible())return;
                var pt=target.getPosition(dt).add(0,target.getBbHeight()+.28+.07*sin(t*.17),0);
                double l=pop*(1-ease((u-.92)/.08));
                if(target==mc.getCameraEntity()&&mc.options.getCameraType().isFirstPerson())return;
                shard(pt,Y.scale(.48),.094,l,false);
                band(pt.add(0,.18,0),X,Z,.24,.046,t*.132,.8,l);
                m.star(pt.add(0,.3,0),.21,hot,l,t*.08);
            }else if(op==END){
                m.plume(b,Y,t,seed,34,k==1?1.87:1.21,hot,base,true);
                for(int j=0;j<(k==1?13:7);j++){
                    var d=radial(TAU*j/13.).add(0,.44*noise(j),0);
                    var x=b.add(d.scale(step*(k==1?3:.98)));
                    m.facet(x,d.scale(.56),.071,hot,base,fade);
                    m.line(b,x,.007,.021,hot,0,.56*fade);
                }
            }
        }
        void draw(){
            if(op<3){craft();return;}
            if(op==IMPACT||op==TRACE&&(i==6||i==14)){impact();return;}
            if(op==CHARGE||op==ALERT&&i==10||op==ALTER&&(i==4||i==2||i==14)){start();return;}
            if(op==TRACE&&(i==2||i==10||i==21)){muzzle();return;}
            switch(i){
                case 1->medicine();
                case 3->silence();
                case 4->serpent();
                case 5->gate();
                case 6->rift();
                case 7->{if(op==TRACE)arrow();else hound();}
                case 8->firelight();
                case 9->bell();
                case 10->whiteout();
                case 11->crossed();
                case 12->mirror();
                case 13->rune();
                case 14->{hot=0xe6bfff;base=0x9e5fff;wake(a,b,.36,.91,fade);m.plume(b,dir,t-5,seed,18,.74,hot,base,true);}
                case 15->winter();
                case 16->totem();
                case 17->sun();
                case 18->reaper();
                case 19->heaven();
                case 20->arrow();
                case 21->night();
            }
        }
    }
    static void snowflakes(Minecraft mc,SteelPaint m,float dt){
        if(AuroraArms.states.isEmpty())return;
        double time=AuroraArms.ticks+dt;
        for(var p:mc.level.players()){
            if(p.isInvisible()||p.isSpectator()||p.distanceToSqr(m.eye)>24*24||
               p==mc.getCameraEntity()&&mc.options.getCameraType().isFirstPerson())continue;
            var d=AuroraArms.status(p.getId(),15);
            if(d==null||d.waitTicks()>0||NorthArms.id(p.getMainHandItem())!=15)continue;
            Vec3 back=Vec3.directionFromRotation(0,net.minecraft.util.Mth.rotLerp(dt,p.yBodyRotO,p.yBodyRot)).reverse();
            Vec3 pos=p.getPosition(dt).add(0,p.getBbHeight()*.64,0).add(back.scale(.4));
            Vec3 right=side(back);
            m.flash(pos,.48,BLUE,.21);
            for(int j=0;j<6;j++){
                double a=TAU*j/6+time*.014;
                var v=radial(right,Y,a);var x=pos.add(v.scale((d.flags()&1)!=0?.86:.64));
                m.line(pos,x,.019,.012,lit[15],1,.94);
                for(int sign:new int[]{-1,1}){
                    var limb=pos.add(v.scale((d.flags()&1)!=0?.52:.37));
                    m.line(limb,limb.add(radial(right,Y,a+.84*sign).scale(.265)),.015,.009,0xe9fdff,1,.71);
                }
                m.star(x,.061,lit[15],.79,time*.095);
            }
        }
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||drawing.get()||
            AuroraArms.cues.isEmpty()&&AuroraArms.states.isEmpty())return;
        var mc=Minecraft.getInstance();if(mc.level==null||mc.player==null)return;
        drawing.set(true);
        try{
            float dt=mc.getTimer().getGameTimeDeltaPartialTick(false);
            var m=new SteelPaint(e);var plates=new SteelPaint(e,true);
            snowflakes(mc,m,dt);
            for(var c:AuroraArms.cues){
                var fx=c.fx();
                if(fx.a().distanceToSqr(m.eye)>84*84&&fx.b().distanceToSqr(m.eye)>84*84)continue;
                var f=new Frame(mc,m,plates,c,dt);
                if(f.t>=0&&f.u<1)f.draw();
            }
            plates.finish(e,true);m.finish(e);
        }finally{drawing.set(false);}
    }
}
