
package groundwork;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.level.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

final class FishingPier {
    static final UUID ID=UUID.fromString("c65ba991-502b-4918-a732-8dea33d98982");
    static final BlockPos NPC=new BlockPos(1736,63,-1500), CHEST=new BlockPos(1735,60,-1497);
    private static final BlockPos LAMP=new BlockPos(1737,63,-1501), SEAT=new BlockPos(1734,63,-1500);
    private static final String DATA="frost_walrus_pier_v1", KEY="frost_walrus_old_key_v1";
    private static final SavedData.Factory<State> FACTORY=new SavedData.Factory<>(State::new,State::load);
    private static final TicketType<ChunkPos> PIER_TICKET=TicketType.create("frost_walrus_pier",Comparator.comparingLong(ChunkPos::toLong),200);
    private boolean ready,attempt=true,ticketRequested;
    private static final class State extends SavedData{
        boolean built;
        CompoundTag claimed=new CompoundTag();
        static State load(CompoundTag tag,HolderLookup.Provider lookup){
            var s=new State();s.built=tag.getBoolean("built");s.claimed=tag.getCompound("claimed");return s;
        }
        @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup){
            tag.putBoolean("built",built);tag.put("claimed",claimed.copy());return tag;
        }
    }
    FishingPier(){
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::fished);
        NeoForge.EVENT_BUS.addListener(this::click);
        NeoForge.EVENT_BUS.addListener(this::talk);
        NeoForge.EVENT_BUS.addListener(this::breaking);
        NeoForge.EVENT_BUS.addListener(this::placing);
        NeoForge.EVENT_BUS.addListener(this::explode);
    }
    private static boolean hole(BlockPos p){
        return p.getY()==62&&p.getX()>=1734&&p.getX()<=1736&&p.getZ()>=-1498&&p.getZ()<=-1497;
    }
    private static boolean pier(BlockPos p){
        return hole(p)||CHEST.equals(p)||LAMP.equals(p)||SEAT.equals(p)
            ||(p.getY()==62&&p.getX()>=1734&&p.getX()<=1737&&p.getZ()>=-1501&&p.getZ()<=-1499);
    }
    private static State state(ServerLevel level){return level.getDataStorage().computeIfAbsent(FACTORY,DATA);}
    private static Map<BlockPos,BlockState> layout(){
        var m=new LinkedHashMap<BlockPos,BlockState>();
        for(int x=1734;x<=1737;x++)for(int z=-1501;z<=-1499;z++){
            m.put(new BlockPos(x,62,z),(x==1734||x==1737?Blocks.STRIPPED_SPRUCE_WOOD:Blocks.SPRUCE_PLANKS).defaultBlockState());
            m.put(new BlockPos(x,63,z),Blocks.AIR.defaultBlockState());
        }
        for(int x=1734;x<=1736;x++)for(int z=-1498;z<=-1497;z++)
            m.put(new BlockPos(x,62,z),Blocks.WATER.defaultBlockState());
        m.put(LAMP,Blocks.LANTERN.defaultBlockState());
        m.put(SEAT,Blocks.SPRUCE_SLAB.defaultBlockState());
        m.put(CHEST,Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING,Direction.NORTH).setValue(ChestBlock.WATERLOGGED,true));
        return m;
    }
    private static boolean replaceable(BlockState b,int y){
        return y==60?(b.is(Blocks.WATER)||b.is(Blocks.CLAY)||b.is(Blocks.GRAVEL)||b.is(Blocks.SAND)):
            b.isAir()||b.is(Blocks.SNOW)||b.is(Blocks.ICE)||b.is(Blocks.WATER);
    }
    private void tick(ServerTickEvent.Post event){
        var level=event.getServer().overworld();
        if(ready){
            if(level.getGameTime()%40==0&&level.hasChunkAt(NPC))
                for(int x=1734;x<=1736;x++)for(int z=-1498;z<=-1497;z++){
                    var p=new BlockPos(x,62,z);
                    if(level.getBlockState(p).is(Blocks.ICE))level.setBlockAndUpdate(p,Blocks.WATER.defaultBlockState());
                }
            return;
        }
        if(!attempt||level.getGameTime()%20!=0)return;
        if(level.getSeed()!=20270101L||level.getWorldBorder().getSize()!=1700||!java.nio.file.Files.isRegularFile(event.getServer().getWorldPath(LevelResource.ROOT).resolve("lucky-sites.tsv"))){
            attempt=false; System.err.println("FROST WALRUS skipped: expected Deep Winter map");return;
        }
        if(!ticketRequested){
            var chunk=new ChunkPos(NPC);
            level.getChunkSource().addRegionTicket(PIER_TICKET,chunk,2,chunk);
            ticketRequested=true;
        }
        if(!level.areEntitiesLoaded(ChunkPos.asLong(NPC)))return;
        var state=state(level);
        if(!state.built){
            var map=layout();
            for(var e:map.entrySet()){
                var p=e.getKey();var existing=level.getBlockState(p);
                if(Groundwork.protects(level,p)||level.getBlockEntity(p)!=null||(!existing.equals(e.getValue())&&!replaceable(existing,p.getY()))){
                    attempt=false;System.err.println("FROST WALRUS site obstructed at "+p+": "+existing);return;
                }
            }
            map.forEach((p,b)->level.setBlock(p,b,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE));
            state.built=true;state.setDirty();
        }
        if(level.getEntity(ID)==null){
            var npc=WalrusFisherman.TYPE.get().create(level);
            if(npc==null)throw new IllegalStateException("walrus type missing");
            npc.setUUID(ID);
            npc.setCustomName(Component.literal("\u041c\u043e\u0440\u0436-\u0440\u044b\u0431\u0430\u043a"));
            npc.moveTo(1736.55,63,-1499.72,0,0);
            if(!level.addFreshEntity(npc)){attempt=false;System.err.println("FROST WALRUS spawn refused");return;}
        }else if(!(level.getEntity(ID) instanceof WalrusFisherman)){
            attempt=false;System.err.println("FROST WALRUS UUID conflict");return;
        }
        ready=true;
        System.out.printf("FROST WALRUS READY npc=%s chest=%s%n",NPC,CHEST);
    }
    private boolean here(ServerLevel l){return ready&&l.dimension().equals(ServerLevel.OVERWORLD);}
    private static boolean isKey(ItemStack stack){
        var data=stack.get(DataComponents.CUSTOM_DATA);
        return stack.is(Items.TRIPWIRE_HOOK)&&data!=null&&data.copyTag().getBoolean(KEY);
    }
    private static ItemStack key(){
        var k=new ItemStack(Items.TRIPWIRE_HOOK);
        var tag=new CompoundTag();tag.putBoolean(KEY,true);
        k.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
        k.set(DataComponents.CUSTOM_NAME,Component.literal("\u0421\u0442\u0430\u0440\u044b\u0439 \u043a\u043b\u044e\u0447 \u0441\u043e \u0434\u043d\u0430").withStyle(ChatFormatting.GOLD));
        return k;
    }
    private void fished(ItemFishedEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!here(p.serverLevel())||p.isCreative()||p.isSpectator()||e.getDrops().isEmpty())return;
        var hp=e.getHookEntity().blockPosition();
        if(!hole(new BlockPos(hp.getX(),62,hp.getZ()))||Math.abs(e.getHookEntity().getY()-62.8)>1.2)return;
        if(p.serverLevel().getEntity(ID) instanceof WalrusFisherman w)w.reel();
        if(state(p.serverLevel()).claimed.getBoolean(p.getStringUUID())||p.getInventory().items.stream().anyMatch(FishingPier::isKey))return;
        if(p.getRandom().nextInt(8)==0){
            e.getDrops().clear();
            e.getDrops().add(key());
            p.displayClientMessage(Component.literal("\u042d\u0442\u043e \u043d\u0435 \u0440\u044b\u0431\u0430. \u041f\u043e\u0445\u043e\u0436\u0435, \u043a\u043b\u044e\u0447 \u043e\u0442 \u0441\u0443\u043d\u0434\u0443\u043a\u0430 \u043f\u043e\u0434\u043e \u043b\u044c\u0434\u043e\u043c."),true);
        }
    }
    private static void give(ServerPlayer p,ItemStack s){p.getInventory().add(s);if(!s.isEmpty())p.drop(s,false);}
    private void click(PlayerInteractEvent.RightClickBlock e){
        if(!CHEST.equals(e.getPos())||!(e.getEntity() instanceof ServerPlayer p)||!here(p.serverLevel()))return;
        e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);
        var state=state(p.serverLevel());String id=p.getStringUUID();
        if(p.isCreative()||p.isSpectator())return;
        if(state.claimed.getBoolean(id)){
            p.displayClientMessage(Component.literal("\u0422\u044b \u0443\u0436\u0435 \u0437\u0430\u0431\u0440\u0430\u043b \u0441\u0432\u043e\u0439 \u0443\u043b\u043e\u0432."),true);return;
        }
        var k=p.getItemInHand(e.getHand());
        if(!isKey(k)){
            p.displayClientMessage(Component.literal("\u041d\u0443\u0436\u0435\u043d \u0441\u0442\u0430\u0440\u044b\u0439 \u043a\u043b\u044e\u0447. \u041f\u043e\u043f\u0440\u043e\u0431\u0443\u0439 \u0443\u0434\u043e\u0447\u043a\u0443 \u0443 \u043f\u0440\u043e\u0440\u0443\u0431\u0438."),true);return;
        }
        state.claimed.putBoolean(id,true);state.setDirty();k.shrink(1);
        give(p,new ItemStack(Items.NAME_TAG));give(p,new ItemStack(Items.IRON_INGOT,3));give(p,new ItemStack(Items.GLOW_INK_SAC,2));
        p.serverLevel().playSound(null,CHEST,SoundEvents.CHEST_OPEN,SoundSource.BLOCKS,.8f,.9f);
        p.displayClientMessage(Component.literal("\u0422\u0430\u0439\u043d\u0438\u043a \u043c\u043e\u0440\u0436\u0430 \u043e\u0442\u043a\u0440\u044b\u0442!").withStyle(ChatFormatting.GOLD),true);
        if(Boolean.getBoolean("frost.previewTrace"))System.out.println("FROST WALRUS CACHE CLAIMED "+id);
    }
    private void talk(PlayerInteractEvent.EntityInteract e){
        if(!(e.getTarget() instanceof WalrusFisherman w)||!(e.getEntity() instanceof ServerPlayer p)||!here(p.serverLevel()))return;
        e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);
        p.displayClientMessage(Component.literal("\u041c\u043e\u0440\u0436: \u041a\u0438\u0434\u0430\u0439 \u043f\u043e\u043f\u043b\u0430\u0432\u043e\u043a \u0443 \u043c\u043e\u0435\u0439 \u0431\u043e\u0447\u043a\u0438. \u0422\u0443\u0442 \u0438\u043d\u043e\u0433\u0434\u0430 \u043a\u043b\u044e\u0451\u0442 \u043d\u0435 \u0442\u043e\u043b\u044c\u043a\u043e \u0440\u044b\u0431\u0430."),true);
    }
    private void breaking(BlockEvent.BreakEvent e){
        if(e.getLevel() instanceof ServerLevel l&&here(l)&&pier(e.getPos()))e.setCanceled(true);
    }
    private void placing(BlockEvent.EntityPlaceEvent e){
        if(e.getLevel() instanceof ServerLevel l&&here(l)&&(pier(e.getPos())||hole(e.getPos().below())))e.setCanceled(true);
    }
    private void explode(ExplosionEvent.Detonate e){
        if(e.getLevel() instanceof ServerLevel l&&here(l))e.getAffectedBlocks().removeIf(FishingPier::pier);
    }
}
