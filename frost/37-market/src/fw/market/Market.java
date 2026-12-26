package fw.market;

import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.*;
import groundwork.Integrated;

@Mod("frostmarket")
public final class Market {
    private static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(Registries.BLOCK,"frostmarket");
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,"frostmarket");
    static final DeferredHolder<Block,NoticeBlock> BOARD=BLOCKS.register("board",NoticeBlock::new);
    static final DeferredHolder<Item,Wallet> WALLET=ITEMS.register("wallet",Wallet::new);
    static { ITEMS.register("board",()->new BlockItem(BOARD.get(),new Item.Properties())); }
    private static BlockPos plaza;
    private static final Set<UUID> arrivals=new HashSet<>();
    private static boolean party(){return Boolean.getBoolean("frost.lodge");}
    public Market(IEventBus modBus){
        BLOCKS.register(modBus);ITEMS.register(modBus);modBus.addListener(Wire::register);
        NeoForge.EVENT_BUS.register(this);
    }
    static boolean active(ServerPlayer p){
        return Ledger.live(p.getServer())&&p.isAlive()&&!p.isRemoved()&&!p.hasDisconnected()
            &&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&Integrated.questAvailable(p);
    }
    public static boolean ready(ServerPlayer p){
        return active(p)&&p.containerMenu==p.inventoryMenu&&p.inventoryMenu.getCarried().isEmpty();
    }
    public static boolean near(ServerPlayer p,Entity e){
        return p!=e&&e.isAlive()&&!e.isRemoved()&&p.level()==e.level()&&p.distanceToSqr(e)<=36&&p.hasLineOfSight(e);
    }
    @SubscribeEvent public void start(ServerStartedEvent event){
        if(party())return;
        var server=event.getServer();
        try{
            Ledger.start(server);
            Path dir=server.getServerDirectory().resolve("config/frostmarket");
            Files.createDirectories(dir);Board.config(dir);Shops.config(dir);
            if(Boolean.getBoolean("frost.market.place")&&Boolean.getBoolean("frost.fjord"))
                place(server.overworld());
            System.out.println("[FrostMarket] Ready at "+plaza+" · active ticks "+Ledger.now());
        }catch(Exception e){throw new IllegalStateException("FrostMarket: cannot safely load settlements",e);}
    }
    private static void place(ServerLevel world)throws ReflectiveOperationException{
        if(!world.getSharedSpawnPos().closerThan(new BlockPos(1680,66,-1571),4))return;
        // Same single-position permit as Groundwork's merchant stalls. No change to shelter protection.
        var put=groundwork.Groundwork.class.getDeclaredMethod("setMerchantDockBlock",ServerLevel.class,
            BlockPos.class,net.minecraft.world.level.block.state.BlockState.class);
        put.setAccessible(true);
        long saved=Ledger.data().getLong("plaza");
        for(int dx:new int[]{2,-2,3,-3,1,-1}){
            BlockPos pos=new BlockPos(1680+dx,66,-1573);
            if(saved!=0&&pos.asLong()!=saved)continue;
            if(!world.getBlockState(pos.below()).isFaceSturdy(world,pos.below(),Direction.UP))continue;
            if(!world.getBlockState(pos).is(BOARD.get())){
                if(!world.isEmptyBlock(pos)||!world.isEmptyBlock(pos.above()))continue;
                var board=BOARD.get().defaultBlockState().setValue(NoticeBlock.FACING,Direction.SOUTH);
                if(!groundwork.Groundwork.protects(world,pos))continue;
                put.invoke(null,world,pos,board);
                if(!world.getBlockState(pos).is(BOARD.get()))continue;
            }
            if(world.isEmptyBlock(pos.above()))
                put.invoke(null,world,pos.above(),NoticeBlock.upper(world.getBlockState(pos)));
            if(!NoticeBlock.isUpper(world.getBlockState(pos.above())))continue;
            plaza=pos;
            if(saved==0)Ledger.update(root->{root.putLong("plaza",pos.asLong());return null;});
            return;
        }
        System.err.println("[FrostMarket] No empty place at the pavilion. Skipped board.");
    }
    @SubscribeEvent public void stop(ServerStoppingEvent event){
        Page.clear();Trade.clear();Ledger.stop();arrivals.clear();plaza=null;
    }
    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer p){
            Page.close(p);Trade.leave(p);arrivals.remove(p.getUUID());
        }
    }
    @SubscribeEvent public void tick(ServerTickEvent.Post event){
        var server=event.getServer();
        if(!Ledger.live(server))return;
        Page.tick();Trade.tick();
        if(Integrated.freezes(server.overworld())||!server.tickRateManager().runsNormally()
            ||server.getPlayerList().getPlayers().stream().noneMatch(Market::active))return;
        Ledger.tick();if(Ledger.now()%20!=0)return;
        Shops.tick(server);Board.tick(server);
        for(var p:server.getPlayerList().getPlayers())if(ready(p)){
            if(!Page.busy(p))Ledger.collect(p,false);
            if(plaza!=null&&p.level()==server.overworld()&&plaza.closerToCenterThan(p.position(),7)
                &&!Page.busy(p)&&arrivals.add(p.getUUID()))
                Page.message(p,"Доска у навеса · ПКМ     Торговец или игрок · Shift + ПКМ");
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void specific(PlayerInteractEvent.EntityInteractSpecific e){interact(e,e.getTarget());}
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void generic(PlayerInteractEvent.EntityInteract e){interact(e,e.getTarget());}
    private void interact(PlayerInteractEvent e,Entity npc){
        Player actor=e.getEntity();
        if(party()||!actor.isShiftKeyDown()||(!(npc instanceof Player)&&!Shops.handles(npc,true)))return;
        if(e instanceof PlayerInteractEvent.EntityInteract a){a.setCancellationResult(InteractionResult.SUCCESS);a.setCanceled(true);}
        if(e instanceof PlayerInteractEvent.EntityInteractSpecific b){b.setCancellationResult(InteractionResult.SUCCESS);b.setCanceled(true);}
        if(e.getHand()!=InteractionHand.MAIN_HAND||!(actor instanceof ServerPlayer p)||!near(p,npc)||!ready(p))return;
        if(npc instanceof ServerPlayer other)Trade.invite(p,other);
        else if(!Page.busy(p))Page.open(p,()->near(p,npc)&&Shops.handles(npc,true),false,()->Shops.open(p,npc));
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void block(PlayerInteractEvent.RightClickBlock e){
        if(party()||!e.getLevel().getBlockState(e.getPos()).is(BOARD.get()))return;
        e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);
        if(e.getEntity() instanceof ServerPlayer p)openBoard(p,base(p,e.getPos()));
    }
    /** Optional menu entry point. The physical board is always required for hand-over. */
    public static boolean openBoard(ServerPlayer p,BlockPos pos){
        if(!ready(p)||!at(p,pos))return false;
        Page.open(p,()->at(p,pos),true,()->{Ledger.collect(p,true);Board.open(p);});
        return true;
    }
    private static BlockPos base(ServerPlayer p,BlockPos pos){
        return NoticeBlock.isUpper(p.level().getBlockState(pos))?pos.below():pos;
    }
    private static boolean at(ServerPlayer p,BlockPos pos){
        if(plaza!=null&&!pos.equals(plaza)||p.level().dimension()!=Level.OVERWORLD||!pos.closerToCenterThan(p.position(),6)
            ||!p.level().getBlockState(pos).is(BOARD.get()))return false;
        var hit=p.level().clip(new ClipContext(p.getEyePosition(),Vec3.atCenterOf(pos),
            ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        return hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK&&pos.equals(base(p,hit.getBlockPos()));
    }
}
