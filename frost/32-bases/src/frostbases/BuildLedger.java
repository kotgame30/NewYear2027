package frostbases;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.attachment.*;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Evidence lives in the same chunk save as the block. Merely claiming terrain,
 * facing a wall, crafting a key or obtaining guest access can never create a stamp. */
public final class BuildLedger {
    record Stamp(UUID base,long serial,Block material,boolean part) {}
    private final Map<Long,Stamp> stamps=new HashMap<>();
    // Separate from demolition receipts: this provenance grants no land ownership
    // and no protection until an actual base is registered.
    private final Map<Long,UUID> builders=new HashMap<>();
    static final IAttachmentSerializer<CompoundTag,BuildLedger> CODEC=new IAttachmentSerializer<>(){
        public BuildLedger read(IAttachmentHolder owner,CompoundTag data,HolderLookup.Provider lookup){
            BuildLedger result=new BuildLedger();
            for(Tag e:data.getList("claims",Tag.TAG_COMPOUND)){
                var entry=(CompoundTag)e;
                if(!entry.hasUUID("shelter") || !entry.contains("position",Tag.TAG_LONG) || entry.getLong("placement")==0)continue;
                var id=ResourceLocation.tryParse(entry.getString("block"));
                if(id==null || !BuiltInRegistries.BLOCK.containsKey(id))continue;
                long key=entry.getLong("position");
                result.stamps.put(key,new Stamp(entry.getUUID("shelter"),entry.getLong("placement"),
                    BuiltInRegistries.BLOCK.get(id),entry.getBoolean("auxiliary")));
            }
            for(Tag e:data.getList("buildings",Tag.TAG_COMPOUND)){
                var entry=(CompoundTag)e;
                if(entry.hasUUID("builder") && entry.contains("position",Tag.TAG_LONG))
                    result.builders.put(entry.getLong("position"),entry.getUUID("builder"));
            }
            return result;
        }
        public CompoundTag write(BuildLedger book,HolderLookup.Provider lookup){
            if(book.stamps.isEmpty() && book.builders.isEmpty())return null;
            ListTag items=new ListTag();
            book.stamps.forEach((at,stamp)->{
                var t=new CompoundTag();t.putLong("position",at);t.putUUID("shelter",stamp.base());
                t.putLong("placement",stamp.serial());t.putString("block",BuiltInRegistries.BLOCK.getKey(stamp.material()).toString());
                if(stamp.part())t.putBoolean("auxiliary",true);
                items.add(t);
            });
            var data=new CompoundTag();data.put("claims",items);
            ListTag buildings=new ListTag();
            book.builders.forEach((at,who)->{
                var t=new CompoundTag();t.putLong("position",at);t.putUUID("builder",who);buildings.add(t);
            });
            data.put("buildings",buildings);return data;
        }
    };
    private static LevelChunk loaded(ServerLevel w,BlockPos pos){
        return w.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4);
    }
    static UUID builder(ServerLevel w,BlockPos pos){
        var chunk=loaded(w,pos);
        BuildLedger book=chunk==null?null:chunk.getExistingDataOrNull(FrostBases.BUILD_BOOK);
        return book==null?null:book.builders.get(pos.asLong());
    }
    static Stamp get(ServerLevel w,BlockPos pos){
        var chunk=loaded(w,pos);
        BuildLedger book=chunk==null?null:chunk.getExistingDataOrNull(FrostBases.BUILD_BOOK);
        return book==null?null:book.stamps.get(pos.asLong());
    }
    static void visit(LevelChunk chunk,Base b,java.util.function.BiConsumer<Long,Stamp> accept){
        BuildLedger book=chunk.getExistingDataOrNull(FrostBases.BUILD_BOOK);
        if(book!=null)book.stamps.forEach((pos,stamp)->{
            BlockPos p=BlockPos.of(pos);
            if(!stamp.part() && stamp.base().equals(b.id()) && b.contains(p) && !b.anchor(p) &&
                p.getX()>>4==chunk.getPos().x && p.getZ()>>4==chunk.getPos().z)accept.accept(pos,stamp);
        });
    }
    // Only the owner's own surviving placements may appear as exclusions.
    // This includes chalk work and material laid before registration. No
    // terrain, contents, guests, other homes or inferred stamps.
    static void spared(LevelChunk chunk,Base b,java.util.function.Consumer<BlockPos> accept){
        BuildLedger book=chunk.getExistingDataOrNull(FrostBases.BUILD_BOOK);
        if(book==null)return;
        book.builders.forEach((key,builder)->{
            if(!b.owner().equals(builder))return;
            var at=BlockPos.of(key);
            if(!b.contains(at) || b.anchor(at) || at.getX()>>4!=chunk.getPos().x || at.getZ()>>4!=chunk.getPos().z)return;
            var stamp=book.stamps.get(key);
            if(stamp!=null && stamp.base().equals(b.id()))return;
            var state=chunk.getBlockState(at);
            if(state.getBlock() instanceof PowerBlock || masonry(state))accept.accept(at);
        });
    }
    /** Invalidate on real replacement, including mechanical moves, without loading
     * neighbors. Changing the angle of a door or relighting a lamp is harmless. */
    public static void changed(LevelChunk chunk,BlockPos pos,BlockState old,BlockState next,boolean moving){
        if(old==null || !moving && old.is(next.getBlock()) && !(old.getBlock() instanceof SlabBlock &&
            old.getValue(SlabBlock.TYPE)!=next.getValue(SlabBlock.TYPE)) || !(chunk.getLevel() instanceof ServerLevel w) ||
                !w.getServer().isSameThread() || ShelterService.forLevel(w)==null)return;
        forget(chunk,pos);
        BuildLedger book=chunk.getExistingDataOrNull(FrostBases.BUILD_BOOK);
        if(book!=null && book.builders.remove(pos.asLong())!=null)chunk.setUnsaved(true);
    }
    private static void forget(LevelChunk chunk,BlockPos pos){
        BuildLedger book=chunk.getExistingDataOrNull(FrostBases.BUILD_BOOK);
        if(book!=null && book.stamps.remove(pos.asLong())!=null)chunk.setUnsaved(true);
    }
    static boolean exclude(ServerLevel w,BlockPos pos){
        var chunk=loaded(w,pos);
        if(chunk==null || get(w,pos)==null)return false;
        forget(chunk,pos);return true;
    }
    // Closed list of passive, replaceable building materials. No world structures,
    // fire sources, ores, gravity, redstone controllers or container blocks.
    static boolean masonry(BlockState state){
        Block b=state.getBlock();
        if(state.isAir() || state.hasBlockEntity() || !state.getFluidState().isEmpty() ||
            b instanceof FallingBlock || b instanceof EntityBlock || state.isSignalSource())return false;
        if(b instanceof Fort.Armour)return true;
        var id=BuiltInRegistries.BLOCK.getKey(b);
        if(!"minecraft".equals(id.getNamespace()))return false;
        if(Dissolve.trim(b))return true;
        if(b instanceof StairBlock || b instanceof SlabBlock || b instanceof FenceBlock ||
            b instanceof WallBlock || b instanceof IronBarsBlock)return true;
        String s=id.getPath();
        if(b instanceof RotatedPillarBlock)return s.endsWith("_log") || s.endsWith("_wood") ||
            s.endsWith("_stem") || s.endsWith("_hyphae") || s.endsWith("_pillar") || s.contains("basalt");
        return s.endsWith("_planks") || s.endsWith("_bricks") || s.endsWith("_tiles") || s.endsWith("_wool") ||
            s.endsWith("_glass") || s.endsWith("_terracotta") || s.endsWith("_concrete") ||
            s.endsWith("_sandstone") || s.endsWith("_cut_copper") ||
            switch(s){
                case "glass","terracotta","bricks","cobblestone","mossy_cobblestone","stone","smooth_stone",
                    "obsidian","crying_obsidian","deepslate","cobbled_deepslate","polished_deepslate","chiseled_deepslate",
                    "blackstone","polished_blackstone","gilded_blackstone","sandstone","red_sandstone","quartz_block",
                    "chiseled_quartz_block","prismarine","dark_prismarine","end_stone","purpur_block","bamboo_mosaic",
                    "granite","andesite","diorite","polished_granite","polished_andesite","polished_diorite","tuff",
                    "polished_tuff","chiseled_tuff","calcite","cut_copper","copper_block","iron_block","snow_block" -> true;
                default -> false;
            };
    }
    // A real fixture alone counts as occupation; an isolated placed fence or
    // plank does not. Four attributed structural blocks are a modest shelter.
    private static boolean fixture(BlockState s){
        return s.getBlock() instanceof BedBlock || s.getBlock() instanceof DoorBlock ||
            s.getBlock() instanceof EntityBlock;
    }
    private static boolean construction(BlockState s){
        return masonry(s) || !s.isAir() && s.getFluidState().isEmpty() &&
            !s.getBlock().defaultBlockState().hasBlockEntity() &&
            s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE,BlockPos.ZERO);
    }
    static boolean clearBuildings(ServerLevel w,Base candidate,Base previous){
        final boolean[] clear={true};
        final Map<UUID,Integer> foreign=new HashMap<>();
        candidate.chunks(key->{
            if(!clear[0])return;
            var chunk=w.getChunkSource().getChunkNow(net.minecraft.world.level.ChunkPos.getX(key),
                net.minecraft.world.level.ChunkPos.getZ(key));
            if(chunk==null){clear[0]=false;return;}
            var book=chunk.getExistingDataOrNull(FrostBases.BUILD_BOOK);
            if(book==null)return;
            for(var entry:book.builders.entrySet()){
                if(candidate.owner().equals(entry.getValue()))continue;
                BlockPos pos=BlockPos.of(entry.getKey());
                if(!candidate.contains(pos) || previous!=null && previous.contains(pos) ||
                   pos.getX()>>4!=chunk.getPos().x || pos.getZ()>>4!=chunk.getPos().z)continue;
                BlockState state=chunk.getBlockState(pos);
                if(fixture(state) || construction(state) && foreign.merge(entry.getValue(),1,Integer::sum)>=4){
                    clear[0]=false;return;
                }
            }
        });
        return clear[0];
    }
    private static void witnessBuildings(ServerLevel w,ServerPlayer p,Base home,List<BlockSnapshot> cells){
        // No invader can plant permanent registration vetoes inside an already
        // registered opponent's region. A guest remains an ordinary builder on free land.
        for(var cell:cells){
            if(home!=null && !home.owner().equals(p.getUUID()))continue;
            var pos=cell.getPos();
            if(!cell.getState().canBeReplaced() || !w.hasChunkAt(pos))continue;
            var local=ShelterService.forLevel(w).store.at(pos);
            if(local!=null && !local.owner().equals(p.getUUID()))continue;
            var state=w.getBlockState(pos);
            // Keep actual entrance builders for passive seals without turning a lone
            // trapdoor or gate into an occupation veto in clearBuildings.
            if(!construction(state) && !fixture(state) && !(state.getBlock() instanceof TrapDoorBlock) &&
                !(state.getBlock() instanceof FenceGateBlock))continue;
            var chunk=loaded(w,pos);
            if(chunk!=null){
                chunk.getData(FrostBases.BUILD_BOOK).builders.put(pos.asLong(),p.getUUID());
                chunk.setUnsaved(true);
            }
        }
    }
    private static boolean newCell(ServerLevel w,Base home,BlockSnapshot snap){
        var before=snap.getState();
        return home.contains(snap.getPos()) && !home.anchor(snap.getPos()) && loaded(w,snap.getPos())!=null &&
            !before.hasBlockEntity() && before.getFluidState().isEmpty() && (before.isAir() || before.canBeReplaced());
    }
    private static boolean holds(ServerPlayer p,Block block){
        for(var held:p.getHandSlots())if(held.getItem() instanceof BlockItem kit && kit.getBlock()==block)return true;
        return false;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void witnessed(BlockEvent.EntityPlaceEvent event){
        if(event.isCanceled() || !(event.getEntity() instanceof ServerPlayer p) || !(event.getLevel() instanceof ServerLevel w))return;
        // A training intruder has no second persistent builder identity.
        if(YardPractice.raiding(p))return;
        var service=ShelterService.forLevel(w);
        if(service==null || !service.player(p))return;
        var home=service.store.at(event.getPos());
        List<BlockSnapshot> cells=event instanceof BlockEvent.EntityMultiPlaceEvent e?e.getReplacedBlockSnapshots():List.of(event.getBlockSnapshot());
        witnessBuildings(w,p,home,cells);
        if(p.getOffhandItem().is(FrostBases.CHALK.get()) || home==null || home.detached() ||
            !home.owner().equals(p.getUUID()) || !service.online(home))return;
        if(cells.size()>4)return;
        Map<BlockPos,BlockSnapshot> newly=new HashMap<>();
        for(var cell:cells)if(newCell(w,home,cell) && !service.reserved(cell.getPos()))
            newly.put(cell.getPos().immutable(),cell);
        for(var pos:newly.keySet()){
            BlockState s=w.getBlockState(pos);
            if(!holds(p,s.getBlock()) || !p.canInteractWithBlock(pos,1.0))continue;
            long generation=ThreadLocalRandom.current().nextLong(1,Long.MAX_VALUE);
            if(s.getBlock() instanceof PowerBlock){
                if(!(w.getBlockEntity(pos) instanceof PowerNode node) || !p.getUUID().equals(node.owner()) || !node.complete(w))continue;
                var t=node.type();
                if(t==PowerType.NOTICES)continue;
                boolean full=true;
                for(int i=1;i<t.cells();i++)if(!newly.containsKey(PowerFoot.other(s,pos,i)))full=false;
                if(!full)continue;
                for(int i=1;i<t.cells();i++)record(w,home,PowerFoot.other(s,pos,i),generation,true);
            } else if(!masonry(s) || cells.size()!=1)continue;
            record(w,home,pos,generation,false);
        }
    }
    static void record(ServerLevel w,Base home,BlockPos pos,long generation,boolean part){
        var chunk=loaded(w,pos);
        if(chunk==null)return;
        chunk.getData(FrostBases.BUILD_BOOK).stamps.put(pos.asLong(),
            new Stamp(home.id(),generation,w.getBlockState(pos).getBlock(),part));
        chunk.setUnsaved(true);
    }
}
