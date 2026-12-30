package shelterchecks;

import frostbases.*;
import static shelterchecks.PowerTrial.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

/** Disposable private yard. Pin one unsigned service offer on a real board,
 * then carry out a local cartridge exchange with every inventory slot occupied. */
final class MarketTrial {
    private static final BlockPos BOARD=new BlockPos(139,72,19);
    private final PowerTrial t;
    private final ServerPlayer p;
    private MarketTrial(PowerTrial t){this.t=t;p=t.p;}
    static void schedule(PowerTrial t,String mode){
        check("trade13".equals(mode),"private market scenario");
        new MarketTrial(t).run();
    }
    private void face(BlockPos a){
        t.view(a.getX()+.5,a.getY(),a.getZ()-2.35,a.getX()+.5,a.getY()+.5,a.getZ()+.5);
    }
    private ItemStack cartridge(String type,int power){
        var kit=t.kit(type+"_standard").copyWithCount(1);
        CustomData.update(DataComponents.CUSTOM_DATA,kit,n->n.putInt("remaining_fe",power));
        return kit;
    }
    private void put(BlockPos at,ItemStack kit){
        face(at);t.hand(kit);
        var floor=at.below();
        var action=p.gameMode.useItemOn(p,t.w,p.getMainHandItem(),InteractionHand.MAIN_HAND,
            new BlockHitResult(floor.getCenter().add(0,.5,0),Direction.UP,floor,false));
        check(action.consumesAction() && t.w.getBlockEntity(at) instanceof PowerNode,"installation "+at);
    }
    private void mount(){
        t.select(0);
        for(int x=138;x<=150;x++)for(int z=15;z<=20;z++){
            var at=new BlockPos(x,71,z);
            check(t.w.hasChunkAt(at) && t.w.getBlockState(at).isAir() && t.w.getBlockState(at.above()).isAir() &&
                t.w.getBlockState(at.above(2)).isAir(),"free floor "+at);
            t.w.setBlockAndUpdate(at,Blocks.POLISHED_TUFF.defaultBlockState());
        }
        put(BOARD,t.kit("notices_standard"));
        put(BOARD.east(3),cartridge("cell",731));
        put(BOARD.east(6),cartridge("battery",731));
        put(BOARD.east(9),cartridge("bank",731));
        face(BOARD);t.delay=13;
    }
    private CompoundTag state(BlockPos at){return t.node(at).saveWithoutMetadata(t.w.registryAccess());}
    private void disable(BlockPos a){
        face(a);t.hand(ItemStack.EMPTY);
        p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
        p.setShiftKeyDown(true);
        try{t.use(a);}finally{p.setShiftKeyDown(false);}
        check(p.containerMenu instanceof PowerMenu m && m.clickMenuButton(p,0),"disable "+a);
        p.closeContainer();
        p.setItemInHand(InteractionHand.OFF_HAND,Part.SPANNER.stack());
        check(!state(a).getBoolean("enabled"),"cabinet off");
    }
    private void fill(){
        var inv=p.getInventory();
        for(int i=0;i<36;i++)if(inv.getItem(i).isEmpty())inv.setItem(i,new ItemStack(Items.COBBLESTONE,64));
        p.setItemInHand(InteractionHand.OFF_HAND,Part.SPANNER.stack());
    }
    private void swap(BlockPos a,String type){
        t.run(()->{
            face(a);fill();t.hand(cartridge(type,1731));t.use(a);
            check(t.node(a).charge()==731 && p.getMainHandItem().getCount()==1,"no live swap "+type);
            disable(a);t.delay=9;
        });
        t.run(()->{
            var kit=cartridge(type,1731);
            kit.set(DataComponents.CUSTOM_NAME,Component.literal("Проверка"));
            t.hand(kit);t.use(a);
            check(t.node(a).charge()==731 && p.getMainHandItem()==kit,"refuse hidden components "+type);
            t.badge(true);t.hand(cartridge(type,1731));t.use(a);
            check(t.node(a).charge()==731 && !p.getMainHandItem().isEmpty(),"no unauthorised exchange");
            t.delay=14;
        });
        t.run(()->{
            t.badge(false);face(a);
            var physical=t.node(a);
            var old=state(a);
            check(p.getInventory().getFreeSlot()<0 && physical.charge()==731,"full inventory");
            t.use(a);
            var back=state(a);
            check(t.node(a)==physical && physical.charge()==1731 && old.getUUID("owner").equals(back.getUUID("owner")) &&
                !back.getBoolean("enabled") && ItemStack.matches(p.getMainHandItem(),cartridge(type,731)) &&
                p.getInventory().getFreeSlot()<0,"one exact cartridge returned "+type+" "+physical.charge()+" / "+p.getMainHandItem());
            t.use(a);
            check(physical.charge()==1731 && t.w.getEntitiesOfClass(ItemEntity.class,new AABB(a).inflate(4)).isEmpty(),
                "no spill or duplicate on repeat");
            pass(type+" cabinet replaced in place, two real FE balances, full bag, no guest right");
            t.delay=11;
        });
    }
    private void run(){
        t.run(this::mount);
        t.run(()->{
            var note=new ItemStack(Items.PAPER,2);
            note.set(DataComponents.CUSTOM_NAME,Component.literal("Чиню муфты. У колокола за две меди."));
            t.hand(note);t.use(BOARD);
            check(p.containerMenu instanceof StationMenu,"read notice board");
            p.containerMenu.broadcastChanges();t.delay=6;
        });
        t.run(()->{check(p.containerMenu.clickMenuButton(p,StationMenu.CATEGORY),"select service");t.delay=6;});
        t.run(()->{check(p.containerMenu.clickMenuButton(p,StationMenu.PIN),"pin one paper");t.delay=7;});
        t.run(()->{
            var notes=state(BOARD).getCompound("post").getList("notices",10);
            check(notes.size()==1 && notes.getCompound(0).getInt("kind")==1 && notes.getCompound(0).getString("by").isEmpty() &&
                p.getMainHandItem().getCount()==1 && !p.containerMenu.clickMenuButton(p,StationMenu.PIN),"unsigned offer, no repeat");
            pass("one ordinary, anonymous service offer on a local board");
            PowerTrial.shot="ui-service-note";t.delay=9;
        });
        t.run(()->{p.closeContainer();t.delay=8;});
        swap(BOARD.east(3),"cell");swap(BOARD.east(6),"battery");swap(BOARD.east(9),"bank");
    }
}
