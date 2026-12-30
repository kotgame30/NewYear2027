package shelterchecks;

import frostbases.Panel;
import frostbases.Part;
import frostbases.AccessMenu;
import frostbases.GateBlock;
import frostbases.RaidPolicy;
import frostbases.api.ShelterEvents;
import java.nio.file.*;
import java.util.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.items.IItemHandler;
import static frostbases.RaidPolicy.Action.*;

@Mod("frostbases_checks")
public final class Scenario {
    private static final BlockPos CORE = new BlockPos(96, 10, 96), SAFE = CORE.east(2);
    private static final BlockPos CHEST = CORE.west(2), WALL = CORE.south(2), EDGE = CORE.east(4).below(5);
    private static Path snapshotRoot, actorFile;
    private final String mode = System.getProperty("frostbases.check", "");
    private final boolean deliveryRun=mode.equals("cargo");
    private CargoTrip cargo;
    private final boolean radioRun=mode.equals("radioPair");
    private RadioPair fieldRadio;
    private final boolean combatRun=mode.equals("combatPair");
    private CombatPair defence;
    private final boolean airPair=mode.equals("airPair");
    private AirPair airPairScene;
    private final boolean ambushPair=mode.equals("ambushPair");
    private AmbushPair ambushScene;
    private final boolean photoPair=mode.equals("photoPair");
    private PhotoPair photoPairScene;
    private final boolean marketPair=mode.equals("marketPair");
    private MarketPair marketPairScene;
    private final boolean collapsePair=mode.equals("collapsePair") || mode.equals("collapseVeto");
    private SealPair collapsePairScene;
    private final boolean duelPair=mode.equals("duelPair") || mode.equals("duelSwap");
    private DuelPair duel;
    private final boolean nightRun=duelPair || collapsePair || marketPair || photoPair || airPair || ambushPair || combatRun || radioRun || deliveryRun || mode.equals("nightPair") || mode.equals("nightReturn");
    private NightPair night;
    private final boolean frontier=mode.equals("frontierPair");
    private MinecraftServer server;
    private ServerLevel w;
    ServerPlayer owner, guest;
    int phase, delay, ticks;
    boolean done, pause;
    private Panel old;
    private IItemHandler pipe;
    private long energy;

    public Scenario(IEventBus bus) {
        if (nightRun || soloMode(mode) || Set.of("coinPair","coinReturn","raidTools","probePair","physicalPair","sealPair", "frontierPair", "powerPair", "pair", "design", "restart", "before", "after", "create").contains(mode)) {
            NeoForge.EVENT_BUS.addListener(this::tick);
            NeoForge.EVENT_BUS.addListener(this::pause);
        }
    }
    private void pause(ShelterEvents.Session e) { if (pause && e.server == server) e.setCanceled(true); }
    static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }
    static void pass(String what) { System.out.println("FROSTBASES OK " + what); }
    void next(int wait) { phase++; delay = wait; System.out.println("FROSTBASES STEP " + phase); }
    void finish() {
        done = true;
        System.out.println("FROSTBASES PASS " + mode);
    }

    public static void snapshot(String phase) {
        if (actorFile == null) return;
        try {
            Path dst = snapshotRoot.resolve("images").resolve(phase);
            Files.createDirectories(dst.resolve("data"));
            Files.createDirectories(dst.resolve("playerdata"));
            Files.copy(snapshotRoot.resolve("data/frostbases.nbt"), dst.resolve("data/frostbases.nbt"));
            Files.copy(actorFile, dst.resolve("playerdata").resolve(actorFile.getFileName()));
        } catch (Exception e) { throw new IllegalStateException(e); }
    }
    private CompoundTag ledger() throws Exception {
        return NbtIo.readCompressed(snapshotRoot.resolve("data/frostbases.nbt"), NbtAccounter.unlimitedHeap());
    }
    private CompoundTag vault() throws Exception {
        var list=ledger().getList("bases", Tag.TAG_COMPOUND);
        if(list.size()==1)return list.getCompound(0).getCompound("vault");
        for(int i=0;i<list.size();i++)if(list.getCompound(i).getLong("origin")==CORE.asLong())
            return list.getCompound(i).getCompound("vault");
        throw new AssertionError("Owner's vault missing");
    }
    int countInVault() throws Exception {
        int total = 0;
        for (Tag t : vault().getList("slots", Tag.TAG_COMPOUND)) {
            var item = ItemStack.parseOptional(w.registryAccess(), (CompoundTag)t);
            if (item.is(Items.DIAMOND)) total += item.getCount();
        }
        return total;
    }
    private PowerTrial trial;
    static volatile boolean soloDone;
    static volatile boolean takePhoto;
    static boolean soloMode(String mode) {
        return Set.of("solo", "soloReturn", "showroom").contains(mode) || PowerTrial.mode(mode);
    }
    private void solo(ServerTickEvent.Post event) throws Exception {
        if (server == null) {
            server = event.getServer();
            snapshotRoot = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            check(!server.isDedicatedServer() && !server.isPublished() &&
                    snapshotRoot.equals(Path.of("saves/SoloQA").toAbsolutePath().normalize()) &&
                    Files.isRegularFile(Path.of("ALLOW-FROSTBASES-QA")) &&
                    Files.isRegularFile(snapshotRoot.resolve("DISPOSABLE-COPY")) &&
                    Boolean.getBoolean("frostbases.clientCheck"), "only a marked, private quick-play copy");
            w = server.overworld();
        }
        check(++ticks < (mode.equals("workloadSoak") ? 14000 : mode.equals("tour") ? 4400 : (mode.equals("visit") || mode.equals("flow13")) ? 3400 : PowerTrial.mode(mode) ? 2500 : 1200) && !server.isPublished(), "private lab timeout");
        var players = server.getPlayerList().getPlayers();
        if (players.isEmpty()) return;
        check(players.size()==1 && server.isSingleplayerOwner(players.getFirst().getGameProfile()), "local host only");
        owner = players.getFirst();
        if (owner.tickCount < 60) return;
        if (PowerTrial.mode(mode)) {
            if (trial == null) trial = new PowerTrial(mode, owner, snapshotRoot, flag -> pause = flag);
            if (!trial.tick()) return;
            pass("power workshop " + mode);
        } else if (mode.equals("showroom")) {
            if (phase == 0) {
                check(owner.isCreative(), "creative start");
                for (int slot=0; slot<6; slot++) {
                    String item = (slot%2==0 ? "core_" : "vault_") + SERIES[slot/2];
                    check(ItemStack.isSameItemSameComponents(owner.getInventory().getItem(slot),recipe(item)),
                        "missing kit " + item);
                }
                takePhoto = true;
                phase++;
                return;
            }
            if (takePhoto) return;
            // The workshop is built around this synthetic spawn only in the disposable world.
            var center = owner.blockPosition().south(10);
            for (int dx : new int[]{7, 0, -7}) {
                var core = center.east(dx+1);
                var safe = core.west(2);
                position(owner,core); use(owner,core.above()); click(owner,"Закрепить");
                position(owner,safe); use(owner,safe.west().above()); click(owner,"Закрепить");
                owner.closeContainer();
                check(RaidPolicy.permits(owner, safe.west(), WITHDRAW), "showroom registration");
                check(owner.gameMode.destroyBlock(safe.west().above()), "creative safe");
                position(owner,core);
                check(owner.gameMode.destroyBlock(core.above()), "creative core");
            }
            for (var face : Direction.Plane.HORIZONTAL) {
                var pad = center.relative(face, 3);
                owner.teleportTo(w,pad.getX()+.5,pad.getY(),pad.getZ()+.5,face.getOpposite().toYRot(),22);
                place(owner,center,"vault_phineas");
                var far = center.relative(face.getCounterClockWise()).above();
                check(w.getBlockState(center).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING) == face
                    && !w.isEmptyBlock(far), "oriented footprint " + face);
                check(owner.gameMode.destroyBlock(far) && w.isEmptyBlock(center) && w.isEmptyBlock(far),
                    "remove from far corner " + face);
            }
            pass("creative hotbar, three working showroom pairs, four orientations and clean teardown");
        } else if (mode.equals("solo")) {
            CompoundTag data = ledger();
            var list = data.getList("bases", Tag.TAG_COMPOUND);
            check(list.size()==1 && !list.getCompound(0).contains("vault") &&
                list.getCompound(0).getUUID("owner").equals(owner.getUUID()), "legacy single core lab only");
            var oldCore = BlockPos.of(list.getCompound(0).getLong("origin"));
            w.getChunkAt(oldCore);
            owner.setGameMode(GameType.CREATIVE);
            owner.getInventory().clearContent();
            position(owner,oldCore);
            check(owner.gameMode.destroyBlock(oldCore) && w.isEmptyBlock(oldCore) &&
                !RaidPolicy.held(w, oldCore), "owner can remove legacy disabled core");
            var core = oldCore.east(6).south(3);
            var safe = core.east(3);
            for (var cell : List.of(core, safe, safe.west())) {
                w.setBlockAndUpdate(cell.below(), Blocks.STONE_BRICKS.defaultBlockState());
                check(w.isEmptyBlock(cell) && w.isEmptyBlock(cell.above()), "empty pad on the copy");
            }
            position(owner, core); place(owner,core,"core_despicable");
            use(owner,core); click(owner,"Закрепить");
            position(owner,safe); place(owner,safe,"vault_phineas");
            use(owner,safe); click(owner,"Закрепить"); owner.closeContainer();
            hand(owner,new ItemStack(Items.DIAMOND,23)); use(owner,safe);
            long started = System.nanoTime();
            click(owner,"Вложить");
            var m=panel(owner);
            check(m.clickMenuButton(owner,m.code(0,true)) && diamonds(owner)==1 && countInVault()==22, "solo deposit");
            System.out.println("FROSTBASES two local transfers ms=" + ((System.nanoTime()-started)/1000000));
            owner.closeContainer();
            position(owner,core);
            check(owner.gameMode.destroyBlock(core.above()) && !RaidPolicy.held(w,core) &&
                RaidPolicy.held(w,safe) && countInVault()==22, "sealed after creative dismantling");
            pass("legacy damaged core, mixed series, sealed inventory and host receipt");
        } else {
            var safe=BlockPos.of(vault().getLong("pos"));
            w.getChunkAt(safe);
            position(owner,safe);
            check(diamonds(owner)==1 && countInVault()==22 && RaidPolicy.permits(owner,safe,WITHDRAW) &&
                !RaidPolicy.permits(owner,safe,DEPOSIT), "detached recovery after integrated restart");
            use(owner,safe); click(owner,0);
            check(diamonds(owner)==23 && !RaidPolicy.held(w,safe) && !RaidPolicy.held(w,safe.west().above()) &&
                ledger().getList("bases", Tag.TAG_COMPOUND).isEmpty(), "no loss, duplication or stale claim");
            pass("23 = 1 + 22 after integrated restart, last withdrawal clears lock");
        }
        server.saveEverything(true,true,true);
        finish();
        soloDone = true;
    }
    private void tick(ServerTickEvent.Post event) {
        if (done) return;
        try {
            if (soloMode(mode)) { solo(event); return; }
            if (server == null) {
                server = event.getServer();
                snapshotRoot = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
                check(server.isDedicatedServer() && "127.0.0.1".equals(server.getLocalIp())
                    && "ShelterQA".equals(snapshotRoot.getFileName().toString()) && Files.exists(Path.of("ALLOW-FROSTBASES-QA")),
                    "Only an explicitly marked local lab may run this test");
                w = server.overworld();
                w.getGameRules().getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false, server);
                if (mode.equals("before") || mode.equals("after")) { recover(); return; }
                if (mode.equals("create")) { create(); return; }
            }
            check(++ticks < (nightRun?6900:frontier?5700:3600), "timeout at phase " + phase);
            if (delay-- > 0) return;
            if (phase == 0) {
                owner = server.getPlayerList().getPlayerByName("LuckyLocal1");
                guest = server.getPlayerList().getPlayerByName("LuckyLocal3");
                if (owner == null || guest == null) return;
                check(server.getPlayerList().getPlayers().size() == 2, "only QA players");
                w.getChunkAt(CORE);
                if (mode.equals("coinPair") || mode.equals("raidTools") || mode.equals("probePair") || mode.equals("physicalPair") || mode.equals("sealPair") || collapsePair || marketPair || photoPair || airPair || ambushPair || combatRun || radioRun || deliveryRun || mode.equals("nightPair") || frontier || mode.equals("powerPair") || mode.equals("pair") || mode.equals("design")) {
                    check(!Files.exists(snapshotRoot.resolve("data/frostbases.nbt")), "fresh world required");
                    for (var p : BlockPos.betweenClosed(CORE.offset(-10,-1,-10), CORE.offset(12,-1,frontier?27:12)))
                        w.setBlockAndUpdate(p, Blocks.STONE_BRICKS.defaultBlockState());
                    owner.getInventory().clearContent(); guest.getInventory().clearContent();
                    if (mode.equals("design")) stage();
                }
                position(owner, CORE);
                position(guest, SAFE);
                next(115); return;
            }
            if(duelPair){
                if(duel==null)duel=new DuelPair(this,w,mode.equals("duelSwap"));
                duel.step();
            }else if(collapsePair){
                if(collapsePairScene==null)collapsePairScene=new SealPair(this,w);
                collapsePairScene.step();
            }else if(marketPair){
                if(marketPairScene==null)marketPairScene=new MarketPair(this,w);
                marketPairScene.step();
            }else if(photoPair){
                if(photoPairScene==null)photoPairScene=new PhotoPair(this,w);
                photoPairScene.step();
            }else if(ambushPair){
                if(ambushScene==null)ambushScene=new AmbushPair(this,w);
                ambushScene.step();
            }else if(airPair){
                if(airPairScene==null)airPairScene=new AirPair(this,w);
                airPairScene.step();
            }else if(combatRun){
                if(defence==null)defence=new CombatPair(this,w);
                defence.step();
            }else if(radioRun){
                if(fieldRadio==null)fieldRadio=new RadioPair(this,w);
                fieldRadio.step();
            }else if(deliveryRun){
                if(cargo==null)cargo=new CargoTrip(this,w);
                cargo.step();
            } else if(nightRun){
                if(night==null)night=new NightPair(this,w);
                if(mode.equals("nightReturn"))night.afterRestart();
                else night.step();
            }
            else if (mode.equals("coinPair") || mode.equals("coinReturn")) VaultCoins.step(this,CORE,SAFE,mode.equals("coinReturn"));
            else if (mode.equals("raidTools")) raidTools();
            else if (mode.equals("probePair")) probePair();
            else if (mode.equals("physicalPair")) physicalPair();
            else if (mode.equals("sealPair")) {
                int wait=SealQa.step(w,owner,guest,CORE.east(60),phase-1);
                if(wait<0)finish();else next(wait);
            }
            else if (mode.equals("design")) design();
            else if (frontier || mode.equals("powerPair")) powerPair();
            else if (mode.equals("restart")) restart();
            else pair();
        } catch (Throwable e) {
            done = true;
            System.out.println("FROSTBASES FAIL " + mode + " phase=" + phase);
            e.printStackTrace();
            if (soloMode(mode)) soloDone = true;
        }
    }
    private ItemStack resonator;
    private static final BlockPos LINER=CORE.west(5).south(4);
    private void cableCover(BlockPos at,ItemStack material){
        position(owner,at);place(owner,at,"cable_standard");
        if(material.isEmpty())return;
        hand(owner,Part.SPANNER.stack());owner.getInventory().setItem(14,material.copyWithCount(1));
        use(owner,at);
        check(owner.containerMenu instanceof frostbases.FittingMenu m&&
            m.clickMenuButton(owner,frostbases.FittingMenu.INSERT+14),"mount real liner "+material);
        check(owner.getInventory().getItem(14).isEmpty(),"paid liner");
        owner.closeContainer();
    }
    private void raidTools() throws Exception {
        var pickup=SAFE.east();
        switch(phase){
            case 1->{
                place(owner,CORE,"core_standard");use(owner,CORE);next(1);
            }
            case 2->{
                if(!RaidPolicy.permits(owner,CORE,READ_CONTROLLER))return;
                position(owner,SAFE);place(owner,SAFE,"vault_phineas");use(owner,SAFE);click(owner,"Закрепить");owner.closeContainer();
                hand(owner,new ItemStack(Items.DIAMOND,11));use(owner,SAFE);click(owner,"Вложить");owner.closeContainer();
                position(owner,pickup);place(owner,pickup,"geophone_standard");
                var f=Part.PACK.stack();f.getCapability(Capabilities.EnergyStorage.ITEM).receiveEnergy(72000,false);
                hand(owner,f);use(owner,pickup);
                check(owner.containerMenu instanceof frostbases.FittingMenu m&&
                    m.clickMenuButton(owner,frostbases.FittingMenu.INSERT+owner.getInventory().selected),"portable geophone");
                owner.closeContainer();
                cableCover(LINER,ItemStack.EMPTY);
                cableCover(LINER.east(2),new ItemStack(Items.SPRUCE_PLANKS));
                cableCover(LINER.east(4),new ItemStack(Items.STONE));
                cableCover(LINER.east(6), recipe("steel"));
                next(40);
            }
            case 3->{
                hand(guest,new ItemStack(Items.IRON_PICKAXE));position(guest,LINER);
                float naked=w.getBlockState(LINER).getDestroyProgress(guest,w,LINER);
                check(naked>0,"normal cable mine progress");
                for(int i=1;i<=3;i++){
                    var at=LINER.east(2*i);float progress=w.getBlockState(at).getDestroyProgress(guest,w,at);
                    double expected=new double[]{0,6,9,30}[i];
                    check(Math.abs(naked/progress-expected/2.5)<.01,"material-specific progress "+i+" ratio="+naked/progress);
                    float blast=w.getBlockState(at).getExplosionResistance(w,at,null);
                    check(blast==new float[]{0,6,8,25}[i],"shell blast resistance "+blast);
                    System.out.println("FROSTBASES ARMOR "+i+" progress ratio="+naked/progress+" blast="+blast);
                }
                // Owner's fitting UI shows the real material; guest cannot open it.
                var armoured=LINER.east(6);
                position(guest,armoured);hand(guest,Part.SPANNER.stack());use(guest,armoured);
                check(guest.containerMenu==guest.inventoryMenu,"guest cannot remove casing");
                position(owner,armoured);hand(owner,Part.SPANNER.stack());use(owner,armoured);
                check(owner.containerMenu instanceof frostbases.FittingMenu m&&m.cableProtection().equals("Стойкость 30"),"visible steel grade");
                position(guest,SAFE);hand(guest,new ItemStack(Items.IRON_PICKAXE));use(guest,SAFE);
                var m=panel(guest);check(!m.view().lines().get(2).enabled()&&!m.clickMenuButton(guest,m.code(2)),"vanilla pick cannot breach");
                pass("armor grades and guest denial; vanilla pick refused");
                next(35);
            }
            case 4->{
                var at=LINER.east(6);var material=recipe("steel").getItem();
                int before=owner.getInventory().countItem(material);
                check(owner.containerMenu instanceof frostbases.FittingMenu m&&m.clickMenuButton(owner,frostbases.FittingMenu.REMOVE_WALL),"remove armor in fitting menu");
                check(!((frostbases.PowerNode)w.getBlockEntity(at)).lined()&&owner.getInventory().countItem(material)==before+1,
                    "one paid liner recovered, live wire remains");
                int slot=-1;for(int i=0;i<36;i++)if(owner.getInventory().getItem(i).is(material)){slot=i;break;}
                check(slot>=0&&owner.containerMenu instanceof frostbases.FittingMenu m&&
                    m.clickMenuButton(owner,frostbases.FittingMenu.INSERT+slot)&&owner.getInventory().countItem(material)==before,"refit same liner once");
                owner.closeContainer();guest.closeContainer();
                resonator=recipe("lock_probe");hand(guest,resonator);use(guest,SAFE);
                check(panel(guest).view().lines().get(2).enabled(),"manual tool enabled");next(35);
            }
            case 5->{
                click(guest,"Начать");
                check(guest.getMainHandItem().getDamageValue()==12,"manual tool spent durability");
                next(50);
            }
            case 6->{
                check(countInVault()==11 && (((frostbases.PowerNode)w.getBlockEntity(pickup)).dial()&4)==0,"manual work is quiet");
                hand(guest,ItemStack.EMPTY);next(5);
            }
            case 7->{
                hand(guest,resonator);begin();check(resonator.getDamageValue()==24,"interruption costs wear");next(510);
            }
            case 8->{
                check(panel(guest).view().style()==Panel.Style.RAID,"manual completion");
                check((((frostbases.PowerNode)w.getBlockEntity(pickup)).dial()&4)==0,"manual has no drill vibration");
                click(guest,0);check(diamonds(guest)==1&&countInVault()==10,"manual receipt");
                guest.closeContainer();hand(guest,ItemStack.EMPTY);next(5);
            }
            case 9->{
                var drill=recipe("drill");hand(guest,drill);use(guest,SAFE);
                check(!panel(guest).view().lines().get(2).enabled(),"empty drill denied");
                guest.closeContainer();drill.getCapability(Capabilities.EnergyStorage.ITEM).receiveEnergy(6000,false);
                use(guest,SAFE);next(35);
            }
            case 10->{click(guest,"Начать");next(310);}
            case 11->{
                check(panel(guest).view().style()==Panel.Style.RAID,"powered completion");
                int left=guest.getMainHandItem().getCapability(Capabilities.EnergyStorage.ITEM).getEnergyStored();
                check(left==3600,"exact drill cost "+left);
                check((((frostbases.PowerNode)w.getBlockEntity(pickup)).dial()&4)!=0,"drill heard by geophone");
                click(guest,0);
                check(diamonds(guest)==2&&countInVault()==9&&!RaidPolicy.permits(guest,SAFE,BREACH),"shared cap across methods");
                guest.closeContainer();position(guest,LINER.east(6));hand(guest,new ItemStack(Items.IRON_PICKAXE));
                check(guest.gameMode.destroyBlock(LINER.east(6))&&w.isEmptyBlock(LINER.east(6)),"online armored cable remains breakable");
                pass("manual 25s / 12 wear, drill 15s / 2400 FE, real geophone, shared receipt; liner recovered/refitted and cable breakable");
                next(60);
            }
            case 12->{
                var wall=pickup.south(4);var door=pickup.east(3).south(3);
                position(owner,wall);hand(owner,recipe("composite").copyWithCount(1));
                var foot=wall.below();
                var hit=new BlockHitResult(Vec3.atCenterOf(foot).add(0,.5,0),Direction.UP,foot,false);
                check(owner.gameMode.useItemOn(owner,w,owner.getMainHandItem(),InteractionHand.MAIN_HAND,hit).consumesAction() &&
                    w.getBlockState(wall).is(net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(ResourceLocation.parse("frostbases:composite"))),"real owner armour placement");
                position(owner,door);place(owner,door,"secret_standard");
                owner.setShiftKeyDown(true);try{use(owner,door);}finally{owner.setShiftKeyDown(false);}
                check(owner.containerMenu instanceof AccessMenu m && m.clickMenuButton(owner,AccessMenu.KNOCK),"set secret code");
                owner.closeContainer();next(40);
            }
            case 13->{
                var wall=pickup.south(4);var door=pickup.east(3).south(3);
                check((((frostbases.PowerNode)w.getBlockEntity(pickup)).dial()&4)==0,"owner building is quiet");
                position(guest,wall);hand(guest,Part.SPANNER.stack());
                guest.setShiftKeyDown(true);try{use(guest,wall);}finally{guest.setShiftKeyDown(false);}
                check(!w.isEmptyBlock(wall),"guest cannot recover owner armour");
                position(owner,wall);hand(owner,Part.SPANNER.stack());
                owner.setShiftKeyDown(true);try{use(owner,wall);}finally{owner.setShiftKeyDown(false);}
                check(w.isEmptyBlock(wall),"owner removes composite immediately");
                check(w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new AABB(wall).inflate(2)).stream()
                    .filter(e->e.getItem().is(recipe("composite").getItem())).mapToInt(e->e.getItem().getCount()).sum()==1,"one composite recovered");
                position(guest,door);hand(guest,ItemStack.EMPTY);use(guest,door);
                check(!GateBlock.open(w.getBlockState(door)),"guest has no secret access");
                position(owner,door);hand(owner,ItemStack.EMPTY);use(owner,door);
                check(GateBlock.open(w.getBlockState(door)),"owner opens secret without pattern");
                next(2);
            }
            case 14->{
                var door=pickup.east(3).south(3);
                position(owner,door);hand(owner,Part.SPANNER.stack());
                owner.setShiftKeyDown(true);try{use(owner,door.above());}finally{owner.setShiftKeyDown(false);}
                check(w.isEmptyBlock(door)&&w.isEmptyBlock(door.above()),"owner removes both door cells from upper leaf");
                var at=LINER.east(4);
                position(guest,at);hand(guest,Part.SPANNER.stack());
                guest.setShiftKeyDown(true);try{use(guest,at);}finally{guest.setShiftKeyDown(false);}
                check(!w.isEmptyBlock(at),"guest cannot remove armoured cable by wrench");
                position(owner,at);hand(owner,Part.SPANNER.stack());
                owner.setShiftKeyDown(true);try{use(owner,at);}finally{owner.setShiftKeyDown(false);}
                check(w.isEmptyBlock(at),"owner removes armoured cable immediately");
                position(owner,SAFE);owner.setShiftKeyDown(true);try{use(owner,SAFE);}finally{owner.setShiftKeyDown(false);}
                check(!w.isEmptyBlock(SAFE)&&countInVault()==9,"safe with contents retained");
                owner.closeContainer();next(12);
            }
            case 15->{
                check((((frostbases.PowerNode)w.getBlockEntity(pickup)).dial()&4)==0,"own maintenance does not alarm own geophone");
                var at=pickup.south(3);w.setBlockAndUpdate(at,Blocks.STONE.defaultBlockState());
                position(guest,at);hand(guest,new ItemStack(Items.IRON_PICKAXE));
                check(guest.gameMode.destroyBlock(at),"guest actual break");
                next(8);
            }
            case 16->{
                check((((frostbases.PowerNode)w.getBlockEntity(pickup)).dial()&4)!=0,"foreign mining still alarms geophone");
                pass("owner-only fast armour, upper door and cable removal, intact safe, silent owner maintenance, hostile mining alarm");finish();
            }
        }
    }

    private void ordinary(ServerPlayer p,BlockPos at,Item item){
        position(p,at);hand(p,new ItemStack(item));
        var foot=at.below();
        var hit=new BlockHitResult(Vec3.atCenterOf(foot).add(0,.5,0),Direction.UP,foot,false);
        var r=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        check(r.consumesAction() && w.getBlockState(at).is(((BlockItem)item).getBlock()),"ordinary placement "+at);
    }
    private frostbases.PowerNode power(BlockPos pos){return (frostbases.PowerNode)w.getBlockEntity(pos);}
    private void pilot(ServerPlayer p,BlockPos pos){
        position(p,pos);
        var n=power(pos);var face=n.front();
        // LENS pilot is centred at (7.04,2.19,4.76) in front-model units.
        var target=Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(face.getNormal()).scale((8-4.76)/16))
            .add(Vec3.atLowerCornerOf(face.getClockWise().getNormal()).scale((8-7.04)/16))
            .add(0,(2.19-8)/16,0);
        p.lookAt(Anchor.EYES,target);
        var hit=w.clip(new ClipContext(p.getEyePosition(),target,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        check(hit.getBlockPos().equals(pos) && frostbases.ControlFace.pick(n,p.getEyePosition(),hit)!=null,
            "actual camera pilot "+hit);
        p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
    }
    private void cutWire(ServerPlayer p,BlockPos pos){
        position(p,pos);
        var hit=new BlockHitResult(Vec3.atCenterOf(pos).add(.39,0,-.08),Direction.NORTH,pos,false);
        p.lookAt(Anchor.EYES,hit.getLocation());
        p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
    }
    private int physicalHold;
    private void camera(BlockPos at){
        position(owner,at);place(owner,at,"lens_standard");
        check(power(at).cameraMount()==Direction.DOWN,"camera has floor mount");
        var f=Part.PACK.stack();f.getCapability(Capabilities.EnergyStorage.ITEM).receiveEnergy(72000,false);
        hand(owner,f);use(owner,at);
        check(owner.containerMenu instanceof frostbases.FittingMenu m&&
            m.clickMenuButton(owner,frostbases.FittingMenu.INSERT+owner.getInventory().selected),"portable camera");
        owner.closeContainer();
    }
    private void physicalPair(){
        var foreign=CORE.east(8);
        var cam=CORE.west(4);
        var second=cam.south(4);
        var wire=CORE.south(5);
        var covered=wire.east(5);
        var nozzle=CORE.west(7).south(7);
        var beam=nozzle.west();
        var watch=nozzle;
        var lever=nozzle.east();
        var trip=nozzle.east(3);
        var door=trip.north();
        switch(phase){
            case 1->{
                for(int i=0;i<4;i++)ordinary(guest,foreign.south(i),Items.SPRUCE_PLANKS);
                position(owner,CORE);place(owner,CORE,"core_standard");use(owner,CORE);
                var m=panel(owner);
                check(m.view().lines().stream().anyMatch(x->x.text().startsWith("Закрепить")&&!x.enabled()),
                    "foreign ordinary building prevents registration");
                pass("four observed guest planks prevent claim");owner.closeContainer();
                for(int i=0;i<4;i++){
                    position(guest,foreign.south(i));
                    check(guest.gameMode.destroyBlock(foreign.south(i)),"unregistered guest can dismantle own block");
                }
                position(owner,CORE);use(owner,CORE);
                next(24);
            }
            case 2->{
                check(RaidPolicy.permits(owner,CORE,READ_CONTROLLER),"removed construction clears veto");
                owner.closeContainer();camera(cam);camera(second);
                cableCover(wire,ItemStack.EMPTY);cableCover(wire.east(),ItemStack.EMPTY);
                cableCover(covered,recipe("steel"));cableCover(covered.east(),ItemStack.EMPTY);
                next(40);
            }
            case 3->{
                check((power(cam).dial()&2)!=0,"camera ready before raid");
                hand(guest,ItemStack.EMPTY);pilot(guest,cam);
                check(guest.containerMenu==guest.inventoryMenu,"unprepared guest cannot open bypass");
                next(20);
            }
            case 4->{
                check((power(cam).dial()&2)!=0,"one click has no effect");
                hand(guest,recipe("tuner"));pilot(guest,cam);
                check(guest.containerMenu instanceof frostbases.SabotageMenu && guest.getMainHandItem().isEmpty(),
                    "one tuner consumed, opens standalone bypass");
                next(32);
            }
            case 5->{
                check(guest.containerMenu instanceof frostbases.SabotageMenu,"bypass still available");
                var game=(frostbases.SabotageMenu)guest.containerMenu;
                if(game.waitTicks()>0 || Math.abs(game.cursor()-game.target())>game.width())return;
                check(!game.clickMenuButton(guest,999),"invalid stage rejected");
                int key=game.key();
                check(game.clickMenuButton(guest,key),"valid timing contact");
                if(guest.containerMenu instanceof frostbases.SabotageMenu)return;
                next(5);
            }
            case 6->{
                check((power(cam).dial()&2)==0,"three synchronized contacts stop camera");
                hand(guest,Part.CUTTERS.stack());cutWire(guest,wire);
                check(guest.getMainHandItem().getDamageValue()==0,"single cutter click has no effect");
                physicalHold=0;next(0);
            }
            case 7->{
                cutWire(guest,wire);
                if(++physicalHold<16){delay=3;return;}
                next(5);
            }
            case 8->{
                check(guest.getMainHandItem().getDamageValue()==4,"guest cut consumes four wear");
                check(power(wire).saveWithoutMetadata(w.registryAccess()).getInt("sleeves")!=0,"actual junction severed");
                cutWire(guest,wire);
                check(guest.getMainHandItem().getDamageValue()==4,"guest cannot restore cut or spend twice");
                cutWire(guest,covered);
                check(guest.getMainHandItem().getDamageValue()==4,"covered cable denies guest cutter");
                next(350);
            }
            case 9->{
                check((power(cam).dial()&2)!=0,"camera returns automatically");
                hand(guest,recipe("tuner"));pilot(guest,cam);
                check(guest.containerMenu==guest.inventoryMenu && guest.getMainHandItem().is(recipe("tuner").getItem()),
                    "retry cooldown rejects and does not spend another tuner");
                pilot(guest,second);
                check(guest.containerMenu instanceof frostbases.SabotageMenu,"second independent camera bypass");
                next(20);
            }
            case 10->{
                check(guest.containerMenu instanceof frostbases.SabotageMenu,"failure exercise available");
                var game=(frostbases.SabotageMenu)guest.containerMenu;
                if(game.waitTicks()>0 || Math.abs(game.cursor()-game.target())<=game.width()+10)return;
                check(game.clickMenuButton(guest,game.key()),"bad timing accepted as a mistake");
                if(guest.containerMenu instanceof frostbases.SabotageMenu)return;
                next(5);
            }
            case 11->{
                check((power(second).dial()&2)!=0,"two misses leave camera working");
                position(guest,cam.below());
                check(guest.gameMode.destroyBlock(cam.below()),"physical camera support removed");
                next(10);
            }
            case 12->{
                check(w.isEmptyBlock(cam),"unsupported camera falls");
                // Foreign fixture in the expansion annulus, not the existing base.
                var outer=CORE.east(20);
                for(var foot:BlockPos.betweenClosed(outer.offset(-2,-1,-4),outer.offset(2,-1,2)))w.setBlockAndUpdate(foot,Blocks.STONE_BRICKS.defaultBlockState());
                ordinary(guest,outer,Items.CHEST);
                position(owner,CORE);hand(owner,ItemStack.EMPTY);use(owner,CORE);
                click(owner,"Управление");click(owner,"Изменить границы");
                check(panel(owner).view().lines().stream().noneMatch(x->x.text().startsWith("Применить")),
                    "foreign fixture blocks expansion");
                owner.closeContainer();
                position(guest,outer);check(guest.gameMode.destroyBlock(outer),"remove guest fixture");
                position(owner,CORE);use(owner,CORE);click(owner,"Управление");click(owner,"Изменить границы");
                click(owner,"Применить");owner.closeContainer();
                pass("timed bypass success/failure, one tuner, cooldown, three-second cutter, mount, registration and expansion");
                var cell=nozzle.south().east();
                position(owner,cell);var charged=recipe("cell_standard");
                net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,charged,t->t.putInt("remaining_fe",60000));
                hand(owner,charged);var foot=cell.below();
                owner.gameMode.useItemOn(owner,w,charged,InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(foot).add(0,.5,0),Direction.UP,foot,false));
                check(power(cell)!=null && charged.isEmpty(),"charged source");
                position(owner,nozzle.south());place(owner,nozzle.south(),"cable_standard");
                position(owner,nozzle);place(owner,nozzle,"diffuser_standard");
                hand(owner,recipe("resin_dose").copyWithCount(1));use(owner,nozzle);
                check(owner.getMainHandItem().isEmpty(),"loaded amber dose");
                position(owner,beam.south());place(owner,beam.south(),"cable_standard");
                position(owner,beam);place(owner,beam,"beam_standard");
                w.setBlockAndUpdate(beam.north(6),Blocks.AMETHYST_BLOCK.defaultBlockState());
                next(20);
            }
            case 13->{
                position(owner,beam);hand(owner,ItemStack.EMPTY);
                owner.setShiftKeyDown(true);try{use(owner,beam);}finally{owner.setShiftKeyDown(false);}
                check(owner.containerMenu instanceof frostbases.StationMenu m &&
                    m.clickMenuButton(owner,frostbases.SettingDial.FUNCTION),"broad beam mode excludes its owner");
                owner.closeContainer();
                position(owner,nozzle);hand(owner,ItemStack.EMPTY);
                owner.setShiftKeyDown(true);try{use(owner,nozzle);}finally{owner.setShiftKeyDown(false);}
                check(owner.containerMenu instanceof frostbases.StationMenu m &&
                    m.clickMenuButton(owner,frostbases.SettingDial.FUNCTION+2),"actual automatic alarm mode");
                owner.closeContainer();next(10);
            }
            case 14->{
                position(owner,nozzle);hand(owner,ItemStack.EMPTY);
                owner.setShiftKeyDown(true);try{use(owner,nozzle);}finally{owner.setShiftKeyDown(false);}
                check(owner.containerMenu instanceof frostbases.StationMenu m &&
                    m.clickMenuButton(owner,frostbases.StationMenu.SWITCH),"arm actual diffuser");
                owner.closeContainer();
                guest.teleportTo(w,CORE.getX()+8.5,CORE.getY(),CORE.getZ()+6.5,0,0);
                owner.teleportTo(w,beam.getX()+.5,beam.getY(),beam.getZ()-4.4,0,0);
                owner.setDeltaMovement(Vec3.ZERO);guest.setDeltaMovement(Vec3.ZERO);
                next(55);
            }
            case 15->{
                check((power(nozzle).dial()&2)!=0&&(power(beam).dial()&2)!=0,"armed powered line");
                check((power(beam).dial()&4)==0 && (power(nozzle).dial()&4)==0 && power(nozzle).dial()>>23==1,
                    "owner in broad beam: no alarm, no prime and no spent dose");
                owner.teleportTo(w,nozzle.getX()+1.8,nozzle.getY(),nozzle.getZ()-4.4,0,0);
                guest.teleportTo(w,beam.getX()+.5,beam.getY(),beam.getZ()-4.4,0,0);
                owner.setDeltaMovement(Vec3.ZERO);guest.setDeltaMovement(Vec3.ZERO);owner.fallDistance=0;guest.fallDistance=0;
                next(46);
            }
            case 16->{
                check((power(beam).dial()&4)!=0,"guest raises the beam");
                check(guest.hasEffect(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN),"automatic amber reaches guest at four blocks");
                check(!owner.hasEffect(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN),"armed cloud spares owner");
                check(power(nozzle).dial()>>23==0,"exactly one dose");
                position(guest,nozzle);hand(guest,Part.SPANNER.stack());
                guest.setShiftKeyDown(true);try{use(guest,nozzle);}finally{guest.setShiftKeyDown(false);}
                check(power(nozzle)!=null,"guest wrench cannot dismantle another trap");
                position(owner,nozzle);hand(owner,Part.SPANNER.stack());
                owner.setShiftKeyDown(true);try{use(owner,nozzle);}finally{owner.setShiftKeyDown(false);}
                check(w.isEmptyBlock(nozzle),"owner wrench dismantles the active trap");
                pass("broad beam ignores owner; automatic amber hits guest at four blocks, exactly one dose");
                guest.teleportTo(w,CORE.getX()+8.5,CORE.getY(),CORE.getZ()+6.5,0,0);
                guest.setDeltaMovement(Vec3.ZERO);
                position(owner,watch);place(owner,watch,"watch_standard");
                ordinary(owner,door,Items.OAK_DOOR);
                position(owner,trip.south().west());place(owner,trip.south().west(),"cable_standard");
                position(owner,trip.south());place(owner,trip.south(),"cable_standard");
                position(owner,trip);place(owner,trip,"trip_standard");
                next(20);
            }
            case 17->{
                position(owner,watch);hand(owner,ItemStack.EMPTY);
                owner.setShiftKeyDown(true);try{use(owner,watch);}finally{owner.setShiftKeyDown(false);}
                check(owner.containerMenu instanceof frostbases.StationMenu m &&
                    m.clickMenuButton(owner,frostbases.SettingDial.FUNCTION+1),"broad living watch mode");
                owner.closeContainer();next(55);
            }
            case 18->{
                check((power(watch).dial()&4)==0 && (power(trip).dial()&4)==0,
                    "both idle before contact: "+power(watch).dial()+"/"+power(trip).dial());
                position(guest,CORE.east(8));position(owner,door);hand(owner,ItemStack.EMPTY);use(owner,door);
                check(w.getBlockState(door).getValue(net.minecraft.world.level.block.DoorBlock.OPEN),"owner opens vanilla door");
                owner.teleportTo(w,watch.getX()+.5,watch.getY(),watch.getZ()-3.4,0,0);owner.setDeltaMovement(Vec3.ZERO);
                next(14);
            }
            case 19->{
                check((power(watch).dial()&2)!=0&&(power(trip).dial()&2)!=0,"watch and contact active: "+power(watch).dial()+"/"+power(trip).dial());
                check((power(watch).dial()&4)==0 && (power(trip).dial()&4)==0,"owner neither visible as intrusion nor triggers contact: "+power(watch).dial()+"/"+power(trip).dial());
                position(owner,door);use(owner,door);
                check(!w.getBlockState(door).getValue(net.minecraft.world.level.block.DoorBlock.OPEN),"owner closes vanilla door");
                next(10);
            }
            case 20->{
                position(guest,door);hand(guest,ItemStack.EMPTY);use(guest,door);
                check(w.getBlockState(door).getValue(net.minecraft.world.level.block.DoorBlock.OPEN),"guest opens vanilla door");
                guest.teleportTo(w,watch.getX()+.5,watch.getY(),watch.getZ()-3.4,0,0);guest.setDeltaMovement(Vec3.ZERO);
                next(15);
            }
            case 21->{
                check((power(watch).dial()&4)!=0 && (power(trip).dial()&4)!=0,"foreign player triggers both watch and door contact");
                pass("broad living watch and vanilla door contact exclude owner but detect guest");
                position(owner,watch);hand(owner,Part.SPANNER.stack());owner.setShiftKeyDown(true);
                try{use(owner,watch);}finally{owner.setShiftKeyDown(false);}
                check(w.isEmptyBlock(watch),"remove watch for anonymous redstone fixture");
                position(owner,beam);hand(owner,Part.SPANNER.stack());owner.setShiftKeyDown(true);
                try{use(owner,beam);}finally{owner.setShiftKeyDown(false);}
                check(w.isEmptyBlock(beam),"isolate lever from beam's real redstone output");
                position(owner,nozzle);place(owner,nozzle,"diffuser_standard");
                hand(owner,recipe("resin_dose").copyWithCount(1));use(owner,nozzle);
                ordinary(owner,lever,Items.LEVER);
                next(20);
            }
            case 22->{
                position(owner,nozzle);hand(owner,ItemStack.EMPTY);owner.setShiftKeyDown(true);
                try{use(owner,nozzle);}finally{owner.setShiftKeyDown(false);}
                check(owner.containerMenu instanceof frostbases.StationMenu m &&
                    m.clickMenuButton(owner,frostbases.SettingDial.FUNCTION+1),"redstone gas mode");
                owner.closeContainer();next(10);
            }
            case 23->{
                position(owner,nozzle);hand(owner,ItemStack.EMPTY);owner.setShiftKeyDown(true);
                try{use(owner,nozzle);}finally{owner.setShiftKeyDown(false);}
                check(owner.containerMenu instanceof frostbases.StationMenu m &&
                    m.clickMenuButton(owner,frostbases.StationMenu.SWITCH),"arm anonymous signal gas");
                owner.closeContainer();position(guest,CORE.east(8));next(12);
            }
            case 24->{
                position(owner,lever);hand(owner,ItemStack.EMPTY);use(owner,lever);
                check(w.getBlockState(lever).getValue(net.minecraft.world.level.block.LeverBlock.POWERED),"owner redstone signal");
                next(45);
            }
            case 25->{
                check(power(nozzle).dial()>>23==1 && (power(nozzle).dial()&4)==0,"anonymous redstone without target does not spend charge");
                position(owner,lever);use(owner,lever);
                guest.teleportTo(w,beam.getX()+.5,beam.getY(),beam.getZ()-4.4,0,0);guest.setDeltaMovement(Vec3.ZERO);
                next(5);
            }
            case 26->{
                check((power(nozzle).dial()&4)==0 && power(nozzle).dial()>>23==1,"target arrival is not an input edge");
                position(owner,lever);use(owner,lever);next(46);
            }
            case 27->{
                check(power(nozzle).dial()>>23==0 && guest.hasEffect(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN)
                    && !owner.hasEffect(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN),"redstone with a new edge and genuine foreign target releases one dose: dial="+power(nozzle).dial()+" effects="+guest.getActiveEffects());
                pass("anonymous owner redstone cannot trigger gas; new edge with intruder works");finish();
            }
        }
    }

    // Two-client privacy acceptance, independent of the full night raid.
    private void probePair() {
        var root=CORE.east(3);
        var cell=root.west();
        var foreign=root.east(2);
        switch(phase){
            case 1->{
                position(owner,cell);place(owner,cell,"cell_standard");
                position(owner,root);place(owner,root,"cable_standard");
                position(owner,root.east());place(owner,root.east(),"cable_standard");
                position(owner,root);position(guest,root.east());
                hand(owner,Part.TESTER.stack());hand(guest,Part.TESTER.stack());next(35);
            }
            case 2->{
                use(guest,root);use(owner,root);next(135);
            }
            case 3->{
                position(guest,foreign);place(guest,foreign,"cable_standard");
                position(guest,root.east());position(owner,root);
                hand(owner,Part.TESTER.stack());hand(guest,Part.TESTER.stack());next(45);
            }
            case 4->{
                use(guest,root);use(owner,root);next(125);
            }
            case 5->{
                pass("owner scan; guest attempts; then connected foreign cable");
                finish();
            }
        }
    }

    void position(ServerPlayer p, BlockPos at) {
        p.teleportTo(w, at.getX() + 0.5, at.getY(), at.getZ() - 2.4, 0, 23);
        p.lookAt(Anchor.EYES, Vec3.atCenterOf(at));
    }
    ItemStack recipe(String path) {
        return w.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("frostbases", path)).orElseThrow()
            .value().getResultItem(w.registryAccess()).copy();
    }
    void hand(ServerPlayer p, ItemStack stack) {
        p.getInventory().setItem(p.getInventory().selected, stack);
        p.inventoryMenu.broadcastChanges();
    }
    void place(ServerPlayer actor, BlockPos pos, String path) {
        hand(actor, recipe(path).copyWithCount(1));
        BlockPos foot = pos.below();
        var hit = new BlockHitResult(Vec3.atCenterOf(foot).add(0, .5, 0), Direction.UP, foot, false);
        var r = actor.gameMode.useItemOn(actor, w, actor.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
        check(r.consumesAction() && w.getBlockEntity(pos) != null && (actor.isCreative() || actor.getMainHandItem().isEmpty()), "placement " + path+" result="+r+" "+pos+" "+w.getBlockState(pos));
    }
    void use(ServerPlayer p, BlockPos pos) {
        p.lookAt(Anchor.EYES, Vec3.atCenterOf(pos));
        var hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0, -.5), Direction.NORTH, pos, false);
        p.gameMode.useItemOn(p, w, p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }
    static Panel panel(ServerPlayer p) {
        if (!(p.containerMenu instanceof Panel m)) throw new AssertionError("Expected panel, got " + p.containerMenu);
        return m;
    }
    static void click(ServerPlayer p, int i) {
        Panel m = panel(p);
        check(m.clickMenuButton(p, m.code(i)), "button " + i + " on " + m.view().title() + " / " + m.view().lines());
    }
    static void click(ServerPlayer p, String prefix) {
        var m = panel(p);
        for (int i = 0; i < m.view().lines().size(); i++)
            if (m.view().lines().get(i).text().startsWith(prefix)) { click(p, i); return; }
        throw new AssertionError("Missing button " + prefix + " / " + m.view().title());
    }
    private void grant(int right) {
        owner.closeContainer();
        use(owner, CORE);
        click(owner, "Выдать"); click(owner, "LuckyLocal3"); click(owner, right); click(owner, 0);
        click(owner, "Выдать");
    }
    private void revoke() {
        owner.closeContainer(); use(owner, CORE);
        click(owner, "Пропуска"); click(owner, "LuckyLocal3"); owner.closeContainer();
    }
    int diamonds(ServerPlayer player) { return player.getInventory().countItem(Items.DIAMOND); }
    void begin() {
        use(guest, SAFE); click(guest, "Начать");
    }
    private net.neoforged.neoforge.energy.IEnergyStorage energyPort;
    private int fuelAtLogout, reserveAtLogout;
    private static final BlockPos FIRST=CORE.east(6).south(4), SECOND=FIRST.east(2), PLATE=SECOND.east(2);
    private int raidStage;
    private AccessMenu staleRelay;
    private void access(ServerPlayer p,int id) {
        check(p.containerMenu instanceof AccessMenu m && m.clickMenuButton(p,id),"access control "+id+" menu "+p.containerMenu);
    }
    private void latch(ServerPlayer p,BlockPos at,ItemStack held) {
        p.closeContainer(); position(p,at); hand(p,held); use(p,at);
    }
    private static final BlockPos ARCHIVE=CORE.east(3).south(8);
    private net.minecraft.world.entity.decoration.ItemFrame sword;
    private void hangSwitch() {
        position(owner,ARCHIVE);
        w.setBlockAndUpdate(ARCHIVE.east(),Blocks.BOOKSHELF.defaultBlockState());
        w.setBlockAndUpdate(ARCHIVE.east().above(),Blocks.BOOKSHELF.defaultBlockState());
        place(owner,ARCHIVE,"secret_phineas");
        sword=new net.minecraft.world.entity.decoration.ItemFrame(w,ARCHIVE.east().above().north(),Direction.NORTH);
        sword.setItem(new ItemStack(Items.GOLDEN_SWORD));
        check(w.addFreshEntity(sword) && sword.survives(),"vanilla wall fixture");
    }
    private void tryFrame(ServerPlayer player,boolean open) {
        position(player,ARCHIVE);
        hand(player,ItemStack.EMPTY);
        sword.setRotation(0);
        player.interactOn(sword,InteractionHand.MAIN_HAND);
        check((!open || sword.getRotation()==1) && GateBlock.open(w.getBlockState(ARCHIVE))==open,
            "frame does not replace door credentials, expected "+open);
    }
    private void frameAccess() {
        latch(owner,ARCHIVE,new ItemStack(Items.FEATHER));
        owner.interactOn(sword,InteractionHand.MAIN_HAND);
        check(w.getBlockEntity(ARCHIVE).saveWithoutMetadata(w.registryAccess()).getCompound("door").hasUUID("pull"),
            "owner linked vanilla picture");
        tryFrame(guest,false);
        check(sword.getRotation()==1,"ordinary rotation allowed online without door access");
        latch(owner,ARCHIVE,recipe("pass"));
        access(owner,AccessMenu.SHORT);
        owner.closeContainer();
        tryFrame(guest,true);
        hand(owner,ItemStack.EMPTY);
        pass("same physical frame: stranger denied, short-term guest admitted, no public switch");
    }
    private void parkTest(ServerPlayer who) {
        hand(who,new ItemStack(Items.CLOCK));
        who.teleportTo(w,FIRST.getX()+1.39,FIRST.getY(),FIRST.getZ()-2.58,0,9);
    }
    private boolean localRaid() {
        delay=4;
        switch (raidStage++) {
            case 0 -> {
                owner.setGameMode(GameType.CREATIVE);
                for (var foot:List.of(FIRST,SECOND,FIRST.east(),FIRST.east().south()))
                    w.setBlockAndUpdate(foot.below(2),Blocks.STONE_BRICKS.defaultBlockState());
                for (BlockPos at : List.of(FIRST,SECOND)) {
                    position(owner,at); place(owner,at,"lock_standard");
                    w.removeBlock(at.below(),false); position(owner,at.below()); place(owner,at.below(),"cable_standard");
                }
                var battery=FIRST.east().below();
                w.removeBlock(battery,false); position(owner,battery); place(owner,battery,"cell_despicable");
                var supply=battery.south();
                w.removeBlock(supply,false); position(owner,supply); place(owner,supply,"cable_standard");
                var sun=supply.above();
                position(owner,sun); place(owner,sun,"solar_standard");
                w.setBlockAndUpdate(PLATE,((BlockItem)recipe("steel").getItem()).getBlock().defaultBlockState());
                w.setBlockAndUpdate(PLATE.above(),((BlockItem)recipe("steel").getItem()).getBlock().defaultBlockState());
                hangSwitch();
                owner.setGameMode(GameType.SURVIVAL);
                position(guest,SECOND);
                position(owner,FIRST);
                // Before granting any credentials, cover a real wall with a
                // moving leaf. Each loopback client will use the same crosshair.
                w.setBlockAndUpdate(FIRST.east().above(),Blocks.BOOKSHELF.defaultBlockState());
                raidStage=-2;
                delay=16;
            }
            case -2 -> {
                latch(owner,FIRST,ItemStack.EMPTY);
                check(GateBlock.open(w.getBlockState(FIRST)),"initial opening for guest");
                parkTest(guest);
                delay=34;
            }
            case -1 -> {
                check(GateBlock.open(w.getBlockState(FIRST)) && !((frostbases.PowerNode)w.getBlockEntity(FIRST)).closing(),"stranger cannot recall panel");
                hand(guest,ItemStack.EMPTY); position(guest,SECOND);
                parkTest(owner);
                raidStage=1;
                delay=37;
            }
            case 1 -> {
                check(!GateBlock.open(w.getBlockState(FIRST)) && w.getBlockState(FIRST.east().above()).is(Blocks.BOOKSHELF),
                    "authorized close before timeout, wall intact");
                hand(owner,ItemStack.EMPTY);
                pass("same parked panel, stranger denied and owner closed before timeout");
                frameAccess();
                latch(owner,FIRST,recipe("pass"));
                access(owner,AccessMenu.SHORT);
            }
            case 2 -> {
                access(owner,AccessMenu.ISSUE);
                ItemStack card=owner.getMainHandItem().copy();
                String ink=AccessMenu.mark(((AccessMenu)owner.containerMenu).read(AccessMenu.Dial.STAMP));
                check(ink.length()==4 && card.getHoverName().getString().contains(ink),"printed pass matches owner's panel");
                owner.closeContainer(); hand(owner,ItemStack.EMPTY);
                owner.getInventory().setItem(14,card);
                latch(guest,FIRST,ItemStack.EMPTY);
                check(GateBlock.open(w.getBlockState(FIRST)),"short permit opens first");
                latch(guest,SECOND,ItemStack.EMPTY);
                check(!GateBlock.open(w.getBlockState(SECOND)) && guest.containerMenu instanceof AccessMenu m &&
                    m.page()==AccessMenu.Page.KEYPAD,"permit does not cross to neighbor");
                guest.closeContainer(); position(guest,SAFE);
                check(!RaidPolicy.permits(guest,SAFE,WITHDRAW),"no safe rights");
                pass("temporary local grant, adjacent door held, no safe privilege");
                pause=true; delay=62;
            }
            case 3 -> {
                pause=false; delay=1160;
            }
            case 4 -> {
                latch(guest,FIRST,ItemStack.EMPTY);
                check(GateBlock.open(w.getBlockState(FIRST)),"paused ticks are not active session time");
                pass("door permit held through campaign pause and expires in active ticks only");
                delay=124;
            }
            case 5 -> {
                latch(guest,FIRST,ItemStack.EMPTY);
                check(!GateBlock.open(w.getBlockState(FIRST)) && guest.containerMenu instanceof AccessMenu,
                    "short permission expired on real game clock");
                var card=owner.getInventory().removeItemNoUpdate(14);
                latch(guest,FIRST,card);
                check(GateBlock.open(w.getBlockState(FIRST)),"physical pass transferred");
                latch(guest,SECOND,card);
                check(!GateBlock.open(w.getBlockState(SECOND)),"card is device-specific");
                guest.closeContainer(); delay=121;
            }
            case 6 -> {
                latch(owner,FIRST,recipe("pass"));
                access(owner,AccessMenu.REKEY);
                owner.closeContainer();
                position(guest,FIRST); use(guest,FIRST);
                check(!GateBlock.open(w.getBlockState(FIRST)) && guest.containerMenu instanceof AccessMenu,"revoked card");
                guest.closeContainer();
                tryFrame(guest,false);
                pass("expired permission also closes the hidden entry");
                position(guest,PLATE); hand(guest,recipe("wedge"));
                pass("real expiry, card exchange, wrong door and revocation");
            }
            case 7 -> {
                var old=w.getBlockState(PLATE);
                use(guest,PLATE);
                check(guest.getMainHandItem().isEmpty() && w.getBlockState(PLATE)!=old,"online single impact");
                latch(guest,SECOND,recipe("tuner"));
                access(guest,AccessMenu.START);
                staleRelay=(AccessMenu)guest.containerMenu;
                check(staleRelay.page()==AccessMenu.Page.RELAY,"guest active on device");
                return false;
            }
            default -> throw new AssertionError("extra raid tick");
        }
        return true;
    }

    private void powerPair() throws Exception {
        BlockPos motor = CORE.west(4), cell = CORE.west(), wire = CORE.west(2);
        int length=frontier?25:6;
        BlockPos tail = wire.south(length), light = tail.south(), inside = wire.south(2).above();
        var lit = net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;
        switch (phase) {
            case 1 -> {
                place(owner, CORE, "core_standard"); use(owner, CORE);
                check(panel(owner).view().title().equals("Новое убежище"), "registration menu");
                next(1);
            }
            case 2 -> {
                if (!RaidPolicy.permits(owner,CORE,READ_CONTROLLER)) return;
                position(owner,SAFE);
                place(owner,SAFE,"vault_despicable");
                use(owner,SAFE); click(owner,"Закрепить"); owner.closeContainer();
                hand(owner,new ItemStack(Items.DIAMOND,7)); use(owner,SAFE); click(owner,"Вложить");
                owner.closeContainer();
                check(countInVault()==7,"vault escrow");
                if (frontier) {
                    var first=ledger().getList("bases",Tag.TAG_COMPOUND).getCompound(0);
                    check(first.getInt("radius")==16 && first.getInt("height")==12,"standard 33 x 25 x 33");
                    position(owner,CORE); hand(owner,ItemStack.EMPTY); use(owner,CORE);
                    click(owner,"Управление"); click(owner,"Изменить границы"); click(owner,"Применить размер");
                    owner.closeContainer();
                    var next=ledger().getList("bases",Tag.TAG_COMPOUND).getCompound(0);
                    check(next.getInt("radius")==24 && next.getInt("height")==16 && countInVault()==7,
                        "enlarged 49 x 33 x 49 with same safe");
                    pass("standard and extended shelter volume, safe contents kept");
                }
                owner.setGameMode(GameType.CREATIVE);
                position(owner,motor); place(owner,motor,"generator_standard");
                position(owner,cell); place(owner,cell,"battery_phineas");
                for (int i=0;i<=length;i++) {
                    var point=wire.south(i);
                    position(owner,point);
                    place(owner,point,i%2==0 ? "cable_despicable":"cable_phineas");
                }
                position(owner,wire.west()); place(owner,wire.west(),"cable_standard");
                position(owner,light);
                hand(owner,recipe("lamp_standard"));
                owner.gameMode.useItemOn(owner,w,owner.getMainHandItem(),InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(tail).add(0,0,.5),Direction.SOUTH,tail,false));
                position(owner,inside);
                hand(owner,recipe("lamp_phineas"));
                owner.gameMode.useItemOn(owner,w,owner.getMainHandItem(),InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(inside.below()).add(0,.5,0),Direction.UP,inside.below(),false));
                owner.setGameMode(GameType.SURVIVAL);
                position(owner,motor); hand(owner,ItemStack.EMPTY); use(owner,motor);
                var menu=(frostbases.PowerMenu)owner.containerMenu;
                owner.getInventory().setItem(8,new ItemStack(Items.COAL,2));
                menu.clicked(36,0,ClickType.QUICK_MOVE,owner);
                check(menu.clickMenuButton(owner,0),"ignition");
                owner.closeContainer();
                next(29);
            }
            case 3 -> {
                if (frontier && localRaid()) return;
                check(!RaidPolicy.frozen(w,cell) && !RaidPolicy.held(w,wire),"no online claim");
                check(w.getBlockState(inside).getValue(lit) && ((frostbases.PowerNode)w.getBlockEntity(motor)).moving(),"indoor light and engine");
                check(w.getBlockState(light).getValue(lit),"lamp beyond the shelter wall is powered");
                var input=w.getCapability(Capabilities.EnergyStorage.BLOCK,CORE,Direction.WEST);
                check(input!=null && input.getEnergyStored()>0 && !input.canExtract(),"controller really charged by line");
                check(w.getCapability(Capabilities.EnergyStorage.BLOCK,SAFE,Direction.WEST)==null,"no vault FE endpoint");
                check(!RaidPolicy.canMove(w,cell,cell.east()) && !RaidPolicy.canMove(w,motor,motor.above()),"anchored machines");
                energyPort=w.getCapability(Capabilities.EnergyStorage.BLOCK,cell,Direction.DOWN);
                check(energyPort!=null && energyPort.getEnergyStored()>0,"cache live reserve");
                if (!frontier) {
                    position(guest,motor); hand(guest,ItemStack.EMPTY); use(guest,motor);
                    check(guest.containerMenu==guest.inventoryMenu,"another player cannot read fuel or operate switches");
                }
                pass("two clients, private panel, battery and controller charged, light beyond the footprint");
                if (frontier) {
                    latch(owner,FIRST,ItemStack.EMPTY);
                    check(GateBlock.open(w.getBlockState(FIRST)),"open door before disconnect");
                }
                position(owner,CORE);
                owner.connection.disconnect(Component.literal("End local QA session"));
                next(12);
            }
            case 4 -> {
                if (server.getPlayerList().getPlayer(owner.getUUID())!=null) return;
                if (frontier) {
                    check(RaidPolicy.frozen(w,CORE.east(24).below(16)) && !RaidPolicy.frozen(w,CORE.east(25)) &&
                          !RaidPolicy.frozen(w,CORE.below(17)), "exact 3D boundary after logout");
                    check(guest.containerMenu==guest.inventoryMenu && staleRelay!=null &&
                        !staleRelay.clickMenuButton(guest,AccessMenu.TURN), "stale relay rejected");
                    check(!GateBlock.open(w.getBlockState(FIRST)) && !GateBlock.open(w.getBlockState(FIRST.above())),
                        "logout shuts both parts of an open gate");
                    check(!GateBlock.open(w.getBlockState(SECOND)) && !w.destroyBlock(SECOND.above(),true),
                        "locked upper leaf retained");
                    position(guest,ARCHIVE);
                    hand(guest,ItemStack.EMPTY);
                    guest.interactOn(sword,InteractionHand.MAIN_HAND);
                    check(!GateBlock.open(w.getBlockState(ARCHIVE)) && RaidPolicy.frozen(w,ARCHIVE),"hidden entry frozen");
                    position(guest,PLATE); var before=w.getBlockState(PLATE);
                    hand(guest,recipe("wedge")); use(guest,PLATE);
                    check(guest.getMainHandItem().getCount()==1 && before==w.getBlockState(PLATE),"offline wedge refused");
                    var drill=recipe("drill");
                    net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                        drill,t->t.putInt("charge",6000));
                    hand(guest,drill); use(guest,PLATE);
                    check(!guest.isUsingItem() && before==w.getBlockState(PLATE) && !w.destroyBlock(PLATE,true),"offline drilling refused");
                    pass("logout closes ongoing relay, retained panel, upper leaf, offline drill, splitter and 3D edges");
                }
                check(RaidPolicy.frozen(w,motor) && RaidPolicy.frozen(w,cell) && !RaidPolicy.frozen(w,light),"frozen boundary");
                check(!w.getBlockState(light).getValue(lit),"external line loses access to protected source");
                check(!w.getBlockState(inside).getValue(lit) && !((frostbases.PowerNode)w.getBlockEntity(motor)).moving(),
                    "protected motor and lamp stop too");
                check(!w.setBlock(inside,w.getBlockState(inside).setValue(lit,true),3) && !w.destroyBlock(inside,true),
                    "no arbitrary change even to lamp state");
                pass("indoor lamp and engine dark, attempted forced relight and removal denied");
                check(!energyPort.canReceive() && !energyPort.canExtract() &&
                    energyPort.extractEnergy(100,false)==0 && energyPort.receiveEnergy(100,false)==0,"retained FE locked");
                check(!w.destroyBlock(motor,true) && !w.destroyBlock(wire,true) && !w.destroyBlock(SAFE,true),
                    "offline inventory and equipment held");
                reserveAtLogout=((frostbases.PowerNode)w.getBlockEntity(cell)).charge();
                fuelAtLogout=((frostbases.PowerNode)w.getBlockEntity(motor)).charge();
                next(15);
            }
            case 5 -> {
                check(reserveAtLogout==((frostbases.PowerNode)w.getBlockEntity(cell)).charge() &&
                    fuelAtLogout==((frostbases.PowerNode)w.getBlockEntity(motor)).charge(),"no offline FE drain");
                check(countInVault()==7 && !RaidPolicy.permits(guest,SAFE,WITHDRAW),"no vault exposure");
                pass("disconnect blocks cached FE, no offline drain or dismantling, 7 diamonds intact");
                guest.teleportTo(w,512.5,w.getMinBuildHeight()+4,512.5,0,0);
                next(80);
            }
            case 6 -> {
                if (w.hasChunkAt(CORE) || w.hasChunkAt(cell)) return;
                check(energyPort.extractEnergy(1,false)==0,"invalidated after unload");
                pass("real chunk unload, network held no chunk ticket");
                position(guest,cell);
                next(40);
            }
            case 7 -> {
                check(w.hasChunkAt(cell) && RaidPolicy.frozen(w,cell),"reloaded offline area");
                check(reserveAtLogout==((frostbases.PowerNode)w.getBlockEntity(cell)).charge() &&
                      fuelAtLogout==((frostbases.PowerNode)w.getBlockEntity(motor)).charge(),"exact charge after unload");
                System.out.println("FROSTBASES EXPECT REJOIN");
                next(20);
            }
            case 8 -> {
                owner=server.getPlayerList().getPlayerByName("LuckyLocal1");
                if (owner==null || owner.tickCount<25) return;
                check(!RaidPolicy.frozen(w,cell) && w.getBlockState(light).getValue(lit) && w.getBlockState(inside).getValue(lit) &&
                    ((frostbases.PowerNode)w.getBlockEntity(motor)).moving(),"automatic power restoration");
                check(energyPort.extractEnergy(1,false)==0 && energyPort.receiveEnergy(1,false)==0,"old unloaded capability stays invalid");
                position(owner,SAFE);
                check(countInVault()==7 && RaidPolicy.permits(owner,SAFE,WITHDRAW),"ownership preserved");
                if (frontier) {
                    var entrance=w.getBlockEntity(SECOND).saveWithoutMetadata(w.registryAccess()).getCompound("door");
                    check(entrance.getLong("relay")>ledger().getLong("clock") && countInVault()==7,"cooldown retained on reload");
                    pass("retained door retry deadline and vault cap are independent");
                }
                pass("owner rejoined, charge resumed, old handle invalid, vault ownership and contents preserved");
                finish();
            }
            default -> throw new AssertionError("unexpected step");
        }
    }

    private void pair() throws Exception {
        switch (phase) {
            case 1 -> {
                for (String skin : List.of("standard","phineas","despicable"))
                    for (String type : List.of("core","vault")) check(!recipe(type + "_" + skin).isEmpty(), "recipe");
                place(owner, CORE, "core_standard");
                use(owner, CORE);
                check(panel(owner).view().title().equals("Новое убежище"), "preview only");
                next(1);
            }
            case 2 -> {
                if (!RaidPolicy.permits(owner, CORE, READ_CONTROLLER)) return; // actual remote client pressed confirm
                check(!RaidPolicy.frozen(w, WALL), "no online claim");
                check(!RaidPolicy.permits(guest, CORE, CONFIGURE), "not an owner");
                pass("client registration, six recipes, owner");
                place(owner, SAFE, "vault_phineas");
                use(owner, SAFE); click(owner, "Закрепить"); owner.closeContainer();
                check(!RaidPolicy.canMove(w, SAFE, SAFE.east()), "anchored vault");
                for (var cell : List.of(SAFE, SAFE.above(), SAFE.west(), SAFE.west().above())) {
                    check(RaidPolicy.held(w, cell) && RaidPolicy.permits(owner, cell, WITHDRAW), "one vault " + cell);
                    check(!w.destroyBlock(cell, true), "no mechanical drops at " + cell);
                }
                check(!PistonBaseBlock.isPushable(w.getBlockState(SAFE), w, SAFE, Direction.EAST, true, Direction.EAST), "piston");
                check(w.getCapability(Capabilities.ItemHandler.BLOCK, SAFE, null) == null, "no unsided pipe");
                for (Direction d : Direction.values())
                    check(w.getCapability(Capabilities.ItemHandler.BLOCK, SAFE, d) == null, "no sided pipe");
                check(RaidPolicy.permits(owner, SAFE, DEPOSIT), "deposit without FE");
                for (Item disallowed : List.of(Items.SHULKER_BOX, Items.FILLED_MAP, Items.WRITABLE_BOOK)) {
                    hand(owner, new ItemStack(disallowed)); use(owner, SAFE);
                    check(!panel(owner).view().lines().get(9).enabled(), "hidden inventories and documents");
                    owner.closeContainer();
                }
                hand(owner, new ItemStack(Items.DIAMOND, 11)); use(owner, SAFE);
                var first = panel(owner);
                click(owner, "Вложить");
                check(!first.clickMenuButton(owner, first.code(9)) && diamonds(owner)==0 && countInVault()==11, "single deposit");
                owner.closeContainer();
                hand(owner, new ItemStack(Items.EMERALD, 4)); use(owner, SAFE); click(owner, "Вложить");
                check(countInVault()==11, "second stack");
                owner.closeContainer();
                var at=SAFE.east();position(owner,at);place(owner,at,"geophone_standard");
                var f=frostbases.Part.PACK.stack();
                f.getCapability(Capabilities.EnergyStorage.ITEM).receiveEnergy(72000,false);
                hand(owner,f);use(owner,at);
                check(owner.containerMenu instanceof frostbases.FittingMenu m &&
                    m.clickMenuButton(owner,frostbases.FittingMenu.INSERT+owner.getInventory().selected),"portable geophone");
                owner.closeContainer();position(owner,CORE);
                next(44);
            }
            case 3 -> {
                owner.closeContainer();
                var energyPort = w.getCapability(Capabilities.EnergyStorage.BLOCK, CORE, Direction.NORTH);
                check(energyPort != null && energyPort.receiveEnergy(100, true) == 32 && energyPort.getEnergyStored()==0, "FE simulation");
                energy = energyPort.receiveEnergy(100, false);
                check(energy == 32 && energyPort.receiveEnergy(1, false)==0 && !energyPort.canExtract(), "FE rate");
                use(owner, CORE);
                check(!panel(owner).view().lines().isEmpty(), "control");
                pass("FE 0 -> 32, inventory gates, replay, contents");
                next(36);
            }
            case 4 -> {
                grant(0);
                check(RaidPolicy.permits(guest, CORE, READ_CONTROLLER) && !RaidPolicy.permits(guest, SAFE, WITHDRAW), "separate scope");
                revoke();
                grant(1);
                hand(guest, new ItemStack(Items.GOLD_INGOT, 5)); use(guest, SAFE);
                check(panel(guest).view().cells()==0 && panel(guest).view().pack()==1 &&
                    panel(guest).view().lines().stream().allMatch(l -> l.icon().isEmpty()), "blind deposit");
                old = panel(guest);
                revoke();
                check(!old.stillValid(guest) && !old.clickMenuButton(guest, old.code(0)), "instant revoke");
                guest.closeContainer();
                grant(1); use(guest, SAFE);
                click(guest, "Вложить");
                check(guest.getMainHandItem().isEmpty(), "actual guest deposit");
                revoke();
                grant(2);
                use(guest, SAFE); old = panel(guest);
                check(old.view().cells()==9, "authorized withdrawal view");
                fastForward(1201);
                check(!old.stillValid(guest) && !old.clickMenuButton(guest, old.code(0)) && countInVault()==11, "expiry");
                guest.closeContainer();
                pass("guest scopes, revoke, real deposit, expiry, stale click");
                w.setBlockAndUpdate(WALL, Blocks.GLASS.defaultBlockState());
                w.setBlockAndUpdate(CHEST, Blocks.CHEST.defaultBlockState());
                w.setBlockAndUpdate(EDGE, Blocks.CHEST.defaultBlockState());
                ((ChestBlockEntity)w.getBlockEntity(CHEST)).setItem(0, new ItemStack(Items.COAL, 7));
                ((ChestBlockEntity)w.getBlockEntity(EDGE)).setItem(0, new ItemStack(Items.COAL, 2));
                pipe = w.getCapability(Capabilities.ItemHandler.BLOCK, CHEST, Direction.UP);
                check(pipe != null && pipe.extractItem(0, 1, true).getCount()==1, "normal pipe online");
                owner.teleportTo(w, 128.5, 10, 96.5, 0, 0);
                check(guest.gameMode.destroyBlock(WALL) && w.isEmptyBlock(WALL), "owner away, no online claim");
                position(owner, CORE);
                hand(guest, Part.LOCK_PROBE.stack());
                begin();
                pause = true;
                next(3);
            }
            case 5 -> {
                check(RaidPolicy.frozen(w, WALL) && pipe.extractItem(0,1,false).isEmpty(), "pause and retained pipe");
                check(w.getCapability(Capabilities.EnergyStorage.BLOCK, CORE, null).receiveEnergy(5,false)==0, "FE pause");
                check(!w.setBlockAndUpdate(WALL, Blocks.DIRT.defaultBlockState()), "pause write");
                pause = false; next(3);
            }
            case 6 -> {
                check(!RaidPolicy.frozen(w,WALL), "resume");
                begin();
                hand(guest, new ItemStack(Items.STICK));
                next(5);
            }
            case 7 -> {
                check(countInVault()==11, "interrupted raid");
                var drill=recipe("drill");hand(guest,drill);use(guest,SAFE);
                check(!panel(guest).view().lines().get(2).enabled(),"empty drill won't start");
                guest.closeContainer();drill.getCapability(Capabilities.EnergyStorage.ITEM).receiveEnergy(6000,false);
                begin();
                owner.closeContainer(); use(owner, CORE); click(owner, "Управление"); click(owner, "Отключить");
                check(!RaidPolicy.permits(owner, CORE, CONFIGURE), "switch off during raid");
                pass("pause, ordinary online wall, tool loss");
                next(1);
            }
            case 8 -> {
                if (!(guest.containerMenu instanceof Panel m) || m.view().style()!=Panel.Style.RAID) return;
                check(m.view().cells() <= 3 && m.view().lines().get(0).icon().getCount()==1, "bounded offer");
                int remaining=guest.getMainHandItem().getCapability(Capabilities.EnergyStorage.ITEM).getEnergyStored();
                check(remaining>0 && remaining<6000,"powered breach "+remaining);
                check(( ((frostbases.PowerNode)w.getBlockEntity(SAFE.east())).dial()&4)!=0,"armed floor pickup heard work");
                pass("drill used "+(6000-remaining)+" FE and alerted the geophone");
                click(owner, "Включить"); owner.closeContainer();
                check(m.stillValid(guest) && RaidPolicy.permits(owner, CORE, CONFIGURE),
                    "controller toggle must not cancel breach or invalidate offer");
                pass("power cycle during breach and choice");
                next(32);
            }
            case 9 -> {
                for (int i=0; i<36; i++) if (i != guest.getInventory().selected)
                    guest.getInventory().setItem(i, new ItemStack(Items.DIRT,64));
                click(guest, 0);
                check(countInVault()==11 && diamonds(guest)==0, "full inventory keeps budget");
                for (int i=0; i<36; i++) if (i != guest.getInventory().selected)
                    guest.getInventory().setItem(i, ItemStack.EMPTY);
                use(guest, SAFE);
                old = panel(guest);
                actorFile = server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(guest.getStringUUID()+".dat");
                click(guest, 0);
                actorFile = null;
                check(!old.clickMenuButton(guest, old.code(0)) && diamonds(guest)==1 && countInVault()==10, "first pick / replay");
                click(guest, 0);
                check(diamonds(guest)==2 && countInVault()==9 && !RaidPolicy.permits(guest,SAFE,BREACH), "shared cap");
                pass("limited raid, no spill, 11 = 9 + 2, receipt checkpoints");
                workshopDeposit();position(owner,CORE);
                grant(1);
                check(!guest.gameMode.destroyBlock(CORE), "controller physically anchored");
                check(!RaidPolicy.permits(owner,CORE,CONFIGURE) && RaidPolicy.permits(owner,SAFE,WITHDRAW), "damaged controller");
                check(!w.destroyBlock(SAFE,true) && countInVault()==9,"physical safe");
                var bounds=ledger().getList("bases",Tag.TAG_COMPOUND).getCompound(0);
                PairedBoundaryQa.prepare(w,guest,CORE,bounds.getInt("radius"),bounds.getInt("height"));
                hand(guest, ItemStack.EMPTY);
                position(guest, CHEST); use(guest, CHEST);
                check(guest.containerMenu instanceof ChestMenu, "ordinary chest in online base");
                w.setBlockAndUpdate(WALL, Blocks.STONE.defaultBlockState());
                server.saveEverything(true,true,true);
                owner.connection.disconnect(Component.literal("End local QA session"));
                next(12);
            }
            case 10 -> {
                check(server.getPlayerList().getPlayer(owner.getUUID())==null, "genuine logout");
                check(RaidPolicy.frozen(w,WALL) && !RaidPolicy.frozen(w,CORE.east(6)), "bounded offline");
                check(guest.containerMenu==guest.inventoryMenu, "already-open chest closed");
                check(!RaidPolicy.permits(guest,SAFE,DEPOSIT), "guest cannot keep base online");
                var bounds=ledger().getList("bases",Tag.TAG_COMPOUND).getCompound(0);
                PairedBoundaryQa.verify(w,guest,CORE,bounds.getInt("radius"),bounds.getInt("height"));
                check(!guest.gameMode.destroyBlock(WALL) && !w.destroyBlock(WALL,true), "offline break");
                check(!w.setBlockAndUpdate(WALL.above(), Blocks.WATER.defaultBlockState()) &&
                    !w.setBlockAndUpdate(WALL.above(), Blocks.FIRE.defaultBlockState()), "offline fluid and fire");
                check(!w.setBlockAndUpdate(WALL.above(),Blocks.DIRT.defaultBlockState()), "offline placement");
                check(!RaidPolicy.canMove(w, WALL, CORE.east(7)) && !RaidPolicy.canMove(w, CORE.east(7),WALL), "two directions");
                check(pipe.extractItem(0,7,false).isEmpty() && !pipe.insertItem(1,new ItemStack(Items.APPLE),false).isEmpty(),
                    "cached item handler");
                check(w.getCapability(Capabilities.ItemHandler.BLOCK, CHEST, null)==null, "new handler");
                check(((ChestBlockEntity)w.getBlockEntity(EDGE)).getItem(0).getCount()==2, "intact before hopper");
                check(w.setBlockAndUpdate(EDGE.below(), Blocks.HOPPER.defaultBlockState()), "can place outside");
                check(!HopperBlockEntity.suckInItems(w, (HopperBlockEntity)w.getBlockEntity(EDGE.below())), "hopper from outside");
                check(((ChestBlockEntity)w.getBlockEntity(EDGE)).getItem(0).getCount()==2,"edge property");
                w.explode(null, WALL.getX()+.5, WALL.getY()+.5, WALL.getZ()+1.5, 2f, Level.ExplosionInteraction.TNT);
                check(w.getBlockState(WALL).is(Blocks.STONE) && countInVault()==9, "offline explosion");
                check(((ChestBlockEntity)w.getBlockEntity(CHEST)).getItem(0).getCount()==7, "ordinary loot preserved");
                pass("offline despite damage, stale chest, retained pipe, hopper, walls, explosion, water, fire");
                server.saveEverything(true,true,true);
                finish();
            }
        }
    }
    private void fastForward(long delta) throws Exception {
        var current = Class.forName("frostbases.ShelterService").getDeclaredField("current");
        current.setAccessible(true);
        var service = current.get(null);
        var store = service.getClass().getDeclaredField("store");
        store.setAccessible(true);
        var ledger = store.get(service);
        var now = ledger.getClass().getDeclaredField("now");
        now.setAccessible(true);
        now.setLong(ledger, now.getLong(ledger)+delta);
    }
    // Real menu round trip. The private binding may travel on the withdrawn
    // item but must not be readable on the vault's stock thumbnail.
    private void workshopDeposit(){
        var inv=owner.getInventory();
        position(owner,SAFE);
        hand(owner,recipe("mark"));
        var tool=new ItemStack(Items.DIAMOND_PICKAXE);
        tool.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,Component.literal("Гранит"));
        inv.setItem(12,tool);
        owner.gameMode.useItem(owner,w,owner.getMainHandItem(),InteractionHand.MAIN_HAND);
        check(owner.containerMenu instanceof frostbases.ReceiverMenu menu &&
            menu.clickMenuButton(owner,frostbases.ReceiverMenu.SELECT+12) &&
            menu.clickMenuButton(owner,frostbases.ReceiverMenu.FIT),"clip workshop tool");
        owner.closeContainer();
        var battery=frostbases.Part.PACK.stack();
        var cell=battery.getCapability(Capabilities.EnergyStorage.ITEM);
        check(cell.receiveEnergy(34567,false)==34567,"pack fill");
        var precision=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:precision_mechanism"));
        check(precision!=Items.AIR,"real Create part");
        var set=List.of(frostbases.Part.BOARD.stack().copyWithCount(3),new ItemStack(precision),battery,inv.removeItemNoUpdate(12));
        int offset=3;
        for(var s:set){
            hand(owner,s.copy());use(owner,SAFE);click(owner,"Вложить");
            check(owner.getMainHandItem().isEmpty(),"workshop deposit "+s);
            var icon=panel(owner).view().lines().get(offset++).icon();
            check(icon.is(s.getItem()) && icon.getCount()==s.getCount(),"icon in safe "+icon);
            if(icon.is(Items.DIAMOND_PICKAXE))check(!icon.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA),"clip hidden");
            owner.closeContainer();
        }
        var unknown=battery.copy();
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
            unknown,t->t.putInt("other_storage",1));
        hand(owner,unknown);use(owner,SAFE);
        check(!panel(owner).view().lines().get(9).enabled(),"reject unknown embedded state");
        owner.closeContainer();hand(owner,ItemStack.EMPTY);
        pass("secured board lot, precision mechanism, 34567 FE and clipped gear, no extra component or visible marker");
    }
    private void workshopWithdrawal(){
        position(owner,SAFE);
        for(int i=3;i<7;i++){
            int idx=i;
            var expected=List.of(frostbases.Part.BOARD.item(),net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                ResourceLocation.parse("create:precision_mechanism")),frostbases.Part.PACK.item(),Items.DIAMOND_PICKAXE).get(i-3);
            use(owner,SAFE);click(owner,idx);
            ItemStack got=ItemStack.EMPTY;
            for(int j=0;j<36;j++)if(owner.getInventory().getItem(j).is(expected))got=owner.getInventory().getItem(j);
            check(got.is(expected) && got.getCount()==(i==3?3:1),"workshop contents survived "+i);
            if(i==5)check(got.getCapability(Capabilities.EnergyStorage.ITEM).getEnergyStored()==34567,"exact charge on withdrawal");
            if(i==6)check(got.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA) &&
                got.getHoverName().getString().equals("Гранит"),"clip and name survived");
            owner.closeContainer();
        }
        pass("separate permissions and exact workshop stock after dedicated restart");
    }
    private void restart() throws Exception {
        check(!RaidPolicy.frozen(w,WALL), "returned owner");
        check(!RaidPolicy.permits(owner, CORE, CONFIGURE) && RaidPolicy.permits(owner, SAFE, WITHDRAW),
            "disabled core, retained owner after reload");
        check(RaidPolicy.permits(guest, SAFE, DEPOSIT) && !RaidPolicy.permits(guest,SAFE,WITHDRAW),
            "valid pass saved, old grant still expired");
        check(w.getCapability(Capabilities.EnergyStorage.BLOCK, CORE, null).getEnergyStored()==32, "FE retained");
        check(diamonds(guest)==2 && countInVault()==9 && !RaidPolicy.permits(guest, SAFE, BREACH), "persisted budget + inventory");
        hand(owner,frostbases.Part.REPAIR_KIT.stack());
        use(owner,CORE); click(owner, "Ремкомплект");
        check(RaidPolicy.permits(owner,CORE,CONFIGURE) && owner.getMainHandItem().isEmpty(), "repair paid");
        revoke();
        check(!RaidPolicy.permits(guest,SAFE,DEPOSIT), "revoked after return");
        workshopWithdrawal();
        use(owner, SAFE); click(owner, 0);
        check(diamonds(owner)==9 && diamonds(guest)==2 && countInVault()==0, "owner reclaim exact amount");
        owner.closeContainer(); owner.setGameMode(GameType.CREATIVE);
        check(!owner.gameMode.destroyBlock(CORE.above()) && !owner.gameMode.destroyBlock(SAFE.above()) &&
            RaidPolicy.held(w,CORE) && RaidPolicy.held(w,SAFE), "cannot reset the active loot window in creative");
        pass("restart, owner returned, disabled state, FE, guest, repair, shared budget, 9+2, cooldown");
        finish();
    }
    private void recover() throws Exception {
        check(!ledger().contains("intent"), "intent resolved");
        Path file;
        try (var files=Files.list(server.getWorldPath(LevelResource.PLAYER_DATA_DIR))) {
            file=files.filter(x -> x.toString().endsWith(".dat")).findFirst().orElseThrow();
        }
        var player=NbtIo.readCompressed(file,NbtAccounter.unlimitedHeap());
        int total=0;
        for (Tag item : player.getList("Inventory",Tag.TAG_COMPOUND)) {
            ItemStack stack=ItemStack.parseOptional(w.registryAccess(),(CompoundTag)item);
            if (stack.is(Items.DIAMOND)) total+=stack.getCount();
        }
        check(countInVault()+total==11 && total==(mode.equals("before")?0:1), "atomic recovery");
        check(vault().getInt("remaining")==total, "budget on either side of first receipt");
        pass("recovery " + mode + " 11 = " + countInVault() + " + " + total);
        finish();
    }
    private void create() throws Exception {
        w.getChunkAt(CORE);
        var api = Class.forName("com.simibubi.create.api.contraption.BlockMovementChecks");
        var move = api.getMethod("isMovementAllowed",net.minecraft.world.level.block.state.BlockState.class,Level.class,BlockPos.class);
        for (BlockPos p : List.of(CORE, SAFE, WALL, CHEST)) {
            check(!w.isEmptyBlock(p), "requires pair world copy");
            check(Boolean.FALSE.equals(move.invoke(null,w.getBlockState(p),w,p)), "Create pickup");
        }
        BlockPos free = CORE.east(7);
        w.setBlockAndUpdate(free, Blocks.STONE.defaultBlockState());
        check(Boolean.TRUE.equals(move.invoke(null,w.getBlockState(free),w,free)), "Create still works outside");
        var helper=Class.forName("com.simibubi.create.foundation.utility.BlockHelper");
        var destroy=helper.getMethod("destroyBlock",Level.class,BlockPos.class,float.class,java.util.function.Consumer.class);
        List<ItemStack> drops=new ArrayList<>();
        for (BlockPos p : List.of(SAFE, WALL, CHEST))
            destroy.invoke(null, w, p, 1f, (java.util.function.Consumer<ItemStack>)drops::add);
        check(drops.isEmpty() && w.getBlockState(WALL).is(Blocks.STONE) && countInVault()==9, "Create mechanical drops");
        pass("Create 6.0.10 movement + tool decisions inside/outside");
        finish();
    }
    private static final BlockPos CABINET = CORE.west(2);
    private static final String[] SERIES = {"standard","despicable","phineas"};
    private int model;
    private void stage() {
        for (int i=-11; i<=11; i++) for (int k=-11; k<=11; k++) {
            boolean edge = Math.abs(i)>6 || Math.abs(k)>5;
            Block block = edge ? Blocks.SNOW_BLOCK : k == 1 || k == -1 ? Blocks.POLISHED_DEEPSLATE :
                k == -3 && i%2==0 ? Blocks.WAXED_CUT_COPPER : Blocks.SMOOTH_STONE;
            w.setBlockAndUpdate(CORE.offset(i,-1,k), block.defaultBlockState());
        }
        for (int x=-10; x<=10; x++) {
            for (int h=0; h<4; h++) {
                Block material = h==0 || h==3 ? Blocks.POLISHED_DEEPSLATE :
                    x%4==0 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICKS;
                w.setBlockAndUpdate(CORE.offset(x,h,6),material.defaultBlockState());
            }
            w.setBlockAndUpdate(CORE.offset(x,4,6),Blocks.SNOW.defaultBlockState());
            if (x%4==0) {
                w.setBlockAndUpdate(CORE.offset(x,1,5),Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                w.setBlockAndUpdate(CORE.offset(x,2,5),Blocks.LANTERN.defaultBlockState());
            }
        }
        for (int x : new int[]{-6,3}) for (int z : new int[]{2,-3}) {
            w.setBlockAndUpdate(CORE.offset(x,0,z),Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            w.setBlockAndUpdate(CORE.offset(x,1,z),Blocks.LANTERN.defaultBlockState());
        }
        for (var p : List.of(owner,guest)) {
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                net.minecraft.world.effect.MobEffects.INVISIBILITY, 4800, 0, false, false, false));
        }
    }
    private void view(ServerPlayer p, double x, double y, double z, double tx, double ty, double tz) {
        p.teleportTo(w, CORE.getX()+x, CORE.getY()+y, CORE.getZ()+z, 0, 0);
        p.lookAt(Anchor.EYES, new Vec3(CORE.getX()+tx, CORE.getY()+ty, CORE.getZ()+tz));
    }
    private void frame(ServerPlayer p, String id) {
        p.sendSystemMessage(Component.literal("FB_FRAME "+id));
    }
    private void front() { view(guest, .72, 0, -3.24, -1, .92, .36); }
    private void focusOwner() { view(owner, -.69, 0, -2.37, -.72, 1, .5); }
    private void design() throws Exception {
        String name = SERIES[model];
        BlockPos safe = CABINET;
        switch(phase) {
            case 1 -> {
                if (model==0) {
                    int slot = 0;
                    for (String skin: SERIES) for (String type : List.of("core", "vault"))
                        owner.getInventory().setItem(slot++, recipe(type+"_"+skin));
                    owner.inventoryMenu.broadcastChanges();
                    frame(owner,"pack");
                }
                front(); next(27);
            }
            case 2 -> {
                owner.getInventory().clearContent();
                position(owner, CORE);
                place(owner, CORE, "core_"+name);
                use(owner, CORE.above());
                check(panel(owner).view().style()==Panel.Style.SETUP, "upper interaction");
                frame(owner,name+"-setup");
                next(31);
            }
            case 3 -> {
                if (model==0) {
                    click(owner, "Показать");
                    view(owner,-1.9,0,.3,.2,1,5.82);
                    frame(owner,"boundary");
                }
                next(26);
            }
            case 4 -> {
                if (model==0) { position(owner, CORE); use(owner, CORE); }
                click(owner, "Закрепить");
                position(owner, safe);
                place(owner, safe, "vault_"+name);
                use(owner, safe.west().above()); click(owner, "Закрепить"); owner.closeContainer();
                focusOwner(); front(); hand(owner,ItemStack.EMPTY);
                for (var at: List.of(safe,safe.above(),safe.west(),safe.west().above()))
                    check(RaidPolicy.permits(owner,at,DEPOSIT), "same inventory "+at);
                frame(guest,name+"-front");
                next(30);
            }
            case 5 -> {
                view(guest,-2.12,0,3.82,-1,.98,.54);
                frame(guest,name+"-rear");
                use(owner,CORE.above()); frame(owner,name+"-console");
                next(31);
            }
            case 6 -> {
                owner.closeContainer();
                view(guest,-4.31,0,-2.08,-1,1,.4);
                frame(guest,name+"-side");
                next(28);
            }
            case 7 -> {
                w.setDayTime(17800);
                guest.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTimePacket(w.getGameTime(),17800,false));
                front();
                frame(guest,name+"-night");
                phase=69; next(32);
            }
            case 70 -> {
                w.setDayTime(4900); phase=7;
                guest.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTimePacket(w.getGameTime(),4900,false));
                view(guest,-1.15,0,-2.93,-1,.98,.4);
                use(owner,CORE.above()); click(owner,"Управление"); click(owner,"Отключить");
                check(!RaidPolicy.permits(owner, CORE, CONFIGURE) && RaidPolicy.permits(owner, safe, WITHDRAW),
                      "manual off keeps safe");
                frame(guest,name+"-off"); frame(owner,name+"-service"); next(31);
            }
            case 8 -> {
                click(owner, "Включить"); owner.closeContainer();
                var inv=owner.getInventory();
                inv.setItem(9, new ItemStack(Items.DIAMOND,13));
                inv.setItem(10, new ItemStack(Items.DIAMOND,3));
                inv.setItem(11, new ItemStack(Items.EMERALD,15));
                inv.setItem(12, new ItemStack(Items.REDSTONE,26));
                inv.setItem(13, new ItemStack(Items.GOLD_INGOT,6));
                inv.setItem(14, new ItemStack(Items.LAPIS_LAZULI,10));
                inv.setItem(15, new ItemStack(Items.SPYGLASS));
                inv.setItem(16, new ItemStack(Items.BREAD,9));
                inv.setItem(17, new ItemStack(Items.IRON_INGOT,24));
                inv.setItem(1, new ItemStack(Items.IRON_PICKAXE));
                owner.inventoryMenu.broadcastChanges();
                use(owner,safe);
                old=panel(owner);
                click(owner,old.view().pack());
                check(!old.clickMenuButton(owner,old.code(old.view().pack())), "no deposit replay");
                var m=panel(owner);
                check(m.clickMenuButton(owner,m.code(m.view().pack()+1,true)) && countInVault()==14 &&
                    diamonds(owner)==2, "single item deposit and stack merge");
                for (int idx: List.of(2,4,6)) click(owner,panel(owner).view().pack()+idx);
                frame(owner,name+"-storage"); next(18);
            }
            case 9 -> {
                frame(guest,name+"-open");
                check(w.getBlockEntity(safe) instanceof frostbases.Node n && n.open(), "moving doors");
                next(29);
            }
            case 10 -> {
                var m=panel(owner);
                check(m.clickMenuButton(owner,m.code(0,true)) && diamonds(owner)==3 && countInVault()==13, "single item withdrawal");
                owner.closeContainer(); guest.setGameMode(GameType.CREATIVE);
                check(!guest.gameMode.destroyBlock(CORE.above()) && !guest.gameMode.destroyBlock(safe.west()),
                    "creative stranger");
                guest.setGameMode(GameType.SURVIVAL);
                check(!guest.gameMode.destroyBlock(CORE.above()) && !RaidPolicy.permits(owner,CORE,CONFIGURE)
                    && RaidPolicy.permits(owner,safe,WITHDRAW), "survival damage");
                frame(guest,name+"-damaged");
                use(owner,CORE); frame(owner,name+"-repair"); next(28);
            }
            case 11 -> {
                owner.closeContainer();
                hand(owner,new ItemStack(Items.IRON_INGOT,2));
                use(owner,CORE); click(owner,"Ремонт");
                hand(guest,Part.LOCK_PROBE.stack());
                use(guest,safe); click(guest,"Начать");
                view(owner,-.76,0,-3.5,-.91,.92,.49);
                frame(owner,name+"-alarm");
                next(1);
            }
            case 12 -> {
                if (!(guest.containerMenu instanceof Panel m) || m.view().style()!=Panel.Style.RAID) return;
                frame(guest,name+"-raid");
                check(!m.clickMenuButton(guest,m.code(0,true)), "no forged alternate raid action");
                next(20);
            }
            case 13 -> {
                frame(owner,name+"-breached"); next(26);
            }
            case 14 -> {
                position(guest, CORE.east(7)); guest.closeContainer();
                hand(guest, ItemStack.EMPTY);
                focusOwner();
                next(6);
            }
            case 15 -> {
                owner.setGameMode(GameType.CREATIVE);
                if (model == 0) {
                    // The example where the entire inventory is full. Teardown must not need an empty slot.
                    for (int i=0; i<36; i++) if (owner.getInventory().getItem(i).isEmpty())
                        owner.getInventory().setItem(i,new ItemStack(Items.DIRT,64));
                }
                check(!owner.gameMode.destroyBlock(safe.above()), "no filled safe destruction");
                check(owner.gameMode.destroyBlock(model==0 ? CORE.above(): CORE), "creative owner removal");
                check(w.isEmptyBlock(CORE) && w.isEmptyBlock(CORE.above()) && !RaidPolicy.held(w,CORE) &&
                    RaidPolicy.held(w,safe.west().above()) && countInVault()==13 &&
                    !RaidPolicy.permits(owner,safe,DEPOSIT) && RaidPolicy.permits(owner,safe,WITHDRAW),
                    "region removed, exactly one physical recovery vault");
                hand(owner,ItemStack.EMPTY);
                position(owner,CORE.east());
                place(owner,CORE.east(),"core_"+name); hand(owner,ItemStack.EMPTY);
                use(owner,CORE.east()); click(owner,"Закрепить"); focusOwner();
                check(RaidPolicy.permits(owner,safe,DEPOSIT) && countInVault()==13,"reattach no duplication");
                for (int i=0; i<36; i++) if (owner.getInventory().getItem(i).is(Items.DIRT))
                    owner.getInventory().setItem(i,ItemStack.EMPTY);
                use(owner,safe.west().above());
                for (int i=0; i<4; i++) click(owner,i);
                owner.closeContainer();
                check(diamonds(owner)==16 && countInVault()==0, "16 diamonds in total");
                check(owner.gameMode.destroyBlock(safe.west().above()), "creative release empty safe");
                for (var at: List.of(safe,safe.above(),safe.west(),safe.west().above()))
                    check(w.isEmptyBlock(at) && !RaidPolicy.held(w,at), "no orphaned proxy "+at);
                check(owner.gameMode.destroyBlock(CORE.east()) && !RaidPolicy.held(w,CORE.east()) &&
                    w.isEmptyBlock(CORE.east().above()), "full removal");
                check(ledger().getList("bases",Tag.TAG_COMPOUND).isEmpty(),"stale registry");
                pass("creative teardown, closed parts, 16 diamonds conserved, reseat, release "+name);
                owner.setGameMode(GameType.SURVIVAL); owner.getInventory().clearContent();
                if (model<2 && !Boolean.getBoolean("frostbases.primaryOnly")) {
                    model++; phase=0; next(4);
                } else next(4);
            }
            case 16 -> {
                position(owner, CORE);
                place(owner, CORE, "core_standard"); use(owner,CORE); click(owner,"Закрепить");
                use(owner, CORE); click(owner,"Управление"); click(owner,"Изменить");
                click(owner,"Применить");
                check(panel(owner).view().radius()==10,"resize"); owner.closeContainer();
                use(owner,CORE); click(owner,"Управление"); click(owner,"Отключить");
                click(owner,"Переезд"); click(owner,"Снять регистрацию"); click(owner,"Отмена");
                check(RaidPolicy.held(w,CORE),"cancel prevents teardown");
                click(owner,"Переезд"); click(owner,"Снять регистрацию"); click(owner,"Да, снять защиту");
                check(!RaidPolicy.held(w,CORE) && ledger().getList("bases",Tag.TAG_COMPOUND).isEmpty(),"voluntary release");
                hand(owner,new ItemStack(Items.IRON_PICKAXE));
                check(owner.gameMode.destroyBlock(CORE.above()) && w.isEmptyBlock(CORE) && w.isEmptyBlock(CORE.above()),"pack from top");
                var items=w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new AABB(CORE).inflate(3));
                check(items.stream().filter(it->it.getItem().is(recipe("core_standard").getItem()))
                    .mapToInt(it->it.getItem().getCount()).sum()==1,"one kit only");
                pass("survival resizing, explicit cancellation and one kit from proxy");
                finish();
            }
        }
    }
}
