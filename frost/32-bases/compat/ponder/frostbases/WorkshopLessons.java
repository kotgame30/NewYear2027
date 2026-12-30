package frostbases;

import com.google.gson.Gson;
import java.io.*;
import java.nio.charset.StandardCharsets;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.registration.*;
import net.createmod.ponder.api.scene.*;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Entity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Optional client bridge. The miniature has no server, accounts or real FE network.
 * assets and captions are generated together by tools/bench_lessons.py. */
public final class WorkshopLessons implements PonderPlugin {
    private record Step(String line, int target, int[] reveal, String item, String effect) {}
    private record Lesson(String id, String title, String[] parts, Step[] steps) {}

    public static void install() {
        PonderIndex.addPlugin(new WorkshopLessons());
        var key=net.createmod.ponder.enums.PonderKeybinds.PONDER;
        frostbases.client.ManualScreen.lessons(()->key.message().getString(),key::isDown,
            part->PonderIndex.getSceneAccess().doScenesExistForId(ResourceLocation.parse(part)),FromBook::open);
    }

    /** The book may itself be layered over an open machine. Return there
     * without closing its container or taking over Catnip's screen stack. */
    private static final class FromBook extends net.createmod.ponder.foundation.ui.PonderUI {
        private FromBook(java.util.List<net.createmod.ponder.foundation.PonderScene> scenes) {
            super(scenes);
        }
        static FromBook open(String part,String name) {
            if(name.isEmpty()){
                var nativeScenes=PonderIndex.getSceneAccess().compile(ResourceLocation.parse(part));
                return nativeScenes.isEmpty()?null:new FromBook(nativeScenes);
            }
            var id=FrostBases.key("bench_"+name);
            var path=FrostBases.key("bench/"+name);
            for(var scene:PonderIndex.getSceneAccess().compile(FrostBases.key(part)))
                if(id.equals(scene.getId()) || path.equals(scene.getLocation()))return new FromBook(java.util.List.of(scene));
            return null;
        }
        @Override protected void renderWindow(net.minecraft.client.gui.GuiGraphics g,int x,int y,float tick){
            // A light sheet of writing under the miniature makes its callouts
            // unnecessarily hard to read, especially over a container.
            g.fillGradient(0,0,width,height,0xd0182a2c,0xec091719);
            super.renderWindow(g,x,y,tick);
        }
        @Override public boolean isPauseScreen(){return false;}
        @Override public void onClose(){
            if(minecraft!=null && minecraft.screen==this)minecraft.popGuiLayer();
        }
    }
    @Override public String getModId() { return FrostBases.ID; }

    @Override public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> scenes) {
        try(var stream=WorkshopLessons.class.getResourceAsStream("/frostbases/lessons.json")) {
            if(stream==null)throw new FileNotFoundException("lessons.json");
            var list=new Gson().fromJson(new InputStreamReader(stream,StandardCharsets.UTF_8), Lesson[].class);
            for(var lesson:list)for(var part:lesson.parts)
                scenes.addStoryBoard(FrostBases.key(part),"bench/"+lesson.id,(scene,util)->play(scene,util,lesson));
        } catch(IOException ex){throw new UncheckedIOException(ex);}
    }

    private static BlockPos cell(int n){return new BlockPos(n/100,n/10%10,n%10);}
    // Only the miniature receives these coarse display codes. Ponder worlds
    // have no recipes in flight, player inventory, paired UUIDs or saved FE.
    private static void display(SceneBuilder scene,BlockPos at,int instrument,int tool,boolean running){
        scene.world().modifyBlockEntity(at,PowerNode.class,n->{
            var t=new CompoundTag();
            t.putInt("dials",running?1|24|448|512|1024:0);
            t.putInt("instrument",instrument);
            t.putInt("tool",tool);
            n.handleUpdateTag(t,n.getLevel().registryAccess());
        });
    }
    private static void eject(SceneBuilder scene,BlockPos at,String product,int count){
        var stack=new ItemStack(BuiltInRegistries.ITEM.get(FrostBases.key(product)),count);
        var item=scene.world().createItemEntity(Vec3.atCenterOf(at).add(0,.64,0),new Vec3(.039,.109,-.093),stack);
        scene.idle(34);
        scene.world().modifyEntity(item,Entity::discard);
    }
    private static void pulses(SceneBuilder scene,BlockPos a,BlockPos b,PonderPalette ink){
        var from=Vec3.atCenterOf(a).add(0,.57,0);
        var to=Vec3.atCenterOf(b).add(0,.57,0);
        for(int i=0;i<6;i++) {
            scene.overlay().showLine(ink,from.lerp(to,i/6d),from.lerp(to,(i+.72)/6),24);
            scene.idle(2);
        }
    }
    // Only the schematic cells passed here carry a Create block entity.
    // Using Ponder's public NBT operation also keeps the small compile-only path.
    private static void shaft(SceneBuilder scene, SceneBuildingUtil util,float rpm,int... cells){
        for(int pos:cells)scene.world().modifyBlockEntityNBT(util.select().position(cell(pos)),
                net.minecraft.world.level.block.entity.BlockEntity.class,tag->tag.putFloat("Speed",rpm));
    }
    private static void gust(SceneBuilder scene,SceneBuildingUtil util,int direction,boolean split){
        int bits=direction==0?1:7 | (direction>0?1<<11|1<<17:0) | 1<<14;
        boolean on=direction!=0;
        shaft(scene,util,64,23,123);
        shaft(scene,util,direction*64,223);
        if(!on)shaft(scene,util,0,23,123);
        scene.world().modifyBlock(cell(133),s->s.setValue(BlockStateProperties.POWERED,direction<0),false);
        scene.world().modifyBlock(cell(123),s->s.setValue(BlockStateProperties.POWERED,direction<0),false);
        display(scene,cell(323),bits | 1<<19 | (on?32<<4:0) | (direction>0?4<<29:0),0,on);
        for(int pos:new int[]{423,422,421,424,425}){
            boolean exposed=on && (split || pos!=424 && pos!=425);
            display(scene,cell(pos),exposed?bits:0,0,exposed);
        }
        scene.world().modifyBlock(cell(424),s->s.setValue(BlockStateProperties.OPEN,split),false);
        if(!on)return;
        for(int side:new int[]{-1,1}){
            if(side>0 && !split)continue;
            var start=Vec3.atCenterOf(cell(side<0?421:425)).add(0,0,side*(direction>0?.48:1.55));
            var delta=new Vec3(0,.002,side*direction*.112);
            scene.effects().emitParticles(start,scene.effects().simpleParticleEmitter(ParticleTypes.CLOUD,delta),1,52);
            scene.overlay().showLine(direction>0?PonderPalette.OUTPUT:PonderPalette.INPUT,start,start.add(delta.scale(10)),64);
        }
    }
    private static void arcs(SceneBuilder scene,BlockPos at,boolean behindStone){
        var origin=Vec3.atCenterOf(at).add(0,.09,-.46);
        for(int i=-2;i<=2;i++){
            boolean stopped=behindStone && i>0;
            var point=origin.add(i*(stopped?.53:1.16),0,stopped?-1.12:-3.67);
            scene.overlay().showLine(stopped?PonderPalette.RED:PonderPalette.GREEN,origin,point,70);
            scene.idle(2);
        }
    }
    private static void carriage(SceneBuilder scene,BlockPos at,int yaw,int rounds,boolean running){
        display(scene,at, (running?3:0) | (128+yaw)<<11 | 64<<19 | (rounds<<4),0,running);
    }
    private static void interlock(SceneBuilder scene,SceneBuildingUtil util,boolean open){
        scene.world().modifyBlocks(util.select().fromTo(cell(312),cell(322)),s->s.setValue(BlockStateProperties.OPEN,open),false);
        scene.world().modifyBlock(cell(334),s->s.setValue(BlockStateProperties.POWERED,open),false);
        display(scene,cell(333),open?7:3,0,open);
        shaft(scene,util,open?0:32,134,234);
        pulses(scene,cell(333),cell(334),open?PonderPalette.RED:PonderPalette.GREEN);
    }
    private static void play(SceneBuilder scene, SceneBuildingUtil util, Lesson lesson) {
        scene.title("bench_"+lesson.id,lesson.title);
        scene.configureBasePlate(0,0,7);
        scene.scaleSceneView(.89f);
        scene.showBasePlate();
        scene.idle(9);
        for(var step:lesson.steps){
            var at=cell(step.target);
            for(int pos:step.reveal){
                scene.world().showSection(util.select().position(cell(pos)),Direction.DOWN);
                scene.idle(step.reveal.length>6?1:3);
            }
            scene.idle(7);
            var point=util.vector().centerOf(at);
            int read=Math.clamp(28+step.line.length()*6/5,76,159);
            boolean warning="risk".equals(step.effect) || "halt".equals(step.effect) || "blocked".equals(step.effect);
            var ink=warning?PonderPalette.RED:PonderPalette.GREEN;
            scene.overlay().showOutline(ink,step,util.select().position(at),read-3);
            if(!step.item.isEmpty()){
                var use=scene.overlay().showControls(util.vector().topOf(at),Pointing.DOWN,34).rightClick();
                if(step.item.equals("sneak"))use.whileSneaking();
                else if(!step.item.equals("hand"))use.withItem(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(step.item))));
                scene.idle(18);
            }
            switch(step.effect) {
                case "push" -> gust(scene,util,1,true);
                case "isolate" -> gust(scene,util,1,false);
                case "pull" -> gust(scene,util,-1,true);
                case "coast" -> gust(scene,util,0,true);
                case "carriage" -> carriage(scene,at,0,0,false);
                case "arc" -> arcs(scene,at,false);
                case "blocked" -> arcs(scene,cell(325),true);
                case "training" -> {
                    carriage(scene,at,22,0,true);
                    scene.idle(16);
                    carriage(scene,at,-12,0,true);
                    scene.idle(14);
                    carriage(scene,at,0,0,false);
                    scene.rotateCameraY(158);
                }
                case "reload" -> {
                    for(int i=1;i<=4;i++){carriage(scene,at,0,i,false);scene.idle(6);}
                }
                case "career" -> {scene.rotateCameraY(-158);carriage(scene,at,0,4,true);}
                case "shaft" -> shaft(scene,util,32,134,234,334,434,534);
                case "peek" -> scene.rotateCameraY(112);
                case "halt","resume" -> interlock(scene,util,step.effect.equals("halt"));
                case "handshake","stranger" -> {
                    if(step.effect.equals("stranger")){
                        scene.world().modifyBlocks(util.select().fromTo(at,at.above()),s->s.setValue(BlockStateProperties.OPEN,true),false);
                    }
                    display(scene,cell(233),7,0,true);
                    pulses(scene,cell(234),cell(534),PonderPalette.INPUT);
                    display(scene,cell(533),7,0,true);
                    scene.effects().emitParticles(Vec3.atCenterOf(cell(533)).add(0,.08,-.24),
                            scene.effects().simpleParticleEmitter(ParticleTypes.NOTE,new Vec3(.06,.018,-.015)),1,2);
                }
                case "light","dark" -> scene.world().modifyBlock(at,s->s.hasProperty(BlockStateProperties.LIT)?
                    s.setValue(BlockStateProperties.LIT,step.effect.equals("light")):s,false);
                case "door" -> scene.world().modifyBlocks(util.select().fromTo(at,at.above()),s->
                    s.hasProperty(BlockStateProperties.OPEN)?s.setValue(BlockStateProperties.OPEN,true):s,false);
                case "cut" -> scene.world().modifyBlock(at.above(2),s->s.hasProperty(BlockStateProperties.LIT)?
                    s.setValue(BlockStateProperties.LIT,false):s,false);
                case "prime","drain" -> {
                    if(step.effect.equals("drain"))scene.world().hideSection(util.select().fromTo(at.north().west(),at.north(2).east()),Direction.DOWN);
                    scene.world().modifyBlockEntity(at,PowerNode.class,n->{
                        CompoundTag tag=new CompoundTag();
                        tag.putInt("instrument",3 | 9<<14 | 6<<23);
                        n.handleUpdateTag(tag,n.getLevel().registryAccess());
                    });
                }
                case "signal","run" -> display(scene,at,7,0,true);
                case "stop" -> display(scene,at,0,0,false);
                case "press" -> eject(scene,at,"substrate",2);
                case "boards" -> {display(scene,at,3,0,false);eject(scene,at,"board",3);}
                case "dock","receiver","drill" -> display(scene,at,3,
                    step.effect.equals("dock")?1:step.effect.equals("drill")?2:3,true);
                case "solder","paper" -> {
                    display(scene,at,7,0,true);
                    var puff=step.effect.equals("solder")?ParticleTypes.ELECTRIC_SPARK:ParticleTypes.POOF;
                    scene.effects().emitParticles(point.add(0,.31,-.42),
                        scene.effects().simpleParticleEmitter(puff,new Vec3(0,.016,-.013)),1,20);
                }
                case "transfer" -> pulses(scene,at.above(),at.below(),PonderPalette.INPUT);
                case "output" -> {
                    scene.world().modifyBlock(at.above().east(),s->s.setValue(BlockStateProperties.POWERED,false),false);
                    display(scene,at.above(),7,0,true);
                    pulses(scene,at.above(),at.below(),PonderPalette.OUTPUT);
                }
                case "pause" -> {
                    scene.world().modifyBlock(at,s->s.setValue(BlockStateProperties.POWERED,true),false);
                    display(scene,at.west(),0,0,false);
                }
                case "cassette" -> display(scene,at,3|1<<22,0,true);
                case "pack" -> {
                    display(scene,cell(224),3,0,false);
                    display(scene,at,3|1<<28|1<<29,0,true);
                }
                case "uplink" -> {
                    display(scene,at,7|15<<26,0,true);
                    pulses(scene,at,cell(324),PonderPalette.BLUE);
                }
                case "offline" -> {
                    display(scene,at,0,0,false);
                    display(scene,cell(424),3,0,false);
                    display(scene,cell(523),3|13<<26,0,true);
                    pulses(scene,cell(523),at,PonderPalette.RED);
                }
                case "lure" -> eject(scene,at,"mark",1);
                case "cloud","brew" -> {
                    boolean smoke=step.effect.equals("cloud");
                    var start=smoke?point.add(0,.25,-.68):point.add(0,.6,0);
                    var speed=smoke?new Vec3(0,.009,-.071):new Vec3(0,.04,0);
                    scene.effects().emitParticles(start,
                        scene.effects().simpleParticleEmitter(smoke?ParticleTypes.CAMPFIRE_COSY_SMOKE:ParticleTypes.CLOUD,speed),1,36);
                }
            }
            scene.overlay().showText(read).text(step.line).pointAt(point).attachKeyFrame()
                .colored(warning?PonderPalette.RED:PonderPalette.WHITE);
            scene.idle(read+4);
        }
        scene.markAsFinished();
    }
}
