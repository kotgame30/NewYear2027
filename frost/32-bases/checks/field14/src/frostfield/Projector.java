package frostfield;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import frostbases.*;
import frostbases.client.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import java.util.ArrayList;
import java.util.List;

import static frostbases.TrapGeometry.*;

/** One paused-world turntable. The device is a new detached client object.
 * Only public display tags are played. No actor, container, item or FE operation
 * is sent to the integrated server, even for the evacuation demonstration. */
final class Projector {
    private final Takes.Take take;
    private final Minecraft mc=Minecraft.getInstance();
    private final EquipmentRenderer cores=new EquipmentRenderer();
    private final PowerRenderer equipment=new PowerRenderer();
    private final BlockEntity prop;
    private final List<SoundInstance> playing=new ArrayList<>();
    private final long epoch;
    private final int span,height;
    private final BlockState state;
    private final String key;
    private CompoundTag applied;
    private float last=-1;
    boolean missing;
    private static <U extends Comparable<U>> BlockState choose(BlockState state,Property<U> p,String value){
        return p.getValue(value).map(v->state.setValue(p,v)).orElse(state);
    }
    private static BlockState choose(BlockState state,String key,String value){
        for(Property<?> p:state.getProperties())if(p.getName().equals(key))return choose(state,p,value);
        return state;
    }
    Projector(Takes.Take take){
        this.take=take;
        key=take.key();
        var block=BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("frostbases",take.device()));
        if(!(block instanceof EntityBlock factory))throw new IllegalArgumentException(take.device());
        var mount=choose(block.defaultBlockState(),"series",take.series().getSerializedName());
        mount=choose(mount,"facing","north");
        mount=choose(mount,"assembled","true");
        mount=choose(mount,"open",Boolean.toString(!key.equals("rebound") && !key.equals("paper")));
        state=mount;
        epoch=mc.level.getGameTime();
        prop=factory.newBlockEntity(mc.player.blockPosition(),state);
        prop.setLevel(mc.level);
        if(prop instanceof PowerNode node){
            switch(key){
                case "weight"->node.illustrate(PowerNode.DisplayMotion.WEIGHT,epoch+59);
                case "briquette"->node.illustrate(PowerNode.DisplayMotion.COAL,epoch+3);
                case "chime"->{
                    node.illustrate(PowerNode.DisplayMotion.RING,epoch+3);
                    node.illustrate(PowerNode.DisplayMotion.CAM,epoch+35);
                }
                case "rebound"->node.illustrate(PowerNode.DisplayMotion.CATCH,epoch+5);
                default->{}
            }
        }
        if(!TheatreCues.project(prop,key))throw new IllegalStateException("Доступен только личный стенд");
        span=prop instanceof Node n?!n.core()?2:1:((PowerNode)prop).type().wide()?2:1;
        height=prop instanceof Node || prop instanceof PowerNode p && (p.type().door() ||
            p.type()==PowerType.BANK || p.type()==PowerType.BATTERY || p.type()==PowerType.CUT_GATE)?2:1;
    }
    void close(){
        for(var clip:playing)mc.getSoundManager().stop(clip);
        playing.clear();
    }
    private void cue(Takes.Sound s,boolean mute){
        var sound=ResourceLocation.fromNamespaceAndPath("frostbases",s.event());
        var sample=mc.getSoundManager().getSoundEvent(sound);
        if(sample==null || sample.getWeight()==0){if(s.personal())missing=true;return;}
        if(mute)return;
        var clip=SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(sound),1f,s.personal()?1f:.38f);
        mc.getSoundManager().play(clip);playing.add(clip);
    }

    private int test(PowerNode n,CompoundTag tag,int tick){
        int impact=switch(n.type()){
            case SHOVE->15;case DROP_FLOOR->13;case TINES->13;case CUT_GATE->20;default->12;
        };
        int release=switch(n.type()){
            case SHOVE->33;case DROP_FLOOR->52;case TINES->34;case CUT_GATE->54;default->21;
        };
        int start=impact-lead(n.type());
        int phase=tick<start?REST:tick<impact?WIND_UP:tick<release?STRIKE:
            tick<release+reverse(n.type())?RETURN:REST;
        int time=phase==WIND_UP?start:phase==STRIKE?impact:release;
        tag.putLong("stroke",epoch+time);
        return 3 | phase<<7 | 14<<10 | 4<<14;
    }
    private void controls(int t){
        CompoundTag tag=new CompoundTag();
        if(prop instanceof Node n){
            Node.Display light=switch(key){
                case "scope"->t<6 || t>=80?Node.Display.OFF:t<28?Node.Display.NORMAL:
                    t<54?Node.Display.ALARM:Node.Display.DAMAGED;
                case "drill"->t>=6 && t<48?Node.Display.ALARM:Node.Display.NORMAL;
                case "standard_bolts","despicable_bolts","phineas_bolts"->t>=2 && t<36?Node.Display.OPEN:Node.Display.NORMAL;
                case "greet","keeper","welcome"->Node.Display.OPEN;
                case "gallery","ridge","office"->t<5?Node.Display.OFF:Node.Display.NORMAL;
                default->Node.Display.NORMAL;
            };
            tag.putByte("display",(byte)light.ordinal());
        }else if(prop instanceof PowerNode n){
            int dials=1|1024|5<<2;
            int bits=3;
            switch(n.type()){
                case TORCHJET,RAILGUN -> {
                    boolean heated=n.type()==PowerType.TORCHJET;
                    int phase=t<3?0:t<(heated?11:32)?1:t<(heated?15:41)?2:t<(heated?39:45)?3:t<78?4:0;
                    int level=heated?(t<15?4:3):t>=41?0:Math.clamp((t-4)*7/28,0,7);
                    int yaw=Math.clamp(22-t*(heated?2:1),0,22);
                    bits|=(128+yaw)<<11 | 64<<19 | phase<<7 | level<<4;
                    if(phase==3)bits|=1<<10;
                    if(phase==4)bits|=1<<26 | Math.clamp((78-t)*7/35,0,7)<<27;
                }
                case DUMMY,LANCER,RATCHET,SQUALL -> {
                    int phase;
                    int yaw=0;int pitch=0;
                    if(n.type()==PowerType.DUMMY){
                        phase=t<4?0:t<16?6:t<27?7:0;
                        if(phase==6){yaw=19;pitch=6;}
                        if(phase==6)bits|=1<<26;
                    }else if(key.equals("load") || key.endsWith("_reload")){
                        phase=0;
                        if(t>3 && t<31)bits|=1<<31;
                        if(t>=43)bits|=1<<30;
                    }else{
                        phase=t<5?0:t<17?1:t<23?2:t<32?3:t<44?4:0;
                        yaw=t<17?-26+2*Math.max(0,t-4):t<47?0:8;
                        pitch=phase==3?6:1;
                        if(phase==4)bits|=1<<26;
                    }
                    bits|=(128+yaw)<<11 | (64+pitch)<<19 | phase<<7 |
                        (key.equals("load") || key.endsWith("_reload")?t<20?1:t<43?3:0:t<23?3:2)<<4;
                }
                case HORN -> {
                    int end=key.equals("salute")?76:44;
                    if(t>=4 && t<end)bits|=4|(key.equals("salute") || key.endsWith("_watch")?2:4)<<11;
                }
                case LOCK,HATCH,SHUTTER -> tag.putLong("openedTick",epoch+4);
                case DISTRIBUTOR -> {
                    // Three real branch contact masks and pilot lamps.
                    int live=t<10 || t>=59?7:t<25 || t>=44?5:1;
                    dials|=live<<6 | 7<<12;
                }
                case DIFFUSER -> {
                    if(key.equals("refill")){
                        if(t>=8)bits|=2<<14 | (8-Math.clamp((t-32)/5,0,5))<<23;
                        if(t>=22 && t<59)bits|=1<<19;
                        if(t>=32 && t<59)bits|=4;
                        break;
                    }
                    bits|=4<<23 | 2<<14;
                    if(!key.equals("taste") && t>=4 && t<13)bits|=4;
                }
                case SLUICE -> {
                    if(t>=3 && t<50)bits|=4 | 2<<11;
                    if(t>=13 && t<50)bits|=PowerNode.FLOWING;
                    bits|=Math.clamp(t-13,0,31)<<14;
                }
                case FABRICATOR -> {
                    if(t>=4 && t<30)dials|=512;
                    tag.putInt("tool",t<30?7:8);
                }
                case CHARGER -> {
                    int finish=key.equals("moon")?61:50;
                    if(t>=5 && t<finish+21)tag.putInt("tool",key.equals("moon")?1:2);
                    if(t>=13 && t<finish)dials|=512;
                    dials=(dials&~60)|Math.clamp((t-8)*10/(finish-8),0,10)<<2;
                }
                case LENS -> bits|=1<<19;
                case BELL -> { if(t>27)bits|=1<<22; if(t>=35 && t<73)bits|=1<<23; }
                case GRILLE -> {
                    if(t>=4 && t<54)bits|=4;
                    if(t>=4 && t<31)bits|=1<<11;
                }
                case SHREDDER -> {if(t>=5 && t<49)dials|=512;}
                case CRANK -> {
                    if(t>=3 && t<33)dials|=512;
                    dials=(dials&~60)|Math.min(10,1+t/4)<<2;
                }
                case GENERATOR,TURBO -> {
                    if(key.equals("revenge"))dials=1;
                    else if(key.equals("weight")){
                        dials=1|(t<30?1024|512|9<<2:0)|(t<59?1<<29:0);
                    }else if(key.equals("briquette") || key.equals("fizz")){
                        if(t>3 && t<62)dials|=512;
                    }else if((key.equals("idea") || key.equals("drum") || key.equals("turbo")) &&
                        t>=5 && t<(key.equals("drum")?101:53))dials|=512;
                }
                case BANK -> {
                    if(key.equals("backup"))dials=1|1024|(t>=5 && t<65?512:0)|
                        Math.clamp(t<30?t/3:10-(t-30)/3,0,10)<<2|(t>=30 && t<65?1<<20:0);
                    if(key.equals("nap"))dials=1|1024|(t>=5 && t<42?512:0)|Math.min(10,t/4)<<2;
                    if(key.equals("warning"))dials=1|1024|(t>=3 && t<44?512:0)|Math.max(1,7-t/4)<<2|(t>=3 && t<44?1<<20:0);
                }
                case BLOWER -> {
                    if(t>=5 && t<(key.equals("air")?48:58))bits|=4;
                    if(t<42)bits|=4<<29;
                }
                case LAST_SEAL -> {
                    if(t>=4 && t<47)bits|=4|2<<11|10<<14;
                }
                case DISPATCH -> {tag.putBoolean("mast",true);if(t>=12 && t<57)bits|=4;}
                case BOOSTER -> {if(t>=12 && t<56)bits|=4;}
                case PATROL -> bits=t<5 || t>=63?0:3|(t>=20 && t<40?4:0);
                case VIEWER -> {
                    if(key.equals("paperout")){
                        if(t<2)bits=0;
                        if(t>=15)bits|=1<<4;
                        if(t>=27 && t<53)bits|=1<<22;
                        break;
                    }
                    if(key.equals("reel") && (t<5 || t>=58) || key.equals("screen") && (t<2 || t>59))bits=0;
                    else bits|=4|(t<18?0:2<<7);
                }
                case PERISCOPE -> {
                    int step=t<6?0:t<36?4:t<60?8:4;
                    bits|=step<<14 | (step==4?1:2)<<19;
                }
                case DROP_FLOOR,SHOVE,CUT_GATE,PAINT_JET,TINES -> bits=test(n,tag,t);
                default -> {}
            }
            tag.putInt("dials",dials);
            tag.putInt("instrument",bits);
        }
        if(!tag.equals(applied)){
            prop.handleUpdateTag(tag,mc.level.registryAccess());
            applied=tag;
        }
    }

    // Centre of the action in block-model pixels, measured relative to the root.
    // Wide builds extend towards negative X. The hinge of a sliding lock has
    // both a forward clearance and an entire second bay in its open pose.
    record Feature(float x,float y,float z,float frame) {}
    static Feature feature(String key){
        return switch(key){
            case "stamp"->new Feature(6.6f,22,12,23);
            case "helper","drill"->new Feature(8,21,5,17);
            case "moon","gnome"->new Feature(3.35f,12,6.17f,9.3f);
            case "paper"->new Feature(6.7f,8.75f,1.3f,15.4f);
            case "briquette"->new Feature(-5,6,3,14);
            case "snow"->new Feature(8,8,4,13);
            case "chime"->new Feature(8,7,9,16);
            case "reel"->new Feature(8,9.54f,14.78f,13.2f);
            case "pivot"->new Feature(8,8.35f,14.61f,17.4f);
            case "clutch"->new Feature(8,9.8f,14.7f,15.2f);
            case "greet"->new Feature(0,22,4,20);
            case "scope"->new Feature(8,22,3,21);
            case "drawer","peek"->new Feature(8,7,0,17);
            case "laundry"->new Feature(2,12,15,23);
            case "escape"->new Feature(11.9f,6,-1,14.4f);
            case "clockwork"->new Feature(11,7,0,19);
            case "truce"->new Feature(13,26,0,16);
            case "spring"->new Feature(2,9,3,16);
            case "note"->new Feature(3,9,2,18);
            case "taste","misfire","mishap"->new Feature(5,12,2,12.4f);
            case "cover"->new Feature(11.5f,7,2,16);
            case "filter"->new Feature(3.1f,12,13,10);
            case "idea","turbo"->new Feature(0,10,3,18);
            case "nap"->new Feature(0,23,3,20);
            case "evac"->new Feature(8,9,2,15);
            case "load","winter"->new Feature(10,12,9,14);
            case "pennant","curtain"->new Feature(8,12,10,15);
            case "warning"->new Feature(0,23,4,19);
            case "gauge"->new Feature(5,9.5f,3,18);
            case "salute","watch"->new Feature(8,9,5,14);
            case "revenge"->new Feature(6,10,2,20);
            case "fizz"->new Feature(4,10,2,17);
            default->null;
        };
    }

    // A cutaway of the four adjacent floor edges makes the rotation of the
    // hinges legible even when the real camouflage leaves would be edge-on.
    private void well(com.mojang.blaze3d.vertex.PoseStack p,
                      net.minecraft.client.renderer.MultiBufferSource buffers,int light,int uv){
        for(int i=0;i<4;i++){
            p.pushPose();
            p.translate(.5,0,.5);
            p.mulPose(Axis.YP.rotationDegrees(i*90));
            p.translate(-.653,.71,-.651);
            p.scale(1.151f,.287f,.149f);
            mc.getBlockRenderer().renderSingleBlock(net.minecraft.world.level.block.Blocks.POLISHED_DEEPSLATE
                .defaultBlockState(),p,buffers,light,uv);
            p.popPose();
        }
    }

    void draw(GuiGraphics g,int left,int top,int w,int h,float t,float turn,float pitch,float zoom,float panX,float panY,boolean mute,boolean detail){
        if(!FieldTravel.available(mc) || mc.level!=prop.getLevel() || mc.screen==null)return;
        float frame=(float)(epoch-mc.level.getGameTime())+t;
        controls((int)t);
        g.flush();
        var buffers=mc.renderBuffers().bufferSource();
        var p=g.pose();
        p.pushPose();
        g.enableScissor(left,top,left+w,top+h);
        try{
            int x=left+w/2,y=top+h/2;
            float oneScale=Math.min(w/(span+.54f),h/(height+.44f));
            var focus=detail?feature(key):null;
            float size=focus!=null?Math.min(h,w*.90f)*16/focus.frame*zoom:
                oneScale*zoom*(detail?1.54f:1);
            boolean flat=key.equals("pit") || key.equals("teeth");
            double centerX=span==2?0:.5;
            if(key.equals("stamp") || key.equals("bolt"))centerX=1;
            p.translate(x+panX*w,y+panY*h,1800);
            if(flat)p.translate(0,size*(key.equals("teeth")?-.24:.27),0);
            p.scale(size,-size,size);
            p.mulPose(Axis.XP.rotationDegrees(pitch));
            p.mulPose(Axis.YP.rotationDegrees(180+turn));
            if(focus==null)p.translate(-centerX,-height*.5,-.5);
            else p.translate(-focus.x/16,-focus.y/16,-focus.z/16);
            RenderSystem.enableDepthTest();
            Lighting.setupFor3DItems();
            int light=LightTexture.FULL_BRIGHT,uv=OverlayTexture.NO_OVERLAY;
            if(prop instanceof Node n){
                cores.render(n,frame,p,buffers,light,uv);
            }else if(prop instanceof PowerNode n){
                if(key.equals("pit"))well(p,buffers,light,uv);
                mc.getBlockRenderer().renderSingleBlock(state,p,buffers,light,uv);
                equipment.render(n,frame,p,buffers,light,uv);
            }
            buffers.endBatch();
        }finally{
            p.popPose();
            g.disableScissor();
            Lighting.setupFor3DItems();
        }
        if(key.equals("proof") || key.equals("pair")){
            g.enableScissor(left,top,left+w,top+h);
            p.pushPose();
            p.translate(left+w*.78,top+h*.79,3600);
            float k=Math.min(2.42f,Math.min(w,h)/73f);
            p.scale(k,k,1);
            TheatreCues.photo(g,key,t);
            p.popPose();
            g.flush();g.disableScissor();
        }
        for(var hit:take.sounds()){
            if(last<hit.at() && t>=hit.at() && t-hit.at()<6)cue(hit,mute);
        }
        last=t;
    }
}
