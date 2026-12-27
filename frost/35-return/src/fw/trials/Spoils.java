package fw.trials;

import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.alchemy.PotionContents;
import static net.minecraft.world.item.Items.*;

/** Generate once on the server, deliver only into the owner's inventory. */
final class Spoils {
    private static final String RECEIPT="fwReturnMail";
    private Spoils(){}
    // Reading another player's copy never exhausts your own edition. If it did,
    // a gift to a newcomer could permanently reduce the group's available supply.
    static int draw(RunLedger.Page page,boolean extra){
        return page.edition!=null?0:Math.max(1,4-page.clears-(extra?1:0));
    }
    private static ItemStack provision(Dungeon d){
        ItemStack bottle=new ItemStack(POTION);
        bottle.set(DataComponents.POTION_CONTENTS,new PotionContents(switch(d){
            case THEATRE -> Potions.HEALING;
            case LYNX -> Potions.SWIFTNESS;
            case GLASS -> Potions.NIGHT_VISION;
        }));
        bottle.set(DataComponents.CUSTOM_NAME,Component.literal(switch(d){
            case THEATRE -> "Микстура суфлёра";
            case LYNX -> "Настой Синего дозора";
            case GLASS -> "Капли последнего света";
        }));
        return bottle;
    }
    static void reserve(ServerLevel w,RunLedger db,Dungeon d,UUID id,RunLedger.Page page,boolean high){
        if(high){
            switch(d){
                case THEATRE -> fw.theatre.Encore.reserve(w,id);
                case LYNX -> db.queue(id,fw.lynx.Stash.reward());
                case GLASS -> db.queue(id,Relics.prism());
            }
            db.queue(id,new ItemStack(DIAMOND,2));
            db.queue(id,new ItemStack(GOLDEN_APPLE,2));
        }
        // Only the player's first clear can produce the larger personal portion.
        boolean first=page.clears==1;
        db.queue(id,new ItemStack(first?GOLDEN_CARROT:COOKED_BEEF,first?6:3));
        ItemStack kit=switch(d){
            case THEATRE -> first?new ItemStack(EMERALD,4)
                :page.clears%2==0?new ItemStack(STRING,6):new ItemStack(ARROW,12);
            case LYNX -> first?new ItemStack(SPECTRAL_ARROW,18)
                :page.clears%2==0?new ItemStack(LEATHER,3):new ItemStack(SPECTRAL_ARROW,6);
            case GLASS -> first?new ItemStack(EXPERIENCE_BOTTLE,8)
                :page.clears%2==0?new ItemStack(AMETHYST_SHARD,5):new ItemStack(LAPIS_LAZULI,4);
        };
        db.queue(id,kit);
        db.queue(id,provision(d));
        if(first)db.queue(id,new ItemStack(GOLDEN_APPLE));
        boolean extra=db.entries.get(d).extra;
        if(extra)db.queue(id,new ItemStack(EXPERIENCE_BOTTLE,2));
        // Sampling without replacement. One transferable edition for each
        // origin player and location in the lifetime of a campaign.
        int pool=draw(page,extra);
        if(pool!=0&&w.random.nextInt(pool)==0){
            page.edition=UUID.randomUUID();
            db.queue(id,Relics.folio(page.edition));
        }
    }
    private static CompoundTag persisted(ServerPlayer p){
        CompoundTag tag=p.getPersistentData();
        if(!tag.contains(Player.PERSISTED_NBT_TAG))tag.put(Player.PERSISTED_NBT_TAG,new CompoundTag());
        return tag.getCompound(Player.PERSISTED_NBT_TAG);
    }
    static boolean deliver(ServerPlayer p,RunLedger db){
        if(!p.isAlive()||p.isRemoved()||p.isSpectator()||p.isCreative())return false;
        UUID id=p.getUUID();
        boolean changed=false;
        for(var e:db.entries.entrySet()){
            var page=e.getValue().pages.get(id);
            if(page!=null&&page.pendingPoint){
                northatlas.ExpeditionPoints.credit(p,e.getKey().key);
                page.pendingPoint=false;
                changed=true;
            }
        }
        var q=db.mail.get(id);
        if(q!=null){
            CompoundTag tag=persisted(p);
            var inv=p.getInventory();
            int received=0;
            while(!q.isEmpty()){
                var mail=q.peekFirst();
                if(mail.serial()>tag.getLong(RECEIPT)){
                    ItemStack stack=mail.stack();
                    // Never partially insert, replace gear or drop a stack on the ground.
                    int slot=inv.getFreeSlot();
                    for(int i=0;i<inv.items.size();i++){
                        var old=inv.getItem(i);
                        if(ItemStack.isSameItemSameComponents(old,stack)&&old.getCount()+stack.getCount()<=old.getMaxStackSize()){
                            slot=i;break;
                        }
                    }
                    if(slot<0)break;
                    if(inv.getItem(slot).isEmpty())inv.setItem(slot,stack.copy());
                    else inv.getItem(slot).grow(stack.getCount());
                    tag.putLong(RECEIPT,mail.serial());
                    received++;
                }
                q.removeFirst();
                changed=true;
            }
            if(q.isEmpty())db.mail.remove(id);
            if(received>0){
                inv.setChanged();p.inventoryMenu.broadcastChanges();
                if(p.containerMenu!=p.inventoryMenu)p.containerMenu.broadcastChanges();
                p.sendSystemMessage(Component.literal("§aДобыча получена §8· §f"+received+" стопок"+
                    (q.isEmpty()?"":" §7· Ещё ждут места в инвентаре")));
            }else if(!q.isEmpty()&&(changed||p.tickCount%1200<20)){
                p.sendSystemMessage(Component.literal("§6Награды сохранены §7· Освободи место в инвентаре. Осталось "+q.size()+" стопок."));
            }
        }
        if(changed)db.setDirty();
        return changed;
    }
}
