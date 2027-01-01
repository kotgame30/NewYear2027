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
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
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
    private static boolean cashOnly;
    static boolean cashOnly(){return cashOnly;}
    private static boolean party(){return Boolean.getBoolean("frost.lodge");}
    public Market(IEventBus modBus){
        Keepsakes.register(ITEMS);
        RavenPress.register(ITEMS);Haul.register(ITEMS);
        Foma.register(modBus);
        CoinSounds.register(modBus);
        BLOCKS.register(modBus);ITEMS.register(modBus);modBus.addListener(Wire::register);
        NeoForge.EVENT_BUS.register(this);
        NeoForge.EVENT_BUS.register(new SiteGuard());
        NeoForge.EVENT_BUS.addListener(MarketAdmin::register);
    }
    static boolean active(ServerPlayer p){
        return Ledger.live(p.getServer())&&p.isAlive()&&!p.isRemoved()&&!p.hasDisconnected()
            &&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&((cashOnly&&!Integrated.freezes(p.level()))||Integrated.questAvailable(p)||SiteBook.permitted(p));
    }
    public static Item walletItem(){return WALLET.get();}
    public static boolean ready(ServerPlayer p){
        return active(p)&&!Ledger.blocked(p.getUUID())&&p.containerMenu==p.inventoryMenu&&p.inventoryMenu.getCarried().isEmpty();
    }
    static boolean within(ServerPlayer p,Entity e){
        return p!=e&&e.isAlive()&&!e.isRemoved()&&p.level()==e.level()&&p.distanceToSqr(e)<=36;
    }
    public static boolean near(ServerPlayer p,Entity e){
        return within(p,e)&&(p.hasLineOfSight(e)||Page.atCounter(p,e));
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void startSites(ServerStartedEvent e){
        var server=e.getServer();
        if(party()||Boolean.getBoolean("frost.market.cashOnly")&&server.isDedicatedServer()
            &&Set.of("127.0.0.1","::1","localhost").contains(server.getLocalIp()))return;
        try{SiteBook.start(e.getServer().overworld());}
        catch(java.io.IOException error){throw new IllegalStateException("FrostMarket sites",error);}
    }
    @SubscribeEvent public void join(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e){SiteActors.join(e);}
    @SubscribeEvent public void tracker(PlayerEvent.StartTracking e){
        if(e.getEntity() instanceof ServerPlayer p){
            SiteSync.track(p,e.getTarget());
            MarketDirection.tracked(p,e.getTarget());
        }
    }
    @SubscribeEvent public void login(PlayerEvent.PlayerLoggedInEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&!party()&&!cashOnly){SiteSync.sync(p);MarketSources.dirty();Lifeline.reconcile(p);}
    }
    static BlockPos noticeAnchor(){return plaza;}
    static void plaza(SiteFrame f){plaza=f.mode().equals("off")?null:f.anchor();}
    @SubscribeEvent public void start(ServerStartedEvent event){
        if(party())return;
        var server=event.getServer();
        try{
            cashOnly=Boolean.getBoolean("frost.market.cashOnly")&&server.isDedicatedServer()
                &&Set.of("127.0.0.1","::1","localhost").contains(server.getLocalIp());
            Ledger.start(server);
            Path dir=server.getServerDirectory().resolve("config/frostmarket");
            Files.createDirectories(dir);Settlement.configure(dir,cashOnly);Board.config(dir);Shops.config(dir);Haul.config(dir);Parking.config(dir);Voice.config(dir);
            BoardOrders.reconcile(server);
            MarketCash.open(server,dir);
            MarketDirection.configure(!cashOnly&&Boolean.getBoolean("frost.market.direction"));
            if(SiteBook.moved("board")!=null)plaza(SiteBook.moved("board"));
            else if(!cashOnly&&Boolean.getBoolean("frost.market.place")&&Boolean.getBoolean("frost.fjord"))
                place(server.overworld());
            if(SiteBook.current!=null)SiteBook.current.prepared();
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
        if(RomaLayout.shifted()){
            if(!bindRomaBoard(world))System.err.println("[FrostMarket] Roma31 board awaiting verified loaded halves. No placement attempted.");
            return;
        }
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
    /** Retry only a read-only bind after the spawn chunk arrives. Never put or repair blocks here. */
    private static boolean bindRomaBoard(ServerLevel world){
        var pos=RomaLayout.board();
        if(Ledger.data().getLong("plaza")!=pos.asLong()||!world.hasChunkAt(pos))return false;
        var lower=world.getBlockState(pos);var upper=world.getBlockState(pos.above());
        if(!lower.is(BOARD.get())||NoticeBlock.isUpper(lower)||lower.getValue(NoticeBlock.FACING)!=Direction.EAST||
           !upper.is(BOARD.get())||!NoticeBlock.isUpper(upper)||upper.getValue(NoticeBlock.FACING)!=Direction.EAST)return false;
        plaza=pos;System.out.println("[FrostMarket] Roma31 board bound to verified map halves.");return true;
    }
    @SubscribeEvent public void stop(ServerStoppingEvent event){
        Banya.stop();MarketSources.stop();MarketCash.close();cashOnly=false;CoinSounds.clear();
        MarketDirection.clear();Settlement.reset();Journey.shutdown();Foma.stop();Page.clear();Trade.clear();Ledger.stop();SiteActors.stop();SiteBook.stop();plaza=null;
    }
    @SubscribeEvent public void clonePlayer(PlayerEvent.Clone event){
        if(party()||!(event.getEntity() instanceof ServerPlayer player))return;
        if(!(event.getOriginal() instanceof ServerPlayer old))return;
        if(!player.getUUID().equals(old.getUUID()))return;
        long saved=old.getPersistentData().getLong(InventoryFence.KEY);
        if(saved>player.getPersistentData().getLong(InventoryFence.KEY))
            player.getPersistentData().putLong(InventoryFence.KEY,saved);
        Trade.leave(old);
        Page.close(old);
    }
    @SubscribeEvent public void logout(PlayerEvent.PlayerLoggedOutEvent event){
        if(event.getEntity() instanceof ServerPlayer p){
            if(Foma.live!=null)Gelik.eject(Foma.live,p);
            MarketSources.logout(p);SiteSync.logout(p);Page.close(p);Trade.leave(p);
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public void toss(ItemTossEvent e){CoinSounds.tossed(e.getEntity());}
    @SubscribeEvent public void tick(ServerTickEvent.Post event){
        CoinSounds.tick();
        Ledger.checkSnapshots(event.getServer());
        var server=event.getServer();
        if(!Ledger.live(server))return;
        if(!cashOnly&&plaza==null&&SiteBook.current!=null&&SiteBook.current.roma31&&
            SiteBook.moved("board")==null&&SiteBook.visible("board")&&Boolean.getBoolean("frost.market.place")&&
            Boolean.getBoolean("frost.fjord")&&server.getTickCount()%20==0)bindRomaBoard(server.overworld());
        if(!cashOnly)MarketSources.tick(server);
        Page.tick();Trade.tick();
        SiteActors.tick(server.overworld());
        if(Integrated.freezes(server.overworld())||!server.tickRateManager().runsNormally()
            ||server.getPlayerList().getPlayers().stream().noneMatch(Market::active))return;
        Ledger.tick();
        if(cashOnly){
            if(Ledger.now()%20==0)for(var player:server.getPlayerList().getPlayers())if(ready(player))Ledger.collect(player,false);
            return;
        }
        Banya.tick(server.overworld());
        Winch.tick(server.overworld());
        MarketDirection.tick();
        Parking.tick(server.overworld());
        if(Foma.live!=null)Foma.live.voice.update(Foma.live);
        if(Ledger.now()%20!=0)return;
        Shops.tick(server);Board.tick(server);
        for(var p:server.getPlayerList().getPlayers())if(ready(p)){
            if(!Page.busy(p))Ledger.collect(p,false);
            DriveBench.signal(p);
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void specific(PlayerInteractEvent.EntityInteractSpecific e){interact(e,e.getTarget());}
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void generic(PlayerInteractEvent.EntityInteract e){interact(e,e.getTarget());}
    private void interact(PlayerInteractEvent e,Entity npc){
        Player actor=e.getEntity();
        boolean road=npc instanceof Foma||npc instanceof Gelik;
        if(cashOnly||party())return;
        if(!road){
            if(npc instanceof Player){
                if(!actor.isShiftKeyDown())return;
            }else{
                if(!Shops.handles(npc,true))return;
            }
        }
        if(npc instanceof Player&&Trade.gunInHand(actor)){
            if(actor instanceof ServerPlayer p&&e.getHand()==InteractionHand.MAIN_HAND)Trade.freeHand(p);
            return;
        }
        if(e instanceof PlayerInteractEvent.EntityInteract a){a.setCancellationResult(InteractionResult.SUCCESS);a.setCanceled(true);}
        if(e instanceof PlayerInteractEvent.EntityInteractSpecific b){b.setCancellationResult(InteractionResult.SUCCESS);b.setCanceled(true);}
        if(e.getHand()!=InteractionHand.MAIN_HAND||!(actor instanceof ServerPlayer p)||!ready(p))return;
        // A long chassis has several separate pivots. A ray to the hinge is not
        // a test for reach or visibility of the panel under the cursor.
        if(npc instanceof Gelik g){
            if(Foma.live!=null)Gelik.interact(Foma.live,p,g,null);
            return;
        }
        if(!near(p,npc))return;
        if(road)Foma.interact(p,npc,e instanceof PlayerInteractEvent.EntityInteractSpecific s?s.getLocalPos():null);
        else if(npc instanceof ServerPlayer other)Trade.invite(p,other);
        else if(!Page.busy(p))Page.open(p,()->near(p,npc)&&Shops.handles(npc,true),false,()->Shops.open(p,npc));
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public void block(PlayerInteractEvent.RightClickBlock e){
        if(cashOnly||party())return;
        if(e.getLevel().isClientSide&&e.getHand()==InteractionHand.MAIN_HAND&&MarketClient.surface(e.getLevel(),e.getPos())){
            e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);return;
        }
        if(e.getHand()==InteractionHand.MAIN_HAND&&e.getEntity() instanceof ServerPlayer player&&
            (Dispatch.click(player,e.getPos())||Semaphore.click(player,e.getPos())||DriveBench.click(player,e.getPos())||Banya.click(player,e.getPos())||Lifeline.click(player,e.getPos())||BenchService.click(player,e.getPos()))){
            e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);return;
        }
        if(!e.getLevel().getBlockState(e.getPos()).is(BOARD.get()))return;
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
        if(!SiteBook.visible("board")||SiteBook.current!=null&&SiteBook.current.roma31&&plaza==null||plaza!=null&&!pos.equals(plaza)||p.level().dimension()!=Level.OVERWORLD||!pos.closerToCenterThan(p.position(),6)
            ||!p.level().getBlockState(pos).is(BOARD.get()))return false;
        var hit=p.level().clip(new ClipContext(p.getEyePosition(),Vec3.atCenterOf(pos),
            ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        return hit.getType()==net.minecraft.world.phys.HitResult.Type.BLOCK&&pos.equals(base(p,hit.getBlockPos()));
    }
}
