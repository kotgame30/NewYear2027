package frostbases.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import frostbases.*;
import frostbases.EquipmentSeries.Cue;
import frostbases.client.CrewRenderer.Pose;
import frostbases.client.CrewRenderer.Role;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.client.event.ModelEvent;

import static frostbases.EquipmentSeries.*;
import static frostbases.PowerType.*;

/** Decorative movement is sampled on the render thread only. No ticks, actors,
 * private state, new world data or render-to-server feedback. Each clip starts
 * on a public edge of a visible mechanism, never from arbitrary wall time.
 */
final class WorkshopTheatre {
    private static final Map<String,ModelResourceLocation> PARTS=new HashMap<>();
    private static final Map<BlockEntity,Scene> SHOWS=new WeakHashMap<>();
    private static final int LIGHT=LightTexture.FULL_BRIGHT;
    private static final String MODELS="""
        alarm_stage beacon_arch beacon_flash megaphone idea throttle
        banana clipboard bristles parting tuft shoe hand guard gauntlet glove head
        cook firehat flask hardhat headset nightcap patrol_cap pencil respirator safety snorkel spanner winter
        coat_chef coat_classic coat_electric coat_festive coat_operator coat_plumber coat_rescue
        coat_scientist coat_security coat_sleep coat_smith
        coat_arc coat_feed coat_flight coat_maker coat_valet iris_one iris_two socket_one socket_two
        ceramic ceramic_live kerchief shade muffs flight_cap brow stylus_hand touch visor
        receipt punch note reader reader_pin thermos
        solo_clear solo_squint solo_wink duo_clear duo_squint duo_wink
        mouth_gasp mouth_grin mouth_lip mouth_pout
        visitor paddle bill duck_eye duck_squint fedora palm
        tray grip office answer drawer aerial armature marquee
        scan_post scan_arm scan_bar scan_pass
        eyepiece puff clutch blast_slat blast_closed vanity running_light whisker again aerial_dish jig_deck
        lunar_cradle lunar_surface lunar_signal gnome_stand gnome_nod gnome_arm gnome_key reel_g reel_f
        nii_chart nii_alert nii_broken nii_relay nii_trace nii_washer nii_turbo_dial nii_load
        nii_grip nii_contact nii_reader nii_seal_reader
        nii_hatch_bolt nii_lock_bolt nii_shutter_bolt nii_shutter_bolt_b
        nii_sheet nii_shreds nii_wiper nii_mist nii_scope nii_vane
        bird_frame bird_gate bird_lock jig_lid sample_hood sample_drop laundry burst crank_mark float_0 float_1 float_2
        """;

    static void register(ModelEvent.RegisterAdditional event) {
        PARTS.clear();
        InatorButton.onScan(n->SHOWS.computeIfAbsent(n,Scene::new).scan=n.getLevel().getGameTime());
        InatorButton.onStop(n->SHOWS.computeIfAbsent(n,Scene::new).reply=n.getLevel().getGameTime());
        for (String id:MODELS.strip().split("\\s+")) {
            var key=ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(
                FrostBases.ID,"block/theatre/"+id));
            PARTS.put(id,key);
            event.register(key);
        }
    }

    private static boolean near(BlockEntity node,double distance) {
        var eye=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        return node.getBlockPos().closerToCenterThan(eye,distance);
    }

    static double ease(double x) {
        x=Math.clamp(x,0,1);
        return x*x*(3-2*x);
    }
    static double pulse(double t,double a,double b,double c,double d) {
        return ease((t-a)/(b-a))-ease((t-c)/(d-c));
    }

    record Stage(BlockEntity node,PoseStack pose,MultiBufferSource buf,int light,int overlay,double now) {
        void piece(String name) { piece(name,light); }
        void piece(String name,int packed) {
            FacingMesh.draw(node,PARTS.get(name),pose.last(),buf,packed,overlay);
        }
        void move(double x,double y,double z) { pose.translate(x/16,y/16,z/16); }
        void pivot(Axis axis,double x,double y,double z,double angle) {
            if (Math.abs(angle)<.0001)return;
            move(x,y,z);
            pose.mulPose(axis.rotationDegrees((float)angle));
            move(-x,-y,-z);
        }
        void cue(Cue cue) { TheatreCues.play(cue,node.getBlockPos()); }
        boolean close() { return near(node,9); }
        void bulb(double t,double x,double y,double z) {
            double raise=pulse(t,1,7,23,29);
            if (raise<=0)return;
            pose.pushPose();
            move(x-8,y-.21,z-8);
            pose.scale(1,(float)raise,1);
            pivot(Axis.ZP,8,0,8,(8-t)*2*Math.sin(.82*t)*Math.exp(-t*.21));
            piece("idea",t<6?light:LIGHT);
            pose.popPose();
        }
    }

    private static final class Scene {
        int seed;
        double last=-1000,start=-1000,stop=-1000,idea=-1000,elapsed,run,doors;
        boolean moving,first,risen,fallen,shown;
        double lunch=-1000,scan=-1000,puff=-1000,empty=-1000,reload=-1000,reply=-1000;
        double taste=-1000,peg=-1000,spill=-1000,gauge=-1000,withdrawn=-1000;
        boolean longTake,projected,salute,winter;
        int previous;
        Scene(BlockEntity node) {
            // Stable between visits and common to all observers. Adjacent machines
            // vary even on a straight horizontal row without extra NBT.
            int v=node.getBlockPos().hashCode()*0x45d9f3b;
            v=(v^(v>>>16))*0x45d9f3b;
            seed=(v^(v>>>16)) & 0x7fffffff;
        }
        void sample(double now,boolean active) {
            elapsed=now-last;
            first=elapsed<0 || elapsed>7;
            risen=!first && !moving && active;
            fallen=!first && moving && !active;
            if (first)start=stop=idea=now-1000;
            if (risen)start=now;
            if (fallen)stop=now;
            moving=active;
            run+=((moving?1:0)-run)*(first?1:1-Math.exp(-elapsed*.37));
            last=now;
        }
        boolean crosses(double origin,double mark) {
            return !first && last-origin>=mark && last-elapsed-origin<mark;
        }
    }

    // The animation is local; no mixture, charges or ignition are consumed.
    static void sample(PowerNode n){SHOWS.computeIfAbsent(n,Scene::new).taste=n.getLevel().getGameTime();}
    static void spill(PowerNode n){SHOWS.computeIfAbsent(n,Scene::new).spill=n.getLevel().getGameTime();}
    static void peg(Node n){SHOWS.computeIfAbsent(n,Scene::new).peg=n.getLevel().getGameTime();}

    static void present(BlockEntity n,String key) {
        var q=new Scene(n);
        // A projection must not reroll the costume when the player walks
        // to the next aisle. The actual field always uses its position seed.
        q.seed=switch(key){
            case "nap"->1;case "idea","gauge"->4;case "turbo"->5;
            case "helper"->8;case "winter"->16;case "laundry"->14;
            case "warning"->2;case "drill"->0;default->(key.hashCode() & 0x7fffffff);
        };
        q.projected=true;
        q.longTake=key.equals("curtain");
        q.shown=key.equals("gallery");
        long t=n.getLevel().getGameTime();
        switch(key){
            case "snow" -> PolarMotion.demonstrateSnow((PowerNode)n);
            case "stamp" -> q.scan=t;
            case "taste" -> q.taste=t;
            case "laundry" -> q.peg=t;
            case "revenge" -> q.reply=t;
            case "drawer","peek","escape","spring","coverup","truce","note","clockwork" ->
                InatorRenderer.begin(n,key.equals("peek"));
            case "helper" -> {q.shown=true;q.lunch=t;}
            case "mishap","misfire" -> q.spill=t+11;
            case "salute" -> q.salute=true;
            case "winter" -> q.winter=true;
            default -> {}
        }
        SHOWS.put(n,q);
    }

    static void power(PowerRenderer.Draw r,double now) {
        var n=r.n();
        if (n.series()==STANDARD || !near(n,22))return;
        if (n.type()==VIEWER) {
            var s=new Stage(n,r.pose(),r.buffer(),r.light(),r.overlay(),now);
            var q=SHOWS.computeIfAbsent(n,Scene::new);
            // The take-up spool runs slightly faster. No image, owner, feed
            // identifier or private print event is used to animate it.
            q.sample(now,(n.dial()&7)==7);
            q.doors=(q.doors+Math.min(1.5,q.elapsed)*q.run*7.4)%3600;
            for(int i=0;i<2;i++){
                s.pose.pushPose();
                s.move(5.64+i*4.72,10.12,15.56);
                s.pose.mulPose(Axis.ZP.rotationDegrees((float)(i==0?q.doors:32-q.doors*1.1)));
                s.piece(n.series()==DESPICABLE?"reel_g":"reel_f");
                s.pose.popPose();
            }
            return;
        }
        if (n.series()==PHINEAS && n.type().engine()) {
            var s=new Stage(n,r.pose(),r.buffer(),r.light(),r.overlay(),now);
            var q=SHOWS.computeIfAbsent(n,Scene::new);
            q.sample(now,n.moving());
            invention(s,q,n);
            return;
        }
        if (n.series()==PHINEAS && n.type()==DISPATCH && n.mast()) {
            var s=new Stage(n,r.pose(),r.buffer(),r.light(),r.overlay(),now);
            var q=SHOWS.computeIfAbsent(n,Scene::new);
            q.sample(now,(n.dial()&3)==3);
            double pulse=(n.dial()&4)!=0?Math.sin(now*.46):0;
            s.pose.pushPose();
            s.pivot(Axis.YP,8,12.48,9.78,-10+q.run*(16+4*pulse));
            s.pivot(Axis.XP,8,12.48,9.78,-8+q.run*16);
            s.piece("aerial_dish");
            s.pose.popPose();
            return;
        }
        if (n.series()!=DESPICABLE)return;
        switch(n.type()) {
            case HORN, BATTERY, BANK, GENERATOR, TURBO, SLUICE, DIFFUSER, BLOWER, LAST_SEAL, CRANK -> {}
            default -> { return; }
        }
        var s=new Stage(n,r.pose(),r.buffer(),r.light(),r.overlay(),now);
        var q=SHOWS.computeIfAbsent(n,Scene::new);
        int bits=n.type().storage()?n.segments():n.dial();
        boolean lit=(bits&4)!=0;
        q.sample(now,switch (n.type()) {
            case LAST_SEAL -> lit && (bits>>>11&7)==2;
            case SLUICE -> (bits&PowerNode.FLOWING)!=0 && (bits>>>11&7)!=4;
            default -> n.type().station()?lit:n.moving();
        });
        switch (n.type()) {
            case CRANK -> {
            // One candidate on the first strong pull, not when holding the grip.
            if(q.risen && now-q.stop>36)q.withdrawn=now;
            if(q.moving && q.crosses(q.withdrawn,3))TheatreCues.beat("stroke",n,false);
        }
        case HORN -> horn(s,q,bits);
            case BATTERY,BANK -> reserve(s,q,n);
            case SLUICE -> water(s,q,bits);
            case DIFFUSER,BLOWER -> air(s,q,bits,n.type()==BLOWER);
            case LAST_SEAL -> evacuation(s,q,bits);
            default -> motor(s,q,n);
        }
        q.previous=bits;
    }

    static void inspect(PowerRenderer.Draw r,double now,int lamps,double offset,double row,double press) {
        var n=r.n();
        var s=new Stage(n,r.pose(),r.buffer(),r.light(),r.overlay(),now);
        var q=SHOWS.computeIfAbsent(n,Scene::new);
        q.sample(now,n.moving());
        // The small stand slides out with the head on its original steel rails.
        // Only the existing output presence light can trigger a check mark.
        if (!q.first && (lamps&8)>0 && (q.previous&8)==0)q.idea=s.now;
        q.previous=lamps;
        double shut=pulse(s.now-q.idea,0,6,16,24);
        if(shut>0){
            s.pose.pushPose();
            s.pivot(Axis.XP,8,5.38,4.35,81*(1-shut));
            s.piece("jig_lid");
            s.pose.popPose();
            if(q.crosses(q.idea,6))TheatreCues.beat("cover",n,false);
        }
        s.pose.pushPose();
        s.move(0,0,-.58*q.run);
        s.piece("jig_deck");
        if (near(n,14)) {
            double tick=s.now-q.idea;
            double mark=pulse(tick,1,5,10,16);
            boolean working=q.moving || n.face()!=PowerNode.Face.DARK;
            var w=new Pose(s,Role.MAKER,q.seed,working);
            if (working) {
                double point=q.run*(1-mark);
                // Track the actual carriage, flip the visor before the first
                // joint and test the edge contact at each press. The receipt
                // can come up only after something reaches the output tray.
                w.turn=7+9*point;
                w.gaze=7+point*(12-3*offset)-25*mark;
                w.sightX=-point*(1-.28*offset)+.89*mark;
                w.sightY=-.32-.21*row;
                w.nod=-8-4*press-12*mark;
                w.lean=2-5*point;
                w.armsL=8+18*point+83*mark;
                w.armsR=47+point*(8-9*press)+41*mark;
                w.reach=-4+6*point-9*mark;
                w.wrist=-2-14*point+6*mark;
                w.grip=138-27*point-13*press+31*mark;
                w.mask=ease(point*1.33);
                w.touch=press>.79;
                w.smile=mark>.21;
                w.shut|=mark>.8 && tick<7;
            }
            w.at(14.02,7.14,2.44,.625);
            if(mark>0){
                s.pose.pushPose();
                s.move(15.27,8.1+mark,2.07-.43*mark);
                s.pose.mulPose(Axis.XP.rotationDegrees((float)(36+34*mark)));
                s.pose.scale(.5f,.5f,.5f);
                s.move(-8,-1.23,-8);
                s.piece("receipt");
                s.pose.popPose();
            }
        }
        s.pose.popPose();
    }

    private static void invention(Stage s,Scene q,PowerNode n) {
        if (q.risen && !q.shown) {
            q.idea=s.now;
            q.shown=true;
        }
        double start=s.now-q.idea;
        double lost=s.now-q.reply;
        if (lost>2 && n.armed())q.reply=s.now-1000;
        double setback=n.armed()?0:pulse(lost,1,7,37,44);
        if (setback>.1 && q.crosses(q.reply,6))s.cue(Cue.REVENGE);
        double surge=q.moving?pulse(start,1,6,8,15):0;
        double wag=lost<20?Math.sin(lost*1.13)*Math.exp(-lost*.14):0;
        var p=s.pose;
        p.pushPose();
        s.pivot(Axis.ZP,27.84,12.69,1.14,-71+94*q.run+52*surge+13*wag);
        s.piece("vanity");
        p.popPose();
        p.pushPose();
        s.pivot(Axis.ZP,16.02,13.18,6.42,7*surge+24*wag);
        s.move(0,-2.14*(1-q.run),0);
        s.piece("whisker",q.run>.8?LIGHT:s.light);
        p.popPose();
        if (q.moving) {
            p.pushPose();
            for (int i=0;i<3;i++) {
                if (start>2+i*4)s.piece("running_light",LIGHT);
                s.move(2.17,0,0);
            }
            p.popPose();
        }
        if (n.type()==TURBO && near(n,17)) {
            // Three offset cam strokes. On stopping, the floats visibly settle
            // against their bottom rings instead of snapping to zero.
            for(int i=0;i<3;i++){
                double x=i==0?18.69:i==1?21.2:23.68;
                double travel=i==1?3.43:2.44;
                double rise=q.run*(.52-.42*Math.cos((s.now-q.start)*.31+2.0944*i));
                p.pushPose();
                s.move(x,11.08+travel*rise,0);
                s.piece(i==0?"float_0":i==1?"float_1":"float_2",rise>.65?LIGHT:s.light);
                p.popPose();
            }
        }
        if (setback>0) {
            p.pushPose();
            if(n.type()==TURBO)s.move(0,0,-1.84);
            s.pivot(Axis.XP,21.18,10.64,1.73,88*(1-setback)+7*wag);
            s.piece("again");
            p.popPose();
        }
    }

    private static void water(Stage s,Scene q,int bits) {
        double start=s.now-q.start;
        boolean active=(bits&3)==3 || q.moving;
        boolean delivery=(bits&PowerNode.FLOWING)!=0 && active;
        if(!q.first && delivery && (q.previous&PowerNode.FLOWING)==0 && s.now-q.gauge>80)
            q.gauge=s.now;
        double surprised=delivery?pulse(s.now-q.gauge,1,5,16,25):0;
        if(delivery && q.crosses(q.gauge,4))TheatreCues.beat("gauge",s.node,false);
        double strain=q.moving?pulse(start,0,4,9,16):0;
        double pull=q.run*(.84+.16*strain);
        s.pose.pushPose();
        s.pivot(Axis.XP,3.81,10.94,1.04,-18+pull*31);
        s.piece("clutch");
        s.pose.popPose();
        if (!near(s.node,14))return;
        var w=new Pose(s,(q.seed&7)<2?Role.CLASSIC:Role.PLUMBER,q.seed,active);
        w.turn=-12;
        if (active) {
            w.nod-=11+12*strain;
            w.gaze=w.gaze*.36-(delivery?17:6);
            w.armsL=52+29*pull+13*strain;
            w.armsR=34+10*q.run+23*strain;
            w.reach=-4;
            w.lean-=8*strain;
            w.frown=!delivery && (q.moving || (bits&8)!=0);
            w.shut|=strain>.8;
            w.smile=delivery && strain<.1;
            w.panic=surprised>.5;
            w.jump+=surprised*.31;
            w.gaze-=surprised*18;
            w.armsL+=surprised*34;
        }
        w.at(2.40,10.72,2.32,.68);
    }

    private static void air(Stage s,Scene q,int bits,boolean blower) {
        if (!near(s.node,14))return;
        boolean active=(bits&3)==3 || q.moving;
        boolean fault=(bits&8)!=0;
        int stock=blower?bits>>>29:bits>>>23&63;
        double start=s.now-q.start;
        double clip=q.moving?pulse(start,0,3,7,13):0;
        double check=active && !q.first && stock==0?pulse(s.now-q.empty,1,7,18,29):0;
        if (!q.first && stock==0 && (blower?q.previous>>>29:q.previous>>>23&63)>0)q.empty=s.now;
        var w=new Pose(s,blower?Role.FILTER:Role.SCIENCE,q.seed,active);
        w.mask=q.run;
        if (active) {
            w.frown=fault || !blower && stock==0;
            w.nod-=8*(1-q.run)+14*check;
            w.gaze-=13*(1-q.run)+9*check;
            if (blower) {
                w.armsL=41+18*q.run+58*clip;
                w.armsR=33+24*q.run+64*clip;
                w.reach=-14*clip;
            } else {
                double read=q.run*(.5+.5*Math.sin(w.beat));
                w.armsL=45+29*q.run+31*clip;
                w.armsR=47+19*read+50*clip;
                w.reach=-8*clip;
                w.grip=16*read;
                w.hideTool=stock==0 || clip>.2;
            }
        }
        if(!blower) {
            double sample=s.now-q.taste;
            double bell=pulse(sample,0,8,33,43);
            double sniff=pulse(sample,5,12,22,32);
            double spit=pulse(s.now-q.spill,1,5,18,31);
            if(bell>0 && stock>0 && !q.moving){
                s.pose.pushPose();
                s.move(0,1.31*(1-bell),0);
                s.piece("sample_hood");
                s.move(0,1.26*sniff,0);
                s.piece("sample_drop",LIGHT);
                s.pose.popPose();
                w.mask=1;w.turn=-12;w.gaze=19;
                w.nod-=24*sniff;w.armsR=39+72*sniff;
                w.reach=-9*sniff;w.grip+=26*sniff;
                w.shut|=sample>14 && sample<21;
                w.smile=sample>21 && sample<35;
                w.hideTool=false;
                if(q.crosses(q.taste,12))TheatreCues.beat("taste",s.node,true);
            }
            if(spit>0){
                w.jump=.48*spit;w.lean=-15*spit;w.armsR+=81*spit;
                w.shut=true;w.panic=spit>.54;w.frown=true;
                burst(s,4.73,12.33,1.08,s.now-q.spill-2);
            }
        }
        if (blower) {
            w.turn=180;
            w.at(3.28,10.56,13.52,.62);
        } else w.at(4.57,11.09,2.94,.665);
    }

    private static void evacuation(Stage s,Scene q,int bits) {
        double t=s.now-(q.moving?q.start:q.stop);
        if (q.moving && q.crosses(q.start,3))s.cue(Cue.PANIC);
        if (q.first)q.doors=q.moving?1:0;
        else q.doors=Math.clamp(q.doors+(q.moving?(t>13?q.elapsed:0):-q.elapsed)/9,0,1);
        double shut=ease(q.doors);
        if (shut>=1) {
            s.piece("blast_closed");
            return;
        }
        if (near(s.node,14)) {
            for (int i=0;i<2;i++) {
                boolean right=i==0;
                var w=new Pose(s,right?Role.CLASSIC:Role.SMITH,q.seed^(i*0x38f),
                        (bits&2)!=0 || q.moving);
                w.frown=(bits&8)!=0;
                if (q.moving) {
                    double look=pulse(t,i*2,4+i*2,10,16);
                    double run=ease((t-8-i)/7);
                    w.nod=18*look-12*run;
                    w.gaze=(right?-1:1)*24*look;
                    w.jump=.24*look*Math.abs(Math.sin(.73*t+i));
                    w.turn=(right?1:-1)*144*run;
                    w.stride=33*run*Math.sin(.93*t);
                    w.armsL=29+104*look;
                    w.armsR=18+120*look;
                    w.reach=14*look;
                    w.panic=true;
                    w.hideTool=t>4;
                }
                w.at(right?2.12:13.88,5.82,1.33+.94*shut,.60);
            }
            if (q.moving && t>4 && t<18) {
                // The wrench drops into the little bay, with one short bounce.
                double a=Math.min(1,(t-4)/5);
                double bounce=.27*pulse(t,9,10,10.2,12);
                s.pose.pushPose();
                s.move(12.81+.8*a,8.48-2.19*a*a+bounce,.39);
                s.pose.scale(.57f,.57f,.57f);
                s.pose.mulPose(Axis.ZP.rotationDegrees((float)(-87*a)));
                s.pose.mulPose(Axis.XP.rotationDegrees(-90));
                s.move(-8,-1.36,-8);
                s.piece("spanner");
                s.pose.popPose();
            }
        }
        if (shut>0)for(int i=0;i<6;i++) {
            double y=5.1*shut-.85*i;
            if (y<=0)break;
            s.pose.pushPose();
            s.move(0,.85-y,0);
            s.piece("blast_slat");
            s.pose.popPose();
        }
    }

    private static void horn(Stage s,Scene q,int bits) {
        double age=s.now-q.start;
        boolean lit=(bits&4)!=0;
        // A sustained alarm keeps its clear alternating lamps. Only the first
        // short beat gets a vocal reaction, and light-only mode stays silent.
        if (lit && q.crosses(q.start,(bits>>>11&7)==4?14:6) && (bits>>>7&15)!=1)s.cue(Cue.BEACONS);
        double out=lit?pulse(age,0,5,37,44):0;
        double active=lit?pulse(age,1,6,31,43):0;
        if(lit && (q.salute || TheatreCues.answering(s.node)))
            active=Math.max(active,pulse(age,29,34,65,73));
        boolean beat=((int)(s.now/3)&1)==0;
        var p=s.pose;
        p.pushPose();
        s.move(0,0,2.1-.73*out);
        s.piece("alarm_stage");
        s.piece("beacon_arch");
        if (lit) {
            p.pushPose();
            s.move(beat?-2.32:2.32,0,0);
            s.piece("beacon_flash",LIGHT);
            p.popPose();
        }
        if (near(s.node,14)) {
            var w=new Pose(s,Role.RESCUE,q.seed,(bits&3)==3 || lit);
            w.jump=.17*active*Math.abs(Math.sin(age*.57));
            w.gaze=lit?active*(beat?13:-13):w.gaze;
            w.armsR=13+active*97;
            w.armsL=14+active*(112+26*Math.sin(age*.62));
            w.reach=active*11;
            w.panic=active>.15;
            w.nod+=active*7;
            w.hideTool=active<.18;
            w.grip=11*active;
            w.at(8,5.80,4.65,.83);
        }
        p.popPose();
    }

    /** A cabinet toy driven by the existing public charge state. No sound,
     * inventory contents, new items or control surfaces. */
    static void charge(PowerRenderer.Draw r,double now,double jaw,boolean tool){
        var n=r.n();
        if(!near(n,18))return;
        var q=SHOWS.computeIfAbsent(n,Scene::new);
        q.sample(now,tool && n.moving());
        if(q.fallen && tool)q.idea=now;
        if(!tool)q.idea=now-1000;
        var s=new Stage(n,r.pose(),r.buffer(),r.light(),r.overlay(),now);
        var p=s.pose;
        p.pushPose();
        s.move(2.16+16*jaw,9.71,6.17);
        double finished=now-q.idea;
        if(n.series()==DESPICABLE){
            s.piece("lunar_cradle");
            // Spins up between the forks, then coasts down without a hard reset.
            q.doors=(q.doors+Math.min(1.5,q.elapsed)*5.2*q.run)%360;
            p.pushPose();
            s.move(0,2.94+.08*q.run*Math.sin(now*.63),0);
            p.mulPose(Axis.ZP.rotationDegrees(13));
            p.mulPose(Axis.YP.rotationDegrees((float)q.doors));
            s.piece("lunar_surface",q.run>.5?LIGHT:s.light);
            p.popPose();
            if(q.moving || finished<13)s.piece("lunar_signal",LIGHT);
        }else{
            double nod=pulse(finished,0,4,8,15);
            double wave=pulse(finished,1,6,22,32);
            double glance=tool?ease((now-q.start)/8):0;
            s.piece("gnome_stand");
            p.pushPose();
            s.pivot(Axis.YP,0,2.3,0,-25*glance+13*nod);
            s.pivot(Axis.XP,0,2.3,0,-11*q.run-21*nod+5*q.run*Math.cos(now*.48));
            s.piece("gnome_nod");
            p.popPose();
            p.pushPose();
            s.pivot(Axis.XP,-1.01,2.07,0,14+q.run*24+wave*(126+14*Math.sin(finished*.91)));
            s.piece("gnome_arm");
            p.popPose();
            p.pushPose();
            s.move(0,1.84,.56);
            q.doors=(q.doors+Math.min(1.5,q.elapsed)*9*q.run)%360;
            p.mulPose(Axis.ZP.rotationDegrees((float)q.doors));
            s.piece("gnome_key");
            p.popPose();
        }
        p.popPose();
    }

    // Only on a finished call, never a tick scan. A respondent has to be
    // a rendered, working member of the same visible workshop.
    static boolean workingPartner(PowerNode n){
        if(n.series()!=DESPICABLE || n.lined() || n.evacuation()>0 || n.isRemoved())return false;
        return switch(n.type()){
            case GENERATOR,TURBO,FABRICATOR -> n.moving() && n.face()==PowerNode.Face.LIVE;
            case BANK,BATTERY -> n.armed() && n.moving() && n.face()==PowerNode.Face.LIVE;
            default -> false;
        };
    }
    static PowerNode partner(BlockEntity from){
        PowerNode best=null;
        double distance=6.01*6.01;
        if(!TheatreCues.nearby(from,7))return null;
        for(var prop:SHOWS.keySet()){
            if(!(prop instanceof PowerNode other) || other==from || other.isRemoved() ||
               other.getLevel()!=from.getLevel())continue;
            double d=other.getBlockPos().distSqr(from.getBlockPos());
            if(d>distance || !workingPartner(other) || !TheatreCues.visible(other,7))continue;
            if(d==distance && best!=null && best.getBlockPos().compareTo(other.getBlockPos())<0)continue;
            best=other;distance=d;
        }
        return best;
    }

    private static void motor(Stage s,Scene q,PowerNode n) {
        if (q.risen && !q.shown) {
            q.shown=true;
            q.idea=s.now;
        }
        if (q.crosses(q.idea,6))s.cue(Cue.BULB);
        s.bulb(s.now-q.idea,5.82,12.85,4.97);
        if (!near(n,14))return;
        Role role=n.type()==TURBO?Role.PILOT:switch(q.seed%6) {
            case 0,1,2 -> Role.CLASSIC;
            case 3,4 -> Role.SMITH;
            default -> Role.DISPATCH;
        };
        var w=new Pose(s,role,q.seed,n.armed() && n.face()!=PowerNode.Face.DARK || n.moving());
        double start=s.now-q.start;
        double glance=pulse(start,3,7,16,24);
        double cycle=q.run*Math.sin(w.beat);
        double pull=q.run*(.84+.16*Math.sin(w.beat));
        double feed=WorkshopAim.feeding(n)?1:0;
        w.gaze+=15*glance+14*feed;
        w.nod-=4*cycle+7*feed;
        w.smile|=glance>.2;
        w.armsR=24+pull*53;
        w.armsL=21+q.run*(36+10*cycle);
        w.grip=cycle*11;
        if (role==Role.SMITH) {
            w.wrist=7+13*pull+3*glance;
            w.grip=-12-9*pull+5*cycle;
        }
        if(role==Role.PILOT) {
            double brake=pulse(s.now-q.stop,0,3,7,17);
            double jolt=pulse(start,.4,2,4,10);
            w.deflect=q.run*(16+5*Math.sin(.71*s.now))+13*jolt;
            w.sightX=-.9*feed+.9*glance;
            w.sightY=-.62*feed+.39*jolt;
            w.armsR=48+pull*29+23*brake;
            w.armsL=23+32*pull+76*glance+57*brake;
            w.lean=7*jolt-10*brake;
            w.gaze+=15*feed-35*glance;
            w.nod+=12*jolt-6*brake;
            w.shut|=jolt>.64;
            w.frown=brake>.32;
        }
        w.stance=22;
        w.at(14.48,6.94,3.34,role==Role.PILOT?.846:.88);
        s.pose.pushPose();
        s.pivot(Axis.XP,12.55,7.92,1.52,25*(1-pull)-24*pull);
        s.piece("throttle");
        s.pose.popPose();
    }

    static void core(Node n,float partial,PoseStack pose,MultiBufferSource buf,int light,int overlay) {
        if (n.series()==STANDARD)return;
        double now=(double)n.getLevel().getGameTime()+partial;
        var s=new Stage(n,pose,buf,light,overlay,now);
        var q=SHOWS.computeIfAbsent(n,Scene::new);
        boolean ready=n.display()==Node.Display.NORMAL || n.display()==Node.Display.ALARM;
        q.sample(now,ready);
        pose.pushPose();
        if (n.series()==DESPICABLE) {
            s.move(0,16,0);
            command(s,q,n);
        } else {
            double t=InatorRenderer.age(n,now);
            office(s,q,n,t);
            s.move(0,16,0);
            double show=pulse(t,1,16,59,76);
            double power=q.run;
            if (ready)s.piece("marquee",LIGHT);
            s.move(0,-1.34*(1-power),0);
            s.piece("aerial");
            s.pivot(Axis.ZP,14.45,10.77,5.52,show*(-9+2*Math.sin(t*.38)));
            s.move(0,-2.14*(1-show),0);
            s.piece("armature",ready?LIGHT:light);
        }
        pose.popPose();
    }

    private static void command(Stage s,Scene q,Node n) {
        if (!near(n,14))return;
        boolean alarm=n.display()==Node.Display.ALARM;
        if(!q.first && alarm && q.previous==0)q.gauge=s.now;
        q.previous=alarm?1:0;
        if ((!q.shown || TheatreCues.rehearsal() && !q.projected && s.now-q.lunch>600)
            && !alarm && q.moving && near(n,3.8) && TheatreCues.visibleProp(n)) {
            // Hand-off starts only as the gallery actually comes into view.
            q.shown=true;
            q.lunch=s.now;
        }
        if (alarm || !q.moving)q.lunch=s.now-1000;
        double t=s.now-q.lunch;
        if(!alarm && q.moving && q.crosses(q.lunch,20))TheatreCues.beat("helper",n,false);
        double pass=pulse(t,7,17,29,39);
        double drift=pulse(t,14,24,32,41);
        double glance=pulse(t,3,7,44,52);
        double item=pulse(t,1,7,40,47);
        double reach=pulse(t,5,12,39,48);
        var p=s.pose;
        p.pushPose();
        s.move((pass-drift)*.81,0,0);
        s.piece("tray");
        if (item>0) {
            s.move(0,2.32-(1-item)*1.76,-5.89);
            s.pivot(Axis.ZP,8,1.44,8,-17*(pass-drift));
            s.piece("banana");
        }
        p.popPose();
        p.pushPose();
        s.move(-1.86,0,0);
        s.pivot(Axis.XP,4.36,3.21,1.31,-11+q.run*(19+8*Math.sin(s.now*.17)));
        s.piece("grip");
        p.popPose();
        var a=new Pose(s,Role.CLASSIC,q.seed,q.moving);
        var b=new Pose(s,(q.seed&8)==0?Role.DISPATCH:Role.COOK,q.seed^0x153,q.moving);
        if (alarm) {
            a.panic=true;
            a.gaze=-17;
            a.nod=12;
            double fire=s.now-q.gauge;
            double bell=pulse(fire,0,2,7,14);
            double relay=pulse(fire,6,9,16,24);
            double key=.5+.5*Math.cos(Math.max(0,fire)*.42);
            a.armsL=98+bell*51;
            a.armsR=82-57*key;
            a.gaze+=28*key;
            a.sightX=-1+1.93*key;
            a.sightY=-key;
            a.jump=.31*bell;
            a.shut|=bell>.52;
            b.nod=8+7*relay;
            b.gaze=21-36*relay;
            b.armsL=112+relay*28;
            b.armsR=98-18*key;
            b.sightX=-1+2*relay;
            b.jump=.23*relay;
            b.frown=true;
            b.hideTool=true;
        } else if (q.moving) {
            double tap=Math.sin(a.beat)*6;
            a.gaze-=glance*21;
            b.gaze+=glance*23;
            double drop=pulse(t,8,11,26,34);
            a.sightX=glance*(.75-.61*pass);
            b.sightX=glance*(-.75+.48*pass);
            a.nod-=13*drop;
            b.nod-=11*drop;
            a.sightY=b.sightY=-.71*drop;
            a.turn=-7*glance;
            b.turn=7*glance;
            b.shut|=t>28 && t<31;
            a.armsL=56+reach*24;
            a.armsR=57+tap;
            b.armsR=64+reach*23;
            b.armsL=57-tap;
            a.reach=b.reach=-reach*16;
            a.smile=pass>.3;
            b.frown=pass>.35;
            b.hideTool=glance>.24;
        }
        a.at(4.62,1.68,3.36,.91);
        b.at(11.38,1.68,3.36,.9);
    }

    /** A voluntary press. Blank stare, hat, turn, hold, then back into the
     * cabinet with one last contradictory note. No client-side player search. */
    private static void office(Stage s,Scene q,Node n,double t) {
        var p=s.pose;
        double door=pulse(t,0,9,70,79);
        if (door<.995) {
            p.pushPose();
            s.move(0,9.42,0);
            p.scale(1,(float)(1-door),1);
            s.move(0,-9.42,0);
            s.piece("office");
            p.popPose();
        }
        if (door==0 || !near(n,13))return;
        double answer=pulse(t,60,64,69,72);
        if (answer>.005) {
            p.pushPose();
            s.move(0,9.15,0);
            p.scale(1,(float)answer,1);
            s.move(0,-9.15,0);
            s.piece("answer");
            p.popPose();
        }
        double drawer=pulse(t,8,15,54,61);
        if (drawer<=0)return;
        double hat=ease((t-20)/9);
        double stand=ease((t-28)/6);
        double turn=pulse(t,31,37,48,54);
        if(InatorRenderer.chatter(n)){
            if(q.crosses(s.now-t,15))TheatreCues.peek(n);
        }else if (q.crosses(s.now-t,28))s.cue(Cue.HAT);
        p.pushPose();
        s.move(0,0,-.96*drawer);
        s.piece("drawer");
        s.move(5.56,3.54-3.85*(1-drawer),4.19);
        p.scale(.88f,.88f,.88f);
        s.move(-8,0,-8);
        if (drawer<.06) { p.popPose(); return; }
        p.pushPose();
        s.pivot(Axis.YP,8,1.1,9.42,68+13*Math.sin(t*.21));
        s.piece("paddle");
        p.popPose();
        s.pivot(Axis.YP,8,0,8,-16+16*turn);
        p.pushPose();
        p.scale(1,(float)(.72+.28*stand),1);
        s.piece("visitor");
        for (int side=-1;side<=1;side+=2) {
            p.pushPose();
            s.move(side*1.29,0,0);
            s.pivot(Axis.XP,8,2.47,8,side<0?119*pulse(t,17,25,30,38):26*stand);
            s.piece("palm");
            p.popPose();
        }
        p.popPose();
        s.move(0,-.7*(1-stand),0);
        var dir=n.facing().getClockWise();
        var d=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(n.getBlockPos().getCenter());
        double aim=Math.clamp(-16*(d.x*dir.getStepX()+d.z*dir.getStepZ()),-26,26);
        s.pivot(Axis.YP,8,2.61,8,-9+turn*(aim+9));
        s.piece("bill");
        s.piece(t<30?"duck_eye":"duck_squint");
        if (t>19) {
            s.move((1-hat)*.29,1.25*(1-hat),0);
            s.pivot(Axis.ZP,8,4.27,8,(1-hat)*-14+3*turn);
            s.piece("fedora");
        }
        p.popPose();
    }

    static void vault(Node n,float partial,PoseStack pose,MultiBufferSource buf,int light,int overlay,float lock) {
        if (n.series()!=DESPICABLE || !near(n,14))return;
        double now=(double)n.getLevel().getGameTime()+partial;
        var s=new Stage(n,pose,buf,light,overlay,now);
        var q=SHOWS.computeIfAbsent(n,Scene::new);
        q.sample(now,n.open() || n.testing());
        double peg=now-q.peg;
        pose.pushPose();
        s.pivot(Axis.XP,25.17,13.89,15.93,
            peg>0 && peg<66?(-16+15*Math.cos(peg*.52))*Math.exp(-peg*.028):0);
        s.piece("laundry");
        pose.popPose();
        var w=new Pose(s,q.seed%6==0?Role.CLASSIC:Role.ARCHIVIST,q.seed,n.display()!=Node.Display.SEALED);
        double salute=pulse(now-q.start,1,7,21,29);
        boolean alarm=n.display()==Node.Display.ALARM || n.display()==Node.Display.BREACHED;
        double click=pulse(now-q.start,0,2,5,8);
        w.armsR=alarm?76:24+salute*113;
        w.wrist=14-17*salute;
        w.grip=105+36*click-118*salute;
        w.sightX=alarm?.81*Math.sin(now*.5):lock*.57;
        w.sightY=-lock*.83;
        w.hideTool|=alarm;
        w.armsL=21+lock*47;
        w.reach=-salute*12;
        w.nod-=lock*10;
        w.gaze+=alarm?16*Math.sin(now*.5):lock*14;
        w.panic=alarm;
        w.smile=salute>.2;
        w.at(16,21.86,3.54, .892);
    }

    static void scanner(PowerNode n,float frame,PoseStack pose,MultiBufferSource buf,int light,int overlay) {
        if (!near(n,22))return;
        double now=(double)n.getLevel().getGameTime()+frame;
        var s=new Stage(n,pose,buf,light,overlay,now);
        var q=SHOWS.computeIfAbsent(n,Scene::new);
        q.sample(now,GateBlock.open(n.getBlockState()));
        double t=now-q.scan;
        boolean powered=n.type()==HATCH || n.face()==PowerNode.Face.LIVE;
        if (!powered || !q.moving || n.closing()) t=1000;
        if (t<35 && q.crosses(q.scan,11))s.cue(Cue.SCAN);
        pose.pushPose();
        if (n.type()==HATCH)s.move(10.49,0,-11.11);
        s.piece("scan_post");
        pose.pushPose();
        s.move(0,-6.27*pulse(t,0,9,21,30),0);
        s.piece("scan_arm");
        if (t>=0 && t<31) {
            if (t>=10)s.piece("scan_pass",LIGHT);
            else {
                s.move(0,1.65*Math.cos(t*.61),0);
                s.piece("scan_bar",LIGHT);
            }
        }
        pose.popPose();
        if (near(n,12)) {
            var w=new Pose(s,Role.SECURITY,q.seed,powered);
            double salute=pulse(t,10,14,24,31);
            w.nod-=12*pulse(t,0,6,9,14);
            w.armsR=13+salute*131;
            w.armsL=33+24*pulse(t,0,7,11,15);
            w.reach=-salute*11;
            w.smile=salute>.25;
            w.at(2.64,24.55,13.28,.72);
        }
        pose.popPose();
    }

    static void aim(PowerRenderer.Draw r,double now,double pitch,double recoil,double card) {
        var n=r.n();
        if (!near(n,14))return;
        var s=new Stage(n,r.pose(),r.buffer(),r.light(),r.overlay(),now);
        var q=SHOWS.computeIfAbsent(n,Scene::new);
        int bits=n.dial(),phase=bits>>>7&7;
        boolean powered=(bits&3)==3;
        boolean working=phase==1 || phase==2 || phase==3 || phase==4 || phase==6;
        boolean wide=n.type()==SQUALL || n.type()==RATCHET;
        boolean dry=(bits&1<<30)!=0;
        q.sample(now,working && powered);
        if (!q.first) {
            if (n.type()==DUMMY && phase==6 && (bits&1<<26)!=0 && (q.previous>>>7&7)!=6) {
                q.puff=now;
                if(!q.projected)q.longTake=TheatreCues.longTake(n);
                TheatreCues.play(Cue.PUFF,n.getBlockPos(),q.longTake);
            }
            if (phase==3 && (q.previous>>>7&7)!=3 && n.type()==SQUALL)s.cue(Cue.FREEZE);
            if (dry && (q.previous&1<<30)==0)q.empty=now;
            if (bits<0 && q.previous>=0)q.reload=now;
        } else q.puff=q.empty=q.reload=now-1000;
        q.previous=bits;
        double x=wide?14.14:14.04,y=wide?11.4:10.5,z=wide?8.05:8.11;
        s.pose.pushPose();
        // Fold the eyepiece onto the rail at rest. In the raised
        // position the grip, knuckle and sight share the same hinge.
        s.pivot(Axis.XP,13.92,y+.94,5.91,-84*(1-q.run));
        r.model("yaw_rod");
        s.move(13.92-8,y+2.65-8,5.91-8);
        s.pivot(Axis.XP,8,8,8,pitch*.68);
        s.piece("eyepiece");
        s.pose.popPose();
        double t=now-q.puff;
        double puff=q.longTake?pulse(t,13,18,54,64):pulse(t,1,6,25,32);
        double blush=q.longTake?pulse(t,32,36,55,66):0;
        if(q.longTake)burst(s,3.25,10.64,11.06,t-14);
        double bend=dry?pulse(now-q.empty,4,9,23,29):0;
        double salute=pulse(now-q.reload,1,6,14,20);
        boolean festive=n.type()==SQUALL && (q.winter || (q.seed&7)==0 &&
            n.getLevel().getBiome(n.getBlockPos()).value().coldEnoughToSnow(n.getBlockPos()));
        Role role=n.type()==SQUALL?(festive?Role.HOLIDAY:Role.WINTER):
            n.type()==RATCHET?Role.LOADER:n.type()==DUMMY || (q.seed&3)==0?Role.CLASSIC:Role.SECURITY;
        var w=new Pose(s,role,q.seed,powered);
        w.gaze=working?0:w.gaze-17*bend;
        w.armsL=powered?61+15*q.run+87*salute:8;
        w.armsR=powered?59+16*q.run+48*bend:6;
        w.nod+=pitch*.42-22*bend-6*card+9*puff;
        w.sightX=salute*.53-bend*.8;
        w.sightY=pitch*.011-.63*card;
        w.lean=6*recoil-7*bend;
        w.jump=.17*recoil;
        w.panic=recoil>.4 || bend>.2;
        w.frown|=puff>.3 || dry;
        w.shut|=recoil>.69 || puff>.52 && t<14 || blush>.67;
        w.gaze-=blush*32;w.armsR+=blush*93;w.nod-=blush*14;
        w.lean-=blush*11;w.jump+=blush*.14;
        if (n.type()==RATCHET)TurretCrew.belt(n,w,now,bits);
        w.at(x,y,z,wide?.572:.602);
        if (puff>0) {
            // A spring-loaded paper pennant on the back of the decoy. No
            // particles, real mixture or effect on the angular servo.
            s.pose.pushPose();
            s.move(-4.84,5.24,2.77);
            s.pivot(Axis.ZP,8,4.92,8,Math.sin(t*.62)*11*Math.exp(-t*.08));
            s.move(0,4.92,0);
            s.pose.scale(1,(float)puff,1);
            s.move(0,-4.92,0);
            s.piece("puff");
            s.pose.popPose();
        }
    }

    private static void burst(Stage s,double x,double y,double z,double t){
        if(t<0 || t>=13)return;
        for(int i=-1;i<=1;i++){
            s.pose.pushPose();
            s.move(x+i*(.29+t*.21),y+.2*t-.44*Math.abs(i),z+.11*t);
            float k=(float)(.77+.24*Math.cos(i*2))*(float)(1-ease((t-4)/9));
            if(k>.015){
                s.pose.scale(k,k,k);
                s.piece("burst");
            }
            s.pose.popPose();
        }
    }

    private static void reserve(Stage s,Scene q,PowerNode n) {
        if (!near(n,14))return;
        boolean bank=n.type()==BANK;
        boolean active=n.face()!=PowerNode.Face.DARK && n.armed();
        if (!q.first && active && n.segments()==10 && q.previous<10) {
            q.idea=s.now;
            s.cue(Cue.CHEER);
        }
        double cheer=active && n.segments()==10 ? pulse(s.now-q.idea,0,4,14,20):0;
        boolean discharging=n.moving() && n.outbound();
        Role role=bank?switch(q.seed%4) {
            case 0 -> Role.DISPATCH;
            case 1 -> Role.SLEEP;
            case 2 -> Role.ARC;
            default -> Role.CLASSIC;
        }:q.seed%8==0?Role.CLASSIC:Role.ARC;
        var w=new Pose(s,role,q.seed,active);
        if (active) {
            w.nod=cheer*9-9*(1-cheer);
            w.gaze+=(discharging?-14:15)*q.run;
            w.smile=cheer>0 || n.segments()>7;
            w.frown=discharging && n.segments()<=2;
            w.panic=discharging && pulse(s.now-q.start,1,3,7,10)>.4;
            w.armsL=42+65*cheer+q.run*(17+8*Math.sin(w.beat));
            w.armsR=44+84*cheer+q.run*(21-7*Math.sin(w.beat));
            w.jump=.26*cheer*Math.abs(Math.sin(.56*(s.now-q.idea)));
            w.grip=12*q.run*Math.sin(w.beat);
            if(role==Role.ARC){
                w.stage=Math.clamp(n.segments()*.1,0,1);
                w.ready=n.moving() || n.segments()==10;
                w.gaze+=14*(1-q.run);
                w.sightX=-.7;
                w.sightY=-.75;
                w.wrist=20-10*q.run;
                w.grip=5+q.run*(12+6*Math.sin(w.beat));
            }
            w.hideTool=cheer>.1;
            if (role==Role.SLEEP && n.moving()) {
                w.shut=false;
                w.quiet=false;
                w.panic=pulse(s.now-q.start,0,3,9,15)>.2;
            }
        }
        if (bank){
            s.pose.pushPose();
            s.move(19.73,22.58,1.72);
            s.pose.scale(.44f,.44f,.44f);
            s.move(-8,0,-8);
            s.piece("thermos");
            s.pose.popPose();
            w.at(16,20.76,2.98,role==Role.ARC?.903:.958);
        } else w.at(5.34,20.77,3.6,role==Role.ARC?.861:.93);
    }

    private WorkshopTheatre() {}
}
