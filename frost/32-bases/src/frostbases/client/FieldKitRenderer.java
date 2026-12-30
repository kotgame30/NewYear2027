package frostbases.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import frostbases.FieldPing;
import frostbases.FrostBases;
import frostbases.Respirator;
import frostbases.SabotageMenu;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/** The local operator's instruments. No polling of machine state or remote player inventories. */
@EventBusSubscriber(modid=FrostBases.ID,value=Dist.CLIENT)
public final class FieldKitRenderer {
    private static ClientLevel scene;
    private static LocalPlayer operator;
    private static FieldKitMotion main=new FieldKitMotion(InteractionHand.MAIN_HAND);
    private static FieldKitMotion off=new FieldKitMotion(InteractionHand.OFF_HAND);
    private static final Map<String,Map<String,ModelResourceLocation>> PARTS=new HashMap<>();
    private static final RandomSource FIXED=RandomSource.create(42);

    static boolean handled(String id){
        return id.equals("pass") || PARTS.containsKey(id);
    }

    @SubscribeEvent public static void setup(FMLClientSetupEvent e){
        e.enqueueWork(()->{
            // These are physical attributes of the loose object. A trace, tag owner,
            // radio sample, bearing or selected frequency never changes the public model.
            var charge=ResourceLocation.fromNamespaceAndPath(FrostBases.ID,"cell");
            for(String key:new String[]{"drill","pack","finder"}){
                var item=BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(FrostBases.ID,key));
                int count=key.equals("drill")?6:5;
                ItemProperties.register(item,charge,(s,w,p,i)->FieldKitMotion.bars(s,key,count));
                if(key.equals("finder"))
                    ItemProperties.register(item,ResourceLocation.fromNamespaceAndPath(FrostBases.ID,"aerial"),
                        (s,w,p,i)->FieldKitMotion.antenna(s)?1f:0f);
            }
            var cartridge=BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(FrostBases.ID,"air_filter"));
            ItemProperties.register(cartridge,ResourceLocation.fromNamespaceAndPath(FrostBases.ID,"spent"),
                (s,w,p,i)->Respirator.left(s)<=Respirator.CAPACITY/4?1f:0f);
        });
    }

    private static void pieces(ModelEvent.RegisterAdditional event,String item,String list){
        Map<String,ModelResourceLocation> kit=new HashMap<>();
        for(String name:list.split(" ")){
            var id=ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(
                FrostBases.ID,"item/field/"+item+"_"+name));
            event.register(id);
            kit.put(name,id);
        }
        PARTS.put(item,kit);
    }
    @SubscribeEvent public static void parts(ModelEvent.RegisterAdditional e){
        PARTS.clear();
        pieces(e,"drill","body trigger bit lid_l lid_r lamp charge");
        pieces(e,"repair_kit","body tip hot bead fume lever spool wire pilot");
        pieces(e,"lock_probe","body needle lamp fork_l fork_r");
        pieces(e,"spanner","body live jaw worm");
        pieces(e,"cutters","body right left");
        pieces(e,"wedge","body ram upper lower");
        pieces(e,"tester","body needle wheel test limit");
        pieces(e,"finder","body azimuth near signal charge watch whip array dial");
        pieces(e,"pack","body needle lamp handle");
        pieces(e,"mark","body beacon clip");
        pieces(e,"tuner","body finger ok");
        pieces(e,"builders_chalk","body slider");
    }

    private static boolean ready(Minecraft mc){
        if(scene!=mc.level || operator!=mc.player){
            scene=mc.level;
            operator=mc.player;
            main=new FieldKitMotion(InteractionHand.MAIN_HAND);
            off=new FieldKitMotion(InteractionHand.OFF_HAND);
        }
        return scene!=null && operator!=null && operator.isAlive() && !operator.isSpectator();
    }

    /** Called only by the acting player's confirmed repair, split, lock travel or private line test. */
    public static void action(String itemId, BlockPos pos, int progress, int total){
        var mc=Minecraft.getInstance();
        if(!ready(mc) || itemId==null || pos==null || !PARTS.containsKey(itemId))return;
        long now=scene.getGameTime();
        if(!main.accept(mc,itemId,pos,progress,total,now))off.accept(mc,itemId,pos,progress,total,now);
    }

    static void sample(FieldPing ping){
        var mc=Minecraft.getInstance();
        if(ready(mc) && !"ТРЕВОГА".equals(ping.band()))main.sample(mc,ping,scene.getGameTime());
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        var mc=Minecraft.getInstance();
        if(!ready(mc) || mc.isPaused())return;
        long now=scene.getGameTime();
        main.tick(mc,now);
        off.tick(mc,now);
    }

    @SubscribeEvent public static void draw(RenderHandEvent e){
        var mc=Minecraft.getInstance();
        if(!ready(mc) || mc.getCameraEntity()!=operator || operator.isScoping())return;
        var motion=e.getHand()==InteractionHand.MAIN_HAND?main:off;
        long now=scene.getGameTime();
        var stack=e.getItemStack();
        boolean finish=motion.finishing(mc,now);
        if(finish)stack=motion.lastUnit();
        String id=FieldKitMotion.id(stack);
        var parts=PARTS.get(id);
        if(id.isEmpty() || !motion.item.equals(id))return;
        if(id.equals("pass")){
            if(!FieldKitMotion.id(operator.getItemInHand(e.getHand())).equals(id))return;
            stack=motion.pass(mc,now+(double)e.getPartialTick());
        }else if(parts==null)return;
        var whole=mc.getItemRenderer().getModel(stack,scene,operator,operator.getId());
        var manager=mc.getModelManager();
        if(whole==manager.getMissingModel() ||
            parts!=null && manager.getModel(parts.get("body"))==manager.getMissingModel())return;
        boolean left=(operator.getMainArm()==HumanoidArm.LEFT)==(e.getHand()==InteractionHand.MAIN_HAND);
        e.setCanceled(true);
        var p=e.getPoseStack();
        p.pushPose();
        try{
            var brush=ItemRenderer.getFoilBufferDirect(e.getMultiBufferSource(),Sheets.cutoutBlockSheet(),
                true,stack.hasFoil());
            var d=new Draw(mc,p,stack,parts,motion,brush,e,now);
            d.pose(whole,left,finish,e.getEquipProgress());
            if(parts==null)mc.getItemRenderer().renderModelLists(whole,stack,e.getPackedLight(),
                OverlayTexture.NO_OVERLAY,p,brush);
            else d.render();
        }finally{p.popPose();}
    }

    private static float smooth(double f){
        float t=Mth.clamp((float)f,0,1);
        return t*t*(3-2*t);
    }
    private static float hold(double t,int in,int sustain,int release){
        return smooth(t/in)*(1-smooth((t-sustain)/release));
    }
    private static float pulse(double t,float duration){
        return t<=0 || t>=duration?0:(float)Math.sin(t*Math.PI/duration);
    }
    private static final class Draw {
        final Minecraft mc;
        final PoseStack p;
        final ItemStack stack;
        final Map<String,ModelResourceLocation> parts;
        final FieldKitMotion a;
        final VertexConsumer ink;
        final int light;
        final double now,t;
        final float partial,swing,lift,charge,needle,drive,lid;
        Draw(Minecraft mc,PoseStack p,ItemStack stack,Map<String,ModelResourceLocation> parts,
             FieldKitMotion a,VertexConsumer ink,RenderHandEvent e,long tick){
            this.mc=mc;this.p=p;this.stack=stack;this.parts=parts;this.a=a;this.ink=ink;
            light=e.getPackedLight();
            partial=e.getPartialTick();
            now=tick+(double)partial;t=now-a.stroke;
            swing=pulse(e.getSwingProgress(),1);
            lift=smooth(Mth.lerp(partial,a.oldLift,a.lift));
            charge=Mth.lerp(partial,a.oldCell,a.cell);
            needle=Mth.lerp(partial,a.oldNeedle,a.needle);
            drive=Mth.lerp(partial,a.oldDrive,a.drive);
            lid=smooth(Mth.lerp(partial,a.oldLid,a.lid));
        }

        /** Start at vanilla's arm anchor, then apply the same authored transform as
         * a static item. The left-handed transform mirrors the pose, never the text. */
        void pose(BakedModel whole,boolean left,boolean finish,float equip){
            int s=left?-1:1;
            double x=0,y=0,z=0;
            float pitch=0,roll=0,turn=0;
            if(now-a.equipped>4)equip=0; // A changing FE tag is not a new tool.
            switch(a.item){
                case "drill" -> {
                    double kick=Math.sin((now%32)*Math.PI*1.25)*drive;
                    x=(-.14+.073*lid)*lift;y=.134*lift+.0029*kick;z=-.038*lift+.005*kick;
                    pitch=8*drive+9*lid;roll=6*lid;
                }
                case "repair_kit" -> {
                    float l=hold(t,5,20,7);
                    double seam=smooth((t-5)/13);
                    x=(-.198+.045*seam)*l;y=(.183+.011*Math.sin(seam*3*Math.PI))*l;z=-.038*l;
                    pitch=11*l;roll=-5*l;
                    if(finish)equip=smooth((t-21)/7);
                }
                case "lock_probe" -> {
                    x=-.072*lift;y=.093*lift;z=-.04*lift;
                    roll=2.15f*lift*pulse(t,5);
                }
                case "wedge" -> {
                    float hit=hold(t,3,5,8);
                    x=-.115*hit;y=.123*hit;z=-.17*hit+.055*pulse(t-4,4);
                    pitch=5*hit;
                    if(finish)equip=smooth((t-8)/6);
                }
                case "tester","finder" -> {
                    // Park the tall whip to the side. The receiver comes back
                    // towards the eye to take a live bearing.
                    double rest=a.item.equals("finder")?1-lift:0;
                    x=.143*rest-.063*lift;y=.078*lift-.018*rest;z=.032*lift;
                    pitch=4*lift;roll=3*lift;
                }
                case "pack" -> {float load=pulse(now-a.transfer,10);y=.04*load;pitch=3*load;}
                case "spanner" -> {
                    x=-.084*swing;y=.057*swing;z=-.098*swing;
                    roll=-34*swing;pitch=-7*swing;
                }
                case "cutters" -> {
                    x=-.068*swing;y=.057*swing;z=-.13*swing;
                    pitch=-12*swing;roll=9*swing;
                }
                case "builders_chalk" -> {
                    x=-.093*swing;y=.051*swing;z=-.14*swing;
                    pitch=-27*swing;roll=15*swing;
                }
                case "pass" -> {
                    double f=now-a.flip;
                    float show=Math.max(swing,pulse(f,8));
                    x=-.087*show;y=.113*show;turn=180*(smooth(f/8)-(f<4?0:1));
                    roll=6*show;
                }
                default -> {x=-.045*swing;z=-.071*swing;pitch=-10*swing;}
            }
            p.translate(s*(.56+x),-.52-.6*equip+y,-.72+z);
            if(roll!=0)p.mulPose(Axis.ZP.rotationDegrees(s*roll));
            if(pitch!=0)p.mulPose(Axis.XP.rotationDegrees(pitch));
            whole.getTransforms().getTransform(left?ItemDisplayContext.FIRST_PERSON_LEFT_HAND:
                ItemDisplayContext.FIRST_PERSON_RIGHT_HAND).apply(left,p);
            if(turn!=0)p.mulPose(Axis.YP.rotationDegrees(s*turn));
            p.translate(-.5,-.5,-.5);
        }

        void piece(String k){piece(k,light);}
        void piece(String k,int lighting){
            var model=mc.getModelManager().getModel(parts.get(k));
            // All the standalone meshes use uncullable opaque faces, no directional
            // buckets and no weighted variants. The same item sheet is shared by the hand.
            if(!FacingMesh.hand(model,p.last(),ink,lighting,OverlayTexture.NO_OVERLAY))
                mc.getItemRenderer().renderQuadList(p,ink,model.getQuads(null,null,FIXED),stack,
                    lighting,OverlayTexture.NO_OVERLAY);
        }
        void at(double x,double y,double z){p.translate(x/16,y/16,z/16);}
        void slide(String k,double x,double y,double z){
            p.pushPose();at(x,y,z);piece(k);p.popPose();
        }
        void pivot(String k,Axis axis,float degrees,double x,double y,double z){
            p.pushPose();at(x,y,z);p.mulPose(axis.rotationDegrees(degrees));at(-x,-y,-z);
            piece(k);p.popPose();
        }
        void bulbs(String k,int count,double x,double y){
            if(count<=0)return;
            p.pushPose();
            for(int i=0;i<count;i++){piece(k,LightTexture.FULL_BRIGHT);at(x,y,0);}
            p.popPose();
        }
        void render(){
            piece("body");
            switch(a.item){
                case "drill" -> {
                    pivot("bit",Axis.ZP,a.angle+a.drive*53*partial,8,10.2,0);
                    slide("trigger",0,drive*.19,drive*.51);
                    slide("lid_l",-1.02*lid,.055*lid,0);
                    slide("lid_r",1.02*lid,.055*lid,0);
                    if(lid>.09f)piece("charge",LightTexture.FULL_BRIGHT);
                    bulbs("lamp",Mth.ceil(charge*6),.67,0);
                }
                case "repair_kit" -> solder();
                case "tester" -> {
                    pivot("wheel",Axis.ZP,-49*lift,8,4.81,0);
                    pivot("needle",Axis.ZP,-135*needle,8,8.98,0);
                    if(t>=0 && t<100 && a.amount>=0 && lift>.02f)
                        piece(a.amount>=a.maximum?"limit":"test",LightTexture.FULL_BRIGHT);
                    else if(t>=0 && t<8)piece("limit",LightTexture.FULL_BRIGHT);
                }
                case "finder" -> receiver();
                case "pack" -> {
                    pivot("needle",Axis.ZP,-225*needle,6.71,6.97,0);
                    pivot("handle",Axis.XP,-23*pulse(now-a.transfer,13),8,13.66,6.44);
                    bulbs("lamp",Mth.ceil(charge*5),0,1.12);
                }
                case "lock_probe" -> {
                    float w=pulse(t,7)*lift;
                    float h=lift*(.29f+.19f*w);
                    slide("fork_l",h,-.34*w,0);
                    slide("fork_r",-h,-.34*w,0);
                    pivot("needle",Axis.ZP,-225*needle,8,8.77,0);
                    if(lift>.18f && t<6)piece("lamp",LightTexture.FULL_BRIGHT);
                }
                case "cutters" -> {
                    float stroke=11.2f*Math.max(lift*.81f,Math.max(swing,pulse(now-a.wear,6)));
                    pivot("right",Axis.ZP,-stroke,8,9.05,0);
                    pivot("left",Axis.ZP,stroke,8,9.05,0);
                }
                case "builders_chalk" -> slide("slider",0,-.52*swing,0);
                case "spanner" -> {
                    float grip=Math.max(swing,pulse(now-a.route,9));
                    slide("jaw",1.47*grip,0,0);
                    pivot("worm",Axis.XP,180*grip,0,9.59,9.52);
                    if(a.linked)piece("live",LightTexture.FULL_BRIGHT);
                }
                case "wedge" -> {
                    float ram=hold(t,3,5,5);
                    float gap=hold(t-2,3,5,5);
                    slide("ram",0,0,-1.03*ram);
                    slide("upper",0,.43*gap,0);slide("lower",0,-.43*gap,0);
                }
                case "mark" -> {
                    pivot("clip",Axis.ZP,a.tagged?0:26,9,11.75,0);
                    if(a.tagged)piece("beacon",LightTexture.FULL_BRIGHT);
                }
                case "tuner" -> {
                    if(operator.containerMenu instanceof SabotageMenu test){
                        slide("finger",.058*test.cursor(),0,0);
                        bulbs("ok",Mth.clamp(test.stage(),0,3),2.39,0);
                    }else piece("finger");
                }
            }
        }

        void receiver(){
            piece(a.array?"array":"whip");
            pivot("dial",Axis.YP,-24*a.band,10.23,0,7.88);
            bulbs("charge",Mth.ceil(charge*5),0,1);
            if(a.watch)piece("watch",LightTexture.FULL_BRIGHT);
            if(now-a.signal>21 || now<a.signal)return;
            if(a.sector==8)piece("near",LightTexture.FULL_BRIGHT);
            else if(a.sector>=0 && a.sector<8)
                pivot("azimuth",Axis.ZP,Mth.lerp(partial,a.oldAzimuth,a.azimuth),7.48,9,0);
            bulbs("signal",a.bars,1.17,0);
        }

        void solder(){
            float heating=hold(t,4,18,8);
            float feeding=hold(t-3,5,13,5);
            slide("lever",0,.36*heating,0);
            pivot("spool",Axis.XP,a.coil(now),0,11.47,10.25);
            p.pushPose();at(8,11.47,2.37);
            p.scale(1,1+.242f*feeding,1+.242f*feeding);
            at(-8,-11.47,-2.37);piece("wire");p.popPose();
            if(heating>.23f){
                piece("pilot",LightTexture.FULL_BRIGHT);
                piece("hot",LightTexture.FULL_BRIGHT);
            }else piece("tip");
            if(feeding>.6f)piece("bead",LightTexture.FULL_BRIGHT);
            for(int i=0;i<3;i++){
                double age=t-7-4*i;
                if(age<0 || age>9)continue;
                p.pushPose();at(.24*Math.sin(age*.74+i),.47*age,-.035*age);
                at(8,7.85,-5.27);
                float scale=.42f+1.6f*pulse(age,9);
                p.scale(scale,scale,scale);
                at(-8,-7.85,5.27);piece("fume");p.popPose();
            }
        }
    }

    private FieldKitRenderer(){}
}
