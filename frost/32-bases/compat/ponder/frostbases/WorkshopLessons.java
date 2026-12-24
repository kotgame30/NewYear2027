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
                case "signal","run","stop" -> scene.world().modifyBlockEntity(at,PowerNode.class,n->{
                    CompoundTag tag=new CompoundTag();
                    tag.putInt("dials",step.effect.equals("stop")?0:1|24|448|512|1024);
                    tag.putInt("instrument",step.effect.equals("stop")?0:7);
                    n.handleUpdateTag(tag,n.getLevel().registryAccess());
                });
            }
            scene.overlay().showText(read).text(step.line).pointAt(point).attachKeyFrame()
                .colored(warning?PonderPalette.RED:PonderPalette.WHITE);
            scene.idle(read+4);
        }
        scene.markAsFinished();
    }
}
