package groundwork;

import java.io.IOException;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** The host keeps the game in memory. Only the normal Arena owns the six snapshots.
 * A power loss turns an unfinished match into the same queued, award-free return. */
public final class TableRoom {
    public interface Host {
        boolean clear(List<ServerPlayer> players);
        void worn(ServerPlayer p,net.minecraft.nbt.CompoundTag snapshot,boolean restore) throws IOException;
        boolean safeExit(ServerLevel level, Vec3 point);
        void tick();
        void show(ServerPlayer player);
        void test(ServerPlayer player, String station);
    }
    private final Integrated mod;
    private final Arena arena;
    private Host host;
    private boolean starting, releasing, open, returning, reportedWait;
    private int retry;
    private static final BlockPos DESK = new BlockPos(-39,101,-8);
    private record Terminal(String key, BlockPos pos, Block block) {}
    private static final List<Terminal> POSTS = List.of(
        new Terminal("generator",new BlockPos(-41,101,-10),Blocks.WAXED_COPPER_BULB),
        new Terminal("filter",new BlockPos(-39,101,-10),Blocks.WAXED_OXIDIZED_COPPER_GRATE),
        new Terminal("radio",new BlockPos(-37,101,-10),Blocks.JUKEBOX));

    TableRoom(Integrated mod,Arena arena) {this.mod=mod; this.arena=arena;}
    public static TableRoom connect(MinecraftServer server,Host h) {
        var room=Integrated.tableRoom(server);
        if (!server.isSameThread() || room.host!=null) throw new IllegalStateException("FW30 T01");
        room.host=Objects.requireNonNull(h);
        return room;
    }
    static MutableComponent link() {
        return Component.literal("  [Игровой стол]").withStyle(s->s.withColor(net.minecraft.ChatFormatting.GOLD)
            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/frost table")));
    }
    private static void place(ServerLevel w,BlockPos pos,net.minecraft.world.level.block.state.BlockState state) {
        if(w.getBlockState(pos)!=state)
            w.setBlock(pos,state,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
    }
    void setup(boolean interrupted) {
        returning=open=interrupted;
        reportedWait=false;
        starting=releasing=false;
        retry=0;
        var level=arena.level();
        if (!net.neoforged.fml.ModList.get().isLoaded("frostseason"))return;
        // Weathering changes block identity and would silently disable all three stations.
        for(var post:POSTS)place(level,post.pos,post.block.defaultBlockState());
        for(int z=-1;z<=2;z++)
            place(level,DESK.offset(0,0,z),Blocks.DARK_OAK_SLAB.defaultBlockState()
                .setValue(BlockStateProperties.SLAB_TYPE,SlabType.TOP));
        place(level,DESK.above(),Blocks.LANTERN.defaultBlockState());
        if(interrupted)System.out.println("FROST TABLE RETURN QUEUED");
    }
    public boolean stations() {
        if(Boolean.getBoolean("frost.table.seated"))return false;
        for(var site:POSTS)if(!arena.level().getBlockState(site.pos).is(site.block))return false;
        return true;
    }
    private boolean valid(ServerPlayer p) {
        return p!=null && p.getServer()==mod.server && p.isAlive() && !p.isRemoved() &&
            !p.isFakePlayer() && p.connection!=null && p.connection.isAcceptingMessages() &&
            !p.hasDisconnected() && mod.server.getPlayerList().getPlayer(p.getUUID())==p;
    }
    public boolean inside(ServerPlayer p) {
        return valid(p) && WinterLodge.contains(p) && (arena.party!=null || arena.pending(p));
    }
    public boolean inLodge(){return arena.party!=null || arena.inLodge();}
    public boolean separate(){return arena.party!=null;}
    public boolean held(){return open||starting;}
    boolean locked(){return held()&&!releasing;}
    boolean recording(){return starting;}
    void worn(ServerPlayer p,boolean restore)throws IOException{
        if(host==null||separate()||!arena.pending(p))return;
        var snapshot=mod.store.view().getCompound("event").getCompound("players")
            .getCompound(p.getStringUUID()).getCompound("snapshot");
        host.worn(p,snapshot,restore);
    }
    boolean entryClear(List<ServerPlayer> players) {
        return players.size()==6 && host!=null && (starting || host.clear(players));
    }
    public boolean allowed() {
        return mod.ready() && host!=null && !held() && !arena.racing() && !arena.inviting()
            && !arena.trust.protectedNow() && !arena.trust.gather.active()
            && (arena.party==null || !arena.party.invited());
    }
    boolean permits(net.minecraft.nbt.CompoundTag record,ServerLevel w,Vec3 at) {
        if(!record.getBoolean("tableTransfer"))return true;
        return host!=null && host.safeExit(w,at);
    }
    public boolean canStart(List<ServerPlayer> six) {
        if(!allowed() || six.size()!=6 || mod.server.getPlayerCount()!=6 ||
           six.stream().map(ServerPlayer::getUUID).distinct().count()!=6 || !six.stream().allMatch(this::valid))return false;
        if(!inLodge())return six.stream().allMatch(arena::transferable) && host.clear(six);
        if(!six.stream().allMatch(this::inside))return false;
        if(separate())return true;
        var e=mod.store.view().getCompound("event");
        var records=e.getCompound("players");
        return e.getBoolean("tableSafe") && records.getAllKeys().size()==6 &&
            six.stream().allMatch(p->records.getCompound(p.getStringUUID()).getString("id").equals(e.getString("id")));
    }
    /** Never invoke pause twice. Mark an existing break in-place, preserving id, timer and inventory. */
    public boolean begin(List<ServerPlayer> six) {
        if(!mod.server.isSameThread() || !canStart(six))return false;
        starting=true;
        try {
            if(!inLodge()) {
                if(arena.pause()!=1)return false;
            }else if(!separate()){
                var next=mod.store.edit();
                var e=next.getCompound("event");
                e.putBoolean("table",true);
                for(var p:six)e.getCompound("players").getCompound(p.getStringUUID()).putBoolean("tableTransfer",true);
                mod.store.commit(next);
            }
            open=true;
            arena.resetReady();
            for(int i=0;i<6;i++)seat(six.get(i),i);
            return true;
        }catch(IOException|RuntimeException ex){
            if(open)requestReturn();
            else mod.fail(ex);
            return false;
        }finally{starting=false;}
    }
    public void seat(ServerPlayer p,int index)throws IOException {
        if(!inside(p) || index<0 || index>=6)throw new IOException("FW30 T02");
        boolean west=index%2==0;
        double x=west?-40.5:-36.5,z=-8.5+index/2;
        if(!p.teleportTo(arena.level(),x,101,z,Set.of(),west?-90:90,9))throw new IOException("FW30 T03");
        p.resetFallDistance();
    }
    public void requestReturn(){
        if(open&&!returning){returning=true;reportedWait=false;retry=0;}
    }
    private void waitHere(){
        if(!reportedWait){
            System.out.println("FROST TABLE RETURN WAIT");
            reportedWait=true;
        }
        // Keep this in the action bar, including for a guest who just reconnected.
        var text=Component.literal("Выживание на паузе. Вернёмся вместе, когда будет безопасно.");
        for(var p:mod.server.getPlayerList().getPlayers())if(inside(p))p.displayClientMessage(text,true);
    }
    void tick() {
        if(host!=null&&!returning)host.tick();
        if(!returning || retry-->0)return;
        retry=39;
        if(separate()){
            for(var p:List.copyOf(mod.server.getPlayerList().getPlayers()))if(valid(p))arena.party.arrive(p);
            open=returning=false;
            return;
        }
        // Check all six, even after a disconnect. Never partially resume just to clear a table.
        if(host==null || !arena.returnPlacesClear()){waitHere();return;}
        releasing=true;
        try {
            if(arena.resumeTable()==1)open=returning=false;
            else waitHere();
        }finally{releasing=false;}
    }
    void use(PlayerInteractEvent.RightClickBlock e) {
        if (host==null || !mod.ready() || !(e.getEntity() instanceof ServerPlayer p)
            || e.getHand()!=InteractionHand.MAIN_HAND || !p.getMainHandItem().isEmpty()
            || !inside(p) || !inLodge() || returning || arena.racing() || arena.trust.gather.active())return;
        var pos=e.getPos();
        if (p.distanceToSqr(pos.getCenter())>4.5*4.5 || !p.canInteractWithBlock(pos,0))return;
        var hit=p.pick(4.5,1.0F,false);
        if(!(hit instanceof BlockHitResult block) || hit.getType()!=HitResult.Type.BLOCK || !pos.equals(block.getBlockPos()))return;
        if(pos.getX()==DESK.getX() && pos.getY()==DESK.getY() && pos.getZ()>=-9 && pos.getZ()<=-6
            && p.level().getBlockState(pos).is(Blocks.DARK_OAK_SLAB)) {
            host.show(p);return;
        }
        if(!open || !stations())return;
        for(var post:POSTS)if(pos.equals(post.pos)){host.test(p,post.key);return;}
    }
}
