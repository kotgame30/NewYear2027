package frostbases.client;

import com.mojang.math.Axis;
import frostbases.PowerNode;
import frostbases.PowerType;
import frostbases.client.PowerRenderer.Draw;
import frostbases.client.WorkshopTheatre.Stage;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.resources.sounds.SoundInstance;

import static frostbases.EquipmentSeries.*;
import static frostbases.PowerType.*;
import static frostbases.client.WorkshopTheatre.pulse;

/** A stationary chunk casting, yaw fork and tilting head. Only the server
 * advances a cycle. The render poses follow the public dial, including the
 * last paid charge step, interrupted valve travel and the return to rest. */
final class TurretRenderer {
    private static final int LIGHT=LightTexture.FULL_BRIGHT;
    private static final Map<PowerNode,Motion> MOTION=new WeakHashMap<>();
    private static final List<String> CONTACTS=List.of("charge1","charge2","charge3","charge4",
        "charge5","charge6","charge7");

    static boolean handles(PowerType type) { return type==TORCHJET || type==RAILGUN; }

    static void keys(PowerType type,List<String> keys) {
        keys.addAll(List.of("sign_live","sign_dark","sign_low","sign_off","switch","needle",
            "aim","ready","head","yaw","firing","cool"));
        if (type==RAILGUN) {
            keys.addAll(List.of("bus","latch","sled","interlock","arc"));
            keys.addAll(CONTACTS);
        } else keys.addAll(List.of("lid","upper","lower","valve","fuel","igniter","pilot","plunger"));
    }

    static void impact(SoundInstance sound) { TurretCrew.impact(sound); }

    private static final class Motion {
        double last=-1, discharge=-100, clamped=-100, yaw,pitch,lid,lever,opening,heat,point;
        boolean firing,lock,ready,enabled,live;
        int phase,level;
        void sample(PowerNode n,boolean rail,int bits,double t) {
            double elapsed=t-last;
            boolean first=last<0 || elapsed<0 || elapsed>7;
            last=t;
            double glide=first?1:1-Math.exp(-.6*elapsed);
            enabled=(bits&1)!=0;
            live=(bits&3)==3;
            phase=bits>>>7&7;
            level=bits>>>4&7;
            int cool=bits>>>27&7;
            boolean seek=live && phase==1, fixed=live && phase==2;
            boolean flash=live && phase==3 && (bits&1024)!=0;
            boolean locked=fixed && level==7;
            if (first) discharge=clamped=t-100;
            else {
                if (flash && !firing) discharge=t;
                if (fixed && !lock) clamped=t;
                if (rail && locked && !ready && n.series()==DESPICABLE)
                    TurretCrew.charged(n);
            }
            firing=flash;
            lock=fixed;
            ready=locked;
            double turn=first || fixed || phase==3?1:1-Math.exp(-1.6*elapsed);
            yaw+=((bits==0?0:(bits>>>11&255)-128)-yaw)*turn;
            pitch+=((bits==0?-12:(bits>>>19&127)-64)-pitch)*turn;
            lid+=((bits<0?1:0)-lid)*glide;
            lever+=((enabled?0:1)-lever)*glide;
            double cooling=(bits&1<<26)==0?0:cool/7.;
            heat+=(cooling-heat)*glide;
            double open=flash?1:fixed?.87:seek?.28:rail?0:.64*cooling;
            opening+=(open-opening)*(flash && !rail?1:glide);
            double reading=rail?(seek || fixed?level/7.:0):flash?1:cooling;
            point+=(reading-point)*(rail && level==7?1:glide);
        }
    }

    static void draw(Draw r,double t) {
        PowerNode n=r.n();
        boolean rail=n.type()==RAILGUN;
        Motion m=MOTION.computeIfAbsent(n,k->new Motion());
        int bits=n.dial();
        m.sample(n,rail,bits,t);
        var s=new Stage(n,r.pose(),r.buffer(),r.light(),r.overlay(),t);
        boolean warning=(bits&8)!=0 || m.phase==2 || m.phase==3 || m.heat>.05;
        r.model(!m.enabled?"sign_off":!m.live?"sign_dark":warning?"sign_low":"sign_live",
            m.live?LIGHT:r.light());
        if (m.live && m.phase>=1 && m.phase<=3) r.model(m.phase==1?"aim":"ready",LIGHT);
        lift(r,s,"switch",-1.42*m.lever);
        var p=r.pose();
        p.pushPose();
        if (rail) s.move(-2.52*m.point,0,0);
        else s.pivot(Axis.ZP,12.71,2.39,0,148*m.point-74);
        r.model("needle");
        p.popPose();
        boolean charging=rail && m.live && (m.phase==1 || m.phase==2) && m.level>0;
        if (charging) {
            p.pushPose();
            s.move(0,0,12.12);
            p.scale(1,1,m.level/7f);
            s.move(0,0,-12.12);
            r.model("bus",LIGHT);
            p.popPose();
        } else if (!rail) lift(r,s,"lid",-2.27*m.lid);
        p.pushPose();
        s.pivot(Axis.YP,8,10,8,-m.yaw);
        r.model("yaw");
        double shot=t-m.discharge;
        if (rail && n.series()==DESPICABLE)
            TurretCrew.breaker(n,s,m.live,m.lock,t-m.clamped,shot,m.level,m.pitch);
        if (!rail && n.series()==DESPICABLE)
            TurretCrew.fireWatch(n,s,m.live,m.pitch,m.opening,shot,m.heat);
        s.pivot(Axis.XP,8,10,8,m.pitch);
        r.model("head");
        lift(r,s,"cool",1.51*m.heat);
        if (rail) {
            p.pushPose();
            lift(r,s,"interlock",1.33*m.point-.23*pulse(shot,0,1.1,2.1,6));
            s.pivot(Axis.XP,8,12.41,8.35,51*m.opening);
            r.model("latch");
            p.popPose();
            if (m.firing && shot<1.6) {r.model("firing",LIGHT);r.model("arc",LIGHT);}
            s.move(0,0,.72*pulse(shot,0,.76,1.14,5.25));
            r.model("sled");
            if (charging) r.model(CONTACTS.get(m.level-1),LIGHT);
        } else {
            lift(r,s,"plunger",.98*m.opening+.35*m.heat);
            if (m.firing || m.live && m.level>0 && m.phase==2)r.model("igniter",LIGHT);
            if(m.firing){
                p.pushPose();
                s.pivot(Axis.XP,6.87,11.68,1.4,8*Math.sin(shot*2.7));
                r.model("pilot",LIGHT);
                p.popPose();
            }
            valve(r,s,m);
        }
        p.popPose();
    }

    private static void lift(Draw r,Stage s,String key,double dy) {
        if (Math.abs(dy)<.0001) { r.model(key);return; }
        r.pose().pushPose();
        s.move(0,dy,0);
        r.model(key);
        r.pose().popPose();
    }

    private static void valve(Draw r,Stage s,Motion m) {
        var p=r.pose();
        if (m.level>0) {
            p.pushPose();
            s.move(0,8.25,0);
            p.scale(1,Math.min(m.level,4)/4f,1);
            s.move(0,-8.25,0);
            r.model("fuel");
            p.popPose();
        }
        p.pushPose();
        s.pivot(Axis.ZP,r.n().series()==PHINEAS?4.78:5.21,10.49,2.1,-108*m.opening);
        r.model("valve");
        p.popPose();
        for (int side=-1;side<=1;side+=2) {
            p.pushPose();
            s.pivot(Axis.XP,8,10+side*1.14,1.22,-side*83*m.opening);
            r.model(side>0?"upper":"lower");
            p.popPose();
        }
        if (m.firing) r.model("firing",LIGHT);
    }

    private TurretRenderer() {}
}
