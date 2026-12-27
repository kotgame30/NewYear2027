package fw.witchvisual;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import static fw.witchvisual.WitchFrost.*;
import static fw.witchvisual.WitchSpellGeometry.*;
import static fw.witchvisual.WitchTerrain.Mode.*;

/** Spells use the server's locked transform and clock. No effect spawns game objects.
 * Authored highlights remain on the casting hands; dangerous volumes are generated
 * from the same spatial parameters as the hit test, including for harmless copies. */
final class WitchEffects {
    private final WitchFrost mesh;
    private final WitchTerrain.Projector terrain;
    private final int tint;
    private final WitchBank.Clip clip;
    private final double f;
    private static final Vec3 DASH_CENTER = new Vec3(0,0,DASH_DISTANCE);

    WitchEffects(WitchFrost mesh, WitchTerrain.Projector terrain, WitchBank.Clip clip, double f) {
        this.mesh=mesh; this.terrain=terrain; this.clip=clip; this.f=f;
        tint=clip.phase==1?TEAL:SKY;
    }

    /** Evaluated once on clip load, never once per particle and frame. */
    static boolean keepAuthored(String n) {
        if (n.contains(".slash_")) return n.contains("slash_charge");
        if (n.contains(".dash_")) return n.contains("spiral") || n.contains("body_fleck") && sample(n,5);
        if (n.contains(".roots_")) return n.contains("roots_palm") || n.contains("roots_plant") || n.contains("roots_staff_ring_")&&!n.contains("outer");
        if (n.contains(".abyss_")) return n.contains("charge_coil") || n.contains("staff_downstroke") ||
            n.contains("body_charge") || n.contains("converging_crystal") && sample(n,5);
        if (n.contains(".needle_")) return n.contains("needle_main") || n.contains("charge_ring") ||
            n.contains("charge_core") || n.contains("charge_spiral") && sample(n,2) || n.contains("charge_snow") && sample(n,4);
        if (n.contains(".eternal_c")) return n.contains("charge_arc") || n.contains("needle_main") ||
            n.contains("needle_core") || n.contains("charge_fleck") && sample(n,5) ||
            n.contains("launch_fleck") && sample(n,3);
        if (n.contains(".silence_")) return n.contains("casting_rune") || n.contains("palm_seal") ||
            n.contains("staff_vortex") || n.contains("casting_snow") && sample(n,4);
        if (n.contains(".reflect_fx_")) return !n.contains("fleck") || sample(n,5);
        return true;
    }

    private static boolean sample(String name,int step) {
        int n=0;
        for (int i=name.lastIndexOf('_')+1;i<name.length();i++) {
            char c=name.charAt(i);
            if (c<'0'||c>'9') break;
            n=n*10+c-'0';
        }
        return n%step==0;
    }

    static boolean usesLayout(String n) {
        return n.contains(".roots_") || n.contains(".needle_") || n.contains(".eternal_c") || n.contains(".dash_");
    }

    private record Mist(Vec3 center,long sample,WitchTerrain.Projector terrain) {}
    private static final WeakHashMap<WitchMob,Mist> fields = new WeakHashMap<>();

    static void mist(WitchMob mob,WitchBank.Clip c,float partial,PoseStack pose,MultiBufferSource buffers) {
        if (mob.isNoAi()) return; // the operator's preview renders all 116 ticks inside spell()
        Vec3 center=mob.mistCenter();
        if (center==null) { fields.remove(mob); return; }
        float age=mob.mistFrame(partial);
        if (age<SILENCE || age>=SILENCE_END) return;
        long tick=mob.level().getGameTime()/5;
        Mist field=fields.get(mob);
        if(field==null || tick!=field.sample || !field.center.equals(center)) {
            var layout = new WitchAttackLayout(16,center,center,0,0);
            field=new Mist(center,tick,new WitchTerrain.Projector(mob.level(),layout));
            fields.put(mob,field);
        }
        pose.pushPose();
        try {
            pose.translate(center.x-Mth.lerp(partial,mob.xo,mob.getX()),
                center.y-Mth.lerp(partial,mob.yo,mob.getY()), center.z-Mth.lerp(partial,mob.zo,mob.getZ()));
            new WitchEffects(WitchFrost.open(pose,buffers),field.terrain,c,age).fog(Vec3.ZERO);
        } finally { pose.popPose(); }
    }

    static void posedCues(WitchMob mob,WitchBank.Clip c,float frame,float partial,PoseStack pose,MultiBufferSource buffers,float alpha) {
        if(mob.isNoAi()&&alpha>.01f){
            WitchFrost light=WitchFrost.open(pose,buffers);
            int role=mob.actorRole();
            if(role!=2&&role!=3)sampleShadow(light,c,"",alpha);
            if(mob.clip()==14 || mob.clip()>=18){
                if(role==0||role==2)sampleShadow(light,c,"reflect_left.",alpha);
                if(role==0||role==3)sampleShadow(light,c,"reflect_right.",alpha);
            }
        }
        // All three slots share the same brief fracture and crystal wear.
        // Neither the position, summoning order nor an old wound gives the real one away.
        float split=mob.splitFrame(partial);
        if(split>=0&&split<=10&&!mob.isNoAi()) mirrorArrival(WitchFrost.open(pose,buffers),split);
        if(alpha>.6f&&mob.isReflection()&&mob.phase()==2){
            for(int i=0;i<3;i++){
                if(mob.mirrorHealth(i)>=.96f || (mob.destroyedMask() & (1<<i))!=0)continue;
                WitchBank.Instance stone=c.byName.get("P2.crystal"+i+".geo");
                if(stone!=null&&stone.visible)
                    crystal(WitchFrost.open(pose,buffers),transform(stone.tmp,Vec3.ZERO),i,-32,mob.mirrorHealth(i));
            }
        }
        boolean slash=mob.clip()==10 || mob.clip()==18;
        if (slash && frame>0 && frame<SLASH+5) {
            WitchFrost light=WitchFrost.open(pose,buffers);
            int role=mob.actorRole();
            if (role!=2 && role!=3) warning(light,c,"",frame);
            if (mob.clip()==18) {
                if (role==0 || role==2) warning(light,c,"reflect_left.",frame);
                if (role==0 || role==3) warning(light,c,"reflect_right.",frame);
            }
        }
        if (mob.actorRole()<2 && !mob.isReflection()) {
            WitchBank.Instance mask=c.byName.get(c.phase==1?"P1.mask.geo":"P2.mask.geo");
            if (mask!=null && alpha>.005f) crack(WitchFrost.open(pose,buffers),mask.tmp,
                mob.isNoAi()?frame:mob.tickCount+partial,mob.clip(),frame,alpha);
        }
    }

    // Sampled previews are performed on a flat stage. Their bodies can move up to
    // 6.7 blocks from the stationary operator anchor, including the two doubles.
    private static void sampleShadow(WitchFrost light,WitchBank.Clip c,String group,float alpha) {
        var a=c.byName.get("P"+c.phase+"."+group+"left_boot.geo");
        var b=c.byName.get("P"+c.phase+"."+group+"right_boot.geo");
        if(a==null||b==null||!a.visible||!b.visible)return;
        Vec3 center=new Vec3((a.tmp[3]+b.tmp[3])*.5,.008,(a.tmp[11]+b.tmp[11])*.5);
        double weight=.44*alpha*sat(1.16-Math.min(a.tmp[7],b.tmp[7]));
        for(int i=0;i<16;i++){
            Vec3 l=radial(center,i*TAU/16,.53,0),r=radial(center,(i+1)*TAU/16,.53,0);
            light.quad(center,center,l,r,0x030615,0x08111B,weight,0);
        }
    }

    // Both casts and copies use the solved grip and lantern after blending. A spark at
    // the knuckles on tick one travels up the haft, well before the first active arc.
    static void warning(WitchFrost light,WitchBank.Clip c,String actor,float frame) {
        String prefix=(c.phase==1?"P1.":"P2.")+actor;
        var hand=c.byName.get(prefix+"staff_hand.geo");
        var head=c.byName.get(prefix+"staff_lantern.geo");
        if (hand==null || head==null || !hand.visible || !head.visible) return;
        Vec3 grip=transform(hand.tmp,Vec3.ZERO), lantern=transform(head.tmp,Vec3.ZERO);
        double flash=gate(frame,.05,.85,1.9,4.7);
        light.star(light.front(grip,.175),.157+.062*flash,SKY,flash);
        for (int i=0;i<3;i++) {
            double u=(frame-.77*i)/4.3;
            if (u<=0 || u>=1) continue;
            double strength=Math.sin(Math.PI*u);
            Vec3 p=light.front(grip.lerp(lantern,u),.12);
            light.star(p,(.118-.021*i)*strength,ICE,.94*strength);
        }
        double charged=gate(frame,2.1,5,SLASH+.5,SLASH+5);
        light.star(light.front(lantern,.125),.31*charged,c.phase==1?TEAL:SKY,charged);
    }

    static void draw(WitchMob mob,WitchBank.Clip c,float frame,WitchAttackLayout layout,
                     PoseStack pose, MultiBufferSource buffers) {
        int id=mob.clip(), role=mob.actorRole();
        if (id<6) return;
        // The operator's seven three-actor demonstration clips reuse the same local cast geometry.
        boolean trio=id>=18;
        if (trio) id=id<=21?id-8:id-7;
        for (int side=-1;side<=1;side++) {
            if (side!=0 && !trio || trio && role!=0 && side!=(role==2?-1:role==3?1:0)) continue;
            pose.pushPose();
            try {
                pose.translate(3.6*side,0,0);
                WitchEffects fx=new WitchEffects(WitchFrost.open(pose,buffers),layout==null?null:layout.terrain,c,frame);
                Vec3 target=layout==null ? (id==12?new Vec3(.12,0,3.15):new Vec3(0,0,4.6)) : new Vec3(layout.aim.x,0,layout.aim.z);
                fx.spell(id,target,mob.destroyedMask(),layout==null,mob.isNoAi()||mob.isReflection());
            } finally { pose.popPose(); }
        }
    }

    // Measured front ridgeline of the 168-vertex light in P1.mask / P2.mask.
    // Apply the resolved rigid transform, including stride removal and clip blending.
    private static final Vec3[] CRACK={
        new Vec3(0,.228,.067),new Vec3(0,.133,.075),new Vec3(-.016,.093,.083),
        new Vec3(.005,.036,.086),new Vec3(.005,-.047,.099),new Vec3(-.009,-.102,.097),
        new Vec3(0,-.195,.079),new Vec3(0,-.233,.064)
    };

    private static Vec3 transform(float[] m,Vec3 v) {
        return new Vec3(m[0]*v.x+m[1]*v.y+m[2]*v.z+m[3],
                        m[4]*v.x+m[5]*v.y+m[6]*v.z+m[7],
                        m[8]*v.x+m[9]*v.y+m[10]*v.z+m[11]);
    }

    static void crack(WitchFrost mesh,float[] matrix,double tick,int clip,double frame) {
        crack(mesh,matrix,tick,clip,frame,1);
    }
    static void crack(WitchFrost mesh,float[] matrix,double tick,int clip,double frame,float alpha) {
        if (Math.abs(matrix[0])+Math.abs(matrix[1])+Math.abs(matrix[2])<.12) return;
        double strength=alpha*(clip==9?ease((28-frame)/22):1);
        if (strength<.01) return;
        double cursor=(tick%40)*.34-1;
        double flare=clip==8?gate(frame,14,20,24,31):0;
        Vec3 last=transform(matrix,CRACK[0]);
        for(int i=1;i<CRACK.length;i++) {
            Vec3 v=transform(matrix,CRACK[i]);
            double glow=Math.max(flare,ease(1-Math.abs(cursor-i)/2.2));
            double width=.031+.011*glow;
            mesh.ray(last,v,width*2.15,width*2.15,TEAL,TEAL,.23*strength,.23*strength);
            mesh.ray(last,v,width,width,SKY,glow>.46?WHITE:SKY,.93*strength,.93*strength);
            if(glow>.65 && i>1 && i<6)
                mesh.star(v,.056,WHITE,(glow-.65)*1.6*strength);
            last=v;
        }
    }

    void spell(int id,Vec3 target,int mask,boolean preview,boolean inlineCrystals) {
        switch (id) {
            case 6 -> flare("staff_lantern",gate(f,6,19,21,34),.28);
            case 7 -> splinter();
            case 8 -> fury();
            case 9 -> death();
            case 10 -> slash(Vec3.ZERO,SLASH);
            case 11 -> fan(preview);
            case 12 -> roots(target);
            case 13 -> { dash(); slash(DASH_CENTER,DASH); }
            case 14 -> mirrors();
            case 15 -> abyss();
            case 16 -> { silence(target); if(preview) fog(target); }
            case 17 -> crystals(mask,inlineCrystals,preview);
        }
    }

    /** Sample the real, edited rig. This also accounts for motion in the phase-change clip. */
    private Vec3 anchor(String name,double tick) {
        var x=clip.byName.get("P"+clip.phase+"."+name+".geo");
        if (x==null) return null;
        tick=Math.min(clip.ticks,Math.max(0,tick));
        int a=(int)tick, b=Math.min(clip.ticks,a+1);
        double t=tick-a;
        float[] m=x.mat;
        double scale=0;
        for (int i=0;i<3;i++) scale+=Math.abs(m[12*a+i]);
        if (scale<.001) return null;
        return new Vec3(Mth.lerp(t,m[12*a+3],m[12*b+3]),Mth.lerp(t,m[12*a+7],m[12*b+7]),
            Mth.lerp(t,m[12*a+11],m[12*b+11]));
    }

    private void flare(String name,double fade,double size) {
        if (fade<.01) return;
        Vec3 at=anchor(name,f);
        if (at!=null) mesh.star(at,size*fade,tint,fade);
    }

    private Vec3 ground(WitchTerrain.Mode mode,Vec3 p) {
        return terrain==null?p:new Vec3(p.x,terrain.localY(mode,p.x,p.z)+p.y,p.z);
    }

    private void rim(Vec3 center,WitchTerrain.Mode mode,double r,double start,double arc,int n,
                     double width,int color,double alpha,int skip) {
        if (alpha<.01||r<.03) return;
        for (int i=0;i<n;i++) {
            if (skip>0 && (i+1)%skip==0) continue;
            Vec3 a=ground(mode,radial(center,start+arc*i/n,r,.031));
            Vec3 b=ground(mode,radial(center,start+arc*(i+(skip>0?.94:1))/n,r,.031));
            if (Math.abs(a.y-b.y)>.52) continue;
            mesh.floor(a,b,width*1.7,width*1.7,DEEP,alpha*.65);
            mesh.floor(a.add(0,.006,0),b.add(0,.006,0),width,width*.85,color,alpha);
        }
    }

    private void slash(Vec3 c,int hit) {
        double clock=f-hit;
        if (clock < (hit==SLASH?-10:-16) || clock>10) return;
        WitchTerrain.Mode mode=hit==DASH?DASH_END:ORIGIN;
        boolean dash=hit==DASH;
        double lo=Math.toRadians(sweepLo(0,dash)),hi=Math.toRadians(sweepHi(SWEEP_TICKS-1,dash));
        double lead=gate(clock,hit==SLASH?-10:-16,-5,1,6);
        rim(c,mode,REACH,lo,hi-lo,36,.045,tint,.85*lead,6);
        for (int i=0;i<7;i++) {
            double angle=lo+(hi-lo)*i/6;
            Vec3 p=ground(mode,radial(c,angle,REACH,.051));
            if (Double.isFinite(p.y)) mesh.thorn(p,p.add(0,.07+.11*lead,0),.039,lead);
        }
        if (hit==DASH) flare("staff_lantern",gate(clock,-9,-3,1,5),.36);
        if (clock<-1 || clock>=SWEEP_TICKS+4) return;
        // One thin curved ribbon follows the staff, a second short edge traces the outer
        // limit. Its leading tip advances to that tick's high angle precisely on impact.
        double front=angleAt(clock,dash), back=angleAt(clock-2.6,dash);
        double active=gate(clock,-1,0,SWEEP_TICKS-1,SWEEP_TICKS+2);
        if (front-back<=.001) return;
        Vec3 previous=null, outer=null, ridge=null, lower=null, upper=null;
        double lastAmp=0;
        for (int i=0;i<=24;i++) {
            double t=i/24., a=back+(front-back)*t;
            // A real posed lantern trail with a separate taper at the server's
            // angular boundary. The dash windup lags behind the regular swing.
            Vec3 v=anchor("staff_lantern",Math.max(hit-1,f-2.6*(1-t)));
            if(v==null) continue;
            Vec3 edge=radial(c,a,REACH-.03,v.y-.08);
            double amp=Math.sin(Math.PI*t*.83)*active;
            Vec3 top=radial(v,a,.12*amp,.1*amp);
            Vec3 bottom=radial(v,a,-.061*amp,-.046*amp);
            Vec3 glint=radial(v,a,.034*amp,.032*amp);
            boolean visible=terrain==null || terrain.exposed(mode,edge.x,edge.z);
            if (previous!=null && visible) {
                mesh.quad(previous,upper,top,v,tint,SKY,.51*lastAmp,.51*amp);
                mesh.quad(previous,lower,bottom,v,BLUE,TEAL,.64*lastAmp,.64*amp);
                mesh.quad(previous,ridge,glint,v,SKY,WHITE,lastAmp,amp);
                mesh.quad(outer,outer.add(0,.039*lastAmp,0),edge.add(0,.039*amp,0),edge,
                          TEAL,ICE,lastAmp*.81,amp*.81);
                if(i==24){
                    mesh.ray(v,edge,.077,.014,WHITE,SKY,.86*active,.43*active);
                    mesh.star(v,.122,WHITE,active);
                }
                if (i==6||i==14||i==21) {
                    Vec3 chip=radial(top,a,.08,.08*(i%3));
                    mesh.thorn(chip,radial(chip,a+.57,.16,.037),.026*amp,amp);
                }
            }
            previous=visible?v:null;outer=edge;ridge=glint;upper=top;lower=bottom;lastAmp=amp;
        }
    }

    private static double angleAt(double tick,boolean dash) {
        int n=(int)Math.floor(tick)+1;
        if (n<0) return Math.toRadians(sweepLo(0,dash));
        if (n>=SWEEP_TICKS) return Math.toRadians(sweepHi(SWEEP_TICKS-1,dash));
        return Math.toRadians(Mth.lerp(tick-n+1,n==0?sweepLo(0,dash):sweepHi(n-1,dash),sweepHi(n,dash)));
    }

    private void dash() {
        double approach=gate(f,4,11,DASH_WARP,DASH_WARP+7);
        if (approach<.01) return;
        // A low tracer runs past the departure seal. The gap between silhouettes is filled
        // by a single moving shard at the exact end of the teleport, rather than a solid beam.
        for(int i=1;i<=16;i++) {
            double u=i/16.,w=(f-6)*.108-u;
            Vec3 p=ground(ORIGIN,new Vec3(.17*Math.sin(u*TAU*1.6),.055,DASH_DISTANCE*u));
            if (!Double.isFinite(p.y)) continue;
            mesh.floor(p,p.add(0,0,-.26),.072,.013,tint,approach*(.5+.47*Math.cos(w*5.7)));
            double burst=gate(w,-.2,0,.03,.35);
            if(burst>.01) mesh.thorn(p,p.add((i%2==0?.08:-.08),.21*burst,.22),.039,burst);
        }
        double t=ease((f-11)/(DASH_WARP-11));
        for (int i=0;i<3;i++) {
            Vec3 prev=null;
            for (int j=0;j<=10;j++) {
                double u=t-.032*j;
                if (u<=0 || u>=1) break;
                double a=TAU*(u+i/3.);
                Vec3 p=new Vec3(.34*Math.sin(a),1.3+.64*Math.cos(a),DASH_DISTANCE*u);
                if (prev!=null) mesh.ray(prev,p,.066,.038,ICE,tint,(1-.1*(j-1))*approach,(1-.1*j)*approach);
                prev=p;
            }
        }
        rim(DASH_CENTER,DASH_END,.95*ease((f-10)/8),0,TAU,24,.048,ICE,approach,4);
    }

    private void fan(boolean preview) {
        double wind=gate(f,5,13,FAN,FAN+2);
        flare("free_hand",wind,.33);
        for(int i=0;i<5;i++) {
            Vec3 p=anchor("needle_main_"+i,f);
            if (p==null) continue;
            if(f<=FAN) mesh.star(p.add(0,.13,0),.19,tint,wind);
            if(preview && f>FAN) previewWake("needle_main_"+i,p);
        }
    }

    private void previewWake(String name,Vec3 p) {
        Vec3 last=anchor(name,f-1.25);
        if (last!=null) mesh.ray(p,last,.089,.002,ICE,BLUE,.8,.04);
    }

    private void roots(Vec3 center) {
        if (f<8 || f>ROOTS+22) return;
        flare("staff_lantern",gate(f,8,14,16,24),.32);
        if (terrain!=null&&!terrain.linked()) return;
        double charge=gate(f,11,17,ROOTS,ROOTS+5);
        // Follow the entire cast to the locked target at any usable distance. Grow
        // narrow forked veins instead of stretching a fixed-length track.
        Vec3 start=new Vec3(-.72,0,.78);
        int pieces=Math.max(5,(int)Math.ceil(start.distanceTo(center)/.3));
        Vec3 prev=null;
        for (int i=0;i<=pieces;i++) {
            double u=(double)i/pieces;
            double arrive=15+14*u, a=gate(f,arrive-2,arrive+1,ROOTS,ROOTS+9);
            if(a<=.01) break;
            Vec3 v=ground(ORIGIN,start.lerp(center,u).add(.12*Math.sin(i*2.7),.045,0));
            if (prev!=null&&Math.abs(v.y-prev.y)<.55) {
                mesh.floor(prev,v,.087,.033,BLUE,a);
                mesh.floor(prev.add(0,.01,0),v.add(0,.01,0),.035,.014,ICE,a);
                if (i%3==0) mesh.floor(v,v.add(i%2==0?.21:-.21,0,.15),.065,0,SKY,a*.82);
            }
            prev=v;
        }
        rim(center,TARGET,ROOTS_RADIUS,0,TAU,36,.052,SKY,charge,0);
        // Six inward-moving notches count down while the damage boundary stays fixed.
        double pressure=ease((f-18)/(ROOTS-18));
        for (int i=0;i<6;i++) {
            double angle=TAU*i/6;
            Vec3 a=ground(TARGET,radial(center,angle,ROOTS_RADIUS-.08,.058));
            Vec3 b=ground(TARGET,radial(center,angle,1.39-1.24*pressure,.06));
            if(Math.abs(a.y-b.y)<.5) mesh.floor(a,b,.12,.02,ICE,.88*charge);
            if(Double.isFinite(a.y)) mesh.thorn(a,a.add(0,.09+.23*pressure,0),.053,charge);
        }
        // Growth starts during the last interpolated interval. At server tick 40
        // the dangerous tips are already out, below an upright player's line of sight.
        double burst=gate(f,ROOTS-1,ROOTS,ROOTS+1,ROOTS+7);
        rim(center,TARGET,.35+1.29*ease((f-ROOTS+1)/4),0,TAU,30,.089,WHITE,burst,0);
        for (int i=0;i<10;i++) {
            double a=TAU*i/10+.11;
            double grow=gate(f,ROOTS-1,ROOTS,ROOTS+5+i%4,ROOTS+15+i%4);
            if(grow<.01) break;
            Vec3 root=ground(TARGET,radial(center,a,1.38-.12*(i%3),.015));
            if(!Double.isFinite(root.y)) continue;
            double h=(.79+.31*Math.cos(i*4.2))*grow;
            Vec3 bend=radial(root,a+.65,-.29*grow,.51*h);
            Vec3 tip=radial(bend,a-.55,-.34*grow,.49*h);
            mesh.thorn(root,bend,.102*grow,.95*grow);
            mesh.thorn(root.lerp(bend,.68),tip,.073*grow,.93*grow);
            if(i%2==0) mesh.thorn(bend,radial(bend,a+.93,.2,.39*h),.039*grow,grow);
            if(burst>.01) mesh.star(tip,.13,SKY,burst);
        }
    }

    private void abyss() {
        double lead=gate(f,3,11,ABYSS,ABYSS_END+2);
        rim(Vec3.ZERO,ORIGIN,ABYSS_RADIUS,0,TAU,84,.062,SKY,lead*.8,3);
        double tension=gate(f,2,12,16,19);
        if(tension>.01) {
            double r0=2.85-2.27*ease((f-3)/15);
            // Pull in the six arms of a frost flower before reversing the flow.
            for(int i=0;i<6;i++) {
                double a=TAU*i/6+f*.023;
                Vec3 p=ground(ORIGIN,radial(Vec3.ZERO,a,r0,.064));
                Vec3 q=ground(ORIGIN,radial(Vec3.ZERO,a,r0+.8,.064));
                if (Math.abs(p.y-q.y)>.45 || !Double.isFinite(p.y+q.y)) continue;
                mesh.floor(p,q,.112,.006,SKY,tension);
                Vec3 fork=p.lerp(q,.31);
                for(int sign:new int[]{1,-1})
                    mesh.floor(fork,radial(fork,a+.84*sign,.28,0),.056,.002,ICE,tension*.81);
            }
        }
        flare("staff_lantern",gate(f,6,14,16,21),.34);
        if (f<ABYSS-1 || f>=ABYSS_END+9) return;
        int now=(int)f;
        double r=Mth.lerp(f-now,abyssRadius(now),abyssRadius(now+1));
        double strength=gate(f,ABYSS-1,ABYSS,ABYSS_END,ABYSS_END+3);
        int n=Math.max(24,12*(int)Math.ceil(r));
        rim(Vec3.ZERO,ORIGIN,r,0,TAU,n,.086,ICE,strength,0);
        // Front height follows the jump threshold, the wake remains below ankle height.
        for(int i=0;i<48;i++) {
            double a=TAU*i/48, wave=.5+.5*Math.sin(i*3.23+f*.42);
            Vec3 heel=ground(ORIGIN,radial(Vec3.ZERO,a,r,.02));
            if(!Double.isFinite(heel.y)) continue;
            if(i%2==0) {
                Vec3 end=radial(heel,a,-Math.min(.38,r*.45),(.32+wave*.24)*strength);
                mesh.thorn(heel,end,.066*strength,strength*.87);
            }
            if (i%3==0) {
                Vec3 back=ground(ORIGIN,radial(Vec3.ZERO,a-.055,Math.max(0,r-1.04),.038));
                if(Math.abs(heel.y-back.y)<.45) {
                    double residue=.62*gate(f,ABYSS,ABYSS+3,ABYSS_END,ABYSS_END+9);
                    Vec3 knee=heel.lerp(back,.47).add(Math.cos(a)*.11,.014,-Math.sin(a)*.11);
                    mesh.floor(heel,knee,.092,.057,TEAL,residue);
                    mesh.floor(knee,back,.057,.003,SKY,residue);
                }
            }
            if (strength>.01) {
                Vec3 next=ground(ORIGIN,radial(Vec3.ZERO,a+TAU/48,r,.02));
                if(Math.abs(heel.y-next.y)>.48) continue;
                Vec3 top=radial(heel,a,-.17,.23+wave*.14);
                Vec3 cap=radial(next,a+TAU/48,-.17,.23+wave*.14);
                mesh.quad(heel,next,cap,top,TEAL,SKY,.48*strength,0);
            }
        }
    }

    private void silence(Vec3 target) {
        double charge=gate(f,3,11,SILENCE-1,SILENCE+1);
        flare("free_hand",gate(f,3,14,16,23),.28);
        rim(target,TARGET,FOG_RADIUS,0,TAU,48,.045,HOAR,.85*charge,4);
        for (int i=0;i<8;i++) {
            Vec3 p=ground(TARGET,radial(target,i*TAU/8,FOG_RADIUS,.055));
            if (Double.isFinite(p.y)) mesh.star(p.add(0,.21,0),.19,HOAR,charge);
        }
    }

    /** The detached mist is in world space even while the caster turns and moves. */
    private void fog(Vec3 center) {
        double fade=gate(f,SILENCE-1,SILENCE,SILENCE_END-7,SILENCE_END);
        if(fade<.01) return;
        double rolled=ease((f-SILENCE+1)/7);
        rim(center,TARGET,FOG_RADIUS,0,TAU,64,.067,HOAR,.91*fade,0);
        // Uneven low ribbons of fog, never a camera overlay. Fixed perimeter and
        // upright violet prisms distinguish this lingering field from the jump wave.
        for (int arm=0;arm<9;arm++) {
            Vec3 prev=null,crest=null,inside=null;
            for (int i=0;i<=17;i++) {
                double t=i/17., a=TAU*arm/9+t*2.1-.018*f+.2*Math.sin(i*.47+arm);
                double r=(.35+3.23*t)*rolled;
                Vec3 base=ground(TARGET,radial(center,a,r,.061));
                double h=.41+.18*Math.sin(.11*f+t*10+arm);
                Vec3 top=radial(base,a,.35,h);
                Vec3 low=radial(base,a,-.62,.085);
                if(prev!=null&&Math.abs(base.y-prev.y)<.46) {
                    mesh.quad(prev,base,top,crest,0x97C8FF,SKY,.35*fade,0);
                    mesh.quad(prev,base,low,inside,HOAR,TEAL,.22*fade,0);
                }
                prev=base;crest=top;inside=low;
            }
        }
        for(int i=0;i<10;i++) {
            double a=TAU*i/10+.037*f,r=(2.6+.58*Math.sin(i*1.9+f*.08))*rolled;
            Vec3 prev=null;
            for(int j=0;j<=8;j++) {
                double t=j/8., h=Math.sin(Math.PI*t)*(.24+.09*Math.sin(f*.19+i));
                Vec3 p=ground(TARGET,radial(center,a-.52*t,r+.23*Math.cos(Math.PI*t),.098+h));
                if(prev!=null&&Math.abs(p.y-prev.y)<.47)
                    mesh.quad(prev,p,p.add(0,-h,0),prev.add(0,-h,0),ICE,SKY,
                        .29*fade*Math.sin(Math.PI*t),0);
                prev=p;
            }
        }
        for(int i=0;i<24;i++) {
            double wave=(.5+.5*Math.sin(f*.135+i*3.7));
            double a=i*TAU/24;
            Vec3 p=ground(TARGET,radial(center,a,(i%3==0?FOG_RADIUS:1.55+1.9*wave),.05));
            if(!Double.isFinite(p.y)) continue;
            double h=i%3==0?.35+.17*wave:.13+.47*wave;
            if (i%3==0) mesh.thorn(p,p.add(0,h,0),.054,.76*fade);
            mesh.star(p.add(0,h+.04,0),.05+.085*wave,HOAR,fade);
        }
    }

    static void mirrorArrival(WitchFrost light,float age) {
        double t=ease(age/10),strength=(1-t)*(1-t);
        Vec3 center=new Vec3(0,1.58,0);
        for(int i=0;i<8;i++){
            // Eight facets peel away from the seam with alternating pitches.
            double a=TAU*i/8,r=.49+.94*t;
            Vec3 b=radial(center,a+.28*t,r,(i%3-1)*.52+(.4+.05*i)*t);
            Vec3 h=b.add(.08*Math.sin(a),(.44+.14*(i%3))*(1-t),.08*Math.cos(a));
            Vec3 l=radial(b,a-.5*Math.PI,.175*(1-t),-.05),q=b.subtract(h.subtract(b).scale(.7));
            light.quad(l,h,b,q,ICE,TEAL,.44*strength,.12*strength);
            light.ray(l,h,.021,0,SKY,ICE,.95*strength,.63*strength);
            if(i%2==0)light.star(h,.105,WHITE,strength);
        }
    }

    private void mirrors() {
        double charge=gate(f,4,14,18,REFLECTION+2);
        flare("free_hand",charge,.28);
        Vec3 mask=anchor("mask",f);
        if(mask==null||charge<=.01) return;
        for(int s=-1;s<=1;s+=2) {
            double x=s*(.75+.62*ease((f-8)/11));
            Vec3 p=new Vec3(x,mask.y-.65,.04);
            mesh.iris(p,.38*charge,s*.065*f,6,tint,charge);
            mesh.star(p,.2+.17*ease((f-13)/6),SKY,charge);
        }
    }

    private void crystals(int mask,boolean inline,boolean preview) {
        for(int i=0;i<3;i++) {
            if((mask&(1<<i))!=0) continue;
            if(inline) {
                Vec3 p=anchor("crystal"+i,f);
                if (p!=null) crystal(mesh,p,i,f,1);
            }
            if(preview) {
                String name="eternal_c"+i+"_needle_main";
                Vec3 p=anchor(name,f);
                if(p!=null) previewWake(name,p);
            }
        }
    }

    static void crystal(WitchFrost mesh,Vec3 p,int i,double f,double health) {
        double t=f-launch(true,i),charge=gate(t,-11,-3,0,4);
        double wave=.5+.5*Math.cos(t*.32+2.1*i);
        if (f>=0) mesh.star(p.add(0,.161,0),.076+.056*wave+.105*charge,ICE,.55+.39*wave);
        if(charge>.01) {
            double r=.34-.16*ease((t+9)/9);
            mesh.iris(p,r,t*.106,8,TEAL,.98*charge);
            for (int j=0;j<4;j++) {
                Vec3 q=vertical(p,t*.106+j*TAU/4,r);
                mesh.thorn(q.lerp(p,-.4),q,.027,charge);
            }
            if (t>=0) mesh.star(p.add(0,0,.09),.42,SKY,charge);
        }
        if (health<.96) {
            double crack=1-sat(health);
            Vec3 v=p.add(0,.08,.105);
            mesh.ray(v,v.add(.065,-.05,0),.015,.026,WHITE,ICE,crack,.9);
            mesh.ray(v.add(.065,-.05,0),v.add(-.023,-.15,0),.026,.007,ICE,SKY,.9,crack);
        }
    }

    static void wake(WitchFrost mesh,Vec3 p,Vec3 q) {
        double d=Math.max(.001,q.length()), t=sat(p.length()/d);
        double width=.094*(1-t), alpha=.85*(1-t);
        mesh.ray(Vec3.ZERO,p,.094,width,SKY,TEAL,.85,alpha);
        mesh.ray(p,q,width,.001,TEAL,BLUE,alpha,0);
        mesh.ray(Vec3.ZERO,q,.035,.001,WHITE,TEAL,.95,0);
        mesh.star(Vec3.ZERO,.14,ICE,.84);
    }

    private void fury() {
        Vec3 mask=anchor("mask",f);
        if(mask==null) return;
        double wind=gate(f,8,18,20,24),shock=gate(f,19,21,24,32);
        flare("staff_lantern",wind,.41);
        Vec3 center=mask.add(0,.13,-.24);
        if(wind>.01) {
            for(int i=0;i<9;i++) {
                double a=i*TAU/9+.08*f;
                Vec3 v=radial(center,a,.83-.51*wind,.39*Math.cos(a*2));
                mesh.star(v,.12,SKY,wind);
            }
        }
        if (shock<.01) return;
        double t=ease((f-19)/12);
        // Split corona erupts over the cowl, leaving the face unobscured.
        for (int i=0;i<16;i++) {
            double a=i*TAU/16;
            Vec3 p=radial(center,a,.34+1.12*t,.17+.51*t+.28*Math.sin(a*3));
            Vec3 q=radial(p,a,.31*shock,(.19+.23*Math.cos(i*4.1))*shock);
            mesh.thorn(p,q,.041*shock,shock*.9);
            if(i%3==0) mesh.star(q,.17,SKY,shock);
        }
        mesh.iris(center.add(0,.13,-.22),.39+1.02*t,.13*f,16,SKY,.9*shock);
    }

    private void splinter() {
        double fade=gate(f,0,3,5,11);
        if(fade<.01) return;
        Vec3 p=anchor("mask",f);
        if(p==null) return;
        for(int i=0;i<6;i++) {
            Vec3 v=radial(p,i*TAU/6,.27+.042*f,.19-.004*f*f+.11*Math.cos(i));
            mesh.thorn(v,v.add(.035,-.086,.027),.023,fade);
        }
    }

    private void death() {
        if(f<3||f>61) return;
        for(int i=0;i<15;i++) {
            double birth=4+i*1.5,age=f-birth,fade=gate(age,0,3,19,32);
            if(fade<.01) continue;
            Vec3 mask=anchor("mask",birth);
            if(mask==null) continue;
            double t=sat(age/(15+i%6)),a=TAU*i/15;
            double h=.062+Math.max(0,mask.y-.18)*(1-t*t);
            Vec3 p=radial(new Vec3(mask.x,h,mask.z),a,.09+.89*t,0);
            mesh.star(p,.089+.047*Math.sin(i*2.3+f*.17),ICE,fade);
            if(t<1) mesh.thorn(p.add(0,.15*t,0),p,.03,fade);
        }
    }
}
