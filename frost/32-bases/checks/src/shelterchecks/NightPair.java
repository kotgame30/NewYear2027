package shelterchecks;

import java.util.*;
import frostbases.*;
import static frostbases.StationMenu.*;
import static frostbases.RaidPolicy.Action.*;
import static shelterchecks.Scenario.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Dedicated loopback only. Scenario owns the empty-world, path and network guards.
 * All interactive endpoints are real blocks built from recipe output by the first client.
 * Two menus can view the monitor, but a guest never gains the operator controls. */
final class NightPair {
    private static final BlockPos HUB=new BlockPos(96,10,96), SAFE=HUB.east(2);
    private static final BlockPos CELL=HUB.west(8).south(7),CAM=CELL.east(),TV=CAM.east(),DESK=TV.east(),
        EYE=DESK.east(),SNOW=EYE.east(),TRIP=SNOW.east(),FLAP=TRIP.north(),BELL=TRIP.east(),BREW=BELL.east();
    private static final BlockPos VALVE=HUB.east(3).south(7), BASIN=VALVE.north();
    private static final BlockPos STOP=HUB.east(8).south(8);
    private final Scenario q;
    private final ServerLevel w;
    private int charge;
    private StationMenu stale;
    NightPair(Scenario trial,ServerLevel world){q=trial;w=world;}
    private ServerPlayer master(){return q.owner;}
    private ServerPlayer visitor(){return q.guest;}
    private PowerNode n(BlockPos at){return (PowerNode)Objects.requireNonNull(w.getBlockEntity(at));}
    private StationMenu station(ServerPlayer p){
        check(p.containerMenu instanceof StationMenu,"no instrument for "+p.getScoreboardName());
        return (StationMenu)p.containerMenu;
    }
    private void button(ServerPlayer p,int key){
        check(station(p).clickMenuButton(p,key),"button "+key+" at "+q.phase);
    }
    private void near(ServerPlayer p,BlockPos at){
        if(p.containerMenu!=p.inventoryMenu)p.closeContainer();
        q.position(p,at);
    }
    private void work(BlockPos at){
        var p=master();
        near(p,at);q.hand(p,ItemStack.EMPTY);p.setShiftKeyDown(true);
        try {q.use(p,at);} finally {p.setShiftKeyDown(false);}
        station(p);
    }
    private void part(BlockPos at,String name){
        var p=master();near(p,at);
        var item=q.recipe(name+"_standard").copyWithCount(1);
        if(at.equals(CELL))CustomData.update(DataComponents.CUSTOM_DATA,item,t->t.putInt("remaining_fe",382000));
        q.hand(p,item);
        var hit=new BlockHitResult(Vec3.atCenterOf(at.below()).add(0,.5,0),Direction.UP,at.below(),false);
        var action=p.gameMode.useItemOn(p,w,item,InteractionHand.MAIN_HAND,hit);
        check(action.consumesAction() && item.isEmpty() && n(at).type().id().equals(name),"install "+name+" "+at);
    }
    private void holdAndListen(ServerPlayer p){
        var finder=q.recipe("finder");
        CustomData.update(DataComponents.CUSTOM_DATA,finder,t->{t.putInt("fe",800);t.putInt("band",2);});
        q.hand(p,finder);
        p.gameMode.useItem(p,w,finder,InteractionHand.MAIN_HAND);
    }
    // Read the same payload the finite receiver samples. No production test hooks.
    private FieldPing signal(ServerPlayer p) throws Exception {
        var test=Class.forName("frostbases.Marks").getDeclaredMethod("listen",ServerPlayer.class,int.class);
        test.setAccessible(true);
        return (FieldPing)test.invoke(null,p,0);
    }
    private void untouched() throws Exception {
        check(q.countInVault()==11 && !RaidPolicy.permits(visitor(),SAFE,WITHDRAW),"vault access leaked");
    }
    private void inventory() throws Exception {
        check(q.countInVault()==9 && q.diamonds(visitor())==2 &&
            !RaidPolicy.permits(visitor(),SAFE,BREACH) && !RaidPolicy.permits(visitor(),SAFE,WITHDRAW),
            "expected one shared raid receipt, 9 + 2");
    }
    private static final int[] GUEST_ACTIONS={PRINT,LEFT,DRIVE,SWITCH,PERMIT,TILT,ZOOM,ON_CALL,CARD+3,ASSIGN,DELIVERY+3,ROUTE,FLOOD,HEIGHT};
    private int exposure;
    private static final int PAPER_SLOT=33;
    private void inspect(ServerPlayer v){
        var sheet=v.getInventory().getItem(PAPER_SLOT);
        var ref=sheet.get(DataComponents.CUSTOM_DATA);
        check(sheet.getCount()==1 && ref!=null && ref.getUnsafe().getAllKeys().equals(Set.of("frostbases_print")),
            "the physical print should carry no payload or operator details");
        check(v.getOffhandItem().isEmpty(),"empty hand for print");
        v.setItemInHand(InteractionHand.OFF_HAND,v.getInventory().removeItemNoUpdate(PAPER_SLOT));
        v.gameMode.useItem(v,w,sheet,InteractionHand.OFF_HAND);
        check(v.containerMenu instanceof PrintMenu && v.containerMenu.stillValid(v),"buyer cannot examine paper");
    }
    private void fold(ServerPlayer v){
        check(v.containerMenu instanceof PrintMenu,"expired early");
        var open=v.containerMenu;
        v.getInventory().setItem(PAPER_SLOT,v.getOffhandItem().split(1));
        check(!open.stillValid(v),"examined after losing sheet");
        v.closeContainer();
    }
    private boolean sellPrint(){
        var v=visitor();var o=master();
        q.delay=10;
        switch(exposure++){
            case 0->{
                check(v.getOffhandItem().is(Items.PAPER),"guest consumed film");
                v.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
                v.teleportTo(w,CAM.getX()+.2,10,CAM.getZ()-4.2,0,0);
                o.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.PAPER));
                near(o,TV);q.hand(o,ItemStack.EMPTY);q.use(o,TV);
                station(o);q.delay=32;
            }
            case 1->{
                button(o,PRINT);
                check(!o.getOffhandItem().is(Items.PAPER) && o.getOffhandItem().getCount()==1,"physical print missing");
            }
            case 2->{
                check(!station(o).clickMenuButton(o,PRINT),"same sheet printed twice");
                o.closeContainer();
                var item=o.drop(o.getOffhandItem().split(1),false);
                check(item!=null,"missing loose sheet");
                var target=item.getItem().getItem();
                item.setNoPickUpDelay();item.setPos(v.position());item.playerTouch(v);
                check(v.getInventory().countItem(target)==1 && o.getInventory().countItem(target)==0,"print transfer");
                for(int i=0;i<36;i++)if(i!=PAPER_SLOT && v.getInventory().getItem(i).is(target)){
                    check(v.getInventory().getItem(PAPER_SLOT).isEmpty(),"paper slot occupied");
                    v.getInventory().setItem(PAPER_SLOT,v.getInventory().removeItemNoUpdate(i));break;
                }
                inspect(v);q.delay=35;
            }
            case 3->{
                fold(v);pass("one physical exposure, guest denied printing, transfer without live access");return true;
            }
        }
        return false;
    }
    private int dodge,dodgeTicks;
    private boolean tryDodge(){
        var v=visitor();
        int remaining=n(SNOW).dial()>>23;
        boolean slowed=v.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
        q.delay=0;
        if(dodge==0){
            check(remaining==2 && slowed && v.getHealth()==v.getMaxHealth(),"nonlethal snow should make contact "+n(SNOW).dial());
            dodge=1;
            return false;
        }
        if(dodge==1){
            if(remaining==2){
                check(++dodgeTicks<180,"no second arc");
                return false;
            }
            check(!slowed && remaining==1 && ((n(SNOW).dial()>>11)&7)==3,"second charge should be in flight");
            // Move only after the actual magazine decrement. Stay in the same sector.
            v.teleportTo(w,SNOW.getX()+2,10,SNOW.getZ()-4.5,0,8);
            dodge=2;q.delay=14;return false;
        }
        check(!slowed && remaining==1 && v.getHealth()==v.getMaxHealth(),"snow followed the runner or refunded a miss");
        pass("one hit slowed without damage, sidestep during second flight escaped after debit");
        return true;
    }
    private int loading;
    private boolean delivery() throws Exception {
        var o=master();var v=visitor();
        q.delay=7;
        switch(loading++){
            case 0 -> {near(v,BELL);work(BREW);button(o,PERMIT);}
            case 1 -> {button(o,ASSIGN);q.delay=23;}
            case 2 -> check(!station(o).clickMenuButton(o,ISSUE),"stale reading permission became a delivery");
            case 3 -> {
                button(o,DELIVERY+3);o.closeContainer();
                var stored=n(BREW).saveWithoutMetadata(w.registryAccess()).getCompound("post");
                check("AMBER".equals(stored.getString("delivery")) &&
                    !n(BREW).getUpdateTag(w.registryAccess()).contains("post"),"private honey request");
                q.hand(v,ItemStack.EMPTY);q.use(v,BREW);
                check(v.containerMenu==v.inventoryMenu,"supplier saw controls");
            }
            case 4 -> {
                var bottle=new ItemStack(Items.POTION);
                bottle.set(DataComponents.POTION_CONTENTS,new net.minecraft.world.item.alchemy.PotionContents(
                    net.minecraft.world.item.alchemy.Potions.WEAKNESS));
                q.hand(v,bottle);q.use(v,BREW);
                check(v.getMainHandItem().is(Items.POTION),"wrong supply lost");
            }
            case 5 -> {
                check(n(BREW).dial()>>23==0,"substituted brew");
                q.hand(v,q.recipe("resin_dose").copyWithCount(2));q.use(v,BREW);
                check(v.getMainHandItem().getCount()==2,"partial refill lost");
            }
            case 6 -> {
                check(n(BREW).dial()>>23==0,"short batch counted as a bottle");
                q.hand(v,new ItemStack(Items.HONEY_BOTTLE));q.use(v,BREW);
                check(v.getMainHandItem().is(Items.GLASS_BOTTLE),"bottle not exchanged");
            }
            case 7 -> {
                check(n(BREW).dial()>>23==3 && (n(BREW).dial()&7)==0,"delivery armed the flask");
                q.hand(v,new ItemStack(Items.HONEY_BOTTLE));q.use(v,BREW);
                check(v.getMainHandItem().is(Items.HONEY_BOTTLE),"reused spent assignment");
                work(BREW);button(o,PERMIT);
            }
            case 8 -> {button(o,ASSIGN);q.delay=23;}
            case 9 -> {
                button(o,DELIVERY+3);o.closeContainer();
                q.hand(v,new ItemStack(Items.BRUSH));q.use(v,BREW);
                check(!n(BREW).lined(),"delivery allowed a change of finish");
            }
            case 10 -> {
                q.hand(v,q.recipe("resin_dose").copyWithCount(5));q.use(v,BREW);
                check(v.getMainHandItem().getCount()==2 && v.containerMenu==v.inventoryMenu,"one complete winter batch");
            }
            case 11 -> {
                check(n(BREW).dial()>>23==6 && (n(BREW).dial()&7)==0,"dry delivery changed power or wrong count");
                q.hand(v,q.recipe("resin_dose").copyWithCount(4));q.use(v,BREW);
                check(v.getMainHandItem().getCount()==4,"dry order could be replayed");
                near(v,EYE);work(SNOW);button(o,PERMIT);
            }
            case 12 -> {button(o,ASSIGN);q.delay=18;}
            case 13 -> {
                button(o,DELIVERY+2);o.closeContainer();
                q.hand(v,new ItemStack(Items.SNOWBALL,3));q.use(v,SNOW);
                check(v.getMainHandItem().isEmpty(),"load snow by hand");
            }
            default -> {
                check(n(SNOW).dial()>>23==3 && (n(SNOW).dial()&1)==0,"deposit changed arming");
                q.use(v,SNOW);check(v.containerMenu==v.inventoryMenu,"supplier kept permit");
                untouched();
                pass("honey and dry deliveries, wrong potion, short batch, brush and replay refused, empty glass and no panel rights");
                return true;
            }
        }
        return false;
    }
    private int guestAction;
    private boolean gated(){
        // Space untrusted requests beyond the menu rate limit, then prove the
        // subscription is still valid with a harmless, authorised operation.
        var guest=visitor();
        if(guestAction<GUEST_ACTIONS.length){
            int id=GUEST_ACTIONS[guestAction++];
            check(!station(guest).clickMenuButton(guest,id),"guest changed protected control "+id);
            q.delay=3;return false;
        }
        check(station(guest).clickMenuButton(guest,NEXT),"guest could not change channel");
        guestAction=0;return true;
    }
    private void faceSnow(ServerPlayer p){
        p.teleportTo(w,SNOW.getX()+.5,10,SNOW.getZ()-4.5,0,8);
    }
    private boolean wrecked(BlockPos pos){
        var state=w.getBlockState(pos);
        return state.isAir() || state.is(net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("frostbases:rubble"))) && w.getBlockEntity(pos)==null;
    }
    private void watch(){
        var v=visitor();
        near(v,TV);q.hand(v,ItemStack.EMPTY);q.use(v,TV);
        stale=station(v);
    }
    private void issued(){
        button(master(),ISSUE);master().closeContainer();
    }
    void step() throws Exception {
        var o=master();var v=visitor();
        switch(q.phase){
            case 1->{
                q.place(o,HUB,"core_standard");q.use(o,HUB);
                check(panel(o).view().title().equals("Новое убежище"),"registration");
                q.next(1);
            }
            case 2->{
                if(!RaidPolicy.permits(o,HUB,READ_CONTROLLER))return;
                near(v,HUB.east(7));near(o,SAFE);q.place(o,SAFE,"vault_phineas");
                q.use(o,SAFE);Scenario.click(o,"Закрепить");o.closeContainer();
                q.hand(o,new ItemStack(Items.DIAMOND,11));q.use(o,SAFE);Scenario.click(o,"Вложить");o.closeContainer();
                untouched();
                part(STOP,"lock");
                for(int x=0;x<=11;x++)part(CELL.south().east(x),"cable");
                part(VALVE,"sluice");
                q.hand(o,new ItemStack(Items.WATER_BUCKET));q.use(o,VALVE);
                check(o.getMainHandItem().is(Items.BUCKET),"charge one bucket");
                for(var at:List.of(BASIN.east(),BASIN.west(),BASIN.north(),BASIN.below()))
                    w.setBlockAndUpdate(at,Blocks.STONE_BRICKS.defaultBlockState());
                int x=0;
                for(String name:List.of("battery","periscope","viewer","patrol","watch","sentry","trip","horn","diffuser"))
                    part(CELL.east(x++),name);
                w.setBlockAndUpdate(FLAP,Blocks.OAK_TRAPDOOR.defaultBlockState());
                // A coloured test subject outside the movement detector's field.
                for(int dx=-5;dx<=3;dx++)for(int dy=0;dy<5;dy++){
                    var wall=dy==4?Blocks.SNOW_BLOCK:dx==-5 || dx==3?Blocks.SPRUCE_LOG:
                        dx==-3 || dx==2?dy==2?Blocks.SHROOMLIGHT:Blocks.DEEPSLATE_TILES:
                        dx==0 && dy<3?Blocks.DARK_OAK_PLANKS:dy==1?Blocks.RED_TERRACOTTA:Blocks.STONE_BRICKS;
                    w.setBlockAndUpdate(CAM.north(7).offset(dx,dy,0),wall.defaultBlockState());
                }
                q.next(32);
            }
            case 3->{
                for(var at:List.of(TV,CAM,DESK,EYE,TRIP,BELL))
                    check((n(at).dial()&2)!=0 && n(at).front()==Direction.NORTH,"unpowered or backwards "+at+" dial="+n(at).dial()+" fe="+n(CELL).charge());
                for(var at:List.of(TV,CAM,DESK)){
                    var state=n(at).getUpdateTag(w.registryAccess());
                    for(var key:List.of("post","permit","owner","rgb","journal","label","serial"))
                        check(!state.contains(key),"public "+key);
                }
                check((n(CAM).dial()>>19&15)==0,"floor camera should look up");
                // The stop is mechanical. It must not depend on FE, move the
                // inside exit, re-key the door or be adjustable by a visitor.
                var initial=n(STOP).saveWithoutMetadata(w.registryAccess()).getCompound("door");
                near(o,STOP);q.hand(o,new ItemStack(Items.CLOCK));q.use(o,STOP);
                check(n(STOP).mirrored() && !GateBlock.open(w.getBlockState(STOP)) &&
                        n(STOP).front()==Direction.NORTH,"clock opening or turning unpowered door");
                var tuned=n(STOP).saveWithoutMetadata(w.registryAccess()).getCompound("door");
                check(tuned.getBoolean("reverse"),"stop not persistent");
                tuned.remove("reverse");
                check(initial.equals(tuned),"re-key during change");
                q.hand(o,ItemStack.EMPTY);near(o,HUB);
                near(v,STOP);q.hand(v,new ItemStack(Items.CLOCK));q.use(v,STOP);
                check(v.containerMenu==v.inventoryMenu && n(STOP).mirrored() &&
                        !GateBlock.open(w.getBlockState(STOP)),"visitor changed door stop");
                var shape=n(STOP).getUpdateTag(w.registryAccess());
                check(shape.getBoolean("mirror") && !shape.contains("door") && !shape.contains("owner") &&
                    !shape.contains("batch"),"stop leaks access");
                q.hand(v,ItemStack.EMPTY);
                pass("unpowered door stop: owner only, no re-key, no public credentials");
                near(v,TV);q.use(v,TV);
                check(v.containerMenu==v.inventoryMenu,"stranger watched without permit");
                near(v,CAM);work(TV);button(o,PERMIT);q.next(33);
            }
            case 4->{
                near(v,HUB.east(6));
                check(!station(o).clickMenuButton(o,ISSUE),"guest left during confirmation");
                near(v,CAM);q.next(7);
            }
            case 5->{
                issued();near(o,DESK);v.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.PAPER));watch();q.next(35);
            }
            case 6->{
                if(!gated())return;
                untouched();
                check(!RaidPolicy.permits(v,HUB,CONFIGURE),"guest touched core");
                work(TV);button(o,PERMIT);o.closeContainer();q.next(9);
            }
            case 7->{
                if(exposure==0)check(v.containerMenu==v.inventoryMenu && !stale.stillValid(v) &&
                    !stale.clickMenuButton(v,NEXT),"revoked subscription");
                if(!sellPrint())return;
                pass("stranger refused, named permit, read-only view, server invalidation and no safe rights");
                near(v,FLAP);q.use(v,FLAP);q.next(6);
            }
            case 8->{
                check(w.getBlockState(FLAP).getValue(BlockStateProperties.OPEN) &&
                    (n(TRIP).dial()&4)!=0 && (n(DESK).dial()&4)!=0 && (n(BELL).dial()&4)!=0,
                    "real contact "+n(TRIP).dial()+" desk "+n(DESK).dial()+" siren "+n(BELL).dial());
                pass("guest opened actual trapdoor, contact, desk and siren responded");
                q.next(8);
            }
            case 9->{if(!delivery())return;work(SNOW);button(o,MODE);q.next(5);}
            case 10->{button(o,MODE);q.next(5);}
            case 11->{button(o,PERMIT);q.next(6);}
            case 12->{issued();q.next(4);}
            case 13->{work(SNOW);button(o,SWITCH);faceSnow(v);q.next(50);}
            case 14->{
                check(n(SNOW).dial()>>23==3 && (n(SNOW).dial()&3)==3,"local friend protected");
                button(o,PERMIT);o.closeContainer();near(o,DESK);q.next(9);
            }
            case 15->{q.pause=true;q.next(34);}
            case 16->{
                check(RaidPolicy.frozen(w,SNOW) && n(SNOW).dial()==0,"pause defense");
                charge=n(CELL).charge();q.next(15);
            }
            case 17->{
                check(n(CELL).charge()==charge,"pause consumed FE");
                q.pause=false;q.next(46);
            }
            case 18->{
                if(!tryDodge())return;
                near(v,CAM);near(o,SNOW);q.use(o,SNOW);q.next(10);
            }
            case 19->{
                check((n(SNOW).dial()&1)==0,"manual disarm");
                pass("friend gate is local, pause holds FE and snow, manual stop after two discharges");
                work(TV);button(o,PERMIT);q.next(5);
            }
            case 20->{issued();near(o,CAM);watch();q.next(20);}
            case 21->{q.pause=true;q.next(7);}
            case 22->{
                check(v.containerMenu==v.inventoryMenu && !stale.stillValid(v),"pause stops subscription");
                q.pause=false;q.next(16);
            }
            case 23->{
                watch();near(o,VALVE);o.teleportTo(w,VALVE.getX()+.5,VALVE.getY()+1,VALVE.getZ()-1.5,0,50);
                q.hand(o,ItemStack.EMPTY);o.setShiftKeyDown(true);q.use(o,VALVE);o.setShiftKeyDown(false);
                button(o,FLOOD);o.closeContainer();near(o,CAM);q.next(50);
            }
            case 24->{
                if(!gated())return;
                check(!w.getFluidState(BASIN).isEmpty() && n(VALVE).dial()>>23==0,"a real water cell before disconnect");
                System.out.println("FROSTBASES SWITCH");
                o.connection.disconnect(Component.literal("End of local shift"));q.next(25);
            }
            case 25->{
                check(v.containerMenu==v.inventoryMenu && !stale.stillValid(v) && RaidPolicy.frozen(w,TV) &&
                    !w.destroyBlock(CAM,true) && !w.destroyBlock(SAFE,true),"offline privacy and ownership");
                charge=n(CELL).charge();untouched();q.next(32);
            }
            case 26->{
                check(n(CELL).charge()==charge,"offline power");
                var tank=n(VALVE).saveWithoutMetadata(w.registryAccess()).getCompound("post");
                check(w.isEmptyBlock(BASIN) && tank.getInt("tank")==1000 && !tank.contains("recover")
                    && !w.setBlockAndUpdate(BASIN,Blocks.WATER.defaultBlockState()) && !w.destroyBlock(VALVE,true),"offline bounded drain");
                pass("owner logout drained one real bucket into the same protected tank; guest cannot replace or break");
                v.teleportTo(w,512.5,w.getMinBuildHeight()+4,512.5,0,0);q.next(65);
            }
            case 27->{
                if(w.hasChunkAt(TV) || w.hasChunkAt(HUB))return;
                pass("owner logout revoked the feed, no offline drain or forced chunks");
                near(v,TV);q.next(36);
            }
            case 28->{
                check(RaidPolicy.frozen(w,TV) && charge==n(CELL).charge(),"reload while owner away");
                System.out.println("FROSTBASES EXPECT REJOIN");q.next(20);
            }
            case 29->{
                q.owner=w.getServer().getPlayerList().getPlayerByName("LuckyLocal1");
                if(q.owner==null || q.owner.tickCount<22)return;
                near(q.owner,CAM);watch();q.next(13);
            }
            case 30->{
                if(!gated())return;
                v.closeContainer();near(v,SAFE);q.hand(v,new ItemStack(Items.IRON_PICKAXE));q.begin();q.next(2);
            }
            case 31->{
                if(!(v.containerMenu instanceof Panel m) || m.view().style()!=Panel.Style.RAID)return;
                Scenario.click(v,0);Scenario.click(v,0);v.closeContainer();
                inventory();near(o,TV);near(v,DESK);
                o.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.DIAMOND_PICKAXE));
                var pin=q.recipe("mark");q.hand(o,pin);o.gameMode.useItem(o,w,pin,InteractionHand.MAIN_HAND);
                check(pin.isEmpty(),"physical mark");
                var item=o.drop(o.getOffhandItem().split(1),false);
                check(item!=null,"real item drop");
                item.setNoPickUpDelay();item.setPos(v.position());item.playerTouch(v);
                check(v.getInventory().countItem(Items.DIAMOND_PICKAXE)==1 && o.getInventory().countItem(Items.DIAMOND_PICKAXE)==0,"physical transfer");
                q.next(19);
            }
            case 32->{
                check(signal(o).bars()>0 && signal(v).bars()==0,"tag attribution");
                holdAndListen(o);q.next(24);
            }
            case 33->{
                o.releaseUsingItem();inventory();v.teleportTo(w,512.5,w.getMinBuildHeight()+4,512.5,0,0);q.next(25);
            }
            case 34->{
                check(signal(o).bars()==0,"distant signal leaked");near(v,DESK);q.next(16);
            }
            case 35->{
                check(signal(o).bars()>0,"signal did not resume");inventory();
                pass("limited raid 9 + 2, physical marked tool, receiver-bound signal and finite radius");
                // Record a fresh, explicit permit just before the process boundary.
                work(TV);button(o,PERMIT);q.next(5);
            }
            case 36->{button(o,PERMIT);q.next(5);}
            case 37->{
                issued();q.finish();
            }
            default->throw new AssertionError("unrecognized step");
        }
    }
    private void shear(ServerPlayer v){
        v.setShiftKeyDown(true);
        var e=new PlayerInteractEvent.RightClickItem(v,InteractionHand.MAIN_HAND);
        try {NeoForge.EVENT_BUS.post(e);}
        finally {v.setShiftKeyDown(false);}
        check(e.isCanceled(),"mark intercept");
    }
    private static final BlockPos NEXT_HOME=HUB.east(33),EDGE=HUB.east(16),
        FUSE=CELL.west(),LINK=FUSE.south(),LEDGE=EDGE.west(2).north(3);
    private ItemEntity cutCable;
    private void protectDrop() {
        // The break rolls a random velocity. A cable touching the panel would
        // correctly protect it. Use the actual drop as a repeatable support test.
        var drops=w.getEntitiesOfClass(ItemEntity.class,new AABB(LINK).inflate(5),ItemEntity::isAlive);
        var cable=q.recipe("cable_standard").getItem();
        var wires=drops.stream().filter(e->e.getItem().is(cable)).toList();
        check(wires.size()==1 && wires.getFirst().getItem().getCount()==1,"one cable from the cut");
        cutCable=wires.getFirst();
        cutCable.setPos(LEDGE.getX()+.5,LEDGE.getY()+1,LEDGE.getZ()+.5);
        cutCable.setDeltaMovement(Vec3.ZERO);
    }
    private void lay(ServerPlayer player,BlockPos at){
        near(player,at);q.hand(player,new ItemStack(Items.BRICKS));
        var hit=new BlockHitResult(Vec3.atCenterOf(at.below()).add(0,.5,0),Direction.UP,at.below(),false);
        var used=player.gameMode.useItemOn(player,w,player.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        check(used.consumesAction() && player.getMainHandItem().isEmpty() && w.getBlockState(at).is(Blocks.BRICKS),
            "wall across boundary "+at);
    }

    void afterRestart() throws Exception {
        var o=master();var v=visitor();
        switch(q.phase){
            case 1->{
                near(o,CAM);near(v,TV);
                check(n(STOP).mirrored() && !GateBlock.open(w.getBlockState(STOP)) &&
                    n(STOP).front()==Direction.NORTH,"reversed door after restart");
                pass("direction retained on a closed lock across restart");
                check((n(SNOW).dial()>>23)==1 && (n(SNOW).dial()&1)==0,"disabled equipment and paid magazine");
                inventory();
                check(signal(o).bars()>0 && signal(v).bars()==0,"saved mark");
                watch();q.next(34);
            }
            case 2->{
                if(!gated())return;
                v.closeContainer();
                int slot=-1;
                for(int i=0;i<36;i++)if(v.getInventory().getItem(i).is(Items.DIAMOND_PICKAXE)){slot=i;break;}
                check(slot>=0,"one saved pickaxe");
                v.setItemInHand(InteractionHand.OFF_HAND,v.getInventory().removeItemNoUpdate(slot));
                q.hand(v,new ItemStack(Items.SHEARS));shear(v);
                check(v.getOffhandItem().is(Items.DIAMOND_PICKAXE),"clean equipment saved");
                q.next(18);
            }
            case 3->{
                check(signal(o).bars()>0,"removed housing can serve as decoy");
                var pin=q.recipe("mark").getItem();
                int slot=-1;
                for(int i=0;i<36;i++)if(v.getInventory().getItem(i).is(pin)){slot=i;break;}
                check(slot>=0 && v.getInventory().countItem(pin)==1,"one receiver decoy");
                var tool=v.getOffhandItem();
                v.setItemInHand(InteractionHand.OFF_HAND,v.getInventory().removeItemNoUpdate(slot));
                v.getInventory().setItem(slot,tool);shear(v);
                check(v.getOffhandItem().isEmpty() && v.getInventory().countItem(Items.DIAMOND_PICKAXE)==1 &&
                    v.getInventory().countItem(pin)==0,"second cut");
                q.next(16);
            }
            case 4->{
                check(signal(o).bars()==0,"muted decoy");
                if(exposure++==0){inspect(v);q.delay=28;return;}
                fold(v);inventory();watch();
                pass("restart retained the same inspectable print");
                pass("process restart, permit and loot bounds, exact charges, single physical marked pick recovered");
                q.next(35);
            }
            case 5->{
                if(v.containerMenu==stale)return;
                check(!stale.stillValid(v) && !stale.clickMenuButton(v,QUALITY),"no post-expiry menu replays");
                near(v,TV);q.use(v,TV);
                check(v.containerMenu==v.inventoryMenu,"expiry refused new feed");
                inventory();pass("one-minute permit expired with the screen open");
                // Two small registered plots with a shared edge. Use only the isolated
                // fixture platform and the same players who completed the earlier raid.
                for(var floor:BlockPos.betweenClosed(HUB.offset(13,-1,-5),NEXT_HOME.offset(2,-1,4)))
                    w.setBlockAndUpdate(floor,Blocks.STONE_BRICKS.defaultBlockState());
                near(v,NEXT_HOME);q.place(v,NEXT_HOME,"core_standard");q.use(v,NEXT_HOME);
                check(panel(v).view().title().equals("Новое убежище"),"neighbour claimed separately");
                q.next(18);
            }
            case 6->{
                if(!RaidPolicy.permits(v,NEXT_HOME,READ_CONTROLLER))return;
                v.closeContainer();
                lay(v,EDGE.east()); // registered next door
                lay(v,EDGE.west()); // visitor placement in the host's volume
                near(v,NEXT_HOME);lay(o,EDGE);lay(o,LEDGE);
                part(LINK,"cable");part(FUSE,"last_seal");
                near(o,HUB);q.next(40);
            }
            case 7->{
                near(v,FUSE);q.hand(v,new ItemStack(Items.ENDER_EYE,2));q.use(v,FUSE);
                check(v.containerMenu==v.inventoryMenu && v.getMainHandItem().getCount()==2,"intruder activated end panel");
                near(v,SAFE);q.hand(v,ItemStack.EMPTY);
                check((n(FUSE).dial()&2)!=0,"armed panel has no power");
                near(o,FUSE);q.hand(o,new ItemStack(Items.ENDER_EYE,4));q.use(o,FUSE);
                button(o,CENSUS);q.next(169);
            }
            case 8->{
                button(o,ACCEPT);o.closeContainer();
                check(o.getMainHandItem().getCount()==2,"no first payment");
                near(o,HUB);q.next(17);
            }
            case 9->{
                check((n(FUSE).dial()>>11&7)==2,"first countdown");
                near(v,LINK);q.hand(v,new ItemStack(Items.IRON_PICKAXE));
                check(v.gameMode.destroyBlock(LINK) && w.getBlockState(LINK).isAir(),"cut cable");
                near(v,SAFE);q.next(72);
            }
            case 10->{
                check((n(FUSE).dial()&4)==0 && w.getBlockState(EDGE).is(Blocks.BRICKS)
                    && o.getMainHandItem().getCount()==2 && RaidPolicy.permits(o,HUB,CONFIGURE),"outage did not abort cleanly");
                inventory();
                pass("paid countdown interrupted when raider cut a single cable; no refund or damage");
                protectDrop();
                var paid=o.getMainHandItem().copy();part(LINK,"cable");q.hand(o,paid);
                near(o,FUSE);q.next(40);
            }
            case 11->{
                q.use(o,FUSE);button(o,CENSUS);q.next(168);
            }
            case 12->{
                button(o,ACCEPT);o.closeContainer();
                check(o.getMainHandItem().isEmpty(),"second confirmation cost");
                near(o,HUB);near(v,FUSE);q.hand(v,ItemStack.EMPTY);q.use(v,FUSE);
                check(v.containerMenu==v.inventoryMenu,"recipient reached owner-only menu");
                near(v,SAFE);q.next(44);
            }
            case 13->{
                check((n(FUSE).dial()>>11&7)==2 && w.getBlockState(EDGE).is(Blocks.BRICKS),
                    "visitor cancelled or dismantled without warning");
                inventory();q.next(1090);
            }
            case 14->{
                check(wrecked(EDGE),"clear owner wall survived");
                check(wrecked(FUSE) && wrecked(LINK),"unoccupied seal or cable remained");
                check(w.getBlockState(EDGE.west()).is(Blocks.BRICKS) && w.getBlockState(EDGE.east()).is(Blocks.BRICKS),
                    "guest or neighbour wall lost");
                check(w.getBlockState(LEDGE).is(Blocks.BRICKS) && cutCable.isAlive()
                    && cutCable.blockPosition().equals(LEDGE.above()) && cutCable.getItem().getCount()==1,
                    "support or single dropped cable lost");
                pass("clear seal and cable lost, one real cable drop retained its support");
                check(!RaidPolicy.permits(o,HUB,CONFIGURE) && RaidPolicy.held(w,HUB),"damaged host controller");
                inventory();near(v,NEXT_HOME);near(o,SAFE);
                check(RaidPolicy.permits(o,SAFE,WITHDRAW) && RaidPolicy.permits(v,NEXT_HOME,CONFIGURE)
                    && v.isAlive() && q.diamonds(v)==2,"adjacent base, visitor, safe or receipt damaged");
                pass("last seal: neighbour and guest walls kept, host wall gone, both owners retain rights, 9 + 2");
                q.finish();
            }
            default->throw new AssertionError("unrecognized return step");
        }
    }
}
