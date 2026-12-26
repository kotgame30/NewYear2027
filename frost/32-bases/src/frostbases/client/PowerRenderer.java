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

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) { InatorRenderer.tick(); ProbeRenderer.tick(); }
    @SubscribeEvent public static void probeWorld(RenderLevelStageEvent event) { ProbeRenderer.render(event); }
    @SubscribeEvent public static void probeHud(RenderGuiEvent.Post event) { ProbeRenderer.hud(event); }
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(FrostBases.MACHINE.get(), ctx -> new PowerRenderer());
        PowerNode.onMotorDisplay(EngineSound::watch);
    }
    @SubscribeEvent public static void bake(ModelEvent.ModifyBakingResult event) { CoverModel.bake(event); ContactModel.bake(event); LiningModel.bake(event); }
    @SubscribeEvent public static void parts(ModelEvent.RegisterAdditional event) {
        GateRenderer.parts(event);
        InatorRenderer.register(event);
        ContactModel.register(event);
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
                if (type.storage() || type==SOLAR || type==WIND) keys.addAll(List.of("rocker","mark_on","mark_off"));
                if (type != LAMP && (type != DISTRIBUTOR || series == PHINEAS)) keys.add("act");
                if (type == NOTICES) for(int i=1;i<=3;i++)keys.add("count"+i);
                if(type.portable())keys.addAll(List.of("count1","count2","count3","count4"));
                if(type.camera())keys.addAll(List.of("mount_wall","mount_floor","mount_ceiling","mount_plate"));
            if (type==CHARGER) keys.addAll(List.of("count1","count2"));
                if (type==FABRICATOR) keys.addAll(List.of("count1","count2","count3","count4","count5"));
                if (type==LAST_SEAL || type==DISPATCH || type==TRIP) keys.add("count1");
                if (type == SLUICE || type==CISTERN) keys.addAll(List.of("count1","tap"));
        if (type==SLUICE) keys.addAll(List.of("count2","count3"));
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
        double last = -1;
        float speed, rotation, handle, gauge, setting, flap;
        final float[] branch = new float[3];
        void step(PowerNode n, double t) {
            double elapsed = last < 0 || last > t ? 20 : Math.min(t-last, 20);
            last = t;
            float smooth = 1 - (float)Math.exp(-elapsed * .37);
            float run = n.moving() ? 1f : 0f;
            speed += (run-speed)*smooth;
            // The starter has two hard stops. Settle before Minecraft accepts
            // another use so a fast second press can't fall through to the case.
            if (n.type().engine()) {
                float move=(float)(elapsed/3.35);
                handle=n.armed()?Math.min(1,handle+move):Math.max(0,handle-move);
            } else handle += ((n.armed() ? 1 : 0)-handle)*smooth;
            if (n.type().engine()) flap += ((WorkshopAim.feeding(n)?1f:0f)-flap)*smooth;
            setting += (n.tap()-setting)*smooth;
            gauge += (n.segments()/10f-gauge)*smooth;
            rotation = (float)((rotation + elapsed * speed * (n.type()==WIND ? .2+.48*gauge : n.type()==TURBO ? 1.24 : 1) * switch (n.series()) {
                case STANDARD -> 18;
                case DESPICABLE -> -26;
                case PHINEAS -> 13;
            }) % 360);
            for (int i = 0; i < 3; i++)
                branch[i] += (((n.contacts() & (1 << i)) != 0 ? 1 : 0)-branch[i])*smooth;
        }
    }
    @Override public int getViewDistance() { return 56; }
    @Override public AABB getRenderBoundingBox(PowerNode n) {
        var box = new AABB(n.getBlockPos());
        if (n.type().door()) {
            box=box.expandTowards(0,1,0);
            if (GateBlock.open(n.getBlockState())) box=box.inflate(1.05,0,1.05);
        }
        if (n.type() == BATTERY) return box.expandTowards(0,1,0);
        if (n.type() == WIND) return box.expandTowards(0,3.2,0).inflate(1.05,0,1.05);
        if (!n.type().wide()) return box;
        Direction side = n.front().getCounterClockWise();
        return box.expandTowards(side.getStepX(), n.type()==BANK ? 1 : 0, side.getStepZ());
    }

    private record Draw(PowerNode n, Map<String, ModelResourceLocation> parts, PoseStack pose,
                        MultiBufferSource buffer, int light, int overlay) {
        void model(String key) { model(key, light); }
        void model(String key, int packed) {
            var game = Minecraft.getInstance();
            var model = game.getModelManager().getModel(parts.get(key));
            game.getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                buffer.getBuffer(Sheets.cutoutBlockSheet()), n.getBlockState(), model, 1f, 1f, 1f, packed, overlay);
        }
        void pivot(double x, double y, float degrees) {
            double u = (n.type().wide() ? 2 : 1) - x/16d;
            pose.translate(u, y/16, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(degrees));
            pose.translate(-u, -y/16, 0);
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
                double stroke=Math.sin(t*.21)*m.speed;
                pose.translate(stroke*.154,-.041*m.speed*Math.abs(Math.sin(.56*t)),0);
                if(n.moving())model("count1",LightTexture.FULL_BRIGHT);
            }else if(n.type()==SHREDDER){
                pose.translate(Math.sin(t*1.65)*m.speed*.026,0,0);
            }else{
                int tool=n.displayedTool();
                m.aim+=(tool>0?1-m.aim:-m.aim)*.28f;
                double jaw=.062*m.aim;
                pose.translate(-jaw,0,0);model("count1");pose.translate(2*jaw,0,0);model("count2");pose.translate(-jaw,0,0);
                if(tool>0){
                    var stack=EXAMPLES[tool];
                    if(stack==null){
                        String id=tool==1?"pack":tool==2?"drill":"finder";
                        EXAMPLES[tool]=stack=new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                            ResourceLocation.fromNamespaceAndPath(FrostBases.ID,id)));
                    }
                    pose.pushPose();
                    pose.translate(.5,.639,.432);
                    pose.mulPose(Axis.XP.rotationDegrees(14));
                    pose.scale(.55f,.55f,.55f);
                    Minecraft.getInstance().getItemRenderer().renderStatic(stack,net.minecraft.world.item.ItemDisplayContext.NONE,
                        light,overlay,pose,buffer,n.getLevel(),0);
                    pose.popPose();
                }
                pivot(4,4,70-140*m.gauge);
            }
            model("act");pose.popPose();
        }
        void engine(Motion m, double t) {
            feed(m,t);
            pose.pushPose();
            boolean lab=n.series()==PHINEAS;
            pivot(lab?ControlFace.LAB_X:ControlFace.ENGINE_X,lab?ControlFace.LAB_Y:ControlFace.ENGINE_Y,
                ControlFace.angle(n.series(),m.handle));
            model("starter");
            pose.popPose();
            model(n.armed()?"mark_on":"mark_off",LightTexture.FULL_BRIGHT);
            pose.pushPose();
            switch (n.series()) {
                case STANDARD -> pivot(25,8.58,m.rotation);
                case DESPICABLE -> pivot(10.47,8.45,m.rotation);
                case PHINEAS -> pivot(11.62,6.35,m.rotation);
            }
            model("rotor");
            pose.popPose();
            pose.pushPose();
            double stroke = Math.sin(m.rotation*Math.PI/90) * m.speed;
            switch (n.series()) {
                case STANDARD -> pose.translate(0,.039*stroke,0);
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
        void rocker(Motion m) {
            pose.pushPose();
            pose.translate((.5-m.handle)*.107,0,0);
            model("rocker");
            pose.popPose();
            model(n.armed()?"mark_on":"mark_off",LightTexture.FULL_BRIGHT);
        }
        void instrument(Motion m, double t) {
            boolean battery = n.type() == BATTERY;
            if (n.segments() > 0 && n.face() != PowerNode.Face.DARK)
                model("bars"+n.segments(), LightTexture.FULL_BRIGHT);
            pose.pushPose();
            switch (n.series()) {
                case STANDARD -> pose.translate(0, (m.handle-1)*(battery ? .04 : .06), 0);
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
                    pose.translate(.5,0,.5);
                    pose.mulPose(Axis.YP.rotationDegrees(m.rotation));
                    pose.scale(2.2f,1,2.2f);
                    pose.translate(-.5,0,-.5);
                }
                case CRANK -> pivot(8,7.3,m.rotation);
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
            model(n.outbound()?"to_motor":"to_grid",n.armed()?LightTexture.FULL_BRIGHT:light);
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
        if(n.type().station()) {
            double t=n.getLevel().getGameTime()+partial;
            if(n.type().camera()){
                var mount=n.cameraMount();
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
            String lamp=(bits&1)==0 && !tap?"off":bad?"low":(bits&2)==0?"dark":lit && ((int)t/5%2)==0?"low":"live";
            r.model("sign_"+lamp,(bits&2)!=0 ? LightTexture.FULL_BRIGHT:light);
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
            float motion=lit?(float)Math.sin(t*1.25):0;
            switch(n.type()) {
                case NOTICES -> {
                    int notes=(bits>>23)&63;
                    for(int i=1;i<=Math.min(3,notes);i++)r.model("count"+i,light);
                    pose.translate(0,lit?motion*.028:0,0);
                }
                case LAST_SEAL -> {
                    if((bits & (1<<22))!=0)r.model("count1");
                    if(lit){
                        double speed=((bits>>11)&7)==2?.95:.5;
                        pose.translate(.5,(8.73+.37*Math.sin(t*.21))/16,.5);
                        pose.mulPose(Axis.YP.rotationDegrees((float)(t*speed*9)));
                        pose.translate(-.5,-8.25/16,-.5);
                    }
                }
                case ESCAPE -> {
                    var m=animations.computeIfAbsent(n,k->new Motion());
                    float ease=m.last<0?1:1-(float)Math.exp(-.6*Math.max(0,t-m.last));m.last=t;
                    m.aim+=(ControlFace.handleOffset(lit)-m.aim)*ease;
                    pose.translate(0,m.aim/16,0);
                }
                case BOOSTER -> {
                    var m=animations.computeIfAbsent(n,k->new Motion());
                    float elapsed=m.last<0?0:(float)Math.min(4,Math.max(0,t-m.last));m.last=t;
                    m.tilt+=((lit?19f:0f)-m.tilt)*(1-(float)Math.exp(-.32f*elapsed));
                    m.aim=(m.aim+elapsed*m.tilt)%360f;
                    r.pivot(8,8.35,m.aim);
                }
                case CISTERN -> {
                    int fill=bits>>14&31;
                    if(fill>0){
                        pose.pushPose();
                        pose.translate(0,2.1/16,0);pose.scale(1,fill/31f,1);pose.translate(0,-2.1/16,0);
                        r.model("count1",light);pose.popPose();
                    }
                    if((bits&(4<<19))!=0)r.model("tap",LightTexture.FULL_BRIGHT);
                    r.pivot(11.62,10.42,-68+(fill*4.4f));
                }
                case SLUICE -> {
                    var m=animations.computeIfAbsent(n,k->new Motion());
                    float ease=m.last<0?1:1-(float)Math.exp(-.32*Math.max(0,t-m.last));m.last=t;
                    int phase=bits>>11&7;
                    int fill=bits>>14&31;
                    m.aim+=((lit && phase!=4?224:0)-m.aim)*ease;
                    if(fill>0){
                        pose.pushPose();
                        pose.translate(0,3./16,0);pose.scale(1,fill/31f,1);pose.translate(0,-3./16,0);
                        r.model("count1",(bits&2)!=0?LightTexture.FULL_BRIGHT:light);
                        pose.popPose();
                    }
                    if((bits&(4<<19))!=0)r.model("tap",LightTexture.FULL_BRIGHT);
                    if(phase==2 || phase==3 || phase==4)r.model("count3",LightTexture.FULL_BRIGHT);
                    pose.pushPose();
                    float bypass=phase==4 && (bits&PowerNode.FLOWING)!=0?motion*1.35f:0;
                    r.pivot(ControlFace.REAR_X,ControlFace.REAR_Y,m.aim*.8f+bypass);
                    r.model("count2");
                    pose.popPose();
                    r.pivot(ControlFace.WHEEL_X,ControlFace.WHEEL_Y,m.aim+((bits&PowerNode.FLOWING)!=0?motion*(phase==2?1.8f:-1.35f):0));
                }
                case DIFFUSER -> {
                    var m=animations.computeIfAbsent(n,k->new Motion());
                    float ease=m.last<0?1:1-(float)Math.exp(-.68*Math.max(0,t-m.last));m.last=t;
                    m.aim+=((tap?90:0)-m.aim)*ease;
                    pose.pushPose();
                    r.pivot(ControlFace.TAP_X,ControlFace.TAP_Y,m.aim);
                    r.model("tap");
                    pose.popPose();
                    int kind=(bits>>14)&31, servings=(bits>>23)&63;
                    if(kind>0 && kind<=4 && servings>0){
                        pose.pushPose();
                        pose.translate(0,3.55/16,0);
                        pose.scale(1,Math.min(.99f,.09f+servings/10f),1);
                        pose.translate(0,-3.55/16,0);
                        r.model("count"+kind,lit?LightTexture.FULL_BRIGHT:light);
                        pose.popPose();
                    }
                    r.pivot(10.95f,8.2f,lit?55+motion*11:(bits&(1<<22))!=0?32:(bits&1)!=0?0:-45);
                }
                case SNARE -> pose.translate(0,lit?(bits>>11&7)==2?.16:.051:0,0);
                case SENTRY -> {
                    var m=animations.computeIfAbsent(n,k->new Motion());
                    float ease=m.last<0?1:1-(float)Math.exp(-.4*Math.max(0,t-m.last));m.last=t;
                    boolean flying=lit && (bits>>11&7)==3;
                    boolean aimed=lit && ((bits>>11&7)==1 || flying);
                    m.aim+=((aimed?((bits>>14&31)-12)*3:0)-m.aim)*ease;
                    m.tilt+=((aimed?((bits>>19&15)-6)*5:0)-m.tilt)*ease;
                    pose.translate(.5,8.35/16,.493);
                    pose.mulPose(Axis.YP.rotationDegrees(-m.aim));
                    pose.mulPose(Axis.XP.rotationDegrees(-m.tilt));
                    pose.translate(-.5,-8.35/16,-.493+(flying?.092:lit && !aimed?.039:0));
                }
                case SEQUENCER -> {
                    var m=animations.computeIfAbsent(n,k->new Motion());
                    float ease=m.last<0?1:1-(float)Math.exp(-.62*Math.max(0,t-m.last));m.last=t;
                    boolean counting=((bits>>11)&7)==4;
                    m.aim+=((lit?1.31:counting?0:-1.3)-m.aim)*ease;
                    pose.translate(0,m.aim/16,0);
                }
                case MOTH -> r.pivot(8,8.29f,(bits>>7&3)*90+motion*21);
                case DISPATCH -> {
                    if(n.mast())r.model("count1");
                    r.pivot(5.33f,5.99f,lit?40+motion*14:-35);
                }
                case TRIP -> {
                    if((bits&(1<<22))!=0)r.model("count1");
                    pose.translate(0,0,lit?.052:0);
                }
                case BEAM -> pose.translate(0,0,lit?-.019:.018);
                case GEOPHONE -> pose.translate(0,.086*motion,0);
                case BELL -> r.pivot(11,2.54,n.hammerAngle(t));
                case HORN -> pose.translate(0,0,-.021*motion);
                case PATROL -> pose.translate(((bits&1)==0?-2.8:lit?1.4:0)/16d,0,0);
                case LENS, PERISCOPE -> {
                    var m=animations.computeIfAbsent(n,k->new Motion());
                    float ease=m.last<0?1:1-(float)Math.exp(-.32*Math.max(0,t-m.last));m.last=t;
                    float a=n.type()==PERISCOPE?((bits>>14&31)-4)*15:0;
                    m.aim+=(a-m.aim)*ease;m.tilt+=(((bits>>19&15)-1)*12-m.tilt)*ease;
                    pose.translate(.5,9.3/16,6.6/16);
                    pose.mulPose(Axis.YP.rotationDegrees(-m.aim));
                    pose.mulPose(Axis.XP.rotationDegrees(-m.tilt));
                    pose.translate(-.5,-9.3/16,-6.6/16);
                }
                case VIEWER -> pose.translate(0,0,lit?-.032:0);
                case WATCH -> {
                    pose.translate(.5,.57,.60);
                    pose.mulPose(Axis.YP.rotationDegrees(16*motion));
                    pose.translate(-.5,-.57,-.60);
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
                boolean warn=level>0 && n.getLevel().getGameTime()%period<period*.58;
                // Switch only the illuminated insert, never blackout the escape route.
                r.model(warn?"alarm":"fire", LightTexture.FULL_BRIGHT);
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
                        n.automatic()?LightTexture.FULL_BRIGHT:light);
                }
                case DISTRIBUTOR -> r.breakers(motion);
                default -> {}
            }
        }
        pose.popPose();
    }
}
