package fw.orangery;

import java.util.*;
import java.io.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.*;
import net.minecraft.world.scores.*;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import static java.lang.Math.*;
import static fw.orangery.NorthAssets.*;

/** One depth-tested additive batch. Lamp points come from the placed W11 fixtures.
 * Nothing writes into the world or into the depth buffer. */
final class Afterglow {
    record Lamp(Vec3 c,float scale,AABB bounds,int fixture){}
    static final ResourceLocation texture=ResourceLocation.fromNamespaceAndPath(North.ID,"textures/halo.png");
    static final ResourceLocation projection=ResourceLocation.fromNamespaceAndPath(North.ID,"textures/projection.png");
    static final ByteBufferBuilder scratch=new ByteBufferBuilder(192*1024);
    static final List<Lamp> lamps=new ArrayList<>();
    record Vanilla(BlockPos pos,Vec3 c,AABB bounds){}
    static final List<Vanilla> nativeLamps=new ArrayList<>();
    static final Vec3 vertical=new Vec3(0,1,0);
    static Vec3 eye,right,up;
    static VertexConsumer out;
    static void lamp(Vec3 p,double size){
        lamps.add(new Lamp(p,(float)size,new AABB(p,p).inflate(size*1.6),0));
    }
    static void index(List<Place> placed) throws IOException{
        lamps.clear();
        for(Place p:placed){
            Vec3 v=new Vec3(p.x(),p.y(),p.z());
            double s=p.scale();
            if(LampLight.fixture(p.model().name())){
                for(var bulb:LampLight.sources(p)){
                    Vec3 pt=new Vec3(bulb.x(),bulb.y(),bulb.z());
                    lamps.add(new Lamp(pt,bulb.scale(),new AABB(pt,pt).inflate(2.42*bulb.scale()),bulb.chandelier()?2:1));
                }
                continue;
            }
            switch(p.model().name()){
                case "d03_seed_lantern" -> lamp(v,s);
                case "d03_newel" -> lamp(v.add(0,3.55,0),1.31);
                case "d03_stoker" -> {lamp(v.add(2.94,-2.047,.062),.73);lamp(v.add(-2.94,-2.047,.062),.73);}
                case "d03_culvert" -> lamp(v.add(0,.923*s,0),.67*s);
                case "d03_store_bay" -> lamp(v.add(0,5.81,0),.91);
                case "d03_germinator" -> {
                    for(int i=-1;i<2;++i)lamp(v.add(2.133*i,.46,0),.645);
                }
                case "d03_hot_wall" -> lamp(v.add(0,3.37,-.64),.8);
                case "d03_bay_tie" -> {
                    lamp(v.add(1.84,3.71,0),.78);lamp(v.add(-1.84,3.71,0),.78);
                }
            }
        }
        // Only original W11 blocks. No new lights on player builds or in other areas.
        nativeLamps.clear();
        try(var in=Afterglow.class.getResourceAsStream("/assets/fwlastlightdecor/lanterns.txt");
            var r=new BufferedReader(new InputStreamReader(Objects.requireNonNull(in),java.nio.charset.StandardCharsets.US_ASCII))){
            for(String line;(line=r.readLine())!=null;){
                String[] parts=line.split(" ");
                BlockPos bp=new BlockPos(Integer.parseInt(parts[0]),Integer.parseInt(parts[1]),Integer.parseInt(parts[2]));
                Vec3 c=Vec3.atBottomCenterOf(bp).add(0,.239,0);
                if(lamps.stream().anyMatch(a->a.fixture!=0&&a.c.distanceToSqr(c)<.27))continue;
                nativeLamps.add(new Vanilla(bp,c,new AABB(c,c).inflate(1.71)));
            }
        }
    }
    // Bake warm reflected light on nearby railings once, at upload. This is purely
    // visual. The block light engine, crop growth and spawn conditions stay untouched.
    static int reflected(Place p,int light){
        boolean fixture=LampLight.fixture(p.model().name());
        String name=p.model().name();
        if(!fixture&&!name.startsWith("rail_")&&!name.startsWith("walk_"))return light;
        double distance=fixture?0:4.5;
        if(!fixture){
            for(var lamp:lamps){
                if(lamp.fixture==0)continue;
                double d=lamp.c.distanceToSqr(p.x(),p.y()+1.03,p.z());
                if(d<distance*distance)distance=sqrt(d);
            }
        }
        if(distance>=4.5)return light;
        return LightTexture.pack(max(LightTexture.block(light),(int)round(14-1.29*distance)),
                max(LightTexture.sky(light),(int)round(6-1.32*distance)));
    }
    static void vertex(Vec3 v,int rgb,float u,float t){
        out.addVertex((float)(v.x-eye.x),(float)(v.y-eye.y),(float)(v.z-eye.z)).setColor(0xff000000|rgb)
            .setUv(u,t).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0,1,0);
    }
    static void quad(Vec3 c,Vec3 x,Vec3 y,int color){
        vertex(c.subtract(x).subtract(y),color,0,1);
        vertex(c.add(x).subtract(y),color,1,1);
        vertex(c.add(x).add(y),color,1,0);
        vertex(c.subtract(x).add(y),color,0,0);
    }
    static void spot(Vec3 c,double size,int color){
        quad(c,right.scale(size),up.scale(size),color);
    }
    static void shaft(Vec3 a,Vec3 b,double radius,int color){
        Vec3 half=b.subtract(a).scale(.5),cross=half.cross(eye.subtract(a)).normalize();
        quad(a.add(half),cross.scale(radius),half,color);
    }
    static int scale(int c,double q){
        return ((int)(((c>>16)&255)*q)<<16)|((int)(((c>>8)&255)*q)<<8)|(int)((c&255)*q);
    }
    static boolean flag(Scoreboard b,Objective o,String name){
        var info=b.getPlayerScoreInfo(ScoreHolder.forNameOnly(name),o);
        return info!=null&&info.value()>0;
    }
    static void draw(RenderLevelStageEvent event){
        var mc=Minecraft.getInstance();
        if(mc.level==null||lamps.isEmpty())return;
        var board=mc.level.getScoreboard();
        var ob=board.getObjective("llglass");
        if(ob==null)return;
        var cam=event.getCamera();
        eye=cam.getPosition();
        if(eye.x<2024||eye.x>2340||eye.y<16||eye.y>220||eye.z< -2950||eye.z> -2642)return;
        double now=mc.level.getGameTime()+event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var direction=new Vec3(cam.getLookVector());
        right=direction.cross(vertical).normalize();
        if(right.lengthSqr()<.04)right=new Vec3(1,0,0);
        up=right.cross(direction).normalize();
        var source=MultiBufferSource.immediate(scratch);
        out=source.getBuffer(RenderType.eyes(texture));
        boolean heat=flag(board,ob,"heat"),solved=flag(board,ob,"solved");
        var frustum=event.getFrustum();
        for(Lamp lamp:lamps){
            double dd=eye.distanceToSqr(lamp.c);
            if(dd>44*44||dd<.14||!frustum.isVisible(lamp.bounds))continue;
            double d=sqrt(dd),size=lamp.scale;
            if(lamp.fixture!=0){
                // Depth-tested additive light. Pull the glow just outside the glass while
                // correcting for perspective so walking up to it never fills the screen.
                double near=min(1,(d/size-.49)*2.46);
                if(near<=0)continue;
                double level=near*min(1,(44-d)/9)*(.986+.014*sin(.055*now+lamp.c.z+lamp.c.x*.255));
                // The long soft fringe clears the corners. The point source stays behind
                // the dark brass upright, even when looking diagonally up at the glass.
                double r=size/d,haze=lamp.fixture==2?.59:1;
                spot(lamp.c.lerp(eye,.407*r),2.38*size*(1-.407*r),scale(0x2a190d,level*haze));
                spot(lamp.c.lerp(eye,.364*r),1.12*size*(1-.364*r),scale(0x3e3215,level*haze));
                spot(lamp.c.lerp(eye,.338*r),.356*size*(1-.338*r),scale(0x482e0a,level));
                continue;
            }
            if(d>=42||d<=.8)continue;
            double fade=min(1,(42-d)/8)*min(1,(d-.8)/2)*(.95+.04*sin(.079*now+lamp.c.z));
            Vec3 p=lamp.c.add(eye.subtract(lamp.c).normalize().scale(size*.42));
            spot(p,1.94*size,scale(0x482808,fade));
            spot(p,.74*size,scale(0x76511d,fade));
        }
        // Match the glass in normal lanterns. A missing or replaced block emits no halo.
        for(Vanilla bulb:nativeLamps){
            double dd=eye.distanceToSqr(bulb.c);
            if(dd>36*36||dd<.27||!frustum.isVisible(bulb.bounds)||!mc.level.hasChunkAt(bulb.pos))continue;
            var state=mc.level.getBlockState(bulb.pos);
            boolean blue=state.is(Blocks.SOUL_LANTERN);
            if(!blue&&!state.is(Blocks.LANTERN))continue;
            var c=state.getValue(LanternBlock.HANGING)?bulb.c.add(0,.0625,0):bulb.c;
            double d=sqrt(dd),fade=min(1,(36-d)/7)*min(1,(d-.51)/.45);
            double off=.283/d;
            Vec3 p=c.lerp(eye,off);
            spot(p,1.614*(1-off),scale(blue?0x0b2433:0x321a07,fade));
            spot(p,.621*(1-off),scale(blue?0x18505c:0x61360c,fade));
        }
        // Three broken sections of the garden roof. Snow ends on the upper walkways.
        if(eye.y>130&&eye.distanceToSqr(2168.5,145,-2831.5)<48*48){
            for(int j=0;j<3;j++){
                double a=(j==0?15:j==1?90:240)*PI/180;
                var top=new Vec3(2168.5+17.39*sin(a),161.7,-2831.5-17.39*cos(a));
                var foot=top.add(-3.04*sin(a),-14.74,3.04*cos(a));
                shaft(top,foot,1.83,0x141923);
                for(int i=0;i<36;i++){
                    double t=(now*.0036+i*.391+j*.13)%1;
                    Vec3 p=top.lerp(foot,t).add(1.88*sin(i*7.82+t*2.35),0,1.75*cos(i*4.3+t*2.73));
                    if(p.distanceToSqr(eye)>1.21)spot(p,.076+.034*(i%3),scale(0xcfe8ff,min(1,min(t,1-t)*9)));
                }
            }
        }
        if(heat&&eye.distanceToSqr(2122.5,105,-2847)<34*34){
            for(int x=-2;x<=2;x++)spot(new Vec3(2122.5+x*.83,104.46,-2846.94),2.02,0x511f05);
        }
        if(eye.y<99&&eye.distanceToSqr(2168.5,73,-2831.5)<48*48&&flag(board,ob,"well")){
            // Daylight leaks through the newly opened well, with a wider fan after the lens is aligned.
            int n=solved?7:heat?4:2;
            for(int i=0;i<n;i++){
                double a=i*2.4+.12*sin(.015*now+i);
                Vec3 top=new Vec3(2168.5+4.04*cos(a),96.74,-2824.73+1.16*sin(a));
                Vec3 end=new Vec3(2168.5+8.45*cos(a),64.97,-2831.5+8.45*sin(a));
                shaft(top,end,2.52,solved?0x171d24:0x0d1116);
                shaft(top,end,.635,solved?0x13181f:0x0a0c11);
                if(solved){
                    for(int j=0;j<7;j++){
                        double t=(now*.002+j*.282+i*.21)%1;
                        spot(top.lerp(end,t).add(sin(i+j),0,.46*cos(i+3*j)),.071,scale(0xffe6bf,sin(t*PI)));
                    }
                }
            }
        }
        if(eye.distanceToSqr(2247.5,108,-2831.5)<45*45&&eye.y>93&&eye.y<132){
            Vec3 window=new Vec3(2254.12,115.66,-2831.99);
            double intensity=solved?.78:heat?.59:.31;
            spot(window,4.92,scale(0x916231,intensity));
            for(int sign:new int[]{-1,1}){
                Vec3 end=new Vec3(2247.5,103.04,-2831.5+sign*4);
                shaft(window,end,3,scale(0x241527,intensity));
                shaft(window.add(0,0,sign*1.41),end.add(0,0,sign*1.25),1.46,scale(0x0c3131,intensity));
                shaft(window.add(0,0,-sign*1.44),end.add(0,0,-sign*1.18),1,scale(0x381a24,intensity));
            }
            source.endBatch();
            out=source.getBuffer(RenderType.eyes(projection));
            for(int sign:new int[]{-1,1}){
                Vec3 end=new Vec3(2247.5,103.046,-2831.5+sign*4);
                quad(end,new Vec3(0,0,3.21),new Vec3(4.39,0,-.55*sign),scale(0xffffff,intensity*(.924+.044*sin(now*.031))));
            }
        }
        source.endBatch();out=null;
    }
}
