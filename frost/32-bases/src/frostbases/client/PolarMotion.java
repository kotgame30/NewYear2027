package frostbases.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import frostbases.Node;
import frostbases.PowerNode;
import frostbases.PowerType;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import static frostbases.client.WorkshopTheatre.Stage;
import static frostbases.client.WorkshopTheatre.ease;

/** Small, client-only motions on the polar castings. The public block face is
 * the sole source of truth. No tickers, saved tags or local menu hooks. */
final class PolarMotion {
    private PolarMotion() {}
    private static final Map<BlockEntity,Travel> TRAVEL=new WeakHashMap<>();
    private static final int LIGHT=LightTexture.FULL_BRIGHT;

    private static boolean near(BlockEntity node,double distance) {
        return node.getBlockPos().closerToCenterThan(
            Minecraft.getInstance().gameRenderer.getMainCamera().getPosition(),distance);
    }

    static boolean fittings(PowerNode n) {
        return n.series()==frostbases.EquipmentSeries.STANDARD && n.type().door() &&
            n.type()!=PowerType.SECRET && frostbases.GateBlock.skin(n.getBlockState())==0 && near(n,24);
    }

    /** A single sweep across the glass. The local weather test runs at most
     * once per cycle, and only while a nearby lens has power in precipitation.
     * The sweep uses the camera's own articulated mounting frame. */
    private static final Map<PowerNode,Long> DEMO_SNOW=new WeakHashMap<>();
    static void demonstrateSnow(PowerNode n){DEMO_SNOW.put(n,n.getLevel().getGameTime());}
    static void wipe(PowerRenderer.Draw r,double t,boolean live) {
        var n=r.n();
        if (!near(n,12))return;
        var pos=n.getBlockPos();
        var level=n.getLevel();
        var pose=r.pose();
        var s=new Stage(n,pose,r.buffer(),r.light(),r.overlay(),t);
        double phase=(t+Math.floorMod(pos.asLong()^(pos.asLong()>>>27),89))%89;
        double angle=0;
        Long show=DEMO_SNOW.isEmpty()?null:DEMO_SNOW.get(n);
        if(show!=null && live){
            double preview=t-show;
            phase=preview<31?preview-6:preview-37;
            angle=-139*WorkshopTheatre.pulse(phase,0,6,9,16);
        }else if (phase<16 && live && level!=null && level.isRaining()) {
            Travel q=TRAVEL.computeIfAbsent(n,k->new Travel());
            if (t<q.last || t-q.last>=16) {
                var test=pos.above();
                q.on=level.canSeeSky(test) && level.getBiome(test).value().getPrecipitationAt(test)
                    ==net.minecraft.world.level.biome.Biome.Precipitation.SNOW;
                q.last=t;
            }
            if (q.on)angle=-139*WorkshopTheatre.pulse(phase,0,6,9,16);
        }
        pose.pushPose();
        if (angle!=0)s.pivot(Axis.ZP,8,6.49,2.04,angle);
        s.piece("nii_wiper");
        pose.popPose();
    }

    /** The sweep test covers the rotor's floor. A solid directly behind
     * the lower gearbox folds the rudder into its own single-block cell. */
    static void vane(PowerRenderer.Draw r,double t) {
        var n=r.n();
        var level=n.getLevel();
        Travel q=TRAVEL.computeIfAbsent(n,k->new Travel());
        if (level!=null && (t<q.last || t-q.last>=10)) {
            var at=n.getBlockPos().above(2).relative(n.front().getOpposite());
            q.on=!level.hasChunkAt(at) || !level.getBlockState(at).getCollisionShape(level,at).isEmpty();
            q.last=t;
        }
        var s=new Stage(n,r.pose(),r.buffer(),r.light(),r.overlay(),t);
        r.pose().pushPose();
        if (q.on)s.pivot(Axis.YP,7.46,0,15.12,90);
        s.piece("nii_vane");
        r.pose().popPose();
    }

    /** Only the existing public power, activity and line bits enter here.
     * A short mechanical return gives no persistent indication of the
     * selected channel. The screen shows the same test slide on every desk. */
    static void viewer(PowerRenderer.Draw r,double t,int bits) {
        var n=r.n();
        if (!near(n,12))return;
        Travel q=TRAVEL.computeIfAbsent(n,k->new Travel());
        int position=bits&(7<<4|4);
        if (t<q.last || t-q.last>8)q.changed=t-10;
        else if (position!=q.selector)q.changed=t;
        q.selector=position;
        q.last=t;
        if (t-q.changed<8)
            r.pivot(12.57,3.06,(float)(32*WorkshopTheatre.pulse(t-q.changed,0,2.4,3.1,8)));
    }

    static void mist(PowerRenderer.Draw r,double t,float gauge) {
        var s=new Stage(r.n(),r.pose(),r.buffer(),r.light(),r.overlay(),t);
        r.pose().pushPose();
        r.pivot(10.95,12.13,-67+128*gauge);
        s.piece("nii_mist");
        r.pose().popPose();
    }

    static void cut(PowerRenderer.Draw r,double t) {
        var n=r.n();
        var pose=r.pose();
        boolean local=near(n,12);
        var s=new Stage(n,pose,r.buffer(),r.light(),r.overlay(),t);
        double age=20;
        if (local) {
            Travel q=TRAVEL.computeIfAbsent(n,k->new Travel());
            q.sample(t,n.moving(),1,1);
            age=t-q.changed;
        }
        double a=n.moving() && local?(age>=20?t%20:age)*36:0;
        StudioMotion.cutter(r,a,n.moving()?age:20);
        for (int i=0;i<2;i++) {
            pose.pushPose();
            s.move(0,0,i*3.9);
            s.pivot(Axis.XP,8,13.35,6.05,i==0?a:-a);
            r.model("act");
            pose.popPose();
        }
        // The rotor is public for the twenty ticks after a successful cut.
        // The blank sheet never shows a book cover, title or contents.
        if (!local || !n.moving() || age<0 || age>=20)return;
        if (age<13) {
            pose.pushPose();
            s.move(0,13.01,8);
            s.pivot(Axis.XP,0,0,0,-12*(1-ease(age/4)));
            pose.scale(1,(float)(1-ease((age-3)/10)),1);
            s.move(0,-13.01,-8);
            s.piece("nii_sheet");
            pose.popPose();
        }
        if (age>6 && age<19) {
            pose.pushPose();
            double drop=ease((age-12)/7);
            s.move(0,7.69-3.41*drop,0);
            pose.scale(1,(float)(ease((age-6)/5)*(1-drop)),1);
            s.move(0,-7.69,0);
            s.piece("nii_shreds");
            pose.popPose();
        }
    }

    private static final class Travel {
        boolean on;
        int selector;
        double last=-1000,changed=-1000,from;
        double progress(double age,double duration) {
            return from+((on?1:0)-from)*ease(age/duration);
        }
        double sample(double t,boolean live,double in,double out) {
            // A newly visible machine is already in its settled pose. Looking
            // away, loading a chunk or opening a menu cannot trigger the relay.
            if (t<last || t-last>8) {
                changed=t-1000;
                from=live?1:0;
            } else if (on!=live) {
                from=progress(t-changed,on?in:out);
                changed=t;
            }
            on=live;
            last=t;
            return progress(t-changed,on?in:out);
        }
    }

    /** Coordinates relative to the upper block, after applying the old short
     * cabinet transform. A horizontal trace opens before the deflection coils
     * settle. On power loss the phosphor dies away to a single point. */
    static double voltage(Node n,float partial) {
        boolean live=n.display()!=Node.Display.OFF;
        if(!near(n,18))return live?1:0;
        return TRAVEL.computeIfAbsent(n,k->new Travel())
            .sample(n.getLevel().getGameTime()+(double)partial,live,8,6);
    }
    static float core(Node n,float partial,PoseStack pose,MultiBufferSource buf,int light,int overlay,double power) {
        double t=n.getLevel().getGameTime()+(double)partial;
        boolean close=near(n,14);
        Stage s=new Stage(n,pose,buf,light,overlay,t);
        double contact=ease((power-.03)/.21);
        if (near(n,24)) {
            pose.pushPose();
            s.move(0,(contact-1)*.39,0);
            s.piece("nii_relay");
            pose.popPose();
        }
        double height=ease((power-.41)/.59);
        if (power>.02) {
            double width=ease((power-.08)/.37);
            pose.pushPose();
            if (power<1) {
                s.move(10.505,7.24,0);
                pose.scale((float)(.029+.971*width),(float)Math.max(.012,height),1);
                s.move(-10.505,-7.24,0);
            }
            if (height>0) {
                String raster=switch(n.display()) {
                    case DAMAGED -> "nii_broken";
                    case ALARM -> "nii_alert";
                    default -> "nii_chart";
                };
                s.piece(raster,LIGHT);
            }
            pose.popPose();
            if (height<.45) {
                pose.pushPose();
                s.move(10.505,7.24,0);
                pose.scale((float)(.029+.971*width),1,1);
                s.move(-10.505,-7.24,0);
                s.piece("nii_trace",LIGHT);
                pose.popPose();
            }
        }
        double angle=switch(n.display()) {
            case DAMAGED -> -61;
            case ALARM -> close?49+8*Math.sin(t*.57):49;
            default -> 8;
        };
        return (float)(-72+(angle+72)*ease((power-.14)/.81));
    }

    /** The gauge has exactly the same ten steps as PowerCircuit.show. No
     * reading is inferred from the fuel, the rotor angle or the warm latch. */
    static void engine(PowerRenderer.Draw r,double t,float rotation,float speed,float gauge) {
        var n=r.n();
        boolean turbo=n.type()==PowerType.TURBO;
        var pose=r.pose();
        pose.pushPose();
        r.pivot(25,8.58,rotation);
        r.model("rotor");
        pose.popPose();
        r.linkage(rotation,7,8.58,2.06,6.1);
        boolean close=near(n,12);
        var s=new Stage(n,pose,r.buffer(),r.light(),r.overlay(),t);
        double slide=0,rebound=0;
        if (close) {
            var q=TRAVEL.computeIfAbsent(n,k->new Travel());
            slide=q.sample(t,n.moving(),85,13);
            double age=t-q.changed;
            if (turbo && !n.moving() && age>=4 && age<14) {
                double d=(age-4)/10;
                rebound=-9*Math.sin(d*Math.PI*2)*(1-d);
            }
        }
        pose.pushPose();
        if (close && speed>.005) {
            double cycle=Math.toRadians(rotation)*2;
            s.move(.044*Math.cos(cycle)*speed,.092*Math.sin(cycle)*speed,0);
        }
        r.model("act");
        if (close && !turbo) {
            // The ring remains on the tray. Its right edge meets the bolt at 13.57.
            s.move(1.95*slide,0,0);
            s.piece("nii_washer");
        }
        pose.popPose();
        if (near(n,26)) {
            pose.pushPose();
            s.pivot(Axis.ZP,turbo?17.53:17.68,turbo?12.24:11.13,0,-72+144*gauge+rebound);
            s.piece(turbo?"nii_turbo_dial":"nii_load");
            pose.popPose();
        }
        if (n.moving())r.model("fire",LightTexture.pack(15,12));
    }
}
