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

    public static void install() { PonderIndex.addPlugin(new WorkshopLessons()); }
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
            int read=Math.clamp(22+step.line.length(),58,102);
            boolean warning="risk".equals(step.effect);
            var ink=warning?PonderPalette.RED:PonderPalette.GREEN;
            scene.overlay().showOutline(ink,step,util.select().position(at),read-3);
            if(!step.item.isEmpty()){
                var use=scene.overlay().showControls(util.vector().topOf(at),Pointing.DOWN,34).rightClick();
                if(step.item.equals("sneak"))use.whileSneaking();
                else if(!step.item.equals("hand"))use.withItem(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(step.item))));
                scene.idle(18);
            }
            switch(step.effect) {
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
