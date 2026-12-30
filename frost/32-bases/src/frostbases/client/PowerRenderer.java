package frostbases.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import frostbases.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import static frostbases.EquipmentSeries.*;
import static frostbases.PowerType.*;

/** The chunk mesh holds the static case. Only the moving mechanisms and readouts are drawn here. */
@EventBusSubscriber(modid = FrostBases.ID, value = Dist.CLIENT)
public final class PowerRenderer implements BlockEntityRenderer<PowerNode> {
    private static final Map<PowerType, Map<EquipmentSeries, Map<String, ModelResourceLocation>>> PARTS =
        new EnumMap<>(PowerType.class);
    private final Map<PowerNode, Motion> animations = new WeakHashMap<>();

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) { InatorRenderer.tick(); ProbeRenderer.tick(); SoleInk.tick(); }
    @SubscribeEvent public static void probeWorld(RenderLevelStageEvent event) { ProbeRenderer.render(event); SoleInk.draw(event); }
    @SubscribeEvent public static void probeHud(RenderGuiEvent.Post event) { ProbeRenderer.hud(event); }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(FrostBases.MACHINE.get(), ctx -> new PowerRenderer());
        PowerNode.onMotorDisplay(EngineSound::watch);
    }
    @SubscribeEvent public static void bake(ModelEvent.ModifyBakingResult event) {
        CoverModel.bake(event); ContactModel.bake(event); LiningModel.bake(event); LeadModel.bake(event);
        InventoryModel.bake(event);
    }
    @SubscribeEvent public static void modelsReady(ModelEvent.BakingCompleted event) { FacingMesh.invalidate(); }
    @SubscribeEvent public static void parts(ModelEvent.RegisterAdditional event) {
        GateRenderer.parts(event);
        InatorRenderer.register(event);
        WorkshopTheatre.register(event);
        ContactModel.register(event);
        LeadModel.register(event);
        TrapRenderer.reload();
        ProbeRenderer.register();
        for (PowerType type : PowerType.values()) {
            if (type == CABLE || type.access()) continue;
            var finishes = new EnumMap<EquipmentSeries, Map<String, ModelResourceLocation>>(EquipmentSeries.class);
            PARTS.put(type, finishes);
            for (var series : EquipmentSeries.values()) {
                var files = new HashMap<String, ModelResourceLocation>();
                finishes.put(series, files);
                var keys = new ArrayList<>(List.of("sign_live","sign_dark","sign_low","sign_off"));
                if (type.engine() || type == LAMP) keys.add("fire");
                if (type==LAMP)keys.add("alarm");
                if (type.engine()) keys.addAll(List.of("rotor","starter","mark_on","mark_off","flap","briquette","ember0","ember1","ember2","grate"));
                if (type.engine()) keys.addAll(List.of("rod","piston","heel","counter","fob","drive"));
                if (type.storage()) keys.addAll(List.of("current_in","current_out"));
                if (type.storage() || type==SOLAR || type==WIND) keys.addAll(List.of("rocker","mark_on","mark_off"));
                if (type != LAMP && (type != DISTRIBUTOR || series == PHINEAS)) keys.add("act");
                if (type == NOTICES) for(int i=1;i<=3;i++)keys.add("count"+i);
                if(type.portable())keys.addAll(List.of("count1","count2","count3","count4"));
                if(type.camera())keys.addAll(List.of("mount_wall","mount_floor","mount_ceiling","mount_plate"));
            if (type==CHARGER) keys.addAll(List.of("count1","count2"));
                if (type==FABRICATOR) keys.addAll(List.of("count1","count2","count3","count4","count5"));
                if (type==LAST_SEAL || type==DISPATCH || type==TRIP) keys.add("count1");
                if (type==LAST_SEAL) keys.addAll(List.of("safety","breaker","seconds1","seconds2","seconds3","seconds4","seconds5"));
                if (type==DIFFUSER) keys.add("buoy");
                if(type==BELL)keys.addAll(List.of("cam","wheel","pull"));
                if(type==HORN)keys.add("striker");
                if (type == DIFFUSER) {keys.add("tap");for(int i=1;i<=4;i++)keys.add("count"+i);}
                if (type == WIND) keys.add("tower");
                if (type == CALL) for (int i=1;i<=4;i++) keys.add("count"+i);
                if (type == INLET) keys.addAll(List.of("selector","knife","to_grid","to_motor"));
                if (type == METER) keys.addAll(List.of("red","green","passive"));
                if (type.storage() || type == METER || type == CRANK) for (int i = 1; i <= 10; i++) keys.add("bars"+i);
                if (type == DISTRIBUTOR) for (int i = 0; i < 3; i++) {
                    keys.add("lever"+i);
                    keys.add("pilot"+i);
                }
                if(IronRenderer.handles(type)){keys.clear();IronRenderer.keys(type,series,keys);}
                if(type.air()){keys.clear();AirRenderer.keys(type,series,keys);}
                if(type.hydraulic()){keys.clear();WetBench.keys(type,series,keys);}
                StudioMotion.keys(type,series,keys);
                if(type.trap()){keys.clear();TrapRenderer.keys(type,series,keys);}
                for (String part : keys) {
                    var path = "block/power/" + series.getSerializedName() + "_" + type.id() + "_" + part;
                    var loc = ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(FrostBases.ID, path));
                    files.put(part, loc);
                    event.register(loc);
                }
            }
        }
    }

    /** Mechanical settling depends on elapsed client ticks, not the frame rate or extra packets. */
    private static final class Motion {
        float aim, tilt;
        private long mountSample=Long.MIN_VALUE;
        private Direction mount;
        private net.minecraft.world.level.block.state.BlockState mountState;
        Direction bracket(PowerNode n){
            if(n.getLevel()!=Minecraft.getInstance().level)return n.cameraMount();
            long tick=n.getLevel().getGameTime();
            if(tick!=mountSample || n.getBlockState()!=mountState){
                mountSample=tick;
                mountState=n.getBlockState();
                mount=n.cameraMount();
            }
            return mount;
        }
        double last = -1,clampAt=-1;
        float speed, rotation, handle, gauge, setting, flap, current,pressure;
        final float[] branch = new float[3];
        void step(PowerNode n, double t) {
            double elapsed = last < 0 || last > t ? 20 : Math.min(t-last, 20);
            last = t;
            float smooth = 1 - (float)Math.exp(-elapsed * .37);
            float run = n.moving() ? 1f : 0f;
            // Integrate the shaft velocity, not just the end-of-frame sample.
            // A turbo has a heavier flywheel; arming with no load never spins it.
            boolean fly=n.type().engine() || n.type()==WIND || n.type()==CRANK;
            double tau=run>0?(n.type()==TURBO?7:4.7):(n.type()==TURBO?12.4:n.type()==CRANK?4.7:8.8);
            float old=speed;
            speed+=(run-speed)*(fly ? 1f-(float)Math.exp(-elapsed/tau) : smooth);
            double distance=fly?run*elapsed+(old-speed)*tau:elapsed*speed;
            if(run==0 && speed<.001f)speed=0;
            // The starter has two hard stops. Settle before Minecraft accepts
            // another use so a fast second press can't fall through to the case.
            if (n.type().engine()) {
                pressure+=((n.weightRaised()?1:0)-pressure)*(1-(float)Math.exp(-elapsed*.24));
                float move=(float)(elapsed/3.35);
                handle=n.armed()?Math.min(1,handle+move):Math.max(0,handle-move);
            } else handle += ((n.armed() ? 1 : 0)-handle)*smooth;
            if (n.type().engine()) flap += ((WorkshopAim.feeding(n)?1f:0f)-flap)*smooth;
            setting += (n.tap()-setting)*smooth;
            if (n.type().storage()) current+=((!n.moving()?0:n.outbound()?1:-1)-current)*smooth;
            float reading=n.type()==CALL?(n.moving()?Math.clamp(5-n.segments(),0,4):0):n.segments()/10f;
            gauge += (reading-gauge)*smooth;
            rotation = (float)((rotation + distance * (n.type()==WIND ? .2+.48*gauge : n.type()==TURBO ? 1.24 : 1) * switch (n.series()) {
                case STANDARD -> 18;
                case DESPICABLE -> -26;
                case PHINEAS -> 13;
            }) % 360);
            for (int i = 0; i < 3; i++)
                branch[i] += (((n.contacts() & (1 << i)) != 0 ? 1 : 0)-branch[i])*smooth;
        }
    }
    @Override public int getViewDistance() { return 56; }
    @Override public boolean shouldRender(PowerNode n,net.minecraft.world.phys.Vec3 eye) {
        if(n.getLevel()==null || n.isRemoved())return false;
        // The hose body and the hidden doorway are baked into the chunk.
        // Leave the active vane, a torn hose and moving doors on the normal
        // dynamic path. No block or chunk lookup in the visibility test.
        return switch(n.type()){
            case CABLE -> false;
            case DUCT -> {
                int bits=n.dial();
                yield (bits & (1<<18 | 4))!=0 && n.getBlockPos().closerToCenterThan(eye,(bits&1<<18)!=0?56:25);
            }
            case SECRET -> (GateBlock.open(n.getBlockState()) || GateBlock.damage(n.getBlockState())>0) &&
                    n.getBlockPos().closerToCenterThan(eye,56);
            default -> n.getBlockPos().closerToCenterThan(eye,56);
        };
    }
    private final DisplayBounds<PowerNode> bounds=new DisplayBounds<>(PowerRenderer::envelope);
    @Override public AABB getRenderBoundingBox(PowerNode n){return bounds.forNode(n);}
    private static AABB envelope(PowerNode n){
        var box=new AABB(n.getBlockPos());
        var type=n.type();
        if(type==CABLE)return box;
        if(type==WIND)return box.expandTowards(0,3.2,0).inflate(1.09,.12,1.09);
        if(type==CUT_GATE)return box.expandTowards(0,1,0).inflate(.12);
        if(type==SHOVE){
            var front=n.front();
            return box.expandTowards(1.12*front.getStepX(),1.12*front.getStepY(),1.12*front.getStepZ()).inflate(.10);
        }
        if(type.turret())return box.inflate(.46,.51,.46);
        if(type.air())return box.inflate(.34);
        if(type.door() || type==BATTERY || type==BANK)box=box.expandTowards(0,1,0);
        if(type.wide()){
            var side=n.front().getCounterClockWise();
            box=box.expandTowards(side.getStepX(),0,side.getStepZ());
        }
        // A sliding gate remains visible past its jamb. A recessed
        // instrument's working end can project beyond the host wall.
        if(type.door() && GateBlock.open(n.getBlockState()))return box.inflate(1.05,.14,1.05);
        if(n.lined() && type.insetShift()>0){
            var front=n.front();
            double shift=type.insetShift()/16.;
            box=box.expandTowards(shift*front.getStepX(),shift*front.getStepY(),shift*front.getStepZ());
        }
        // Crew, the print roller, raised beacon, winding handle, camera
        // pan and the moving props use more space than the fixed case.
        if(!type.station() && n.series()==PHINEAS && type!=SECRET)return box.inflate(.48);
        if(type.engine() || type.plant() || type.storage() || type.camera() || type.hydraulic() ||
            type==VIEWER || type==HORN || type==LAST_SEAL || type==DISPATCH || type==CRANK)return box.inflate(.32);
        return box.inflate(.12);
    }

    record Draw(PowerNode n, Map<String, ModelResourceLocation> parts, PoseStack pose,
                        MultiBufferSource buffer, int light, int overlay) {
        void model(String key) { model(key, light); }
        void model(String key, int packed) { tinted(key,packed,1,1,1); }
        void tinted(String key, int packed,float red,float green,float blue) {
            FacingMesh.draw(n,parts.get(key),pose.last(),buffer,packed,overlay,red,green,blue);
        }
        void pivot(double x, double y, float degrees) {
            double u = (n.type().wide() ? 2 : 1) - x/16d;
            pose.translate(u, y/16, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(degrees));
            pose.translate(-u, -y/16, 0);
        }
        void lift(String key,double height) {
            pose.pushPose();
            pose.translate(0,height/16,0);
            model(key);
            pose.popPose();
        }
        void seal(Motion m,double time,int bits,boolean lit) {
            boolean running=lit && (bits>>11&7)==2;
            boolean cartridge=(bits & (1<<22))!=0;
            boolean paused=running && (bits&PowerNode.SEAL_PAUSED)!=0;
            double dt=time-m.last;
            boolean first=m.last<0 || dt<0 || dt>9;
            float ease=first?1:1-(float)Math.exp(-.6*dt);
            m.last=time;
            // Return the breaker before lowering its cover. An observer arriving
            // mid-cycle immediately sees the two published mechanical positions.
            m.aim+=((lit || m.tilt>.06f ? 1:0)-m.aim)*ease;
            m.tilt+=((running && m.aim>.9f ? 1:0)-m.tilt)*ease;
            m.setting+=((cartridge?1:0)-m.setting)*ease;
            if (cartridge) {
                pose.pushPose();
                pose.translate(0,0,(m.setting-1)*.134);
                model("count1");
                pose.popPose();
            }
            lift("safety",2.24*m.aim);
            if(running)lift("armed_text",2.24*m.aim);
            pose.pushPose();
            pivot(8,6.51,m.tilt*77);
            model("breaker");
            pose.popPose();
            int seconds=bits>>14&31;
            boolean turning=lit && !paused;
            if(running && seconds>0)model("seconds"+Math.min(5,seconds),paused?light:LightTexture.FULL_BRIGHT);
            if(paused)model("paused",LightTexture.FULL_BRIGHT);
            if(turning){
                int duration=!running?9:seconds>12?6:seconds>5?4:2;
                model(((int)time/duration&1)==0?"notice_a":"notice_b",LightTexture.FULL_BRIGHT);
                if(!first)m.rotation=(m.rotation+(float)(dt*(running?8.55:4.5)))%360;
            }else if(!paused){
                // Park by the shortest arc only after the actual run stops.
                m.rotation=net.minecraft.util.Mth.wrapDegrees(m.rotation)*(1-ease);
                if(Math.abs(m.rotation)<.02)m.rotation=0;
            }
            if(lit || m.rotation!=0){
                pose.translate(.5,8.25/16,.5);
                pose.mulPose(Axis.YP.rotationDegrees(m.rotation));
                pose.translate(-.5,-8.25/16,-.5);
            }
        }
        void feed(Motion m,double time) {
            double age=n.feedAge(time);
            float receipt=age<0 || age>=17?0:(float)Math.min(1,Math.min(age/4,(17-age)/6));
            float swing=Math.max(receipt,m.flap);
            double hingeY=switch(n.series()){case STANDARD->5.32;case DESPICABLE->5.16;case PHINEAS->9.81;};
            double hingeZ=switch(n.series()){case STANDARD->.82;case DESPICABLE->1.23;case PHINEAS->2.54;};
            pose.pushPose();
            pose.translate(0,hingeY/16,(hingeZ-.39)/16);
            pose.mulPose(Axis.XP.rotationDegrees(-64*swing));
            pose.translate(0,-hingeY/16,(.39-hingeZ)/16);
            model("flap");
            // The starter only arms the engine. A glowing grate indicates real
            // generation, including small loads with the lever fully on.
            if (n.moving()) {
                int phase=(int)Math.floor(time*.23+n.getBlockPos().getX()*.57)%4;
                if (phase<0) phase+=4;
                model(phase==0?"ember0":phase==2?"ember2":"ember1",LightTexture.FULL_BRIGHT);
            }
            pose.popPose();
            if (n.moving() && swing>.01f) model("grate",LightTexture.FULL_BRIGHT);
            if (age>=3 && age<12) {
                double d=(age-3)/9;
                pose.pushPose();
                pose.translate(0,(2.25-2.8*d*d)/16,(-3.13+3.99*d)/16);
                model("briquette");
                pose.popPose();
            }
        }
        /** Only a shape index is public. Never render an actual inventory stack or its data. */
        private static final net.minecraft.world.item.ItemStack[] EXAMPLES=new net.minecraft.world.item.ItemStack[4];
        void bench(Motion m,double t){
            pose.pushPose();
            if(n.type()==FABRICATOR){
                int mask=n.displayedTool();
                for(int bit=0;bit<4;bit++)if((mask&1<<bit)!=0)model("count"+(bit+2),bit==3?light:LightTexture.FULL_BRIGHT);
                if(n.moving())m.aim=(float)n.tipCycle(t);
                else if(m.speed<.015)m.aim=0;
                StudioMotion.solder(this,mask,m.aim,Math.min(1,m.speed*1.6f),m.rotation,t);
                pose.popPose();
                return;
            }else if(n.type()==SHREDDER){
                PolarMotion.cut(this,t);
                pose.popPose();
                return;
            }else{
                StudioMotion.dock(this,m.rotation);
                int tool=n.displayedTool();
                // The loose ornament shares the moving jaw, so both need the
                // same time-based interpolation in the world and on the stand.
                float delta=(float)Math.clamp(t-m.clampAt,0,20);
                m.aim+=(tool>0?1-m.aim:-m.aim)*(m.clampAt<0?1:1-(float)Math.exp(-.6*delta));
                m.clampAt=t;
                double jaw=.062*m.aim;
                pose.translate(-jaw,0,0);model("count1");pose.translate(2*jaw,0,0);model("count2");pose.translate(-jaw,0,0);
                if(n.series()!=STANDARD)WorkshopTheatre.charge(this,t,jaw,tool>0);
                if(tool>0){
                    var stack=EXAMPLES[tool];
                    if(stack==null){
                        String id=tool==1?"pack":tool==2?"drill":"finder";
                        EXAMPLES[tool]=stack=new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                            ResourceLocation.fromNamespaceAndPath(FrostBases.ID,id)));
                    }
                    pose.pushPose();
                    // Keep the drill's handle above the bed and its nose between the clamps.
                    // It has a longer silhouette than the square cell or the receiver.
                    float k=tool==2?.39f:tool==3?.44f:.47f;
                    pose.translate(tool==2?.543:.5,tool==2?.649:.641,.434);
                    pose.mulPose(Axis.XP.rotationDegrees(12));
                    pose.scale(k,k,k);
                    Minecraft.getInstance().getItemRenderer().renderStatic(stack,net.minecraft.world.item.ItemDisplayContext.NONE,
                        light,overlay,pose,buffer,n.getLevel(),0);
                    pose.popPose();
                }
                pivot(4,4,70-140*m.gauge);
            }
            model("act");pose.popPose();
        }
        void linkageWeight(Motion m, double time){
            // The release arm and the fob have separate pivots. The chain
            // remains vertical until the stop transfers momentum to it.
            double age=n.releaseAge(time);
            double fraction=m.pressure;
            if(age>=0 && age<22 && !n.weightRaised()){
                double u=Math.max(0,age-4.9);
                fraction=age<4.9?1-Math.pow(age/4.9,2):.135*Math.abs(Math.sin(u*1.1))*Math.exp(-u*.34);
            }
            double angle=-fraction*1.14;
            model("heel");
            pose.pushPose();
            pose.translate(0,12/16.,3.75/16.);
            pose.mulPose(Axis.XP.rotation((float)angle));
            pose.translate(0,-12/16.,-3.75/16.);
            model("counter");
            pose.popPose();
            pose.pushPose();
            double u=age-4.9;
            pose.translate(0,(12-7.06*Math.cos(angle))/16.,(3.75-7.06*Math.sin(angle))/16.);
            if(u>0 && u<29)pose.mulPose(Axis.XP.rotation((float)(.65*Math.sin(u*.75)*Math.exp(-u*.131))));
            pose.translate(0,-4.94/16.,-3.75/16.);
            model("fob");
            pose.popPose();
        }
        // Coupling, cowled fan and spring plunger take their phase from the
        // engine shaft. They coast with it. An armed, unfuelled set stays still.
        void drive(Motion m) {
            pose.pushPose();
            switch (n.series()) {
                case STANDARD -> {
                    pose.translate(0,13.9/16,9.8/16);
                    pose.mulPose(Axis.XP.rotationDegrees(m.rotation));
                    pose.translate(0,-13.9/16,-9.8/16);
                }
                case DESPICABLE -> {
                    pose.translate(8.15/16,0,12.61/16);
                    pose.mulPose(Axis.YP.rotationDegrees(-m.rotation));
                    pose.translate(-8.15/16,0,-12.61/16);
                }
                case PHINEAS -> pose.translate(0,Math.sin(Math.toRadians(m.rotation))*.71*m.speed/16,0);
            }
            model("drive");
            pose.popPose();
        }
        void engine(Motion m, double t) {
            StudioMotion.engine(this,m.rotation,m.speed,m.gauge);
            drive(m);
            linkageWeight(m,t);
            feed(m,t);
            pose.pushPose();
            boolean lab=n.series()==PHINEAS;
            pivot(lab?ControlFace.LAB_X:ControlFace.ENGINE_X,lab?ControlFace.LAB_Y:ControlFace.ENGINE_Y,
                ControlFace.angle(n.series(),m.handle));
            model("starter");
            pose.popPose();
            model(n.armed()?"mark_on":"mark_off",n.armed() && n.face()!=PowerNode.Face.DARK ? LightTexture.FULL_BRIGHT : light);
            if (n.series()==STANDARD) {
                PolarMotion.engine(this,t,m.rotation,m.speed,m.gauge);
                return;
            }
            pose.pushPose();
            switch (n.series()) {
                case DESPICABLE -> pivot(10.47,8.45,m.rotation);
                case PHINEAS -> pivot(11.62,6.35,m.rotation);
            }
            model("rotor");
            pose.popPose();
            switch (n.series()) {
                case DESPICABLE -> linkage(m.rotation,21.53,8.45,1.93,6.36);
                case PHINEAS -> linkage(m.rotation,20.38,6.35,1.38,3);
            }
            pose.pushPose();
            double stroke = Math.sin(m.rotation*Math.PI/90) * m.speed;
            switch (n.series()) {
                case DESPICABLE -> {
                    pose.translate(.72, .53, .5);
                    float swell = (float)((Math.sin(t*.41)+1)*.047*m.speed);
                    pose.scale(1-swell, 1+swell*.68f, 1+swell*.84f);
                    pose.translate(-.72, -.53, -.5);
                }
                case PHINEAS -> pose.translate(0,.026*stroke,0);
            }
            model("act");
            pose.popPose();
            if (n.moving()) {
                int block = n.series()==PHINEAS ? (int)(12+3*Math.sin(t*.67)) : 15;
                model("fire", LightTexture.pack(block, 12));
            }
        }
        /** A fixed-length conrod pinned to the same wheel as the driven animation.
         * The crosshead can travel horizontally only. No independent time base. */
        void linkage(float rotation,double x,double y,double radius,double length) {
            double a=Math.toRadians(rotation);
            double dx=radius*(Math.cos(a)-1),dy=radius*Math.sin(a);
            pose.pushPose();
            pose.translate(dx/16,dy/16,0);
            pivot(32-x-radius,y,(float)Math.toDegrees(Math.asin(-dy/length)));
            model("rod");
            pose.popPose();
            pose.pushPose();
            pose.translate((dx+Math.sqrt(length*length-dy*dy)-length)/16,0,0);
            model("piston");
            pose.popPose();
        }
        void rocker(Motion m) {
            if(n.type().storage())StudioMotion.reserve(this,m.gauge);
            if (n.type().storage() && n.moving() && n.armed()) {
                pose.pushPose();
                pose.translate(0,m.current*.108,0);
                model(n.outbound()?"current_out":"current_in",LightTexture.FULL_BRIGHT);
                pose.popPose();
            }
            pose.pushPose();
            pose.translate((.5-m.handle)*.107,0,0);
            model("rocker");
            pose.popPose();
            model(n.armed()?"mark_on":"mark_off",n.armed() && n.face()!=PowerNode.Face.DARK ? LightTexture.FULL_BRIGHT : light);
        }
        void instrument(Motion m, double t) {
            boolean battery = n.type() == BATTERY;
            if (n.segments() > 0 && n.face() != PowerNode.Face.DARK)
                model("bars"+n.segments(), LightTexture.FULL_BRIGHT);
            pose.pushPose();
            switch (n.series()) {
                case STANDARD -> {
                    if (battery)pose.translate(0,(m.handle-1)*.04,0);
                    else pivot(5.97,10.35,-90+180*m.gauge);
                }
                case DESPICABLE -> {
                    float lift = n.face() == PowerNode.Face.DARK ? -.08f : n.face() == PowerNode.Face.LOW ? -.038f : 0;
                    pose.translate(0,lift+Math.sin(.12*t)*.006*m.speed,0);
                }
                case PHINEAS -> {
                    float wiggle = n.face()==PowerNode.Face.LOW ? (float)Math.sin(t*.84)*5 : 0;
                    float angle = -76f + 152f*m.gauge + wiggle;
                    if (battery) pivot(8,7.64,angle); else pivot(5.83,10.36,angle);
                }
            }
            model("act");
            pose.popPose();
        }
        void auxiliary(Motion m, double t) {
            pose.pushPose();
            if ((n.type().storage() || n.type()==CRANK) && n.segments()>0 && n.armed())
                model("bars"+n.segments(), LightTexture.FULL_BRIGHT);
            switch (n.type()) {
                case WIND -> {
                    pose.translate(0,2,0);
                    model("tower");
                    if (n.series()==STANDARD)PolarMotion.vane(this,t);
                    pose.translate(.5,0,.5);
                    pose.mulPose(Axis.YP.rotationDegrees(m.rotation));
                    pose.scale(2.2f,1,2.2f);
                    pose.translate(-.5,0,-.5);
                }
                case CRANK -> {
                    if(n.series()==PHINEAS)StudioMotion.shaft(this,"eccentric",4.02,11.83,-2*m.rotation);
                    pivot(8,7.3,m.rotation);
                    model("ratchet_ring");
                    if(n.series()==DESPICABLE)
                        new WorkshopTheatre.Stage(n,pose,buffer,light,overlay,t).piece("crank_mark");
                    if (n.series()==STANDARD) {
                        pose.pushPose();
                        // Loose wooden sleeve stays upright on the turning pin.
                        pivot(8,10.99,-m.rotation);
                        new WorkshopTheatre.Stage(n,pose,buffer,light,overlay,t).piece("nii_grip");
                        pose.popPose();
                    }
                }
                case SOLAR -> {
                    pose.translate(.5,.75,.5);
                    float tilt = (n.series()==PHINEAS ? 1 : -1)*(1-m.gauge)*11;
                    pose.mulPose(Axis.XP.rotationDegrees(tilt));
                    pose.translate(-.5,-.75,-.5);
                }
                case CELL, BANK -> {
                    if (n.series()==PHINEAS) pivot(n.type()==CELL ? 8 : 16,n.type()==CELL ? 8.5 : 22,-72+144*m.gauge);
                    else if (n.series()==DESPICABLE) pose.translate(0,-.066*(1-m.handle)+Math.sin(t*.23)*m.speed*.009,0);
                    else pose.translate(0,(m.handle-1)*.059,0);
                }
                default -> {}
            }
            model("act");
            pose.popPose();
        }
        void inlet(Motion m) {
            if(n.moving() && StudioMotion.near(this,20)){
                int phase=Math.floorMod(n.getLevel().getGameTime()/4,3);
                model("flow_"+(n.outbound()?phase:2-phase),LightTexture.FULL_BRIGHT);
            }
            model(n.outbound()?"to_motor":"to_grid",n.armed() && n.face()!=PowerNode.Face.DARK?LightTexture.FULL_BRIGHT:light);
            pose.pushPose();
            pivot(8,9.12,-67+134*m.gauge);
            model("act");
            pose.popPose();
            pose.pushPose();
            pivot(5.36,3.54,-54+36*m.setting);
            model("selector");
            pose.popPose();
            pose.pushPose();
            pose.translate(0,(m.handle-1)*.101,0);
            model("knife");
            pose.popPose();
        }
        void call(Motion m, double t) {
            pose.pushPose();
            pose.translate(0,0,.097*m.speed);
            model("act");
            pose.popPose();
            lift("shuttle",1.33*m.gauge);
            if (n.segments()>=1 && n.segments()<=4 && n.moving()) {
                pose.pushPose();
                if (n.segments()==1) pivot(8,12,(float)Math.sin(t*1.1)*7);
                model("count"+n.segments(),LightTexture.FULL_BRIGHT);
                pose.popPose();
            }
        }
        void breakers(Motion m) {
            if (n.series() == PHINEAS) {
                pose.pushPose();
                pivot(8,7.44,(m.branch[2] - m.branch[0])*55f + (1-m.branch[1])*22f);
                model("act");
                pose.popPose();
            }
            for (int i = 0; i < 3; i++) {
                pose.pushPose();
                float d = 1-m.branch[i];
                switch (n.series()) {
                    case STANDARD -> pose.translate(0,-d*.074,0);
                    case DESPICABLE -> {
                        pose.translate(0,-d*.138,0);
                        pivot(3.41+i*4.59,12.41,(i-1)*7f*m.branch[i]);
                    }
                    case PHINEAS -> pose.translate(0,d*.112,0);
                }
                model("lever"+i);
                pose.popPose();
                if (n.face() != PowerNode.Face.DARK && (n.contacts() & n.connectedBranches() & 1<<i) != 0)
                    model("pilot"+i, LightTexture.FULL_BRIGHT);
                else if (n.series()==STANDARD && (n.connectedBranches() & 1<<i)==0) {
                    pose.pushPose();
                    pose.translate((1-i)*3.65/16,0,0);
                    new WorkshopTheatre.Stage(n,pose,buffer,light,overlay,m.last).piece("nii_contact");
                    pose.popPose();
                }
            }
        }
    }

    @Override public void render(PowerNode n, float partial, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
        if (n.getLevel() == null || n.isRemoved()) return;
        if(!n.type().station()) InatorRenderer.draw(n,partial,pose,buf,light,overlay);
        if (n.type().access()) { GateRenderer.draw(n,partial,pose,buf,light,overlay); return; }
        pose.pushPose();
        pose.translate(.5, .5, .5);
        if (n.front().getAxis().isVertical()) pose.mulPose(Axis.XP.rotationDegrees(n.front() == Direction.UP ? 90 : -90));
        else pose.mulPose(Axis.YP.rotationDegrees(180f - n.front().toYRot()));
        pose.translate(n.type().wide() ? -1.5 : -.5, -.5, -.5-(n.lined()?n.type().insetShift()/16:0));
        Draw r = new Draw(n, PARTS.get(n.type()).get(n.series()), pose, buf, light, overlay);
        if(n.type().trap()){TrapRenderer.draw(r,partial);pose.popPose();return;}
        WorkshopTheatre.power(r,(double)n.getLevel().getGameTime()+partial);
        if(n.type().hydraulic()){
            WetBench.draw(r,(double)n.getLevel().getGameTime()+partial);
            pose.popPose();return;
        }
        if(n.type()==VIEWER && (n.dial() & (1<<22))!=0)PhotoTrayRenderer.draw(r);
        if(n.type().air()){
            AirRenderer.draw(r,(double)n.getLevel().getGameTime()+partial);
            pose.popPose();return;
        }
        if(IronRenderer.handles(n.type())){
            IronRenderer.draw(r,(double)n.getLevel().getGameTime()+partial);
            pose.popPose();return;
        }
        if(n.type().station()) {
            double t=n.getLevel().getGameTime()+partial;
            if(n.type().camera()){
                var mount=animations.computeIfAbsent(n,k->new Motion()).bracket(n);
                if(mount!=null){
                    if(mount==Direction.DOWN)r.model("mount_floor");
                    else if(mount==Direction.UP)r.model("mount_ceiling");
                    else {r.model("mount_plate");r.model("mount_wall");}
                }
            }
            int bits=n.dial();
            boolean lit=(bits&4)!=0;
            boolean bad=(bits&8)!=0;
            boolean tap=n.type()==DIFFUSER && (bits&ControlFace.TAP_OPEN)!=0;
            int offset=Math.floorMod(n.getBlockPos().hashCode(),13);
            boolean conducting=(bits&3)==3;
            String lamp=(bits&1)==0 && !tap?"off":bad?"low":(bits&2)==0?"dark":
                lit && ((int)t+offset)%13<4?"low":"live";
            if(conducting && lit && (n.type()==HORN || n.type()==PATROL)){
            lamp=WarningLens.flash(n.getLevel().getGameTime())?"low":"dark";
        }
        r.model("sign_"+lamp,conducting && !n.type().mechanical()?LightTexture.FULL_BRIGHT:light);
            if(n.type().portable()){
                if((bits&(1<<26))!=0){
                    r.model("count1");
                    if((bits&(1<<27))!=0 && (int)t%40<27)r.model("count3",LightTexture.FULL_BRIGHT);
                }
                if((bits&(1<<28))!=0){
                    r.model("count2");
                    if((bits&(1<<29))!=0 && ((bits&(1<<30))==0 || (int)t%10<5))r.model("count4",LightTexture.FULL_BRIGHT);
                }
            }
            float motion=lit?(float)Math.sin(t*1.25+offset*.47):0;
            switch(n.type()) {
                case NOTICES -> {
                    int notes=(bits>>23)&63;
                    for(int i=1;i<=Math.min(3,notes);i++)r.model("count"+i,light);
                    var m=animations.computeIfAbsent(n,k->new Motion());
                    if(m.last<0 || t<m.last || t-m.last>10)m.clampAt=t-100;
                    else if(lit && m.handle==0)m.clampAt=t;
                    m.handle=lit?1:0;m.last=t;
                    // Stamp the slip once on fastening. A steady stack is still.
                    double stroke=WorkshopTheatre.pulse(t-m.clampAt,.2,3,6,12);
                    pose.translate(0,.026*stroke,.046*stroke);
                }
                case LAST_SEAL -> r.seal(animations.computeIfAbsent(n,k->new Motion()),t,bits,lit);
                case ESCAPE -> {
                    var m=animations.computeIfAbsent(n,k->new Motion());
                    float ease=m.last<0?1:1-(float)Math.exp(-.6*Math.max(0,t-m.last));m.last=t;
                    m.aim+=(ControlFace.handleOffset(lit)-m.aim)*ease;
                    StudioMotion.shaft(r,"return",8,8.32,-m.aim*24);
                    pose.translate(0,m.aim/16,0);
                }
                case DIFFUSER -> {
                    var m=animations.computeIfAbsent(n,k->new Motion());
                    float ease=m.last<0?1:1-(float)Math.exp(-.68*Math.max(0,t-m.last));m.last=t;
                    m.aim+=((tap?90:0)-m.aim)*ease;
                    boolean spraying=lit && (bits>>>11&7)==2;
                    m.pressure+=((bits>>>29)/7f-m.pressure)*ease;
                    m.flap+=((spraying?1:lit?.35f:0)-m.flap)*ease;
                    r.lift("stem",7.19*m.pressure);
                    if((bits&ControlFace.PARTIAL)!=0)r.model("partial",LightTexture.FULL_BRIGHT);
                    pose.pushPose();
                    pose.translate(0,0,-.045*m.flap);
                    r.pivot(10.95,8.2,m.flap*67);
                    r.model("nozzle");
                    pose.popPose();
                    if (n.series()==STANDARD) {
                        m.gauge+=((lit?1:m.pressure)-m.gauge)*ease;
                        PolarMotion.mist(r,t,m.gauge);
                    }
                    pose.pushPose();
                    r.pivot(ControlFace.TAP_X,ControlFace.TAP_Y,m.aim);
                    r.model("tap");
                    pose.popPose();
                    int kind=(bits>>14)&31, servings=(bits>>23)&63;
                    if(kind>0 && kind<=4 && servings>0){
                        pose.pushPose();
                        pose.translate(0,3.55/16,0);
                        pose.scale(1,n.sprayLevel(),1);
                        pose.translate(0,-3.55/16,0);
                        r.model("count"+kind,lit?LightTexture.FULL_BRIGHT:light);
                        pose.popPose();
                        r.lift("buoy",7.96*n.sprayLevel());
                    }
                    r.pivot(10.95f,8.2f,lit?55+motion*11:(bits&(1<<22))!=0?32:(bits&1)!=0?0:-45);
                }
                case SNARE -> {
                    var m=animations.computeIfAbsent(n,k->new Motion());
                    boolean first=m.last<0 || t<m.last || t-m.last>10;
                    float pull=lit?((bits>>>11&7)==2?1:.17f):0;
                    m.handle+=(pull-m.handle)*(first?1:1-(float)Math.exp(-Math.max(0,t-m.last)*(lit?1.27:.54)));
                    m.last=t;
                    StudioMotion.snare(r,m.handle,(bits>>>23&63)>0);
                    pose.popPose();return;
                }
                case SENTRY -> {
                    var m=animations.computeIfAbsent(n,k->new Motion());
                    boolean first=m.last<0 || t<m.last || t-m.last>8;
                    float ease=first?1:1-(float)Math.exp(-.59*Math.max(0,t-m.last));m.last=t;
                    int count=(bits>>>23)&63;
                    boolean flying=lit && (bits>>11&7)==3;
                    boolean aimed=lit && ((bits>>11&7)==1 || flying);
                    if(first)m.clampAt=t-100;
                    else if(flying && m.current==0)m.clampAt=t;
                    m.current=flying?1:0;
                    double age=Math.max(0,t-m.clampAt);
                    // The last snowball belongs to the cup. Feed its successor
                    // from the column only after the spring has returned.
                    boolean loaded=count>0 && !flying && age>5;
                    if(count>(loaded?1:0))r.model("store_a");
                    if(count>(loaded?2:1))r.model("store_b");
                    m.aim+=((aimed?((bits>>14&31)-12)*3:0)-m.aim)*ease;
                    m.tilt+=((aimed?((bits>>19&15)-6)*5:0)-m.tilt)*ease;
                    pose.translate(.5,8.35/16,.493);
                    pose.mulPose(Axis.YP.rotationDegrees(-m.aim));
                    pose.mulPose(Axis.XP.rotationDegrees(-m.tilt));
                    pose.translate(-.5,-8.35/16,-.493);
                    pose.pushPose();
                    double recoil=age<6?Math.min(1,age*2)*(1-age/6)*(1-age/6):0;
                    pose.translate(0,0,(1.33*recoil+(loaded?0:.32))/16);
                    r.model("snow_cup");
                    if(loaded)r.model("snow_load");
                    pose.popPose();
                }
                case SEQUENCER -> {
                    var m=animations.computeIfAbsent(n,k->new Motion());
                    float ease=m.last<0?1:1-(float)Math.exp(-.62*Math.max(0,t-m.last));m.last=t;
                    boolean counting=((bits>>11)&7)==4;
                    m.aim+=((lit?1.31:counting?0:-1.3)-m.aim)*ease;
                    if(conducting)r.model(lit?"relay_2":counting?"relay_1":"relay_0",LightTexture.FULL_BRIGHT);
                    pose.translate(0,m.aim/16,0);
                }
                case MOTH -> r.pivot(8,8.29f,(bits>>7&3)*90+motion*21);
                case DISPATCH -> {
                    if(n.mast())r.model("count1");
                    r.pivot(5.33f,5.99f,lit?40+motion*14:-35);
                }
                case TRIP -> {
                    if((bits&(1<<22))!=0)r.model("count1");
                    var m=animations.computeIfAbsent(n,k->new Motion());
                    float ease=m.last<0?1:1-(float)Math.exp(-.59*Math.max(0,t-m.last));m.last=t;
                    m.aim+=((lit?.054f:0)-m.aim)*ease;
                    pose.translate(0,0,m.aim);
                }
                case BEAM -> {
                    pose.translate(0,0,lit?-.019:.018);
                    if(lit && conducting)r.model("crossed",LightTexture.FULL_BRIGHT);
                }
                case GEOPHONE -> {
                    var m=animations.computeIfAbsent(n,k->new Motion());
                    double elapsed=m.last<0?30:Math.clamp(t-m.last,0,30);m.last=t;
                    if(lit && conducting && m.handle==0)m.clampAt=t;
                    m.handle=lit && conducting?1:0;
                    double age=t-m.clampAt;
                    m.speed+=((lit && conducting?.37f:0)-m.speed)*(1-(float)Math.exp(-elapsed*.36));
                    double ring=m.clampAt<0 || age<0 || age>30?0:.91*Math.exp(-age*.128);
                    double travel=(m.speed+ring)*Math.sin(age*.95);
                    StudioMotion.springs(r,travel);
                    pose.translate(0,travel/16,0);
                }
                case BELL -> {
                    if((bits&(1<<22))!=0){
                        r.model("cam");
                        pose.pushPose();
                        r.pivot(3.55,5.04,n.camAngle(t));
                        r.model("wheel");
                        pose.popPose();
                        pose.pushPose();
                        if((bits&(1<<23))!=0)pose.translate(0,-.076,0);
                        r.model("pull");
                        pose.popPose();
                    }
                    float swing=n.hammerAngle(t);
                    r.pivot(11,2.54,n.series()==STANDARD?Math.min(10,swing):swing);
                }
                case HORN -> {
                    var m=animations.computeIfAbsent(n,k->new Motion());
                    double delta=m.last<0?1:Math.clamp(t-m.last,0,4);m.last=t;
                    if(lit && conducting){
                        long tick=n.getLevel().getGameTime();
                        if(WarningLens.flash(tick))r.model(Math.floorMod(tick,32)<7?"beacon_a":"beacon_b",LightTexture.FULL_BRIGHT);
                    }
                    boolean audible=lit && conducting && (bits&PowerNode.HORN_BEAT)!=0;
                    m.aim+=((audible?1:0)-m.aim)*(1-(float)Math.exp(-.59*delta));
                    float beat=(float)Math.sin((t+offset)*1.07)*m.aim;
                    pose.pushPose();
                    switch(n.series()){
                        case STANDARD -> r.pivot(14.51,7.83,beat*11);
                        case DESPICABLE -> pose.translate(0,beat*.022,0);
                        case PHINEAS -> r.pivot(13.97,8.48,beat*9);
                    }
                    r.model("striker");
                    pose.popPose();
                    pose.translate(0,0,-.019*beat);
                }
                case PATROL -> {
                    StudioMotion.monitor(r,t,conducting,lit);
                    var m=animations.computeIfAbsent(n,k->new Motion());
                    float ease=m.last<0?1:1-(float)Math.exp(-.55*Math.max(0,t-m.last));m.last=t;
                    m.aim+=(((bits&1)==0?-1.03f:lit?3.16f:0)-m.aim)*ease;
                    pose.translate(m.aim/16,0,0);
                }
                case LENS, PERISCOPE -> {
                    var m=animations.computeIfAbsent(n,k->new Motion());
                    float ease=m.last<0?1:1-(float)Math.exp(-.32*Math.max(0,t-m.last));m.last=t;
                    float a=n.type()==PERISCOPE?((bits>>14&31)-4)*15:0;
                    // Slew only to an angle published by the server. A stopped
                    // camera keeps the last view and has no idle scanning motor.
                    m.aim+=(a-m.aim)*ease;m.tilt+=(((bits>>19&15)-1)*12-m.tilt)*ease;
                    pose.translate(.5,9.3/16,6.6/16);
                    pose.mulPose(Axis.YP.rotationDegrees(-m.aim));
                    if(n.type()==PERISCOPE){
                        pose.pushPose();
                        pose.translate(-.5,-9.3/16,-6.6/16);
                        r.model("bearing");
                        pose.popPose();
                    }
                    pose.mulPose(Axis.XP.rotationDegrees(-m.tilt));
                    pose.translate(-.5,-9.3/16,-6.6/16);
                    m.flap+=((conducting?1:0)-m.flap)*ease;
                    StudioMotion.glass(r,m.flap,conducting && lit);
                    if (n.series()==STANDARD)PolarMotion.wipe(r,t,(bits&3)==3);
                }
                case VIEWER -> {
                    StudioMotion.monitor(r,t,conducting,lit);
                    PolarMotion.viewer(r,t,bits);
                    pose.translate(0,0,lit?-.032:0);
                }
                case WATCH -> {
                    var m=animations.computeIfAbsent(n,k->new Motion());
                    float ease=m.last<0?1:1-(float)Math.exp(-.33*Math.max(0,t-m.last));m.last=t;
                    m.aim+=((lit && conducting?18*(float)Math.sin(t*.21+offset):0)-m.aim)*ease;
                    pose.translate(.5,.57,.60);
                    pose.mulPose(Axis.YP.rotationDegrees(m.aim));
                    pose.translate(-.5,-.57,-.60);
                    if(lit && conducting)r.model("crossed",LightTexture.FULL_BRIGHT);
                }
                default -> {}
            }
            r.model("act");
            pose.popPose();return;
        }
        String sign = switch (n.face()) {
            case DARK -> n.disconnected() ? "sign_dark" : "sign_off";
            case LIVE -> "sign_live";
            case LOW -> "sign_low";
        };
        r.model(sign, n.face() == PowerNode.Face.DARK ? light : LightTexture.FULL_BRIGHT);
        if (n.type() == LAMP) {
            if (n.moving()) {
                int level=n.evacuation();
                int period=level==1?36:level==2?21:13;
                boolean warn=level>0 && Math.floorMod(n.getLevel().getGameTime()-n.evacuationStep(),period)<period*.58;
                // A double flash and a long rest distinguish an intrusion
                // from the accelerating evacuation light. Keep the floor lit.
                if(level==0 && n.watchLight())warn=WarningLens.flash(n.getLevel().getGameTime());
                // Switch only the illuminated insert, never blackout the escape route.
                r.model(warn?"alarm":"fire", LightTexture.FULL_BRIGHT);
                if(warn && level==0)WarningLens.sweep(r,partial);
            }
        } else {
            var motion = animations.computeIfAbsent(n, ignored -> new Motion());
            double time = n.getLevel().getGameTime() + (double)partial;
            motion.step(n, time);
            if (n.type().storage() || n.type()==SOLAR || n.type()==WIND) r.rocker(motion);
            switch (n.type()) {
                case FABRICATOR,CHARGER,SHREDDER -> r.bench(motion,time);
                case GENERATOR, TURBO -> r.engine(motion, time);
                case CELL, BANK, WIND, SOLAR, CRANK -> r.auxiliary(motion,time);
                case INLET -> r.inlet(motion);
                case CALL -> r.call(motion,time);
                case BATTERY, METER -> {
                    r.instrument(motion, time);
                    if (n.type()==METER) r.model(n.automatic()?n.latched()?"red":"green":"passive",
                        n.automatic() && n.face()!=PowerNode.Face.DARK?LightTexture.FULL_BRIGHT:light);
                }
                case DISTRIBUTOR -> r.breakers(motion);
                default -> {}
            }
        }
        pose.popPose();
    }
}
