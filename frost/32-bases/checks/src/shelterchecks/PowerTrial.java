package shelterchecks;

import frostbases.*;
import java.util.*;
import java.util.function.Consumer;
import java.nio.file.*;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.capabilities.Capabilities;
import static frostbases.PowerMenu.Reading.*;

/** Runs only under Scenario's unpublished integrated-server and disposable-save guards.
 * Coordinates refer solely to the synthetic power shop fixture. Not included in FrostBases.jar. */
final class PowerTrial {
    static volatile String shot,blocked;
    static volatile float haze;
    static volatile int yardRings;
    static volatile boolean press, pointer, tap, revive;
    static volatile boolean sprintRun;
    private double lastZ,hitZ;
    private boolean crossedAtSpeed;
    private int beamTick,gripTick;
    static boolean mode(String mode) { return FieldTrial.accepts(mode) || Set.of("probe","lifeline","mill","bench","forge","linework","linkage","lab","radio","reservoir","reservoirReturn","control","power","powerReturn","photos","focus","brief","powah","frontier","doors","tools","industrial","range","coexist","explore","comeback","siege","mechanics","drive","styles","secret","machinery","frame","outage","tour","travel","handles","leaves","panels","optics","wireless","logic","alchemy","evacuation","estate","sealTrial","ashes","notices","journal","camp","yard","sprint","air","airgear","duct","combat","combatguard","combatmore","crossing","workshop13","guide13","guidebare","tour13","flow13","flood13","return13","polar13","details13","private13","foley13","traps13","floor13","stage13","rescue13","show13","maker13","market13","explore13","starter13","siege13","lab13","props13","buyer13","flush13","probe13","seal13","trade13","clip13","finish13","yard13","collapse13","menu13","gear13","roof13","shift13","user13","visit","breachDemo","breachLegacy","learn","flood","floodReturn","dial","plume","stores","bees","garden","wiring","homes","lot","post","duty","detour","workload","workloadSoak","honey","kettle","night","economy","starter","economyEdge","economyEdgeReturn","chunkEdge","reserveUi").contains(mode); }
    final ServerLevel w;
    final ServerPlayer p;
    final Path save;
    final Consumer<Boolean> pause;
    private final Deque<Runnable> steps = new ArrayDeque<>();
    int delay, phase;
    private static final String[] SERIES = {"standard","despicable","phineas"};
    private static final String[] DEVICES = {"generator","battery","cable","distributor","meter","lamp"};
    private static final BlockPos ENGINE = new BlockPos(67,61,69), STORE = new BlockPos(70,61,69),
        CUT = new BlockPos(71,61,69), BOARD = new BlockPos(74,61,69), METER = new BlockPos(73,62,68),
        LIGHT = new BlockPos(68,64,68), OTHER = new BlockPos(72,64,68), SIDE = new BlockPos(76,63,68);

    PowerTrial(String mode, ServerPlayer player, Path save, Consumer<Boolean> pause) {
        this.p=player;
        this.w=player.serverLevel();
        this.save=save;
        this.pause=pause;
        check(Files.isRegularFile(save.resolve("DISPOSABLE-COPY")) && !w.getServer().isPublished(), "private lab copy");
        if(Files.isRegularFile(save.resolve("CLEAN-COURTYARD"))){
            check((FieldTrial.accepts(mode) || Set.of("probe","camp","yard","sprint","air","airgear","duct","combat","combatguard","combatmore","crossing","workshop13","guide13","guidebare","tour13","flow13","flood13","return13","polar13","details13","private13","foley13","traps13","floor13","stage13","rescue13","show13","maker13","market13","explore13","starter13","siege13","lab13","props13","buyer13","flush13","probe13","seal13","trade13","clip13","finish13","yard13","collapse13","menu13","gear13","roof13","shift13","user13","lifeline","mill","visit","breachDemo","dial","plume","bees","stores","starter").contains(mode)) &&
                p.getTags().contains("frostbases_playground") && ((mode.equals("camp") || mode.equals("field14"))?
                w.getBlockState(new BlockPos(144,60,-2)).is(Blocks.SNOW_BLOCK):
                w.getBlockState(new BlockPos(144,60,1)).is(Blocks.POLISHED_TUFF)),"prepared courtyard expected");
        }else check(w.getBlockEntity(ENGINE) instanceof PowerNode, "synthetic workshop expected");
        if(FieldTrial.accepts(mode))new FieldTrial(this).schedule(mode);
        else if(mode.equals("probe"))probeTrial();
        else if(mode.equals("control"))controlTrial();
        else if(mode.equals("bench"))workshopTrial();
        else if(mode.equals("radio"))radioTrial();
        else if(mode.equals("linework"))automaticShop();
        else if(mode.equals("linkage"))linkageTrial();
        else if(mode.equals("lab"))mixtureTrial();
        else if(mode.equals("forge"))productionTrial();
        else if(mode.startsWith("reservoir"))reservoir(mode.equals("reservoirReturn"));
        else if(mode.equals("optics"))optics();
        else if(mode.equals("wireless"))wireless();
        else if(mode.equals("logic"))logic();
        else if(mode.equals("alchemy"))alchemy();
        else if(mode.equals("evacuation"))evacuation();
        else if(mode.equals("post"))post();
        else if(mode.equals("duty") || mode.equals("detour"))duty(mode.equals("detour"));
        else if(mode.equals("lot"))lot();
        else if(mode.equals("estate"))estate();
        else if(mode.equals("sealTrial"))sealTrial();
        else if(mode.equals("ashes"))ashes();
        else if(mode.equals("notices"))notices();
        else if(mode.equals("camp"))camp();
        else if(mode.equals("yard"))yardTrial();
        else if(mode.equals("sprint"))sprintTrial();
        else if(Set.of("air","airgear","duct").contains(mode))AirTrial.schedule(this,mode);
        else if(mode.startsWith("combat"))CombatTrial.schedule(this,mode);
        else if(Set.of("flood13","return13").contains(mode))WaterTrial.schedule(this,mode);
        else if(mode.equals("market13"))CarrierTrial.schedule(this,mode);
        else if(mode.equals("buyer13"))PhotoTrial.schedule(this,mode);
        else if(mode.equals("probe13"))ProbeTrial.schedule(this,mode);
        else if(mode.equals("flush13"))AirTrial.schedule(this,mode);
        else if(mode.equals("seal13"))SealTrial.schedule(this,mode);
        else if(mode.equals("trade13"))MarketTrial.schedule(this,mode);
        else if(mode.endsWith("13") || mode.equals("crossing") || mode.equals("guidebare"))ReleaseTrial.schedule(this,mode);
        else if(mode.equals("visit"))visit();
        else if(mode.equals("lifeline"))lifeline();
        else if(mode.equals("mill"))mill();
        else if(mode.equals("breachDemo") || mode.equals("breachLegacy"))breachDemo(mode.equals("breachLegacy"));
        else if(mode.equals("flood") || mode.equals("floodReturn"))flood(mode.equals("floodReturn"));
        else if(mode.equals("dial"))dial();
        else if(mode.equals("plume"))plume();
        else if(mode.equals("stores"))stores();
        else if(mode.equals("bees"))beeTrial();
        else if(mode.equals("garden"))garden();
        else if(mode.equals("wiring")){
            run(()->{
                p.setGameMode(GameType.SURVIVAL);
                hand(kit("cable_standard"));
                facing(STORE);shot="field-socket";
            });
            run(()->{hand(kit("generator_standard"));view(70,61,64,69.7,61,66.65);shot="field-layout";});
            run(()->{hand(kit("lock_standard"));view(70,61,64,69.7,61,66.65);shot="field-frame";});
            run(()->{hand(kit("vault_standard"));view(70,61,64,69.7,61,66.65);shot="field-vault";});
            run(()->{
                var m=open(METER);
                int sum=0;
                for(var load:PowerMenu.LOADS_SHOWN)sum+=m.load(load,true);
                System.out.println("FROSTBASES METER "+sum+"/"+m.read(USED)+" net "+m.read(BALANCE));
                check(m.read(PRIVATE)==0 && sum==m.read(USED) && sum>0,"visible charges match actual debit");
                shot="ui-ledger";
            });
            run(()->{p.closeContainer();});
        }
        else if(mode.equals("learn")){
            run(()->{shot="lesson-crank";});
            run(()->{shot="lesson-fabricator";});
            run(()->{shot="lesson-charger";});
            run(()->{shot="lesson-sluice";});
            journal();
        }
        else if(mode.equals("journal"))journal();
        else if(mode.equals("homes"))homes();
        else if(mode.equals("workload") || mode.equals("workloadSoak"))workload(mode.equals("workloadSoak"));
        else if(mode.equals("honey"))honey();
        else if(mode.equals("kettle"))kettle();
        else if(mode.equals("night"))night();
        else if(mode.equals("economy")) economyTrial();
        else if(mode.equals("economyEdge") || mode.equals("economyEdgeReturn")) new EconomyEdgeTrial(w,p,save).schedule(mode.endsWith("Return"),this::run,d->delay=d,this::open,this::flip,this::facing,this::place);
        else if(mode.equals("reserveUi"))reserveUi();
        else if(mode.equals("chunkEdge")) new ChunkEdgeTrial(w,p).schedule(this::run,d->delay=d,this::place,this::fitLight,this::flip,this::open);
        else if(mode.equals("starter")) { run(()->{siteRecipes(); StarterCraftQa.run(p,yard(24,61,60));}); }
        else if (mode.equals("power") || mode.equals("powerReturn")) exercise(mode.equals("powerReturn"));
        else if (Set.of("handles","panels","leaves").contains(mode)) {
            pointer=true;
            run(()->{select(0); p.setGameMode(GameType.SURVIVAL); hand(ItemStack.EMPTY); delay=15;});
            if (!mode.equals("leaves")) panels();
            if (!mode.equals("panels")) leaves();
            run(()->{pointer=false;});
            if (mode.equals("handles")) {
                run(()->p.setGameMode(GameType.CREATIVE));
                drive();
                outage();
                run(()->select(8));
                run(()->{
                    p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
                    shot="guide";
                });
            }
        }
        else if (mode.equals("travel")) { drive(); secret(); }
        else if (mode.equals("tour")) {
            machinery();
            mechanics();
            outage();
            frame();
            styles();
        }
        else if (mode.equals("machinery")) machinery();
        else if (mode.equals("styles")) styles();
        else if (mode.equals("secret")) secret();
        else if (mode.equals("frame")) frame();
        else if (mode.equals("outage")) outage();
        else if (mode.equals("mechanics")) mechanics();
        else if (mode.equals("drive")) drive();
        else if (mode.equals("industrial")) industrial();
        else if (mode.equals("range")) showBases();
        else if (mode.equals("coexist")) coexist();
        else if (mode.equals("explore") || mode.equals("comeback")) explore(mode.equals("comeback"));
        else if (mode.equals("doors")) doors();
        else if (mode.equals("siege")) siege();
        else if (mode.equals("tools")) {
            run(()->p.setGameMode(GameType.SURVIVAL));
            guestRelay(new BlockPos(96,61,116));
            playRelay();
            fieldTools();
        }
        else if (mode.equals("frontier")) field();
        else if (mode.equals("powah")) external();
        else photos(mode);
    }
    static void check(boolean ok,String message) { if (!ok) throw new AssertionError(message); }
    static void pass(String message) { System.out.println("FROSTBASES OK "+message); }
    void run(Runnable task) { steps.add(task); }
    boolean tick() {
        if(sprintRun){
            double z=p.getZ();
            if(z>=8.75 && z<=9.8 && p.isSprinting() && z-lastZ>.25)crossedAtSpeed=true;
            if(beamTick==0 && (node(yard(15,62,9)).dial()&4)!=0)beamTick=p.tickCount;
            if(hitZ==0 && p.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN)
                && p.hasEffect(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN)){
                hitZ=z;gripTick=p.tickCount;
            }
            System.out.printf(java.util.Locale.ROOT,"FROSTBASES STRIDE %d z=%.3f dz=%.3f sprint=%s beam=%d grip=%d%n",
                p.tickCount,z,z-lastZ,p.isSprinting(),beamTick,gripTick);
            lastZ=z;
        }
        if(blocked!=null)throw new AssertionError("unexpected screen during field test "+blocked);
        if (shot!=null || press || tap || delay-- > 0) return false;
        if (steps.isEmpty()) return true;
        System.out.println("FROSTBASES TASK "+(++phase));
        delay=4;
        steps.remove().run();
        return false;
    }
    // A small isolated row above the old power shop. All operations below
    // use real server menus, inventories and capabilities, never command NBT.
    private void above(BlockPos pos){
        view(pos.getX()+.5,75,pos.getZ()-2.35,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5);
    }
    private void installBench(BlockPos pos,String id){
        above(pos);
        ItemStack kit=kit(id);
        hand(kit);
        var floor=pos.below();
        p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(floor).add(0,.5,0),Direction.UP,floor,false));
        check(w.getBlockEntity(pos) instanceof PowerNode,"installation "+id);
        hand(ItemStack.EMPTY);
    }
    private void workshopFloor(){
        p.setGameMode(GameType.SURVIVAL);
        view(76,75,64,76,75,67);
        select(0);p.getInventory().clearContent();
        for(var b:BlockPos.betweenClosed(new BlockPos(57,74,54),new BlockPos(93,74,76)))
            w.setBlockAndUpdate(b,net.minecraft.world.level.block.Blocks.DEEPSLATE_TILES.defaultBlockState());
    }
    private void workshopTrial(){
        BlockPos bench=new BlockPos(71,75,66),dock=bench.east(2),knife=bench.west(2);
        BlockPos watch=bench.east(5),wire=watch.east();
        var original=authored(p.getGameProfile().getName(),0);
        run(()->{workshopFloor();delay=16;});
        run(()->{
            for(String s:SERIES)for(String device:new String[]{"fabricator","charger","shredder"})
                check(!kit(device+"_"+s).isEmpty(),"workshop recipe "+device);
            check(!w.getRecipeManager().byKey(ResourceLocation.parse("frostbases:compacting/substrate")).isEmpty(),"pressing");
            check(!w.getRecipeManager().byKey(ResourceLocation.parse("frostbases:sandpaper_polishing/optic")).isEmpty(),"polishing");
            for(var pos:new BlockPos[]{bench,dock,knife}){
                installBench(pos.south().east(),"battery_standard");installBench(pos.south(),"cable_standard");
            }
            installBench(bench,"fabricator_standard");installBench(dock,"charger_despicable");installBench(knife,"shredder_phineas");
            installBench(watch,"watch_standard");installBench(wire,"cable_standard");
            for(int i=0;i<2;i++)installBench(watch.east(2+i),i==0?"trip_standard":"beam_phineas");
            delay=12;
        });
        run(()->{
            for(var pos:new BlockPos[]{bench,dock,knife}){
                var source=w.getCapability(Capabilities.EnergyStorage.BLOCK,pos.south().east(),Direction.DOWN);
                check(source!=null,"battery input");
                source.receiveEnergy(10000,false);
            }
            p.getInventory().setItem(9,Part.SUBSTRATE.stack());p.getInventory().setItem(10,new ItemStack(Items.REDSTONE,3));
            p.getInventory().setItem(11,new ItemStack(Items.GOLD_NUGGET,3));
            p.getInventory().setItem(12,new ItemStack(Items.SPRUCE_PLANKS,8));
            for(int i=0;i<Part.values().length;i++)p.getInventory().setItem(i+17,Part.values()[i].stack());
            p.getInventory().setItem(1,Part.SPANNER.stack());p.getInventory().setItem(2,Part.TESTER.stack());p.getInventory().setItem(3,Part.CUTTERS.stack());
            p.getInventory().setItem(4,kit("drill"));p.getInventory().setItem(5,kit("finder"));
            p.inventoryMenu.broadcastChanges();delay=18;
        });
        // A cell has a per-tick current limit. Supply enough for this batch.
        for(int i=0;i<26;i++)run(()->{
            for(var pos:new BlockPos[]{bench,dock,knife})w.getCapability(Capabilities.EnergyStorage.BLOCK,pos.south().east(),Direction.DOWN).receiveEnergy(8192,false);
            delay=1;
        });
        run(()->{
            above(bench);use(bench);
            check(p.containerMenu instanceof PlantMenu,"workbench opens");
            shot="ui-jigs";
        });
        run(()->{
            var m=(PlantMenu)p.containerMenu;
            check(m.clickMenuButton(p,PlantMenu.TEND),"load one of each");
            check(!m.clickMenuButton(p,1),"no jig substitution during work");delay=12;
        });
        run(()->{
            var m=(PlantMenu)p.containerMenu;
            check(m.current()>0 && m.current()<m.max(),"progress by debit "+m.current()+" rate "+m.rate());
            shot="ui-solder";
        });
        run(()->{
            w.getCapability(Capabilities.EnergyStorage.BLOCK,bench.south(),Direction.DOWN).receiveEnergy(8192,false);
            delay=22;
        });
        run(()->{
            var m=(PlantMenu)p.containerMenu;
            check(Part.BOARD.is(m.getSlot(3).getItem()) && m.getSlot(3).getItem().getCount()==3,"3 finished boards");
            var out=w.getCapability(Capabilities.ItemHandler.BLOCK,bench,Direction.DOWN);
            check(out!=null && out.extractItem(0,8,false).isEmpty(),"ports closed");
            check(m.clickMenuButton(p,PlantMenu.PORTS),"enable belts");
            check(out.extractItem(0,8,true).getCount()==3 && out.extractItem(0,8,false).getCount()==3
                && out.extractItem(0,8,false).isEmpty(),"only one output");
            check(m.clickMenuButton(p,1),"change jig");
            pass("jigs, FE accounting and permissioned output");
            above(dock);hand(ItemStack.EMPTY);use(dock);
            check(p.containerMenu instanceof PlantMenu,"dock opens");shot="ui-dock";
        });
        run(()->{p.closeContainer();hand(Part.PACK.stack());use(dock);delay=9;});
        photo("field-tools",72.96,75,61.76,71.34,75.61,66.43);
        run(()->{
            above(dock);use(dock);
            var pack=p.getMainHandItem();
            check(Part.PACK.is(pack),"take charged item");
            var fe=pack.getCapability(Capabilities.EnergyStorage.ITEM);
            check(fe!=null && fe.getEnergyStored()>0,"real FE in dock");
            fe.receiveEnergy(12000,false);amount=fe.getEnergyStored();
            p.getInventory().setItem(8,pack);hand(Part.SPANNER.stack());
            above(watch);use(watch);
            check(p.containerMenu instanceof FittingMenu,"wrench opens bay");
            var m=(FittingMenu)p.containerMenu;
            check(m.clickMenuButton(p,FittingMenu.INSERT+8),"pack fitted");
            check(m.clickMenuButton(p,FittingMenu.INSERT+12),"spent wall material");delay=10;
        });
        run(()->{
            var m=(FittingMenu)p.containerMenu;
            check(node(watch).lined() && m.paid() && m.using() && m.charge()<amount,"isolated field supply "+m.load()+" charge "+m.charge());
            shot="ui-bay";
        });
        run(()->{
            for(int i=0;i<=2;i++){
                var pos=wire.east(i);above(pos);use(pos);
                check(((FittingMenu)p.containerMenu).clickMenuButton(p,FittingMenu.INSERT+12),"insert wall "+i);
                p.closeContainer();
            }
            hand(ItemStack.EMPTY);
            pass("service bay, wall material and automatic fallback");
        });
        photo("field-recess",78.91,75,63.31,77.37,75.51,66.48);
        run(()->{
            above(watch);hand(Part.SPANNER.stack());use(watch);
            var m=(FittingMenu)p.containerMenu;
            check(m.clickMenuButton(p,FittingMenu.REMOVE_WALL) && !m.clickMenuButton(p,FittingMenu.REMOVE_WALL),"return wall once");
            check(m.clickMenuButton(p,FittingMenu.REMOVE_PACK) && !m.clickMenuButton(p,FittingMenu.REMOVE_PACK),"return pack once");
            above(knife);hand(original.copy());use(knife);
            check(p.containerMenu instanceof PlantMenu,"cutting station");shot="ui-paper";
        });
        run(()->{
            var m=(PlantMenu)p.containerMenu;
            p.getInventory().setItem(0,authored("Different",0));
            check(!m.clickMenuButton(p,PlantMenu.DESTROY),"changed author");
            p.getInventory().setItem(0,authored(p.getGameProfile().getName(),1));
            check(!m.clickMenuButton(p,PlantMenu.SELECT),"copy rejected");
            p.getInventory().setItem(0,original);
            check(m.clickMenuButton(p,PlantMenu.SELECT) && m.clickMenuButton(p,PlantMenu.DESTROY) && p.getMainHandItem().isEmpty(),"original consumed on explicit button");
            p.closeContainer();pass("only requested original shredded");
        });
    }
    void hand(ItemStack item) {
        p.getInventory().setItem(p.getInventory().selected,item);
        p.inventoryMenu.broadcastChanges();
    }
    ItemStack kit(String recipe) {
        return w.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("frostbases",recipe)).orElseThrow()
            .value().getResultItem(w.registryAccess()).copy();
    }
    void view(double x,double y,double z,double tx,double ty,double tz) {
        if (p.containerMenu!=p.inventoryMenu) p.closeContainer();
        double dx=tx-x,dz=tz-z,dy=ty-y-p.getEyeHeight();
        p.teleportTo(w,x,y,z,(float)Math.toDegrees(Math.atan2(-dx,dz)),
            (float)-Math.toDegrees(Math.atan2(dy,Math.hypot(dx,dz))));
    }
    void facing(BlockPos pos) {
        view(pos.getX()+.5,61,pos.getZ()-2.35,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5);
    }
    void use(BlockPos pos) {
        var hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0,0,-.5),Direction.NORTH,pos,false);
        p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
    }
    PowerMenu open(BlockPos pos) {
        facing(pos);
        // Vanilla suppresses the block's secondary use while sneaking with a pickaxe.
        hand(ItemStack.EMPTY);
        p.setShiftKeyDown(true);
        try {use(pos);} finally {p.setShiftKeyDown(false);}
        check(p.containerMenu instanceof PowerMenu, "cannot access " + pos + " from " + p.position());
        return (PowerMenu)p.containerMenu;
    }
    PowerNode node(BlockPos pos) {
        if (!(w.getBlockEntity(pos) instanceof PowerNode n)) throw new AssertionError("missing machine " + pos);
        return n;
    }
    private boolean lit(BlockPos pos) { return w.getBlockState(pos).getValue(BlockStateProperties.LIT); }
    void flip(BlockPos pos,int button) {
        var m=open(pos);
        check(m.stillValid(p) && m.clickMenuButton(p,button),"switch "+button+" "+pos);
        p.closeContainer();
    }
    void photo(String name,double x,double y,double z,double tx,double ty,double tz) {
        run(()->{view(x,y,z,tx,ty,tz); shot=name;});
    }
    private void faceplate(String name,BlockPos pos) {
        run(()->{
            var m=open(pos);
            System.out.printf("FROSTBASES PANEL %s %s local=%d supply=%d load=%d reserve=%d%n",
                name,m.state(),m.read(FLOW),m.read(MADE),m.read(USED),m.read(LEFT));
            shot="ui-"+name;
        });
    }
    private void key(int id) {
        run(()->{
            check(p.containerMenu instanceof AccessMenu m && m.clickMenuButton(p,id),"control "+id);
        });
    }
    private void digits(int... code) {
        for (int d : code) key(d);
        key(AccessMenu.APPLY);
    }
    private void doors() {
        BlockPos hatch=new BlockPos(68,61,113),lock=hatch.east(3),heavy=hatch.east(7),hidden=hatch.east(10),
            panel=hatch.east(12).above().north(), other=new BlockPos(96,61,116);
        run(()->{
            check(p.isCreative(),"lab");
            p.getAbilities().flying=true; p.onUpdateAbilities();
            view(72,62,107,73,62,113); delay=37;
        });
        for (int i=0;i<3;i++) {
            double x=50+i*18;
            photo("locks-"+SERIES[i],x+4.41,62.24,102.07,x+5.88,62.32,113.51);
        }
        photo("fortifications",64,67,108,64,62.27,124.4);
        photo("plates",87.2,62,114.55,87.6,62.26,124.4);
        run(()->{
            for (var pos:List.of(hatch,lock,heavy,hidden,panel)) pass(node(pos).type()+" "+node(pos).status()+" "+node(pos).localRate());
            check(node(lock).localRate()==1 && node(heavy).localRate()==3,"door power");
            facing(lock); hand(kit("pass")); use(lock.above());
            check(p.containerMenu instanceof AccessMenu,"manage upper leaf");
            shot="ui-permits";
        });
        key(AccessMenu.ISSUE);
        key(AccessMenu.SET);
        digits(1,2,3,4);
        digits(1,2,3,4);
        run(()->{
            check(p.getMainHandItem().has(net.minecraft.core.component.DataComponents.CUSTOM_DATA),"physical pass issued");
            check(((AccessMenu)p.containerMenu).read(AccessMenu.Dial.PROGRAMMED)==1,"code confirmed");
            p.closeContainer(); hand(ItemStack.EMPTY); facing(panel); use(panel);
            check(p.containerMenu instanceof AccessMenu m && m.names.size()==2,"console lists only two connected locks");
            shot="ui-remote";
        });
        key(AccessMenu.NEXT);
        key(AccessMenu.RELEASE);
        run(()->{
            check(GateBlock.open(w.getBlockState(heavy)) && GateBlock.open(w.getBlockState(heavy.west().above())),"remote multi-cell opening");
            view(75,61,108,75,62.2,113.5); shot="shutter-open";
        });
        run(()->{
            w.removeBlock(lock.below(),false); delay=28;
        });
        run(()->{
            check(!GateBlock.open(w.getBlockState(heavy)) && node(heavy).localRate()==0,"disconnected door closed");
            facing(lock); use(lock);
            check(!GateBlock.open(w.getBlockState(lock)),"owner outside cannot enter on power loss");
            view(71.5,61,114.37,71.5,62,113.4); use(lock);
            check(p.getZ()<113 && !GateBlock.open(w.getBlockState(lock)),"inside-only emergency exit");
            facing(hatch); use(hatch.above()); check(GateBlock.open(w.getBlockState(hatch)),"manual latch");
            facing(hidden); use(hidden); check(GateBlock.open(w.getBlockState(hidden)),"secret leaf");
            pass("pass, PIN, two wired doors, shared opening, loss of FE, internal handle, manual and concealed doors");
        });
        guestRelay(other);
    }
    private void guestRelay(BlockPos other) {
        run(()->{
            view(96.5,61,114.49,96.5,62,116);
            delay=20;
        });
        run(()->{
            pass("training lock "+node(other).status()+" "+node(other).localRate()+" FE/t");
            hand(kit("tuner")); use(other);
            check(p.containerMenu instanceof AccessMenu m && m.page()==AccessMenu.Page.KEYPAD,"public keypad");
            shot="ui-keypad";
        });
        key(AccessMenu.START);
        run(()->{
            check(p.containerMenu instanceof AccessMenu m && m.page()==AccessMenu.Page.RELAY,"game started");
            shot="ui-relay";
        });
    }

    private void playRelay() {
        run(()->{
            var m=(AccessMenu)p.containerMenu;
            var turns=new TrackCheck().play(m::track,m.read(AccessMenu.Dial.TURNS));
            steps.addFirst(()->{
                check(GateBlock.open(w.getBlockState(new BlockPos(96,61,116))) && p.containerMenu==p.inventoryMenu,
                    "timed relay opening");
                pass("visible path solved in "+turns.size()+" player actions, training module consumed");
                check(p.getMainHandItem().isEmpty(),"real module cost");
            });
            for (int i=turns.size()-1;i>=0;i--) {
                int control=AccessMenu.TURN+turns.get(i);
                steps.addFirst(()->{
                    check(m.clickMenuButton(p,control),"clockwise turn");
                    delay=1;
                });
            }
        });
    }
    static volatile boolean useHeld;
    private static int energy(ItemStack stack) {
        var tag=stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        return tag==null?0:tag.copyTag().getInt("charge");
    }
    private int reserveBefore,energyBefore;
    private void fieldTools() {
        BlockPos wall=new BlockPos(67,61,124),cell=new BlockPos(67,61,120);
        run(()->{
            p.setGameMode(GameType.SURVIVAL);
            facing(wall);
            hand(kit("wedge"));
            delay=12;
        });
        run(()->{
            var old=w.getBlockState(wall);
            use(wall);
            check(p.getMainHandItem().isEmpty() && w.getBlockState(wall).is(old.getBlock()) &&
                w.getBlockState(wall)!=old,"one splitter, one fracture");
            check(w.getBlockState(wall.east()).is(old.getBlock()),"neighbor survived");
            pass("concentrated damage to one section");
            facing(cell); hand(kit("drill")); delay=10;
        });
        run(()->{
            reserveBefore=node(cell).charge();
            useHeld=true; use(cell);
            check(p.isUsingItem(),"charging begins"); delay=50;
        });
        run(()->{
            useHeld=false; p.releaseUsingItem();
            int amount=energy(p.getMainHandItem());
            pass("battery transfer "+amount+" FE | spent "+(reserveBefore-node(cell).charge()));
            check(amount>=800 && reserveBefore-node(cell).charge()==amount,"drill energy conservation");
            energyBefore=amount;
            facing(wall); delay=15;
        });
        run(()->{
            useHeld=true; use(wall); check(p.isUsingItem(),"drill started"); delay=25;
        });
        run(()->{
            useHeld=false; p.releaseUsingItem();
            check(!w.isEmptyBlock(wall) && energy(p.getMainHandItem())<energyBefore,"spent FE on interrupted drilling");
            pass("interrupted drilling leaves target intact");
            facing(cell); delay=8;
        });
        run(()->{ useHeld=true; use(cell); delay=80; });
        run(()->{ useHeld=false; p.releaseUsingItem(); facing(wall); delay=10; });
        run(()->{ useHeld=true; use(wall); delay=166; });
        run(()->{
            useHeld=false; p.releaseUsingItem();
            check(w.isEmptyBlock(wall) && !w.isEmptyBlock(wall.east()),"bore only one damaged armour block");
            pass("limited bore with a real charged survival tool");
        });
    }

    private void moveTo(double x,double y,double z,double tx,double ty,double tz) {
        run(()->{
            view(x,y,z,tx,ty,tz);
            p.getAbilities().flying=true; p.onUpdateAbilities();
            delay=43;
        });
    }
    // The final bore must be started by the Minecraft client's normal held use key.
    // No direct call to useItemOn or injected progress during that step.
    void select(int slot) {
        p.getInventory().selected=slot;
        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(slot));
    }
    private void siege() {
        var wall=new BlockPos(69,62,124);
        run(()->select(0));
        moveTo(64,68,108,64,62.3,124.4);
        photo("materials",64,68,108,64,62.3,124.4);
        photo("early-wall",58.5,62.4,114.4,58.74,62.4,124.5);
        photo("late-wall",71.3,62.5,115.75,71.5,62.35,124.5);
        run(()->{
            view(69.54,61,120.75,69.5,62.5,124.5);
            p.setGameMode(GameType.SURVIVAL);
            select(3);
            delay=12;
        });
        run(()->{
            var intact=w.getBlockState(wall);
            check(p.getMainHandItem().getCount()==8,"wedge kit");
            use(wall);
            check(w.getBlockState(wall)!=intact && p.getMainHandItem().getCount()==7,"one wedge");
            shot="field-split";
        });
        run(()->{
            select(4);
            var damaged=w.getBlockState(wall);
            p.setShiftKeyDown(true);
            try { use(wall); } finally { p.setShiftKeyDown(false); }
            check(w.getBlockState(wall)!=damaged && p.getMainHandItem().getCount()==17,"iron repairs a face");
            pass("a survival player repaired a damaged plate for one ingot");
            select(2);
            delay=20;
        });
        run(()->{
            check(energy(p.getMainHandItem())==6000,"full starting drill");
            useHeld=true;
            delay=75;
        });
        run(()->{
            check(p.isUsingItem() && energy(p.getMainHandItem())<6000,"held client key started tool");
            shot="field-drill";
        });
        run(()->delay=150);
        run(()->{
            useHeld=false;
            pass("physical use input remaining "+energy(p.getMainHandItem())+" FE");
            check(w.isEmptyBlock(wall) && !w.isEmptyBlock(wall.east()) &&
                energy(p.getMainHandItem())==6000-215*8,"actual steel duration and FE cost");
            shot="field-hole";
        });
    }

    private void touch(BlockPos pos,Direction face,double x,double y,double z) {
        var hit = new BlockHitResult(Vec3.atLowerCornerOf(pos).add(x,y,z),face,pos,false);
        p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
    }

    private ItemStack onDepot(BlockPos depot) {
        try {
            var te=w.getBlockEntity(depot);
            return (ItemStack)te.getClass().getMethod("getHeldItem").invoke(te);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
    private void machinery() {
        var cell = new BlockPos(23,62,106);
        var tap = new BlockPos(25,63,106);
        var motor = tap.east();
        var press = motor.east(2);
        var table = press.below(2);
        int[] reserve={0};
        run(()->select(0));
        moveTo(26,61.37,100.63,25.9,62.63,106.34);
        photo("forge",26,61.32,100.3,25.87,62.72,106.4);
        photo("motor",24.55,62.83,103.07,26.14,63.36,106.44);
        run(()->{
            view(27.5,61,103.15,27.5,64.1,105.5);
            p.setGameMode(GameType.SURVIVAL);
            hand(ItemStack.EMPTY);
            var cover=new BlockPos(27,64,105);
            check(!w.getBlockState(cover).getValue(BlockStateProperties.OPEN),"hatch closed");
            touch(cover,Direction.DOWN,.5,0,.5);delay=68;
        });
        run(()->{
            var cover=new BlockPos(27,64,105);
            check(w.getBlockState(cover).getValue(BlockStateProperties.OPEN) &&
                !w.hasNeighborSignal(cover) && !w.getBlockState(cover).getValue(BlockStateProperties.POWERED),
                "contact fed back into its own hatch");
            check(w.hasNeighborSignal(press.west()) && lit(press.above()),"sustained clutch line, indicator");
            check(w.getBlockEntity(press).saveWithoutMetadata(w.registryAccess()).getFloat("Speed")==0,
                "clutch did not stop press");
            view(26.55,61.12,102.46,27.03,63.8,106.24);
            shot="maintenance";
        });
        run(()->{
            touch(new BlockPos(27,64,105),Direction.NORTH,.5,.5,.82);delay=36;
        });
        run(()->{
            check(!w.hasNeighborSignal(press.west()) && !lit(press.above()),"clutch released");
            pass("a real hatch held the Create clutch open beyond the alarm pulse without powering itself");
            var input=w.getCapability(Capabilities.EnergyStorage.BLOCK,motor,Direction.WEST);
            var me=w.getBlockEntity(motor).saveWithoutMetadata(w.registryAccess());
            var tag=w.getBlockEntity(press).saveWithoutMetadata(w.registryAccess());
            pass("buffer "+node(tap).charge()+" export "+node(tap).localRate()+" reserve "+node(cell).localRate()+
                " motor "+me.getLong("energy")+" speed "+me.getFloat("aSpeed")+" press "+tag.getFloat("Speed")+
                " FE port "+(input==null?"absent":input.getEnergyStored()));
            check(node(tap).outbound() && node(cell).charge()<75000 && input!=null && tag.getFloat("Speed")!=0,"motor engaged through physical outlet");
            reserve[0]=node(cell).charge();
            view(28.49,61,103.96,28.5,61.5,106.57);
            p.setGameMode(GameType.SURVIVAL);
            hand(new ItemStack(Items.IRON_INGOT));
            touch(table,Direction.UP,.5,.8125,.5);
            check(p.getMainHandItem().isEmpty() && onDepot(table).is(Items.IRON_INGOT),"one real blank on depot");
            delay=12;
        });
        run(()->{shot="pressing";});
        run(()->{delay=95;});
        run(()->{
            var product=onDepot(table);
            pass("output "+product+" charge drawn "+(reserve[0]-node(cell).charge()));
            check(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(product.getItem()).toString().equals("create:iron_sheet") &&
                product.getCount()==1,"press made exactly one plate");
            shot="plate";
        });
        run(()->{
            view(24.31,61,104.98,25.35,63.51,106.31);
            hand(new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:wrench"))));
            touch(tap,Direction.WEST,0,.49,.48);
            delay=8;
        });
        run(()->{
            check(node(tap).outbound(), "cannot use the wrench through the dynamo");
            // Stand by the free west side. The dynamo blocks the previous line of sight.
            view(23.79,61,107.49,25.2,63.51,106.34);
            delay=4;
        });
        run(()->{
            touch(tap,Direction.WEST,0,.49,.48);
            delay=9;
        });
        run(()->{
            pass("mode out="+node(tap).outbound()+" delta="+node(cell).localRate()+" tool="+p.getMainHandItem());
            check(!node(tap).outbound() && node(cell).localRate()==0,"Create wrench switches direction");
            hand(new ItemStack(Items.COPPER_INGOT));
            touch(tap,Direction.WEST,0,.5,.5);
            delay=12;
        });
        run(()->{
            check(node(tap).outbound() && p.getMainHandItem().getCount()==1,"copper selector restores export");
            p.setGameMode(GameType.CREATIVE);
            select(0);
            hand(ItemStack.EMPTY);
            pass("FE from a FrostBases reserve powers a native motor and press, reversible using either tool");
        });
    }

    private void styles() {
        var same=new BlockPos(116,61,79);
        var button=new BlockPos(126,62,92);
        run(()->{select(0); p.setGameMode(GameType.CREATIVE);});
        moveTo(126.47,61.24,90.34,126.53,62.59,92.34);
        photo("inator",126.81,61.04,90.28,126.47,62.55,92.33);
        run(()->{
            touch(button,Direction.NORTH,.21,.74,.0625);
            check(node(button).charge()==0 && !node(button).moving(),"prop does not engage dynamo");
            delay=34;
        });
        run(()->{shot="flag";});
        run(()->{
            check(node(button).charge()==0 && !w.hasNeighborSignal(button) && p.containerMenu==p.inventoryMenu,
                "no actual destructive effect, power or menu");
            pass("pressed the small red button on the dynamo");
        });
        photo("buttons",132.5,61,88.19,132.5,62.67,92.96);
        moveTo(126,62.3,96,126,62.4,79);
        for (int i=0;i<6;i++) {
            double x=116.5+i*4;
            photo("look-"+i,x-.67,61.03,82.79,x,62.18,79.48);
        }
        run(()->{
            for (int i=0;i<6;i++) {
                var point=same.east(i*4);
                check(node(point).series()==EquipmentSeries.DESPICABLE && node(point).localRate()==1 &&
                    GateBlock.skin(w.getBlockState(point))==i && GateBlock.skin(w.getBlockState(point.above()))==i,
                    "same lock, casing "+i);
            }
            view(116.5,61,82.1,116.5,62,79.6);
            hand(new ItemStack(Items.BRUSH));
            touch(same.above(),Direction.SOUTH,.5,.5,.6875);
            check(GateBlock.skin(w.getBlockState(same))==1 && GateBlock.skin(w.getBlockState(same.above()))==1,"brush upper");
            hand(ItemStack.EMPTY);
            p.setShiftKeyDown(true);
            try {touch(same,Direction.SOUTH,.5,.59,.6875);} finally {p.setShiftKeyDown(false);}
            check(p.containerMenu instanceof AccessMenu,"owner controls");
            shot="ui-finish";
        });
        key(AccessMenu.FACADE);
        run(()->{
            p.closeContainer();
            touch(same,Direction.SOUTH,.5,.53,.6875);
            check(GateBlock.open(w.getBlockState(same)) && GateBlock.skin(w.getBlockState(same))==2,"swapped finish opens");
            view(115.91,61.21,83.37,115.9,62.18,79.73);
            shot="slide";
        });
        run(()->pass("all six finishes at identical load, brush upper section, owner menu and lateral travel"));
        moveTo(74.5,61,109.8,75,62.1,113);
        var large = new BlockPos(75,61,113);
        run(()->{
            hand(new ItemStack(Items.BRUSH));use(large.west().above());
            for (var b:List.of(large,large.west(),large.above(),large.west().above()))
                check(GateBlock.skin(w.getBlockState(b))==1,"4 cells restyled");
            hand(ItemStack.EMPTY);use(large);
            check(GateBlock.open(w.getBlockState(large)),"double door");
            view(75,61.29,108.28,75,62,113.5);shot="double-slide";
        });
        secret();
    }
    // Exercise Minecraft's actual crosshair, use binding, packet and server checks.
    // In particular, none of the parked targets below is in the origin cell.
    private void click(int after) {
        run(()->{tap=true; delay=after;});
    }
    private void look(double x,double y,double z,double tx,double ty,double tz) {
        run(()->{view(x,y,z,tx,ty,tz); delay=8;});
    }
    static volatile net.minecraft.nbt.CompoundTag reading=new net.minecraft.nbt.CompoundTag();
    private void viewCheck(int wanted,boolean picture) {
        var t=reading;
        int w0=t.getInt("width");
        System.out.println("FROSTBASES OPTICS "+t.getInt("source")+" "+t.getString("video")+" "+w0+" "+t.getString("name")+" "+t.getInt("angle")+"°");
        check(wanted==0 || t.getInt("source")==wanted,"unexpected source");
        check(!t.contains("x")&&!t.contains("y")&&!t.contains("z")&&!t.contains("entity")&&!t.contains("uuid"),"video leaks");
        check(picture ? w0>0 && t.getByteArray("rgb").length==w0*w0*9/8 && t.getInt("seq")>0 : !t.contains("rgb"),"frame content");
    }
    private void optics(){
        var desk=new BlockPos(125,62,50);
        var pivot=new BlockPos(121,63,48);
        var roof=new BlockPos(130,64,49);
        run(()->{select(0);hand(ItemStack.EMPTY);p.setGameMode(GameType.SURVIVAL);
            view(125.5,61,47.73,125.5,62.52,50.35);delay=46;});
        run(()->{
            for(var pos:List.of(pivot,roof,desk))
                check(node(pos).face()==PowerNode.Face.LIVE,"camera unavailable "+pos);
            use(desk);check(p.containerMenu instanceof StationMenu,"monitor");
            delay=21;
        });
        run(()->{
            viewCheck(1,true);check(reading.getBoolean("pivot"),"pivot is first");
            shot="ui-cam";
        });
        run(()->{
            check(p.containerMenu.clickMenuButton(p,StationMenu.RIGHT),"steer");
            delay=15;
        });
        run(()->{
            viewCheck(1,true);check(reading.getInt("angle")==15,"pivot turns");
            check(p.containerMenu.clickMenuButton(p,StationMenu.DRIVE),"start patrol");
            delay=12;
        });
        run(()->{
            viewCheck(1,true);
            check(reading.getInt("drive")==1 && reading.getInt("angle")>15,"motor sweeps");
            check(p.containerMenu.clickMenuButton(p,StationMenu.DRIVE),"follow two contacts");
            var lid=pivot.south(2);
            w.setBlockAndUpdate(lid,w.getBlockState(lid).setValue(BlockStateProperties.OPEN,true));
            delay=26;
        });
        run(()->{
            viewCheck(1,true);
            check(reading.getInt("drive")==2 && reading.getInt("angle")==60,"right contact");
            shot="ui-follow";
        });
        run(()->{
            var lid=pivot.north(2);
            w.setBlockAndUpdate(lid,w.getBlockState(lid).setValue(BlockStateProperties.OPEN,true));delay=28;
        });
        run(()->{
            viewCheck(1,true);
            check(reading.getInt("angle")==0,"two active contacts centre the lens");
            var lid=pivot.south(2);
            w.setBlockAndUpdate(lid,w.getBlockState(lid).setValue(BlockStateProperties.OPEN,false));delay=27;
        });
        run(()->{
            viewCheck(1,true);
            check(reading.getInt("angle")==-60,"left held contact");
            var lid=pivot.north(2);
            w.setBlockAndUpdate(lid,w.getBlockState(lid).setValue(BlockStateProperties.OPEN,false));delay=27;
        });
        run(()->{
            viewCheck(1,true);
            check(reading.getInt("angle")==0,"motor returns to centre");
            check(p.containerMenu.clickMenuButton(p,StationMenu.LEFT),"manual override");delay=14;
        });
        run(new Runnable(){
            int wait;
            public void run(){
                var saved=node(pivot).saveWithoutMetadata(w.registryAccess()).getCompound("post");
                check(saved.getInt("drive")==0 && saved.getInt("angle")==3,"manual movement held on server");
                if(reading.getInt("angle")==-15 && reading.getInt("drive")==0)return;
                check(++wait<=12,"manual frame delayed over three seconds");
                steps.addFirst(this);delay=4;
            }
        });
        run(()->{
            check(reading.getInt("angle")==-15 && reading.getInt("drive")==0,"manual override holds");
            check(p.containerMenu.clickMenuButton(p,StationMenu.ON_CALL),"follow alarm switch");
            delay=12;
        });
        run(()->{
            check(reading.getBoolean("incoming"),"call mode not delivered");
            check(!p.containerMenu.clickMenuButton(p,StationMenu.LEFT),"steered during automatic hand-off");
            var door=new BlockPos(130,61,50);
            var state=w.getBlockState(door);
            ((net.minecraft.world.level.block.DoorBlock)state.getBlock()).setOpen(null,w,state,door,true);
            delay=19;
        });
        run(()->{
            viewCheck(2,true);
            check(reading.contains("callAge") && reading.getString("name").equals("Крыльцо"),"signal joined to incorrect lens");
            check(node(new BlockPos(131,62,51)).moving(),"silent mechanical bell");
            check(w.noCollision(new net.minecraft.world.phys.AABB(130.2,61,49.94,130.8,62.8,51.98)),"doorway obstructed");
            pass("a named contact calls the live porch lens with a clear path through the door");
            shot="ui-call";
        });
        run(()->{
            check(reading.getInt("keys")==2 && "У ворот".equals(reading.getString("card0")),"named bank");
            check(p.containerMenu.clickMenuButton(p,StationMenu.CARD),"physical channel key exits automatic selection");
            delay=19;
        });
        run(()->{
            viewCheck(1,true);
            check(!reading.getBoolean("incoming") && !reading.contains("callAge"),"manual channel is sticky");
            check(p.containerMenu.clickMenuButton(p,StationMenu.NEXT),"change camera");
            delay=17;
        });
        run(()->{
            viewCheck(2,true);
            check(!p.containerMenu.clickMenuButton(p,StationMenu.LEFT),"fixed camera steered");
            shot="ui-roof";
            p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.PAPER,3));
        });
        run(()->{
            for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)
                w.setBlockAndUpdate(roof.north().offset(i,j,0),net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState());
            delay=22;
        });
        run(()->{
            viewCheck(2,false);
            check(reading.getString("video").contains("перекрыт"),"view must be blocked");
            check(!p.containerMenu.clickMenuButton(p,StationMenu.PRINT) && p.getOffhandItem().getCount()==3,"printed blocked feed");
            delay=5;
        });
        run(()->{
            check(p.containerMenu.clickMenuButton(p,StationMenu.NEXT),"return");
            delay=18;
        });
        run(()->{
            viewCheck(1,true);
            check(p.containerMenu.clickMenuButton(p,StationMenu.PRINT) && p.getOffhandItem().getCount()==2,"first sheet");
            delay=66;
        });
        run(()->{
            check(p.containerMenu.clickMenuButton(p,StationMenu.PRINT) && p.getOffhandItem().getCount()==1,"second sheet");
            delay=66;
        });
        run(()->{
            check(p.containerMenu.clickMenuButton(p,StationMenu.PRINT) && !p.getOffhandItem().is(Items.PAPER),"last offhand sheet");
            var out=p.getOffhandItem().getItem();
            p.getInventory().setItem(35,p.getOffhandItem().split(1));
            p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.PAPER,2));
            check(p.getInventory().countItem(out)==3,"three physical frames");
            delay=68;
        });
        run(()->{
            check(!reading.getBoolean("paper") && reading.getString("sheet").startsWith("Через ") &&
                !p.containerMenu.clickMenuButton(p,StationMenu.PRINT) && p.getOffhandItem().getCount()==2,"paper quota");
            pass("covered lens, physical sheet debit and per-maker print limit");
            w.removeBlock(pivot.west().below(),false);delay=27;
        });
        run(()->{
            viewCheck(0,false);
            check(!p.containerMenu.clickMenuButton(p,StationMenu.RIGHT),"lost camera cannot steer");
            p.closeContainer();
            pass("two live feeds, sweep, follow contacts, override, fixed lens, opaque obstruction, broken local branch and expiry");
        });
        run(()->{
            var off=pivot.south(2);
            w.setBlockAndUpdate(pivot.west().below(),w.getBlockState(new BlockPos(121,61,47)));
            w.setBlockAndUpdate(off,w.getBlockState(off).setValue(BlockStateProperties.OPEN,true));
            hand(new ItemStack(Items.COPPER_INGOT));delay=10;
        });
        photo("periscope",125.28,61.42,48.37,121.26,63.13,48.48);
    }

    static volatile FieldPing ping;
    private void air(){
        p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
    }
    private void tune(){
        p.setShiftKeyDown(true);try {air();} finally{p.setShiftKeyDown(false);}
        delay=8;
    }
    private void listen(){
        ping=null;useHeld=true;air();
        check(p.isUsingItem(),"receiver must enter hold");
        delay=33;
    }
    private void listenEnd(boolean active){
        useHeld=false;p.releaseUsingItem();
        System.out.println("FROSTBASES RECEIVER "+ping);
        check(ping!=null && (ping.bars()>0)==active,"bad reception "+ping);
        delay=8;
    }
    private static int charge(ItemStack s){
        var d=s.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        return d==null?0:d.copyTag().getInt("fe");
    }
    private void shear(){
        p.setShiftKeyDown(true);
        var e=new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem(p,InteractionHand.MAIN_HAND);
        try {net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(e);}
        finally {p.setShiftKeyDown(false);}
        check(e.isCanceled(),"mark intercept");
    }
    private void wireless(){
        var bank=new BlockPos(121,61,50);
        var glass=new BlockPos(128,63,50);
        var coil=new BlockPos(127,63,48);
        var driver=new BlockPos(123,63,50);
        var target=new BlockPos(130,61,50);
        var tracker=new ItemStack[3];
        run(()->{
            select(0);p.setGameMode(GameType.SURVIVAL);
            hand(kit("finder"));p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
            facing(bank);delay=31;
        });
        run(()->{
            check(node(driver).face()==PowerNode.Face.LIVE,"transmitter");
            air();check(!p.isUsingItem(),"empty receiver");
            useHeld=true;use(bank);check(p.isUsingItem(),"charge at bank");delay=54;
        });
        run(()->{
            useHeld=false;p.releaseUsingItem();
            tracker[0]=p.getMainHandItem();
            check(charge(tracker[0])>=550,"charge amount "+charge(tracker[0]));
            hand(kit("moth_standard"));facing(coil);delay=9;
        });
        run(()->{
            // Fit a post into the cone, not immediately under the detector's blind side.
            w.setBlockAndUpdate(coil.south(),net.minecraft.world.level.block.Blocks.SPRUCE_PLANKS.defaultBlockState());
            use(coil.south());
            check(node(coil).front()==Direction.NORTH,"orientation");
            hand(tracker[0]);delay=11;
        });
        run(()->{
            energyBefore=charge(tracker[0]);use(coil);delay=11;
        });
        run(()->{
            check(charge(tracker[0])==energyBefore-400,"debit for limited operation");
            check((node(glass).dial()&8)!=0 && node(coil).moving(),"optics lost");
            check(node(new BlockPos(121,62,47)).face()==PowerNode.Face.LIVE,"light beam intact");
            pass("portable charge, local interference spares independent beam");
            view(127.76,61,46.94,127.55,63.4,48.94);delay=10;
        });
        run(()->{shot="coil";});
        run(()->{hand(new ItemStack(Items.SHEARS));use(coil);delay=10;});
        run(()->{
            check((node(glass).dial()&8)==0 && !node(coil).moving(),"sheared");
            // Only the moving target band should fire after the tester steps aside.
            hand(ItemStack.EMPTY);use(coil);delay=8;
        });
        run(()->{
            check((node(coil).dial()>>7&15)==1,"lure mode");
            hand(tracker[0]);use(coil);
            view(121.71,61,43.24,127.65,63.2,49.6);delay=112;
        });
        run(()->{
            System.out.println("FROSTBASES LURE "+node(coil).dial()+" eye "+node(glass).dial()+" FE "+charge(tracker[0]));
            check(node(glass).moving(),"genuine decoy pulse");
            pass("defender can disarm and lure can stimulate a second watch");
            listen();
        });
        run(()->{shot="field-scan";});
        run(()->listenEnd(true));
        run(this::tune);
        run(this::listen);
        run(()->{shot="field-radio";});
        run(()->{listenEnd(true);check(ping.sector()==-1,"no wireless bearing");});
        run(()->{
            tracker[0]=p.getMainHandItem();
            facing(coil);hand(new ItemStack(Items.SHEARS));delay=6;
        });
        run(()->{
            use(coil);
            p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.PAPER,3));
            hand(kit("mark"));air();check(!p.getMainHandItem().isEmpty(),"tagged stack");
            p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.DIAMOND_PICKAXE));
            air();check(p.getMainHandItem().isEmpty(),"tag consumed once");
            tracker[1]=p.getOffhandItem();
            hand(tracker[0]);delay=15;
        });
        run(()->{
            p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
            p.getInventory().setItem(22,tracker[1]);tune();
        });
        run(this::listen);
        run(()->{listenEnd(true);check(ping.sector()==8,"local gear");});
        run(()->{
            var at=new BlockPos(130,61,44);
            w.setBlockAndUpdate(at,net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState());
            ((Container)w.getBlockEntity(at)).setItem(0,p.getInventory().removeItemNoUpdate(22));delay=3;
        });
        run(this::listen);
        run(()->listenEnd(false));
        run(()->{
            var shelf=(Container)w.getBlockEntity(new BlockPos(130,61,44));
            var item=new net.minecraft.world.entity.item.ItemEntity(w,130.3,61,46.7,shelf.removeItemNoUpdate(0));
            item.setDeltaMovement(Vec3.ZERO);w.addFreshEntity(item);delay=5;
        });
        run(this::listen);
        run(()->{shot="field-target";});
        run(()->{listenEnd(true);check(ping.sector()<8,"loose bearing");});
        run(()->{
            var it=w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,p.getBoundingBox().inflate(9),i->i.getItem().is(Items.DIAMOND_PICKAXE));
            check(it.size()==1,"one physical object");
            var drop=it.getFirst();p.setItemInHand(InteractionHand.OFF_HAND,drop.getItem());drop.discard();
            tracker[0]=p.getMainHandItem();hand(new ItemStack(Items.SHEARS));shear();
            check(p.getOffhandItem().is(Items.DIAMOND_PICKAXE) && !p.getOffhandItem().has(net.minecraft.core.component.DataComponents.CUSTOM_DATA),"only beacon removed");
            for(int i=0;i<36;i++)if(p.getInventory().getItem(i).is(kit("mark").getItem())){
                tracker[2]=p.getInventory().removeItemNoUpdate(i);break;
            }
            check(tracker[2]!=null,"lure recovered");
            p.setItemInHand(InteractionHand.OFF_HAND,tracker[2]);hand(tracker[0]);delay=10;
        });
        run(this::listen);
        run(()->{listenEnd(true);hand(new ItemStack(Items.SHEARS));shear();hand(tracker[0]);});
        run(this::listen);
        run(()->{listenEnd(false);pass("one receiver frequency through inventory, container, drop, decoy and disposal");});
    }

    private void logic(){
        var logic=new BlockPos(145,62,51);
        var left=logic.west();
        var right=logic.east();
        var light=new BlockPos(142,62,49);
        var breaker=new BlockPos(141,62,46);
        var high=new BlockPos(142,63,46);
        var low=high.below();
        var gun=new BlockPos(156,62,51);
        var loop=new BlockPos(151,61,46);
        var dummy=new net.minecraft.world.entity.decoration.ArmorStand[2];
        run(()->{
            select(0);p.setGameMode(GameType.SURVIVAL);
            hand(ItemStack.EMPTY);view(143.37,61,48.72,144.5,62.52,51.49);delay=76;
        });
        run(()->{
            System.out.println("FROSTBASES SPUR "+node(breaker).contacts()+" "+lit(high)+" "+lit(low)+" reserve "+node(breaker.south()).dial()+" "+node(breaker.south()).face()+" "+node(breaker.west()).charge());
            check((node(breaker).contacts()&2)==0 && !lit(high) && lit(low),"low reserve must shed top, retain right");
            use(left);delay=5;
        });
        run(()->{check(!lit(light),"single input lit AND");view(146.7,61,48.23,146.5,62.5,51.5);delay=7;});
        run(()->{use(right);delay=16;});
        run(()->{
            System.out.println("FROSTBASES LOGIC "+node(logic).dial()+" front "+w.getSignal(logic,Direction.SOUTH)+" rear "+w.getSignal(logic,Direction.NORTH)+" wire "+w.getBlockState(logic.north())+" lamp "+lit(light));
            check(lit(light) && node(logic).moving() && w.getSignal(logic,Direction.SOUTH)==15 && w.getSignal(logic,Direction.NORTH)==0,"two levers and vanilla lamp");
            pass("programmable AND to real redstone and top breaker while side lamp remains live");
        });
        photo("logic",145.45,62.04,46.18,144.68,62.09,50.25);
        run(()->{
            view(146.35,61,50.22,145.55,62.58,51.21);delay=6;
        });
        run(()->{
            p.setShiftKeyDown(true);try {use(logic);}finally{p.setShiftKeyDown(false);}
            check(p.containerMenu instanceof StationMenu,"relay menu");delay=6;
        });
        run(()->{check(p.containerMenu.clickMenuButton(p,StationMenu.MODE),"OR");delay=5;});
        run(()->{check(p.containerMenu.clickMenuButton(p,StationMenu.MODE),"TIMER");delay=6;});
        run(()->{check(p.containerMenu.clickMenuButton(p,StationMenu.DELAY),"duration");shot="ui-logic";});
        run(()->{
            p.closeContainer();view(156.5,61,46.6,156.4,62.5,51.23);
            delay=12;
        });
        run(()->{
            check(node(gun).face()==PowerNode.Face.LIVE,"sentinel idle");
            view(155.12,61,44.76,156.4,62.4,50.9);
            dummy[0]=new net.minecraft.world.entity.decoration.ArmorStand(w,156.5,61,47.55);
            w.addFreshEntity(dummy[0]);delay=10;
        });
        run(()->{
            check(node(gun).moving() && (node(gun).dial()>>23&63)==4,"telegraph "+node(gun).dial());
            w.setBlockAndUpdate(new BlockPos(156,62,49),net.minecraft.world.level.block.Blocks.SPRUCE_PLANKS.defaultBlockState());
            delay=32;
        });
        run(()->{
            check(!node(gun).moving() && (node(gun).dial()>>23&63)==4,"cover cancels without spending");
            w.removeBlock(new BlockPos(156,62,49),false);delay=7;
        });
        photo("sentry",155.33,61.27,48.67,156.5,62.55,51.25);
        run(()->{delay=37;});
        run(()->{
            check((node(gun).dial()>>23&63)==3,"only one shot");
            dummy[0].discard();hand(new ItemStack(Items.SNOWBALL));use(gun);delay=9;
        });
        run(()->{
            check(p.getMainHandItem().isEmpty() && (node(gun).dial()>>23&63)==4,"manual magazine");
            w.removeBlock(gun.below(),false);delay=8;
        });
        run(()->{
            check(node(gun).face()==PowerNode.Face.DARK,"unpowered turret");
            pass("aim, blocked ray, finite shot, visible recoil, reload, local outage");
            view(150.31,61,45,151.53,61.1,46.63);delay=5;
        });
        run(()->{
            dummy[1]=new net.minecraft.world.entity.decoration.ArmorStand(w,151.51,61.24,46.51);
            w.addFreshEntity(dummy[1]);delay=14;
        });
        run(()->{
            check((node(loop).dial()>>23&63)==1 && node(loop).localRate()==0,"single loop");
            shot="snare";
        });
        run(()->{
            dummy[1].discard();hand(new ItemStack(Items.STRING,2));use(loop);delay=9;
        });
        run(()->{
            check((node(loop).dial()>>23&63)==3 && p.getMainHandItem().isEmpty(),"load two real strings");
            hand(new ItemStack(Items.SHEARS));use(loop);delay=7;
        });
        run(()->{
            check((node(loop).dial()&1)==0 && (node(loop).dial()>>23&63)==2,"snare disarmed by shears");
            pass("mechanical plate actually tensioned, triggered, reloaded and cut");
        });
    }

    private static BlockPos yard(int dx,int y,int z){return new BlockPos(144+dx,y,z);}
    private static final BlockPos HOME=yard(3,61,17), SAFE_BOX=yard(6,61,17), FUSE=yard(5,61,12);
    void prefab(String name){
        check(Set.of("common","finishing","tools").contains(name),"only known fixture functions");
        var server=w.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withEntity(p).withSuppressedOutput(),
            "function playground:"+name);
    }
    // Place real wall blocks via the same mounting tray used in survival.
    private void dress(BlockPos pos,String mat){
        var n=node(pos);
        check(!n.lined() && n.type().embedded(),"wrong housing "+pos);
        var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(mat));
        hand(Part.SPANNER.stack());
        p.getInventory().setItem(12,new ItemStack(item));
        for(var d:List.of(n.front(),Direction.NORTH,Direction.SOUTH,Direction.WEST,Direction.EAST,Direction.UP,Direction.DOWN)){
            var eye=Vec3.atCenterOf(pos).relative(d,1.08);
            p.setPos(eye.x,eye.y-p.getEyeHeight(),eye.z);
            var hit=new BlockHitResult(Vec3.atCenterOf(pos).relative(d,.32),d,pos,false);
            p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
            if(p.containerMenu instanceof FittingMenu m){
                m.clickMenuButton(p,FittingMenu.INSERT+12);
                p.closeContainer();
            }
            if(n.lined())break;
        }
        check(n.lined() && n.cover().lower().getBlock().asItem()==item && p.getInventory().getItem(12).isEmpty(),"mount "+pos+" "+mat);
        hand(ItemStack.EMPTY);
    }
    private void campBlock(String line){
        var fields=line.split(" ");
        var pos=new BlockPos(Integer.parseInt(fields[0]),Integer.parseInt(fields[1]),Integer.parseInt(fields[2]));
        check(Math.abs(pos.getX()-144)<=9 && pos.getZ()>=8 && pos.getZ()<=22 && pos.getY()>=61 && pos.getY()<=69,"model footprint");
        var face=Direction.byName(fields[3]);
        String name=fields[4];
        var stack=name.charAt(0)=='@'?kit(name.substring(1)):
            new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(name)));
        if(name.equals("@battery_standard"))
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                stack,t->t.putInt("remaining_fe",411000));
        check(stack.getItem() instanceof BlockItem && w.isEmptyBlock(pos),"missing site "+line+" "+w.getBlockState(pos));
        var block=((BlockItem)stack.getItem()).getBlock();
        for(var dir:List.of(Direction.DOWN,Direction.WEST,Direction.EAST,Direction.SOUTH,Direction.NORTH)){
            var anchor=pos.relative(dir);
            if(name.equals("@horn_standard") && dir!=face.getOpposite())continue;
            if(w.isEmptyBlock(anchor))continue;
            Direction side=dir.getOpposite();
            var stance=pos.relative(face.getAxis().isVertical()?Direction.NORTH:face,2);
            p.setPos(stance.getX()+.5,pos.getY(),stance.getZ()+.5);
            p.setYRot(face.getOpposite().toYRot());
            p.setShiftKeyDown(true);
            p.getInventory().setItem(p.getInventory().selected,stack);
            try{
                var hit=new BlockHitResult(Vec3.atCenterOf(anchor).relative(side,.5),side,anchor,false);
                var result=p.gameMode.useItemOn(p,w,stack,InteractionHand.MAIN_HAND,hit);
                check(result.consumesAction() && w.getBlockState(pos).is(block),"place "+line+" got "+w.getBlockState(pos));
                if(w.getBlockEntity(pos) instanceof PowerNode n && n.type()!=PowerType.CABLE)
                    check(n.front()==face,"orientation "+line+" got "+n.front());
            }finally{p.setShiftKeyDown(false);}
            if(w.getBlockEntity(pos) instanceof PowerNode device){
                int y=pos.getY(),z=pos.getZ();
                if(device.type()==PowerType.CABLE || device.type()==PowerType.TRIP)
                    dress(pos,y>=65 || y==61 && z==10?"polished_deepslate":z==10?"polished_tuff":z==12?"deepslate_bricks":"oxidized_cut_copper");
            }
            return;
        }
        throw new AssertionError("no foundation "+line);
    }
    float rpm(BlockPos at){
        var be=w.getBlockEntity(at);check(be!=null,"missing drive "+at+" "+w.getBlockState(at));
        try{return ((Number)be.getClass().getMethod("getSpeed").invoke(be)).floatValue();}
        catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
    }
    private BlockPos houseHorn(){
        var inside=yard(-3,63,11);
        return w.getBlockEntity(inside) instanceof PowerNode n && n.type()==PowerType.HORN?inside:yard(-3,63,9);
    }
    private void camp(){
        List<String> plan;
        try{plan=Files.readAllLines(save.resolve("shelter.plan"));}
        catch(java.io.IOException e){throw new AssertionError(e);}
        check(plan.size()>=300 && plan.size()<900,"bounded bunker plan");
        run(()->{
            p.setGameMode(GameType.SURVIVAL);
            select(0);p.getInventory().clearContent();
            view(144.5,61,0,144.5,62,15);delay=100;
        });
        run(()->{
            var drops=w.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS);
            boolean restore=drops.get();
            // The prefabricated floor is installed above temporary block supports.
            try{drops.set(false,w.getServer());prefab("common");}
            finally{drops.set(restore,w.getServer());}
            delay=64;
        });
        run(()->{
            check(node(yard(13,61,8)).type()==PowerType.SLUICE,"common annex installed");
            var furnace=yard(18,62,-7);
            view(162.5,62,-5.7,162.5,62,-6.5);
            hand(new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:blaze_burner"))));
            p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(furnace.below()).add(0,.5,0),Direction.UP,furnace.below(),false));
            check(p.getMainHandItem().isEmpty() && !w.isEmptyBlock(furnace),"burner installed");
            check(node(HOME.below()).type()==PowerType.CABLE,"emergency lead");
            check(node(yard(18,61,12)).type()==PowerType.CABLE,"latch signal lead under the lab interlock");
            facing(HOME);hand(kit("core_phineas"));
            var hit=new BlockHitResult(Vec3.atCenterOf(HOME.below()).add(0,.5,0),Direction.UP,HOME.below(),false);
            p.setShiftKeyDown(true);
            try{p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);}finally{p.setShiftKeyDown(false);}
            hand(ItemStack.EMPTY);use(HOME);Scenario.click(p,"Закрепить");p.closeContainer();delay=9;
        });
        run(()->{
            facing(SAFE_BOX);hand(kit("vault_despicable"));
            var hit=new BlockHitResult(Vec3.atCenterOf(SAFE_BOX.below()).add(0,.5,0),Direction.UP,SAFE_BOX.below(),false);
            p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
            hand(ItemStack.EMPTY);use(SAFE_BOX);
            Scenario.click(p,"Проверить дверцы");
            check(p.containerMenu==p.inventoryMenu && w.getBlockEntity(SAFE_BOX) instanceof Node trial &&
                !trial.open() && !RaidPolicy.permits(p,SAFE_BOX,RaidPolicy.Action.WITHDRAW),
                "dry stroke did not bind the lock, open a ledger or grant access");
            use(SAFE_BOX);Scenario.click(p,"Закрепить");p.closeContainer();
            check(RaidPolicy.permits(p,SAFE_BOX,RaidPolicy.Action.WITHDRAW),"home registered");
        });
        run(()->{
            hand(new ItemStack(Items.DIAMOND,3));use(SAFE_BOX);Scenario.click(p,"Вложить");
            var menu=(Panel)p.containerMenu;
            var first=menu.view().lines().getFirst().icon();
            check(first.is(Items.DIAMOND) && first.getCount()==3 && p.getMainHandItem().isEmpty(),"safe deposit");p.closeContainer();
            hand(ItemStack.EMPTY);
        });
        for(int start=0;start<plan.size();start+=44){
            int from=start;
            run(()->{
                for(int i=from;i<Math.min(from+44,plan.size());i++)campBlock(plan.get(i));
                p.setHealth(p.getMaxHealth());
                hand(ItemStack.EMPTY);view(144,61,0,144,63,12);delay=2;
            });
        }
        run(()->{
            var drops=w.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOBLOCKDROPS);
            boolean restore=drops.get();
            try{drops.set(false,w.getServer());prefab("finishing");}
            finally{drops.set(restore,w.getServer());}
            delay=40;
        });
        run(()->{
            var press=yard(15,64,-8);var mixer=yard(18,65,-7);
            System.out.println("FROSTBASES MACHINE "+node(yard(12,64,-8)).localRate()+" FE to New Age, press "+rpm(press)+" mixer "+rpm(mixer));
            check(Math.abs(rpm(press))>=16 && Math.abs(rpm(mixer))>=32,"actual craft drive");
            select(0);radioUnit(yard(-14,62,2),11);delay=10;
        });
        run(()->{
            var m=(FittingMenu)p.containerMenu;
            check(m.using() && m.reception(),"road sensor "+m.air());
            p.closeContainer();radioUnit(yard(-13,63,2),12);delay=12;
        });
        run(()->{
            var m=(FittingMenu)p.containerMenu;
            check(m.using() && m.reception(),"road lens "+m.air());
            p.closeContainer();
            var bin=yard(-27,61,11);facing(bin);
            var barrel=(net.minecraft.world.Container)w.getBlockEntity(bin);
            check(barrel!=null && barrel.getItem(8).isEmpty(),"shop equipment");
            hand(kit("mark"));p.getInventory().setItem(12,new ItemStack(Items.SPYGLASS));air();
            rx(ReceiverMenu.SELECT+12);rx(ReceiverMenu.FIT);
            check(p.getMainHandItem().isEmpty() && p.getInventory().getItem(12).has(net.minecraft.core.component.DataComponents.CUSTOM_DATA),"tagged spyglass");
            barrel.setItem(8,p.getInventory().removeItemNoUpdate(12));
            var spare=kit("finder");
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                spare,t->{t.putInt("fe",1600);t.putInt("capacity",1600);});
            barrel.setItem(2,spare);barrel.setChanged();
            check(barrel.getItem(8).is(Items.SPYGLASS) && p.getOffhandItem().isEmpty(),"only one trade item");
            var market=yard(5,61,1);
            facing(market);
            var counter=(net.minecraft.world.Container)w.getBlockEntity(market);
            check(counter.getItem(9).isEmpty(),"reserved shelf");
            hand(kit("mark"));p.getInventory().setItem(12,new ItemStack(Items.IRON_AXE));air();
            rx(ReceiverMenu.SELECT+12);rx(ReceiverMenu.FIT);
            check(p.getMainHandItem().isEmpty() && p.getInventory().getItem(12).has(net.minecraft.core.component.DataComponents.CUSTOM_DATA),"documented second mark");
            counter.setItem(9,p.getInventory().removeItemNoUpdate(12));counter.setChanged();
            check(counter.getItem(9).is(Items.IRON_AXE) && counter.getItem(9).getCount()==1,"only one real axe");
            var sandbox=(net.minecraft.world.Container)w.getBlockEntity(yard(-13,61,8));
            int i=0;
            for(String part:List.of("crank","cable","lamp","meter","cell","bell","trip","lock","pass",
                "beam","patrol","horn","escape","diffuser","viewer","lens","generator","battery")){
                var box=kit(part.equals("pass")?"pass":part+"_standard");
                if(part.equals("cable"))box.setCount(24);
                sandbox.setItem(i++,box);
            }
            for(ItemStack item:List.of(new ItemStack(Items.SPRUCE_DOOR),new ItemStack(Items.AMETHYST_BLOCK),
                kit("resin_dose"),new ItemStack(Items.REDSTONE,8),
                Part.CUTTERS.stack(),new ItemStack(Items.CHARCOAL,16),
                new ItemStack(Items.SPRUCE_PLANKS,8),new ItemStack(Items.STONE_BRICKS,8),Part.SPANNER.stack()))
                sandbox.setItem(i++,item);
            sandbox.setChanged();
            for(int x:new int[]{11,13,16,18,21,23}){
                check(w.getBlockEntity(yard(x,61,37)) instanceof net.minecraft.world.Container crate &&
                    !crate.getItem(0).isEmpty() && !crate.getItem(12).isEmpty(),"work bay "+x);
            }
            check(w.getBlockState(yard(14,60,49)).is(Blocks.WAXED_CUT_COPPER) && w.isEmptyBlock(yard(15,62,49)),
                "work bay has a usable opening");
            view(159.7,61,47.41,163.1,62.93,37.28);delay=31;
        });
        run(()->{shot="materials";});
        photo("foundation",168.46,61,42.23,156.71,62.21,48.45);
        run(()->{
            check(node(yard(23,62,45)).cameraMount()==Direction.SOUTH,"wall camera support");
            check(node(yard(26,61,45)).cameraMount()==Direction.DOWN,"floor camera support");
            check(node(yard(29,63,45)).cameraMount()==Direction.UP,"ceiling camera support");
        });
        photo("camera-mounts",170.5,61,40.5,170.5,62.8,45.5);
        run(()->{
            check(!node(yard(11,61,46)).lined() && node(yard(12,61,46)).lined() &&
                node(yard(13,61,46)).lined() && node(yard(14,61,46)).lined() &&
                node(yard(14,61,46)).cover().lower().getBlock().asItem()==kit("steel").getItem() &&
                lit(yard(15,61,46)),"four live cable samples with real steel casing");
        });
        photo("cable-armor",156.5,61,43.8,156.5,61.65,46.6);

        new AisleTrial(this).install();
        new StreetTrial(this).prep();
        run(()->{
            prefab("tools");select(0);delay=52;
        });
        run(()->{
            for(var pos:List.of(FUSE,yard(-6,61,14),yard(0,61,10),yard(0,61,14),yard(13,61,8),
                yard(19,62,7),yard(-23,62,14),yard(-25,62,14),yard(-24,62,4),yard(-20,63,2),yard(17,64,12),yard(15,62,9),yard(15,62,10),yard(18,61,3))){
                var n=node(pos);
                System.out.println("FROSTBASES SITE "+n.type()+" "+n.face()+" "+n.status()+" "+n.dial());
                check(n.type().station()?(n.dial()&2)!=0:n.face()==PowerNode.Face.LIVE,"feed "+pos+" "+n.type());
            }
            check(p.getMainHandItem().isEmpty() && p.getInventory().getItem(8).is(Items.WRITTEN_BOOK),"hand and guide");
            check(w.getBlockState(yard(9,61,6)).is(net.minecraft.world.level.block.Blocks.WARPED_DOOR),"water gate");
            check((node(yard(21,62,9)).dial()&ControlFace.TAP_OPEN)!=0,"open potion feed");
            for(var pt:List.of(yard(-6,67,12),yard(-24,61,17),yard(20,67,4))){
                var solar=node(pt);
                System.out.println("FROSTBASES SOLAR "+pt+" "+solar.status()+" "+solar.localRate());
                check(solar.type()==PowerType.SOLAR && solar.status()!=PowerNode.State.COVERED,"roof panel clear");
            }
            check(node(yard(12,61,9)).type()==PowerType.CISTERN && node(yard(11,61,9)).type()==PowerType.BOOSTER,"pump and reserve");
            check(w.hasNeighborSignal(yard(24,63,-7)) && ((net.minecraft.world.Container)w.getBlockEntity(yard(24,61,-7))).isEmpty(),"workshop waiting for a player");
            check(p.getInventory().getItem(8).get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT).pages().size()>=57,"bound guide");
            pass("real heated mixer and press drive, remote road camera and watch, separate powered shelters and survivor's claim and safe");
            shot="arrival";
        });
    }


    private void dial(){
        var relay=yard(18,61,3);
        run(()->{
            view(162.5,61,.38,162.5,61.44,3.26);select(0);delay=48;
        });
        run(()->{
            p.setShiftKeyDown(true);
            try{use(relay);}finally{p.setShiftKeyDown(false);}
            check(p.containerMenu instanceof StationMenu,"at workshop dial");
            delay=12;
        });
        run(()->{
            check(reading.getInt("function")==5 && reading.getInt("dialLine")==7,"hold mode, isolated line");
            shot="ui-dial";
        });
        run(()->{
            check((node(relay).dial()>>7&15)==5,"browsing did not change mode");
            shot="ui-strands";
        });
        run(()->{
            check(reading.getInt("dialLine")==7 && reading.getByteArray("dialPeers").length==32 &&
                reading.getByteArray("dialPeers")[0]>3,"meter keeps channels separate");
            shot="ui-longer";
        });
        run(()->{
            check(reading.getInt("range")==5 && reading.getInt("dialLine")==7 && reading.getInt("function")==5,
                "time only, no channel change");
            pass("mode preview and line selection cancelled. Direct selection applied only to the 5 second delay");
            p.closeContainer();delay=8;
        });
        run(()->{
            check(node(relay).lined(),"porch relay fitted");
            select(1);use(relay);
            check(p.containerMenu instanceof FittingMenu m && m.paid() && m.clickMenuButton(p,FittingMenu.REMOVE_WALL),"wrench returns frame");
            p.closeContainer();delay=14;
        });
        run(()->{check(!node(relay).lined(),"removed trim");shot="porch-wires";});
        run(()->{
            check(p.getInventory().countItem(Items.WAXED_CUT_COPPER)==1,"one recovered part");
            use(relay);var bay=(FittingMenu)p.containerMenu;
            for(int i=0;i<36;i++)if(p.getInventory().getItem(i).is(Items.WAXED_CUT_COPPER)){
                check(bay.clickMenuButton(p,FittingMenu.INSERT+i),"fit replacement");break;
            }
            p.closeContainer();select(0);delay=15;
        });
        run(()->{
            check(node(relay).lined() && (node(relay).dial()>>7&15)==5 &&
                p.getInventory().countItem(Items.WAXED_CUT_COPPER)==0 && p.getOffhandItem().isEmpty(),
                "refit preserves relay mode, timer and material");
            shot="porch-closed";
            pass("a working switch can be serviced without taking down the porch");
        });
        run(()->{w.setDayTime(17000);delay=28;});
        for(var at:List.of(yard(-3,61,17),yard(21,61,12))){
            boolean first=at.getZ()==17;
            run(()->{
                view(at.getX()+.51,61,at.getZ()-1.8,at.getX()+.5,61.65,at.getZ()+.41);
                select(0);delay=10;
            });
            run(()->{
                p.setShiftKeyDown(true);
                try{use(at);}finally{p.setShiftKeyDown(false);}
                check(p.containerMenu instanceof PowerMenu && ((PowerMenu)p.containerMenu).type.engine(),"actual engine at home "+at);
                var meter=(PowerMenu)p.containerMenu;
                check(meter.read(TOTAL)>0 && meter.read(USED)>0 && meter.read(BALANCE)<0,"reserve and loads on motor "+at);
                check(meter.slots.size()==37 && meter.getSlot(30).getItem().is(Items.COAL),"real fuel in backpack");
                meter.clicked(30,1,ClickType.PICKUP,p);
                meter.clicked(0,1,ClickType.PICKUP,p);
                meter.clicked(30,0,ClickType.PICKUP,p);
                check(meter.getCarried().isEmpty() && meter.getSlot(0).getItem().getCount()==1,"one coal");
                check(meter.clickMenuButton(p,0),"motor switch");delay=18;
            });
            run(()->{
                var meter=(PowerMenu)p.containerMenu;
                System.out.println("FROSTBASES MOTOR "+at+" delivered="+meter.read(FLOW)+" used="+meter.read(USED)+
                    " reserve="+meter.read(BALANCE)+" battery="+meter.read(TOTAL));
                check(node(at).localRate()>0 && meter.read(MADE)>0 && meter.read(USED)>0 && meter.read(BALANCE)>0 &&
                    !meter.getSlot(0).hasItem(),"real consumers and charge on one coal "+at);
                if(first)shot="ui-motor";
                else shot="ui-combustion";
            });
            run(()->{
                var meter=(PowerMenu)p.containerMenu;
                check(meter.clickMenuButton(p,0),"switch off");delay=10;
            });
            run(()->{
                var meter=(PowerMenu)p.containerMenu;
                check(meter.read(BALANCE)<0 && meter.read(USED)>0 && meter.read(DEFICIT)==0,"uninterrupted reserve "+at);
                p.closeContainer();pass("actual generator and automatic fallback "+at);
            });
        }
        // Build the first page with only the parts taken from the courtyard.
        var table=yard(-13,61,8);var dynamo=yard(-12,61,6);var lead=dynamo.west();
        run(()->{select(0);facing(table);use(table);delay=6;});
        run(()->{
            check(!p.isCreative() && p.containerMenu instanceof ChestMenu && p.getMainHandItem().isEmpty(),"workbench barrel");
            var bin=p.containerMenu;
            for(int i=0;i<3;i++){
                check(bin.getSlot(i).getItem().getItem() instanceof PowerKit,"public starter set");
                bin.clicked(i,i,ClickType.SWAP,p);
            }
            p.closeContainer();facing(dynamo);delay=10;
        });
        run(()->{
            touch(dynamo.below(),Direction.UP,.5,1,.5);
            check(node(dynamo).type()==PowerType.CRANK && p.getMainHandItem().isEmpty(),"dynamo from barrel");
            select(1);facing(lead);delay=5;
        });
        run(()->{
            touch(lead.below(),Direction.UP,.5,1,.5);
            check(node(lead).type()==PowerType.CABLE,"wire from barrel");
            select(2);delay=5;
        });
        run(()->{
            touch(lead,Direction.UP,.5,1,.5);
            check(node(lead.above()).type()==PowerType.LAMP && node(lead.above()).front()==Direction.UP,"lamp on the wire");
            select(0);facing(dynamo);delay=12;
        });
        for(int i=0;i<24;i++)run(()->{use(dynamo);delay=3;});
        run(()->{
            check(w.getBlockState(lead.above()).getValue(BlockStateProperties.LIT),"light from one real hand crank");
            view(132.54,61,3.8,131.94,61.97,6.52);shot="first-light";
            pass("started with the actual barrel, hand crank lit the lamp on top of a single wire");
        });
        run(()->{
            // The camera is asynchronous; current charge can run out while
            // the screenshot is written. LIT was checked at shutter time.
            facing(lead.above());delay=6;
        });
        run(()->{
            check(node(lead.above()).armed() && p.getMainHandItem().isEmpty(),"empty hand at lamp");
            use(lead.above());delay=9;
        });
        run(()->{
            check(!node(lead.above()).armed(),"lamp switched off before extending circuit");facing(dynamo);delay=7;
        });
        // Compare the three lamp side inserts from the same height and source.
        for(int i=0;i<40;i++)run(()->{use(dynamo);delay=3;});
        run(()->{
            for(int i=1;i<=2;i++){
                var spot=lead.west(i);select(1);facing(spot);
                touch(spot.below(),Direction.UP,.5,1,.5);
                select(0);fitLight(spot,Direction.UP,i==1?"despicable":"phineas");
            }
            // A lamp recipe outputs two fixtures. Put the spare away before
            // using a bare hand on the existing switch.
            var spare=p.getInventory().removeItemNoUpdate(0);
            if(!spare.isEmpty())check(p.getInventory().add(24,spare),"spare lamp into backpack");
            p.inventoryMenu.broadcastChanges();select(0);facing(lead.above());delay=10;
        });
        run(()->{
            check(!node(lead.above()).armed() && p.getMainHandItem().isEmpty(),"lamp switch reachable");
            use(lead.above());delay=8;
        });
        run(()->{
            check(node(lead.above()).armed(),"lamp switched on again");
            view(130.85,61,2.52,130.9,62.24,6.45);delay=9;
        });
        run(()->{
            for(int i=0;i<3;i++)check(w.getBlockState(lead.west(i).above()).getValue(BlockStateProperties.LIT),"three lamps, same power "+i+" "+node(lead.west(i).above()).status());
            shot="side-light";
        });
    }

    // Start from the released survival inventory and the contents of the
    // demo barrels. No creative shaft, invisible energy supply or /give.
    private void lifeline(){
        var cell=yard(-6,61,19);var watch=yard(-6,61,14);var cam=yard(0,63,19);
        var valve=yard(13,61,8);var plate=valve.south();var inside=valve.north(2);
        run(()->{select(0);w.setDayTime(17000);facing(HOME);delay=183;});
        run(()->{use(HOME);delay=10;});
        run(()->{
            var m=(Panel)p.containerMenu;
            check(m.charge()==4800 && m.standby()==0,"armed emergency bus "+m.charge()+"/"+m.standby());
            shot="ui-reserve";
        });
        run(()->{
            p.closeContainer();var meter=open(cell);
            check(meter.read(BALANCE)<0 && meter.clickMenuButton(p,0),"disconnect main bank "+meter.read(BALANCE));
            p.closeContainer();delay=9;
        });
        run(()->{facing(HOME);use(HOME);delay=12;});
        run(()->{
            var m=(Panel)p.containerMenu;
            check(m.standby()>0 && m.charge()<4800 && (node(watch).dial()&2)!=0 && (node(cam).dial()&2)==0 &&
                (node(FUSE).dial()&2)==0,"essential service only "+m.standby()+" / "+m.charge()+" / "+
                node(watch).dial()+"/"+node(cam).dial()+"/"+node(FUSE).dial());
            var port=w.getCapability(Capabilities.EnergyStorage.BLOCK,HOME,Direction.NORTH);
            check(port!=null && !port.canExtract() && port.extractEnergy(100,false)==0,"private emergency output");
            shot="ui-core-emergency";
        });
        run(()->{delay=515;});
        run(()->{
            check((node(watch).dial()&2)==0 && RaidPolicy.permits(p,SAFE_BOX,RaidPolicy.Action.WITHDRAW) &&
                ((Panel)p.containerMenu).charge()<3,"no energy but still owner "+((Panel)p.containerMenu).charge());
            p.closeContainer();var m=open(cell);
            check(m.clickMenuButton(p,0),"restore main bank");
            p.closeContainer();delay=50;
        });
        run(()->{facing(HOME);use(HOME);delay=9;});
        run(()->{
            var m=(Panel)p.containerMenu;
            check(m.charge()>0 && m.standby()==0 && (node(FUSE).dial()&2)!=0,"recover after blackout");
            pass("a registered core runs essentials only through its underside, charge exhausted, access preserved, recharged");
            p.closeContainer();w.setDayTime(1800);
            view(157.43,61,10.73,157.5,61.12,9.52);use(plate);delay=49;
        });
        run(()->{
            check(!w.getFluidState(inside).isEmpty() && w.getFluidState(inside.above(2)).isEmpty(),"in-flight valve");
            view(157.5,61,6.53,157.38,61.48,8.07);select(3);delay=4;
        });
        run(()->{
            var at=Vec3.atLowerCornerOf(valve).add(1-ControlFace.WHEEL_X/16,ControlFace.WHEEL_Y/16,.07);
            var hit=w.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(),at,
                net.minecraft.world.level.ClipContext.Block.OUTLINE,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
            check(hit.getBlockPos().equals(valve) && hit.getDirection()==Direction.NORTH &&
                ControlFace.pick(node(valve),p.getEyePosition(),hit)!=null,"reachable front wheel from wet side "+hit);
            p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
            delay=89;
        });
        run(()->{
            check(p.getMainHandItem().getDamageValue()==1 && !w.getFluidState(inside).isEmpty() &&
                w.getFluidState(inside.above(2)).isEmpty(),"cut at front stops pump only "+p.getMainHandItem().getDamageValue());
            view(157.5,61,11.08,157.5,61.71,8.99);delay=8;
        });
        run(()->{touch(valve,Direction.SOUTH,.5,.71,.99);delay=75;});
        run(()->{
            check(w.getFluidState(inside).isEmpty() && (node(valve).dial()&1)==0 &&
                p.getMainHandItem().getDamageValue()==2,"pressure release from the rear");
            pass("front cutters stop an active pump but leave water in place, rear relief drains with power off");
        });
    }
    private void mill(){
        var press=yard(15,62,-8);var mixer=yard(18,63,-7);
        var bench=yard(24,63,-7);var stop=yard(23,63,-7);var dock=yard(28,62,-8);
        var output=bench.below(2);
        var items=net.minecraft.core.registries.BuiltInRegistries.ITEM;
        var brass=items.get(ResourceLocation.parse("create:brass_ingot"));
        var parts=new ItemStack[]{ItemStack.EMPTY};
        run(()->{
            check(!p.isCreative() && p.getInventory().getItem(8).is(Items.WRITTEN_BOOK),"start with the player");
            view(164.04,61,.03,163.6,63.26,-7.12);delay=31;
        });
        photo("mill",162.13,61,.95,161.99,63.69,-8.54);
        photo("shaft",156.42,62,-4.89,159.54,64.03,-8.17);
        photo("feed-line",170.32,61,-2.61,168.61,62.94,-7.23);
        run(()->{
            check(Math.abs(rpm(press.above(2)))==16 && Math.abs(rpm(mixer.above(2)))==32,"load real motor on reload");
            var bin=(net.minecraft.world.Container)w.getBlockEntity(yard(13,62,-8));
            var hot=(net.minecraft.world.Container)w.getBlockEntity(yard(20,62,-7));
            for(var pos:new BlockPos[]{press,mixer}){
                var port=w.getCapability(Capabilities.ItemHandler.BLOCK,pos,Direction.UP);
                check(port!=null,"real Create bowl");
                int input=pos.equals(press)?3:2;
                for(int slot=0;slot<input;slot++){
                    var rest=(pos.equals(press)?bin:hot).removeItem(slot,1);
                    check(!rest.isEmpty(),"starter stock "+slot);
                    for(int i=0;i<port.getSlots() && !rest.isEmpty();i++)rest=port.insertItem(i,rest,false);
                    check(rest.isEmpty(),"material rejected");
                }
            }
            view(167.5,61,-4.48,167.52,63.33,-6.47);
            check(w.hasNeighborSignal(bench),"production hold");
            use(stop);delay=17;
        });
        run(()->{
            check(!w.hasNeighborSignal(bench),"starter disengaged");
            view(168.87,61,-4.35,168.46,63.45,-6.51);delay=7;
            shot="field-soldering";
        });
        run(()->{
            select(4);
            view(172.76,61,-5.58,172.5,62.58,-7.48);
            touch(dock,Direction.SOUTH,.5,.5,.96);
            check(p.getMainHandItem().isEmpty(),"radio goes into the demo dock");
            select(0);delay=120;
        });
        run(()->{
            check(node(dock).displayedTool()==3,"seated receiver");
            parts[0]=takeFromBasin(press,Part.SUBSTRATE.item());
            check(parts[0].getCount()==2,"pressed real samples "+parts[0]);
            check(takeFromBasin(mixer,brass).isEmpty(),"no unheated brass");
            pass("a real New Age motor drove a Create press and left the cold batch untouched");
            view(173.43,61,-5.41,172.21,62.38,-7.66);shot="dock-and-drive";
        });
        run(()->{
            select(4);use(dock);
            check(p.getMainHandItem().is(kit("finder").getItem()),"same type of tool back");
            select(0);
            var hot=(net.minecraft.world.Container)w.getBlockEntity(yard(20,62,-7));
            view(162.94,62,-4.87,162.48,62.47,-6.15);
            hand(hot.removeItem(2,1));touch(mixer.below(),Direction.SOUTH,.53,.42,.99);
            check(p.getMainHandItem().isEmpty(),"coal accepted");
            delay=40;
        });
        photo("hot-brass",160.37,62,-5.11,161.95,63.79,-7.23);
        run(()->{
            var result=(net.minecraft.world.Container)w.getBlockEntity(output);
            check(result.countItem(Part.BOARD.item())==6,"two actual orders "+result.getItem(0));
            view(168.5,61,-4.55,168.41,63.52,-6.13);use(bench);delay=8;
        });
        run(()->{
            check(p.containerMenu instanceof PlantMenu b && b.empty() && b.automated(),"clean chute-fed assembly");
            labButton(PlantMenu.PORTS);
            p.closeContainer();hand(parts[0]);touch(bench,Direction.SOUTH,.5,.5,.98);
            check(p.getMainHandItem().getCount()==1,"feed one item");
            p.getInventory().setItem(22,p.getInventory().removeItemNoUpdate(0));delay=8;
        });
        for(int i=1;i<=2;i++){
            int slot=i;
            run(()->{
                var bin=(net.minecraft.world.Container)w.getBlockEntity(yard(25,63,-7));
                hand(bin.removeItem(slot,1));touch(bench,Direction.SOUTH,.5,.5,.98);
                check(p.getMainHandItem().isEmpty(),"manual feed "+slot);delay=9;
            });
        }
        run(()->{delay=95;});
        run(()->{
            var warm=takeFromBasin(mixer,brass);
            check(warm.getCount()==2,"one brass batch "+warm);
            check(node(bench).displayedTool()==8,"only a ready tray is visible "+node(bench).displayedTool());
            view(168.45,61,-4.5,168.44,63.24,-6.14);shot="field-tray";
        });
        run(()->{
            touch(bench,Direction.SOUTH,.5,.22,1);
            check(p.getMainHandItem().is(Part.BOARD.item()) && p.getMainHandItem().getCount()==3,"withdraw finished lot");
            check(!RaidPolicy.held(w,bench),"workbench remains local");
            pass("heated brass at speed, six automatic boards and three more fed and collected by hand");
        });
        var eye=yard(-14,62,2);
        run(()->{
            p.getInventory().setItem(24,p.getInventory().removeItemNoUpdate(0));
            view(130.52,61,.03,130.5,62.24,2.54);delay=10;
            shot="field-pilot";
        });
        run(()->{
            check((node(eye).dial()&1)!=0,"armed on return");
            touch(eye,Direction.NORTH,.5,.61,.44);
            check(p.containerMenu instanceof StationMenu,"use the housing");delay=9;
        });
        run(()->{
            check((node(eye).dial()&1)!=0,"opening settings did not unarm");p.closeContainer();
            touch(eye,Direction.NORTH,.5,.28,.44);delay=9;
        });
        run(()->{
            check((node(eye).dial()&1)==0 && p.containerMenu==p.inventoryMenu,"pilot cuts only the sensor");
            touch(eye,Direction.NORTH,.5,.28,.44);delay=14;
        });
        run(()->{
            check((node(eye).dial()&(1<<27))!=0,"radio and coverage back after local stop");
            pass("a click on the housing opens the controls, the physical pilot disengages and restores a remote watch");
        });
        var camera=yard(-13,63,2);
        run(()->{
            touch(eye,Direction.NORTH,.5,.61,.44);delay=10;
        });
        run(()->{
            check(reading.getString("plate").equals("Дорога") && reading.getString("rf").contains("связь"),"read original plate");
            shot="ui-place-name";
        });
        run(()->{shot="ui-placed";delay=10;});
        run(()->{
            check(reading.getString("plate").equals("Тропа") && reading.getInt("dialLine")==6,"handwritten label, same channel "+reading);
            p.closeContainer();facing(camera);use(camera);delay=12;
        });
        run(()->{
            check(reading.getString("match0").equals("Тропа"),"reachable detector offered to the linked lens "+reading);
            shot="ui-copy-zone";
        });
        run(()->{shot="ui-finished-zone";delay=10;});
        run(()->{
            check(reading.getString("plate").equals("Тропа") && reading.getInt("routes")==1,"plate committed on both, one live pair");
            p.closeContainer();
            pass("a handwritten private zone on the remote detector, reused from the camera tray");
        });
    }

    private void probeTrial(){
        var cable=yard(3,60,19);
        var next=cable.east();
        run(()->{
            for(var pt:List.of(cable,next)){
                check(node(pt.below()).type()==PowerType.CABLE,"actual buried gallery");
                check(node(pt).type()==PowerType.CABLE && node(pt).lined(),"accessible lined inspection tile");
            }
            view(146.5,61,18.3,147.5,60.9,19.5);
            hand(Part.CUTTERS.stack());delay=20;
        });
        run(()->{
            touch(cable,Direction.UP,.92,1,.5);delay=12;
        });
        run(()->{
            check(w.getBlockState(cable).toString().contains("sleeve=true"),"cut the east joint via top face edge");
            hand(Part.TESTER.stack());delay=8;
        });
        run(()->{
            touch(cable,Direction.UP,.5,1,.5);delay=20;
        });
        run(()->{
            shot="field-probe-broken";pass("lined floor east-edge cut");
        });
        run(()->{
            hand(Part.CUTTERS.stack());delay=12;
        });
        run(()->{
            touch(cable,Direction.UP,.92,1,.5);delay=14;
        });
        run(()->{
            check(w.getBlockState(cable).toString().contains("sleeve=false"),"join the same edge again");
            hand(Part.TESTER.stack());delay=48;
        });
        run(()->{touch(cable,Direction.UP,.5,1,.5);delay=18;});
        run(()->{shot="field-probe-restored";});
        run(()->{hand(ItemStack.EMPTY);delay=15;});
        run(()->{shot="field-probe-dismissed";pass("same joint reconnected and tester removed");});
    }

    private void visit(){
        var plate=yard(13,61,9);var valve=yard(13,61,8);var inside=yard(13,61,6);
        var patrol=yard(19,62,7);var viewer=yard(19,62,5);var lock=yard(17,61,12);
        var beam=yard(15,62,9);var stop=yard(18,62,12);var horn=yard(16,63,15);var mist=yard(15,62,10);
        var shelf=yard(-23,61,9);
        run(()->{
            check(!p.isCreative() && p.getInventory().getItem(8).is(Items.WRITTEN_BOOK),"test the actual survival start");
            view(144,61,-2.35,144.1,63.43,12.4);delay=46;
        });
        run(()->{shot="field-home";});
        run(()->{select(8);p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);shot="guide";});
        run(()->{
            select(0);var gate=yard(0,61,10);facing(gate);use(gate);
            check(GateBlock.open(w.getBlockState(gate)),"bunker opens from reserve");
            delay=12;
        });
        run(()->{
            check((node(houseHorn()).dial()&4)==0,"owner opens airlock without sounding exterior horn");
            pass("battery-fed airlock, owner-safe opening contact");
            view(144.7,61,6.2,144,62.38,11);shot="airlock";
        });
        run(()->{
            var gate=yard(0,61,14);facing(gate);use(gate);
            check(GateBlock.open(w.getBlockState(gate)),"inner door");delay=11;
        });
        photo("inside-home",143.62,61,14.68,141,61.89,17.74);
        photo("core-safe",146.17,61,13.93,149.11,61.92,17.33);
        run(()->{
            view(149.62,61,15.46,150.5,61.66,17.5);hand(ItemStack.EMPTY);use(SAFE_BOX);
            check(p.containerMenu instanceof Panel && RaidPolicy.permits(p,SAFE_BOX,RaidPolicy.Action.WITHDRAW),"safe on reload");
            p.closeContainer();
        });
        photo("laboratory",159.37,61,-1.45,162.9,63.13,8.52);
        var shop=yard(17,61,3);var relay=yard(18,61,3);
        run(()->{
            check(!w.getBlockState(shop).getValue(net.minecraft.world.level.block.DoorBlock.OPEN),"shop initially shut");
            view(162.5,61,2.48,161.5,61.93,3.41);delay=10;
        });
        run(()->{
            check((node(relay).dial()&4)!=0 && w.getBlockState(shop).getValue(net.minecraft.world.level.block.DoorBlock.OPEN),
                "real front plate, relay and sliding door");
            view(161.91,61,.38,161.8,62.12,3.57);delay=21;
        });
        run(()->{
            check(w.getBlockState(shop).getValue(net.minecraft.world.level.block.DoorBlock.OPEN),"door holds after stepping off");
            shot="porch";delay=55;
        });
        run(()->{
            check(!w.getBlockState(shop).getValue(net.minecraft.world.level.block.DoorBlock.OPEN),"shop closes by itself");
            view(162.5,61,4.52,161.5,61.78,3.62);delay=9;
        });
        run(()->{
            check(w.getBlockState(shop).getValue(net.minecraft.world.level.block.DoorBlock.OPEN),"inside plate for exit");
            pass("Create public door held open in both directions via extended redstone pulse");
        });
        photo("aisle",161.3,61,4.48,159.42,61.89,10.36);
        var flask=yard(21,62,9);var reservoir=flask.above(2);var wheel=reservoir.east();
        run(()->{
            var bin=(net.minecraft.world.Container)w.getBlockEntity(yard(23,62,9));
            check(bin!=null && bin.getItem(3).is(Items.POTION),"slowness supplied in barrel "+bin);
            hand(bin.removeItemNoUpdate(3));bin.setChanged();
            view(165.95,62,7.37,165.48,64.4,9.56);
            touch(reservoir,Direction.NORTH,.54,.35,.08);delay=14;
        });
        run(()->{
            check(p.getMainHandItem().is(Items.GLASS_BOTTLE) || p.getMainHandItem().isEmpty(),"Create drain took potion "+p.getMainHandItem());
            hand(ItemStack.EMPTY);
            view(165.98,62,7.28,166.46,64.47,9.27);
        });
        for(int i=0;i<24;i++)run(()->{touch(wheel,Direction.NORTH,.47,.39,.17);delay=4;});
        run(()->{
            var tank=w.getCapability(Capabilities.FluidHandler.BLOCK,reservoir,Direction.DOWN);
            int left=tank==null?-1:tank.getFluidInTank(0).getAmount(),stock=node(flask).dial()>>23;
            System.out.println("FROSTBASES LAB potion="+left+" mix="+stock);
            check(left==0 && stock==3,"hand crank fed three doses from one potion");
            pass("a single potion from the lab barrel fed the working hand crank and pump");
            view(164.46,62,7.16,166.15,64.04,9.46);shot="pipebench";
        });
        // The fluid-transfer scenario used to end at the charge meter.
        // Reproduce the actual player's next action and look for the effect.
        run(()->{
            view(165.5,62,7.45,165.5,62.5,9.1);
            hand(ItemStack.EMPTY);p.setShiftKeyDown(true);
            try{use(flask);}finally{p.setShiftKeyDown(false);}
            check(p.containerMenu instanceof StationMenu,"open frost flask");
            labButton(StationMenu.SWITCH);delay=8;
        });
        run(()->{
            labButton(StationMenu.PUFF);p.closeContainer();
            view(165.5,62,7.65,165.5,62.5,9.1);delay=44;
        });
        run(()->{
            check(node(flask).dial()>>23==2 && p.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN),
                "frost after real potion and manual release; charges="+(node(flask).dial()>>23)+" pos="+p.position());
            shot="frost-contact";pass("the owner feels the frost after transferring a real potion");
            delay=12;
        });
        run(()->{
            view(157.5,61,10.93,157.5,61.71,8.99);touch(valve,Direction.SOUTH,.5,.71,.99);delay=14;
        });
        run(()->{
            check(p.containerMenu instanceof StationMenu && reading.getInt("boosters")==1 &&
                reading.getInt("cisterns")==2 && reading.getInt("reserve")==72,"one gallery including branch "+reading);
            labButton(StationMenu.ROOM);delay=10;
        });
        run(()->{
            check(reading.getInt("measure")==60 && reading.getInt("peak")==16 && reading.getInt("seconds")==4 && !reading.getBoolean("flood"),"dry return wheel opens the housing, full-pressure estimate "+reading);
            shot="ui-manifold";
        });
        run(()->{
            p.closeContainer();
            view(157.43,61,10.73,157.5,61.12,9.52);
            use(plate);delay=53;
        });
        run(()->{
            check(!w.getFluidState(inside).isEmpty() && w.getFluidState(inside.above(2)).isEmpty(),"lower layer fills first");
            view(156.9,61,.63,155.5,62.45,5.55);shot="water-rise";delay=80;
        });
        run(()->{
            check(!w.getFluidState(inside.above(2)).isEmpty() && w.getFluidState(inside.above(3)).isEmpty(),"sixty cells and a dry breathing course");
            view(157.83,61,11.62,156.34,61.97,9.17);shot="well";
        });
        run(()->{
            view(151.67,61,6.48,153.48,61.82,6.48);use(yard(9,61,6));delay=77;
        });
        run(()->{
            check(w.getBlockState(yard(9,61,6)).getValue(net.minecraft.world.level.block.DoorBlock.OPEN) &&
                !w.getFluidState(inside.above(2)).isEmpty(),"leaving through the door is not a drain");
            view(152.41,61,5.91,154.84,62.06,6.52);shot="threshold";
        });
        run(()->{
            view(157.45,61,10.67,157.5,61.45,8.56);use(plate);delay=96;
        });
        run(()->{view(157.5,61,11.08,157.5,61.71,8.99);delay=13;});
        run(()->{shot="field-backflow";});
        run(()->{touch(valve,Direction.SOUTH,.18,.51,.98);delay=14;});
        run(()->{
            check(reading.getInt("wet")==60 && reading.getInt("reserve")==12 && reading.getBoolean("full"),"manual return only "+reading);
            shot="ui-flooded";
        });
        run(()->{
            p.closeContainer();
            touch(valve,Direction.SOUTH,.5,.71,.99);delay=109;
        });
        run(()->{
            check(p.containerMenu==p.inventoryMenu,"mechanical return without a second UI");
            touch(valve,Direction.SOUTH,.5,.71,.99);delay=14;
        });
        run(()->{
            check(w.getFluidState(inside).isEmpty() && reading.getInt("reserve")==72,"all connected water recovered "+reading);
            p.closeContainer();
            pass("lever flood 5x4x3, clear headroom, open door and explicit return");
            check(p.getMainHandItem().isEmpty(),"drain passage left hand free "+p.getMainHandItem());
            view(161.36,61,7.36,163.54,62.51,7.54);
            p.setShiftKeyDown(true);
            try {use(patrol);} finally {p.setShiftKeyDown(false);}
            delay=8;
        });
        run(()->{check(p.containerMenu instanceof StationMenu && p.containerMenu.clickMenuButton(p,StationMenu.ROUTE),"line survey");delay=10;});
        run(()->{
            check(reading.getInt("led2")==1,"latch must be connected and ready "+reading.getString("part2"));
            shot="ui-route";
        });
        run(()->{
            p.closeContainer();
            view(161.38,61,10.47,161.5,61.9,12.45);use(lock);
            check(GateBlock.open(w.getBlockState(lock)),"prime protective gate");
            delay=9;
        });
        run(()->{view(161.42,61,9.47,159.66,62.43,10.4);delay=48;});
        run(()->{
            for(var pt:List.of(beam,patrol,stop,horn,mist))
                check((node(pt).dial()&4)==0,"owner must not trigger "+node(pt).type());
            check(node(mist).dial()>>23==9,"owner walk consumes zero doses");
            pass("owner crosses live demonstration beam with no alarm, closure or gas");
            view(161.42,61,10.43,161.5,61,9.5);
            hand(new ItemStack(Items.ARMOR_STAND));
            touch(yard(17,60,9),Direction.UP,.5,1,.5);
            check(p.getMainHandItem().isEmpty() && !w.getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class,
                new AABB(yard(17,61,9)).inflate(.6)).isEmpty(),"intentional physical training dummy");
            delay=12;
        });
        run(()->{
            for(var pt:List.of(beam,patrol,stop,horn,mist)){
                System.out.println("FROSTBASES CHAIN "+node(pt).type()+" dial="+node(pt).dial());
                check((node(pt).dial()&4)!=0,"chain "+node(pt).type());
            }
            view(161.42,61,10.43,159.7,62.4,10.43);delay=38;
        });
        run(()->{
            check(!GateBlock.open(w.getBlockState(lock)),"latch finished");
            check((node(mist).dial()>>23)==8,"one dose spent");
            check(!p.hasEffect(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN),"automatic amber must spare its owner");
            pass("dummy > beam > panel > horn + closed door + amber; owner still immune");
            w.getEntitiesOfClass(net.minecraft.world.entity.decoration.ArmorStand.class,new AABB(yard(17,61,9)).inflate(.6))
                .forEach(net.minecraft.world.entity.Entity::discard);
            view(161.42,61,8.36,160.07,62.32,10.5);shot="ambush";
        });
        run(()->{view(161.38,61,5.34,163.44,62.47,5.44);use(viewer);delay=6;});
        run(()->{check(p.containerMenu instanceof StationMenu && p.containerMenu.clickMenuButton(p,StationMenu.ON_CALL),"follow alarm");delay=9;});
        run(()->{shot="ui-alarm";});
        run(()->{
            p.closeContainer();view(162.6,61,10.33,162.49,62.9,12.1);
            touch(stop,Direction.NORTH,.5,.87,.01);delay=9;
        });
        run(()->{
            check(p.containerMenu instanceof StationMenu && (node(stop).dial()&4)!=0 &&
                !reading.contains("lineHint"),"housing leaves emergency handle in place");
            shot="ui-latch";
        });
        run(()->{p.closeContainer();view(162.45,61,10.18,162.5,62.36,12.09);delay=15;});
        run(()->{shot="field-release";});
        run(()->{touch(stop,Direction.NORTH,.5,.37,.01);delay=6;});
        run(()->{
            check((node(stop).dial()&4)==0 && !GateBlock.open(w.getBlockState(lock)),"reset physical bar, keep gate shut");
            pass("grab bar and housing differ on the same emergency switch, shed load not rearmed");
            view(122.43,61,-6.84,121.55,64.7,5.14);delay=8;
        });
        run(()->{shot="bookshop";});
        photo("feather",121.99,61,5.35,120.46,62.47,8.7);
        run(()->{
            view(120.64,61,6.73,119.5,62.44,8.92);
            var portraits=w.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class,new AABB(shelf).inflate(4));
            check(portraits.size()==1,"bookshop picture");
            var item=portraits.getFirst();
            p.interactOn(item,InteractionHand.MAIN_HAND);
            check(GateBlock.open(w.getBlockState(shelf)),"shelf opens after feather");
            pass("one real turn of feather reveals the study");delay=11;
        });
        photo("study-door",121.58,61,5.78,121.1,61.97,9.92);
        photo("studio",122.55,61,11.34,121.39,62.3,14.54);
        run(()->{facing(yard(-23,62,14));use(yard(-23,62,14));delay=13;});
        run(()->{check(p.containerMenu instanceof StationMenu,"spy console");shot="ui-watch";});
        run(()->{check(p.containerMenu.clickMenuButton(p,StationMenu.NEXT),"porch camera");delay=18;});
        run(()->{shot="ui-porch";});
        run(()->{
            p.closeContainer();pass("spy station on return");
            var bin=yard(-27,61,11);
            var barrel=(net.minecraft.world.Container)w.getBlockEntity(bin);
            var scope=barrel.removeItemNoUpdate(8);barrel.setChanged();
            check(scope.is(Items.SPYGLASS) && scope.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA),"counterintelligence");
            p.getInventory().setItem(22,scope);select(4);
            view(119.63,61,11.76,117.37,62.29,11.58);
            air();delay=6;
        });
        run(()->{
            rx(ReceiverMenu.BAND+1);rx(ReceiverMenu.QUERY);
            var menu=(ReceiverMenu)p.containerMenu;
            var desk=menu.row(0);
            check(menu.pages()==1 && desk.getString("zone").equals("Лавка") && desk.getInt("images")>=1 &&
                desk.getInt("ready")>=1 && desk.contains("cell"),"road post and radio batteries "+desk);
            shot="ui-field-post";
        });
        run(()->{
            rx(ReceiverMenu.BAG);rx(ReceiverMenu.SCAN);rx(ReceiverMenu.SELECT+22);
            check(((ReceiverMenu)p.containerMenu).found(22),"notice on the right item");
            shot="ui-road-tag";
        });
        run(()->{
            rx(ReceiverMenu.REMOVE);
            check(!p.getInventory().getItem(22).has(net.minecraft.core.component.DataComponents.CUSTOM_DATA) &&
                p.getOffhandItem().isEmpty(),"tag removed from bag");
            pass("marked optical instrument recovered with the starting kit");
        });
        run(()->{
            var at=yard(-13,63,2);
            var box=(net.minecraft.world.Container)w.getBlockEntity(yard(-16,61,3));
            check(box!=null && SabotageMenu.tool(box.getItem(0)) && (node(at).dial()&2)!=0,"road bypass training supplies");
            select(0);hand(box.removeItemNoUpdate(0));box.setChanged();
            var target=Vec3.atLowerCornerOf(at).add((16-7.04)/16,2.19/16,4.76/16);
            view(at.getX()+.5,61,at.getZ()-2.35,target.x,target.y,target.z);
            var hit=w.clip(new ClipContext(p.getEyePosition(),target,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
            check(hit.getBlockPos().equals(at) && ControlFace.pick(node(at),p.getEyePosition(),hit)!=null,
                "road camera physical pilot");
            p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
            check(p.containerMenu instanceof SabotageMenu && p.getMainHandItem().isEmpty(),"local practice opens");
            delay=12;shot="ui-sabotage";
        });
        run(()->{
            p.closeContainer();
            check((node(yard(-13,63,2)).dial()&2)!=0,"aborted local practice leaves camera active");
            pass("solo demo practice on road camera, real circuit and one spent module");
        });
        hideout();
    }
    void badge(boolean raid){
        select(7);
        var token=p.getMainHandItem();
        check(token.is(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("frostbases:pass"))),"slot 8 badge");
        p.gameMode.useItem(p,w,token,InteractionHand.MAIN_HAND);
        check(token.get(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA).value()==(raid?82:81),"badge changed role");
        select(0);
    }
    // Keys are held by the real client. No repositioning or pauses anywhere in the beam.
    private void sprintTrial(){
        var nozzle=yard(15,62,10);
        run(()->{view(161.45,61,5.75,161.45,62,15);delay=56;});
        run(()->{badge(true);delay=12;});
        run(()->{
            check((node(nozzle).dial()&(1<<22))!=0 && node(nozzle).dial()>>23==9,"preloaded amber nozzle");
            lastZ=p.getZ();sprintRun=true;delay=29;
        });
        run(()->{
            sprintRun=false;
            check(crossedAtSpeed,"actual client sprint through beam");
            check(beamTick>0 && gripTick>=beamTick && hitZ>9 && hitZ<11.7,"amber contact before the gate");
            check(node(nozzle).dial()>>23==8,"single dose, no double firing");
            pass("W+sprint held through beam, grip at z="+hitZ+" after "+(gripTick-beamTick)+" ticks");
            shot="field-sprint";
        });
    }
    private void yardTrial(){
        run(()->{view(144,61,-2.35,144,63,12);delay=46;});
        run(()->{select(8);p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);shot="guide";});
        run(()->{select(0);view(170.5,61,47.41,170.5,61.49,45.38);delay=24;});
        photo("lens-rear",170.9,61,46.94,170.5,61.55,45.47);
        photo("lens-back-quarter",169.27,61,46.69,170.5,61.51,45.46);
        photo("hideout-porch",169.58,61,45.95,169.51,64,55.25);
        hideout();
        run(()->{
            view(149.62,61,15.46,150.5,61.66,17.5);delay=30;
        });
        run(()->{
            check(RaidPolicy.permits(p,SAFE_BOX,RaidPolicy.Action.WITHDRAW),"original host access before drill");
            badge(true);delay=14;
        });
        run(()->{
            check(!RaidPolicy.permits(p,SAFE_BOX,RaidPolicy.Action.WITHDRAW) &&
                RaidPolicy.permits(p,SAFE_BOX,RaidPolicy.Action.BREACH),"visitor must actually raid the vault");
            hand(ItemStack.EMPTY);use(SAFE_BOX);
            check(p.containerMenu instanceof Panel m && m.view().style()==Panel.Style.BREACH,"real raid menu");
            p.closeContainer();badge(false);
            check(RaidPolicy.permits(p,SAFE_BOX,RaidPolicy.Action.WITHDRAW),"owner rights returned");
            pass("role switch keeps the registered owner online; normal raid access only, then owner rights");
            view(161.42,61,9.47,159.66,62.43,10.4);delay=48;
        });
        var mist=yard(15,62,10);
        var beam=yard(15,62,9);
        run(()->{
            check((node(beam).dial()&4)==0 && node(mist).dial()>>23==9,"clean owner walk across lab");
            view(161.42,61,8.35,161.42,61.9,9.5);badge(true);delay=14;
        });
        run(()->{view(161.42,61,9.47,159.66,62.43,10.4);delay=9;});
        run(()->{
            check((node(beam).dial()&4)!=0 && (node(mist).dial()&4)!=0,"visitor really arms the trap");
            view(161.42,61,10.43,159.7,62.4,10.43);delay=36;
        });
        run(()->{
            check(node(mist).dial()>>23==8 && p.hasEffect(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN),
                "one real dose reaches disguised player");
            pass("walk-through owner -> raider -> amber exposure on same account");
            shot="field-raider";
        });
        run(()->{
            select(8);p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
            shot="field-roles";delay=10;
        });
        run(()->{
            check(p.getInventory().getItem(7).get(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA).value()==81 &&
                !p.getTags().contains("frostbases_flip"),"book fallback restores holder");
        });
    }
    private void hideout(){
        var hideDoor=yard(25,61,55);var witness=hideDoor.north();
        var hideBell=yard(27,63,56);var hideTrip=yard(25,63,56);
        var supply=yard(21,61,54);var boxDecoys=yard(29,61,54);
        var reserveSeal=new ItemStack[]{ItemStack.EMPTY};
        run(()->{
            yardRings=0;view(169.5,61,51.25,169.5,62.12,55.0);delay=20;
        });
        run(()->{
            check(w.getBlockState(hideDoor).is(Blocks.SPRUCE_DOOR) && w.getBlockState(yard(25,61,60)).is(Blocks.CHEST),
                "ordinary first shelter from vanilla materials");
            check((node(hideTrip).dial()&2)!=0 && (node(hideBell).dial()&2)!=0,
                "passive no-FE contact and bell ready");
            var bin=(net.minecraft.world.Container)w.getBlockEntity(supply);
            var variants=(net.minecraft.world.Container)w.getBlockEntity(boxDecoys);
            check(bin!=null && variants!=null && bin.getItem(0).getCount()==4 &&
                bin.getItem(0).is(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("frostbases:mechanical_seal"))),"four actual seals from first-shelter box");
            for(int i=0;i<3;i++) check(variants.getItem(i).is(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("frostbases:decoy_lens"))) &&
                variants.getItem(i).get(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA).value()==i+1,"three actual decoy finish items");
            select(0);hand(bin.removeItemNoUpdate(0));bin.setChanged();
            p.setShiftKeyDown(true);
            try{touch(hideDoor,Direction.NORTH,.5,.55,0);}finally{p.setShiftKeyDown(false);}
            check(w.getBlockState(witness).is(net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(ResourceLocation.parse("frostbases:mechanical_seal"))) && p.getMainHandItem().getCount()==3,
                "attach real seal to closed door");
            reserveSeal[0]=p.getMainHandItem().copy();hand(ItemStack.EMPTY);delay=8;shot="first-hideout";
        });
        run(()->{
            touch(hideDoor.above(),Direction.NORTH,.28,.5,0);
            check(w.getBlockState(hideDoor).getValue(BlockStateProperties.OPEN),"owner opens starter door");delay=8;
        });
        run(()->{
            check(w.getBlockState(witness).toString().contains("broken=false") && (node(hideBell).dial()&4)==0,
                "owner leaves seal intact and passive bell quiet");
            touch(hideDoor.above(),Direction.NORTH,.28,.5,0);delay=8;
        });
        run(()->{
            check(!w.getBlockState(hideDoor).getValue(BlockStateProperties.OPEN),"close starter door");
            check(w.getBlockState(yard(26,62,55)).is(Blocks.STRIPPED_SPRUCE_LOG)
                && w.getBlockState(yard(28,62,55)).is(Blocks.SPRUCE_LOG) &&
                w.isEmptyBlock(yard(26,61,54)) && !node(hideTrip).lined() && !node(hideBell).lined() &&
                (node(hideTrip).dial()&(1<<22))!=0,"solid jamb and real surface-mounted instruments");
            check(yardRings==0,"own opening must be silent");
            pointer=true;select(7);view(169.5,61,52.2,169.5,62.33,55.8);delay=10;
        });
        click(14);
        run(()->{
            check(!w.getBlockState(hideDoor).getValue(BlockStateProperties.OPEN) &&
                p.getMainHandItem().get(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA).value()==82,
                "aimed role change must not open the door");
            shot="field-badge";
        });
        run(()->{select(0);delay=6;});
        click(8);
        run(()->{
            check(w.getBlockState(hideDoor).getValue(BlockStateProperties.OPEN),"same hand opens as a visitor");
            check(w.getBlockState(witness).toString().contains("broken=true") && (node(hideBell).dial()&4)!=0,
                "visitor marks seal and rings unpowered bell");
            check(node(hideBell).localRate()==0,"no hidden power supply");
            shot="seal-broken";delay=45;
        });
        run(()->{
            check(yardRings==1,"one local sound cycle per held door, got "+yardRings);
            touch(hideDoor.above(),Direction.NORTH,.28,.5,0);delay=8;
        });
        run(()->{
            view(170.82,61,58.8,171.51,63.59,56.35);
            select(1);p.setShiftKeyDown(true);
            try{touch(hideBell,Direction.SOUTH,.5,.5,.55);}finally{p.setShiftKeyDown(false);}
            check(w.getBlockEntity(hideBell) instanceof PowerNode,"visitor cannot wrench owner equipment");
            select(0);badge(false);delay=16;
        });
        photo("bell-wall",170.4,61,58.8,170.43,63.3,56.21);
        run(()->{
            view(171.5,61,58.2,171.5,63.62,56.42);
            var hit=w.clip(new ClipContext(p.getEyePosition(),Vec3.atCenterOf(hideBell).add(0,.1,-.12),
                ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
            check(hit.getBlockPos().equals(hideBell) && hit.getDirection()==Direction.SOUTH,"physical bell surface");
            delay=12;
        });
        click(13);
        run(()->{
            pointer=false;
            check(p.containerMenu==p.inventoryMenu,"cup press must not open settings");
            check(yardRings==2 && (node(hideBell).dial()&1)!=0,"manual acoustic test without disarming the line");
            pass("closed wall; no owner sound; visitor tears seal and rings once; manual bowl works");
            shot="bell-close";
        });
        run(()->{
            check(!w.getBlockState(hideDoor).getValue(BlockStateProperties.OPEN),"close before re-seal");
            view(169.5,61,52.4,169.5,61.5,54.4);hand(reserveSeal[0]);
            touch(witness,Direction.NORTH,.5,.5,.12);
            check(w.getBlockState(witness).toString().contains("broken=false")&&p.getMainHandItem().getCount()==2,
                "replace seal with a fresh supply");
            var bin=(net.minecraft.world.Container)w.getBlockEntity(supply);
            hand(bin.removeItemNoUpdate(4));bin.setChanged();
            var support=yard(23,62,55);
            view(167.5,61,52.4,167.5,62.4,55);
            touch(support,Direction.NORTH,.5,.5,0);
            var shell=support.north();
            check(w.getBlockState(shell).is(net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(ResourceLocation.parse("frostbases:decoy_lens"))) && w.getBlockEntity(shell)==null
                    && w.getBlockState(shell).toString().contains("mount=wall"),"place actual hollow camera on starter wall");
            shot="hideout-decoy";
            pass("first-session shelter has no powered requirement, physical seal + bell + three decoy kits");
        });
    }


    // Load only the optional, export-only structure pack on a disposable save.
    private void garden(){
        var anchor=yard(35,60,8);
        var hive=anchor.offset(3,1,3);
        var second=anchor.offset(7,1,3);
        var level=net.minecraft.world.level.block.BeehiveBlock.HONEY_LEVEL;
        var bees=new AABB(anchor).expandTowards(10,6,8);
        run(()->{
            p.setGameMode(GameType.SURVIVAL);
            select(0);view(184.5,65,3,184.5,62.2,9);
            delay=54;
        });
        run(()->{
            var plan=w.getServer().getStructureManager().get(ResourceLocation.parse("frostbases:winter_apiary")).orElseThrow();
            check(plan.getSize().equals(new Vec3i(11,7,9)),"template footprint");
            var snow=net.minecraft.world.level.block.Blocks.SNOW_BLOCK.defaultBlockState();
            for(var pt:BlockPos.betweenClosed(anchor.offset(-2,0,-6),anchor.offset(12,0,-1)))w.setBlock(pt,snow,2);
            check(plan.placeInWorld(w,anchor,anchor,new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings(),
                w.getRandom(),2),"paste optional structure");
            for(var pt:List.of(hive,second)){
                int num=((net.minecraft.world.level.block.entity.BeehiveBlockEntity)w.getBlockEntity(pt)).getOccupantCount();
                check(num==(pt.equals(hive)?1:2),"live residents of "+pt+" got "+num);
                check(net.minecraft.world.level.block.CampfireBlock.isSmokeyPos(w,pt),"protected smoke path");
            }
            check(w.getBlockState(hive).getValue(level)==4,"not pre-harvested");
            var sign=(net.minecraft.world.level.block.entity.SignBlockEntity)w.getBlockEntity(hive.above().north());
            check(sign!=null && sign.isWaxed() && sign.getFrontText().getMessage(0,false).getString().equals("ПАСЕКА"),"template sign");
            view(184.58,61,3.54,184.5,62.85,10.44);delay=148;
        });
        run(()->{
            check(w.getBlockState(hive).getValue(level)==5,"one real nectar delivery");
            shot="garden-front";
        });
        photo("garden-window",184.3,61,9.21,182.64,62.48,13.63);
        run(()->{
            hand(new ItemStack(Items.GLASS_BOTTLE));
            view(182.47,61,9.24,182.51,61.42,11.05);delay=8;
        });
        run(()->{
            use(hive);
            check(p.getMainHandItem().is(Items.HONEY_BOTTLE) && w.getBlockState(hive).getValue(level)==0 &&
                w.getBlockState(second).getValue(level)==0,"vanilla harvest, no bonus");
            delay=287;
        });
        run(()->{
            var workers=w.getEntitiesOfClass(net.minecraft.world.entity.animal.Bee.class,bees);
            int pop=workers.size();
            for(var pt:List.of(hive,second))
                pop+=((net.minecraft.world.level.block.entity.BeehiveBlockEntity)w.getBlockEntity(pt)).getOccupantCount();
            check(pop==3 && !workers.isEmpty(),"all confined and living, free "+workers.size()+" total "+pop);
            check(workers.stream().allMatch(b->b.getZ()>11.8 && b.isAlive() && !b.isAngry()),"separate public service porch");
            pass("standalone apiary, loaded from zip with living workers, first nectar, safe real harvest");
        });
    }

    private void beeTrial(){
        var hive=yard(15,61,19);var second=yard(19,61,19);
        var honey=net.minecraft.world.level.block.BeehiveBlock.HONEY_LEVEL;
        var counter=yard(-27,61,11);
        run(()->{
            check(!p.isCreative(),"beekeeping in survival");select(0);
            view(161.5,61,14.23,161.5,62.67,19.5);delay=53;
        });
        run(()->{
            int free=w.getEntitiesOfClass(net.minecraft.world.entity.animal.Bee.class,
                new AABB(yard(11,60,19)).expandTowards(12,5,6)).size();
            int population=free;
            for(var pos:List.of(hive,second)){
                check(w.getBlockState(pos).getValue(honey)==5 &&
                    net.minecraft.world.level.block.CampfireBlock.isSmokeyPos(w,pos),"a full and smoked hive");
                population+=((net.minecraft.world.level.block.entity.BeehiveBlockEntity)w.getBlockEntity(pos)).getOccupantCount();
            }
            check(population==3,"three living pollinators, actual "+population);
            shot="honey-sign";
        });
        photo("apiary",161.5,61,17.16,161.38,62.32,21.6);
        photo("apiary-bench",161.18,61,17.42,156.71,62,17.96);
        run(()->{
            var kit=(net.minecraft.world.Container)w.getBlockEntity(yard(12,61,17));
            check(kit.getItem(0).is(Items.GLASS_BOTTLE),"bottle in the service bench");
            hand(kit.removeItem(0,1));kit.setChanged();
            view(159.54,61,17.26,159.5,61.57,19.07);delay=8;
        });
        run(()->{shot="field-hive";});
        run(()->{use(hive);delay=8;});
        run(()->{
            check(p.getMainHandItem().is(Items.HONEY_BOTTLE) && w.getBlockState(hive).getValue(honey)==0 &&
                w.getBlockState(second).getValue(honey)==5,"one real bottle from one hive");
            pass("a protected pair of hives, three live bees and a survival harvest");
            view(165.38,62,7.23,165.48,62.37,9.42);delay=8;
        });
        run(()->{use(yard(21,62,9));delay=8;});
        run(()->{
            check(p.getMainHandItem().is(Items.GLASS_BOTTLE) && node(yard(21,62,9)).dial()>>23==3,"harvest accepted");
            hand(ItemStack.EMPTY);select(4);
            view(121.35,61,11.50,117.49,62.23,11.47);delay=14;
        });
        run(()->{
            var placard=(net.minecraft.world.level.block.entity.SignBlockEntity)w.getBlockEntity(yard(-26,62,11));
            check(placard!=null && placard.isWaxed(),"no edit screen over the field notes");
            shot="protocol";
        });
        run(()->{view(121.35,61,11.50,117.49,63.92,11.47);delay=10;});
        run(this::listen);
        run(()->{
            listenEnd(false);
            check(ping.band().startsWith("Метка 1 ·") && ping.text().contains("нет связи"),"wait for actual silent reading");
        });
        run(()->{
            var bin=(net.minecraft.world.Container)w.getBlockEntity(counter);
            p.setItemInHand(InteractionHand.OFF_HAND,bin.removeItemNoUpdate(8));bin.setChanged();
            check(p.getOffhandItem().is(Items.SPYGLASS),"actual marked shipment");
            tune();
        });
        run(()->{shot="field-inspect";});
        run(()->{
            select(3);shear();
            check(!p.getOffhandItem().has(net.minecraft.core.component.DataComponents.CUSTOM_DATA),"clean merchandise");
            var bin=(net.minecraft.world.Container)w.getBlockEntity(counter);
            bin.setItem(8,p.getInventory().removeItemNoUpdate(40));bin.setChanged();
            var tag=p.getInventory().removeItemNoUpdate(0);
            check(tag.is(kit("mark").getItem()) && tag.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA),"loose housing");
            check(p.drop(tag,false)!=null,"thrown lure");delay=22;
        });
        run(()->{
            select(4);
            view(124.59,61,13.07,120.46,62.58,10.17);delay=15;
        });
        run(this::listen);
        run(()->{shot="field-receiver";});
        run(()->{
            listenEnd(true);
            check(ping.sector()>=0 && ping.sector()<8 && ping.text().equals("item.minecraft.spyglass"),"bearing to lure only");
            pass("quiet barrel, inspection, removed tag picked up as a decoy with an eight-way bearing");delay=22;
        });
    }

    private void stores(){
        var smoke=yard(16,62,4);
        var amber=yard(15,62,10);
        var frost=yard(23,62,14);
        var spare=yard(21,62,9);
        var charges=new HashMap<String,ItemStack>();
        run(()->{select(0);view(161.54,61,6.51,160.37,62.4,4.92);delay=54;});
        run(()->{
            var manager=w.getRecipeManager();
            var crafting=net.minecraft.world.item.crafting.RecipeType.CRAFTING;
            int recipes=0;
            for(var entry:manager.getAllRecipesFor(crafting)){
                if(!entry.id().getNamespace().equals(FrostBases.ID))continue;
                recipes++;
                if(!(entry.value() instanceof net.minecraft.world.item.crafting.ShapedRecipe shaped))throw new AssertionError(entry.id());
                // Both the common winter bill and the last allowed alternatives
                // go through Minecraft's own resolver with Create installed.
                for(int choice=0;choice<2;choice++){
                    List<ItemStack> grid=new ArrayList<>();
                    for(var item:shaped.getIngredients()){
                        var options=item.getItems();
                        grid.add(options.length==0?ItemStack.EMPTY:options[choice==0?0:options.length-1].copyWithCount(1));
                    }
                    var input=net.minecraft.world.item.crafting.CraftingInput.of(shaped.getWidth(),shaped.getHeight(),grid);
                    var match=manager.getRecipeFor(crafting,input,w).orElseThrow(()->new AssertionError("no recipe "+entry.id()));
                    check(match.id().equals(entry.id()),"conflict "+entry.id()+" / "+match.id());
                    var made=match.value().assemble(input,w.registryAccess());
                    check(ItemStack.matches(made,shaped.getResultItem(w.registryAccess())),"wrong result "+entry.id());
                    if(entry.id().getPath().endsWith("_dose"))charges.put(entry.id().getPath(),made);
                }
            }
            check(!p.isCreative() && recipes==157 && charges.size()==2,"winter recipe count "+recipes);
            pass("157 assembled with both ingredient selections in Minecraft with Create");
            hand(charges.get("resin_dose"));use(smoke);delay=8;
        });
        run(()->{
            check(node(smoke).dial()>>23==6 && p.getMainHandItem().getCount()==2,"keep wrong ingredients");
            hand(charges.get("mist_dose"));use(smoke);delay=9;
        });
        run(()->{
            check(node(smoke).dial()>>23==7 && p.getMainHandItem().isEmpty(),"one white dose");
            view(161.27,61,10.5,159.71,62.33,10.5);delay=8;
        });
        run(()->{hand(charges.get("resin_dose"));use(amber);delay=8;});
        run(()->{
            check(node(amber).dial()>>23==9 && p.getMainHandItem().getCount()==2,"full or busy amber vessel");
            view(165.3,61,13.85,167.52,62.23,14.55);
            hand(new ItemStack(Items.SNOW_BLOCK,2));use(frost);delay=9;
        });
        run(()->{
            check(node(frost).dial()>>23==7 && p.getMainHandItem().getCount()==1,"snow charge instead of placing snow");
            view(165.42,62,7.28,165.5,62.54,9.5);hand(charges.get("resin_dose"));use(spare);delay=9;
        });
        run(()->{
            check(node(spare).dial()>>23==1 && p.getMainHandItem().getCount()==1,"one resin serving");
            hand(new ItemStack(Items.HONEY_BOTTLE));use(spare);delay=8;
        });
        run(()->{
            check(node(spare).dial()>>23==4 && p.getMainHandItem().is(Items.GLASS_BOTTLE),"honey yield on same amber batch");
            pass("winter refills, full and mismatched flasks, three honey servings and the bottle");
            hand(new ItemStack(Items.ENDER_EYE,2));view(149.43,61,14.74,149.5,61.63,12.61);delay=12;
        });
        run(()->{use(FUSE);delay=8;});
        run(()->{
            check(p.containerMenu instanceof StationMenu && p.containerMenu.clickMenuButton(p,StationMenu.CENSUS),"eyes for survey");
            delay=34;
        });
        run(()->{shot="ui-legacy-eyes";delay=10;
        });
        run(()->{
            check(reading.getInt("stage")==1 && !reading.getBoolean("gem"),"legacy eye option "+reading+" in "+p.getMainHandItem());
            hand(new ItemStack(Items.DIAMOND,2));delay=32;
        });
        run(()->{
            check(reading.getInt("stage")==0 && !p.containerMenu.clickMenuButton(p,StationMenu.ACCEPT)
                && p.getMainHandItem().getCount()==2,"changing price material invalidates draft "+reading);
            p.closeContainer();pass("eye to diamond swap invalidated the armed plan before payment");
        });
    }

    private void plume(){
        var nozzle=yard(16,62,4);
        run(()->{
            select(0);hand(ItemStack.EMPTY);
            view(161.37,61,7.47,160.51,62.76,4.52);delay=56;
        });
        run(()->{shot="smoke-button";});
        run(()->{
            check(!p.isCreative() && (node(nozzle).dial()>>23)==6,"six doses in survival");
            // Aim at the actual right-hand discharge wheel (ControlFace.SPRAY),
            // not the old central pre-physical-control hit coordinate.
            pointer=true;view(161.37,61,7.47,160.684375,62.5125,4.826875);delay=8;
        });
        click(12);
        run(()->{
            check((node(nozzle).dial()&4)!=0 && (node(nozzle).dial()>>23)==6,"lit during warning");
            view(161.58,61,10.94,160.57,62.54,4.51);delay=5;
        });
        run(()->{shot="smoke-before";delay=45;});
        run(()->{
            System.out.println("FROSTBASES MIST "+haze+" "+node(nozzle).dial());
            shot="smoke";delay=1;
        });
        run(()->{
            check(node(nozzle).dial()>>23==5 && haze>.79f,"mist reaches the eyes six blocks down the hall");
            view(161.91,61,4.52,161.5,62.13,11.44);delay=18;
        });
        run(()->{
            check(haze==0 && (node(nozzle).dial()&4)!=0,"leaving while still emitting clears vision");
            shot="cloud";
        });
        run(()->{
            check((node(nozzle).dial()&4)!=0,"outside view during active curtain");
            view(156.4,61,5.75,160.51,62.34,6.45);delay=17;});
        run(()->{check(haze==0,"no white veil through glass");shot="through-glass";delay=85;});
        run(()->{
            check((node(nozzle).dial()&4)==0 && node(nozzle).dial()>>23==5,"one dose, automatic stop");
            pass("moving through the plume and behind glass, no residual fog or repeated charge");
        });
    }

    private void breachDemo(boolean legacy){
        var casing=yard(-1,64,10);var frame=yard(0,61,10);
        if(legacy){
            run(()->{
                check(!p.isCreative() && p.getInventory().getItem(17).is(Items.ENDER_EYE),"0.8.1 inventory");
                select(0);
                p.getInventory().setItem(0,p.getInventory().removeItemNoUpdate(17));
                view(149.43,61,14.74,149.5,61.63,12.61);delay=53;
            });
            run(()->{use(FUSE);delay=12;});
            run(()->{
                check(reading.getInt("walls")>20 && !reading.getBoolean("loaded") &&
                      !p.containerMenu.clickMenuButton(p,StationMenu.CENSUS) && p.getMainHandItem().getCount()==6,
                      "prior construction retained but legacy tender ignored "+reading);
                p.closeContainer();view(157.4,61,10.38,157.5,61.45,8.68);delay=13;
            });
            run(()->{touch(yard(13,61,8),Direction.SOUTH,.17,.51,.98);delay=11;});
            run(()->{
                check(reading.getInt("reserve")==72 && reading.getInt("height")==3 &&
                    reading.getInt("function")==1 && !reading.getBoolean("flood"),"water, depth and redstone on import "+reading);
                p.closeContainer();view(149.62,61,15.46,150.5,61.66,17.5);delay=11;
            });
            run(()->{
                use(SAFE_BOX);
                check(p.containerMenu instanceof Panel m && m.view().lines().getFirst().icon().is(Items.DIAMOND) &&
                    m.view().lines().getFirst().icon().getCount()==3 && RaidPolicy.permits(p,SAFE_BOX,RaidPolicy.Action.WITHDRAW),
                    "old ownership and vault retained");
                p.closeContainer();
                pass("0.8.1 original ledger, three diamonds, 72 buckets, redstone, no conversion of eyes");
            });
            return;
        }
        run(()->{
            check(!p.isCreative(),"survival");
            select(0);view(148.43,61,14.74,150.5,61.55,14.5);delay=26;
        });
        run(()->{
            use(yard(6,61,14));
            check(p.containerMenu instanceof net.minecraft.world.inventory.ChestMenu,"barrel in reach");
            check(p.getMainHandItem().isEmpty() && Part.CASSETTE.is(p.containerMenu.getSlot(0).getItem()),"physical cartridge");
            p.containerMenu.clicked(0,0,net.minecraft.world.inventory.ClickType.SWAP,p);
            p.closeContainer();
            check(Part.CASSETTE.is(p.getMainHandItem()) && p.getMainHandItem().getCount()==1,"single cartridge in hand");
            view(149.43,61,14.74,149.5,61.63,12.61);delay=27;
        });
        run(()->{use(FUSE);delay=12;});
        run(()->{
            check(p.containerMenu instanceof StationMenu && p.getMainHandItem().isEmpty() &&
                reading.getBoolean("loaded") && reading.getBoolean("ready") && reading.getInt("walls")>20,"survey and insert "+reading);
            shot="ui-bunker-plan";
        });
        run(()->{labButton(StationMenu.CENSUS);delay=11;});
        run(()->{shot="ui-evacuation";});
        run(()->{
            check(p.containerMenu.clickMenuButton(p,StationMenu.ACCEPT),"confirm demolition on the copy");
            check(p.getMainHandItem().isEmpty(),"empty-handed start");
            p.closeContainer();select(1);delay=20;
        });
        run(()->{view(146.77,61,15.59,149.53,61.73,12.62);shot="field-siren";});
        run(()->{
            check((node(houseHorn()).dial()>>11&7)==5,"siren ready");
            check(node(yard(3,61,12)).evacuation()>0,"amber strip");
            view(144,64,-8.22,144.3,63.49,13.3);delay=512;
        });
        run(()->{
            check(!w.isEmptyBlock(casing),"roof remains throughout warning");
            view(145.5,64,-7.38,144.5,63.4,13.69);
            steps.addFirst(new Runnable(){
                int age;
                public void run(){
                    if((node(FUSE).dial()>>11&7)==2 && (node(FUSE).dial()>>14&31)==0){
                        pass("bunker evacuation completed on battery");delay=14;return;
                    }
                    check(age++<247,"no start of collapse "+node(FUSE).dial());
                    steps.addFirst(this);delay=3;
                }
            });
        });
        run(()->{shot="snap-fall";delay=42;});
        run(()->{shot="snap-wave";delay=20;});
        run(()->{shot="snap-ridge";delay=20;});
        run(()->{shot="snap-end";delay=125;});
        run(()->{
            check(!(w.getBlockEntity(FUSE) instanceof PowerNode),"controller spent");
            check(!(w.getBlockEntity(frame) instanceof PowerNode),"gate lost");
            check(w.getBlockEntity(SAFE_BOX)!=null && !RaidPolicy.permits(p,SAFE_BOX,RaidPolicy.Action.WITHDRAW),"no remote withdrawal from the ridge");
            check(p.getHealth()==p.getMaxHealth() && node(yard(13,61,8)).dial()>>23==18 &&
                node(yard(-23,62,14)).type()==PowerType.VIEWER,"left in time, neighboring exhibits intact");
            var rubble=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(ResourceLocation.parse("frostbases:rubble"));
            int sites=0;
            for(var pt:BlockPos.betweenClosed(yard(-7,61,9),yard(7,67,20)))if(w.getBlockState(pt).is(rubble))sites++;
            check(sites>=12,"ruin sites "+sites);
            pass("bunker alone lost, "+sites+" piles; safe, neighbors, spectator intact");
            shot="ruins";
        });
        photo("ruins-ground",143.42,61,7.2,144.25,61.88,16.3);
        run(()->{
            view(149.62,61,15.46,150.5,61.66,17.5);hand(ItemStack.EMPTY);use(SAFE_BOX);
            check(p.containerMenu instanceof Panel && RaidPolicy.permits(p,SAFE_BOX,RaidPolicy.Action.WITHDRAW),"safe kept");
            var menu=(Panel)p.containerMenu;
            var first=menu.view().lines().getFirst().icon();
            check(first.is(Items.DIAMOND) && first.getCount()==3,"all three diamonds survived");
            shot="ui-rescue";
        });
        run(()->{
            var menu=(Panel)p.containerMenu;
            check(menu.clickMenuButton(p,menu.code(0,false)),"take one stack after collapse");
            check(p.getInventory().countItem(Items.DIAMOND)==3,"exact quantity after collapse");
            p.closeContainer();
            pass("exactly three diamonds recovered at safe by owner");
        });
    }

    private void rx(int code){
        check(p.containerMenu instanceof ReceiverMenu m && m.clickMenuButton(p,code),"receiver command "+code+" menu "+p.containerMenu);
    }
    private void productionTrial(){
        // Isolated fixture drives shafts at known speeds. Neither processing
        // result nor burner temperature is set by the test.
        var press=new BlockPos(68,75,66);var mixer=press.east(4);
        var bench=mixer.east(4);
        var registry=net.minecraft.core.registries.BuiltInRegistries.BLOCK;
        var items=net.minecraft.core.registries.BuiltInRegistries.ITEM;
        var water=new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER,250);
        var fill=net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
        var axis=net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS;
        var face=net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;
        var output=new ItemStack[]{ItemStack.EMPTY};
        run(()->{workshopFloor();delay=15;});
        run(()->{
            for(var name:new String[]{"infused_board","wound_shaft"}){
                var recipe=w.getRecipeManager().byKey(ResourceLocation.parse("frostbases:integration/"+name)).orElseThrow().value();
                check(!recipe.getResultItem(w.registryAccess()).isEmpty(),"extension "+name);
                pass("extension "+name+" "+recipe.getClass().getName());
            }
            var motor=registry.get(ResourceLocation.parse("create:creative_motor")).defaultBlockState();
            for(var point:new BlockPos[]{press,mixer})w.setBlockAndUpdate(point,registry.get(ResourceLocation.parse("create:basin")).defaultBlockState());
            var head=registry.get(ResourceLocation.parse("create:mechanical_press")).defaultBlockState();
            head=head.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,Direction.EAST);
            w.setBlockAndUpdate(press.above(2),head);
            w.setBlockAndUpdate(press.above(2).west(),motor.setValue(face,Direction.EAST));
            w.setBlockAndUpdate(mixer.above(2),registry.get(ResourceLocation.parse("create:mechanical_mixer")).defaultBlockState());
            var turn=mixer.west().south();
            w.setBlockAndUpdate(turn.above(2),registry.get(ResourceLocation.parse("create:large_cogwheel")).defaultBlockState().setValue(axis,Direction.Axis.Y));
            w.setBlockAndUpdate(turn.above(),motor.setValue(face,Direction.UP));
            var foundation=mixer.below(2);
            w.setBlockAndUpdate(foundation,net.minecraft.world.level.block.Blocks.DEEPSLATE_TILES.defaultBlockState());
            for(int i=0;i<=3;i++)w.setBlockAndUpdate(mixer.below().north(i),net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
            view(72.5,74,63.4,72.5,74.46,66.1);
            hand(new ItemStack(items.get(ResourceLocation.parse("create:blaze_burner"))));
            p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(foundation).add(0,.5,0),Direction.UP,foundation,false));
            check(p.getMainHandItem().isEmpty() && w.getBlockEntity(mixer.below())!=null,"placed captured burner");
            installBench(bench,"fabricator_standard");above(press);
            delay=40;
        });
        run(()->{
            var pressParts=new ItemStack[]{new ItemStack(Items.BRICK),new ItemStack(items.get(ResourceLocation.parse("create:copper_sheet"))),new ItemStack(Items.REDSTONE)};
            var smoke=new ItemStack[]{new ItemStack(Items.CHARCOAL),new ItemStack(items.get(ResourceLocation.parse("create:wheat_flour"))),new ItemStack(Items.PAPER)};
            for(var pos:new BlockPos[]{press,mixer}){
                var port=w.getCapability(Capabilities.ItemHandler.BLOCK,pos,Direction.UP);
                check(port!=null,"real Create basin cap");
                for(var s:pos.equals(press)?pressParts:smoke){
                    check(!s.isEmpty(),"raw material");var rest=s;
                    for(int i=0;i<port.getSlots() && !rest.isEmpty();i++)rest=port.insertItem(i,rest,false);
                    check(rest.isEmpty(),"basin rejected "+rest);
                }
            }
            var port=w.getCapability(Capabilities.FluidHandler.BLOCK,mixer,Direction.UP);
            check(port!=null && port.fill(water,fill)==250,"measured water");
            view(69.25,76,61.27,70.5,76.4,66.5);delay=171;
        });
        photo("production-line",67.12,76.4,61.52,70.1,76.48,66.5);
        run(()->{
            output[0]=takeFromBasin(press,Part.SUBSTRATE.item());
            check(output[0].getCount()==2,"real Create press result "+output[0]+" "+w.getBlockState(press.above(2)));
            check(takeFromBasin(mixer,kit("mist_dose").getItem()).isEmpty(),"a cold mixer must not produce smoke");
            // Reach the burner from a lower service trench.
            var source=mixer.below();
            view(72.5,74,63.4,72.5,74.6,66.1);
            hand(new ItemStack(Items.COAL));use(source);
            check(p.getMainHandItem().isEmpty(),"burner took coal "+w.getBlockState(source));
            pass("pressed two copper clad boards and supplied heat");delay=105;
        });
        run(()->{
            var s=takeFromBasin(mixer,kit("mist_dose").getItem());
            check(s.getCount()==4,"heated Create mixing "+s+" "+w.getBlockState(mixer.below()));
            pass("heated production only");p.getInventory().setItem(11,s);
            above(bench);
            shot="page-board";
        });
        run(()->{shot="page-mist_dose";});
        run(()->{shot="page-substrate";});
        run(()->{
            above(bench);var bag=p.getInventory();bag.setItem(9,output[0]);
            bag.setItem(10,new ItemStack(Items.GOLD_NUGGET,2));p.inventoryMenu.broadcastChanges();delay=8;
        });
        run(()->{
            use(bench);var m=(PlantMenu)p.containerMenu;
            int request=PlantMenu.request(frostbases.Pattern.LOGIC,true);
            var bag=p.getInventory();
            check(!m.clickMenuButton(p,request) && m.empty() && bag.getItem(9).getCount()==2,"no partial recipe transfer");
            bag.setItem(12,new ItemStack(Items.REDSTONE,3));
            check(m.clickMenuButton(p,request) && m.getSlot(0).getItem().getCount()==2 &&
                m.getSlot(1).getItem().getCount()==2 && m.getSlot(2).getItem().getCount()==2 && bag.getItem(12).getCount()==1,"batch transfer");
            check(!m.clickMenuButton(p,request) && !m.clickMenuButton(p,PlantMenu.request(frostbases.Pattern.DRIVE,false)),"no foreign jig");
            pass("atomic one-button batch load from actual pressing");
            shot="ui-batch";
        });
        run(()->p.closeContainer());
    }
    private ItemStack takeFromBasin(BlockPos pos,net.minecraft.world.item.Item result){
        var port=w.getCapability(Capabilities.ItemHandler.BLOCK,pos,Direction.DOWN);
        check(port!=null,"available output "+pos);
        StringBuilder all=new StringBuilder();
        for(int i=0;i<port.getSlots();i++){
            ItemStack s=port.getStackInSlot(i);
            if(s.is(result))return port.extractItem(i,64,false);
            if(!s.isEmpty())all.append(s).append(' ');
        }
        System.out.println("FROSTBASES BASIN "+pos+" "+all);
        return ItemStack.EMPTY;
    }
    private void automaticShop(){
        var bench=new BlockPos(72,76,65);var dock=bench.east(2);
        var supply=bench.south().west(2);
        var box=bench.below(2);
        var readout=bench.west();
        var blocks=net.minecraft.core.registries.BuiltInRegistries.BLOCK;
        var stone=blocks.get(ResourceLocation.parse("minecraft:stone")).defaultBlockState();
        var air=blocks.get(ResourceLocation.parse("minecraft:air")).defaultBlockState();
        var hopper=blocks.get(ResourceLocation.parse("minecraft:hopper")).defaultBlockState();
        var chute=blocks.get(ResourceLocation.parse("create:chute")).defaultBlockState();
        var red=blocks.get(ResourceLocation.parse("minecraft:redstone_block")).defaultBlockState();
        var barrel=blocks.get(ResourceLocation.parse("minecraft:barrel")).defaultBlockState();
        var compare=blocks.get(ResourceLocation.parse("minecraft:comparator")).defaultBlockState()
            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,Direction.EAST);
        int[] pause={-1};
        run(()->{workshopFloor();delay=16;});
        run(()->{
            check(!chute.isAir(),"real gravity chute");
            for(int i=-2;i<=2;i++)w.setBlockAndUpdate(bench.south().east(i).below(),stone);
            w.setBlockAndUpdate(dock.below(),stone);
            w.setBlockAndUpdate(readout.below(),stone);
            w.setBlockAndUpdate(box,barrel);w.setBlockAndUpdate(bench.below(),chute);
            above(supply);var cell=kit("battery_standard");
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                cell,t->t.putInt("remaining_fe",382000));
            hand(cell);p.gameMode.useItemOn(p,w,cell,InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(supply.below()).add(0,.5,0),Direction.UP,supply.below(),false));
            for(int i=-1;i<=2;i++)installBench(bench.south().east(i),"cable_standard");
            installBench(bench,"fabricator_standard");installBench(dock,"charger_despicable");
            w.setBlockAndUpdate(readout,compare);
            w.setBlockAndUpdate(bench.above(),hopper);
            above(bench);use(bench);labButton(PlantMenu.KEEP);
            check(RaidPolicy.blockedHopperFace(w,bench,Direction.UP) &&
                RaidPolicy.blockedHopperFace(w,bench,Direction.DOWN),"private handlers initially sealed");
            var input=(net.minecraft.world.Container)w.getBlockEntity(bench.above());
            input.setItem(0,Part.SUBSTRATE.stack());input.setItem(1,new ItemStack(Items.REDSTONE));
            input.setItem(2,new ItemStack(Items.GOLD_NUGGET));delay=12;
        });
        run(()->{
            check(((PlantMenu)p.containerMenu).empty(),"idle hopper cannot cross private bench");
            labButton(PlantMenu.PORTS);
            check(!RaidPolicy.blockedHopperFace(w,bench,Direction.UP) && !RaidPolicy.blockedHopperFace(w,bench,Direction.DOWN)
                && RaidPolicy.blockedHopperFace(w,bench,Direction.EAST) && RaidPolicy.closedInventory(w,bench)
                && RaidPolicy.blockedHopperFace(w,dock,Direction.UP),"only the two enabled faces");
            delay=42;
        });
        run(()->{
            var m=(PlantMenu)p.containerMenu;
            check(!m.empty() && m.automated() && m.saving() && m.current()==0 && node(supply).charge()==382000 &&
                ((net.minecraft.world.Container)w.getBlockEntity(bench.above())).isEmpty(),"protected reserve, input via hopper "+m.current()+" slots "+m.getSlot(0).getItem()+" "+m.getSlot(1).getItem()+" "+m.getSlot(2).getItem()+" mode "+m.saving()+" FE "+node(supply).charge());
            shot="ui-reserve-mode";
        });
        run(()->{
            labButton(PlantMenu.KEEP);p.closeContainer();above(dock);hand(Part.PACK.stack());use(dock);delay=16;
        });
        run(()->{
            check(node(bench).localRate()==16 && node(dock).localRate()==16,"fair 32 FE/t "+node(bench).localRate()+" "+node(dock).localRate());
            int strength=w.getSignal(readout,Direction.EAST);
            check(strength>0 && strength<15,"comparator sees partial work "+strength);
            w.setBlockAndUpdate(bench.north(),red);delay=5;
        });
        run(()->{
            view(69.7,75,65.5,72.5,76.5,65.5);hand(ItemStack.EMPTY);use(bench);
            var m=(PlantMenu)p.containerMenu;pause[0]=m.current();
            check(m.stopped() && pause[0]>0 && node(dock).localRate()==32,"unused share reaches dock "+m.stopped()+" "+pause[0]+" "+node(dock).localRate());delay=12;
        });
        run(()->{
            check(((PlantMenu)p.containerMenu).current()==pause[0],"redstone brake");
            p.closeContainer();w.setBlockAndUpdate(bench.north(),air);delay=75;
        });
        photo("chute-bench",75.78,76.4,61.32,72.4,76.8,65.48);
        run(()->{
            var result=(net.minecraft.world.Container)w.getBlockEntity(box);
            check(result.countItem(Part.BOARD.item())==3,"three boards by gravity "+result.getItem(0));
            above(dock);hand(ItemStack.EMPTY);use(dock);
            var pack=p.getMainHandItem().getCapability(Capabilities.EnergyStorage.ITEM);
            check(pack!=null && node(supply).charge()+pack.getEnergyStored()+960==382000,"load and pack conservation");
            check(w.getSignal(readout,Direction.EAST)==0,"cleared comparator");
            pass("a vanilla hopper, an opt-in bench, a Create chute, a comparator, a real shared battery and dock");
        });
    }
    private void radioUnit(BlockPos pos,int slot){
        if(pos.getY()>70)above(pos);else facing(pos);
        ItemStack pack=Part.PACK.stack();
        var storage=pack.getCapability(Capabilities.EnergyStorage.ITEM);
        check(storage!=null,"battery");
        for(int i=0;i<100 && storage.receiveEnergy(100000,false)>0;i++){}
        check(storage.getEnergyStored()>65536,"high FE word");
        p.getInventory().setItem(slot,pack);
        hand(Part.RADIO.stack());use(pos);
        check(p.containerMenu instanceof FittingMenu,"radio opens bay");
        labButton(FittingMenu.INSERT+slot);labButton(FittingMenu.INSERT);
        check(p.getMainHandItem().isEmpty() && p.getInventory().getItem(slot).isEmpty(),"real bay payment");
    }
    private void linkageTrial(){
        var tx=new BlockPos(68,75,65);
        var patrol=tx.east();var screen=tx.east(2);
        var eye=tx.east(14);var watch=eye.west(2);
        var inv=p.getInventory();
        run(()->{workshopFloor();delay=18;});
        run(()->{
            var supply=tx.south().west();
            var charged=kit("battery_standard");
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                charged,t->t.putInt("remaining_fe",382000));
            above(supply);hand(charged);
            p.gameMode.useItemOn(p,w,charged,InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(supply.below()).add(0,.5,0),Direction.UP,supply.below(),false));
            for(var pos:new BlockPos[]{tx,patrol,screen})installBench(pos.south(),"cable_standard");
            installBench(tx,"dispatch_standard");installBench(patrol,"patrol_standard");installBench(screen,"viewer_standard");
            installBench(eye,"lens_phineas");installBench(watch,"watch_standard");
            inv.setItem(20,new ItemStack(Items.PAPER,3));
            delay=12;
        });
        run(()->{radioUnit(eye,10);delay=10;});
        run(()->{
            var m=(FittingMenu)p.containerMenu;
            check(m.charge()>65536 && m.reception() && m.using(),"autonomous camera "+m.air()+" "+m.charge());
            p.closeContainer();radioUnit(watch,12);delay=14;
        });
        run(()->{
            var m=(FittingMenu)p.containerMenu;
            check(m.charge()>65536 && m.reception() && m.using(),"autonomous detector "+m.air()+" "+m.charge());
            shot="ui-linkage";
        });
        run(()->{labButton(FittingMenu.SETTINGS);delay=8;});
        run(()->{labButton(StationMenu.MODE);p.closeContainer();delay=16;});
        photo("remote-watch",80.8,75,61.76,81.64,75.61,65.43);
        run(()->{
            check((node(watch).dial()&4)!=0 && (node(patrol).dial()&4)!=0,"desk received motion over air "+
                node(watch).dial()+" "+node(patrol).dial());
            above(screen);hand(ItemStack.EMPTY);use(screen);
            check(p.containerMenu instanceof StationMenu,"monitor");delay=22;
        });
        run(()->{shot="ui-remote-film";});
        run(()->{
            labButton(StationMenu.PRINT);
            check(inv.getItem(20).getCount()==2,"one sheet from bag");
            p.closeContainer();above(tx);hand(ItemStack.EMPTY);use(tx);delay=32;
        });
        run(()->{
            check((node(eye).dial()&(1<<27))==0 && (node(eye).dial()&2)!=0 && (node(patrol).dial()&8)!=0,
                "loss of transmitter interrupts RF but retains local supply "+node(eye).dial()+" "+node(patrol).dial());
            above(screen);use(screen);delay=15;
        });
        run(()->{
            check(!p.containerMenu.clickMenuButton(p,StationMenu.PRINT) && inv.getItem(20).getCount()==2,"no image after loss");
            p.closeContainer();above(tx);use(tx);delay=14;
        });
        run(()->{
            check((node(eye).dial()&(1<<27))!=0,"same transmitter restored");
            above(eye);hand(Part.SPANNER.stack());use(eye);delay=10;
        });
        run(()->{
            labButton(FittingMenu.REMOVE_RADIO);labButton(FittingMenu.REMOVE_PACK);
            check(!p.containerMenu.clickMenuButton(p,FittingMenu.REMOVE_RADIO)
                && !p.containerMenu.clickMenuButton(p,FittingMenu.REMOVE_PACK),"no double collection");
            int packs=0,boards=0;
            for(var stack:inv.items){
                if(Part.PACK.is(stack))packs+=stack.getCount();
                if(Part.RADIO.is(stack))boards+=stack.getCount();
            }
            check(packs==1 && boards==1,"one board and one battery "+boards+" / "+packs);
            p.closeContainer();delay=5;
        });
    }
    private void labButton(int action){
        check(p.containerMenu.clickMenuButton(p,action),"laboratory action "+action+" on "+p.containerMenu);
    }
    private void mixtureTrial(){
        var valve=new BlockPos(71,75,66);var snare=valve.east(3);
        var inv=p.getInventory();
        var how=net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
        var sim=net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE;
        var fluid=net.minecraft.core.registries.BuiltInRegistries.FLUID;
        var vials=net.minecraft.core.component.DataComponents.POTION_CONTENTS;
        var brew=new net.minecraft.world.item.alchemy.PotionContents(net.minecraft.world.item.alchemy.Potions.WEAKNESS);
        var night=new net.minecraft.world.item.alchemy.PotionContents(net.minecraft.world.item.alchemy.Potions.NIGHT_VISION);
        var raw=new net.neoforged.neoforge.fluids.FluidStack(fluid.get(ResourceLocation.parse("create:potion")),250);
        raw.set(vials,brew);
        var honey=new net.neoforged.neoforge.fluids.FluidStack(fluid.get(ResourceLocation.parse("create:honey")),250);
        run(()->{workshopFloor();delay=18;});
        run(()->{
            w.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);
            var supply=valve.south().east();
            var charged=kit("battery_standard");
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                charged,t->t.putInt("remaining_fe",382000));
            above(supply);hand(charged);
            p.gameMode.useItemOn(p,w,charged,InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(supply.below()).add(0,.5,0),Direction.UP,supply.below(),false));
            installBench(valve.south(),"cable_standard");
            installBench(valve,"diffuser_standard");installBench(snare,"snare_phineas");
            for(String name:new String[]{"resin_dose","mist_dose","frost_dose","mixing/bound_resin"}){
                var r=w.getRecipeManager().byKey(ResourceLocation.parse("frostbases:"+name)).orElseThrow().value();
                check(r.getClass().getName().contains("MixingRecipe"),"basin-only "+name+" "+r);
            }
            var empty=new ItemStack(Items.POTION);empty.set(vials,night);
            var usable=new ItemStack(Items.POTION);usable.set(vials,brew);
            inv.setItem(9,kit("resin_dose").copyWithCount(3));
            inv.setItem(10,kit("mist_dose").copyWithCount(4));
            inv.setItem(11,kit("frost_dose").copyWithCount(4));
            inv.setItem(12,empty);inv.setItem(13,usable);
            inv.setItem(14,new ItemStack(Items.HONEY_BOTTLE));inv.setItem(15,new ItemStack(Items.SPIDER_EYE));
            inv.setItem(16,new ItemStack(Items.SNOW_BLOCK));inv.setItem(17,new ItemStack(Items.STRING,5));
            inv.setItem(1,Part.TESTER.stack());inv.setItem(2,Part.CUTTERS.stack());above(valve);
            p.inventoryMenu.broadcastChanges();delay=20;
        });
        run(()->{
            var input=w.getCapability(Capabilities.EnergyStorage.BLOCK,valve.south().east(),Direction.DOWN);
            check(input.getEnergyStored()>5000,"workshop power");
            use(valve);
            check(p.containerMenu instanceof StationMenu,"front plate");labButton(StationMenu.SUPPLY);delay=10;
        });
        run(()->{
            var m=(SupplyMenu)p.containerMenu;
            for(int i:new int[]{12,14,15,16})check(!m.clickMenuButton(p,SupplyMenu.PICK+i),"no raw shortcut "+i);
            labButton(SupplyMenu.PICK+9);shot="ui-chemistry";
        });
        run(()->{
            var m=(SupplyMenu)p.containerMenu;
            labButton(SupplyMenu.FEED_ALL);check(m.packed()==3 && inv.getItem(9).isEmpty(),"sealed resin");
            labButton(SupplyMenu.PICK+10);check(!m.clickMenuButton(p,SupplyMenu.FEED),"never mix");
            labButton(SupplyMenu.UNLOAD);check(m.count()==0 && inv.countItem(kit("resin_dose").getItem())==3,"exact return");
            labButton(SupplyMenu.PICK+13);labButton(SupplyMenu.FEED);
            check(m.count()==3 && m.packed()==0 && inv.getItem(13).is(Items.GLASS_BOTTLE),"weakness exchange");
            check(!m.clickMenuButton(p,SupplyMenu.UNLOAD),"potion is not a dry packet");
            labButton(SupplyMenu.VALVE);delay=16;
        });
        run(()->{
            var tank=w.getCapability(Capabilities.FluidHandler.BLOCK,valve,Direction.UP);
            var bad=raw.copy();bad.set(vials,night);
            check(tank!=null && !honey.isEmpty() && tank.fill(honey,how)==0 && tank.fill(bad,how)==0,"no fatigue or smoke bypass");
            check(tank.fill(raw,sim)==250 && tank.getFluidInTank(0).isEmpty(),"simulate");
            check(tank.fill(raw.copyWithAmount(79),how)==79 && tank.fill(raw,how)==171,"one meter");
            check(tank.fill(raw.copyWithAmount(90),how)==90 && tank.drain(250,how).isEmpty(),"partial only");
            labButton(SupplyMenu.VALVE);
            var m=(SupplyMenu)p.containerMenu;
            check(!m.clickMenuButton(p,SupplyMenu.CONFIRM) && m.count()==6 && m.liquid()==90,"no hidden drain");
            labButton(SupplyMenu.PURGE);shot="ui-rinse";
        });
        run(()->{
            var m=(SupplyMenu)p.containerMenu;
            labButton(SupplyMenu.CONFIRM);check(m.count()==0 && m.liquid()==0,"closed rinse");
            labButton(SupplyMenu.PICK+10);labButton(SupplyMenu.FEED_ALL);
            labButton(SupplyMenu.PANEL);delay=8;
        });
        run(()->{labButton(StationMenu.SWITCH);delay=14;});
        run(()->{
            labButton(StationMenu.PUFF);delay=8;
        });
        run(()->{
            check(node(valve).dial()>>23==4 && (node(valve).dial()&4)!=0,"warn first "+node(valve).dial()+" "+((StationMenu)p.containerMenu).panel);
            labButton(StationMenu.PUFF);delay=11;
        });
        run(()->{
            check(node(valve).dial()>>23==4 && (node(valve).dial()&5)==0,"abort before dose");
            labButton(StationMenu.SWITCH);delay=14;
        });
        run(()->{labButton(StationMenu.PUFF);p.closeContainer();view(75.4,75,61,71.5,75.5,64);delay=64;});
        photo("mix-room",75.3,75,62.2,71.5,75.45,64.1);
        run(()->{
            check(node(valve).dial()>>23==3,"one dry dose spent");
            select(8);above(valve);use(valve);labButton(StationMenu.SUPPLY);delay=5;
        });
        run(()->{
            var m=(SupplyMenu)p.containerMenu;
            check(!m.clickMenuButton(p,SupplyMenu.UNLOAD),"cannot pull from armed trap");
            labButton(SupplyMenu.SAFE);labButton(SupplyMenu.UNLOAD);
            check(inv.countItem(kit("mist_dose").getItem())==3,"return only dry remainder");
            above(snare);p.setShiftKeyDown(true);try{use(snare);}finally{p.setShiftKeyDown(false);}
            labButton(StationMenu.SUPPLY);
            labButton(SupplyMenu.PICK+17);labButton(SupplyMenu.FEED);
            check(inv.getItem(17).getCount()==2,"snare magazine");shot="ui-magazine";
        });
        run(()->{
            labButton(SupplyMenu.UNLOAD);check(inv.countItem(Items.STRING)==5,"snare return once");p.closeContainer();
            pass("four mixing recipes, meter 79+171, no raw honey/night vision, live smoke and remaining charges");
        });
    }
    private void radioTrial(){
        var cargo=new ItemStack(Items.DIAMOND_PICKAXE);
        cargo.setDamageValue(424);
        cargo.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Северный перевал"));
        var original=cargo.copy();
        var handset=kit("finder");
        var clip=kit("mark");
        var inv=p.getInventory();
        run(()->{
            workshopFloor();inv.setItem(12,cargo);
            inv.setItem(13,new ItemStack(Items.IRON_AXE));inv.setItem(1,Part.AERIAL.stack());
            inv.setItem(2,Part.CUTTERS.stack());inv.setItem(4,new ItemStack(Items.SHIELD));
            inv.setItem(9,new ItemStack(Items.BREAD,8));inv.setItem(15,new ItemStack(Items.BOW));
            inv.setItem(16,new ItemStack(Items.COOKED_COD,4));inv.setItem(18,new ItemStack(Items.SPYGLASS));
            inv.setItem(22,new ItemStack(Items.IRON_INGOT,18));inv.setItem(25,new ItemStack(Items.IRON_PICKAXE));
            hand(clip);delay=10;
        });
        run(()->{air();delay=9;});
        run(()->{
            check(p.containerMenu instanceof ReceiverMenu m && !m.receiver && !m.accepts(9),"do not mark a stack");
            rx(ReceiverMenu.SELECT+12);shot="ui-clip";
        });
        run(()->{
            rx(ReceiverMenu.FIT);
            check(p.getMainHandItem().isEmpty() && cargo.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA) &&
                p.getOffhandItem().isEmpty(),"mount via bag with no second hand");
            hand(handset);
            var charge=handset.getCapability(Capabilities.EnergyStorage.ITEM);
            check(charge!=null,"battery connection");
            for(int i=0;i<80;i++)charge.receiveEnergy(100,false);
            p.inventoryMenu.broadcastChanges();delay=12;
        });
        run(()->{air();delay=7;});
        run(()->{
            rx(ReceiverMenu.BAND+2);
            var m=(ReceiverMenu)p.containerMenu;
            check(m.used(2) && !m.used(3) && m.range()>=160 && !m.found(12),"assigned frequency without free detector");
            shot="ui-wave";
        });
        run(()->{
            rx(ReceiverMenu.PARTS);
            rx(ReceiverMenu.ANTENNA);
            check(inv.getItem(1).isEmpty() && ((ReceiverMenu)p.containerMenu).antenna(),"one fitted aerial");
            shot="ui-dipole";
        });
        run(()->{
            rx(ReceiverMenu.AIR);
            check(((ReceiverMenu)p.containerMenu).range()>=1000,"range lift");
            rx(ReceiverMenu.BAND+1);rx(ReceiverMenu.ALERTS);
            shot="ui-post";
        });
        run(()->{
            rx(ReceiverMenu.BAND+2);rx(ReceiverMenu.LISTEN);
            ping=null;delay=30;
        });
        run(()->{
            check(ping!=null && ping.bars()==4 && ping.sector()==8,"paid local reception "+ping);
            check(charge(handset)<1600 && charge(handset)>0,"energy spent");
            pass("primary-hand dial, real battery, aerial and selected signal");
            shot="field-receiver";
        });
        run(()->{air();delay=9;});
        run(()->{
            rx(ReceiverMenu.BAG);rx(ReceiverMenu.SELECT+12);
            check(!p.containerMenu.clickMenuButton(p,ReceiverMenu.REMOVE),"no blind cut");
            rx(ReceiverMenu.SCAN);
            check(((ReceiverMenu)p.containerMenu).found(12),"sweep detected tool");shot="ui-scan";
        });
        run(()->{
            var m=(ReceiverMenu)p.containerMenu;
            inv.setItem(12,new ItemStack(Items.DIAMOND_PICKAXE));
            rx(ReceiverMenu.REMOVE);
            check(inv.getItem(2).getDamageValue()==0 && m.pick()<0,"replacement cannot be cut");
            inv.setItem(12,cargo);rx(ReceiverMenu.SCAN);rx(ReceiverMenu.REMOVE);
            check(ItemStack.matches(original,inv.getItem(12)) && inv.getItem(2).getDamageValue()==1,"only the transmitter removed");
            int loose=-1;
            for(int j=0;j<36;j++)if(inv.getItem(j).is(kit("mark").getItem())){loose=j;break;}
            check(loose>=0 && inv.countItem(kit("mark").getItem())==1,"one decoy");
            rx(ReceiverMenu.SELECT+loose);shot="ui-decoy";
        });
        run(()->{
            rx(ReceiverMenu.REMOVE);
            check(inv.countItem(kit("mark").getItem())==0 && !((ReceiverMenu)p.containerMenu).used(2),"extinguish loose tag");
            rx(ReceiverMenu.PARTS);rx(ReceiverMenu.ANTENNA);
            check(inv.countItem(Part.AERIAL.item())==1,"antenna returned once");p.closeContainer();
            pass("scanned bag, no stale removal, damage and custom name intact, decoy and frequency released once");
        });
    }

    private void reservoir(boolean back){
        var valve=new BlockPos(74,75,72);
        var left=valve.west();var right=valve.west(2);var pump=valve.east();
        var battery=valve.south().east(2);
        // A four-course gallery needs a physical landing at the high
        // escape door. Floor-level doors and one-course sills spill in
        // the independent flood13/return13 regressions.
        var door=valve.north(13).east(4).above(4);
        var wall=net.minecraft.world.level.block.Blocks.PRISMARINE_BRICKS.defaultBlockState();
        var glass=net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState();
        var water=new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER,256000);
        var execute=net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
        var sim=net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE;
        java.util.function.Function<BlockPos,net.neoforged.neoforge.fluids.capability.IFluidHandler> inlet =
            at->w.getCapability(Capabilities.FluidHandler.BLOCK,at,Direction.UP);
        Runnable panel=()->{
            hand(ItemStack.EMPTY);
            var grip=Vec3.atBottomCenterOf(valve).add(0,ControlFace.REAR_Y/16,.5);
            view(74.5,75,74.9,grip.x,grip.y,grip.z);
            p.setShiftKeyDown(true);try{
                p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,
                    new BlockHitResult(grip,Direction.SOUTH,valve,false));
            }finally{p.setShiftKeyDown(false);}
            check(p.containerMenu instanceof StationMenu,"access to valve");
        };
        java.util.function.IntSupplier level=()->{
            int count=0;
            for(var at:BlockPos.betweenClosed(valve.offset(-3,0,-13),valve.offset(3,3,-1))){
                var state=w.getFluidState(at);
                if(state.is(net.minecraft.tags.FluidTags.WATER) && !state.isSource())count++;
            }
            return count;
        };
        if(back){
            run(()->{
                check(!p.isCreative(),"real player after reload");
                view(80.48,75,68.5,73.75,76.32,66.84);delay=73;
            });
            run(()->{
                check(level.getAsInt()==364 && (node(valve).dial()&2)==0,"364 cells saved with power off, wet "+level.getAsInt());
                pass("reload preserves standing head, unpowered and open to escape");
                panel.run();delay=8;
            });
            run(()->{
                check(p.containerMenu.clickMenuButton(p,StationMenu.FALL),"unpowered lowering");delay=45;
            });
            run(()->{
                check(level.getAsInt()==273 && reading.getInt("reserve")==91 && reading.getInt("height")==3,
                    "gravity returns upper course only "+reading);
                check(p.containerMenu.clickMenuButton(p,StationMenu.FLOOD),"owner return without FE");
                delay=165;
            });
            run(()->{
                check(level.getAsInt()==0,"all water back");
                check(inlet.apply(left).getFluidInTank(0).getAmount()==200500 &&
                    inlet.apply(right).getFluidInTank(0).getAmount()==163500,"both modules refilled without duplicates");
                check(inlet.apply(left).fill(water,sim)==55500,"no excess");
                pass("manual return after reload, restored 200500 + 163500 mB, one bucket split across both tanks");
                p.closeContainer();above(left);hand(new ItemStack(Items.BUCKET));use(left);
                check(p.getMainHandItem().is(Items.WATER_BUCKET),"actual bucket taken");
            });
            return;
        }
        run(()->{workshopFloor();delay=18;});
        run(()->{
            above(battery);var charged=kit("battery_standard");
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                charged,t->t.putInt("remaining_fe",382000));
            hand(charged);
            p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(battery.below()).add(0,.5,0),Direction.UP,battery.below(),false));
            check(node(battery).charge()==382000,"fixture accumulator");
            installBench(valve.south(),"cable_standard");installBench(pump.south(),"cable_standard");
            installBench(valve,"sluice_standard");installBench(pump,"booster_phineas");
            installBench(left,"cistern_despicable");installBench(right,"cistern_standard");
            check(node(valve).front()==Direction.NORTH,"orientation");
            for(int x=-4;x<=4;x++)for(int z=-14;z<=0;z++){
                var a=valve.offset(x,0,z);
                w.setBlockAndUpdate(a.below(),(x==0 || z%4==0)?wall:net.minecraft.world.level.block.Blocks.DARK_PRISMARINE.defaultBlockState());
                if(Math.abs(x)!=4 && z!=0 && z!=-14)continue;
                for(int y=0;y<4;y++)if(!(w.getBlockEntity(a.above(y)) instanceof PowerNode))
                    w.setBlockAndUpdate(a.above(y),x==4 && z!=-14 && z!=0 || y==2 && (x!=4 || z==0)?glass:wall);
            }
            w.setBlockAndUpdate(door.below(),wall);
            var lower=net.minecraft.world.level.block.Blocks.IRON_DOOR.defaultBlockState();
            w.setBlock(door,lower,2);
            w.setBlockAndUpdate(door.above(),lower.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
            delay=12;
        });
        run(()->{
            check((node(valve).dial()&2)!=0,"initial feed "+node(battery).charge()+" "+node(valve).status()+" "+node(pump).status());
        });
        for(var tank:new BlockPos[]{left,right}){
            run(()->{
                above(tank);hand(ItemStack.EMPTY);use(tank);delay=7;
                check(inlet.apply(tank).fill(water,execute)==0,"closed top");
                check(w.getCapability(Capabilities.FluidHandler.BLOCK,tank,Direction.NORTH)==null,"no front intake");
            });
            run(()->{
                check(p.containerMenu.clickMenuButton(p,StationMenu.PIPE),"consent");
                var tap=inlet.apply(tank);
                check(tap.fill(water,sim)==256000 && tap.getFluidInTank(0).isEmpty(),"simulation");
                int amount=tank.equals(left)?200500:163500;
                check(tap.fill(water.copyWithAmount(amount),execute)==amount && tap.drain(1000,execute).isEmpty(),"water injection");
                delay=10;
            });
            run(()->{if(tank.equals(left))shot="ui-cistern";});
        }
        photo("pumps",71.37,75,69.16,73.75,75.44,72.50);
        run(()->{panel.run();delay=9;});
        for(int i=0;i<3;i++)run(()->{
            check(p.containerMenu.clickMenuButton(p,StationMenu.HEIGHT),"lift "+reading);delay=16;
        });
        run(()->{
            check(reading.getInt("reserve")==364 && reading.getInt("height")==4 && reading.getInt("boosters")==1 &&
                reading.getString("result").contains("364"),"actual four-course volume "+reading);
            shot="ui-reservoir";
        });
        run(()->{
            check(p.containerMenu.clickMenuButton(p,StationMenu.FLOOD),"open");delay=22;
        });
        run(()->{
            check(level.getAsInt()==0 && reading.getBoolean("flood"),"siren before liquid "+reading);
            view(80.2,75,68.42,72.65,76,67.63);
            delay=120;
        });
        run(()->{
            check(level.getAsInt()>24 && level.getAsInt()<364,"powered front "+level.getAsInt()+" dial "+node(valve).dial());
            check((node(pump).dial()&4)!=0,"pump working under load");
            shot="rising";
        });
        run(()->{delay=221;});
        run(()->{
            check(level.getAsInt()==364,"full at four levels "+level.getAsInt());
            check(inlet.apply(left).fill(water,sim)==55500 && inlet.apply(right).fill(water,sim)==92500,"reserve room for return");
            check(inlet.apply(left).getFluidInTank(0).getAmount()+inlet.apply(right).getFluidInTank(0).getAmount()==0,"364 buckets taken");
            panel.run();delay=9;
        });
        var gap=valve.east(4).north(7).above(3);
        run(()->{
            check(!p.containerMenu.clickMenuButton(p,StationMenu.LOWER),"late dry key ignored");delay=4;
        });
        run(()->{
            check(p.containerMenu.clickMenuButton(p,StationMenu.FALL),"lower while powered");delay=52;
        });
        run(()->{
            check(level.getAsInt()==273 && reading.getInt("reserve")==91 && reading.getInt("surface")==3,
                "first step "+reading);
            shot="ui-lower-course";
        });
        run(()->{
            w.removeBlock(gap,false);
            check(p.containerMenu.clickMenuButton(p,StationMenu.RISE),"unsealed extension");delay=34;
        });
        run(()->{
            check(level.getAsInt()==273 && reading.getInt("reserve")==91 && reading.getBoolean("full") &&
                reading.getInt("height")==3,"refuse unsafe top-up without losing lower rows "+reading);
            w.setBlockAndUpdate(gap,glass);delay=6;
        });
        run(()->{
            check(p.containerMenu.clickMenuButton(p,StationMenu.RISE),"extend held level");delay=16;
        });
        run(()->{
            check(level.getAsInt()==273 && reading.getBoolean("pumping"),"second warning before delivery "+reading);
            check(p.containerMenu.clickMenuButton(p,StationMenu.SWITCH),"pause");delay=74;
        });
        run(()->{
            check(level.getAsInt()==273 && !reading.getBoolean("on"),"manually held");
            check(p.containerMenu.clickMenuButton(p,StationMenu.SWITCH),"resume");delay=126;
        });
        run(()->{
            check(level.getAsInt()==364 && reading.getInt("reserve")==0 && reading.getInt("height")==4,
                "added only one row "+reading);
            pass("364 to 273, leaky upper wall denied, patched, warned, paused, added only 91");
            p.closeContainer();
            var gate=w.getBlockState(door);
            ((net.minecraft.world.level.block.DoorBlock)gate.getBlock()).setOpen(p,w,gate,door,true);
            w.removeBlock(battery,false);
            view(80.41,75,69.41,75.12,76.17,64.13);delay=262;
        });
        run(()->{
            check((node(valve).dial()&2)==0 && w.getBlockState(door).getValue(BlockStateProperties.OPEN),"no power and door open");
            check(w.getBlockState(door.below()).equals(wall) && level.getAsInt()==364 &&
                w.getFluidState(door.east()).isEmpty(),"high escape above standing head "+level.getAsInt());
            pass("7 x 13 x 4, two extra tanks, one active booster, above old footprint and depth, no spill or timed drain");
            shot="headwater";
        });
    }

    private void flood(boolean returned){
        var pump=new BlockPos(39,61,49);
        var feed=pump.south(2);
        var breach=pump.north(3).east(2);
        var glass=net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState();
        var air=net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        var high=pump.north(2).above();
        var cap=Capabilities.FluidHandler.BLOCK;
        var how=net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
        var flow=new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER,23000);
        Runnable panel=()->{
            hand(ItemStack.EMPTY);
            var grip=Vec3.atBottomCenterOf(pump).add(0,ControlFace.REAR_Y/16,.5);
            view(40.44,61,50.57,grip.x,grip.y,grip.z);
            p.setShiftKeyDown(true);try{
                p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,
                    new BlockHitResult(grip,Direction.SOUTH,pump,false));
            }finally{p.setShiftKeyDown(false);}
            check(p.containerMenu instanceof StationMenu,"sluice panel");
        };
        Runnable dry=()->{
            for(var pos:BlockPos.betweenClosed(pump.offset(-3,0,-6),pump.offset(3,2,0)))
                check(w.getFluidState(pos).isEmpty(),"leak "+pos);
            check(node(pump).dial()>>23==24,"reclaim exactly 24 buckets "+node(pump).dial());
        };
        run(()->{select(0);p.setGameMode(GameType.SURVIVAL);hand(ItemStack.EMPTY);facing(pump);delay=69;});
        if(returned){
            run(()->{
                check(w.getFluidState(high).is(net.minecraft.tags.FluidTags.WATER) && node(pump).dial()>>23==0,
                    "redstone latch held on reload");
                panel.run();
            });
            run(()->{check(p.containerMenu.clickMenuButton(p,StationMenu.FLOOD),"owner return");p.closeContainer();delay=68;});
            run(()->{
                dry.run();
                check((node(pump).dial()&4)==0,"held signal cannot retrigger");
                facing(pump);hand(new ItemStack(Items.BUCKET));use(pump);delay=9;
            });
            run(()->{
                check(p.getMainHandItem().is(Items.WATER_BUCKET) && node(pump).dial()>>23==23,"recovered bucket on return");
                pass("saved pressure held until one command, no repeating edge, actual bucket recovered");
                hand(new ItemStack(Items.SNOW_BLOCK,12));use(pump);delay=8;
            });
            run(()->{
                check(p.getMainHandItem().getCount()==12 && node(pump).dial()>>23==23,"no free snow conversion");
                check(w.getRecipeManager().byKey(ResourceLocation.parse("frostbases:mixing/melt_water")).isPresent(),"heated route");
            });
            return;
        }
        run(()->{
            for(int x=-2;x<=2;x++)for(int z=-5;z<=0;z++){
                var a=pump.offset(x,0,z);
                w.setBlockAndUpdate(a.below(),net.minecraft.world.level.block.Blocks.DARK_PRISMARINE.defaultBlockState());
                for(int y=0;y<3;y++)w.setBlockAndUpdate(a.above(y),y<2 && (x*x==4 || z==0 || z==-5)?glass:air);
            }
            w.setBlockAndUpdate(pump,air);
            w.setBlockAndUpdate(pump.above(),air);
            w.setBlockAndUpdate(feed,air);
            w.setBlockAndUpdate(feed.above(),air);
            w.setBlockAndUpdate(feed.below(),glass);
            // Fill the rear accumulator on placement. No direct writes into either water store.
            var stock=kit("battery_standard");
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                stock,t->t.putInt("remaining_fe",382000));
            view(39.5,61,54.46,39.5,61.5,51.5);hand(stock);
            var hit=new BlockHitResult(Vec3.atCenterOf(feed.below()).add(0,.5,0),Direction.UP,feed.below(),false);
            p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
            check(node(feed).front()==Direction.SOUTH,"battery placement");
            w.setBlockAndUpdate(feed.north(),air);
            w.setBlockAndUpdate(feed.north().below(),glass);
            place(feed.north(),"cable_standard");
            place(pump,"sluice_phineas");
            w.setBlockAndUpdate(pump.above(),glass);
            hand(ItemStack.EMPTY);delay=25;
        });
        run(()->{
            var port=w.getCapability(Capabilities.EnergyStorage.BLOCK,feed,Direction.DOWN);
            int before=node(feed).charge();
            int flowIn=port.receiveEnergy(48,false);
            check(flowIn==48 && node(feed).charge()==before+48 && port.extractEnergy(1,false)==0,
                "top up while drawing internal FE without external echo");
            var side=w.getCapability(cap,pump,Direction.NORTH);
            var top=w.getCapability(cap,pump,Direction.UP);
            check(side==null && top!=null && top.fill(flow,how)==0,"closed top");
            hand(new ItemStack(Items.WATER_BUCKET));use(pump);delay=7;
        });
        run(()->{
            check(p.getMainHandItem().is(Items.BUCKET) && node(pump).dial()>>23==1,"one bucket in");
            panel.run();
        });
        run(()->{check(p.containerMenu.clickMenuButton(p,StationMenu.PIPE),"consent for supply");});
        run(()->{
            var top=w.getCapability(cap,pump,Direction.UP);
            check(top.fill(flow,how)==23000 && top.drain(1000,how).isEmpty(),"closed circuit");
            check(p.containerMenu.clickMenuButton(p,StationMenu.HEIGHT),"two levels");delay=9;
        });
        run(()->{shot="ui-sluice";});
        run(()->{
            w.setBlockAndUpdate(breach,air);
            check(p.containerMenu.clickMenuButton(p,StationMenu.FLOOD),"reject breach");delay=18;
        });
        run(()->{
            dry.run();
            check((node(pump).dial()&4)==0,"air leak blocks arming");
            w.setBlockAndUpdate(breach,glass);
            p.closeContainer();facing(pump);use(pump);delay=11;
        });
        run(()->{
            check((node(pump).dial()&4)!=0 && w.getFluidState(high.below()).isEmpty(),"wheel starts forewarning");
            view(43.19,62.12,43.72,39.46,61.93,47.41);
            delay=127;
        });
        run(()->{
            check(w.getFluidState(high).is(net.minecraft.tags.FluidTags.WATER) && !w.getFluidState(high).isSource(),"contained pressure head");
            check(node(pump).dial()>>23==0 && w.getFluidState(breach.east()).isEmpty(),"spent exactly one tank");
            shot="field-water";
        });
        run(()->{w.setBlockAndUpdate(breach.above(),air);delay=105;});
        run(()->{
            check(w.getFluidState(high).isEmpty() && !w.getFluidState(high.below()).isEmpty(),"only upper course leaks");
            check(w.getBlockState(breach.above()).isAir() && w.getFluidState(breach.east()).isEmpty(),"no rebuilding or side flood");
            w.setBlockAndUpdate(breach.above(),glass);
            panel.run();
        });
        run(()->{check(p.containerMenu.clickMenuButton(p,StationMenu.FLOOD),"recover lower course");delay=18;});
        run(()->{
            check(node(pump).dial()>>23==12,"lost water not duplicated");
            check(w.getCapability(cap,pump,Direction.UP).fill(flow.copyWithAmount(12000),how)==12000,"top up");
            pass("3x4x2, upper wall breach vents one layer only, 12 recovered, 12 replenished");
        });
        run(()->{check(p.containerMenu.clickMenuButton(p,StationMenu.MODE),"redstone");p.closeContainer();delay=8;});
        run(()->{w.setBlockAndUpdate(pump.above(),net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState());delay=71;});
        run(()->{
            check(!w.getFluidState(high.below()).isEmpty(),"redstone rising edge "+node(pump).dial());
            w.setBlockAndUpdate(feed,air);delay=62;
        });
        run(()->{
            check(!w.getFluidState(high).isEmpty(),"held after wire cut");
            w.setBlockAndUpdate(pump.above(),glass);
            panel.run();
        });
        run(()->{check(p.containerMenu.clickMenuButton(p,StationMenu.FLOOD),"manual drain after power cut");delay=38;});
        run(()->{
            dry.run();p.closeContainer();
            pass("manual recovery on cut");
            var stock=kit("cell_standard");
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                stock,t->t.putInt("remaining_fe",65000));
            view(39.5,61,54.46,39.5,61.5,51.5);hand(stock);
            var hit=new BlockHitResult(Vec3.atCenterOf(feed.below()).add(0,.5,0),Direction.UP,feed.below(),false);
            p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
            hand(ItemStack.EMPTY);delay=25;
        });
        run(()->{w.setBlockAndUpdate(pump.above(),net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState());delay=90;});
        run(()->{
            check(!w.getFluidState(high).isEmpty(),"full before exit");
            pass("leaving during flood with redstone still on");
        });
    }

    private void alchemy(){
        var weakness=new BlockPos(110,62,51);
        var amber=new BlockPos(103,62,51);
        var fog=new BlockPos(107,62,51);
        var port=new net.neoforged.neoforge.fluids.capability.IFluidHandler[1];
        var how=net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
        var simulate=net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE;
        var potion=net.minecraft.core.component.DataComponents.POTION_CONTENTS;
        var bottle=new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("aspectalchemy:potion_small")));
        var subjects=new net.minecraft.world.entity.monster.Husk[2];
        run(()->{
            w.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);
            select(0);p.setGameMode(GameType.SURVIVAL);
            hand(ItemStack.EMPTY);facing(weakness);delay=73;
        });
        run(()->{
            check(!bottle.isEmpty(),"optional Aspect Alchemy profile");
            bottle.set(potion,new net.minecraft.world.item.alchemy.PotionContents(net.minecraft.world.item.alchemy.Potions.WEAKNESS));
            var item=bottle.getCapability(Capabilities.FluidHandler.ITEM);
            check(item!=null && item.getFluidInTank(0).getAmount()==500,"two-level bottle");
            port[0]=w.getCapability(Capabilities.FluidHandler.BLOCK,weakness,Direction.UP);
            check(port[0]!=null && w.getCapability(Capabilities.FluidHandler.BLOCK,weakness,Direction.NORTH)==null,"top cap only");
            check(port[0].fill(item.drain(250,simulate),how)==0,"factory closed");
            hand(bottle.copy());use(weakness);delay=8;
        });
        run(()->{
            var rest=p.getMainHandItem().getCapability(Capabilities.FluidHandler.ITEM);
            System.out.println("FROSTBASES SIPS "+(rest==null?-1:rest.getFluidInTank(0).getAmount())+" dial "+node(weakness).dial());
            check(rest!=null && rest.getFluidInTank(0).getAmount()==250 && node(weakness).dial()>>23==3,"one sip converted by hand");
            hand(ItemStack.EMPTY);
            p.setShiftKeyDown(true);try {use(weakness);}finally{p.setShiftKeyDown(false);}
            check(p.containerMenu instanceof StationMenu,"fill menu");delay=6;
        });
        run(()->{check(p.containerMenu.clickMenuButton(p,StationMenu.PIPE),"consent for pipe");delay=5;});
        run(()->{
            var item=bottle.copy().getCapability(Capabilities.FluidHandler.ITEM);
            var contents=item.drain(250,how);
            var tank=port[0];
            check(tank.fill(contents,simulate)==250 && tank.getFluidInTank(0).isEmpty(),"simulation mutated tank");
            check(tank.fill(contents.copyWithAmount(79),how)==79 && tank.getFluidInTank(0).getAmount()==79,"partial");
            check(tank.fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER,250),how)==0,"water mixing");
            check(tank.fill(contents,how)==171 && tank.drain(250,how).isEmpty() && tank.getFluidInTank(0).isEmpty(),"measure 250");
            check(tank.fill(contents,how)==250 && tank.fill(contents,how)==0,"maximum servings");delay=10;
        });
        run(()->{
            check(node(weakness).dial()>>23==9,"3x250 -> 9");
            pass("Aspect Alchemy two-sip hand exchange + Create fluid 79/171/250, no backflow");
            shot="ui-brew";
        });
        photo("still",109.13,61,49.29,110.5,62.47,51.25);
        run(()->{
            p.closeContainer();view(109.34,61,49.55,110.5,62.5,51.32);
            use(weakness);delay=12;
        });
        run(()->{
            check((node(weakness).dial()&4)!=0 && node(weakness).dial()>>23==9,"warning before consumption");
            use(weakness);delay=32;
        });
        run(()->{
            check((node(weakness).dial()&7)==0 && node(weakness).dial()>>23==9,"aborted before release");
            facing(amber);hand(new ItemStack(Items.HONEY_BOTTLE));delay=6;
        });
        run(()->{use(amber);delay=7;});
        run(()->{
            check(p.getMainHandItem().is(Items.GLASS_BOTTLE) && node(amber).dial()>>23==3,"survival bottle exchange");
            hand(ItemStack.EMPTY);
            for(int i=0;i<2;i++){
                var test=net.minecraft.world.entity.EntityType.HUSK.create(w);
                test.moveTo(i==0?103.86:100.68,61,49.6,0,0);
                test.setNoAi(true);test.setPersistenceRequired();subjects[i]=test;w.addFreshEntity(test);
            }
            use(amber);delay=39;
        });
        run(()->{
            var effect=net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN;
            check(subjects[0].hasEffect(effect) && !subjects[1].hasEffect(effect),"amber behind wall");
            check(node(amber).dial()>>23==2 && (node(amber).dial()&4)!=0,"one serving");
            pass("cancel before release; finite amber through open air only");
        });
        photo("amber",102.11,61,47.02,103.53,62.53,51.4);
        run(()->{
            for(var h:subjects)h.discard();
            facing(fog);
            var vial=new ItemStack(Items.POTION);
            vial.set(potion,new net.minecraft.world.item.alchemy.PotionContents(net.minecraft.world.item.alchemy.Potions.NIGHT_VISION));
            hand(vial);delay=7;
        });
        run(()->{use(fog);hand(ItemStack.EMPTY);delay=7;});
        run(()->{use(fog);delay=38;});
        run(()->{check(node(fog).dial()>>23==2 && (node(fog).dial()>>14&31)==4,"veil from night vision");});
        photo("veil",105.48,61,47.51,107.67,62.33,51.3);
        run(()->{delay=166;});
        run(()->{
            check((node(fog).dial()&4)==0 && node(fog).dial()>>23==2,"no automatic retrigger");
            pass("veil expires at two servings left");
        });
    }
    private void evacuation(){
        var handle=new BlockPos(77,62,51);
        var lock=handle.west().below();
        var board=handle.east();
        var upper=board.above();
        var reserve=board.east();
        var press=new BlockPos(83,62,45);
        var water=press.below().east();
        var original=authored(p.getGameProfile().getName(),0);
        var fake=authored("NotTheOwner",0);
        var copy=authored(p.getGameProfile().getName(),1);
        final net.minecraft.nbt.CompoundTag[] originalLock={null};
        run(()->{
            pointer=true;select(0);p.setGameMode(GameType.SURVIVAL);
            hand(ItemStack.EMPTY);
            view(74.5,61,46.94,74.5,61.51,50.4);delay=87;
        });
        click(11);
        run(()->{
            check(p.containerMenu instanceof ChestMenu && p.containerMenu.getSlot(0).getItem().is(Items.CLOCK),
                "clock at the fitting bench");
            p.containerMenu.clicked(0,0,ClickType.SWAP,p);
            p.containerMenu.clicked(1,1,ClickType.SWAP,p);
            p.closeContainer();
            check(p.getMainHandItem().is(Items.CLOCK),"clock missing");
            check(lit(upper) && lit(reserve),"live escape spurs");
            select(1);
            view(75.52,61,45.48,75.51,60.98,49.58);delay=14;
        });
        run(()->{shot="field-fitting";});
        run(()->{
            originalLock[0]=node(lock).saveWithoutMetadata(w.registryAccess()).getCompound("door");
            check(originalLock[0].getBoolean("reverse") && node(lock).mirrored(),"stop persisted on loaded lock");
            select(0);
            view(76.83,61,47.41,76.45,62.01,51.42);delay=10;
        });
        click(11);
        run(()->{
            check(!node(lock).mirrored() && !GateBlock.open(w.getBlockState(lock)),"clock leaves door shut");
            shot="field-blocked";
        });
        click(14);
        run(()->{
            check(node(lock).mirrored() && originalLock[0].equals(node(lock).saveWithoutMetadata(w.registryAccess())
                .getCompound("door")),"two adjustments changed credentials");
            check(p.getMainHandItem().is(Items.CLOCK),"clock lost");
            shot="field-stop";
        });
        run(()->{
            p.getInventory().setItem(22,p.getInventory().removeItemNoUpdate(0));
            p.inventoryMenu.broadcastChanges();delay=8;
        });
        click(15);
        run(()->{
            check(GateBlock.open(w.getBlockState(lock)) && node(lock).mirrored(),"reversed chamber gate");
            view(76.97,61,47.98,77.5,62.47,51.48);delay=8;
        });
        run(()->{shot="field-clear";});
        click(24);
        run(()->{
            pointer=false;
            check(!GateBlock.open(w.getBlockState(lock)) && node(lock).mirrored() && !lit(upper) && lit(reserve),
                "real click past open panel must isolate lamp and shut door");
            check((node(handle).dial()&4)!=0 && w.getSignal(handle,Direction.SOUTH)==0,"pulse is finite");
            pass("manual escape trips chosen branch, reserve remains, gate closes");
        });
        photo("evacuation",75.78,61,47.41,77.7,62.59,51.47);
        run(()->{facing(handle);use(handle);delay=10;});
        run(()->{
            check(!lit(upper) && (node(handle).dial()&4)==0,"no implicit re-energising");
            facing(lock);use(lock);delay=7;
        });
        var guard=new net.minecraft.world.entity.decoration.ArmorStand[1];
        run(()->{
            check(GateBlock.open(w.getBlockState(lock)),"open for occupied test");
            var man=new net.minecraft.world.entity.decoration.ArmorStand(w,76.52,61,51.53);
            w.addFreshEntity(man);guard[0]=man;
            facing(handle);use(handle);delay=22;
        });
        run(()->{
            check(GateBlock.open(w.getBlockState(lock)) && guard[0].isAlive(),"occupied aperture");
            p.setShiftKeyDown(true);try {use(handle);}finally{p.setShiftKeyDown(false);}
            check(p.containerMenu instanceof StationMenu,"escape settings");
            shot="ui-release";
        });
        run(()->{
            p.closeContainer();guard[0].discard();use(handle);delay=26;
        });
        run(()->{
            check(!GateBlock.open(w.getBlockState(lock)),"free passage closes safely");
            pass("obstruction blocks closure until safe");
            p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.AMETHYST_SHARD,2));
            hand(fake.copy());use(handle);delay=12;
        });
        run(()->{check((node(handle).dial()>>11&7)==0,"not own book");hand(copy.copy());use(handle);delay=12;});
        run(()->{check((node(handle).dial()>>11&7)==0,"independent copy");hand(original.copy());use(handle);delay=9;});
        run(()->{check((node(handle).dial()>>11&7)==1,"physical press started");hand(copy.copy());delay=9;});
        run(()->{
            check((node(handle).dial()>>11&7)==0,"interrupted on item change");
            p.getInventory().setItem(22,copy.copy());
            hand(original.copy());use(handle);delay=206;
        });
        run(()->{
            check(ItemStack.matches(p.getMainHandItem(),original),"no automatic destruction");
            use(handle);
            check(p.getMainHandItem().isEmpty() && p.getOffhandItem().getCount()==1 &&
                ItemStack.matches(p.getInventory().getItem(22),copy),"only original and one shard");
            pass("physical press refused foreign book and copy; swapping cancels, repeat after preparation spends original only");
            view(81.67,61,44.39,83.5,62.2,45.46);
            delay=12;
        });
        run(()->{use(press);delay=32;});
        run(()->{
            check(w.getFluidState(water).isSource() && !w.getFluidState(water.east(2)).isEmpty() &&
                w.getFluidState(water.north(3)).isEmpty(),"filled contained vanilla basin");
        });
        photo("basin",81.58,63.77,47.14,85.22,61.07,45.48);
        run(()->{view(81.67,61,44.39,83.5,62.2,45.46);use(press);delay=63;});
        run(()->{
            for(int i=83;i<89;i++)for(int j=43;j<48;j++)
                check(w.getFluidState(new BlockPos(i,61,j)).isEmpty(),"vanilla basin failed to drain");
            pass("one vanilla bucket fills and drains four-by-three basin");
        });
    }
    private ItemStack authored(String writer,int generation){
        var b=new ItemStack(Items.WRITTEN_BOOK);
        b.set(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT,
            new net.minecraft.world.item.component.WrittenBookContent(
            net.minecraft.server.network.Filterable.passThrough("Sample"),writer,generation,
            List.of(net.minecraft.server.network.Filterable.passThrough(net.minecraft.network.chat.Component.literal("Paper"))),true));
        return b;
    }
    private static final BlockPos HUB=new BlockPos(39,61,51), BOX=new BlockPos(36,61,51),
        SEAL=new BlockPos(41,61,48), POWER=new BlockPos(42,61,49), FRIEND=new BlockPos(49,61,46),
        REMADE=new BlockPos(47,61,43),COMMON=new BlockPos(49,61,48), MASON=new BlockPos(36,61,43);
    private void buildAt(BlockPos point,ItemStack kit){
        // Physical use with a real placing player. The runner supplies a full test
        // inventory and a safe stance; it never creates or edits a construction stamp.
        var block=((BlockItem)kit.getItem()).getBlock();
        BlockPos target=null;
        Direction side=null;
        for(var test:List.of(Direction.DOWN,Direction.WEST,Direction.EAST,Direction.SOUTH,Direction.NORTH)){
            if(!w.getBlockState(point.relative(test)).isAir()){
                target=point.relative(test);side=test.getOpposite();break;
            }
        }
        check(target!=null,"missing support "+point);
        var where=point.getZ()==43?point.north(2):point.south(2);
        p.setPos(where.getX()+.5,point.getY(),where.getZ()+.5);
        p.setYRot(0);p.setShiftKeyDown(true);
        p.getInventory().setItem(p.getInventory().selected,kit);
        try{
            var hit=new BlockHitResult(Vec3.atCenterOf(target).relative(side,.5),side,target,false);
            var outcome=p.gameMode.useItemOn(p,w,kit,InteractionHand.MAIN_HAND,hit);
            check(outcome.consumesAction() && w.getBlockState(point).is(block),"construction "+point+" / "+block+" has "+w.getBlockState(point));
        } finally {p.setShiftKeyDown(false);}
    }
    private void wall(BlockPos point,Item material){buildAt(point,new ItemStack(material));}
    private void kitOn(int slot,BlockPos at){
        select(slot);facing(at);
        var hit=new BlockHitResult(Vec3.atCenterOf(at.below()).add(0,.5,0),Direction.UP,at.below(),false);
        var result=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        check(result.consumesAction() && w.getBlockEntity(at)!=null,"builder slot "+slot);
    }
    private net.minecraft.world.entity.vehicle.AbstractMinecart car(int x){
        var cars=w.getEntitiesOfClass(net.minecraft.world.entity.vehicle.AbstractMinecart.class,
                new AABB(x,60,189,x+1,63,204));
        check(cars.size()==1,"exactly one wagon on "+x+" seen "+cars.size());
        return cars.getFirst();
    }
    private void railReport(){
        for(int x:new int[]{81,89}){
            var timer=node(new BlockPos(x-1,61,202));
            var beam=node(new BlockPos(x-2,61,195));
            System.out.println("FROSTBASES POST car "+x+" at "+car(x).getZ()+" start "+timer.dial()+
                " beam "+beam.dial()+" station "+node(new BlockPos(85,62,189)).dial());
        }
    }
    // Duty 17 shares the real postal yard. Only the single-player briefing,
    // cargo order and receipt come from the disposable copy's datapack.
    private void sendHome(int x){
        run(()->{select(0);view(x+.5,61,188.75,x+.5,61.5,190.99);delay=10;});
        click(63);
        run(()->check(car(x).getZ()>201,"wagon did not reach the buffers on "+x));
    }
    private void duty(boolean detour){
        int van=detour?89:81,fox=detour?81:89;
        var gate=new BlockPos(van+1,61,192);
        var lamp=new BlockPos(van+1,63,194);
        var reserve=new BlockPos(85,62,182);
        var cable=new BlockPos(84,61,182);
        var book=new BlockPos(87,61,182);
        run(()->{pointer=true;view(85.5,61,185.55,85.5,62.66,189.5);delay=90;});
        run(()->{
            check(p.getTags().contains("duty17_ready") && !p.isCreative() && p.getOffhandItem().is(Items.PAPER),"missing independent night shift");
            check(w.getBlockState(cable).isAir() && !lit(reserve) && lit(lamp),"reserve must start dark");
            check(car(fox).getFirstPassenger() instanceof net.minecraft.world.entity.animal.Fox &&
                car(van) instanceof Container stock && stock.getItem(0).getCount()==1,"a passenger and a finite shipment");
            select(8);delay=10;
        });
        run(()->{p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);shot="journal-duty";});
        run(()->{select(0);delay=15;});
        run(()->{shot="night-desk";});
        run(()->{view(87.49,61,186.28,87.5,62.48,188.93);delay=9;});
        click(8);
        run(()->{view(84.52,61,186.5,84.5,62.5,189.5);delay=8;});
        click(12);
        run(()->{
            check(p.containerMenu instanceof StationMenu && p.containerMenu.clickMenuButton(p,StationMenu.ON_CALL),"crew calls");
            delay=90;
        });
        run(()->{
            railReport();viewCheck(0,true);
            check(car(89).getZ()<193 && car(81).getZ()>202 && reading.contains("callAge") &&
                reading.getString("name").equals("Морской"),"first arrival");
            shot=detour?"ui-shipment":"ui-passenger";
        });
        run(()->{
            if(!detour)check(p.containerMenu.clickMenuButton(p,StationMenu.PRINT) && p.getOffhandItem().getCount()==1 &&
                !p.getOffhandItem().is(Items.PAPER),"single exposure spent");
            delay=160;
        });
        run(()->{
            railReport();viewCheck(0,true);
            check(car(81).getZ()<193 && car(89).getZ()<193 && reading.contains("callAge") &&
                reading.getString("name").equals("Медный"),"second arrival");
            shot=detour?"ui-passenger":"ui-shipment";
        });
        run(()->{view(fox+2.64,61,192.5,fox+1.48,61.77,192.5);delay=10;});
        click(15);
        run(()->{
            check(GateBlock.open(w.getBlockState(new BlockPos(fox+1,61,192))),"passenger side safe to inspect");
            view(fox+2.88,61,192.73,fox+.53,61.8,car(fox).getZ());shot="passenger";
        });
        if(detour){
            sendHome(van);
            sendHome(fox);
            run(()->{
                check(((Container)car(van)).getItem(0).getCount()==1 && !p.getTags().contains("duty17_done"),"wrong return must keep the original coil");
                view(87.49,61,186.28,87.5,62.48,188.93);delay=10;
            });
            click(310);
            run(()->{
                railReport();
                check(car(van).getZ()<193 && car(fox).getZ()<193 && ((Container)car(van)).getItem(0).getCount()==1,"second round");
            });
        }
        sendHome(fox);
        run(()->{
            view(van+3.26,61,192.52,van+1.54,61.73,192.52);delay=10;
        });
        click(14);
        run(()->{
            check(GateBlock.open(w.getBlockState(gate)),"crew hatch");
            view(van+2.43,61,192.55,van+.54,61.43,car(van).getZ());delay=8;
        });
        click(9);
        run(()->{
            check(p.containerMenu instanceof ChestMenu && p.containerMenu.getSlot(0).getItem().getItem()==kit("cable_standard").getItem(),"recover real cable");
            p.containerMenu.clicked(0,1,ClickType.SWAP,p);p.closeContainer();
            view(van+3.12,61,193.52,van+1.57,62.49,193.5);delay=8;
        });
        click(27);
        run(()->{
            check(!lit(lamp) && !GateBlock.open(w.getBlockState(gate)) && node(gate).localRate()>0,"only lighting should drop");
            check(!p.getTags().contains("duty17_done") && !lit(reserve),"not already finished");
        });
        sendHome(van);
        run(()->{view(86.5,61,184.72,86.5,61.53,182.97);delay=8;});
        if(!detour){
            click(8);
            run(()->{
                check(p.containerMenu instanceof ChestMenu,"report barrel");
                p.containerMenu.clicked(0,40,ClickType.SWAP,p);
                check(p.getOffhandItem().isEmpty() && p.containerMenu.getSlot(0).hasItem(),"print physically filed");
                p.closeContainer();delay=8;
            });
        }
        run(()->{select(1);view(84.55,61,184.88,84.5,61.01,182.5);delay=10;});
        run(()->{shot="field-coil";});
        click(34);
        run(()->{
            check(p.getMainHandItem().isEmpty() && w.getBlockEntity(cable) instanceof PowerNode && lit(reserve),"delivery connected a working FE circuit");
            check(((Container)car(van)).getItem(0).isEmpty() && car(fox).getFirstPassenger() instanceof net.minecraft.world.entity.animal.Fox,"no replacement freight or animal");
            check(p.getTags().contains("duty17_done"),"missing delivery report");
            var log=(net.minecraft.world.level.block.entity.LecternBlockEntity)w.getBlockEntity(book);
            var leaves=log.getBook().get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT).getPages(false);
            check(leaves.size()==3 && leaves.getFirst().getString().contains(detour?"ЛИШНИЙ":"ПЕРВЫМ") &&
                leaves.get(1).getString().contains(detour?"не достался":"принят"),"wrong receipt");
            pass("duty17: "+(detour?"reroute and private sheet":"fox first and receipt")+", same shipment, isolation, reserve lamp, lectern");
            select(0);view(85.34,61,185.53,85.5,62.31,182.45);delay=70;
        });
        run(()->{shot="night-reserve";});
        run(()->{view(87.44,61,184.8,87.5,61.63,182.73);delay=9;});
        click(8);
        run(()->{shot="journal-answer";});
        run(()->{pointer=false;});
    }
    private void post(){
        var monitor=new BlockPos(84,62,189);
        var alarm=monitor.east();
        var trigger=new BlockPos(87,62,191);
        var gate=new BlockPos(82,61,192);
        var lamp=new BlockPos(82,63,194);
        var battery=new BlockPos(82,61,196);
        int[] frame={0};
        run(()->{
            pointer=true;select(0);hand(ItemStack.EMPTY);p.setGameMode(GameType.SURVIVAL);
            view(89.5,61,195.55,89.5,62,198.41);delay=60;
        });
        run(()->{
            railReport();
            check((node(new BlockPos(87,61,195)).dial()&15)==3,"pedestrian or broken beam on transport-only track");
            for(int x:new int[]{81,89}){
                check(car(x).getZ()>202 && node(new BlockPos(x-1,61,202)).localRate()>0,"silent track at start");
                check(node(new BlockPos(x-3,62,192)).localRate()>0,"no depot camera");
            }
            check(lit(lamp) && !GateBlock.open(w.getBlockState(gate)),"initial local supply");
            view(85.45,61,185.55,85.5,62.63,189.5);delay=10;
        });
        run(()->{shot="post";});
        run(()->{view(87.49,61,186.28,87.5,62.48,188.93);delay=8;});
        click(8);
        run(()->{
            check((node(trigger).dial()&4)!=0,"dispatch contact");
            view(84.52,61,186.5,84.5,62.5,189.5);delay=8;
        });
        click(10);
        run(()->{
            check(p.containerMenu instanceof StationMenu && p.containerMenu.clickMenuButton(p,StationMenu.ON_CALL),"dispatch call");
            delay=92;
        });
        run(()->{
            railReport();viewCheck(0,true);
            check(car(89).getZ()<193 && car(81).getZ()>202 && "Морской".equals(reading.getString("name"))
                  && reading.contains("callAge") && (node(alarm).dial()&4)!=0,"first call at decoy siding");
            frame[0]=Arrays.hashCode(reading.getByteArray("rgb"));
            shot="ui-decoy";
        });
        run(()->{delay=184;});
        run(()->{
            railReport();viewCheck(0,true);
            check(car(81).getZ()<193 && "Медный".equals(reading.getString("name")) &&
                reading.contains("callAge") && (node(alarm).dial()&4)!=0,"second live call for cargo");
            check(!reading.contains("inventory") && !reading.contains("items") && !reading.contains("cargo") &&
                Arrays.hashCode(reading.getByteArray("rgb"))!=frame[0],"new pixels without cargo metadata");
            frame[0]=Arrays.hashCode(reading.getByteArray("rgb"));
            shot="ui-cargo";
        });
        var packet=new ItemStack[]{ItemStack.EMPTY};
        run(()->{
            // Comparing two views with different contents establishes that the
            // outside alone determines the image. Restore the same stack.
            var stock=(Container)car(81);packet[0]=stock.removeItemNoUpdate(0);delay=14;
        });
        run(()->{
            viewCheck(0,true);
            var stock=(Container)car(81);stock.setItem(0,packet[0]);
            check(Arrays.hashCode(reading.getByteArray("rgb"))==frame[0],"inventory changed image");
            pass("a personal alarm followed two different working lenses on sequential rail arrivals");
            view(89.5,61,188.75,89.5,61.5,190.99);delay=9;
        });
        click(69);
        run(()->{
            railReport();check(car(89).getZ()>202 && car(81).getZ()<193,"return only one car");
            view(84.64,61,192.5,82.48,61.77,192.5);delay=9;
        });
        click(13);
        run(()->{
            check(GateBlock.open(w.getBlockState(gate)),"open side hatch");
            view(84.43,61,192.55,81.54,61.39,car(81).getZ());delay=7;
        });
        run(()->{shot="parcel";});
        click(9);
        run(()->{
            check(p.containerMenu instanceof ChestMenu && p.containerMenu.getSlot(0).getItem().is(Items.HONEY_BOTTLE),
                "physical collection from cart");
            p.containerMenu.clicked(0,1,ClickType.SWAP,p);
            p.closeContainer();
            check(p.getInventory().getItem(1).is(Items.HONEY_BOTTLE) && p.getInventory().getItem(1).getCount()==2,"two bottles");
            view(84.72,61,193.52,82.57,62.49,193.5);delay=6;
        });
        click(23);
        run(()->{
            check(!lit(lamp) && !GateBlock.open(w.getBlockState(gate)) && node(battery).charge()>0 && node(gate).localRate()>0,
                "hand isolation protects supply");
            view(81.5,61,188.65,81.5,61.5,190.99);delay=8;
        });
        click(70);
        run(()->{
            railReport();
            check(car(81).getZ()>202 && car(89).getZ()>202,"cars parked for next dispatch");
            check(!((Container)car(81)).getItem(0).is(Items.HONEY_BOTTLE) &&
                p.getInventory().getItem(1).getCount()==2,"no duplicate after return");
            pointer=false;pass("physical counter, returned decoy and post, changed loads, reset without free rewards");
            view(75.52,61,45.48,75.51,60.98,49.58);delay=19;
        });
        run(()->{
            hand(new ItemStack(w.getBlockState(new BlockPos(76,61,51)).getBlock()));delay=44;
        });
        run(()->{shot="field-plan";});
        run(()->{
            select(8);delay=7;
        });
        run(()->{p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);shot="guide";});
    }
    private void lot(){
        var generator=new BlockPos(32,62,40);
        var lamp=new BlockPos(32,62,36);
        var lock=new BlockPos(32,61,38);
        var gap=generator.below();
        run(()->{
            p.setGameMode(GameType.SURVIVAL);
            pointer=true;select(0);hand(ItemStack.EMPTY);
            view(37.88,61,38.52,32.4,62.88,38.52);delay=60;
        });
        run(()->{
            check(!lit(lamp) && !GateBlock.open(w.getBlockState(lock)) && w.getBlockState(gap).isAir(),"cold locked builder's stall");
            shot="depot";
        });
        run(()->{view(35.37,61,38.5,32.5,61.74,38.5);delay=7;});
        click(11);
        run(()->{
            check(!GateBlock.open(w.getBlockState(lock)) && p.containerMenu==p.inventoryMenu,"door admitted before repair");
            view(35.37,61,37.5,32.6,61.59,37.5);delay=9;
        });
        click(9);
        run(()->{
            check(p.containerMenu instanceof ChestMenu,"builder supply barrel");
            p.containerMenu.clicked(0,0,ClickType.SWAP,p);
            p.closeContainer();
            check(p.getMainHandItem().getItem()==kit("cable_standard").getItem() && p.getMainHandItem().getCount()==1,"one loose section");
            view(35.38,61,40.5,32.57,61,40.5);delay=11;
        });
        run(()->{shot="field-bridge";});
        click(13);
        run(()->{
            check(p.getMainHandItem().isEmpty() && node(gap).type()==PowerType.CABLE,"repair at the copper pad");
            view(35.37,61,40.5,32.5,62.43,40.5);delay=11;
        });
        run(()->{useHeld=true;tap=true;delay=94;});
        run(()->{
            useHeld=false;
            pass("dynamo with lamp "+node(generator).charge()+" FE / light "+lit(lamp));
            check(node(generator).charge()>0 && lit(lamp),"one patch supplies lamp and lock");
            view(35.37,61,36.5,32.5,62.43,36.5);delay=34;
        });
        run(()->{check(!lit(lamp),"lamp and lock consume a short charge");});
        click(12);
        run(()->{view(35.37,61,40.5,32.5,62.43,40.5);delay=8;});
        run(()->{useHeld=true;tap=true;delay=158;});
        run(()->{
            useHeld=false;
            pass("dynamo with lamp switched off "+node(generator).charge()+" FE");
            check(!lit(lamp) && node(generator).charge()>115,"load shedding gives usable reserve");
            view(35.37,61,38.5,32.5,61.74,38.5);delay=7;
        });
        click(12);
        run(()->{
            check(GateBlock.open(w.getBlockState(lock)),"open door on residual FE");
            view(34.84,61,38.5,31.7,61.44,38.5);delay=7;
        });
        run(()->{shot="depot-open";});
        click(8);
        run(()->{
            check(p.containerMenu instanceof ChestMenu,"reach barrel through an open leaf");
            var menu=p.containerMenu;
            for(var entry:Map.of(0,"core",1,"vault",2,"battery",3,"cable",4,"last_seal",13,"trip",14,"bell").entrySet())
                check(menu.getSlot(entry.getKey()).getItem().getItem()==kit(entry.getValue()+"_standard").getItem(),"wrong part "+entry);
            var data=menu.getSlot(2).getItem().get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            check(data!=null && data.copyTag().getInt("remaining_fe")==70000,"no start reserve");
            for(int i=0;i<5;i++)menu.clicked(i,i,ClickType.SWAP,p);
            check(p.getMainHandItem().getItem()==kit("core_standard").getItem(),"take an actual core");
            p.closeContainer();pointer=false;delay=120;
        });
        run(()->{
            check(!GateBlock.open(w.getBlockState(lock)) && !lit(lamp),"door shut normally");
            pass("physical vacant-lot challenge in survival, manual repair, door, cache and finite light");
            kitOn(0,HUB);use(HUB);Scenario.click(p,"Закрепить");p.closeContainer();
            delay=12;
        });
        run(()->{
            kitOn(1,BOX);use(BOX);Scenario.click(p,"Закрепить");p.closeContainer();
            check(RaidPolicy.permits(p,BOX,RaidPolicy.Action.WITHDRAW),"builder's vault");
            kitOn(2,POWER);kitOn(3,POWER.west());kitOn(4,SEAL);
            select(0);view(39.1,61,44.88,39.1,62.2,50);delay=36;
        });
        run(()->{
            check(node(POWER).charge()>0 && node(POWER).charge()<=70000 && node(SEAL).face()==PowerNode.Face.LIVE
                && p.getInventory().getItem(3).getCount()==11,"first circuit runs on one kit");
            pass("same survival kit used to register the home, secure a real vault and feed the seal");
            shot="start-camp";
        });
        run(()->{
            select(8);delay=5;
        });
        run(()->{p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);shot="guide";});
    }
    private void estate(){
        run(()->{
            select(0);p.setGameMode(GameType.SURVIVAL);
            hand(ItemStack.EMPTY);facing(HUB);delay=80;
        });
        run(()->{
            hand(kit("core_standard"));
            var hit = new BlockHitResult(Vec3.atCenterOf(HUB.below()).add(0,.5,0),Direction.UP,HUB.below(),false);
            p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
            hand(ItemStack.EMPTY);use(HUB);Scenario.click(p,"Закрепить");p.closeContainer();delay=9;
        });
        run(()->{
            facing(BOX);hand(kit("vault_standard"));
            var hit = new BlockHitResult(Vec3.atCenterOf(BOX.below()).add(0,.5,0),Direction.UP,BOX.below(),false);
            p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
            hand(ItemStack.EMPTY);use(BOX);Scenario.click(p,"Закрепить");p.closeContainer();
            check(RaidPolicy.permits(p,BOX,RaidPolicy.Action.WITHDRAW),"estate registered");
        });
        run(()->{
            hand(new ItemStack(Items.DIAMOND,4));use(BOX);Scenario.click(p,"Вложить");
            var menu=(Panel)p.containerMenu;
            check(menu.clickMenuButton(p,menu.code(0,true)),"physical safe deposit");p.closeContainer();
            facing(POWER);
            var charged=kit("battery_standard");
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                charged,t->t.putInt("remaining_fe",382000));
            hand(charged);
            var hit=new BlockHitResult(Vec3.atCenterOf(POWER.below()).add(0,.5,0),Direction.UP,POWER.below(),false);
            p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
            place(POWER.west(),"cable_standard");place(POWER.west(2),"cable_standard");
            place(SEAL,"last_seal_standard");
            place(SEAL.west(),"watch_standard");
            place(new BlockPos(34,61,48),"last_seal_phineas");
            place(new BlockPos(34,61,49),"last_seal_despicable");
            hand(ItemStack.EMPTY);facing(SEAL);delay=35;
        });
        run(()->{
            System.out.println("FROSTBASES HOUSE proof powered "+node(SEAL).face()+" owner "+w.getBlockState(SEAL));
            check(node(SEAL).face()==PowerNode.Face.LIVE,"seal live before construction");
            hand(new ItemStack(Items.ENDER_EYE,4));use(SEAL);
            check(p.containerMenu instanceof StationMenu,"seal menu");delay=6;
        });
        run(()->{
            boolean ok=p.containerMenu.clickMenuButton(p,StationMenu.CENSUS);
            System.out.println("FROSTBASES HOUSE initial census "+ok);
            check(ok && !p.containerMenu.clickMenuButton(p,StationMenu.ACCEPT),"preview and immediate action guard");
            p.closeContainer();hand(ItemStack.EMPTY);
            wall(FRIEND,Items.BRICKS);
            facing(FRIEND);hand(kit("builders_chalk"));
            p.setShiftKeyDown(true);try{use(FRIEND);}finally{p.setShiftKeyDown(false);}
            p.setItemInHand(InteractionHand.OFF_HAND,kit("builders_chalk"));
            wall(COMMON,Items.SMOOTH_STONE);
            p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
            wall(REMADE,Items.BRICKS);
            // Old cellar and public barrel are outside the witness list.
            var box=new BlockPos(50,61,44);
            w.setBlockAndUpdate(box,net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState());
            ((Container)w.getBlockEntity(box)).setItem(0,new ItemStack(Items.EMERALD,11));
            place(new BlockPos(38,61,43),"hatch_standard");
        });
        for(int layer=0;layer<=3;layer++){
            int y=61+layer;
            run(()->{
                for(int x=32;x<=45;x++){
                    for(int z=43;z<=53;z++){
                        if(x!=32 && x!=45 && z!=43 && z!=53)continue;
                        if(z==43 && y<63 && x>=38 && x<=41)continue;
                        var pos=new BlockPos(x,y,z);
                        boolean support=(x==32 || x==45) && (z==43 || z==53 || z==48) ||
                            (z==43 || z==53) && (x==37 || x==42);
                        boolean glass=y>61 && y<64 && !support && (z!=43 || x<37 || x>42);
                        if(pos.equals(MASON))buildAt(pos,kit("steel"));
                        else wall(pos,support?Items.STRIPPED_SPRUCE_LOG:y==61?Items.DEEPSLATE_BRICKS:
                            glass?Items.LIGHT_BLUE_STAINED_GLASS:y==64?Items.DARK_OAK_PLANKS:Items.SPRUCE_PLANKS);
                    }
                }
                facing(SEAL);delay=2;
            });
        }
        for(int step=0;step<4;step++){
            int layer=step;
            run(()->{
                int y=65+layer,lo=43+layer,hi=53-layer;
                for(int x:List.of(32,45))
                    for(int z=lo;z<=hi;z++)wall(new BlockPos(x,y,z),z==48?Items.STRIPPED_SPRUCE_LOG:Items.SPRUCE_PLANKS);
                for(int z:new int[]{lo,hi})for(int x=33;x<45;x++)wall(new BlockPos(x,y,z),Items.DEEPSLATE_TILES);
                if(layer==0)for(int z:new int[]{42,54})for(int x=32;x<=45;x++)wall(new BlockPos(x,y,z),Items.DEEPSLATE_TILES);
                if(layer==3)for(int z=lo+1;z<hi;z++)for(int x=33;x<45;x++)wall(new BlockPos(x,y,z),Items.DEEPSLATE_TILES);
                facing(SEAL);delay=2;
            });
        }
        run(()->{
            for(int x:new int[]{33,37,43,44}){
                wall(new BlockPos(x,61,52),Items.STONE_BRICKS);
                wall(new BlockPos(x,62,52),Items.LANTERN);
            }
            for(int x:new int[]{33,44}){
                wall(new BlockPos(x,61,44),Items.STRIPPED_DARK_OAK_LOG);
                wall(new BlockPos(x,62,44),Items.LANTERN);
            }
            facing(SEAL);hand(ItemStack.EMPTY);delay=10;
        });
        photo("seal",42.49,61,45.97,41.43,61.63,48.48);
        photo("estate",45.11,63.41,31.72,39.12,63.93,47.26);
        run(()->{
            facing(SEAL);hand(new ItemStack(Items.ENDER_EYE,6));use(SEAL);delay=8;
        });
        run(()->{check(p.containerMenu.clickMenuButton(p,StationMenu.CENSUS),"preview");delay=35;});
        run(()->{
            check(!p.containerMenu.clickMenuButton(p,StationMenu.ACCEPT) && p.getMainHandItem().getCount()==6,"cannot skip confirmation time");
            shot="ui-seal";
        });
        run(()->{
            check(p.containerMenu.clickMenuButton(p,StationMenu.ABORT),"free cancel draft");
            p.closeContainer();
            p.setGameMode(GameType.CREATIVE);
            hand(ItemStack.EMPTY);p.getInventory().setItem(1,new ItemStack(Items.ENDER_EYE,8));
            p.getInventory().setItem(2,kit("builders_chalk"));
            p.inventoryMenu.broadcastChanges();
            view(40.43,61,39.95,40.5,62.76,44.94);
            pass("house constructed by player, private, common, anchor, charged machines; draft refused early commit");delay=12;
        });
    }
    private void sealTrial(){
        var powered=new BlockPos(38,61,49);
        run(()->{
            select(0);p.setGameMode(GameType.SURVIVAL);
            hand(new ItemStack(Items.ENDER_EYE,6));facing(SEAL);delay=42;
        });
        run(()->{
            check(w.getBlockState(MASON).getBlock().asItem()==kit("steel").getItem(),"actual fortification survives reload");
            check(w.getBlockState(FRIEND).is(net.minecraft.world.level.block.Blocks.BRICKS),"shared chalk");
            use(SEAL);delay=8;
        });
        run(()->{
            check(!p.containerMenu.clickMenuButton(p,StationMenu.CENSUS) && p.getMainHandItem().getCount()==6,"no tender");
            check(reading.contains("map") && reading.getInt("walls")>100,"automatic demolition map");
            p.closeContainer();place(powered,"generator_standard");
            hand(new ItemStack(Items.COAL));use(powered);
            check(p.getMainHandItem().isEmpty(),"leave real fuel in idle generator");
            var item=new net.minecraft.world.entity.item.ItemEntity(w,38.5,62.12,49.5,new ItemStack(Items.CLAY_BALL,7));
            item.setNeverPickUp();w.addFreshEntity(item);
            facing(SEAL);hand(Part.CASSETTE.stack());use(SEAL);
            check(p.containerMenu instanceof StationMenu && p.getMainHandItem().isEmpty(),"cassette is seated");
            shot="ui-loaded";
        });
        run(()->{
            check(p.containerMenu.clickMenuButton(p,StationMenu.CENSUS),"lift safety");
            check(!p.containerMenu.clickMenuButton(p,StationMenu.ACCEPT),"same tick rejected");
            delay=8;
        });
        run(()->{check(reading.getInt("stage")==1 && !reading.contains("impact"),"map and live interlock");shot="ui-armed";});
        run(()->{
            check(p.containerMenu.clickMenuButton(p,StationMenu.ACCEPT),"confirm owner");
            check(!p.containerMenu.clickMenuButton(p,StationMenu.ACCEPT),"duplicate");
            shot="ui-abort";
        });
        run(()->{
            check(!p.containerMenu.clickMenuButton(p,StationMenu.ACCEPT),"stale button");
            p.closeContainer();use(SEAL);delay=11;
        });
        run(()->{
            check((node(SEAL).dial()&4)==0 && !w.getBlockState(MASON).isAir(),"owner cancelled");
            check((node(SEAL).dial()&1<<22)!=0,"cassette still seated");
            pass("persisted claim, automatic plan, interlock, cancelled without losing a cartridge");
            use(SEAL);delay=8;
        });
        run(()->{check(p.containerMenu.clickMenuButton(p,StationMenu.CENSUS),"second safety");delay=6;});
        run(()->{
            check(p.containerMenu.clickMenuButton(p,StationMenu.ACCEPT),"real countdown");
            p.closeContainer();delay=26;
        });
        run(()->{
            check((node(SEAL).dial()>>11&7)==2 && p.getMainHandItem().isEmpty(),"warning on empty hands");
            w.removeBlock(REMADE,false);
            w.setBlockAndUpdate(REMADE,net.minecraft.world.level.block.Blocks.BRICKS.defaultBlockState());
            wall(new BlockPos(49,61,44),Items.OBSIDIAN);
            p.getInventory().setItem(22,new ItemStack(Items.EMERALD,13));
            view(40.44,61,39.27,40,63,45.33);
            pause.accept(true);amount=node(POWER).charge();delay=34;
        });
        run(()->{
            check(node(POWER).charge()==amount && !w.getBlockState(MASON).isAir(),"session pause");
            pause.accept(false);delay=22;
        });
        run(()->{
            check((node(SEAL).dial()>>11&7)==2,"resumed warning");
            pass("replacement plus moved player, frozen draw during session pause, countdown resumes before save");
            shot="field-countdown";
        });
    }
    private void controlTrial(){
        sealTrial();
        run(()->{
            view(41.55,61,46.19,41.5,61.53,48.5);
            p.getInventory().clearContent();
            p.removeAllEffects();p.setHealth(p.getMaxHealth());
            check(p.getArmorValue()==0 && p.getHealth()>=20,"unarmoured subject");
            delay=1040;
        });
        run(()->{
            check(!p.isAlive(),"direct fatal hazard, remaining "+p.getHealth());
            check(!(w.getBlockEntity(new BlockPos(38,61,49)) instanceof PowerNode),"fuel and loose drops did not brace the generator");
            var loose=w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new AABB(SEAL).inflate(9));
            int fuel=0,clay=0;
            for(var entity:loose){
                var item=entity.getItem();
                if(item.is(Items.COAL))fuel+=item.getCount();
                if(item.is(Items.CLAY_BALL))clay+=item.getCount();
            }
            check(fuel==1 && clay==7,"loose items and pending fuel preserved once "+fuel+" "+clay);
            check(!w.getBlockState(BOX).isAir() && !w.getBlockState(FRIEND).isAir(),"safe and shared work protected");
            System.out.println("FROSTBASES CHUNKS "+w.hasChunkAt(SEAL)+" ticking="+w.shouldTickBlocksAt(ChunkPos.asLong(SEAL))+
                " paused="+w.getServer().isPaused()+" time="+w.getGameTime()+" owner removed="+p.isRemoved());
            revive=true;
            delay=40;
        });
        run(()->{
            var next=w.getServer().getPlayerList().getPlayer(p.getUUID());
            check(next!=null && next!=p && next.isAlive(),"actual respawn");
            next.setGameMode(GameType.CREATIVE);
            next.teleportTo(40.44,61,39.27);
            delay=425;
        });
        run(()->{
            check(!(w.getBlockEntity(SEAL) instanceof PowerNode),"collapse completes across death and respawn");
            pass("unarmoured direct exposure fatal, fuel dropped once, safe and unowned work survived");
        });
    }
    private void ashes(){
        Map<UUID,ItemStack> existing=new HashMap<>();
        run(()->{select(0);view(40.56,61,38.01,39.73,63,47);delay=64;});
        run(()->{
            check((node(SEAL).dial()>>11&7)==2 && !w.getBlockState(MASON).isAir(),"server restored warning");
            for(var item:w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new AABB(SEAL).inflate(15)))
                existing.put(item.getUUID(),item.getItem().copy());
            pass("remaining countdown survived a real save and reopen");
            view(40.44,61,46.6,41.45,61.63,48.5);
            p.getFoodData().setFoodLevel(13);
            p.setHealth(p.getMaxHealth());
            delay=120;
        });
        run(()->{
            steps.addFirst(new Runnable(){
                int age;
                public void run(){
                    if(p.getHealth()<p.getMaxHealth()){
                        check(p.isAlive() && p.getHealth()>=p.getMaxHealth()-16.01f && p.getHealth()<=p.getMaxHealth()-6,"exposed impact substantial and capped");
                        pass("owner exposed inside took "+(p.getMaxHealth()-p.getHealth())+" damage");
                        view(43.27,61,34.63,39.12,63.4,47.26);delay=10;
                        return;
                    }
                    check(age++<260,"no impact before end");
                    steps.addFirst(this);delay=3;
                }
            });
        });
        run(()->{shot="collapse";});
        run(()->{delay=164;});
        run(()->{
            var wreck=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(ResourceLocation.parse("frostbases:rubble"));
            int heaps=0;
            for(var v:BlockPos.betweenClosed(new BlockPos(32,61,43),new BlockPos(45,68,53)))
                if(w.getBlockState(v).is(wreck))heaps++;
            check(heaps>=10,"visible ruins after actual losses");
            pass("ruin sites "+heaps+" health after all impacts "+p.getHealth());
            check(p.isAlive() && p.getHealth()>=p.getMaxHealth()-16.01f,"one wave per player");
            for(var there:List.of(SEAL,POWER,POWER.above(),MASON,SEAL.west(),new BlockPos(38,61,43),
                    new BlockPos(38,62,43),new BlockPos(37,64,43),new BlockPos(42,68,48),new BlockPos(32,64,50)))
                check(w.getBlockState(there).isAir() || w.getBlockState(there).is(wreck),"undamaged survivor "+there+" "+w.getBlockState(there));
            for(var there:List.of(FRIEND,COMMON,REMADE,BOX,HUB,new BlockPos(31,64,50),new BlockPos(49,61,44),new BlockPos(51,63,52)))
                check(!w.getBlockState(there).isAir(),"unrelated block "+there);
            var container=(Container)w.getBlockEntity(new BlockPos(50,61,44));
            check(container.getItem(0).getCount()==11 && p.getInventory().getItem(22).getCount()==13,"barrel and player's own inventory");
            var stray=w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new AABB(SEAL).inflate(15));
            for(var item:stray)check(existing.containsKey(item.getUUID()) && ItemStack.matches(existing.get(item.getUUID()),item.getItem()),
                "new or duplicated drop during disposal "+item.getItem());
            System.out.println("FROSTBASES ITEMS pre-existing "+existing.size()+" now "+stray.size());
            pass("actual home, armour, multis, wiring, alarm and controller consumed. Shared, replaced, new, older, safe, barrel and inventory intact");
        });
        photo("ashes",44.77,61,37.28,39.12,61.94,47.26);
        run(()->{
            facing(BOX);hand(ItemStack.EMPTY);use(BOX);
            check(p.containerMenu instanceof Panel,"safe still anchored");
            var panel=(Panel)p.containerMenu;
            check(panel.clickMenuButton(p,panel.code(0)),"vault access");
            p.closeContainer();
            check(p.getInventory().countItem(Items.DIAMOND)==3,"safe keeps three diamonds");
            pass("same physical safe returned its exact deposit while core damaged");
        });
    }
    private void journal(){
        run(()->{
            siteRecipes();select(0);
            var input=net.minecraft.world.item.crafting.CraftingInput.of(1,2,
                List.of(new ItemStack(Items.COPPER_INGOT),new ItemStack(Items.BOOK)));
            var r=w.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,input,w).orElseThrow();
            check(r.id().equals(ResourceLocation.fromNamespaceAndPath("frostbases","mechanics_journal")),"journal recipes collide");
            var product=r.value().assemble(input,w.registryAccess());
            check(product.is(Items.WRITTEN_BOOK),"ordinary book");hand(product);delay=10;
        });
        run(()->{p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);shot="journal";});
        run(()->pass("mechanic journal crafted in a 1 by 2 grid, read, and navigated"));
    }
    private void crossing(){
        var plate=new BlockPos(148,61,38);
        var other=plate.west(4);
        var relay=new BlockPos(146,61,41);
        var lamp=relay.north(2).below();
        run(()->{ select(0);hand(ItemStack.EMPTY);p.setGameMode(GameType.SURVIVAL);
            view(146.5,61,35.6,146.5,61.2,39.5);delay=26; });
        run(()->{
            check((node(relay).dial()&2)!=0 && !lit(lamp),"crossing at rest");
            view(144.5,61,38.5,146.5,61.6,39.5);delay=7;
        });
        run(()->{
            check(w.getBlockState(other).getValue(BlockStateProperties.POWERED),"B pressed");
            view(148.5,61,38.5,146.5,61.6,39.5);delay=7;
        });
        run(()->{
            check(!lit(lamp),"leaving B to A must not trip the approach lamp");
            view(149.6,61,38.5,146.5,61.6,39.5);delay=25;
        });
        run(()->{view(148.5,61,38.5,146.5,61.6,39.5);delay=6;});
        run(()->{
            int flags=node(relay).dial();
            check((flags>>11&7)==4 && !lit(lamp) && w.getBlockState(plate).getValue(BlockStateProperties.POWERED),"relay waits for B "+flags);
            view(144.5,61,38.5,146.5,61.6,39.5);delay=5;
        });
        run(()->{
            check(lit(lamp) && node(relay).moving(),"A then B for incoming traffic");
            pass("walking over the two pressure plates in reverse stays quiet; incoming pair powers lamp");
        });
        photo("passage",146.5,61,32.4,146.5,62.76,39.4);
        run(()->{view(145.57,61,39.33,146.55,61.56,41.42);delay=40;});
        run(()->{
            check(!lit(lamp),"directional pulse ended");
            hand(new ItemStack(Items.CLOCK));use(relay);delay=8;
        });
        run(()->{
            check((node(relay).dial()>>7&15)==10,"flip direction using clock");
            hand(ItemStack.EMPTY);p.setShiftKeyDown(true);try {use(relay);}finally{p.setShiftKeyDown(false);}
            check(p.containerMenu instanceof StationMenu,"read pins");delay=6;
        });
        run(()->{shot="ui-passage";});
        run(()->{view(144.5,61,38.5,146.5,61.6,39.5);delay=5;});
        run(()->{view(148.5,61,38.5,146.5,61.6,39.5);delay=5;});
        run(()->{
            check(lit(lamp),"reversed sequence");
            view(149.6,61,38.5,146.5,61.6,39.5);delay=36;
        });
        run(()->{view(144.5,61,38.5,146.5,61.6,39.5);delay=51;});
        run(()->{view(148.5,61,38.5,146.5,61.6,39.5);delay=6;});
        run(()->{
            check(!lit(lamp),"expired signal paired");
            pass("clock reversed two real inputs and an expired first contact cannot pair");
            p.setGameMode(GameType.CREATIVE);
        });
    }

    private void homes(){
        var door=new BlockPos(26,62,154);
        var bell=new BlockPos(22,62,156);
        var beam=new BlockPos(74,62,159);
        var desk=new BlockPos(81,62,166);
        var screen=desk.east();
        var outer=new BlockPos(141,61,151);
        var inner=new BlockPos(141,61,162);
        var firstDesk=new BlockPos(142,62,156);
        var lastDesk=firstDesk.east(2);
        run(()->{
            check(p.position().distanceTo(new Vec3(126.47,61,44.1))<2 && p.getInventory().getFreeSlot()>=0,"arrival and empty space");
            delay=40;
        });
        photo("arrival",126.47,61,44.1,126.5,62.59,50.4);
        photo("workbench",124.56,61.07,46.19,125.45,62.56,50.39);
        photo("supply",131.72,61,41.08,132,62.26,44.54);
        photo("pumproom",103.7,61.05,46.65,103.9,63.43,51.55);
        crossing();
        run(()->{select(0);hand(ItemStack.EMPTY);view(26.5,62,151.8,26.5,63,154.5);delay=78;});
        run(()->{use(door.above());delay=7;});
        run(()->{
            check(GateBlock.open(w.getBlockState(door)) && (node(bell).dial()&4)!=0 && node(bell).localRate()==0,
                "passive cabin circuit "+node(bell).dial()+" trip="+node(door.west()).dial());
            pass("a mechanical door over an unpowered cable rang the distant entry bell");
        });
        photo("scout",25.42,62,158.89,22.26,62.71,155.95);
        run(()->{view(30.46,62,166.4,30.5,63,164.5);use(new BlockPos(30,62,164));delay=20;});
        run(()->{
            check(GateBlock.open(w.getBlockState(new BlockPos(30,62,164))),"rear escape");
            view(78.5,61,159.42,78.5,62,164);delay=80;
        });
        run(()->{
            check((node(beam).dial()&6)==6 && (node(desk).dial()&4)!=0 && node(desk).localRate()>0,
                "powered crossing "+node(beam).dial()+" -> "+node(desk).dial());
            pass("solar workshop caught a crossing on the silent circuit");
            facing(screen);use(screen);delay=16;
        });
        run(()->{
            check(p.containerMenu instanceof StationMenu && ((StationMenu)p.containerMenu).type==PowerType.VIEWER,"actual monitor");
            shot="ui-mountain";
        });
        photo("studio",78.87,61,162.83,81.97,62.49,166.48);
        run(()->{view(141.51,61,148.58,141.51,62,151.5);delay=75;});
        run(()->{use(outer);delay=14;});
        run(()->{
            check(GateBlock.open(w.getBlockState(outer)) && (node(firstDesk).dial()&4)!=0 &&
                (node(lastDesk).dial()&4)==0,"front alarm, second line quiet "+node(firstDesk).dial()+" "+node(lastDesk).dial());
            view(141.48,61,159.43,141.5,62,162.4);use(inner);delay=12;
        });
        run(()->{
            check(GateBlock.open(w.getBlockState(inner)) && (node(lastDesk).dial()&4)!=0,"second alarm");
            pass("outer and inner doors drove distinct desks");
        });
        photo("dual",143.54,61,152.61,143.84,62.55,156.5);
        run(()->{
            var at=new BlockPos(145,62,171);
            view(145.41,61,169.14,145.5,62.5,171.5);
            check(node(at.west().above()).localRate()>0,"exit lamp");
            use(at);delay=16;
        });
        run(()->{
            var post=new BlockPos(144,63,171);
            check(node(post).localRate()==0 && node(post.east().south()).localRate()>0,"independent emergency circuit");
            pass("rear emergency isolation without losing its reserve");
            select(8);delay=12;
        });
        run(()->{
            check(p.getInventory().getItem(12).get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT)!=null,"survival book in welcome kit");
            p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);shot="guide";
        });
    }
    private void workload(boolean soak){
        var desk=new BlockPos(125,62,50);
        var lab=new NightLoad[1];
        run(()->{
            select(0);hand(ItemStack.EMPTY);p.setGameMode(GameType.SURVIVAL);
            view(125.5,61,47.73,125.5,62.52,50.35);delay=68;
        });
        run(()->{
            lab[0]=new NightLoad(w);
            use(desk);check(p.containerMenu instanceof StationMenu,"monitor");delay=155;
        });
        run(()->{
            viewCheck(1,true);
            lab[0].measure("shop",reading.getInt("seq"));
            reserveBefore=reading.getInt("seq");
        });
        for(int i=0;i<20;i++){int index=i;run(()->lab[0].row(index));}
        if(soak)run(()->{lab[0].seedSuppliesForSoak();delay=148;});else run(()->delay=148);
        run(()->{
            viewCheck(1,true);
            check(reading.getInt("seq")>reserveBefore+8,"camera starved");
            lab[0].measure("20-circuits",reading.getInt("seq"));
            reserveBefore=reading.getInt("seq");
        });
        if(soak)for(int minute=1;minute<=8;minute++){
            int lap=minute;
            run(()->delay=1200);
            run(()->{
                viewCheck(1,true);
                int seq=reading.getInt("seq");check(seq>reserveBefore+15,"live camera slowed or stalled during soak");
                lab[0].measure("soak-minute-"+lap,seq);lab[0].telemetry(lap);reserveBefore=seq;
            });
        }
        run(()->{p.closeContainer();delay=15;});
        run(()->{
            lab[0].verifyClosed();
            pass("240 live sensors, 240 cables, 20 accumulators, feed and clean release");
        });
    }

    /** A player uses the optional brew station in survival. No direct fluid writes,
     * potion injection or dependence on Aspect Alchemy classes. */
    private void kettle(){
        var flask=new BlockPos(103,62,51);
        var pump=flask.above();var reservoir=pump.above();var wheel=reservoir.east();
        var pot=pump.west();
        var measure=net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE;
        var potion=net.minecraft.core.component.DataComponents.POTION_CONTENTS;
        run(()->{
            pointer=true;select(2);view(103.2,61,48.69,102.49,63.4,51.25);delay=62;
        });
        run(()->{
            check(w.getBlockState(pot).is(net.minecraft.world.level.block.Blocks.CAULDRON) &&
                    p.getMainHandItem().is(Items.WATER_BUCKET) && p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,
                    "lab player starts in survival with fresh supplies");
            check((node(flask).dial()&1)==0,"tap must not arm a prepared flask");
        });
        click(11);
        run(()->{check(p.getMainHandItem().is(Items.BUCKET),"water in pot"); select(3);delay=6;});
        click(9);
        run(()->{check(p.getMainHandItem().isEmpty(),"first aspect");select(4);delay=6;});
        click(123);
        run(()->{
            check(p.getMainHandItem().isEmpty(),"second aspect");
            var tank=w.getCapability(Capabilities.FluidHandler.BLOCK,pot,Direction.DOWN);
            check(tank!=null,"optional cauldron handler");
            var portion=tank.drain(250,measure);
            System.out.println("FROSTBASES STILL cauldron "+w.getBlockState(pot)+" "+tank.getFluidInTank(0)+" measure="+portion);
            check(tank.getFluidInTank(0).getAmount()==750 && tank.drain(16,measure).isEmpty()
                    && portion.getAmount()==250 && portion.has(potion),"whole portions only");
            view(102.6,61,48.02,103.2,63.4,51.35);shot="kettle";
        });
        run(()->{select(5);view(103.2,61,48.69,102.49,63.4,51.25);delay=7;});
        click(14);
        run(()->{
            var held=p.getMainHandItem();
            var tank=w.getCapability(Capabilities.FluidHandler.BLOCK,pot,Direction.DOWN);
            System.out.println("FROSTBASES STILL bottled "+held+" "+held.get(potion)+" "+w.getBlockState(pot));
            check(held.is(Items.POTION) && held.has(potion) &&
                    tank.getFluidInTank(0).getAmount()==500,"one bottled, two left in pot");
            view(103.2,61,48.69,103.53,64.33,51.15);delay=9;
        });
        click(47);
        run(()->{
            var inlet=w.getCapability(Capabilities.FluidHandler.BLOCK,reservoir,Direction.DOWN);
            System.out.println("FROSTBASES STILL drain "+inlet.getFluidInTank(0)+" hand="+p.getMainHandItem());
            check(inlet.getFluidInTank(0).getAmount()==250 && node(flask).dial()>>23==0,"metered bottle into the item drain");
            check(p.getMainHandItem().is(Items.GLASS_BOTTLE),"drain returned empty glass");
            select(0);view(103.21,61,48.65,103.6975,62.79875,51.102);delay=9;
        });
        run(()->{shot="field-tap";});
        click(12);
        run(()->{
            check((node(flask).dial() & (ControlFace.TAP_OPEN|3))==(ControlFace.TAP_OPEN|2),
                "real inlet open with FE, release off");
        });
        look(103.76,61,48.85,104.53,64.64,51.35);
        run(()->{useHeld=true; tap=true;delay=52;});
        run(()->{useHeld=false;});
        run(()->{
            var inlet=w.getCapability(Capabilities.FluidHandler.BLOCK,reservoir,Direction.DOWN);
            int left=inlet.getFluidInTank(0).getAmount();
            int doses=node(flask).dial()>>23;
            float speed=w.getBlockEntity(pump).saveWithoutMetadata(w.registryAccess()).getFloat("Speed");
            System.out.println("FROSTBASES STILL end speed="+speed+" fluid="+left+" servings="+doses+" kind="+(node(flask).dial()>>14&31));
            check(speed!=0 && left==0 && doses==3 && (node(flask).dial()>>14&31)==3,"exactly one measure of frailty");
            check((node(flask).dial()&5)==0,"charging a closed dispenser can never start a release");
            pass("a survival player brewed in the Aspect Alchemy cauldron, bottled a measure and turned the Create pump");
        });
        photo("kettle-loaded",103.17,61,47.87,103.03,63.33,51.38);
        look(103.21,61,48.65,103.6975,62.79875,51.102);
        click(10);
        run(()->{check((node(flask).dial() & (ControlFace.TAP_OPEN|3))==0,"turn inlet off without an accidental release");});
        look(103.21,61,48.65,103.316,62.51,51.16);
        click(12);
        run(()->{check((node(flask).dial()&7)==3 && node(flask).dial()>>23==3,"first body click only arms");});
        click(40);
        run(()->{check((node(flask).dial()&7)==7 && node(flask).dial()>>23==2,"second click spent one");});
        photo("violet",104.3,61,47.85,103.15,63.14,51.2);
        look(103.21,61,48.65,103.316,62.51,51.16);
        click(11);
        run(()->{pointer=false;check((node(flask).dial()&7)==0,"close by hand");});
    }

    private void honey(){
        var flask=new BlockPos(103,62,51);
        var pump=flask.above();var reservoir=pump.above();var wheel=reservoir.east();
        var container=new net.neoforged.neoforge.fluids.capability.IFluidHandler[1];
        run(()->{
            select(0);p.setGameMode(GameType.SURVIVAL);
            hand(ItemStack.EMPTY);view(103.8,61,48.68,103.5,64,51.25);delay=73;
        });
        run(()->{
            var honey=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:honey_bucket"));
            hand(new ItemStack(honey));
            touch(reservoir,Direction.NORTH,.54,.35,.08);delay=12;
        });
        run(()->{
            var tank=w.getCapability(Capabilities.FluidHandler.BLOCK,reservoir,Direction.DOWN);
            container[0]=tank;
            check(tank!=null && tank.getFluidInTank(0).getAmount()==1000 &&
                p.getMainHandItem().is(Items.BUCKET),"one honey bucket into physical Create drain");
            hand(ItemStack.EMPTY);touch(wheel,Direction.NORTH,.45,.43,.12);delay=5;
        });
        run(()->{
            var info=w.getBlockEntity(pump).saveWithoutMetadata(w.registryAccess());
            System.out.println("FROSTBASES PUMP initial speed="+info.getFloat("Speed")+" fluid="+container[0].getFluidInTank(0).getAmount());
            check(info.getFloat("Speed")!=0,"shaft turns the pump");
            check(container[0].getFluidInTank(0).getAmount()==1000 && node(flask).dial()>>23==0,"closed intake");
            shot="honey";
        });
        run(()->{
            p.setShiftKeyDown(true);try {use(flask);}finally{p.setShiftKeyDown(false);}
            check(p.containerMenu instanceof StationMenu,"physical consent");delay=8;
        });
        run(()->{
            check(p.containerMenu.clickMenuButton(p,StationMenu.PIPE),"open cap");p.closeContainer();delay=12;
        });
        for(int i=0;i<24;i++)run(()->{
            touch(wheel,Direction.NORTH,.47,.39,.17);delay=4;
        });
        run(()->{
            var info=w.getBlockEntity(pump).saveWithoutMetadata(w.registryAccess());
            int left=container[0].getFluidInTank(0).getAmount();
            int doses=node(flask).dial()>>23;
            System.out.println("FROSTBASES PUMP transfer speed="+info.getFloat("Speed")+" fluid="+left+" servings="+doses);
            check(left==250 && doses==9,"full magazine from exactly 750 mB, one measure retained upstream");
            view(103.91,61.12,47.42,103.98,63.26,51.25);
            shot="honey-full";delay=14;
        });
        run(()->{
            p.setShiftKeyDown(true);try {use(flask);}finally{p.setShiftKeyDown(false);}delay=5;
        });
        run(()->{
            check(p.containerMenu.clickMenuButton(p,StationMenu.PIPE),"close cap");p.closeContainer();delay=15;
        });
        run(()->{use(flask);delay=44;});
        run(()->{
            check(node(flask).dial()>>23==8 && container[0].getFluidInTank(0).getAmount()==250,
                "one serving used, valve closed");
            pass("a hand crank drives the real Create pump, top valve admits three measures and protects the fourth");
        });
    }

    private void notices(){
        var board=new BlockPos(63,62,46);
        var paper=new ItemStack(Items.PAPER,3);
        paper.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Продам три заправки. Меняю на стекло."));
        run(()->{select(0);p.setGameMode(GameType.SURVIVAL);facing(board);hand(paper);delay=65;});
        run(()->{
            use(board);check(p.containerMenu instanceof StationMenu,"read notices");delay=8;
        });
        run(()->{
            check(!p.containerMenu.clickMenuButton(p,StationMenu.REMOVE),"cannot pull someone else's note");delay=5;
        });
        run(()->{check(p.containerMenu.clickMenuButton(p,StationMenu.SIGN),"chose attribution");delay=5;});
        run(()->{check(p.containerMenu.clickMenuButton(p,StationMenu.PIN),"pin paper");delay=7;});
        run(()->{
            check(p.getMainHandItem().getCount()==2 && node(board).dial()>>23==3,"one sheet and three slips");
            check(!p.containerMenu.clickMenuButton(p,StationMenu.PIN),"cooldown");
            check(!p.containerMenu.clickMenuButton(p,StationMenu.PERMIT),"no control");
            pass("physical notices, consent, paper consumed once, throttled");
            shot="ui-notes";
        });
        photo("market",62.73,61,43.89,63.41,62.59,46.84);
        run(()->{
            facing(board);use(board);delay=9;
        });
        run(()->{check(p.containerMenu.clickMenuButton(p,StationMenu.REMOVE),"unpin");delay=9;});
        run(()->{
            check(node(board).dial()>>23==2 && p.getMainHandItem().getCount()==2,"remove own only, no refunds");
            p.closeContainer();pass("other two posts preserved");hand(ItemStack.EMPTY);
        });
        // A blank piece of paper from the inventory. The client types into
        // the actual on-board field, then sends one limited, local slip.
        var fresh=new BlockPos(71,75,66);
        run(()->{workshopFloor();delay=14;});
        run(()->{
            installBench(fresh,"notices_standard");
            p.getInventory().setItem(14,new ItemStack(Items.PAPER,3));
            p.inventoryMenu.broadcastChanges();above(fresh);delay=10;
        });
        run(()->{use(fresh);check(p.containerMenu instanceof StationMenu,"paper desk");delay=9;});
        run(()->{shot="ui-draft";});
        run(()->{shot="ui-bulletin";});
        run(()->{
            check(p.getInventory().getItem(14).getCount()==2 && node(fresh).dial()>>23==1,"one plain sheet");
            check(reading!=null && reading.getString("msg0").equals("Ищу оптику. Дам две обмотки.") &&
                reading.getString("who0").contains("Без подписи") && !reading.getString("who0").contains(p.getGameProfile().getName()),"actual unsigned slip "+reading);
            pass("on-board typing and private submission without an anvil");p.closeContainer();
        });

    }
    private void night(){
        var desk=new BlockPos(126,62,50);
        var beam=new BlockPos(121,62,47);
        var horn=new BlockPos(124,63,50);
        var geo=new BlockPos(122,62,50);
        var watch=new BlockPos(128,63,50);
        var door=new BlockPos(130,61,50);
        var bell=new BlockPos(131,62,51);
        var trip=new BlockPos(131,62,50);
        run(()->{select(0);hand(ItemStack.EMPTY);p.setGameMode(GameType.SURVIVAL);
            view(126.5,61,41.45,126.5,62.2,50);delay=55;});
        run(()->{
            for(var pos:List.of(desk,beam,horn,geo,watch,trip,bell)) {
                var n=node(pos);
                System.out.println("FROSTBASES STATION "+n.type()+" "+n.face()+" "+n.localRate()+" "+n.dial());
                check(n.face()==PowerNode.Face.LIVE,"power or reflector "+pos);
            }
            check(!node(desk).moving(),"quiet sector before crossing");
        });
        photo("outpost",124.75,61,44,126,62.7,50);
        look(126.5,61,47.5,126.5,62.5,50.4);
        run(()->{
            check(node(beam).moving() && node(watch).moving() && node(desk).moving() && node(horn).moving(),"beam watch desk horn");
            check((node(desk).dial()>>11&7)==2,"dual confirmation");
            check(w.getSignal(desk,Direction.NORTH)==15,"desk redstone");
            pass("light path, sight sector, dual confirmation and actual redstone");
        });
        photo("watch-line",126.5,61,47.5,126.5,62.69,50.4);
        run(()->{
            p.setShiftKeyDown(true);try {use(desk);}finally{p.setShiftKeyDown(false);}
            check(p.containerMenu instanceof StationMenu,"desk opens");
            shot="ui-watch";
        });
        run(()->{
            var m=(StationMenu)p.containerMenu;
            check(m.clickMenuButton(p,StationMenu.RESET),"acknowledge alert");
            p.closeContainer();
            view(123.3,61,48.45,122.4,62.64,50);
            w.gameEvent(p,net.minecraft.world.level.gameevent.GameEvent.BLOCK_DESTROY,new BlockPos(123,61,49));
        });
        run(()->{
            check(node(geo).moving(),"vibration input");
            w.removeBlock(beam.below(),false);delay=33;
        });
        run(()->{
            check(!node(beam).moving() && node(beam).face()==PowerNode.Face.DARK,"local cut");
            check((node(desk).dial()&8)!=0,"missing receiver on powered sector");
            pass("geophone, signal lost and isolated reserve");
            view(130.5,61,48.3,130.44,62.49,50.5);delay=8;
        });
        run(()->{use(door);delay=3;});
        run(()->{
            check(node(trip).moving() && node(bell).moving() && node(bell).localRate()==0,"contact and passive bell");
            pass("wooden door and mechanical bell");
        });
        photo("rear-door",130.07,61,53.42,131,62.4,51);
    }

    private void panels() {
        var motor=new BlockPos(110,62,89);
        var lamp=motor.south().above();
        look(114,61,89,110.95,62.43,89);
        photo("start-here",114.3,61,89,110.97,62.53,89);
        // A low click well away from the handle used to switch the entire machine.
        photo("field-case",112.7,61,89.32,111,62.14,89.69);
        click(10);
        run(()->{
            check(!node(motor).armed() && p.containerMenu instanceof PowerMenu,"bottom casing opens service");
            shot="ui-cold";
        });
        run(()->{p.closeContainer(); hand(new ItemStack(Items.COAL,3));});
        photo("field-chute",112.71,61,89.36,110.98,62.42,89.54);
        click(12);
        run(()->{
            check(!node(motor).armed() && p.getMainHandItem().getCount()==2,"one lump, no accidental start");
            pass("body opens; fuel in with no start");
        });
        photo("field-start",112.61,61,89.31,110.988,62.234,89.135);
        run(()->{useHeld=true; tap=true; delay=17;});
        run(()->{
            useHeld=false;
            check(node(motor).armed() && lit(lamp) && p.containerMenu==p.inventoryMenu &&
                p.getMainHandItem().getCount()==2,"precise lever with fuel and held key");
            hand(ItemStack.EMPTY);
            pass("lamp on; held click, no second action");
        });
        photo("field-stop",112.89,61,88.18,110.988,62.234,88.865);
        click(12);
        run(()->{
            check(!node(motor).armed() && p.containerMenu==p.inventoryMenu,"second half, oblique stop");
            pass("second half lever off");
        });
        for (int z:new int[]{94,84}) {
            var other=new BlockPos(110,62,z);
            run(()->hand(new ItemStack(Items.COAL,2)));
            look(112.6,61,z+.25,110.97,62.47,z+.55);
            click(8);
            run(()->{
                check(p.getMainHandItem().getCount()==1 && !node(other).armed(),"fuel "+z);
                hand(ItemStack.EMPTY);
            });
            boolean lab=z==84;
            photo(lab?"field-lab":"field-crew",112.89,61,z+.16,lab?110.951:110.988,
                lab?62.634:62.234,lab?z-.777:z+.135);
            click(12);
            run(()->{
                check(node(other).armed() && lit(other.south().above()),"switch on "+z);
                pass("lamp and handle "+node(other).series());
            });
            photo(lab?"lab-firing":"crew-firing",113.11,61,z-.52,110.91,62.54,z+.16);
            if (lab) run(()->hand(new ItemStack(Items.IRON_PICKAXE)));
            look(112.56,61,z-.67,lab?110.951:110.988,lab?62.752:62.234,lab?z-.563:z-.135);
            click(10);
            run(()->{
                check(!node(other).armed() && p.containerMenu==p.inventoryMenu,"switch off "+z);
                if (lab) check(p.getMainHandItem().is(Items.IRON_PICKAXE) && !p.getMainHandItem().isDamaged(),"tool kept");
            });
        }
    }
    private void leaves() {
        var book=new BlockPos(153,61,87);
        var door=new BlockPos(116,61,79);
        var gate=new BlockPos(75,61,113);
        run(()->{hand(ItemStack.EMPTY);view(153.5,61,83.8,153.5,62.19,87.05);delay=31;});
        photo("field-library",153.5,61,83.95,153.5,62.19,87.05);
        run(()->{useHeld=true; tap=true;delay=20;});
        run(()->useHeld=false);
        run(()->{
            check(GateBlock.open(w.getBlockState(book)),"shelf open");
            check(!node(book).mirrored(),"expected parking side");
        });
        photo("field-shelf",153.68,61,83.93,154.38,62.13,86.84);
        click(24);
        run(()->{
            check(!GateBlock.open(w.getBlockState(book)),"close via shelf in front of ordinary bookshelf");
            pass("parked shelf, outside");
        });
        look(153.5,61,90.34,153.5,62.19,87.99);
        click(20);
        run(()->check(GateBlock.open(w.getBlockState(book)),"open from library"));
        photo("field-inside",153.82,61,90.85,154.32,61.78,88.159);
        click(23);
        run(()->{
            check(!GateBlock.open(w.getBlockState(book)),"close back veneer");
            pass("parked shelf, inside");
        });
        look(116.5,61,82.23,116.5,62.11,79.48);
        run(()->{useHeld=true; tap=true;delay=18;});
        run(()->{useHeld=false;check(GateBlock.open(w.getBlockState(door)),"holding use should not re-close");});
        photo("field-lock",116.41,61,82.88,115.55,62.19,80.34);
        click(18);
        run(()->{
            check(!GateBlock.open(w.getBlockState(door)),"lock close by moved panel");
            pass("south-facing single and held use");
        });
        var hinge=new BlockPos(50,61,113);
        look(50.42,61,110.85,50.48,62.12,113.4);
        click(14);
        run(()->check(GateBlock.open(w.getBlockState(hinge)),"hinged hatch open"));
        photo("field-hinge",49.39,61,115.56,50.86,62.13,113.98);
        click(17);
        run(()->{
            check(!GateBlock.open(w.getBlockState(hinge)),"close rotating leaf from behind");
            pass("hinged door from inside");
        });
        for (int side : new int[]{1,-1}) {
            look(75,61,109.8,75.44,62.1,113);
            click(20);
            run(()->check(GateBlock.open(w.getBlockState(gate)),"gate open "+side));
            photo(side==1?"field-left":"field-right",75+.39*side,61,109.67,75+1.36*side,61.97,112.69);
            click(23);
            run(()->{
                check(!GateBlock.open(w.getBlockState(gate)),"gate leaf "+side);
                pass("double gate side "+side);
            });
        }
        // Interior of a shutter. The wall hides both parked leaves. One pull
        // is against empty space, then a second one tests a blocked threshold.
        for (int side : new int[]{1,-1}) {
            look(75,61,109.8,75.44,62.1,113);
            click(19);
            run(()->check(GateBlock.open(w.getBlockState(gate)),"gate ready for inside release"));
            if (side==1) photo("field-loop",75.21,61,116.16,75.778,62.10,113.89);
            else look(75,61.03,113.5,74.222,62.10,113.89);
            click(23);
            if (side<0) run(()->{
                check(GateBlock.open(w.getBlockState(gate)) && w.noCollision(p),"threshold waits");
                view(75,61,116.16,74.222,62.1,113.89);delay=27;
            });
            run(()->{
                check(!GateBlock.open(w.getBlockState(gate)),"close by inner ring "+side);
                pass(side>0?"inside return ring":"occupied threshold and release");
            });
        }
    }

    private void outage() {
        var motor=new BlockPos(133,62,106);
        var board=motor.east(2);
        var breakAt=board.east(2);
        var cargo=new BlockPos(145,61,106);
        var bulb=board.east(5).above();
        run(()->{select(0); p.setGameMode(GameType.CREATIVE);});
        moveTo(137,61.25,99.9,138,62.76,106.09);
        photo("depot",137,61.25,99.9,138,62.76,106.09);
        run(()->{
            check(!lit(bulb) && !lit(board.above()) && !node(motor).armed(),"cold depot");
            view(133.38,61,104.25,133.41,62.32,106.27);
            p.setGameMode(GameType.SURVIVAL);
            hand(new ItemStack(Items.COAL,3));
            touch(motor,Direction.NORTH,.54,.42,0);
            check(p.getMainHandItem().getCount()==2,"one lump");
            hand(ItemStack.EMPTY);
            touch(motor,Direction.NORTH,.136,.23,0);
            delay=12;
        });
        run(()->{
            check(lit(board.above()) && !lit(bulb) && node(board).contacts()==6,"pilot light and open branch");
            view(135.2,61.01,103.62,135.52,62.45,106.33);
            touch(board,Direction.NORTH,.735,.33,0);
            delay=9;
        });
        run(()->{
            check(node(board).contacts()==7 && !lit(bulb),"switch closed; sleeve still open");
            hand(new ItemStack(Items.COPPER_INGOT));
            touch(board,Direction.NORTH,.52,.52,0);
            check(p.getMainHandItem().getCount()==1 && p.containerMenu==p.inventoryMenu,"probe in place");
            view(136.26,61.39,102.74,136.87,62.42,106.5);
            delay=5;
        });
        run(()->{shot="snap-fault";});
        run(()->{
            view(137.73,61,104.29,137.67,62.52,106.27);
            hand(new ItemStack(Items.SHEARS));
            touch(breakAt,Direction.NORTH,.672,.5,.3125);
            delay=34;
        });
        run(()->{
            check(lit(bulb) && node(cargo).localRate()>0,"second pilot and cargo door");
            hand(new ItemStack(Items.COPPER_INGOT));
            touch(breakAt,Direction.NORTH,.5,.5,.3125);
            view(137.05,61,102.61,137.11,62.32,106.51);
            delay=3;
        });
        run(()->{shot="snap-restored";});
        run(()->{
            hand(ItemStack.EMPTY);
            view(145.14,61,102.12,145,62.27,106.25);shot="depot-live";
        });
        run(()->{
            view(145.15,61,103.43,145,62.1,106.51);
            use(cargo);
            check(GateBlock.open(w.getBlockState(cargo)),"physical gate powered");
            p.setGameMode(GameType.CREATIVE);
            view(145,61.26,101.67,145,62.32,106.12);
            shot="depot-open";
            pass("cargo bay task: manual fuel, start, breaker, physical repair and gate in survival");
        });
    }

    private void frame() {
        var gate=new BlockPos(158,61,87);
        run(()->{select(0); p.setGameMode(GameType.CREATIVE);});
        moveTo(157.4,61,84.19,157.41,62.35,87.28);
        photo("picture",157.4,61,84.19,157.41,62.35,87.28);
        run(()->{
            var output=w.getBlockEntity(gate).saveWithoutMetadata(w.registryAccess()).getCompound("door");
            var f=frameAt();
            check(f.getRotation()==4 && f.getItem().is(Items.GOLDEN_SWORD) && output.hasUUID("pull") &&
              output.getUUID("pull").equals(f.getUUID()),"matching physical frame");
            check(!node(gate).getUpdateTag(w.registryAccess()).toString().contains("pull"),"private pull");
            hand(ItemStack.EMPTY);
            use(gate);
            check(!GateBlock.open(w.getBlockState(gate)),"direct entry blocked outside");
            rotate();
            check(f.getRotation()==5,"vanilla sword rotated");
            check(GateBlock.open(w.getBlockState(gate)),"physical sword opens door");
            shot="vault-pull";
        });
        photo("study",158.47,61.1,88.18,158.84,62.52,94.03);
        photo("study-close",158.62,61.1,90.13,158.85,62.58,94.21);
        run(()->{
            view(157.4,61,84.19,157.41,62.35,87.28);
            if (GateBlock.open(w.getBlockState(gate))) use(gate);
            delay=22;
        });
        run(()->{
            check(!GateBlock.open(w.getBlockState(gate)),"entrance re-latched");
            rotate();
            check(frameAt().getRotation()==6 && !GateBlock.open(w.getBlockState(gate)),"other angles idle");
            hand(new ItemStack(Items.FEATHER));
            use(gate);
            rotate();
            var data=w.getBlockEntity(gate).saveWithoutMetadata(w.registryAccess()).getCompound("door");
            check(data.getInt("angle")==7 && !GateBlock.open(w.getBlockState(gate)),"learned new angle");
            hand(ItemStack.EMPTY);
            p.setShiftKeyDown(true);
            try {use(gate);} finally {p.setShiftKeyDown(false);}
            check(p.containerMenu instanceof AccessMenu,"owner override");
            shot="ui-picture";
        });
        key(AccessMenu.KNOCK);
        run(()->{
            p.closeContainer();
            check(!w.getBlockEntity(gate).saveWithoutMetadata(w.registryAccess()).getCompound("door").hasUUID("pull"),"unlinked");
            use(gate);
            check(GateBlock.open(w.getBlockState(gate)),"owner can still open without frame");
            pass("vanilla item frame, actual turn, wrong direction, learning, private key and unbinding");
        });
    }
    private net.minecraft.world.entity.decoration.ItemFrame frameAt() {
        return w.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class,new AABB(156,62,86,157,63,87)).getFirst();
    }
    private void rotate() {
        p.interactOn(frameAt(),InteractionHand.MAIN_HAND);
    }
    private void secret() {
        var wall=new BlockPos(153,61,87);
        var slot=new BlockPos(148,61,79);
        var shelf=net.minecraft.world.level.block.Blocks.BOOKSHELF;
        var boards=net.minecraft.world.level.block.Blocks.DARK_OAK_PLANKS;
        run(()->select(0));
        moveTo(153.5,61.4,80.74,153.5,62.7,87.5);
        photo("library",153.5,61.4,80.74,153.5,62.7,87.5);
        photo("shelf-closed",153.5,61.1,83.34,153.5,62.26,87.07);
        run(()->{
            hand(ItemStack.EMPTY);
            check(node(wall).cover().lower().is(boards) && node(wall).cover().upper().is(shelf),"two saved materials");
            view(153.5,61,84.19,153.5,62.14,87.15);
            p.setShiftKeyDown(true);
            try {use(wall);} finally {p.setShiftKeyDown(false);}
            check(p.containerMenu instanceof AccessMenu,"secret owner menu");
        });
        key(AccessMenu.KNOCK);
        run(()->{shot="ui-secret";});
        run(()->{
            p.closeContainer();
            var out=node(wall).getUpdateTag(w.registryAccess());
            check(out.getAllKeys().equals(Set.of("lower","upper","dials")),"only public appearance "+out.getAllKeys());
            use(wall);
            check(!GateBlock.open(w.getBlockState(wall)),"wrong knock");
            delay=8;
        });
        run(()->{use(wall.above());delay=8;});
        run(()->{use(wall);delay=8;});
        run(()->{
            check(!GateBlock.open(w.getBlockState(wall)),"short knock");
            use(wall.above());
            check(GateBlock.open(w.getBlockState(wall)) && GateBlock.open(w.getBlockState(wall.above())),"authorized pattern");
            view(153.5,61.1,83.34,153.5,62.26,87.07);shot="snap-shelf";
        });
        photo("shelf-open",153.5,61.1,83.34,153.5,62.26,87.07);
        run(()->{
            view(153.51,61,87.5,153.92,62.1,87.55);
            use(wall);
            check(GateBlock.open(w.getBlockState(wall)) && w.noCollision(p),"threshold obstruction");
            view(153.5,61,89.7,153.5,62.15,87.61);delay=28;
        });
        run(()->{
            check(!GateBlock.open(w.getBlockState(wall)),"closes after player clears threshold");
            touch(wall,Direction.SOUTH,.5,.5,1);
            check(GateBlock.open(w.getBlockState(wall)),"inside does not need knock");
            pass("wrong / short / authorized knock, occupant protection, unblocked exit and private data");
        });
        run(()->{
            view(148.5,61,81.29,148.5,61,79.5);
            hand(kit("secret_standard"));
            touch(slot.below(),Direction.UP,.5,1,.5);
            check(GateBlock.skin(w.getBlockState(slot))==WallCover.CUSTOM &&
                node(slot).cover().lower().is(net.minecraft.world.level.block.Blocks.BRICKS) &&
                node(slot).cover().upper().is(net.minecraft.world.level.block.Blocks.POLISHED_ANDESITE),"placement copies both courses");
            hand(ItemStack.EMPTY);
            view(148.5,61,82.15,148.5,62.17,79.68);shot="stone-auto";
        });
        run(()->{
            hand(new ItemStack(Items.CHEST));
            touch(slot,Direction.SOUTH,.5,.5,1);
            check(!node(slot).cover().lower().is(net.minecraft.world.level.block.Blocks.CHEST),"container rejected");
            delay=7;
        });
        run(()->{
            hand(new ItemStack(Items.DARK_OAK_PLANKS,7));
            touch(slot,Direction.SOUTH,.5,.5,1);
            check(node(slot).cover().lower().is(boards) && node(slot).cover().upper().is(boards) && p.getMainHandItem().getCount()==7,"both reskinned");
            delay=7;
        });
        run(()->{
            hand(new ItemStack(Items.BOOKSHELF));
            touch(slot.above(),Direction.SOUTH,.5,.5,1);
            check(node(slot).cover().lower().is(boards) && node(slot).cover().upper().is(shelf),"upper swatch only");
            hand(ItemStack.EMPTY);
            shot="stone-mixed";
            pass("placement samples two wall courses, rejects block entities, replaces both and then top only");
        });
        run(()->{
            hand(kit("secret_standard"));
            touch(slot.east(2).above(2),Direction.SOUTH,.5,.5,1);
            check(w.getBlockState(slot.east(2).above(2).south()).isAir(),"floating kit refused");
            // Only on the disposable copy: obstruct one pocket and replace a stone course by logs.
            var wood=net.minecraft.world.level.block.Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState()
                .setValue(BlockStateProperties.AXIS,Direction.Axis.X);
            w.setBlockAndUpdate(slot.west().above(),wood);
            w.setBlockAndUpdate(slot.east().above(),wood);
            w.setBlockAndUpdate(slot.west().south(),net.minecraft.world.level.block.Blocks.BRICKS.defaultBlockState());
            hand(ItemStack.EMPTY);
            p.setShiftKeyDown(true);
            try {use(slot);} finally {p.setShiftKeyDown(false);}
            check(p.containerMenu instanceof AccessMenu,"wood face");
        });
        for (int i=0;i<6;i++) key(AccessMenu.FACADE);
        run(()->{
            p.closeContainer();
            check(node(slot).cover().upper().getValue(BlockStateProperties.AXIS)==Direction.Axis.X &&
                node(slot).getUpdateTag(w.registryAccess()).getString("upperAxis").equals("x"),"horizontal grain preserved");
            shot="grain";
        });
        run(()->{
            use(slot);
            check(GateBlock.open(w.getBlockState(slot)) && node(slot).mirrored(),"slides away from obstruction");
            shot="pocket";
        });
        run(()->{
            select(8);delay=4;
        });
        run(()->{p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);shot="guide";});
    }
    private void mechanics() {
        var crank = new BlockPos(118,62,92);
        var lamp = crank.east().above();
        var red = new BlockPos(134,62,92);
        int[] last={0};
        run(()->{siteRecipes(); select(0);});
        moveTo(121.35,61,87.6,121.5,62.5,92.4);
        photo("yard",121.35,61,86.25,122.4,62.54,92.4);
        for (int i=0;i<3;i++) {
            double x=118.5+i*4;
            photo("crank-"+SERIES[i],x+1.18,61.55,90.23,x+.27,62.56,92.48);
        }
        run(()->{
            view(118.5,61,89.8,118.5,62.45,92.5);
            check(!lit(lamp) && node(crank).charge()==0,"isolated cold stand");
            p.setGameMode(GameType.SURVIVAL);
            select(0);
            delay=12;
        });
        run(()->{useHeld=true;delay=56;});
        run(()->{
            pass("hand key charge "+node(crank).charge()+" lamp "+lit(lamp)+" moving "+node(crank).moving());
            check(p.containerMenu==p.inventoryMenu && node(crank).charge()>0 && node(crank).moving() && lit(lamp),"direct hand input produces light");
            shot="field-handle";
        });
        run(()->{useHeld=false;delay=12;});
        run(()->{
            check(!node(crank).moving(),"stopped after release");
            last[0]=node(crank).charge();
            delay=7;
        });
        run(()->{
            check(node(crank).charge()<last[0],"residual FE drain only");
            var menu=open(crank);
            check(!menu.clickMenuButton(p,4),"old menu action removed");
            shot="ui-crank";
            pass("held use and release on a real survival client, no menu exploit");
        });
        run(()->{p.closeContainer();p.setGameMode(GameType.CREATIVE);select(0);});
        // Only a switchboard has a horizontal left/right axis. Lamps can face either pole.
        var ceiling=new BlockPos(117,63,89);
        run(()->{
            view(119.5,61,90.13,119.5,63.4,92.5);
            check(node(lamp).front()==Direction.UP && node(lamp).armed(),"upright fixture");
            hand(ItemStack.EMPTY);
            touch(lamp,Direction.NORTH,.5,.5,.0625);
            w.setBlockAndUpdate(ceiling.above(),net.minecraft.world.level.block.Blocks.CUT_COPPER.defaultBlockState());
            delay=12;
        });
        run(()->{
            check(!node(lamp).armed(),"floor light toggled from the side");
            touch(lamp,Direction.NORTH,.5,.5,.0625);
            view(117.5,61,88.29,117.5,63.63,89.5);
            hand(kit("lamp_phineas"));
            touch(ceiling.above(),Direction.DOWN,.5,0,.5);
            hand(ItemStack.EMPTY);
            delay=12;
        });
        run(()->{
            check(node(lamp).armed() && node(ceiling).front()==Direction.DOWN && node(ceiling).armed(),"ceiling placement");
            touch(ceiling,Direction.DOWN,.765,.125,.255);
            delay=9;
        });
        run(()->{
            check(node(ceiling).armed() && p.containerMenu==p.inventoryMenu,"prop distinct from vertical switch");
            touch(ceiling,Direction.DOWN,.5,.125,.5);
            delay=12;
        });
        run(()->{
            check(!node(ceiling).armed() && p.containerMenu==p.inventoryMenu,"ceiling light toggled");
            pass("floor and ceiling switches including the separate ceiling prop");
        });
        moveTo(132.5,61,88.19,132.5,62.67,92.96);
        photo("buttons",132.5,61,88.19,132.5,62.67,92.96);
        photo("red",134.94,61.19,91.16,134.5,62.56,92.81);
        run(()->{use(red);delay=2;});
        run(()->{
            check(node(red).moving() && node(red).segments()>=3,"red countdown");
            shot="red-lit";
        });
        run(()->{delay=57;});
        run(()->{
            check(!node(red).moving() && w.getBestNeighborSignal(red)==0 && p.getHealth()==p.getMaxHealth() &&
                !w.getBlockState(red.south()).isAir(),"prop countdown does no damage and emits no signal");
            pass("local button returned to rest");
        });
        drive();
    }
    private void drive() {
        var inlet=new BlockPos(43,63,118);
        var reserve=new BlockPos(46,64,118);
        var pilot=new BlockPos(45,64,117);
        var meter=new BlockPos(40,64,118);
        var clutch=meter.below();
        run(()->select(0));
        moveTo(47.52,65.07,109.8,40.86,63.31,118.24);
        photo("wheel",47.52,65.07,109.8,40.86,63.31,118.24);
        photo("pickup",44.96,62.94,116.19,42.96,63.47,118.42);
        run(()->{
            pass("drive "+node(inlet).localRate()+" FE/t, reserve "+node(reserve).localRate()+", "+
                node(reserve).charge()+" FE, lamp "+lit(pilot));
            check(node(inlet).localRate()>2 && node(reserve).localRate()>0 && lit(pilot),"real wheel/brush/inlet");
            var port=Capabilities.EnergyStorage.BLOCK;
            var in=w.getCapability(port,inlet,Direction.WEST);
            check(in!=null && !in.canExtract() && in.canReceive(),"one-way port");
            for (var side:Direction.values()) if (side!=Direction.WEST)
                check(w.getCapability(port,inlet,side)==null,"no external loop "+side);
            int before=node(inlet).charge();
            in.receiveEnergy(9999,true);
            check(node(inlet).charge()==before,"simulation conserved");
            view(44.78,62.11,117.85,43.94,63.57,118.44);
            hand(ItemStack.EMPTY);
            touch(inlet,Direction.EAST,1,.25,.655);
            delay=12;
        });
        run(()->{
            check(node(inlet).tap()==0 && node(inlet).localRate()<=16,"physical regulator "+node(inlet).tap()+" "+node(inlet).localRate());
            p.setShiftKeyDown(true);
            try {touch(inlet,Direction.EAST,1,.25,.655);} finally {p.setShiftKeyDown(false);}
            check(p.containerMenu instanceof PowerMenu m && m.read(RATE_IN)==16,"metered inlet panel");
            shot="ui-inlet";
        });
        run(()->{
            p.closeContainer();
            touch(inlet,Direction.EAST,1,.278,.345);
            delay=20;
        });
        run(()->{
            check(!node(inlet).armed() && node(reserve).localRate()==-2 && lit(pilot),"manual knife opens line and reserve takes over");
            touch(inlet,Direction.EAST,1,.18,.345);
            delay=15;
        });
        run(()->{
            check(node(inlet).armed() && node(inlet).localRate()>2,"restart");
            // Cross hysteresis thresholds with real FE storage in the disposable fixture.
            var tag=node(reserve).saveWithoutMetadata(w.registryAccess());
            tag.putInt("fe",330000);
            node(reserve).loadCustomOnly(tag,w.registryAccess());
            view(40.49,63.08,115.53,40.51,64.42,118.83);
            touch(meter,Direction.NORTH,.54,.18,.625);
            delay=50;
        });
        run(()->{
            pass("auto="+node(meter).automatic()+" stop="+node(meter).latched()+" clutch="+w.getBlockState(clutch)+" reserve "+node(reserve).localRate());
            check(node(meter).automatic() && node(meter).latched() && w.getBlockState(clutch).getValue(BlockStateProperties.POWERED),"reserve high drives clutch");
            check(lit(pilot),"reserve fallback");
            shot="clutch";
        });
        run(()->{
            touch(meter,Direction.NORTH,.5,.75,.625);
            check(p.containerMenu instanceof PowerMenu,"panel by upper dial");
            shot="ui-relay";
        });
        run(()->{
            p.closeContainer();
            var tag=node(reserve).saveWithoutMetadata(w.registryAccess());
            tag.putInt("fe",210000);
            node(reserve).loadCustomOnly(tag,w.registryAccess());
            delay=10;
        });
        run(()->{
            check(node(meter).latched(),"clutch deadband");
            var tag=node(reserve).saveWithoutMetadata(w.registryAccess());
            tag.putInt("fe",96000);
            node(reserve).loadCustomOnly(tag,w.registryAccess());
            delay=73;
        });
        run(()->{
            check(!node(meter).latched() && !w.getBlockState(clutch).getValue(BlockStateProperties.POWERED) &&
                node(reserve).localRate()>0 && lit(pilot),"restart under low threshold");
            pass("Create water wheel > clutch > New Age brushes > inlet > load, relay stops and restarts the real shaft");
            view(44.78,62.11,117.85,43.94,63.57,118.44);
            hand(ItemStack.EMPTY);
            check(p.gameMode.destroyBlock(inlet),"recover tap without touching Create");
            place(inlet,"cable_standard");
            hand(ItemStack.EMPTY);
            delay=40;
        });
        run(()->{
            check(node(reserve).localRate()>0 && lit(pilot),"old direct lead still works");
            view(43.93,62.78,116.24,42.92,63.45,118.53);
            shot="shoe";
        });
    }

    private void siteRecipes() {
        var entries=w.getRecipeManager().getAllRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING);
        int pieces=0,styled=0,heat=0,solar=0;
        var mechanism=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:precision_mechanism"));
        check(mechanism!=Items.AIR,"missing Create");
        for (var entry:entries) {
            if (!entry.id().getNamespace().equals("frostbases"))continue;
            pieces++;
            check(entry.value() instanceof net.minecraft.world.item.crafting.ShapedRecipe,"unexpected bench "+entry.id());
            var shape=(net.minecraft.world.item.crafting.ShapedRecipe)entry.value();
            var expected=shape.getResultItem(w.registryAccess());
            check(!expected.isEmpty(),"empty recipe "+entry.id());
            if(expected.has(net.minecraft.core.component.DataComponents.BLOCK_STATE))styled++;
            var parts=new java.util.ArrayList<ItemStack>();
            for(var cell:shape.getIngredients()){
                if(cell.isEmpty()){parts.add(ItemStack.EMPTY);continue;}
                var choices=cell.getItems();
                check(choices.length>0 && !choices[0].isEmpty(),"empty slot "+entry.id());
                parts.add(choices[0].copyWithCount(1));
                if(cell.test(new ItemStack(Items.DAYLIGHT_DETECTOR))){
                    check(choices.length==1 && !cell.test(new ItemStack(Items.AMETHYST_SHARD)),"real solar sensor");
                    solar++;
                }
                if(cell.test(new ItemStack(mechanism))){
                    check(choices.length==1,"precision assembly shortcut");heat++;
                }
            }
            var input=net.minecraft.world.item.crafting.CraftingInput.of(shape.getWidth(),shape.getHeight(),parts);
            var selected=w.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,input,w).orElseThrow();
            var actual=selected.value().assemble(input,w.registryAccess());
            check(selected.id().equals(entry.id()) && ItemStack.matches(actual,expected),"recipe conflict "+entry.id()+" -> "+selected.id());
        }
        // 47 original housings, four air parts and four defensive posts.
        int housings=(47+4+4)*3;
        int expected=housings+44+(net.neoforged.fml.ModList.get().isLoaded("immersiveengineering")?1:0);
        check(pieces==expected && styled==housings && solar==6 && heat==10,
            "recipes "+pieces+" styled "+styled+" sensor "+solar+" mechanisms "+heat);
        pass("crafting grids "+pieces+" including "+styled+" finishes, Create mechanisms and solar intact");
    }
    private void showBases() {
        run(()->{
            siteRecipes();
            check(p.isCreative() && p.getInventory().getItem(8).is(Items.WRITTEN_BOOK),"newcomer kit");
            p.getInventory().selected=0;
        });
        moveTo(19.64,64.07,132.05,26.46,65.6,154.74);
        photo("cabin",19.64,64.07,132.05,26.46,65.6,154.74);
        run(()->{w.setDayTime(12500); delay=15;});
        photo("cabin-dusk",34.68,62.2,134.25,26.35,65.23,154.84);
        run(()->{w.setDayTime(3200); delay=15;});
        photo("cabin-in",26.3,62.52,155.32,26.43,63.26,162.6);
        moveTo(78.3,62.7,140.38,78.4,64.2,155);
        photo("ruins",78.3,62.7,140.38,78.4,64.2,155);
        run(()->{
            BlockPos wall=new BlockPos(78,61,155);
            view(78.5,61,152.58,78.5,61.97,155);
            hand(ItemStack.EMPTY); use(wall);
            check(GateBlock.open(w.getBlockState(wall)),"concealed entrance");
            delay=12;
        });
        photo("passage",78.5,61,150.26,78.5,62.12,156.1);
        photo("shelter-in",78.48,61.65,159.35,78.5,62.45,168.3);
        photo("summit",84.53,79.7,151.61,84.86,75.16,165.28);
        photo("wind",98.86,77.06,161.66,91.08,76.45,169.8);
        moveTo(134.68,65.48,119.7,140.6,65.39,153.7);
        photo("bunker",134.68,65.48,119.7,140.6,65.39,153.7);
        run(()->{w.setDayTime(12750); delay=18;});
        photo("bunker-dusk",144.4,63.06,124.87,140.62,65.47,151.44);
        run(()->{w.setDayTime(3200); delay=15;});
        photo("gate",141,61.54,140.02,141,63,151.2);
        photo("bunker-in",140.67,61.64,152.41,140.45,62.5,159.8);
        photo("bunker-feed",136.5,61.41,152.51,135.88,62.04,157.15);
        photo("bunker-safe",140.67,61,166.89,141.33,62,169.55);
        moveTo(45.74,65.5,108.21,40.5,63.3,118.9);
        photo("new-age",45.74,65.5,108.21,40.5,63.3,118.9);
        run(()->{
            var b=node(new BlockPos(46,64,118));
            pass("fixture battery "+b.charge()+" net "+b.localRate());
            for (int x=35;x<=42;x++) {
                var te=w.getBlockEntity(new BlockPos(x,63,118));
                if (te!=null) {
                    var tag=te.saveWithoutMetadata(w.registryAccess());
                    pass("shaft x"+x+" "+te.getBlockState()+" speed "+tag.getFloat("Speed")+" flow "+tag.getInt("FlowScore")+" stress "+tag.getCompound("Network").getFloat("Stress"));
                }
            }
            p.getInventory().selected=8;
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(8));
            p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
            shot="guide";
        });
        run(()->delay=20);
        run(()->{
            check(p.position().distanceToSqr(new Vec3(26.5,61,143.5))<2,"field book travel link");
            pass("clickable site index returned to the lodge");
        });
    }

    // Three prebuilt shelters on a clean copy. All interactions go through the ordinary items and menus.
    private void explore(boolean afterRestart) {
        BlockPos first = new BlockPos(26,62,154), secret = new BlockPos(78,61,155),
            sun = new BlockPos(79,74,164), wind = new BlockPos(92,75,169),
            reserve = new BlockPos(77,61,168), lever = new BlockPos(40,63,116),
            store = new BlockPos(46,64,118), signal = new BlockPos(45,64,117),
            airlock = new BlockPos(141,61,151), lock = new BlockPos(141,61,162),
            shutter = new BlockPos(141,61,166), remote = new BlockPos(147,62,156),
            bus = new BlockPos(138,61,157), bank = new BlockPos(134,61,157),
            core = new BlockPos(139,61,165), safe = new BlockPos(142,61,169);
        if (afterRestart) {
            moveTo(141.51,61,159.55,141.51,62,162.5);
            run(()->{
                view(139.5,61,163.36,139.5,62.1,165.5);
                check(RaidPolicy.permits(p,core,RaidPolicy.Action.CONFIGURE),"actual core after restarting");
                view(142.5,61,167.52,142.5,62,169.5);
                check(RaidPolicy.permits(p,safe,RaidPolicy.Action.WITHDRAW),"actual vault after restarting");
                facing(lock);
                check(node(bus).contacts()==6 && node(airlock).localRate()==0 && node(shutter).localRate()==0 &&
                    !GateBlock.open(w.getBlockState(shutter)),"isolation persisted");
                hand(kit("pass")); use(lock);
                check(p.containerMenu instanceof AccessMenu m && m.read(AccessMenu.Dial.PROGRAMMED)==1,
                    "code retained on an unpowered lock");
                p.closeContainer(); flip(bus,1);
                delay=20;
            });
            run(()->{
                check(node(airlock).localRate()==3 && node(lock).localRate()==1 && node(shutter).localRate()==3,
                    "all three locks restart");
                view(142.5,61,167.52,142.5,62,169.5);
                check(RaidPolicy.permits(p,safe,RaidPolicy.Action.WITHDRAW),"safe rights unaffected");
                pass("independent circuits, access program, shelter ownership, vault and isolation survived restart");
            });
            return;
        }
        run(()->{
            check(p.isCreative() && p.getInventory().getItem(8).is(Items.WRITTEN_BOOK),"field guide");
            hand(ItemStack.EMPTY);
            view(26.5,62,151.8,26.5,63,154.5);
            use(first.above());
            check(GateBlock.open(w.getBlockState(first)) && node(first).localRate()==0,"no electricity for lodge");
            view(29.5,62,159.7,29.5,63,162.5);
            use(new BlockPos(29,62,162));
            check(p.containerMenu instanceof Panel m && m.view().style()==Panel.Style.SETUP,"unclaimed northern core");
            p.closeContainer();
            pass("a first-time player can walk into the cabin and choose the unclaimed controller");
        });
        moveTo(78.5,61,152.6,78.5,62,155.5);
        run(()->{
            use(secret);
            check(GateBlock.open(w.getBlockState(secret)) && GateBlock.skin(w.getBlockState(secret))==1,"masonry opens");
            pass("ridge "+node(wind).status()+" "+node(wind).localRate()+" + PV "+node(sun).status()+" "+node(sun).localRate());
            check(node(sun).localRate()>0 && node(wind).localRate()>0 && node(reserve).localRate()>0,"silent generation");
            w.setDayTime(18000); delay=28;
        });
        run(()->{
            check(node(sun).status()==PowerNode.State.NIGHT && node(wind).localRate()>0 &&
                lit(new BlockPos(80,62,168)),"lights stay on at night");
            w.setDayTime(3200);
            pass("concealed passage, open rotor and roof panels, wind after nightfall");
        });
        moveTo(40.53,61,114.3,40.5,63.5,116.5);
        run(()->{
            check(lit(signal) && node(store).localRate()>0,"moving Create assembly");
            use(lever); delay=70;
        });
        run(()->{
            check(node(store).localRate()==-2 && lit(signal),"the clutch cuts the shaft, battery takes over");
            use(lever); delay=65;
        });
        run(()->{
            check(node(store).localRate()>0 && lit(signal),"waterwheel reconnect");
            pass("real water flow, shaft, manual clutch, New Age and lamp fallback");
        });
        moveTo(141.5,61,148.5,141.5,62,151.5);
        run(()->{
            for (var point:List.of(airlock,lock,shutter,remote,bank)) pass(node(point).type()+" "+node(point).status()+" "+node(point).localRate());
            check(node(airlock).localRate()==3 && node(lock).localRate()==1 && node(shutter).localRate()==3 &&
                node(remote).localRate()==1, "three active locks and wired selector");
            use(airlock.west().above());
            check(GateBlock.open(w.getBlockState(airlock)),"both halves on a single action");
            for (var foot:List.of(airlock,airlock.west())) {
                check(!w.getBlockState(foot).getCollisionShape(w,foot).isEmpty() &&
                    w.noCollision(p,new AABB(foot.getX()+.2,61.05,151.2,foot.getX()+.8,62.9,151.8)), "walkable powered sill");
            }
            view(147.5,61,153.66,147.5,62.48,156.6); use(remote);
            check(p.containerMenu instanceof AccessMenu m && m.names.size()==3,"all three gates on switch");
            shot="ui-bunker";
        });
        run(()->{
            p.closeContainer(); facing(lock);
            hand(kit("pass")); use(lock);
        });
        key(AccessMenu.ISSUE);
        key(AccessMenu.SET); digits(7,4,0,8); digits(7,4,0,8);
        run(()->{
            check(p.getMainHandItem().has(net.minecraft.core.component.DataComponents.CUSTOM_DATA),"permit produced");
            p.closeContainer();
            p.getInventory().setItem(20,p.getMainHandItem().copy());
            hand(ItemStack.EMPTY);
            use(lock);
            check(GateBlock.open(w.getBlockState(lock)),"local lock after changing code");
            view(139.5,61,163.36,139.5,62.1,165.5); use(core);
            Scenario.click(p,"Закрепить область"); p.closeContainer();
            check(RaidPolicy.permits(p,core,RaidPolicy.Action.CONFIGURE),"registered real bunker");
            view(141.5,61,164.31,141.5,62,166.5); use(shutter);
            check(GateBlock.open(w.getBlockState(shutter)),"vault room entrance");
            view(142.5,61,167.52,142.5,62,169.5); use(safe);
            Scenario.click(p,"Закрепить");p.closeContainer();
            check(RaidPolicy.permits(p,safe,RaidPolicy.Action.WITHDRAW),"vault in bunker");
            flip(bus,1); delay=34;
        });
        run(()->{
            check(node(bus).contacts()==6 && node(bank).localRate()>0 && node(airlock).localRate()==0 &&
                node(lock).localRate()==0 && node(shutter).localRate()==0 && node(remote).localRate()==0,"independent cutoff");
            hand(ItemStack.EMPTY);
            for (var door:List.of(shutter,lock,airlock)) {
                check(!GateBlock.open(w.getBlockState(door)),"automatic closing");
                facing(door); use(door);
                check(!GateBlock.open(w.getBlockState(door)),"outside locked");
                view(141.5,61,door.getZ()+1.48,141.5,62,door.getZ()+.5); use(door);
                check(p.getZ()<door.getZ() && !GateBlock.open(w.getBlockState(door)),"one-way emergency exit "+door);
            }
            check(!RaidPolicy.permits(p,safe,RaidPolicy.Action.WITHDRAW),"no remote vault access from outside");
            view(142.5,61,167.52,142.5,62,169.5);
            check(RaidPolicy.permits(p,safe,RaidPolicy.Action.WITHDRAW),"vault permissions after loss");
            pass("bunker registration, vault, physical card, switchboard and three separate emergency exits");
        });
    }

    /** Linked only in the isolated integrated check. Neither production nor the map depend on the other. */
    private void coexist() {
        var lock=new BlockPos(71,61,113);
        var bank=new BlockPos(76,61,100);
        moveTo(72.5,61,107.8,72.5,62,113);
        run(()->{
            try {
                var atlas=Class.forName("privateatlas.Streets");
                var ink=atlas.getDeclaredMethod("ink",Level.class,BlockPos.class,boolean.class);
                ink.setAccessible(true);
                var api=Class.forName("com.simibubi.create.api.contraption.BlockMovementChecks");
                var move=api.getMethod("isMovementAllowed",net.minecraft.world.level.block.state.BlockState.class,Level.class,BlockPos.class);
                for (int x : new int[]{68,71,75,78}) {
                    var q=new BlockPos(x,61,113);
                    check(((Integer)ink.invoke(null,w,q,true)==6)==(x!=78),"expected gate ink "+q);
                    check(Boolean.FALSE.equals(move.invoke(null,w.getBlockState(q),w,q)),"immovable door "+q);
                }
                for (var q : List.of(new BlockPos(78,61,155),new BlockPos(78,62,155),new BlockPos(78,62,113)))
                    check((Integer)ink.invoke(null,w,q,true)!=6,"hidden passage classified as gate");
                for (var q : List.of(bank,bank.west().above(),new BlockPos(68,64,100),new BlockPos(67,61,124),lock.above()))
                    check(Boolean.FALSE.equals(move.invoke(null,w.getBlockState(q),w,q)),"anchored rig "+q);
                var free=new BlockPos(70,60,110);
                check(Boolean.TRUE.equals(move.invoke(null,w.getBlockState(free),w,free)),"ordinary masonry still mobile");
                pass("Atlas 0.9.0 recognizes visible entrances only, Create rejects mounted gates, walls and power equipment");
            } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
            check(frostbases.client.Baffles.between(w,new Vec3(88.5,62.2,122.4),new Vec3(88.5,62.2,126.6)) &&
                !frostbases.client.Baffles.between(w,new Vec3(87.5,62.2,122.4),new Vec3(87.5,62.2,126.6)) &&
                !frostbases.client.Baffles.between(w,new Vec3(88.5,62.2,101),new Vec3(88.5,62.2,139)),
                "sound ray through baffle, gap and beyond range");
            pass("acoustic face, gap and distance cap");
            facing(lock); hand(kit("pass")); use(lock);
            check(p.containerMenu instanceof AccessMenu,"owner controls");
        });
        key(AccessMenu.ISSUE);
        run(()->{
            var m=(AccessMenu)p.containerMenu;
            String badge=AccessMenu.mark(m.read(AccessMenu.Dial.STAMP));
            check(!badge.isEmpty() && p.getMainHandItem().getHoverName().getString().contains(badge),"issued card label");
            shot="ui-pass";
        });
        run(()->{
            p.closeContainer(); view(80.5,61,109.5,80.5,62,112.85);
            hand(ItemStack.EMPTY); use(new BlockPos(80,62,112));
            check(p.containerMenu instanceof AccessMenu m && m.names.size()==2,"wired selector");
            shot="ui-selector";
        });
        run(()->{
            p.closeContainer(); facing(bank); hand(ItemStack.EMPTY);
            flip(bank,0);
            p.setGameMode(GameType.SURVIVAL);
            delay=12;
        });
        run(()->{
            int saved=node(bank).charge();
            var old=w.getCapability(Capabilities.EnergyStorage.BLOCK,bank,Direction.EAST);
            check(saved>0 && old!=null,"storage installed");
            facing(bank.west()); hand(new ItemStack(Items.IRON_PICKAXE));
            check(p.gameMode.destroyBlock(bank.west().above()),"break industrial bank corner");
            for (var pos:List.of(bank,bank.west(),bank.above(),bank.west().above()))
                check(w.isEmptyBlock(pos),"orphaned panel "+pos);
            var drops=w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new AABB(bank).inflate(2),
                e->e.getItem().is(kit("bank_despicable").getItem()));
            check(drops.size()==1 && drops.getFirst().getItem().getCount()==1,"one industrial kit");
            hand(drops.getFirst().getItem().copy()); drops.getFirst().discard();
            facing(bank);
            var hit=new BlockHitResult(Vec3.atCenterOf(bank.below()).add(0,.5,0),Direction.UP,bank.below(),false);
            p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
            check(node(bank).charge()==saved && p.getMainHandItem().isEmpty() && old.getEnergyStored()==0 &&
                old.extractEnergy(1,false)==0 && old.receiveEnergy(1,false)==0,"bank restoration and stale handles");
            pass("industrial corner removal, one kit, exact "+saved+" FE retained and no duplicate port");
        });
        guestRelay(new BlockPos(96,61,116));
        playRelay();
    }

    private void industrial() {
        var hub=new BlockPos(41,63,118);
        var brush=hub.east();
        var wire=hub.east(2);
        var store=wire.east();
        var lamp=wire.above();
        run(()->{
            view(42,62,111,42,63,118);
            p.getAbilities().flying=true; p.onUpdateAbilities();
            delay=40;
        });
        run(()->{
            var blocks=net.minecraft.core.registries.BuiltInRegistries.BLOCK;
            var axis=BlockStateProperties.AXIS;
            var facing=BlockStateProperties.FACING;
            var magnet=blocks.get(ResourceLocation.parse("create_new_age:layered_magnet"));
            for (int dy=-2;dy<=2;dy++) for (int dz=-2;dz<=2;dz++)
                if (Math.max(Math.abs(dy),Math.abs(dz))==2 && Math.abs(dy)+Math.abs(dz)<4)
                    w.setBlockAndUpdate(hub.offset(0,dy,dz),magnet.defaultBlockState());
            for (int x=2;x<=3;x++) {
                w.setBlockAndUpdate(hub.offset(x,-2,0),net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS.defaultBlockState());
                w.setBlockAndUpdate(hub.offset(x,-1,0),net.minecraft.world.level.block.Blocks.POLISHED_TUFF.defaultBlockState());
            }
            place(store,"battery_standard");
            place(wire,"cable_standard");
            fitLight(wire,Direction.UP,"standard");
            w.setBlockAndUpdate(brush,blocks.get(ResourceLocation.parse("create_new_age:carbon_brushes"))
                .defaultBlockState().setValue(facing,Direction.EAST));
            w.setBlockAndUpdate(hub,blocks.get(ResourceLocation.parse("create_new_age:generator_coil"))
                .defaultBlockState().setValue(axis,Direction.Axis.X));
            w.setBlockAndUpdate(hub.west(),blocks.get(ResourceLocation.parse("create:creative_motor"))
                .defaultBlockState().setValue(facing,Direction.EAST));
            view(47.56,63.8,112.3,42.57,63.4,118.5);
            delay=106;
        });
        photo("create-new-age",47.9,63.2,112.91,42.57,63.4,118.5);
        run(()->{
            for (var point:List.of(hub.west(),hub,brush,wire,store,lamp)) {
                var be=w.getBlockEntity(point);
                if (be!=null) pass("integration "+w.getBlockState(point));
            }
            check(w.getCapability(Capabilities.EnergyStorage.BLOCK,brush,Direction.EAST)!=null,"brush external capability");
            check(lit(lamp) && node(store).charge()>0 && node(store).localRate()>0,"motor via coil and brushes powers FE network");
            pass("storage "+node(store).charge()+" FE, input "+node(store).localRate()+" FE/t");
            w.removeBlock(hub.west(),false);
            delay=85;
        });
        run(()->{
            check(node(store).localRate()==-2 && lit(lamp),"fallback after shaft disconnected");
            pass("New Age real generation without coupling, then automatic reserve");
        });
    }

    private void field() {
        BlockPos wind=new BlockPos(68,61,100), solar=wind.east(2), hand=wind.east(4), cell=wind.east(6),
            bank=wind.east(8), engine=wind.east(10);
        run(()->{
            check(p.isCreative(),"field lab");
            p.getAbilities().flying=true; p.onUpdateAbilities();
            view(73,62.4,94,73,62,100);
            delay=40;
        });
        for (int i=0;i<3;i++) {
            double x=50+i*18;
            photo("dynamos-"+SERIES[i],x+2.55,63.14,91.87,x+5.88,62.56,100.51);
        }
        run(()->{
            for (var pos: List.of(wind,solar,hand,cell,bank,engine))
                pass(node(pos).type()+" "+node(pos).status()+" "+node(pos).localRate()+" FE/t, "+node(pos).charge());
            check(node(solar).localRate()>0 && node(wind).localRate()>0,"sky and open mast produce");
            check(node(bank).localRate()==96 && node(cell).localRate()==12,"different charging rates");
            check(node(engine).localRate()>64 && node(engine).localRate()<110,"ambient supply ahead of fuel");
            var dynamo=open(hand);
            check(!dynamo.clickMenuButton(p,4),"retired crank button");
            p.closeContainer();
            hand(ItemStack.EMPTY);
            use(hand); use(hand);
            check(node(hand).charge()==12,"one accepted interval on physical contact");
        });
        faceplate("dynamo",hand);
        faceplate("mast",wind);
        run(()->{
            w.setDayTime(18000);
            w.setBlockAndUpdate(wind.above(3).west(),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            delay=26;
        });
        run(()->{
            check(node(solar).status()==PowerNode.State.NIGHT,"night");
            check(node(wind).status()==PowerNode.State.JAMMED,"jammed rotor");
            check(node(engine).localRate()==110,"fuel takes over");
            w.removeBlock(wind.above(3).west(),false);
            w.setBlockAndUpdate(solar.above(2),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
            w.setDayTime(6000); delay=28;
        });
        run(()->{
            check(node(solar).status()==PowerNode.State.COVERED,"roof cuts solar");
            check(node(wind).localRate()>0,"mast restarts");
            pass("day, night, cover, obstruction, manual charge, green priority, fuel and parallel banks");
        });
    }

    private void photos(String mode) {
        run(()->{
            check(p.isCreative(),"workshop mode");
            p.getAbilities().flying=true; p.onUpdateAbilities();
            pass("primary "+node(ENGINE).status()+" "+node(ENGINE).localRate()+" FE/t | battery "+
                node(STORE).charge()+" delta "+node(STORE).localRate()+" | lamps "+lit(LIGHT)+lit(OTHER)+lit(SIDE));
        });
        photo("room",72.95,61.51,61.23,71.82,62.41,69.4);
        photo("bench",69.37,61,63.58,70.98,62.43,69.39);
        if (!mode.equals("focus")) {
            for (int j=0;j<3;j++) {
                int x=82-j*12;
                String name=SERIES[j];
                photo(name,x+2.17,61.96,79.7,x+1.01,62.17,86.48);
                photo(name+"-motor",x-.69,61,84.67,x-2,61.52,86.52);
                photo(name+"-rear",x-3.33,61.21,88.65,x-1.88,61.57,86.53);
                photo(name+"-cell",x+.98,61.24,84.03,x+.51,62,86.47);
                photo(name+"-switches",x+4.04,61.32,83.37,x+3.26,62.21,86.26);
                faceplate(name,new BlockPos(x-2,61,86));
            }
        }
        faceplate("engine",ENGINE);
        faceplate("battery",STORE);
        faceplate("branches",BOARD);
        faceplate("meter",METER);
        faceplate("light",SIDE);
        run(()->{p.closeContainer(); view(71,61,62,71,62,69); p.setGameMode(GameType.SURVIVAL);});
        run(()->shot="inventory");
        run(()->{
            p.getInventory().selected=8;
            p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(8));
            p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
            shot="guide";
        });
        run(()->{
            p.setGameMode(GameType.CREATIVE);
            p.getAbilities().flying=true; p.onUpdateAbilities();
            w.setDayTime(17200);
            delay=28;
        });
        photo("night",72.95,61.51,61.23,71.82,62.41,69.4);
        run(()->flip(ENGINE,0));
        faceplate("reserve",METER);
        run(()->flip(BOARD,2));
        run(()->sleeve(true));
        faceplate("bridge",BOARD);
        run(()->sleeve(false));
        run(()->flip(BOARD,2));
        run(()->{p.closeContainer(); facing(CUT); check(p.gameMode.destroyBlock(CUT),"cut for photo");});
        photo("cut",72.95,61.51,61.23,71.82,62.41,69.4);
        faceplate("unpowered",METER);
        run(()->p.closeContainer());
    }
    void place(BlockPos at, String path) {
        facing(at);
        hand(kit(path));
        var hit = new BlockHitResult(Vec3.atCenterOf(at.below()).add(0,.5,0),Direction.UP,at.below(),false);
        var r = p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        check(r.consumesAction() && w.getBlockEntity(at) instanceof PowerNode,"place "+path+" at "+at);
    }

    private void fitLight(BlockPos support, Direction side, String series) {
        facing(support.relative(side));
        hand(kit("lamp_"+series));
        var hit=new BlockHitResult(Vec3.atCenterOf(support).add(Vec3.atLowerCornerOf(side.getNormal()).scale(.5)),side,support,false);
        var r=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        check(r.consumesAction() && node(support.relative(side)).front()==side,"lamp on "+side);
    }
    private int stored, fuel, amount;
    private long clock;
    private net.neoforged.neoforge.energy.IEnergyStorage retained;
    private PowerMenu stale;
    private void record() {
        stored=node(STORE).charge();
        fuel=node(ENGINE).charge();
        clock=w.getGameTime();
    }
    private void sleeve(boolean restore) {
        BlockPos collar=BOARD.west().above();
        view(73.5,61,70.82,73.5,62.5,69.5);
        hand(new ItemStack(Items.SHEARS));
        var hit=new BlockHitResult(Vec3.atCenterOf(collar).add(restore?.162:.36,0,restore?.1875:.125),
            Direction.SOUTH,collar,false);
        p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
    }
    private void checkLight(boolean first,boolean second,boolean side) {
        check(lit(LIGHT)==first && lit(OTHER)==second && lit(SIDE)==side,"real lamps "+
            lit(LIGHT)+"/"+lit(OTHER)+"/"+lit(SIDE)+" vs "+first+"/"+second+"/"+side);
    }
    // Disposable synthetic workroom. Seed only the initial test charge, then let
    // real player menus, capability calls and the actual circuit allocate the FE.
    private void seedEconomyStore(int charge){
        var battery=node(STORE);
        var tag=battery.saveWithoutMetadata(w.registryAccess());
        tag.putInt("fe",charge);
        battery.loadCustomOnly(tag,w.registryAccess());
    }
    private void reserveUi(){
        run(()->{
            var engine=open(ENGINE);boolean enabled=engine.read(ENABLED)!=0;p.closeContainer();if(enabled)flip(ENGINE,0);
            var battery=open(STORE);check(battery.read(RESERVE_MODE)==0,"fresh test battery no reserve");amount=battery.read(MAX);p.closeContainer();
            // Fixed display fixture; no production energy injection or gameplay changes.
            var n=node(STORE);var tag=n.saveWithoutMetadata(w.registryAccess());tag.putInt("fe",amount*36/100);n.loadCustomOnly(tag,w.registryAccess());n.setChanged();
            flip(STORE,7);delay=10;
        });
        run(()->{var battery=open(STORE);check(battery.read(RESERVE_MODE)==1 && battery.read(LEVEL)>amount/4,"25% reserve with ordinary charge");shot="ui-reserve-25";});
        run(()->{var battery=(PowerMenu)p.containerMenu;check(battery.clickMenuButton(p,7),"50% reserve selection");delay=10;});
        run(()->{var battery=(PowerMenu)p.containerMenu;check(battery.read(RESERVE_MODE)==2 && battery.read(LEVEL)<amount/2,"charge below configured 50% floor");shot="ui-reserve-50-low";});
        run(()->{
            p.closeContainer();var n=node(STORE);var tag=n.saveWithoutMetadata(w.registryAccess());tag.putInt("fe",amount*75/100);n.loadCustomOnly(tag,w.registryAccess());n.setChanged();delay=10;
        });
        run(()->{var battery=open(STORE);check(battery.read(RESERVE_MODE)==2&&battery.read(LEVEL)>amount/2,"50% reserve plus usable charge");shot="ui-reserve-50";});
        run(()->{var battery=(PowerMenu)p.containerMenu;check(battery.clickMenuButton(p,7),"reserve off selection");delay=10;});
        run(()->{var battery=(PowerMenu)p.containerMenu;check(battery.read(RESERVE_MODE)==0,"no reserve marker in off mode");shot="ui-reserve-off";});
        run(()->{p.closeContainer();pass("real battery screen 25%, 50%, below floor, and off; underlying menu values verified");});
    }
    private void economyTrial(){
        run(()->{
            checkLight(true,true,true);
            var menu=open(STORE);
            check(menu.read(RESERVE_MODE)==0,"old battery has no reserved floor");
            check(menu.clickMenuButton(p,7)&&menu.read(RESERVE_MODE)==1,"battery owner selects 25 percent reserve");
            amount=menu.read(MAX);
            check(amount>=1000,"ordinary battery capacity");
            check(node(STORE).saveWithoutMetadata(w.registryAccess()).getInt("reserveMode")==1,"reserve persists in chunk data");
            shot="ui-energy-reserve";
        });
        run(()->{
            p.closeContainer();
            flip(ENGINE,0);
            seedEconomyStore(amount/4+5);
            delay=12;
        });
        run(()->{
            checkLight(false,false,false);
            int remainder=node(STORE).charge()-amount/4;
            check(remainder>=0 && remainder<2,"ordinary lamps stay above protected floor");
            var external=w.getCapability(Capabilities.EnergyStorage.BLOCK,STORE,Direction.DOWN);
            check(external!=null && external.extractEnergy(100000,true)==remainder,"simulated external port cannot reach reserve");
            check(external.extractEnergy(100000,false)==remainder && node(STORE).charge()==amount/4 &&
                external.extractEnergy(100000,true)==0 && external.extractEnergy(100000,false)==0,"real external port cannot reach reserve");
            check(open(STORE).read(RESERVE_MODE)==1,"floor survives NBT load");
            p.closeContainer();
            seedEconomyStore(amount*9/10);
            flip(ENGINE,0);
        });
        run(()->{
            flip(ENGINE,7);
            check(node(ENGINE).saveWithoutMetadata(w.registryAccess()).getBoolean("economy"),"generator automatic mode persists");
            delay=370;
        });
        run(()->{
            checkLight(true,true,true);
            var menu=open(ENGINE);
            check(menu.read(ENGINE_AUTO)==1 && menu.read(ENGINE_PAUSED)==1 && node(ENGINE).localRate()==0,
                "charged private circuit rests automatic engine");
            check(menu.read(BALANCE)<0 && menu.read(NET_TENTHS)<0 && menu.read(RESERVED)==amount/4,
                "meter uses actual measured negative net, reserves counted");
            fuel=node(ENGINE).charge();
            shot="ui-energy-auto";
            delay=20;
        });
        run(()->{
            check(node(ENGINE).charge()==fuel,"standby burns no fuel");
            p.closeContainer();
            seedEconomyStore(amount/4);
            delay=12;
        });
        run(()->{
            checkLight(true,true,true);
            var menu=open(ENGINE);
            check(menu.read(ENGINE_AUTO)==1 && menu.read(ENGINE_PAUSED)==0 && node(ENGINE).localRate()>0,
                "automatic generator wakes below threshold, no manual refuel");
            check(menu.clickMenuButton(p,0),"manual stop still overrides automation");
            p.closeContainer();
            delay=8;
        });
        run(()->{
            check(node(ENGINE).localRate()==0,"manual stop stays respected");
            pass("battery reserve protects actual FE port and ordinary lights, persistent mode, actual net forecast, automatic generator standby and restart, manual override");
        });
    }

    private void exercise(boolean restart) {
        if (restart) { restored(); return; }
        run(()->{
            check(p.isCreative(),"creative workroom");
            for (int i=0;i<3;i++) for (int j=0;j<6;j++) {
                String recipe=DEVICES[j]+"_"+SERIES[i];
                var expected=kit(recipe);
                var actual=p.getInventory().getItem(9+i*9+j);
                check(ItemStack.isSameItemSameComponents(expected,actual),"kit matches "+recipe);
                check(expected.getCount()==(j==2?12:j==5?2:1),"craft yield "+recipe);
            }
            checkLight(true,true,true);
            check(node(ENGINE).localRate()==54 && node(STORE).localRate()==48,"54 = 48 + 6");
            facing(ENGINE);
            p.getInventory().selected=0;
            use(ENGINE);
            check(p.containerMenu instanceof PowerMenu && w.isEmptyBlock(ENGINE.north()),"holding generator still opens the front");
            p.closeContainer();
            record();
            pass("18 recipes and workroom inventory, three lit blocks, running engine");
        });
        run(()->{
            long t=w.getGameTime()-clock;
            check(stored+48*t==node(STORE).charge() && fuel-54*t==node(ENGINE).charge(),"per tick credit conservation");
            var m=open(METER);
            check(m.read(MADE)==54 && m.read(USED)==6 && m.read(BALANCE)==48 &&
                m.read(LEFT)==node(STORE).charge() && m.read(BATTERIES)==1,"actual meter values");
            check(!m.clickMenuButton(p,0),"no source controls on passive meter");
            flip(ENGINE.west(),0);
            record();
        });
        run(()->{
            checkLight(true,true,true);
            check(node(STORE).charge()==stored-6*(w.getGameTime()-clock) &&
                node(ENGINE).charge()==fuel && node(STORE).status()==PowerNode.State.BACKUP,"reserve drift");
            var m=open(BOARD);
            check(m.read(WEST)==2 && m.read(TOP)==4 && m.read(EAST)==0,"three contact currents");
            check(!m.clickMenuButton(p,5) && m.clickMenuButton(p,2),"only three contacts");
            stale=m;
            p.closeContainer();
            pass("engine stopped from right half, all lamps on reserve, live branch ammeters");
        });
        run(()->{
            checkLight(false,false,true);
            check(node(STORE).localRate()==-2 && node(LIGHT).status()==PowerNode.State.ISOLATED,"one isolated branch");
            check(!stale.clickMenuButton(p,2),"closed menu cannot change board");
            sleeve(true);
        });
        run(()->{
            checkLight(true,true,true);
            check((open(BOARD).read(BYPASS)&2)!=0,"warn about parallel side feed");
            sleeve(false);
        });
        run(()->{
            checkLight(false,false,true);
            check(open(BOARD).read(BYPASS)==0,"insulated joint no longer bypasses breaker");
            flip(BOARD,2);
            pass("a bypass lights the open branch, shears remove it without breaking the line");
        });
        run(()->{
            checkLight(true,true,true);
            facing(CUT);
            check(p.gameMode.destroyBlock(CUT),"cut the outgoing cable");
            record();
        });
        run(()->{
            checkLight(false,false,false);
            check(node(METER).status()==PowerNode.State.NO_SOURCE,"sleeve elsewhere is not a tripped switch");
            check(node(STORE).charge()==stored && node(ENGINE).charge()==fuel,"no teleport from nearby battery");
            place(CUT,"cable_despicable");
            pass("branch isolation, cut cable and idle charge preserved");
        });
        run(()->{
            checkLight(true,true,true);
            check(node(STORE).localRate()==-6,"reconnect mixed line");
            flip(STORE.above(),0);
            flip(ENGINE,0);
            facing(ENGINE.east());
            check(p.gameMode.destroyBlock(ENGINE.east()),"disconnect engine");
            record();
        });
        run(()->{
            checkLight(false,false,false);
            check(node(ENGINE).charge()==fuel && node(STORE).charge()==stored,"no idle cost, isolated reserve");
            place(ENGINE.east(),"cable_phineas");
            pass("restart on recovered cable, isolation keeps charge, no demand burns no fuel");
        });
        run(()->{
            checkLight(true,true,true);
            check(node(ENGINE).localRate()==6 && node(STORE).localRate()==0,"isolated battery still passes line power");
            flip(STORE,0);
            pause.accept(true); record();
        });
        run(()->{
            check(node(ENGINE).charge()==fuel && node(STORE).charge()==stored,"campaign pause");
            var cached=w.getCapability(Capabilities.EnergyStorage.BLOCK,STORE,Direction.DOWN);
            check(cached!=null && cached.extractEnergy(17,false)==0 && cached.receiveEnergy(17,false)==0,"no FE while paused");
            pause.accept(false);
            pass("campaign pause holds FE balances and ports");
        });
        pad();
    }
    private void fillEngine(BlockPos pos, ItemStack stack, boolean client) {
        var menu=open(pos);
        check(!menu.getSlot(0).mayPlace(new ItemStack(Items.DIAMOND)), "reject invalid fuel");
        check(menu.getSlot(0).mayPlace(stack) && menu.getSlot(0).getItem().isEmpty(),"empty fuel chute");
        p.getInventory().setItem(8,stack);
        menu.clicked(36,0,ClickType.QUICK_MOVE,p);
        check(p.getInventory().getItem(8).isEmpty() && menu.getSlot(0).getItem().getCount()==2,"real shift transfer");
        if (client) {
            press=true;
            delay=12;
        } else {
            check(menu.clickMenuButton(p,0),"start on server");
            p.closeContainer();
        }
    }

    private static final BlockPos A=new BlockPos(46,61,64), B=A.south(5);
    /** Optional integration check. Use only a physical Powah starter cell on a fresh copy.
     * Seed it once, then let its own block tick, unchanged, push into a real cable. */
    private int externalTotal() {
        return retained.getEnergyStored()+node(A.east()).charge()+node(A.east(2)).charge();
    }
    private void external() {
        run(()->{
            var key=ResourceLocation.fromNamespaceAndPath("powah","energy_cell_starter");
            var cell=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(key).orElseThrow();
            facing(A);
            check(w.isEmptyBlock(A) && w.setBlockAndUpdate(A,cell.defaultBlockState()),"Powah starter cell");
            place(A.east(),"cable_despicable");
            place(A.east(2),"battery_standard");
            fitLight(A.east(2),Direction.EAST,"phineas");
        });
        run(()->{
            retained=w.getCapability(Capabilities.EnergyStorage.BLOCK,A,null);
            check(retained!=null && retained.canReceive() && retained.canExtract() && externalTotal()==0,"empty starter cell");
            check(!lit(A.east(3)),"no power initially");
            amount=retained.receiveEnergy(4000,false);
            check(amount>=100 && externalTotal()==amount,"seed only the external source");
            clock=w.getGameTime();
        });
        run(()->{
            check(node(A.east(2)).charge()>0 && lit(A.east(3)),"external cell powered mixed equipment");
            check(retained.getEnergyStored()<amount,"real autonomous export by Powah");
            check(externalTotal()==amount-2*(w.getGameTime()-clock),"no energy created or lost across the mod boundary");
            pass("Powah auto export. Seed "+amount+", left "+retained.getEnergyStored()+", inlet "+
                 node(A.east()).charge()+", battery "+node(A.east(2)).charge()+", spent "+(amount-externalTotal()));
            check(w.removeBlock(A,false),"disconnect external source");
            amount=node(A.east()).charge()+node(A.east(2)).charge();
            clock=w.getGameTime();
        });
        run(()->{
            check(lit(A.east(3)) && node(A.east()).charge()+node(A.east(2)).charge()==amount-2*(w.getGameTime()-clock),
                "disconnected cell no longer contributes");
            pass("cable and reserve balanced after removing external source");
            var cell=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(
                ResourceLocation.fromNamespaceAndPath("powah","energy_cell_starter")).orElseThrow();
            facing(B);
            check(w.setBlockAndUpdate(B,cell.defaultBlockState()),"direct connection");
            place(B.east(),"battery_despicable");
            fitLight(B.east(),Direction.EAST,"standard");
        });
        run(()->{
            retained=w.getCapability(Capabilities.EnergyStorage.BLOCK,B,null);
            amount=retained.receiveEnergy(1000,false);
            clock=w.getGameTime();
        });
        run(()->{
            check(lit(B.east(2)) && node(B.east()).localRate()==46,"direct input charges and supplies 2 FE/t");
            check(retained.getEnergyStored()+node(B.east()).charge()==amount-2*(w.getGameTime()-clock),
                "direct connection conserves FE");
            pass("cell directly on battery, +46 FE/t while powering lamp continuously");
        });
    }

    private void pad() {
        run(()->{
            p.setGameMode(GameType.SURVIVAL);
            for (var start : List.of(A,B)) {
                place(start,start.equals(A) ? "generator_phineas":"generator_despicable");
                place(start.east(),"cable_standard");
                place(start.east(2),start.equals(A) ? "battery_standard":"battery_phineas");
                fitLight(start.east(2),Direction.EAST,"despicable");
            }
            var back=A.east();
            facing(back.north());
            p.setYRot(90);
            hand(kit("meter_phineas"));
            p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(back).add(0,0,-.5),Direction.NORTH,back,false));
            check(node(back.north()).front()==Direction.NORTH,"wall meter aligns with cable face from an angle");
        });
        run(()->{
            check(!lit(A.east(3)) && !lit(B.east(3)),"initial empty supplies");
            check(w.getCapability(Capabilities.EnergyStorage.BLOCK,A,Direction.NORTH)==null,"no front socket");
            check(w.getCapability(Capabilities.EnergyStorage.BLOCK,A.west(),Direction.WEST)==null,"no proxy socket");
            retained=w.getCapability(Capabilities.EnergyStorage.BLOCK,B.east(2),Direction.DOWN);
            check(retained!=null && retained.canReceive() && retained.canExtract(),"real FE storage");
            int initial=retained.getEnergyStored();
            check(retained.receiveEnergy(-2,false)==0 && retained.extractEnergy(-2,false)==0,"negative amounts rejected");
            check(retained.receiveEnergy(100,true)==48 && retained.getEnergyStored()==initial,"simulation is free");
            check(retained.receiveEnergy(33,false)==33 && retained.receiveEnergy(100,false)==15 &&
                retained.receiveEnergy(1,false)==0 && retained.extractEnergy(1,false)==0,"one directional per-tick budget");
            fillEngine(A,new ItemStack(Items.CHARCOAL,2),true);
        });
        run(()->{
            p.closeContainer();
            check(lit(A.east(3)) && node(A).localRate()==50,"real client start, 48 FE/t plus one lamp");
            check(node(A).charge()>0 && node(A).charge()<144000,"charcoal credit");
            check(!press,"client pressed");
            check(retained.getEnergyStored()<48,"external injection supplies isolated lamp");
            flip(B.east(2),0);
            check(retained.extractEnergy(1,false)==0,"cached FE sees manual isolation immediately");
            fillEngine(B,new ItemStack(Items.COAL_BLOCK,2),false);
        });
        run(()->{
            check(!lit(B.east(3)) || node(B).localRate()==2,"pass-through while accumulator isolated");
            check(node(B).charge()>1200000 && node(B).charge()<1296000,"coal block gives nine charges");
            flip(B.east(2),0);
            for (int j=1;j<=4;j++) place(A.east().south(j),j%2==0?"cable_despicable":"cable_phineas");
            for (int j=1;j<=2;j++) place(A.east(2).south(j),"cable_standard");
            pass("survival placement, chute, real client start packet, sided FE, charcoal and coal block");
        });
        run(()->{
            check(lit(A.east(3)) && lit(B.east(3)),"both loads");
            check(node(A).localRate()+node(B).localRate()==100,"two generators account for 100 FE/t in a loop");
            check(node(A.east(2)).localRate()==48 && node(B.east(2)).localRate()==48,"two batteries");
            flip(B,0);
        });
        run(()->{
            check(node(A).localRate()==64 && node(B).localRate()==0 && lit(B.east(3)),"merged supply limit");
            check(node(A.east(2)).localRate()+node(B.east(2)).localRate()==60,"64 = 4 + 60");
            var outlet=w.getCapability(Capabilities.EnergyStorage.BLOCK,A,Direction.SOUTH);
            check(outlet!=null && !outlet.canReceive() && outlet.extractEnergy(10,false)==0,"shared generator limit");
            flip(A,0);
        });
        run(()->{
            int total=node(A.east(2)).charge()+node(B.east(2)).charge();
            amount=total; clock=w.getGameTime();
        });
        run(()->{
            check(amount-node(A.east(2)).charge()-node(B.east(2)).charge()==4*(w.getGameTime()-clock),
                "only actual loads debit reserves, no battery ping-pong");
            int out=retained.extractEnergy(500,true);
            check(out==30 && retained.extractEnergy(500,false)==out && retained.extractEnergy(1,false)==0,
                "discharge budget includes the internal load");
            pass("two generators and two batteries, loop and merged lines, no double spending");
            flip(B.east(2),0);
            amount=node(B.east(2)).charge();
            check(amount>0,"stored charge before moving");
        });
        run(()->{
            var at=B.east(2);
            facing(at);
            hand(new ItemStack(Items.IRON_PICKAXE));
            check(p.gameMode.destroyBlock(at.above()) && w.isEmptyBlock(at) && w.isEmptyBlock(at.above()),"upper removal");
            check(retained.getEnergyStored()==0 && retained.extractEnergy(1,false)==0 &&
                retained.receiveEnergy(1,false)==0,"stale capability revoked");
            var drops=w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new AABB(at).inflate(2));
            check(drops.size()==1 && drops.getFirst().getItem().getCount()==1,"one kit, no duplicate machine");
            hand(drops.getFirst().getItem().copy());
            drops.getFirst().discard();
            var hit=new BlockHitResult(Vec3.atCenterOf(at.below()).add(0,.5,0),Direction.UP,at.below(),false);
            p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
            check(node(at).charge()==amount && p.getMainHandItem().isEmpty(),"moved battery keeps FE once");
            pass("survival break from top, exactly one charged kit and no stale energy port");
            facing(A.east().south(3));
            check(p.gameMode.destroyBlock(A.east().south(3)),"split networks");
            flip(B.east(2),0);
        });
        run(()->{
            check(lit(A.east(3)) && !lit(B.east(3)),"split components isolated");
            var inlet=w.getCapability(Capabilities.EnergyStorage.BLOCK,B.east(),Direction.UP);
            check(inlet!=null && inlet.canReceive() && !inlet.canExtract(),"one-way external inlet");
            check(inlet.receiveEnergy(51,false)==51 && inlet.receiveEnergy(90,false)==77 &&
                inlet.receiveEnergy(1,false)==0,"external line inlet cap");
            amount=node(B.east()).charge();
        });
        run(()->{
            check(lit(B.east(3)) && node(B.east()).charge()<amount,"real FE via cable to device");
            p.setGameMode(GameType.CREATIVE);
            flip(ENGINE,0);
            flip(STORE,0);
            flip(BOARD,1);
        });
        run(()->{
            checkLight(false,false,false);
            record();
            var m=open(ENGINE);
            int coal=m.getSlot(0).getItem().getCount();
            check(coal>0 && m.read(ENABLED)==0,"stopped fuel retained");
            p.closeContainer();
            try {
                Files.writeString(save.resolve("power-expected.txt"), stored+" "+fuel+" "+coal, StandardOpenOption.CREATE_NEW);
            } catch (java.io.IOException e) { throw new AssertionError(e); }
            pass("split and external cable input, snapshot "+stored+" FE + "+fuel+" fuel FE, "+coal+" unspent coal");
        });
    }
    private void restored() {
        run(()->{
            try {
                String[] expected=Files.readString(save.resolve("power-expected.txt")).split(" ");
                check(node(STORE).charge()==Integer.parseInt(expected[0]) &&
                    node(ENGINE).charge()==Integer.parseInt(expected[1]),"exact FE after client and server restart");
                var m=open(ENGINE);
                check(m.read(ENABLED)==0 && m.getSlot(0).getItem().is(Items.COAL) &&
                    m.getSlot(0).getItem().getCount()==Integer.parseInt(expected[2]),"hopper and ignition restored");
                check(open(BOARD).read(CONTACTS)==6,"breaker positions saved");
                check(open(STORE).read(ENABLED)==0,"isolated reserve saved");
                checkLight(false,false,false);
                flip(STORE,0);
            } catch (java.io.IOException e) { throw new AssertionError(e); }
        });
        run(()->{
            checkLight(true,true,false);
            check(node(STORE).localRate()==-4,"restored reserve powers only connected branches");
            flip(BOARD,1);
            flip(ENGINE.west(),0);
        });
        run(()->{
            checkLight(true,true,true);
            check(node(ENGINE).localRate()==54 && node(STORE).localRate()==48,"resume charging after restart");
            pass("exact charge, remaining fuel, inventory, switches, ownership, reserve and resumed production");
        });
    }
}
