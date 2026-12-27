package d03;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.*;
import net.minecraft.world.scores.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@Mod("d03test")
public class GlassQA {
 static final Path out=Path.of(System.getProperty("d03.out"));
 static final String mode=System.getProperty("d03.mode");
 int wait,age,step,time,arrived; boolean opened,finished,cast;
 Minecraft m; Walk walk; Regress regress; Tactics tactics; Roots roots;
 final Capture capture=new Capture();
 final Measures measures=new Measures();
 final FrameMeter meter=new FrameMeter(this);
 final StageTimes stages;
 final Track track;
 final Grounding grounding;
 final Partner partner=Boolean.getBoolean("d03.ally")?new Partner():null;
 final boolean filming=mode.contains("film");
 static void cmd(ServerPlayer p,String c){
    var s=p.getServer();
    s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withEntity(p).withPosition(p.position()),c);
 }
 void server(java.util.function.Consumer<ServerPlayer> test){
    var srv=m.getSingleplayerServer();
    srv.execute(()->test.accept(srv.getPlayerList().getPlayers().getFirst()));
 }
 static int val(ServerPlayer p,String k){return value(p,"llglass",k);}
 static int value(ServerPlayer p,String obj,String k){
    var b=p.getScoreboard();var o=b.getObjective(obj);if(o==null)return -2;
    var s=b.getPlayerScoreInfo(ScoreHolder.forNameOnly(k),o);return s==null?-1:s.value();
 }
 static String id(Entity e){return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();}
 void look(Vec3 at){
    Vec3 d=at.subtract(m.player.getEyePosition());
    m.player.setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));
    m.player.setXRot((float)Math.toDegrees(-Math.atan2(d.y,d.horizontalDistance())));
 }
 void mark(String what){
    System.out.printf(Locale.US,"D03 %s t=%d step=%d pos=%.2f %.2f %.2f hp=%.1f food=%d fps=%d%n",what,age,step,m.player.getX(),m.player.getY(),m.player.getZ(),m.player.getHealth(),m.player.getFoodData().getFoodLevel(),m.getFps());
 }
 void shot(String n){
    mark(n);
    try(var im=Screenshot.takeScreenshot(m.getMainRenderTarget())){
        im.writeToFile(out.resolve(n+".png"));
        if(n.startsWith("align")){
            // Same game frame, also capture the reference-sized region, pixel for pixel.
            // Retain the whole viewport above for independent pixel verification.
            if(im.getWidth()!=1280||im.getHeight()!=720)throw new IllegalStateException("Expected 720p viewport");
            try(var area=new com.mojang.blaze3d.platform.NativeImage(757,505,false)){
                im.copyRect(area,375,101,0,0,757,505,false,false);
                area.writeToFile(out.resolve("view-"+n+".png"));
            }
            var cam=m.gameRenderer.getMainCamera();
            var pos=cam.getPosition();
            System.out.printf(Locale.US,"D03 ALIGN %s eye=%.6f,%.6f,%.6f rotation=%.6f,%.6f region=375,101,757,505%n",
                n,pos.x,pos.y,pos.z,cam.getYRot(),cam.getXRot());
        }
    }catch(Exception x){throw new RuntimeException(x);}
 }
 public GlassQA() throws Exception{
    if(!Files.exists(Path.of(".d03")))throw new IllegalStateException("test copy only");
    grounding=Boolean.getBoolean("d03.feet")?new Grounding(this):null;
    if(partner!=null)NeoForge.EVENT_BUS.addListener(partner::tick);
    if(grounding!=null)NeoForge.EVENT_BUS.addListener(grounding::visit);
    track=mode.contains("angles")?new Track(this):null;
    if(track!=null)NeoForge.EVENT_BUS.addListener(track::frame);
    NeoForge.EVENT_BUS.addListener(this::tick);
    NeoForge.EVENT_BUS.addListener(capture::sound);
    NeoForge.EVENT_BUS.addListener(meter::pre);
    NeoForge.EVENT_BUS.addListener(meter::post);
    stages=mode.equals("tourcost")?new StageTimes(this):null;
    NeoForge.EVENT_BUS.addListener(measures::hit);
    NeoForge.EVENT_BUS.addListener(measures::block);
 }
 static final String[] scenes={"portal","garden","bridge","nursery","wheel","lift","boiler","steam","optics","gate","descent","arcade","elm","crown","upper","lower","engine","knob","exit","dial","seed","west","atrium","well","balcony","canal","shed","cold","root","return","sight","narthex","side","mirror","snowfall",
    "therm","glassrose","wetbeds","under","junction","veil","tracery","potting","bow","fallen","beacon","foundry","underbridge",
    "traverse","shore","lightwell","loom","lampTrue","lampWarm","lampGlass","lampTeardrop","lampRef","lampPier","lampCanopy","hoist","quay","walkway","newel","lampByWater","lampAtCanal","lampOnPost","millrace","lampNear","lampSide","lampLine","lampFar","lampGallery","lampCrown","stove","spring","galleryPass","elmTop","twine","pathway","belvedere","footArch","earlyStep","firstPost","edgeLeft","edgeRight","stairView","stairLamp","stairLine","glassSky","alignMain","alignInner","alignCheck","forgeClose","forgeLane","roofPost","roofLight","gables","gablesOut","banks","eaveView","snowFoot","westRoot","warmRoot","eastRoot","ridgeDay","ridge","terracesDay","terraces","roofsDay","roofs","ignition","sunbeam","arboretum","vault","apex"};
 static final double[][] views={
    {2168.5,141,-2777.5,180,-12},{2168.5,141,-2806.5,180,-9},{2175.5,141,-2829.5,-90,0},
    {2229.5,146,-2833.5,-87,-4},{2257.5,146,-2834.5,180,-6},{2190.5,141,-2831.5,-90,0},
    {2125.5,103,-2838.5,162,-14},{2108.5,103,-2826.5,90,0},{2225.5,103,-2828.5,-77,-10},
    {2241.5,103,-2831.5,-90,-7},{2262.5,101,-2827.5,0,31},{2252.5,65,-2790.5,90,0},
    {2190.5,65,-2831.5,90,-12},{2196.1,75.2,-2833.5,85,5},
    {2241.5,146,-2835.5,-90,-8},{2226,137,-2815,90,0},{2122.5,104,-2840,180,-15},
    {2257.5,146,-2837.5,138,4},{2203.5,65,-2814.5,180,-5},
    {2234.5,103,-2817.5,174,-9},{2168.5,150,-2816.5,0,9},{2150.5,150,-2819.5,-40,4},
    {2164.5,141,-2819.5,-25,-14},{2168.5,141.05,-2823.35,180,83},{2167.5,150,-2815.5,180,17},
    {2168.5,103,-2816.5,180,28},{2240.5,136,-2807.5,-119,0},{2116,103,-2841.1,220,-13},
    {2177.5,65,-2814.5,155,-11},{2246.5,103,-2823,138,4},{2168.5,103,-2818.7,180,75},
    {2168.5,141,-2793.1,180,-9},{2233.5,146,-2828.5,-140,-3},{2184.5,65,-2827.5,177,-12},
    {2160.5,141,-2839.5,-55,-28},
    {2122.5,104,-2838.5,180,-17},{2240.5,104,-2831.5,-90,-24},{2255.5,136,-2815.5,104,-8},
    {2239.5,136,-2816.5,180,-14},{2210.5,141,-2833.5,-38,-3},{2248.5,136,-2807.5,90,0},
    {2168.5,150,-2817,0,-9},{2226,136,-2812.3,103,-7},{2213.5,136,-2813.5,-102,-9},
    {2176.5,65,-2814.5,134,-13},{2149.5,65,-2833.5,-87,-7},{2114.5,103,-2823.5,108,-1},
    {2246.5,136,-2820.5,116,-16},{2214.5,141,-2820.5,-90,15},{2228,138,-2814.5,-93,13},
    {2167.5,142,-2820.9,-12,58},{2238.5,103,-2824.5,-125,-13},
    {2117.066,102.558,-2841.619,-127.6,-10.2},{2117.005,102.487,-2841.581,-127.3,-11.6},
    {2185.3,73.64,-2825.11,-96,-11},{2186.12,72.59,-2826.142,-79.2,-28},
    {2117.164,102.57,-2841.52,-131.6,-9.6},{2117.072,102.51,-2841.43,-131.1,-10.7},{2117.008,102.43,-2841.57,-129.3,-13.7},
    {2191.74,141.1,-2832.36,-84,-11},{2195.5,141,-2831.6,-39,-9},{2202.5,141,-2832.5,-84,-10},{2181.52,141,-2831.45,-90,-10},
    {2116.64,102.35,-2841.36,-126.5,-10.7},{2116.84,102.51,-2841.44,-127,-6.8},{2116.59,102.46,-2841.24,-128,-9},
    {2117.23,102.36,-2840.5,-152.6,-9.8},{2117.35,102.48,-2841.1,-145,-11.8},
    {2117.15,102.70,-2840.86,-144,-3.5},{2117.32,102.42,-2834.83,-148,-10},
    {2124.42,103,-2836.22,131.4,-12},{2143.17,110,-2846.34,117,-9},{2181.5,71,-2825.5,123,-10},
    {2127.5,103,-2834.5,180,-14},{2214.5,137,-2824.7,-67,4},{2168.5,150,-2818.8,0,-6},
    {2190.9,74,-2825.4,102,3},{2222.4,140,-2816.2,-88,16},{2168.5,141.1,-2811.5,180,-20},{2175.5,151,-2816.5,162,20},
    {2168.5,69,-2674.5,180,-17},{2168.65,69,-2677.5,180,-10},{2169.5,69,-2679.5,-131,-14},
    {2168.5,77.04,-2693.975,180,-23},{2168.5,77.04,-2694.025,180,-23},
    {2168.5,104.1,-2725.5,180,-31},{2169.73,104.1,-2725.73,-124,-22},
    {2154,134,-2740,-137,10},{2140,166,-2776,-147,18},
    // Surveyed at a0903 from the cap, base, water, handrail and suspended lights.
    {2116.003,102.03781,-2841.08369,-140.17929,-13.81003},
    {2115.99538,102.03944,-2841.08316,-140.13804,-13.75998},
    {2116.024,102.03326,-2841.08508,-140.29494,-13.95},
    {2175.2,103.53,-2845.87,-82,-43},{2164.75,103,-2845.71,-87,-17},
    {2234.5,146,-2828.3,0,9},{2233.07,146,-2828.11,-43,-8},
    {2230.71,146,-2829.85,-72,-9},{2232.35,147,-2816.5,-120,-4},
    {2243.06,146,-2825.31,-22,-9},{2253.44,146,-2828.14,73,-7},
    {2158.5,65,-2827.8,-106,-17},{2165.69999998,67,-2831.8492,-89.04,4},
    {2176.71,66.1,-2837.23,55,-9},{2180.5,65,-2831.5,90,-12},
    {2140,190,-2751,-142.4,28.5},{2140,190,-2751,-142.4,28.5},
    {2218,194,-2752,162.5,35.5},{2218,194,-2752,162.5,35.5},
    {2188,206,-2774,-170,52.1},{2188,206,-2774,-170,52.1},
    {2122.5,104,-2838.5,180,-17},{2240.5,104,-2831.5,-90,-24},{2168.5,141.05,-2823.35,180,83},
    {2190.5,65,-2831.5,90,-12},{2168.5,78,-2805.5,180,-7}};
 static final String[] models={"snap","pot","bird","ink","prism","glazier","rootkeeper","glasskeeper"};
 static final double[][] marks={
    {2168.5,141,-2819.5,1.42,.51},{2254.5,146,-2836.5,2.52,1.01},
    {2241.5,146,-2835.5,1.45,.54},{2128.5,103,-2836.5,1.33,.32},
    {2241.5,103,-2832.5,2.48,.93},{2182.5,65,-2833.5,5.25,2.07},
    {2254.5,146,-2836.5,2.52,1.01},{2213.5,103,-2831.5,2.48,.93}};
 Entity portrait;
 void closeup()throws Exception{
    if(step>=models.length){finished=true;return;}
    double[] a=marks[step];
    String name=models[step];
    int i=step;double d=a[3];
    if(time==1)server(p->{
        cmd(p,"gamemode spectator @s");
        cmd(p,"time set 5000");cmd(p,"weather clear");
        p.teleportTo(p.serverLevel(),a[0],a[1]+a[4]-1.62+d*.2,a[2]+d,180,10);
        if(portrait!=null)portrait.discard();
        var type=BuiltInRegistries.ENTITY_TYPE.get(net.minecraft.resources.ResourceLocation.parse("fwnocturne:"+models[i==6?1:i==7?4:i]));
        portrait=type.create(p.serverLevel());
        if(i>5)portrait.setUUID(UUID.nameUUIDFromBytes(("fwnocturne-"+(i==6?44:137)).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        portrait.moveTo(a[0],a[1],a[2],i==5?-23:29,0);
        p.serverLevel().addFreshEntity(portrait);
    });
    if(time>14){
        look(new Vec3(a[0],a[1]+a[4],a[2]));
        m.options.hideGui=true;
    }
    int settle=step==0?100:43;
    if(filming&&time>=settle)capture.frame(m,name,age);
    if(time>=settle+(filming?38:0)){shot("model-"+name);step++;time=0;}
 }
 void tour()throws Exception{
    m.options.hideGui=true;
    if(mode.contains("testglass")&&step>=views.length){glassSamples();return;}
    if(step>=views.length){if(mode.contains("cast")){step=time=0;cast=true;}else finished=true;return;}
    if(stages!=null&&!StageTimes.selected.contains(scenes[step])){step++;time=0;return;}
    if(Vignette.active&&!Vignette.include(scenes[step])){step++;time=0;return;}
    boolean trim=Set.of("forgeClose","forgeLane","roofPost","roofLight","gables","gablesOut","banks","eaveView","snowFoot","westRoot","warmRoot","eastRoot").contains(scenes[step]);
    if(mode.equals("tourguard")&&!trim&&!Set.of("nursery","side","elm").contains(scenes[step])||
        trim&&stages==null&&!Vignette.active&&!Set.of("tourguard","tourcast","tourdusknight").contains(mode)){step++;time=0;return;}
    boolean align=scenes[step].startsWith("align");
    if(mode.equals("tourmatch")&&!align||align&&stages==null&&!Vignette.active&&!Set.of("tourmatch","tourcast","tourdusknight").contains(mode)){step++;time=0;return;}
    if(mode.contains("dusk")&&!trim&&!align&&!Set.of("portal","garden","pathway","upper","lower","walkway","newel","traverse","galleryPass","wheel","well","balcony","lampTrue","lampGallery","lampTeardrop","lampGlass","stove","gate","elm","apex","footArch","earlyStep","firstPost","edgeLeft","edgeRight","stairView","stairLamp","stairLine","glassSky","ridgeDay","ridge","terracesDay","terraces","roofsDay","roofs").contains(scenes[step])){step++;time=0;return;}
    if(mode.contains("extras")&&!Set.of("portal","lampTrue","lampWarm","lampGlass","lampTeardrop","lampRef","lampPier","lampCanopy","hoist","quay","walkway","newel","lampByWater","lampAtCanal","lampOnPost","millrace","lampNear","lampGallery","lampCrown").contains(scenes[step])){step++;time=0;return;}
    if(mode.contains("focus")&&!Set.of("portal","garden","bridge","lift","well","lightwell","upper","hoist","quay","walkway","newel","junction","traverse","lampTrue","lampWarm","lampGlass","lampTeardrop","lampRef","lampPier","lampCanopy","lampByWater","millrace","lampNear","lampLine","lampFar","lampGallery","lampCrown","elm","lampOnPost","arboretum","vault","apex").contains(scenes[step])){step++;time=0;return;}
    if(mode.contains("light")&&!scenes[step].startsWith("lamp")&&!Set.of("millrace","ignition","therm","crown","upper","garden","glassrose","galleryPass").contains(scenes[step])){step++;time=0;return;}
    if(mode.contains("short")&&!Set.of("portal","garden","well","glassrose","wheel","lower","under","tracery","ignition","sunbeam","vault","upper","elm","wetbeds","potting","side","junction","apex","hoist","lampTrue","lampGlass","lampTeardrop","lampGallery","pathway","galleryPass","beacon","mirror","gate","walkway","newel","stove","shed","arcade").contains(scenes[step])){step++;time=0;return;}
    double[] a=views[step];int index=step;
    if(time==1)server(p->{
        cmd(p,"gamemode spectator @s");
        if(scenes[index].equals("ignition")||index>=views.length-5){
            for(String flag:new String[]{"vent","heat","solved"})cmd(p,"scoreboard players set "+flag+" llglass 1");
            cmd(p,"scoreboard players set gateTravel llglass 36");
        }
        cmd(p,(mode.contains("night")&&!align&&!scenes[index].endsWith("Day")||Vignette.active&&Vignette.evening(scenes[index]))?"time set 13200":"time set 5000");cmd(p,"weather clear");
        p.teleportTo(p.serverLevel(),a[0],a[1],a[2],(float)a[3],(float)a[4]);
        p.setDeltaMovement(Vec3.ZERO);
    });
    if(time>15){m.player.setYRot((float)a[3]);m.player.setXRot((float)a[4]);}
    int settle=step==0||age<130&&step<3||mode.equals("tourmatch")&&scenes[step].equals("alignMain")?152:54;
    if(filming&&time>=settle){
        double t=(time-settle)/91.0;
        if(!Vignette.active){
            m.player.setYRot((float)(a[3]+Math.sin((t-.5)*Math.PI)*6));
            m.player.setXRot((float)(a[4]+2-4*t));
        }
        if(time>=settle+2)capture.frame(m,scenes[step],age);
    }
    int stop=stages==null?settle+(filming?91:0):StageTimes.settle(step)+51;
    if(time>=stop){shot(scenes[step++]);time=0;}
 }
 void glassSamples(){
    int key=step-views.length;
    String[] choices={"light_blue_stained_glass","white_stained_glass","gray_stained_glass","cyan_stained_glass","light_blue_stained_glass"};
    if(key==choices.length){finished=true;return;}
    if(time==1)server(p->{
        p.teleportTo(p.serverLevel(),2168.5,141.05,-2823.35,180,83);
        p.setDeltaMovement(Vec3.ZERO);
        // Temporary visual comparison in a disposable copy. The last sample restores glass.
        if(key!=0)cmd(p,"fill 2166 140 -2826 2170 140 -2823 minecraft:"+choices[key]+" replace minecraft:"+choices[key-1]);
    });
    if(time>12){m.player.setYRot(180);m.player.setXRot(83);}
    if(time==(key==0?81:33)){shot("sample-"+key);step++;time=0;}
 }
 void tick(ClientTickEvent.Post e){
    m=Minecraft.getInstance();
    if(!m.isDemo())return;
    try{
        if(Files.exists(Path.of("end.capture"))){capture.close();m.stop();return;}
        capture.flush();
        if(++wait>70&&m.screen instanceof TitleScreen&&!opened){
            // Windows can maximise a window between process launch and the title screen.
            // Apply the requested QA resolution once on our own disposable demo only.
            var win=m.getWindow();
            boolean small=Boolean.getBoolean("d03.small");
            int width=small?854:1280,height=small?480:720;
            if(win.getWidth()!=width||win.getHeight()!=height){
                System.out.printf("D03 viewport %dx%d -> %dx%d%n",win.getWidth(),win.getHeight(),width,height);
                long id=win.getWindow();
                if(org.lwjgl.glfw.GLFW.glfwGetWindowAttrib(id,org.lwjgl.glfw.GLFW.GLFW_MAXIMIZED)!=0)
                    org.lwjgl.glfw.GLFW.glfwRestoreWindow(id);
                org.lwjgl.glfw.GLFW.glfwSetWindowSize(id,width,height);
            }
            opened=true;m.createWorldOpenFlows().openWorld("Demo_World",m::stop);return;
        }
        if(m.screen instanceof DemoIntroScreen)m.setScreen(null);
        if(m.level==null||m.player==null||m.getSingleplayerServer()==null){
            if(age>0&&!finished){System.out.println("D03 FAIL disconnected");capture.close();m.stop();}
            return;
        }
        if(age==0)m.getWindow().setTitle("D03  |  Frost War  |  "+mode+"  |  QA");
        if(age==1)System.out.printf("D03 VIEWPORT %dx%d%n",m.getWindow().getWidth(),m.getWindow().getHeight());
        if(finished){
            if(age<0)return;
            // Keep the new scene on screen for one second after the official exit.
            // COMPLETE above is the finish-line time. This hold is solely for the proof.
            if(walk!=null&&walk.leg>=walk.names.size()&&arrived++<22){
                if(filming)capture.frame(m,"arrival",age+arrived);
                if(arrived==20)shot("arrival");
                return;
            }
            if(walk!=null)walk.finishTrace();
            if(grounding!=null)grounding.close();
            if(stages!=null)stages.finish();
            mark("END");meter.finish();age=-1;capture.close();m.stop();return;
        }
        if(walk!=null&&walk.tour!=null&&walk.tour.menu()){age++;time++;return;}
        if(m.screen!=null&&!(m.screen instanceof DeathScreen)){m.setScreen(null);return;}
        age++;time++;
        if(mode.startsWith("tourtactics")){if(tactics==null)tactics=new Tactics(this);tactics.tick();}
        else if(mode.startsWith("cast")||cast)closeup();
        else if(mode.startsWith("tour"))tour();
        else if(mode.equals("rootwalk")){if(roots==null)roots=new Roots(this);roots.tick();}
        else if(mode.equals("regress")){if(regress==null)regress=new Regress(this);regress.tick();}
        else{
            if(walk==null){walk=new Walk(this);if(track!=null)track.enable();}
            if(filming&&walk.started>0)capture.frame(m,walk.names.get(walk.leg),age);
            walk.tick();
        }
    }catch(Throwable ex){
        ex.printStackTrace();
        try{capture.close();}catch(Exception io){io.printStackTrace();}
        m.stop();
    }
 }
}
