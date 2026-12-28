package frostbases.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import frostbases.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.network.PacketDistributor;

import static frostbases.PowerType.*;

/** Pick the moving object the player can see. Show a short local use legend after
 * a steady look. No per-frame network traffic, persistent HUD, markers or remote data. */
@EventBusSubscriber(modid=FrostBases.ID,value=Dist.CLIENT)
public final class WorkshopAim {
    private record Focus(PowerNode node,String verb,ControlFace.Target control,Vec3 point,GateTravel.Hit leaf) {}
    private static Focus focus;
    private static double since;
    private static Vec3 anchor;
    private static boolean pressed;
    private static PowerNode pulling;
    private static ToolStroke cutting;
    static boolean pressingCutters(){return cutting!=null;}
    // Allow vanilla held-use requests only for the SAME visible cutter job.
    // The server alone determines ownership, elapsed time and the cost.
    // A changed arm, damage to the tool or a new selection ends this stroke.
    private record ToolStroke(PowerNode node, int slot, int wear, int arm) {
        static ToolStroke pick(Minecraft mc,Focus f) {
            var tool=mc.player.getMainHandItem();
            if(f==null || !Part.CUTTERS.is(tool) ||
                    !("splice".equals(f.verb) || "cut_terminal".equals(f.verb)))return null;
            int side=-1;
            if(f.node.type()==CABLE){
                var delta=f.point.subtract(f.node.getBlockPos().getCenter());
                side=net.minecraft.core.Direction.getNearest(delta.x,delta.y,delta.z).ordinal();
                if(Math.max(Math.abs(delta.x),Math.max(Math.abs(delta.y),Math.abs(delta.z)))<.2)side=-2;
            }
            return new ToolStroke(f.node,mc.player.getInventory().selected,tool.getDamageValue(),side);
        }
    }
    private static final MultiBufferSource.BufferSource INK=MultiBufferSource.immediate(new ByteBufferBuilder(4096));
    private static boolean available(Minecraft mc) {
        return mc.level!=null && mc.player!=null && mc.getCameraEntity()==mc.player && mc.screen==null &&
            mc.hitResult!=null && mc.player.isAlive() && !mc.player.isSpectator();
    }
    static boolean feeding(PowerNode n) {
        return focus!=null && focus.node==n && "feed".equals(focus.verb);
    }

    // Only public mechanical state. Never ask the server about a person's rights
    // while looking at a block. The interaction itself is still checked in Station.
    private static String instrument(PowerNode n,ItemStack hand,boolean sneak){
        var type=n.type();int bits=n.dial(),mode=bits>>7&15;
        boolean armed=(bits&1)!=0,live=(bits&2)!=0,lit=(bits&4)!=0;
        if(type==NOTICES)return hand.is(Items.PAPER)?"post":hand.isEmpty()?"notice":null;
        if(type==BOOSTER && hand.isEmpty())return "settings";
        if((type==SLUICE || type==CISTERN) && !sneak){
            if(hand.is(Items.WATER_BUCKET))return "bucket_in";
            if(hand.is(Items.BUCKET))return "bucket_out";
            if(type==CISTERN)return hand.isEmpty()?"settings":null;
            if(Part.TESTER.is(hand))return "basin";
            if(hand.isEmpty())return "tank";
        }
        if(type==LAST_SEAL){
            if(!sneak && hand.isEmpty() && lit && (bits>>11&7)==2 && (bits>>14&31)>0)return "cancel";
            return hand.isEmpty()?"checkseal":Part.CASSETTE.is(hand)?"charge_seal":null;
        }
        if((type==MOTH || type==SNARE) && Part.CUTTERS.is(hand) && armed)return "nick";
        if(type==MOTH){
            if(hand.getItem() instanceof Finder)return "wake";
            if(Part.TESTER.is(hand))return "sector";
            return !hand.isEmpty()?null:sneak?"sweep":armed?"off":"coil";
        }
        if(sneak)return hand.isEmpty()?"settings":null;
        if(!hand.isEmpty()){
            if(LineProbe.selector(hand))return type.detector() || type.guard() || type==DIFFUSER?"sector":"lens";
            if(hand.is(Items.NAME_TAG) && hand.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME))return "signpost";
            if(type==DIFFUSER){
                if(Part.CUTTERS.is(hand) && lit)return "nick";
                if(FrostBases.portion(hand))return "dose";
                if(hand.is(Items.POTION))return "pour";
            }
            if(type==SENTRY && hand.is(Items.SNOWBALL) || type==SNARE && hand.is(Items.STRING))return "refill";
            return null;
        }
        String flip=armed?"off":"on";
        return switch(type){
            case VIEWER -> "see";
            case PATROL -> lit && armed?"ack":"patrol";
            case ESCAPE -> !armed?flip:lit?"restore":"pull";
            case PERISCOPE -> live?"pan":flip;
            case SEQUENCER -> lit && (mode>=4 && mode<=6 || mode==9 || mode==10)?"relay":flip;
            case SENTRY,SNARE -> armed?"standby":"arm";
            case DIFFUSER -> !armed?"arm":lit?"stop":mode!=0 || !live?flip:
                (bits>>23&63)==0 || (bits&ControlFace.COOLING)!=0?"cool":"puff";
            default -> flip;
        };
    }

    private static Focus find(Minecraft mc) {
        if (!available(mc)) return null;
        var p=mc.player;
        Vec3 eye=p.getEyePosition(mc.getTimer().getGameTimeDeltaPartialTick(true));
        var hr=mc.hitResult;
        Vec3 end=hr.getLocation(),ray=end.subtract(eye);
        if (CloseLeaf.accepts(p) && ray.lengthSqr()>1.e-6) {
            double reach=Math.min(p.blockInteractionRange(),ray.length());
            var leaf=GateRenderer.pick(mc,eye,ray.normalize(),reach);
            if (leaf!=null) return new Focus(leaf.node(),"shut",null,leaf.point(),leaf);
        }
        if (!(hr instanceof BlockHitResult hit) || hr.getType()!=HitResult.Type.BLOCK) return null;
        var n=ControlFace.root(mc.level,hit.getBlockPos());
        if (n==null) return null;
        var type=n.type();
        var hand=p.getMainHandItem();
        if(LineKey.note()!=null && Part.SPANNER.is(hand))
            return new Focus(n,p.isShiftKeyDown()?"cancel_key":"set_key",null,end,null);
        if(p.isShiftKeyDown() && Part.SPANNER.is(hand) && type!=SECRET)
            return new Focus(n,"quick_remove",null,end,null);
        if(type.air())return null;
        if(type.trap()){
            int phase=TrapGeometry.phase(n.dial());
            String action=hand.isEmpty()?"settings":null;
            if(hand.isEmpty()){
                if(type==CUT_GATE && (phase==TrapGeometry.DOWN || phase==TrapGeometry.STRIKE || phase==TrapGeometry.WIND_UP))
                    action="pull_grille";
                if(type==DROP_FLOOR && p.getEyeY()<n.getBlockPos().getY()+.8)action="lift_leaf";
            }else if(!p.isShiftKeyDown()){
                if(Part.wrench(hand))action=(n.dial()&1)==0?"trap_turn":"trap_stop";
                else if(LineProbe.selector(hand))action="sector";
                else if(type==PAINT_JET && hand.getItem() instanceof DyeItem)action=(n.dial()&1)==0?"ink_box":"trap_stop";
                else if(type==DROP_FLOOR && PowerKit.floorSample(hand))action=(n.dial()&1)==0?"floor_skin":"trap_stop";
            }
            return action==null?null:new Focus(n,action,null,end,null);
        }
        if(!p.isShiftKeyDown() && (Part.wrench(hand) || type.portable() && (Part.PACK.is(hand) || Part.RADIO.is(hand)) || type==DISPATCH && Part.AERIAL.is(hand))){
            if(type==SECRET || n.lined() && type==CABLE)return null;
            if(type==INLET)return new Focus(n,n.outbound()?"takein":"sendout",null,end,null);
            return new Focus(n,type.embedded() || type.portable()?"mount":"settings",null,end,null);
        }
        if(type.plant()){
            if(type==FABRICATOR && !p.isShiftKeyDown()){
                if(frostbases.Pattern.component(hand))return new Focus(n,"offer_part",null,end,null);
                if(hand.isEmpty()){
                    var tray=ControlFace.pick(n,eye,hit);
                    if(tray!=null)return new Focus(n,(n.displayedTool()&8)!=0?"collect":"check_tray",tray,end,null);
                }
            }
            if(type==CHARGER && hand.isEmpty() && n.displayedTool()!=0 && !p.isShiftKeyDown())return new Focus(n,"retrieve",null,end,null);
            if(type==CHARGER && Part.chargeable(hand))
                return new Focus(n,"dock",null,end,null);
            return hand.isEmpty()?new Focus(n,type==SHREDDER?"press":type==FABRICATOR?"assemble":"bench",null,end,null):null;
        }
        if(n.lined() && !p.isShiftKeyDown() && (type==CABLE || n.front()!=hit.getDirection()) &&
            !Part.TESTER.is(hand) && !Part.CUTTERS.is(hand))return null;
        if(type.turret()){
            // Let the muzzle, feed and pennant tell the story during a
            // cycle. An empty hand pointed at the barrel is not using a
            // control. Keep the actual handle and servicing tools usable.
            var u=TurretHandle.pick(n,eye,hit);
            if(u==null && hand.isEmpty() && !p.isShiftKeyDown() && (n.dial()>>>7&7)!=0)return null;
            if(u!=null && !p.isShiftKeyDown()){
                boolean charge=(type==LANCER || type==RATCHET) && Part.ROUND.is(hand);
                boolean hot=type==TORCHJET && hand.is(net.minecraft.world.item.Items.FIRE_CHARGE);
                String key=SabotageMenu.tool(hand)?"sabotage":Part.CUTTERS.is(hand)?(u.x()<8?"cut_terminal":"find_terminal"):
                    charge || hot?(u.x()<8?"gun_tray":(n.dial()&1)!=0?"gun_safe":hot?"gun_fuel":"gun_round"):
                    hand.isEmpty() && u.x()<8?((n.dial()&1)==0?"on":"off"):"settings";
                return new Focus(n,key,u,end,null);
            }
            return hand.isEmpty()?new Focus(n,"settings",null,end,null):null;
        }
        if (type.station()){
            if(type.sabotageable() && SabotageMenu.tool(hand) && !p.isShiftKeyDown()){
                var pilot=ControlFace.pick(n,eye,hit);
                return pilot==null?null:new Focus(n,"sabotage",pilot,end,null);
            }
            if(type==ESCAPE && !p.isShiftKeyDown() && ControlFace.canFlush(n.dial()>>7&15,hand)){
                var bar=(n.dial()&1)==0?null:ControlFace.pick(n,eye,hit);
                return new Focus(n,bar==null?"settings":(n.dial()&4)!=0?"restore":"pull",bar,end,null);
            }
            if(type==SLUICE && !p.isShiftKeyDown() && Part.CUTTERS.is(hand)){
                int phase=n.dial()>>11&7;
                if(phase<1 || phase>3)return null;
                var wheel=ControlFace.pick(n,eye,hit);
                if(wheel!=null && wheel.button()==ControlFace.RETURN)return new Focus(n,"emergency",wheel,end,null);
                boolean stop=wheel!=null && (n.dial()&1)!=0 && phase<3;
                return new Focus(n,stop?"break_feed":"bypass",stop?wheel:null,end,null);
            }
            if(type==SLUICE && !p.isShiftKeyDown() && hand.isEmpty()){
                var wheel=ControlFace.pick(n,eye,hit);
                if(wheel!=null){
                    int phase=n.dial()>>11&7;
                    boolean rear=wheel.button()==ControlFace.RETURN;
                    String action=phase==4 || rear && (phase==0 || phase==5)?"tank":
                        rear?"recover":phase==0?"flood":phase==5?"cancel":"return_water";
                    return new Focus(n,action,wheel,end,null);
                }
            }
            if(type==DIFFUSER && !p.isShiftKeyDown() && hand.isEmpty()){
                var tap=ControlFace.pick(n,eye,hit);
                if(tap==null)return new Focus(n,"settings",null,end,null);
                return new Focus(n,tap.button()==ControlFace.FILL?((n.dial()&ControlFace.TAP_OPEN)==0?"tap":"tapseal"):
                    instrument(n,hand,false),tap,end,null);
            }
            if(hand.isEmpty() && !p.isShiftKeyDown()){
                if(type==SNARE || type==SENTRY && (n.dial()&1)==0 && (n.dial()>>23&63)==0)
                    return new Focus(n,type.guard() && (n.dial()&1)==0 && (n.dial()>>23&63)==0?"supply":"settings",null,end,null);
                if(ControlFace.pilot(type)){
                    var key=ControlFace.pick(n,eye,hit);
                    return new Focus(n,key==null?"settings":instrument(n,hand,false),key,end,null);
                }
            }
            String key=instrument(n,hand,p.isShiftKeyDown());
            return key==null?null:new Focus(n,key,null,end,null);
        }
        if (p.isShiftKeyDown()) return null;
        if (hand.isEmpty() && InatorButton.pointsAt(n,eye,hit)) {
            var f=InatorButton.fitting(n);
            return new Focus(n,"danger",new ControlFace.Target(-2,f.x(),f.y(),f.z()-1.89*f.size(),
                f.size()*4.1,f.size()*4.1,0),end,null);
        }
        if (type.door()) {
            if (GateBlock.open(n.getBlockState()))
                return !n.closing() && CloseLeaf.accepts(p)?new Focus(n,"shut",null,end,null):null;
            // Do not identify a hidden door, a knock, a visitor or a frame.
            if (type!=SECRET && hand.isEmpty()) return new Focus(n,"open",null,end,null);
            return null;
        }
        if (type==CABLE && Part.CUTTERS.is(hand))return new Focus(n,"splice",null,end,null);
        if (!p.isShiftKeyDown() && LineProbe.selector(hand)){
            if(LineProbe.supports(type))return new Focus(n,"trace",null,end,null);
        }
        if(type==CABLE && hand.isEmpty() && !p.isShiftKeyDown())return new Focus(n,"branch",null,end,null);
        if (type==CABLE || type.access()) return null;
        boolean fuel=type.engine() && PowerNode.fuel(hand);
        if (!ControlFace.acceptsHand(type,hand)) return null;
        var t=ControlFace.pick(n,eye,hit);
        String action;
        if (t==null) {
            if (type==CRANK) action="turn";
            else if (type==CALL) action="call";
            else if (type==LAMP) action=n.armed()?"off":"on";
            else if (fuel) action="feed";
            else if (type.engine() && n.armed() && n.face()==PowerNode.Face.LOW) action="empty";
            else action=type.engine()?"furnace":"inspect";
        } else if (type.engine()) action=n.armed()?"stop":"start";
        else if (type==DISTRIBUTOR) action=switch(t.button()) {
            case 1->"left";case 2->"top";default->"right";
        };
        else if (type==INLET && t.button()==5) action="limit";
        else if (type==METER) action=n.automatic()?"manual":"auto";
        else action=n.armed()?"off":"on";
        return new Focus(n,action,t,end,null);
    }

    @SubscribeEvent public static void release(ClientTickEvent.Post e) {
        var mc=Minecraft.getInstance();
        if (!mc.options.keyUse.isDown() || mc.level==null) { pressed=false; keyHeld=false; pulling=null; cutting=null; }
        if(cutting!=null && (!available(mc) || cutting.node.isRemoved())){
            cutting=null;pressed=mc.options.keyUse.isDown();
        }
        if(mc.level==null || mc.player==null || !Part.SPANNER.is(mc.player.getMainHandItem())) LineKey.leave();
        if (focus!=null && (focus.node.isRemoved() || mc.level!=focus.node.getLevel() || mc.screen!=null)) focus=null;
    }

    private static boolean keyHeld;
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void stencil(InputEvent.InteractionKeyMappingTriggered event) {
        if(!event.isUseItem())return;
        var mc=Minecraft.getInstance();
        if(!available(mc))return;
        var s=LineKey.note();
        if(!keyHeld && (s==null || !Part.SPANNER.is(mc.player.getMainHandItem())))return;
        event.setCanceled(true);
        event.setSwingHand(false);
        if(keyHeld || event.getHand()!=InteractionHand.MAIN_HAND || s==null)return;
        keyHeld=mc.options.keyUse.isDown();
        var pos=mc.hitResult instanceof BlockHitResult h?h.getBlockPos():net.minecraft.core.BlockPos.ZERO;
        PacketDistributor.sendToServer(new LineKey.Tap(s.seq(),mc.player.isShiftKeyDown(),pos));
    }
    @SubscribeEvent(priority=EventPriority.LOW)
    public static void press(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || event.getHand()!=InteractionHand.MAIN_HAND) return;
        var mc=Minecraft.getInstance();
        if (!available(mc)) return;
        // A held use key repeats every four ticks. The newly exposed wall (or
        // housing where the switch used to be) must not receive the second click.
        if (pressed) { event.setSwingHand(false); event.setCanceled(true); return; }
        Focus f=find(mc);
        if (cutting!=null) {
            if(cutting.equals(ToolStroke.pick(mc,f)))return;
            cutting=null;pressed=mc.options.keyUse.isDown();
            event.setSwingHand(false);event.setCanceled(true);return;
        }
        // Keep the ordinary repeat cadence only while pulling this handle.
        // On release the same click must not operate a switch behind the bars.
        if(pulling!=null && (f==null || f.node!=pulling || !"pull_grille".equals(f.verb))){
            pulling=null;pressed=mc.options.keyUse.isDown();
            event.setSwingHand(false);event.setCanceled(true);return;
        }
        if(f!=null && "pull_grille".equals(f.verb)){
            pulling=mc.options.keyUse.isDown()?f.node:null;return;
        }
        if (f==null) {
            // A covered door must look exactly like the adjacent wall. Suppress
            // repeats after a single click without adding an identifying hint.
            if (mc.hitResult instanceof BlockHitResult h && h.getType()==HitResult.Type.BLOCK &&
                    mc.player.getMainHandItem().isEmpty() && !mc.player.isShiftKeyDown()) {
                var n=ControlFace.root(mc.level,h.getBlockPos());
                if (n!=null && n.type()==SECRET) pressed=mc.options.keyUse.isDown();
            }
            return;
        }
        if(mc.options.keyUse.isDown() && (cutting=ToolStroke.pick(mc,f))!=null)return;
        if (f.node.type()!=CRANK || f.verb.equals("danger")) pressed=mc.options.keyUse.isDown();
        if (f.leaf==null) return; // Normal block inputs still take the vanilla path.
        event.setCanceled(true);
        if (f.node.closing()) { event.setSwingHand(false); return; }
        event.setSwingHand(true);
        PacketDistributor.sendToServer(CloseLeaf.from(f.leaf));
    }
    @SubscribeEvent public static void outline(RenderHighlightEvent.Block e) {
        if (focus!=null && (focus.leaf!=null || focus.control!=null) && focus.node.getLevel()==Minecraft.getInstance().level)
            e.setCanceled(true);
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent e) {
        if (e.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        var mc=Minecraft.getInstance();
        if(available(mc) && LineKey.note()==null && AirGuide.draw(mc,e,INK)){focus=null;INK.endBatch();return;}
        var current=find(mc);
        if (available(mc) && !mc.options.hideGui && !mc.isPaused() && !mc.options.keyUse.isDown()) {
            if(current==null){
                // A finished chalk drawing is not a focused installed mechanism.
                if(!GateSketch.draw(mc,e,INK,null))WorkSketch.draw(mc,e,INK);
            }else if(current.verb.equals("reverse")) GateSketch.draw(mc,e,INK,current.node);
        }
        if (current==null || current.verb.equals("trace") && ProbeRenderer.tracing()) { focus=null; return; }
        double tick=mc.level.getGameTime()+e.getPartialTick().getGameTimeDeltaPartialTick(true);
        if (focus==null || current.node!=focus.node || !current.verb.equals(focus.verb) ||
                tick<since || tick-since>=54 && anchor.distanceToSqr(current.point)>.22) {
            since=tick;
            anchor=current.point;
        }
        focus=current;
        if (mc.options.hideGui || mc.isPaused() || mc.options.keyUse.isDown() || current.node.closing()) return;
        Vec3 camera=e.getCamera().getPosition();
        var pose=e.getPoseStack();
        if (current.control!=null) corners(current.node,current.control,pose,camera,1);
        else if (current.node.type().engine() && !current.node.armed()) {
            double elapsed=current.node.feedAge(tick);
            // After the briquette drops, the hand is still pointing at the mouth.
            // Two brief glints on the actual grip lead the eye to the next action.
            if (elapsed>=8 && elapsed<42 && current.node.front().getAxis().isHorizontal()) {
                float pulse=(float)Math.abs(Math.sin((elapsed-8)*Math.PI/17));
                corners(current.node,ControlFace.lever(current.node.series(),0),pose,camera,pulse);
            }
        }
        double age=tick-since;
        if (age>=5 && age<54) {
            var key=mc.options.keyUse.isDefault()?Component.translatable("power.frostbases.aim.rmb"):
                mc.options.keyUse.getTranslatedKeyMessage();
            var message=current.verb.equals("cancel_key")?Component.literal("Освободить ключ · ").append(key):
                current.verb.equals("set_key") && LineKey.note()!=null?
                Component.literal(LineKey.supported(current.node.type())?LineKey.note().label()+" · Настроить · ":"Shift + ПКМ · Отмена").append(
                    LineKey.supported(current.node.type())?key:Component.empty()):
                Component.translatable("power.frostbases.aim."+current.verb,key);
            int tint=current.verb.equals("danger")?0xffffa781:current.control!=null?0xffffd990:0xfff3e5bf;
            legend(mc,e,current.point.subtract(camera),message,tint);
        }
        INK.endBatch();
    }

    static void legend(Minecraft mc,RenderLevelStageEvent e,Vec3 delta,Component message,int tint) {
        // Normal depth testing keeps the label on this side of the wall.
        if (delta.lengthSqr()<=.015) return;
        var pose=e.getPoseStack();
        // Keep the text in front of the nearby chalk lines. Preserve its angular size.
        double factor=mc.player.getMainHandItem().getItem() instanceof BlockItem?.55:.84;
        float scale=(float)Math.clamp(delta.length()*.00345*factor/.84,.0014,.022);
        var pos=delta.scale(factor);
        pose.pushPose();
        pose.translate(pos.x,pos.y,pos.z);
        pose.mulPose(e.getCamera().rotation());
        pose.scale(scale,-scale,scale);
        // A label below a floor hit would be buried underneath the opaque
        // surface. Draw it on the free side, retaining normal depth testing.
        if (mc.hitResult instanceof BlockHitResult hit && hit.getDirection()==net.minecraft.core.Direction.UP)
            pose.translate(0,-60,0);
        // The built-in font plate is drawn after glyphs. In world space
        // that can tint the lettering. Draw the backing first, further away.
        float half=mc.font.width(message)*.5f;
        var backing=INK.getBuffer(RenderType.textBackground());
        strip(pose.last(),backing,-half-5,23,half+5,36,0xd7161515);
        strip(pose.last(),backing,-half-5,25,-half-4,34,tint);
        strip(pose.last(),backing,half+4,25,half+5,34,tint);
        INK.endBatch();
        mc.font.drawInBatch(message,-half,25,tint,false,pose.last().pose(),
            INK,Font.DisplayMode.NORMAL,0,LightTexture.FULL_BRIGHT);
        pose.popPose();
    }
    private static void strip(PoseStack.Pose pose,VertexConsumer pen,float l,float t,float r,float b,int argb) {
        pen.addVertex(pose,l,t,-1).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        pen.addVertex(pose,l,b,-1).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        pen.addVertex(pose,r,b,-1).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
        pen.addVertex(pose,r,t,-1).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
    }
    private static void corners(PowerNode n,ControlFace.Target t,PoseStack pose,Vec3 eye,float pulse) {
        Vec3 origin=Vec3.atCenterOf(n.getBlockPos()).subtract(eye);
        var face=t.button()==ControlFace.RETURN?n.front().getOpposite():n.front();
        if (face.getAxis().isHorizontal() &&
                origin.x*face.getStepX()+origin.z*face.getStepZ()>0) return;
        pose.pushPose();
        pose.translate(origin.x,origin.y,origin.z);
        if (face.getAxis().isVertical()) pose.mulPose(Axis.XP.rotationDegrees(90*face.getStepY()));
        else pose.mulPose(Axis.YP.rotationDegrees(180-face.toYRot()));
        pose.translate((8-t.x())/16,(t.y()-8)/16,(t.z()-8-.41)/16);
        pose.mulPose(Axis.ZP.rotationDegrees(t.rotation()));
        VertexConsumer pen=INK.getBuffer(RenderType.lines());
        float w=(float)(t.width()*.5+.27)/16,h=(float)(t.height()*.5+.27)/16;
        int color=((int)(255*pulse)<<24)|(t.button()<0?0xff8961:0xffdf93);
        for (int u=-1;u<=1;u+=2) for (int v=-1;v<=1;v+=2) {
            line(pose.last(),pen,u*w,v*h,-u*.049f,0,color);
            line(pose.last(),pen,u*w,v*h,0,-v*.042f,color);
        }
        pose.popPose();
    }
    private static void line(PoseStack.Pose pose,VertexConsumer pen,float x,float y,float a,float b,int color) {
        float u=Math.signum(a),v=Math.signum(b);
        pen.addVertex(pose,x,y,0).setColor(color).setNormal(pose,u,v,0);
        pen.addVertex(pose,x+a,y+b,0).setColor(color).setNormal(pose,u,v,0);
    }
}
