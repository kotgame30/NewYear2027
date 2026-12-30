package frostfield;

import frostbases.PowerNode;
import frostbases.PowerType;
import frostbases.PracticeBench;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/** Private street only. A blueprint can refill supplies, never clear the
 * visitor's possessions. Keep the actual objects, including physical beacons. */
final class StreetReturns {
    private final ServerPlayer owner;
    private final List<ItemEntity> loose;
    private final List<ItemStack> back=new ArrayList<>();
    private final Set<BlockPos> kept=new HashSet<>();
    private final Vec3 porch;
    private boolean full;

    // One vanilla personal chest on the pavement between each pair.
    // Always outside the footprint of BOTH reset boxes. No chunk tickets.
    static BlockPos locker(int z){
        return new BlockPos(Street.AXIS-2,61,z-7);
    }
    static boolean offerLocker(ServerPlayer p,int z){
        var at=locker(z);
        var w=p.serverLevel();
        if(!Street.allowed(p) || w.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4)==null)return false;
        if(!w.isEmptyBlock(at) || !w.isEmptyBlock(at.above()) ||
                !w.getBlockState(at.below()).isFaceSturdy(w,at.below(),Direction.UP))return true;
        if(!w.isUnobstructed(Blocks.ENDER_CHEST.defaultBlockState(),at,
                net.minecraft.world.phys.shapes.CollisionContext.empty()))return false;
        return w.setBlockAndUpdate(at,Blocks.ENDER_CHEST.defaultBlockState().setValue(EnderChestBlock.FACING,Direction.EAST));
    }

    StreetReturns(ServerPlayer player,Plots.Plan plan){
        owner=player;
        int z=(plan.a().getZ()+plan.b().getZ())>>1;
        double side=plan.b().getX()<Street.AXIS?-1:1;
        porch=new Vec3(Street.AXIS+.5+side*1.25,61.25,z+.5);
        // Only objects already lying in this room are returned. In
        // particular a spyglass remains the same tracked item entity.
        var bounds=plan.volume();
        loose=player.serverLevel().getEntitiesOfClass(ItemEntity.class,bounds,
            it->bounds.contains(it.position()) && it.isAlive());
    }

    boolean kept(BlockPos at){return kept.contains(at);}

    boolean before(BlockEntity be,boolean supply,CompoundTag stock){
        if(be instanceof BarrelBlockEntity bin && supply){
            kept.add(bin.getBlockPos());
            topUp(bin,stock);
            return true;
        }
        if(be instanceof PowerNode node){
            var kind=node.type();
            if(kind==PowerType.CHARGER || kind==PowerType.FABRICATOR || kind==PowerType.VIEWER){
                PracticeBench.unloadBench(owner,node,(slot,stack)->{
                    // Credit only the exact, unaltered stock the plan will put
                    // back in the same slot. Never match by item ID alone.
                    if(slot>=0 && stock!=null){
                        var sample=ItemStack.parseOptional(owner.registryAccess(),
                            stock.getCompound("workshop").getCompound("bin"+slot));
                        if(ItemStack.isSameItemSameComponents(stack,sample))
                            stack.shrink(Math.min(stack.getCount(),sample.getCount()));
                    }
                    if(!stack.isEmpty())back.add(stack);
                });
            }
        }else if(be instanceof Container bin){
            // A moved container or one where the next drawing has no
            // barrel. Remove each real stack once, before Clearable runs.
            for(int i=0;i<bin.getContainerSize();i++){
                var item=bin.removeItemNoUpdate(i);
                if(!item.isEmpty())back.add(item);
            }
            bin.setChanged();
        }
        return false;
    }

    // Refill by deficit over the whole barrel. A player may rearrange
    // stock, split stacks or occupy the first slot with a valuable tool.
    private void topUp(Container bin,CompoundTag stock){
        if(stock==null || !stock.contains("Items"))return;
        var samples=NonNullList.withSize(bin.getContainerSize(),ItemStack.EMPTY);
        ContainerHelper.loadAllItems(stock,samples,owner.registryAccess());
        for(int index=0;index<samples.size();index++){
            var item=samples.get(index);
            if(item.isEmpty())continue;
            int missing=item.getCount();
            for(int j=index+1;j<samples.size();j++){
                var other=samples.get(j);
                if(ItemStack.isSameItemSameComponents(item,other)){
                    missing+=other.getCount();
                    samples.set(j,ItemStack.EMPTY);
                }
            }
            for(int j=0;j<bin.getContainerSize() && missing>0;j++){
                var current=bin.getItem(j);
                if(ItemStack.isSameItemSameComponents(item,current))missing-=current.getCount();
            }
            if(missing>0){
                var supply=item.copyWithCount(missing);
                deposit(bin,samples.size(),index,supply);
                if(!supply.isEmpty())full=true;
            }
        }
    }

    // Inventory.add can void the overflow for a creative player. Keep
    // the remainder explicitly and never equip armour or the off hand.
    private static boolean deposit(Container bin,int slots,int first,ItemStack item){
        int count=item.getCount();
        int cap=bin.getMaxStackSize(item);
        for(int pass=0;pass<2 && !item.isEmpty();pass++){
            for(int offset=0;offset<slots && !item.isEmpty();offset++){
                int i=(first+offset)%slots;
                var current=bin.getItem(i);
                if(pass==0){
                    if(!ItemStack.isSameItemSameComponents(item,current))continue;
                    int delta=Math.min(item.getCount(),cap-current.getCount());
                    if(delta<=0)continue;
                    current.grow(delta);
                    item.shrink(delta);
                }else if(current.isEmpty() && bin.canPlaceItem(i,item)){
                    bin.setItem(i,item.split(Math.min(cap,item.getCount())));
                }
            }
        }
        if(item.getCount()==count)return false;
        bin.setChanged();
        return true;
    }

    void deliver(){
        var w=owner.serverLevel();
        boolean outside=false,bag=false,chest=false;
        for(var item:loose){
            if(item.isRemoved())continue;
            item.setPos(porch);
            item.setDeltaMovement(Vec3.ZERO);
            item.hasImpulse=true;
            outside=true;
        }
        for(var stack:back){
            bag|=deposit(owner.getInventory(),36,9,stack);
            if(stack.isEmpty())continue;
            var locker=owner.getEnderChestInventory();
            chest|=deposit(locker,locker.getContainerSize(),0,stack);
            if(stack.isEmpty())continue;
            var drop=new ItemEntity(w,porch.x,porch.y,porch.z,stack,0,0,0);
            drop.setDefaultPickUpDelay();
            w.addFreshEntity(drop);
            outside=true;
        }
        if(bag)owner.inventoryMenu.broadcastChanges();
        if(full)owner.sendSystemMessage(Component.literal("В бочке тесно. Освободи место и повтори опыт для пополнения запасов."));
        if(!bag && !chest && !outside)return;
        // Only this visitor sees the return destination, never the contents.
        var places=new ArrayList<String>(3);
        if(bag)places.add("в рюкзаке");
        if(chest)places.add("в личном сундуке у нечётных ворот");
        if(outside)places.add("на дорожке у входа");
        owner.sendSystemMessage(Component.literal("Вещи со стенда остались "+String.join(" и ",places)+"."));
    }
}
