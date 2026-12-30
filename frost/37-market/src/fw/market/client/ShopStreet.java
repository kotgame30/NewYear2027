package fw.market.client;

import fw.market.ServicePoint;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.math.Axis;
import fw.market.SiteFrame;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import static java.lang.Math.*;
import static fw.market.client.Workshop.pulse;

/** North-settlement fittings. All coordinates here are relative to the frame,
 * including the camera and lighting sample. The actual work blocks, collisions
 * and residents belong to the server. Fittings have neither entities nor drops. */
@EventBusSubscriber(modid="frostmarket",value=Dist.CLIENT)
public final class ShopStreet {
    private static final MultiBufferSource.BufferSource draw=MultiBufferSource.immediate(new ByteBufferBuilder(262144));
    private static final WorkRenderer painter=new WorkRenderer();
    private static final SignNeedle needle=new SignNeedle(painter);
    private static final CrossingDisplay flags=new CrossingDisplay(painter);
    private static final Mill mill=new Mill(painter);
    private static final Attic attic=new Attic(painter);
    private static final BoilerFurniture boiler=new BoilerFurniture(painter);
    private static final PostFurniture post=new PostFurniture(painter);
    private static final PierFurniture pier=new PierFurniture(painter);
    private static final ArchiveFurniture archive=new ArchiveFurniture(painter);
    @SubscribeEvent public static void street(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;
        var mc=Minecraft.getInstance();var world=mc.level;
        if(world==null||world.dimension()!=Level.OVERWORLD)return;
        Vec3 camera=e.getCamera().getPosition();
        var sight=mc.screen==null&&mc.player!=null&&!mc.player.isSpectator()&&
            mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit&&
            hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK?hit.getBlockPos():null;
        var block=sight==null?null:world.getBlockState(sight);
        // Server time updates may turn world.getGameTime() backwards after
        // a slow chunk load. The hand approaching a handle is local motion.
        double touchClock=mc.player==null?0:mc.player.tickCount+(double)e.getPartialTick().getGameTimeDeltaPartialTick(false);
        boolean dirty=needle.render(e,world,camera,draw);
        for(var f:SiteView.frames()){
            if(!("north1".equals(f.design())||"north-grove".equals(f.design())||"north-dry".equals(f.design())||"north-hoist".equals(f.design())||"north-loom".equals(f.design())||"north-archive".equals(f.design()))||!SiteView.loaded(world,f.anchor()))continue;
            Fittings art=switch(f.id()){
                case "beaver"->mill;
                case "sable"->attic;
                case "crow"->archive;
                case "yeti"->boiler;
                case "walrus"->pier;
                case "grinch"->post;
                default->null;
            };
            if(art==null)continue;
            var a=f.anchor();
            if(camera.distanceToSqr(a.getX()+.5,a.getY()+3,a.getZ()+.5)>84*84)continue;
            if(!e.getFrustum().isVisible(new AABB(a).inflate(19,21,19)))continue;
            var local=f.source(camera).subtract(Vec3.atLowerCornerOf(f.origin()));
            var stack=e.getPoseStack();
            stack.pushPose();
            stack.translate(a.getX()+.5-camera.x,a.getY()-camera.y,a.getZ()+.5-camera.z);
            stack.mulPose(Axis.YP.rotationDegrees(-f.degrees()));
            stack.translate(-.5,0,-.5);
            painter.begin(stack,draw,0,false);
            painter.mesh.eye(local.x,local.y,local.z);
            art.place=f;art.level=world;
            art.now=world.getGameTime()+e.getPartialTick().getGameTimeDeltaPartialTick(false);
            var point=sight==null?ServicePoint.NONE:ServicePoint.at(f,sight,block);
            art.touch(point,touchClock);
            art.sculpt();
            if(CrossingDisplay.active(f,world.getGameTime())){
                flags.place=f;flags.level=world;flags.now=art.now;
                flags.touch(point,touchClock);
                flags.sculpt();
                flags.place=null;flags.level=null;
            }
            art.place=null;art.level=null;
            painter.finish();stack.popPose();dirty=true;
        }
        if(dirty)draw.endBatch();
    }

    abstract static class Fittings extends Carving {
        static final int CREAM=0xfde5b1,INKBLUE=0x203346,CHERRY=0x87333a,JADE=0x28514e,
            SNOW=0xe6edf2,PINE=0x673c28,EBONY=0x33231e,BRONZE=0x8e552c,GOLD=0xf2bc59;
        SiteFrame place;Level level;double now;
        // A damped take-up, in game ticks. Moving between the two cells of
        // a single worktop does not restart the action. No timers in wall time.
        private final double[] pull=new double[ServicePoint.values().length];
        private double sampled=-1;
        private long revision=Long.MIN_VALUE;
        final double aim(ServicePoint point){return Workshop.step(pull[point.ordinal()]);}
        final void touch(ServicePoint point,double clock){
            double dt=clock-sampled;
            if(revision!=place.revision()||dt< -1||dt>20){
                java.util.Arrays.fill(pull,0);
                revision=place.revision();dt=0;
            }
            if(dt<0)return;
            sampled=clock;
            dt=min(dt,3); // Retain travel at low frame rates without snapping after lag.
            for(int i=1;i<pull.length;i++)
                pull[i]=i==point.ordinal()?min(1,pull[i]+dt/5.5):max(0,pull[i]-dt/7);
        }
        // The glint belongs to a metal contact. It never renders through blocks.
        void catchLight(double x,double y,double z,double size,double lift){
            if(lift<.04||!close)return;
            finish(METAL);m.glow(true);
            double r=size*(.87+.13*sin(now*.18))*lift;
            pin(x,y,z,r,.13,0xffedb5);
            b(x,y,z+.055,r*.53,r*3.13,.14,0xffefce);
            b(x,y,z+.057,r*2.83,r*.46,.15,0xffefce);
            m.glow(false);
        }
        // Carving.sculpt has already converted the eye from blocks to pixels.
        boolean within(int blocks){return m.near(blocks*16.0);}
        Fittings(WorkRenderer renderer){super(renderer);}
        void at(double x,double y,double z,int yaw){
            var cell=BlockPos.containing(place.local(x,y,z));
            int lum=LevelRenderer.getLightColor(level,cell);
            paint.light=LightTexture.pack(max(9,LightTexture.block(lum)),LightTexture.sky(lum));
            finish(METAL);pivot(x*16,y*16,z*16,0,yaw,0);
        }
        // A single pane per opening. The depth test still hides its contents
        // behind walls, the collision comes from the actual barrier volume.
        void glass(double x,double y,double z,double w,double h){
            finish(PLAIN);paint.sheet(true);
            m.quad(x,y,z,x+w,y,z,x+w,y+h,z,x,y+h,z,0x2147a7b3);
            double u=x+.04*w,v=y+.59*h;
            m.quad(u,v,z+.01,u+1.6,v,z+.01,u+1.6+w*.18,v+.36*h,z+.01,u+.18*w,v+.36*h,z+.01,0x4ca9e3ea);
            m.quad(u+3,v,z+.01,u+3.5,v,z+.01,u+3.5+w*.18,v+.36*h,z+.01,u+3+.18*w,v+.36*h,z+.01,0x5fa9e3ea);
            paint.sheet(false);
        }
        void rim(double x,double y,double z,double w,double h,double thickness,int c){
            for(int d=-1;d<=1;d+=2){
                b(x+d*w*.5,y,z,thickness,h,thickness,c);
                b(x,y+d*h*.5,z,w+thickness,thickness,thickness,c);
            }
        }
        void readingLight(double x,double y,double z,double r){
            pivot(x,y,z,-90,0,0);
            finish(METAL);pin(0,0,0,r,.63,BRONZE);
            pin(0,0,1.05,r*.77,1.53,JADE);
            pin(0,0,2.4,r*.56,1.52,BRONZE);
            m.glow(true);
            pin(0,0,-.55,r*.74,.53,0xffd98b);pin(0,0,-.97,r*.38,.86,0xffe6aa);
            m.glow(false);end();
        }
        void washer(double x,double y,double z,double r,double width,double d,int c,int sides){
            pivot(x,y,z,0,0,0);
            double piece=2*tan(PI/sides)*(r-width*.5)+.07;
            for(int i=0;i<sides;i++){b(0,r-width*.5,0,piece,width,d,c);m.rz(360./sides);}
            end();
        }
        void lamp(double x,double y,double z,double r){
            pin(x,y,z,r,.85,BRONZE);m.glow(true);
            pin(x,y,z+.45,r*.69,.42,0xffcb70);
            pin(x,y,z+.69,r*.4,.14,0xffedb5);m.glow(false);
        }
        void band(double x,double y,double z,double len,int bg){
            b(x,y,z,len,2,1.4,bg);b(x,y+.67,z+.74,len,.21,.24,LIGHT);
            for(double i=x-len*.5+1;i<=x+len*.5-.8;i+=3.5)stud(i,y-.22,z+.8,.33);
        }
        void arrow(double x,double y,double z,double angle,int ink){
            pivot(x,y,z,0,0,angle);
            b(0,0,0,7,1.05,.5,ink);
            bar(1.7,-2.16,0,4,.02,0,1.04,.47,ink);
            bar(1.7,2.16,0,4,-.02,0,1.04,.47,ink);
            end();
        }
    }

    static final class Mill extends Fittings {
        Mill(WorkRenderer renderer){super(renderer);}
        // The huge slow fan is part of the building, not a second machine
        // players can harvest. Both banks use the same axle and shutter beat.
        void bank(){
            double rev=(now%560)*360./560;
            boolean body=mid;mid=within(33);
            for(int side=-1;side<=1;side+=2){
                int yaw=side*90;
                double x=.5+11.57*side;
                at(x,1.53,-10.5,yaw);
                finish(METAL);
                m.cyl(0,0,.81,21.03,1.02,16,BLACK);
                washer(0,0,1.56,22.26,3.83,1.7,JADE,16);
                washer(0,0,2.51,20.47,.84,.83,COPPER,16);
                pivot(0,0,2.65,0,0,side*rev);
                for(int i=0;i<6;i++){
                    pivot(0,3.71,0,-12,0,-12);
                    plate(0,6.51,-.14,6.27,13.4,1.44,.69,0x697b7a);
                    if(mid)b(-2.61,6.63,.67,.67,11.02,.37,EDGE);
                    end();m.rz(60);
                }
                pin(0,0,1,5.51,3.84,BRONZE);
                pin(0,0,3.17,3.78,1.51,JADE);
                end();
                if(mid){
                    for(int i=0;i<12;i++){
                        bar(0,0,6.34,0,20.64,4.82,.81,.82,IRON);
                        stud(0,21.1,3.02,.92);m.rz(30);
                    }
                    washer(0,0,5.76,13.84,.77,.71,IRON,16);
                }
                pin(0,0,6.57,3.12,.62,GOLD);pin(0,0,6.97,2.42,.62,EBONY);
                lamp(0,0,7.36,1.43);
                end();
                if(within(48)){
                    // Freight-door shoes, furnace vents, a recessed pipe run
                    // and paired maintenance valves. Clear the common footpath.
                    for(int j=0;j<4;j++)if(j!=1){
                        double z=-14.5+4*j;
                        at(x,1.42,z,yaw);
                        b(0,0,.54,46,22,.86,EBONY);
                        rim(0,0,1.35,45.55,20.65,1.82,BRONZE);
                        b(0,0,1.46,42,18,.91,0x753a24);
                        double lift=11+4*wave(now,j*61,242);
                        for(int i=-2;i<=2;i++){
                            pivot(0,i*3.48,2.55,-lift,0,0);
                            m.glow(true);
                            b(0,.15,0,j==2?38:14.8,2.6,.59,j==2?0xf9ac4b:0xfecc81);
                            m.glow(false);
                            b(0,1.33,.81,42,1.53,2.16,IRON);
                            if(mid)b(0,1.29,1.95,39,.32,.17,0x5e6765);
                            end();
                        }
                        if(mid){
                            for(int d=-1;d<=1;d+=2){
                                b(9.3*d,.49,3.97,1.07,18.55,1.41,IRON);
                                for(int i=-1;i<=1;i++)stud(d*22.48,i*8,2.43,.93);
                                b(d*21,-12.49,4.22,2.8,3.04,7.93,JADE);
                            }
                            pivot(0,-13.82,8.52,0,90,0);
                            pin(0,0,0,2.25,52.07,COPPER);
                            for(int i=-1;i<=1;i+=2){
                                pin(0,0,20.16*i,2.73,2.59,BRONZE);pin(0,0,19.37*i,2.85,.54,LIGHT);
                            }
                            end();
                            if(j==2){
                                b(0,-23.28,7.76,3.82,17.33,4.13,COPPER);
                                pin(0,-24.12,9.76,3.38,4.47,BRASS);
                                washer(0,-24.12,12.76,6.52,1.44,1.71,CHERRY,12);
                                for(int i=0;i<3;i++){
                                    pivot(0,-24.12,12.76,0,0,i*60);b(0,0,0,1.11,11.04,1.22,CHERRY);end();
                                }
                                pin(0,-24.12,13.53,1.28,1.77,GOLD);
                            }
                        }
                        end();
                    }
                }
            }
            // Route of each cable is broken into tangents to a shallow catenary.
            // These are two suspended skips on the same closed drive.
            at(-.4,12.92,-4.16,123);
            pin(0,0,0,7.23,3.8,JADE);
            for(int i=-1;i<=1;i+=2){
                b(i*7,-16,0,2,34,2,IRON);
                pin(i*7,0,1.51,3.57,1.44,BRASS);
                double l=112.5;
                for(int j=0;j<7;j++){
                    double a=j/7.,v=(j+1)/7.;
                    bar(i*7,cable(a),l*a,i*7,cable(v),l*v,1.35,1.32,BLACK);
                }
                double t=.5+.36*i*sin(2*PI*(now%475)/475);
                pivot(i*7,cable(t),t*l,0,0,1.18*wave(now,0,91));
                pin(0,0,0,2.13,3.46,BRASS);
                for(int d=-1;d<=1;d+=2)bar(0,0,0,d*4,-6,0,1.09,1.15,IRON);
                plate(0,-9.6,0,10.74,7.35,9.43,1,EBONY);
                b(0,-9.26,0,11.38,4.1,10.06,i==1?JADE:0xa35524);
                if(mid){
                    b(0,-6.11,0,12.1,1.58,10.55,IRON);
                    b(-1.3,-4.89,0,5.4,1.76,6.11,BLACK);
                    b(2.07,-5.24,.69,3.98,1.59,5.54,STEEL);
                }
                end();
            }
            end();
            at(5.52,10.48,-7.91,0);b(0,0,-.8,29,4,3.13,IRON);
            for(int i=-1;i<=1;i+=2){
                pin(i*9,0,3.2,5.7,3.6,JADE);
                pin(i*9,0,5.12,3.51,1.46,BRONZE);
            }
            end();
            // The clerestory wraps three sides of the high return station.
            for(int side=-1;side<=1;side++){
                at(5.5+3.54*side,10,-12+(side==0?-3.04:0),side==0?180:side*90);
                rim(0,0,1,79.8,31.9,1.74,EBONY);
                b(0,-.55,1.26,81,1.75,2.02,JADE);
                for(int u=-3;u<=3;u+=2){
                    b(u*8,0,1.42,1.9,31,2.51,IRON);
                    if(mid)stud(u*8,-.4,3.01,.71);
                }
                b(0,-15.51,1.33,83,2,4.51,BRONZE);
                b(0,16.51,1.28,84,2.81,5.72,SNOW);
                end();
            }
            if(within(44))for(int j=0;j<4;j++){
                at(-7+5*j,1.54,-18.04,180);
                rim(0,0,1.01,64,42,3.38,EBONY);
                for(int d=-1;d<=1;d+=2){
                    bar(d*32,-21,1.42,d*14,-4,1.42,3.63,2.93,JADE);
                    b(d*16,15,.53,1.08,17,2.18,IRON);
                    b(d*8,15,.67,1.18,17,2.42,IRON);
                }
                b(0,14.4,1.44,46,2,1.21,COPPER);
                end();
            }
            mid=body;
        }
        private double cable(double u){return -39.06*u-12.72*u*(1-u);}


        @Override void draw(){
            // The sign is a suspended enamel wheel with a level and spanner.
            boolean priorMid=mid;mid=within(48);
            at(.78,4.76,10.43,0);
            b(0,7,-5,50,3,12,IRON);
            for(int i=-1;i<=1;i+=2){
                b(i*18,1,0,1.3,15,1.3,COPPER);
                bar(i*24,8,-9,i*18,-3,0,1.8,1.8,BRONZE);
            }
            plate(0,-3,0,45,11,3,2,BLACK);
            plate(0,-3,1.7,43,9,.7,1.6,JADE);
            for(int i=-1;i<=1;i+=2){
                b(i*17,-3,2.1,7,1.1,.4,LIGHT);lamp(i*18,-3,2.6,1.73);
            }
            cog(0,-3,3,14,0,BRONZE,LIGHT,12);
            m.cyl(0,-3,5.8,9,.72,12,INKBLUE);
            pivot(0,-3,6.52,0,0,-41);
            b(0,-1.7,0,2.6,13,1.1,GOLD);
            b(0,3.8,0,6,2.2,1.13,GOLD);
            for(int side=-1;side<=1;side+=2)b(2.42*side,5.4,0,1.65,4.4,1.07,GOLD);
            pin(0,-6,0,2.2,1.34,GOLD);pin(0,-6,.68,1.1,.21,INK);
            end();end();
            // The crown sheave is visible in silhouette above the street.
            at(-2.5,9.47,4.26,0);
            for(int i=-1;i<=1;i+=2){
                b(19.2*i,-5,-.27,1.3,36,1.3,BLACK);
                b(16*i,0,-1.68,6,5,4,IRON);
                b(i*15,-14.5,0,10,3,4,BRONZE);
                bar(0,0,-1,18*i,-15,-1,2.3,2.5,IRON);
            }
            m.cyl(0,0,1,19.5,2,16,BLACK);
            m.cyl(0,0,2.2,18,.75,16,BRONZE);
            m.cyl(0,0,2.65,16.5,.75,16,JADE);
            double hoist="north-hoist".equals(place.design())?182*sin(2*PI*(now%475)/475):0;
            cog(0,0,4.4,15,18+hoist,0xd18c3c,EDGE,13);
            pin(0,0,10,2.68,.7,IRON);stud(0,0,10.4,1.52);
            end();
            mid=priorMid;
            if("north-hoist".equals(place.design()))bank();
            if(!within(58))return;
            // Broad riveted iron lower truss and board-and-batten valance.
            for(int x=-10;x<=9;x+=1){
                at(x+.5,5.18,10.01,0);
                b(0,0,0,16,4,1.43,JADE);b(0,-2.16,.33,16,.47,1.55,EDGE);
                if(mid){
                    b(7.5,0,.81,.62,3.88,.5,BLACK);
                    stud(5.9,0,1,.49);stud(-6.9,0,1,.49);
                }
                end();
            }
            if(!within(46))return;
            drive();frame();
            if(!mid)return;
            for(int i=0;i<3;i++){
                double x=i==0?-9.4:i==1?-2.5:9.43;
                at(x,1,9.06,0);
                for(double y=0;y<40;y+=32){band(0,y,-.55,16.4,IRON);band(0,y+3,-.55,16.35,BRONZE);}
                lamp(0,25,-.25,1.41);end();
            }
            // Spare wheels lean against the timber bins.
            at(-8.37,1.52,3.53,90);
            pivot(0,0,1,11,0,0);cog(0,0,0,7.7,-9,BRASS,STEEL,13);end();
            cog(8,-3.1,2.46,4.57,16,STEEL,GOLD,8);end();
            at(9.26,1,3.49,-90);
            drum(0,7.4,0,7);drum(14,5,2,4.8);end();
            // Stencil on the player-facing side of the real drive post.
            at(5.5,.52,6.04,0);
            plate(0,0,0,13,10,.88,1.2,IRON);
            plate(0,0,.45,11,8,.35,.8,JADE);
            double engage=aim(ServicePoint.DRIVE);
            cog(-2.35,.76,1,3,13+25*engage,BRASS,CREAM,8);
            cog(2.37,-.76,1,2.44,-17-28.57*engage,EDGE,CREAM,7);
            catchLight(-2.35,.76,2.1,1.08,engage);
            pivot(2.74,2.81,1.42,0,0,0);m.scale(.52,.52,.52);arrow(0,0,0,0,LIGHT);end();
            pivot(-2.74,-2.79,1.42,0,0,0);m.scale(.52,.52,.52);arrow(0,0,0,180,LIGHT);end();
            for(int i=-1;i<=1;i+=2)for(int j=-1;j<=1;j+=2)stud(5*i,j*3.79,.71,.37);
            end();
        }
        void frame(){
            // Cap rails, hoist chains and two ratcheting stair guards.
            for(int side=-1;side<=1;side+=2){
                int z=side<0?-10:8;
                at(z+.5,1.66,10.48,0);
                b(0,0,0,18,2,17,IRON);b(0,5,0,12,10,12,JADE);
                b(0,7.3,0,13,1.5,13,BRASS);b(0,11.4,0,14.4,2.4,13.4,IRON);
                b(0,13,0,12,1.36,11.44,SNOW);
                pin(0,4,6.6,3,.8,BRONZE);lamp(0,4,7,2.2);end();
            }
            for(int i=0;i<4;i++){
                double x=switch(i){case 0->-9.5;case 1->-2.5;case 2->2.5;default->8.5;};
                at(x,0,10.5,0);
                for(int d=-1;d<=1;d+=2){
                    double a=d*6;
                    b(a,-10,32,1.54,16,1.54,IRON);b(a,-.42,16,1.54,21.5,1.54,IRON);
                    bar(a,19,0,a,-3,32,1.88,2.04,BRONZE);
                    bar(a,20,0,a,-2,32,1.15,1.09,LIGHT);
                    pin(a,-2.62,33,1.41,2,BRONZE);
                }
                end();
            }
            for(int i=-1;i<=1;i+=2){
                at(i*7+.5,3.8,2.15,0);
                for(int j=-1;j<=1;j+=2){
                    bar(j*14,7,-4,j*32,-9,-4,2.2,2,BRONZE);
                    b(32*j,-7,-4,3.54,14,3.54,IRON);stud(32*j,-7,-1.85,.99);
                }
                end();
            }
            // Winding drums and marked cable on the working rack.
            at(10.47,.36,11.15,0);
            b(0,0,0,47,3,2,BLACK);
            for(int i=-1;i<=1;i+=2){
                b(i*18,5,0,2.67,22,2.67,BRONZE);
                b(i*18,12,0,4.14,4.13,3.25,IRON);stud(i*18,12,2,1.15);
            }
            band(0,11.59,0,46,BRASS);end();
            at(-10.52,1.43,10.04,0);
            for(int i=0;i<3;i++){
                double u=i==2?0:-16,v=i==1?16:0;
                pin(u,v,0,7,.54,0x96623e);pin(u,v,.44,5.64,.52,0xc28b5b);
                pin(u,v,.78,3.16,.41,0x925332);pin(u,v,1.04,2.37,.37,0xc28b5b);
            }
            end();
        }
        void drum(double x,double y,double z,double r){
            pivot(x,y,z,0,0,0);finish(WOOD);
            for(int k=-1;k<=1;k+=2)m.cyl(0,0,k*r*.74,r,1,10,PINE);
            for(int k=-4;k<=4;k++)pin(0,0,k*r*.15,r*(k%2==0?.79:.81),r*.15,k%2==0?STEEL:IRON);
            pin(0,0,r*.8,r*.52,.8,BRONZE);pin(0,0,r*.89,r*.27,1,INK);
            end();
        }
        void drive(){
            at(-3.5,1.99,4.72,0);
            // Visible gear train. For equal tooth pitch, 12:8:10, the two
            // outside wheels turn together and the idler turns the other way.
            double angle=-(now%7200)*.5;
            plate(0,2,-9.6,47.6,36,2,1.45,INKBLUE);
            plate(0,2,-8.4,45,34,.59,1.25,JADE);
            for(int i=-1;i<=1;i+=2){
                b(23*i,4,-3.52,2,40,14,BLACK);
                b(23*i,4,3.59,1.95,39,.63,BRONZE);
                bar(18*i,-15,-6.29,18*i,18,-6.29,1.4,1,BRASS);
                for(int j=0;j<=4;j++)stud(23*i,-13+8*j,4,.63);
                b(0,2+17*i,2,46,2,3,IRON);
            }
            b(0,22,-3.7,48,3,13.8,BRONZE);
            cog(-12.9,1,-2.6,8.7,angle,0xd19a4b,LIGHT,12);
            cog(0,1,-2.6,5.8,-1.5*angle+22.5,EDGE,LIGHT,8);
            cog(11.57,1,-2.6,7.25,1.2*angle+9,0xd68038,EDGE,10);
            arrow(-12.9,12.41,-5,0,LIGHT);arrow(0,10.6,-5,180,LIGHT);arrow(11.57,12.41,-5,0,LIGHT);
            for(int i=-1;i<=1;i+=2)lamp(i*19.56,15.2,3.23,1.3);
            // Recessed front, sight glass and two diagonal highlights.
            b(0,-12.1,2,43.3,1.16,1.3,BRONZE);
            glass(-22,-15,3.54,44,34);
            end();
        }
    }

    static final class Attic extends Fittings {
        Attic(WorkRenderer renderer){super(renderer);}
        @Override void draw(){
            // The highest window is a glazed coat button. The stitches continue
            // along the woodwork and reappear on the keeper's pattern book.
            at(2.5,6.62,6.56,0);
            b(0,0,-6,25,24,12,EBONY);
            m.cyl(0,0,0,20,1.44,16,EBONY);
            m.cyl(0,0,1,18.55,1.33,16,BRONZE);
            m.cyl(0,0,1.94,15,1.14,16,CHERRY);
            washer(0,0,2.52,13.21,1.14,.43,GOLD,16);
            pivot(0,0,2.62,0,0,14);
            for(int i=-1;i<=1;i+=2)for(int j=-1;j<=1;j+=2){
                pin(i*4.3,j*4.3,0,4,.93,EBONY);
                lamp(i*4.3,j*4.3,.51,3.54);
            }
            bar(-4.3,-4.3,1.51,4.3,4.3,1.51,1.27,1.44,CREAM);
            bar(-4.3,4.3,1.56,4.3,-4.3,2.25,1.27,1.44,CREAM);end();
            bar(-19,7,3,0,28,3,2.9,1.7,SNOW);
            bar(0,28,3,19,7,3,2.9,1.7,SNOW);
            end();
            at(1,3.05,7.1,0);
            awning();end();
            at(-2.51,3.37,7.07,0);
            // Old shop sign, blades taller than the display window.
            band(0,0,0,40,CHERRY);b(0,-3.39,0,42,5.3,2.33,INKBLUE);
            band(0,-6.43,0,40,CHERRY);
            for(int i=-1;i<=1;i+=2){
                pivot(0,-3.36,2.11+i*.5,0,0,i*14);
                washer(-15,0,0,3.1,1.08,1.19,GOLD,8);
                b(-7,0,0,10,1.44,1,GOLD);
                b(4,0,0,13,1.7,1.09,CREAM);
                b(12,0,0,4,1.15,1,GOLD);
                end();
            }
            lamp(0,-3.4,2.28,1.6);end();
            if(within(38))window();
            if(!mid)return;
            salon();
            at(-3.48,0,.03,90);machine();end();
            at(4.44,1,-1.03,-90);hanger();end();
            // The sewing pattern formerly hung on the short wall of v1.
            at(-1.4,2,-3.989,0);finish(WOOD);
            b(0,0,0,27,23,1,PINE);b(3.21,0,7.45,12,14,14.58,EBONY);b(3.21,0,14.69,12.41,14.41,.4,BRONZE);
            for(int i=-1;i<=1;i+=2)b(0,10.8*i,.73,28,1.17,1.31,BRONZE);
            end();
        }
        void salon(){
            // A real flue from the stove elbow to the chimney, with brass collars.
            at(3.76,1,2.33,-90);
            finish(METAL);
            b(0,12,0,4.77,27,4.77,BLACK);
            for(int i=0;i<3;i++){
                b(0,4+i*8,0,5.28,.9,5.28,STEEL);
                stud(0,4+i*8,2.76,.41);
            }
            bar(0,23,0,2.7,27,4.06,5.4,5.31,IRON);
            b(2.7,29,4.06,5.31,7,5.33,IRON);
            b(2.7,31.11,4.06,10,1.83,10,BRONZE);
            end();
            at(-3.52,2.32,0,90);
            bar(-1,-1,-5,-9,-1,-5,1,1,IRON);
            bar(-9,-1,-5,-9,-1,6,1,1,IRON);
            bar(-9,-1,6,-9,-6,6,.58,.58,BRONZE);
            b(0,0,-6,3.2,2.18,1.18,BRONZE);stud(0,0,-5.27,.63);
            readingLight(-9,-9,6,3.17);end();
            at(4.44,2.9,-1.05,-90);
            for(int i=-1;i<=1;i+=2){
                b(i*17,3.75,-1.64,.66,9,.66,BRONZE);
                readingLight(i*17,-2.71,-1.64,2.89);
            }
            end();
            at(1,2.52,4.25,0);
            // Engraved transom over the two independent doors.
            b(0,0,0,32,15.92,1.33,EBONY);
            rim(0,0,.92,30,13,.83,BRONZE);
            for(int i=-2;i<=2;i++){
                pivot(i*5.52,0,.84,0,0,45);
                m.glow(true);b(0,0,0,3.54,3.54,.41,0xffd692);m.glow(false);end();
            }
            end();
        }
        void window(){
            // Inlaid stepped plinth behind a single sheet of glass. It is low
            // enough to see the hem from the path, a block below the shop floor.
            at(-2.5,0,4.6,0);finish(WOOD);
            b(0,2.5,0,48,5,14.1,EBONY);
            band(0,3.2,7.1,48,BRONZE);
            finish(TWILL);
            for(int i=-10;i<=10;i++)b(i*2.23,22,-9.6,2.25,44,i%2==0?1.57:1, i%2==0?0x2d3e51:INKBLUE);
            b(0,44.3,-1,47.9,1.3,16,BRONZE);
            for(int i=-1;i<=1;i+=2)readingLight(i*13.4,40,1.2,3.24);
            pivot(0,5,0,0,0,0);dummy();end();
            end();
            at(-2.5,0,6.02,0);
            finish(WOOD);
            b(0,1.56,0,48,3.1,4,EBONY);
            b(0,3.31,0,47,.88,4.65,SNOW);
            b(-12,4.23,0,19,1,4,SNOW);
            for(int i=-1;i<=1;i+=2)b(i*23.51,23,0,1.28,46,1.38,BRONZE);
            band(0,44,0,46,INKBLUE);
            glass(-23,3,-.67,46,41);
            end();
        }
        void awning(){
            finish(TWILL);
            for(int k=-4;k<=4;k++){
                pivot(k*6,0,0,0,0,0);
                int tone=k%2==0?CHERRY:0xc27252;
                pivot(0,3.25,-8.6,22,0,0);
                b(0,0,0,6.04,1.9,21,tone);
                b(2.41,.84,0,.34,.47,21,CREAM);
                end();
                double t=(now+31)%537;
                double pull=pulse(t,0,7,30,44);
                double air=(level.isRaining()?1.37:1)*(2.2*wave(now,k*2,76)+pull*(12+6*wave(t,-k,11)));
                pivot(0,0,1.18,-air,0,0);
                plate(0,-3.3,0,6,6.2,1.45,1.22,tone);
                b(0,-5.24,.89,4,.67,.24,GOLD);end();
                end();
            }
            finish(METAL);
            for(int i=-1;i<=1;i+=2){
                bar(25*i,-6,-2,25*i,4,-18,1.4,1.4,IRON);
                pin(25*i,-2,2,.8,1.61,GOLD);
            }
        }
        void spool(double x,double y,double z,double r,double h,int thread){
            pivot(x,y,z,-90,0,0);
            finish(WOOD);pin(0,0,.5,r*1.14,.9,PINE);pin(0,0,h-.43,r*1.14,.86,GOLD);
            pin(0,0,h+.25,r*.41,.71,BRONZE);
            finish(LINEN);pin(0,0,h*.5,r,h-1.6,thread);
            if(close)for(double i=2;i<h-1;i+=1.24)pin(0,0,i,r*1.06,.36,thread);
            end();
        }
        void dummy(){
            finish(WOOD);
            b(0,.71,0,46.6,1.41,12.61,PINE);
            band(0,1.34,6.19,45,BRONZE);
            pivot(-2,1.4,0,0,-12,0);
            plate(0,.72,0,11,1.37,8,.53,EBONY);
            b(0,9,0,1.68,16,1.61,BRONZE);
            b(0,4,0,2.3,3,2.4,GOLD);
            b(0,29,0,3.12,5,3.14,BRONZE);b(0,32,0,2,2,2,GOLD);
            finish(LINEN);plate(0,22,0,9.42,14,6,1.42,CREAM);
            b(0,26,0,12.58,3.2,5.66,CREAM);
            finish(TWILL);plate(0,15,0,12.21,6.25,8,1.52,JADE);
            plate(0,20.8,0,10.55,8.35,7.3,1.01,JADE);
            plate(0,25.31,0,13.41,5.51,6.92,1.04,JADE);
            b(-.56,20.05,3.73,.69,15,.36,0x1b3434);
            for(int i=-1;i<=1;i+=2){
                bar(i*3.86,28.22,3.7,0,23,3.85,1.62,1.2,0x508781);
                bar(i*6.6,26,0,i*8,21,0,3.2,5.41,JADE);
                b(i*3.52,17.28,4.23,3.42,1.2,.51,BRONZE);
            }
            for(int k=0;k<4;k++)stud(.28,21.58-k*2.33,4.12,.51);
            finish(WOOL);
            b(0,28.6,0,8.5,1.8,7.15,CHERRY);b(-2,23.36,4.52,2.22,11,1,RED);
            b(-2,18.5,5.04,2.26,.68,.24,GOLD);
            end();
            spool(14,1.4,-2,3.8,12,CHERRY);spool(9,1.4,2.6,2.04,7,GOLD);
            spool(-15,1.4,0,3.22,9,0x5685ad);
        }
        void machine(){
            for(int side=-1;side<=1;side+=2){
                int x=side*10;
                bar(x,1,5,x,15,0,1.56,2,BLACK);
                bar(x,1,-5,x,15,0,1.56,2,BLACK);
                b(x,.67,0,2,1.37,12,IRON);
                b(x,11.21,0,1.91,1.32,8,BRONZE);
            }
            b(0,3.7,0,23,1,1,BRONZE);
            double reach=aim(ServicePoint.COUNTER);
            pivot(0,3.7,1,17-10*reach,0,0);
            b(0,0,0,11,1,7,IRON);
            for(int i=-2;i<=2;i++)b(i*2,.64,0,1,.41,6,BLACK);end();
            finish(WOOD);plate(0,15,0,29,2.72,14,.67,PINE);
            band(0,15.2,7,29,BRONZE);
            finish(LINEN);
            b(-6,16.58,3,7,.37,11.5,CHERRY);b(-6,12.66,8.59,7.1,8,.49,CHERRY);
            seam(-9,9.48,8.86,.97,0,7,GOLD);
            finish(METAL);plate(2,17,0,16,1.13,7,.45,IRON);
            plate(6,21,0,5.28,7.96,5.6,1,BLACK);plate(.5,24.38,0,15.39,4.13,4.5,1.2,BLACK);
            plate(-5.4,23.53,0,3.24,6.5,3.66,1.1,BLACK);
            b(0,24,2.34,12,.56,.33,GOLD);
            double rise=1.1*(1-cos(reach*1.6));
            b(-5.39,18.87+rise,.52,.49,4,.42,EDGE);
            b(-5.81,17.49,.45,1.72,.38,1.98,EDGE);
            bar(-5.3,25.52,1.76,3.5,27.28,1.9,.13,.14,CREAM);
            b(7,19,2.79,4.14,.52,.63,BRONZE);lamp(6,22,2.94,.76);
            for(int d=-1;d<=1;d+=2)bar(9.81,23.94,d*3.9,9.81,7.45,d*4.6,.38,.38,BRONZE);
            pivot(9.81,7.45,0,0,90,38*reach);
            washer(0,0,0,4.84,1,1.25,STEEL,12);
            for(int j=0;j<3;j++){b(0,0,0,.62,8.4,.65,BLACK);m.rz(60);}
            pin(0,0,1.07,1,.65,GOLD);end();
            pivot(9.7,23.94,0,0,90,41.43*reach);
            pin(0,0,-.8,1.15,3.81,BRONZE);
            washer(0,0,0,4.44,.99,1.33,IRON,12);
            for(int j=0;j<3;j++){b(0,0,0,.65,7.45,.62,BLACK);m.rz(60);}
            pin(0,0,1.07,1,.65,GOLD);end();
            catchLight(-5.39,17.92+rise,.91,.93,reach);
            spool(3.84,26.36,0,1.25,2.84,CHERRY);
            spool(-11.15,16.36,-1,2.05,5,CREAM);
        }
        void hanger(){
            b(0,27,-4,54,1.43,1.77,BRONZE);
            for(int i=-1;i<=1;i+=2){b(i*24,27,-5.42,3,3,5,IRON);stud(i*24,27,-2.62,.8);}
            finish(WOOD);b(0,14,-7.76,55,28,.66,EBONY);
            for(int i=0;i<3;i++){
                pivot(i*16-15,12+i*1.41,-.42,0,i==1?3:(i-1)*11,0);
                int col=i==0?CHERRY:i==1?0x396453:0x986037;
                finish(HIDE);
                for(int sign=-1;sign<=1;sign+=2)bar(2*sign,5.7,0,0,15-i*1.41,-3.6,.75,1,BRONZE);
                double w=i==1?12:10;
                plate(0,0,0,w,12,6,1.1,col);plate(0,3.43,3.38,w+.46,5.2,1.66,.92,col);
                plate(0,-2.48,3.45,w-2.42,4,1.21,.65,PINE);
                for(int d=-1;d<=1;d+=2){
                    b(d*3,1.22,4.44,.9,6.8,.66,EBONY);
                    b(d*3,.34,4.91,1.48,1.26,.43,GOLD);
                }
                seam(-4,5.38,4.27,1,0,9,CREAM);end();
            }
            for(int k=-2;k<=2;k++)spool(k*8,0,0,2.03+k*.31,4+(k*k%3)*1.24,k<0?CHERRY:k>0?0x32695f:CREAM);
        }
    }
}
