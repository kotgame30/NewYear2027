package shelterchecks;

import frostbases.*;
import static frostbases.RaidPolicy.Action.*;
import static frostbases.StationMenu.*;
import static shelterchecks.Scenario.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

/** Two real survival clients and an ordinary exchange barrel. One player
 * wins each race. A former video observer gets no access to the print tray. */
final class PhotoPair {
    private static final BlockPos CORE=new BlockPos(96,10,96);
    private static final BlockPos TV=CORE.east(3).south(3), LENS=TV.east(3), BEAM=TV.east(4), ECHO=TV.east(6);
    private static final BlockPos BARREL=TV.west(2), JOURNAL=TV.east(2);
    private final Item photo=BuiltInRegistries.ITEM.get(ResourceLocation.parse("frostbases:impression"));
    private final Scenario q;
    private final ServerLevel w;
    private final ServerPlayer master,scout;
    private long started;
    private int loop;
    private float health;
    private ItemStack trade;
    PhotoPair(Scenario q,ServerLevel w){
        this.q=q;this.w=w;
        master=q.owner;scout=q.guest;
    }
    private PowerNode node(BlockPos at){return (PowerNode)w.getBlockEntity(at);}
    private CompoundTag state(){return node(TV).saveWithoutMetadata(w.registryAccess()).getCompound("post");}
    private static CompoundTag report(ServerPlayer p){
        try{
            var last=StationMenu.class.getDeclaredField("last");
            last.setAccessible(true);
            p.containerMenu.broadcastChanges();
            return (CompoundTag)last.get(p.containerMenu);
        }catch(ReflectiveOperationException ex){throw new AssertionError(ex);}
    }
    private int count(ServerPlayer p){return p.getInventory().countItem(photo);}
    private void hands(ServerPlayer p){
        check(count(p)==0,"test uses empty hands only before the race");
        q.hand(p,ItemStack.EMPTY);
        p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
    }
    private void place(){
        q.position(scout,CORE.west(5));
        var bank=TV.south().west(2);
        q.position(master,bank);
        var battery=q.recipe("battery_standard");
        CustomData.update(DataComponents.CUSTOM_DATA,battery,t->t.putInt("remaining_fe",150000));
        q.hand(master,battery);
        var foot=bank.below();
        master.gameMode.useItemOn(master,w,battery,InteractionHand.MAIN_HAND,
            new BlockHitResult(foot.getCenter().add(0,.5,0),Direction.UP,foot,false));
        check(node(bank).charge()==150000,"physical power");
        for(int i=-1;i<=6;i++){
            var at=TV.south().east(i);
            q.position(master,at);q.place(master,at,"cable_standard");
        }
        q.position(master,JOURNAL);q.place(master,JOURNAL,"patrol_standard");
        for(var at:new BlockPos[]{TV,LENS,BEAM,ECHO}){
            q.position(master,at);
            q.place(master,at,(at.equals(TV)?"viewer":at.equals(LENS)?"lens":at.equals(BEAM)?"beam":"dummy")+"_standard");
            check(node(at).front()==Direction.NORTH,"north guide "+at);
        }
        w.setBlockAndUpdate(BEAM.north(8),Blocks.POLISHED_ANDESITE.defaultBlockState());
        w.setBlockAndUpdate(BARREL,Blocks.BARREL.defaultBlockState());
        hands(master);hands(scout);health=scout.getHealth();
        master.getInventory().setItem(14,new ItemStack(Items.PAPER,2));
        scout.getInventory().setItem(14,new ItemStack(Items.PAPER));
    }
    private void key(int id){
        check(master.containerMenu instanceof StationMenu m && m.clickMenuButton(master,id),"owner action "+id);
    }
    private void block(int id){
        check(scout.containerMenu instanceof StationMenu m && !m.clickMenuButton(scout,id),"observer refused "+id);
    }
    private void window(ServerPlayer who){
        boolean owner=who==master;
        who.teleportTo(w,TV.getX()+(owner?-.55:.5),10,TV.getZ()-2.35,0,23);
        q.use(who,TV);
        check(who.containerMenu instanceof StationMenu,"view local monitor");
        who.containerMenu.broadcastChanges();
    }
    private void cross(){
        master.closeContainer();
        scout.teleportTo(w,BEAM.getX()+.5,10,BEAM.getZ()-4.5,0,17);
    }
    private void printed(){
        var secret=state();
        var publicPart=node(TV).getUpdateTag(w.registryAccess());
        check(secret.hasUUID("trayPhoto") && !secret.contains("rgb") && !secret.getBoolean("trayPaper") &&
            !publicPart.contains("trayPhoto") && !publicPart.contains("rgb") &&
            (node(TV).dial()&(1<<22))!=0 && (node(BEAM).dial()&4)!=0,"sheet in local tray, no client frame "+secret);
        check((node(ECHO).dial()>>>7&7)==6 && scout.getHealth()==health,"false target reacts without damage");
        check(scout.containerMenu==scout.inventoryMenu && count(scout)==0 && !RaidPolicy.permits(scout,CORE,CONFIGURE),
            "no guest copy or control");
        window(master);
        scout.teleportTo(w,TV.getX()+.5,10,TV.getZ()-2.35,0,28);
    }
    private void pull(){
        scout.setShiftKeyDown(true);
        var to=TV.getCenter().add(0,-.27,-.4375);
        scout.lookAt(Anchor.EYES,to);
        var hit=w.clip(new ClipContext(scout.getEyePosition(),to.add(0,0,.03),ClipContext.Block.OUTLINE,
            ClipContext.Fluid.NONE,scout));
        check(hit.getType()==HitResult.Type.BLOCK && hit.getBlockPos().equals(TV),"physical lip "+hit);
        scout.gameMode.useItemOn(scout,w,scout.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        check(scout.containerMenu==scout.inventoryMenu,"no view from the lip");
    }
    private void barrel(ServerPlayer p){
        q.position(p,BARREL);q.use(p,BARREL);
        check(p.containerMenu instanceof ChestMenu,"ordinary exchange barrel");
    }
    private ItemStack inBarrel(){return ((Container)w.getBlockEntity(BARREL)).getItem(0);}
    void step(){
        switch(q.phase){
            case 1->{
                q.place(master,CORE,"core_standard");q.use(master,CORE);
                check(panel(master).view().title().equals("Новое убежище"),"registration");q.next(1);
            }
            case 2->{
                if(!RaidPolicy.permits(master,CORE,READ_CONTROLLER))return;
                check(!master.isCreative() && !scout.isCreative(),"two survival players");
                master.closeContainer();place();q.next(15);
            }
            case 3->{
                q.position(master,ECHO);q.hand(master,Part.SPANNER.stack());q.use(master,ECHO);key(SWITCH);
                master.closeContainer();hands(master);
                q.position(scout,TV);window(master);key(PERMIT);q.next(4);
            }
            case 4->{key(ISSUE);window(scout);q.next(15);}
            case 5->{
                var visible=report(scout);
                check(!visible.getBoolean("owner") && !visible.contains("trayHint") && !visible.contains("trayFull") &&
                    visible.contains("rgb"),"observer can see only the live camera "+visible.getString("video"));
                block(EXPOSE);key(EXPOSE);check(state().getBoolean("trayPaper"),"first reserve");
                q.next(4);
            }
            case 6->{block(PRINT);q.next(4);}
            case 7->{block(EJECT);key(PERMIT);q.next(14);}
            case 8->{
                check(scout.containerMenu==scout.inventoryMenu && state().getBoolean("trayPaper") &&
                    master.getInventory().countItem(Items.PAPER)==1 && scout.getInventory().countItem(Items.PAPER)==1,
                    "revoked observer, no guest debit or withdrawal");
                cross();q.next(7);
            }
            case 9->{printed();q.next(12);}
            case 10->{
                pull();
                if(++loop<12){q.delay=0;return;}
                key(EJECT);pull();scout.setShiftKeyDown(false);
                check(count(master)==1 && count(scout)==0 && !state().hasUUID("trayPhoto") &&
                    !state().contains("markEnd"),"customer wins first race without leaving false evidence");
                pass("viewer blocked from tray and printing, real decoy response, first physical sheet to owner");
                q.next(59);
            }
            case 11->{
                check((node(BEAM).dial()&4)==0 && (node(ECHO).dial()>>>7&7)==0,"spring and beam reset");
                key(EXPOSE);
                check(state().getBoolean("trayPaper") && master.getInventory().countItem(Items.PAPER)==0,"second paper paid");
                cross();q.next(7);
            }
            case 12->{printed();key(SWITCH);q.next(12);}
            case 13->{
                check((node(TV).dial()&3)==0 && state().hasUUID("trayPhoto") && (node(JOURNAL).dial()&3)==3,
                    "disabled viewer keeps the real sheet, separate patrol desk still online");
                started=w.getGameTime();q.next(0);
            }
            case 14->{
                pull();
                check(w.getGameTime()-started<54,"physical hold timeout");
                if(count(scout)==0){q.delay=0;return;}
                scout.setShiftKeyDown(false);
                check(w.getGameTime()-started>=20 && count(master)==1 && count(scout)==1 && !state().hasUUID("trayPhoto"),
                    "single winner after a real hold");
                check(!master.containerMenu.clickMenuButton(master,EJECT),"late claim refused");
                var journal=node(JOURNAL).saveWithoutMetadata(w.registryAccess()).getCompound("post").get("log");
                check(journal!=null && journal.toString().contains("Автокадр") &&
                    !journal.toString().contains("Снимок забрали"),"only the powered exposure was reported "+journal);
                check(state().getLong("markEnd")>0 && !node(TV).getUpdateTag(w.registryAccess()).contains("markEnd"),
                    "private physical tear without a public record");
                master.closeContainer();window(master);q.next(7);
            }
            case 15->{
                var local=report(master);
                check(local.getString("mark").contains("Обрывок") && !local.contains("rgb") &&
                    !local.getString("mark").contains(scout.getGameProfile().getName()),"visible paper edge on a dead desk");
                master.closeContainer();
                var bag=master.getInventory();
                if(!master.getMainHandItem().isEmpty()){
                    int slot=bag.getFreeSlot();check(slot>=0,"park the first print for inspection");
                    bag.setItem(slot,bag.removeItemNoUpdate(bag.selected));
                }
                q.hand(master,Part.TESTER.stack());q.use(master,TV);
                check(!state().contains("markEnd") && count(master)==1 && master.containerMenu==master.inventoryMenu,
                    "physical inspection resets only the mark");
                pass("unpowered monitor retains paid paper, torn edge local, no remote claim or actor, tester clears it");
                var held=scout.getMainHandItem();
                trade=held.copy();
                check(held.is(photo) && held.get(DataComponents.CUSTOM_DATA).copyTag().size()==1,"only opaque reference");
                scout.gameMode.useItem(scout,w,held,InteractionHand.MAIN_HAND);
                check(scout.containerMenu instanceof PrintMenu && scout.containerMenu.stillValid(scout),"present holder reads evidence");
                pass("scout wins second race and opens the only copy, no later owner withdrawal");
                q.next(9);
            }
            case 16->{
                scout.closeContainer();barrel(scout);
                scout.containerMenu.clicked(54+scout.getInventory().selected,0,ClickType.QUICK_MOVE,scout);
                scout.closeContainer();
                check(count(scout)==0 && ItemStack.matches(trade,inBarrel()),"real sheet deposited");
                q.position(scout,TV.east(2));q.next(8);
            }
            case 17->{
                barrel(master);master.containerMenu.clicked(0,0,ClickType.QUICK_MOVE,master);master.closeContainer();
                check(inBarrel().isEmpty() && count(master)==2 && count(scout)==0,"two paid originals accounted for");
                var inv=master.getInventory();
                int slot=0;
                while(slot<36 && !ItemStack.matches(inv.getItem(slot),trade))slot++;
                check(slot<36,"buyer received the same item");
                var first=inv.removeItemNoUpdate(inv.selected);
                q.hand(master,inv.removeItemNoUpdate(slot));inv.setItem(slot,first);
                master.gameMode.useItem(master,w,master.getMainHandItem(),InteractionHand.MAIN_HAND);
                check(master.containerMenu instanceof PrintMenu && master.containerMenu.stillValid(master),"buyer reads transferred print");
                master.closeContainer();
                pass("same physical print cross-sold through an ordinary barrel, both originals accounted for");
                q.finish();
            }
            default->throw new AssertionError("photo pair phase "+q.phase);
        }
    }
}
