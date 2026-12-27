package fw.theatre;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.io.*;
import java.util.Objects;
import java.util.Arrays;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Attachments share the stage prop's motion and clock. Render their own bounds:
 * a loaded host room can be occluded behind the spectator, a wall or a turn.
 * No per-frame level scan. Dimensions are in blocks. */
final class Scenery {
    private static final ResourceLocation SILK=ResourceLocation.fromNamespaceAndPath("frosttheatre","decor/marquetry.png");
    private static final float[] ID={1,0,0,0,0,1,0,0,0,0,1,0};
    private record Part(float x,float y,float z,float yaw,float roll,float pitch,float amount,
                        float period,float offset,float scale,int motion,int cue,AABB sweep,LanternLight.Wick[] panes,float[][][] mesh){}
    private record SetPiece(BlockPos anchor,Part[] parts,AABB box,boolean hall,boolean wide){}
    // Some stairs have no stage prop for 30 blocks. The adjoining room can
    // be behind a turn or an occluding floor. Draw each bay at its own bearing
    // instead of expanding a remote block entity's visibility across the map.
    private record Bay(Vec3 centre,BlockPos cap,BlockPos floor,BlockPos probe,Part part){}
    private static final java.util.List<Bay> PASSAGES=new java.util.ArrayList<>();
    private record Fitting(Vec3 centre,Part part){}
    private static final java.util.List<Fitting> HOIST=new java.util.ArrayList<>();
    private static final SetPiece[] SETS=read();
    private static SetPiece[] read(){
        var values=new java.util.ArrayList<SetPiece>();
        try(var in=new DataInputStream(new BufferedInputStream(Objects.requireNonNull(
                Scenery.class.getResourceAsStream("/assets/frosttheatre/decor/acts.bin"))))){
            if(in.readInt()!=0x53544733)throw new IOException("Unknown theatre scenery");
            for(int n=in.readUnsignedShort();n>0;n--){
                var pos=SnowPlay.at(in.readShort(),in.readShort(),in.readShort());
                var parts=new Part[in.readUnsignedShort()];
                AABB box=new AABB(pos);
                boolean wide=false;
                int count=0;
                for(int j=0;j<parts.length;j++){
                    float x=in.readFloat(),y=in.readFloat(),z=in.readFloat(),yaw=in.readFloat(),roll=in.readFloat(),pitch=in.readFloat();
                    float amount=in.readFloat(),period=in.readFloat(),offset=in.readFloat(),scale=in.readFloat();
                    int motion=in.readUnsignedByte(),cue=in.readUnsignedByte();
                    wide|=motion>=128;
                    var cubes=new SnowRig.Box[in.readUnsignedShort()];
                    double radius=0;
                    for(int i=0;i<cubes.length;i++){
                        var b=cubes[i]=new SnowRig.Box(in.readFloat(),in.readFloat(),in.readFloat(),in.readFloat(),in.readFloat(),in.readFloat(),in.readUnsignedByte(),in.readUnsignedByte());
                        double u=Math.max(Math.abs(b.x0()),Math.abs(b.x1())),v=Math.max(Math.abs(b.y0()),Math.abs(b.y1())),
                               w=Math.max(Math.abs(b.z0()),Math.abs(b.z1()));
                        radius=Math.max(radius,(u*u+v*v+w*w)*scale*scale);
                    }
                    var center=Vec3.atBottomCenterOf(pos).add(x,y,z);
                    double r=Math.sqrt(radius);
                    if((motion&127)==7||(motion&127)==13||(motion&127)==15)r+=Math.abs(amount)+.05;
                    if((motion&127)==8)r*=1+Math.abs(amount);
                    if((motion&127)==9||(motion&127)==11)r+=3*Math.abs(amount);
                    if(motion==82||motion==19||motion==20)r+=Math.abs(amount);
                    var sweep=new AABB(center,center).inflate(r+.115);
                    if(motion==117)sweep=sweep.expandTowards(0,21,0);
                    if(motion==118)sweep=sweep.expandTowards(0,-amount,0);
                    var mesh=SnowRenderer.pack(new SnowRig.Bone[]{new SnowRig.Bone("trim",cubes)});
                    var part=new Part(x,y,z,yaw,roll,pitch,amount,period,offset,scale,motion,cue,sweep,LanternLight.trim(cubes,motion),mesh);
                    if(motion>=96&&motion<128){
                        HOIST.add(new Fitting(center,part));
                    }else if(motion>=64&&motion<96){
                        var probe=BlockPos.containing(center);
                        PASSAGES.add(new Bay(center,probe.above(),probe.below(4),probe,part));
                    }else{
                        box=box.minmax(sweep);
                        parts[count++]=part;
                    }
                }
                if(count>0)values.add(new SetPiece(pos,Arrays.copyOf(parts,count),box,pos.getY()<=-19,wide));
            }
            if(in.read()!=-1)throw new IOException("Unexpected scenery bytes");
            return values.toArray(SetPiece[]::new);
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    static void passages(RenderLevelStageEvent e){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null||mc.level.dimension()!=Level.OVERWORLD||mc.player==null)return;
        Vec3 eye=e.getCamera().getPosition();
        var base=SnowPlay.BASE;
        if(Math.abs(eye.x-base.getX()-53)>94||Math.abs(eye.z-base.getZ()+46)>84||eye.y< -34||eye.y>77)return;
        var batch=mc.renderBuffers().bufferSource();
        var ps=e.getPoseStack();
        var type=RenderType.entityCutout(SILK);
        com.mojang.blaze3d.vertex.VertexConsumer pen=null;
        double time=mc.level.getGameTime()+(double)e.getPartialTick().getGameTimeDeltaPartialTick(false);
        for(Bay bay:PASSAGES){
            Vec3 centre=bay.centre;
            Part part=bay.part;
            if(centre.distanceToSqr(eye)>32*32||Math.abs(eye.y-centre.y)>12||
               !e.getFrustum().isVisible(part.sweep)||!mc.level.hasChunkAt(bay.cap))continue;
            var cap=mc.level.getBlockState(bay.cap);
            if(!cap.is(Blocks.STRIPPED_DARK_OAK_WOOD)&&!cap.is(Blocks.DARK_OAK_LOG)
                &&!cap.is(Blocks.SEA_LANTERN)&&!cap.is(Blocks.OCHRE_FROGLIGHT))continue;
            var floor=mc.level.getBlockState(bay.floor);
            if(!floor.is(Blocks.STRIPPED_SPRUCE_WOOD)&&!floor.is(Blocks.SPRUCE_STAIRS)&&!floor.is(Blocks.SPRUCE_PLANKS))continue;
            if(!mc.level.getBlockState(bay.probe).isAir())continue;
            if(pen==null)pen=batch.getBuffer(type);
            ps.pushPose();
            ps.translate(centre.x-eye.x,centre.y-eye.y,centre.z-eye.z);
            if(part.yaw!=0)ps.mulPose(Axis.YP.rotationDegrees(part.yaw));
            double phase=(time/part.period+part.offset)%1;
            switch(part.motion&63){
                case 1->ps.mulPose(Axis.ZP.rotationDegrees((float)Math.sin(phase*Math.PI*2)*part.amount));
                case 3->ps.mulPose(Axis.ZP.rotationDegrees((float)phase*part.amount));
                case 18->ps.translate(part.amount*Math.sin(phase*Math.PI*2),0,0);
            }
            if(part.scale!=1)ps.scale(part.scale,part.scale,part.scale);
            int light=LevelRenderer.getLightColor(mc.level,bay.probe);
            int fill=LightTexture.pack(Math.max(10,LightTexture.block(light)),LightTexture.sky(light));
            Tool.renderer.draw(ps.last(),pen,ID,part.mesh,fill,OverlayTexture.NO_OVERLAY);
            ps.popPose();
        }
        if(pen!=null)batch.endBatch(type);
    }
    // The hoist is a read-only reflection of the real centre slab. No passenger
    // replication or block writes. Both stops and all occupants see the same dial.
    private static final class Hoist {
        private static final BlockPos HUB=SnowPlay.at(24,-7,57);
        private static final BlockPos[] WELL=new BlockPos[22];
        static {
            for(int i=0;i<WELL.length;i++)WELL[i]=SnowPlay.at(24,i-19,57);
        }
        private static final class State {
            final LiftIndicator needle=new LiftIndicator();
            long tick=Long.MIN_VALUE;
            int deck=-1;
            double reading=-1;
            void read(Level w,double t){
                long clock=w.getGameTime();
                if(!w.hasChunkAt(HUB)){tick=Long.MIN_VALUE;deck=-1;}
                else if(tick!=clock){
                    tick=clock;
                    deck=LiftIndicator.deck(y->{
                        var block=w.getBlockState(WELL[y+19]);
                        if(block.isAir())return 0;
                        if(block.is(Blocks.WAXED_CUT_COPPER))return 2;
                        if(block.is(Blocks.WAXED_CUT_COPPER_SLAB)&&
                           block.getValue(net.minecraft.world.level.block.SlabBlock.TYPE)==
                                net.minecraft.world.level.block.state.properties.SlabType.BOTTOM)return 1;
                        return -1;
                    });
                }
                reading=needle.sample(deck,t);
            }
        }
        static final java.util.WeakHashMap<Level,State> records=new java.util.WeakHashMap<>();
        static int step;
        static double halfStep;
        static void observe(Level w,Vec3 eye,double t){
            step=-1;
            if(HUB.distToCenterSqr(eye)>37*37)return;
            State state=records.computeIfAbsent(w,key->new State());
            state.read(w,t);
            step=state.deck;
            halfStep=state.reading;
        }
        static void draw(RenderLevelStageEvent e,Vec3 eye,com.mojang.blaze3d.vertex.VertexConsumer pen,int fill){
            var ps=e.getPoseStack();
            for(var component:HOIST){
                Part p=component.part;
                if(!e.getFrustum().isVisible(p.sweep))continue;
                Vec3 pos=component.centre;
                ps.pushPose();
                ps.translate(pos.x-eye.x,pos.y-eye.y,pos.z-eye.z);
                switch(p.motion&31){
                    case 21->ps.translate(0,step*.5,0);
                    case 22->ps.scale(1,p.amount-step*.5f,1);
                    case 23->ps.mulPose(Axis.ZP.rotationDegrees((float)((p.amount*halfStep*.5)%360)));
                }
                Tool.renderer.draw(ps.last(),pen,ID,p.mesh,fill,OverlayTexture.NO_OVERLAY);
                ps.popPose();
            }
        }
    }
    private static final class Tool {
        static final SnowRenderer renderer=new SnowRenderer();
    }
    static void theatre(RenderLevelStageEvent e){
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null||mc.level.dimension()!=Level.OVERWORLD||mc.player==null)return;
        Vec3 eye=e.getCamera().getPosition();
        var base=SnowPlay.BASE;
        if(Math.abs(eye.x-base.getX()-53)>152||Math.abs(eye.z-base.getZ()+27)>157||eye.y< -101||eye.y>151)return;
        var batch=mc.renderBuffers().bufferSource();
        var ps=e.getPoseStack();
        var type=RenderType.entityCutout(SILK);
        float partial=e.getPartialTick().getGameTimeDeltaPartialTick(false);
        Hoist.observe(mc.level,eye,mc.level.getGameTime()+(double)partial);
        boolean painted=Hoist.step>=0;
        if(painted){
            Hoist.draw(e,eye,batch.getBuffer(type),LightTexture.pack(12,0));
        }
        for(var set:SETS){
            var anchor=set.anchor;
            if(!e.getFrustum().isVisible(set.box))continue;
            double distance=anchor.distToCenterSqr(eye);
            boolean entrance=anchor.getY()==68;
            boolean panorama=set.wide&&eye.y<59&&eye.z>=base.getZ()-39&&distance<=114*114;
            boolean near=(entrance&&eye.y>54&&distance<=96*96)
                    ||(distance<=(set.hall?67*67:27*27)&&(set.hall||Math.abs(eye.y-anchor.getY())<=9));
            if(!near&&!panorama||!mc.level.hasChunkAt(anchor))continue;
            if(!(mc.level.getBlockEntity(anchor) instanceof SnowDecor.Prop prop)||prop.rig==null)continue;
            if(entrance&&!prop.rig.code.equals("00_01")&&distance>27*27)continue;
            int light=LevelRenderer.getLightColor(mc.level,anchor);
            ps.pushPose();
            ps.translate(anchor.getX()+.5-eye.x,anchor.getY()-eye.y,anchor.getZ()+.5-eye.z);
            draw(set,near,panorama,Tool.renderer,prop,ps,batch,light,OverlayTexture.NO_OVERLAY,partial);
            ps.popPose();
            painted=true;
        }
        if(painted)batch.endBatch(type);
    }
    static int reflector(SnowDecor.Prop prop){
        var pos=prop.getBlockPos();
        var key=pos.offset(pos.getY()==37?-2:-3,2,0);
        var state=prop.getLevel().getBlockState(key);
        return state.is(Blocks.RED_TERRACOTTA)?1:state.is(Blocks.ORANGE_TERRACOTTA)?2:
            state.is(Blocks.OCHRE_FROGLIGHT)?3:state.is(Blocks.SEA_LANTERN)?4:0;
    }
    private static boolean show(int cue,int beat,SnowDecor.Prop prop,int signals){
        if(cue==0)return true;
        if(cue<4)return beat>=cue&&beat<4;
        if(cue==4)return beat==4;
        if(cue==5)return (prop.shutters&1)!=0;
        if(cue==6)return (prop.shutters&2)!=0;
        if(cue==7)return prop.shutters==3;
        if(cue==8)return prop.shutters!=0;
        if(cue==9)return prop.motion!=null&&"light_warmup".equals(prop.motion.name());
        if(cue>=30)return cue==30+BoxLights.light();
        if(cue>=20)return signals==cue-20;
        int cell=cue-10;
        return prop.bill>0&&((prop.bill>>((cell/3)*2))&3)==cell%3+1;
    }
    private static final BlockPos CASE=SnowPlay.at(97,3,78);
    private static final BlockPos[] WINDOWS={SnowPlay.at(91,5,79),SnowPlay.at(92,5,79),SnowPlay.at(93,5,79)};
    private static final java.util.WeakHashMap<SnowDecor.Prop,Axle> hinges=new java.util.WeakHashMap<>();
    private static final class Axle {
        double clock=Double.NaN,start,value,from,goal;
        float read(SnowDecor.Prop prop,double now){
            if(now==clock)return (float)value;
            int k=0;
            if(CASE.equals(prop.getBlockPos())){
                // The three lamps on both real drives already count down in eight-second steps.
                for(var p:WINDOWS)if(prop.getLevel().getBlockState(p).is(Blocks.SEA_LANTERN))k++;
            }else{
                for(int i=0;i<7;i++){
                    var state=prop.getLevel().getBlockState(FlyRail.dial(i));
                    if(state.is(Blocks.SEA_LANTERN)||state.is(Blocks.OCHRE_FROGLIGHT)){k=i-3;break;}
                }
            }
            if(!Double.isFinite(clock)||now<clock||now-clock>12){
                from=goal=value=k;start=now;
            }else if(goal!=k){from=value;goal=k;start=now;}
            double t=Math.min(1,(now-start)/5.5);
            value=from+(goal-from)*t*t*(3-2*t);
            clock=now;
            return (float)value;
        }
    }
    private static void draw(SetPiece set,boolean near,boolean panorama,SnowRenderer renderer,
                     SnowDecor.Prop prop,PoseStack ps,MultiBufferSource buffers,int light,int overlay,float partial){
        var anchor=set.anchor;
        var client=Minecraft.getInstance();
        double time=prop.getLevel().getGameTime()+(double)partial;
        int beat=prop.rig.code.equals("02_03")?reflector(prop):0;
        int signals=0;
        if(prop.rig.code.equals("04_01")){
            var lamp=prop.getLevel().getBlockState(anchor.offset(-3,4,2));
            if(lamp.is(Blocks.REDSTONE_BLOCK))signals=1;
            if(lamp.is(Blocks.SHROOMLIGHT))signals=2;
            if(lamp.is(Blocks.SEA_LANTERN))signals=3;
        }
        boolean gauge=(panorama&&anchor.equals(FlyRail.HOOK))||(near&&anchor.equals(CASE));
        float axle=gauge?hinges.computeIfAbsent(prop,p->new Axle()).read(prop,time):0;
        if(panorama&&anchor.equals(FlyRail.HOOK))BoxLights.head(true,time);
        float power=SnowRenderer.illumination(prop.motion,prop.age(partial));
        int fill=LightTexture.pack(Math.max(11,LightTexture.block(light)),LightTexture.sky(light));
        // A single support can carry the far side of a bridge and a gear behind the viewer.
        // Each cached bound contains the entire hinge sweep, including all seven axle positions.
        var frustum=client.levelRenderer.getFrustum();
        var pen=buffers.getBuffer(RenderType.entityCutout(SILK));
        for(var part:set.parts){
            if(part.motion>=128?!panorama:!near)continue;
            if((part.motion==19||part.motion==20)&&Hoist.step<0)continue;
            if(!show(part.cue,beat,prop,signals)||frustum!=null&&!frustum.isVisible(part.sweep))continue;
            ps.pushPose();
            ps.translate(part.x,part.y,part.z);
            float yaw=part.yaw,roll=part.roll,pitch=part.pitch;
            double phase=(time/part.period+part.offset)%1;
            switch(part.motion&127){
                case 19->ps.translate(0,(Hoist.halfStep/21.-1)*part.amount,0);
                case 16,17->{
                    var head=BoxLights.head(part.amount>0,time);
                    yaw+=head.yaw;
                    if((part.motion&127)==17)pitch+=head.pitch;
                }
                case 13->{
                    // Two opposing paper silhouette arms on the small shadow stage.
                    double s=phase*Math.PI*2;
                    ps.translate(part.amount*Math.sin(s),.027*Math.cos(s*2),0);
                    roll+=6.2f*Math.sin(s*3);
                }
                case 14->{
                    // Hanging vanities do not light simultaneously.
                    if(prop.motion==null) {ps.popPose();continue;}
                    double u=Math.clamp(prop.age(partial)/prop.motion.ticks()*1.7-part.offset,0.,1.);
                    if(u<.02){ps.popPose();continue;}
                    ps.scale((float)u,(float)u,1f);
                }
                case 15->{
                    if(prop.motion!=null&&"drop_return".equals(prop.motion.name())){
                        double u=Math.clamp(prop.age(partial)/prop.motion.ticks(),0.,1.);
                        ps.translate(0,-part.amount*Math.sin(u*Math.PI),0);
                    }
                }
                case 12->{
                    if(prop.motion!=null){
                        double t=Math.clamp(prop.age(partial)/prop.motion.ticks(),0.,1.);
                        double k=switch(prop.motion.name()){
                            case "part"->t;
                            case "close"->1-t;
                            default->0;
                        };
                        k=Math.clamp(k*1.6-part.offset*1.6,0.,1.);
                        roll+=part.amount*(float)(k*k*(3-2*k));
                    }
                }
                case 9->ps.translate(0,0,axle*part.amount);
                case 10->roll+=part.amount*axle;
                case 11->ps.translate(0,axle*part.amount,0);
                case 7->ps.translate(0,Math.sin(phase*Math.PI*2)*part.amount,0);
                case 8->ps.scale(1,1+(float)Math.sin(phase*Math.PI*2)*part.amount,1);
                case 1->roll+=(float)Math.sin(phase*Math.PI*2)*part.amount;
                case 2->yaw+=(float)Math.sin(phase*Math.PI*2)*part.amount;
                case 3->roll+=phase*part.amount;
                case 5->roll+=power*part.amount;
                case 6->{
                    // The freight winch turns with the visible slide, then reverses.
                    if(prop.motion!=null){
                        double t=Math.clamp(prop.age(partial)/prop.motion.ticks(),0.,1.);
                        double k=switch(prop.motion.name()){
                            case "slide"->t;
                            case "return"->1-t;
                            default->0;
                        };
                        roll+=part.amount*k*k*(3-2*k);
                    }
                }
            }
            if(yaw!=0)ps.mulPose(Axis.YP.rotationDegrees(yaw));
            if(part.motion==20)ps.translate((Hoist.halfStep/21.-1)*part.amount,0,0);
            if(roll!=0)ps.mulPose(Axis.ZP.rotationDegrees(roll));
            if(pitch!=0)ps.mulPose(Axis.XP.rotationDegrees(pitch));
            if(part.scale!=1)ps.scale(part.scale,part.scale,part.scale);
            LanternLight.trim(anchor,part.panes,part.x,part.y,part.z,yaw,roll,pitch,part.scale);
            renderer.draw(ps.last(),pen,ID,part.mesh,fill,overlay);
            ps.popPose();
        }
    }
}
