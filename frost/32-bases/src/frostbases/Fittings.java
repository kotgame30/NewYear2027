package frostbases;

import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import static frostbases.PowerType.*;
import static frostbases.EquipmentSeries.Signal.*;

/** Physical service bay. Never shipped in a block update or copied to a kit.
 * Pulling out a module returns that stack once. No FE is represented twice. */
final class Fittings {
    final PowerNode n;
    ItemStack pack=ItemStack.EMPTY;
    boolean aerial,wallPaid,backup;
    Fittings(PowerNode n){this.n=n;}
    int stored(){return pack.isEmpty()?0:new Part.Charge(pack).getEnergyStored();}
    boolean supply(int demand){
        backup=false;
        if(!n.type().portable() || demand<=0 || pack.isEmpty())return false;
        var cell=new Part.Charge(pack);
        if(cell.getEnergyStored()<demand)return false;
        cell.extractEnergy(demand,false);backup=true;n.persist();return true;
    }
    boolean install(ServerPlayer p,int slot){
        if(slot<0 || slot>=36)return false;
        var s=p.getInventory().getItem(slot);
        boolean link=Part.RADIO.is(s);
        if(n.type().portable() && Part.PACK.is(s) && s.getCount()==1){
            ItemStack old=pack;
            pack=s.copy();p.getInventory().setItem(slot,old);
        }else if(n.type().portable() && Part.RADIO.clean(s) && !n.station.wireless()){
            s.shrink(1);n.station.radio.install();signal();
        }else if(n.type()==DISPATCH && Part.AERIAL.clean(s) && !aerial){
            s.shrink(1);aerial=true;signal();
        }else return false;
        p.getInventory().setChanged();n.sound(link?RADIO_LOCK:LATCH);n.persist();return true;
    }
    private void signal(){
        if(n.type()==DISPATCH && n.grid!=null)n.grid.dirty();
        n.getLevel().sendBlockUpdated(n.getBlockPos(),n.getBlockState(),n.getBlockState(),Block.UPDATE_CLIENTS);
    }
    boolean removeRadio(ServerPlayer p){
        if(n.station==null || !n.station.wireless())return false;
        n.station.radio.remove();signal();give(p,Part.RADIO.stack());n.sound(CONTACT);return true;
    }
    boolean remove(ServerPlayer p,boolean antenna){
        if(antenna){
            if(!aerial)return false;
            aerial=false;signal();give(p,Part.AERIAL.stack());
        }else{
            if(pack.isEmpty())return false;
            ItemStack old=pack;pack=ItemStack.EMPTY;backup=false;give(p,old);
        }
        n.persist();n.sound(CONTACT);return true;
    }
    static void give(ServerPlayer p,ItemStack s){p.getInventory().placeItemBackInInventory(s);}
    private void drop(ItemStack s){Block.popResource(n.getLevel(),n.getBlockPos(),s);}
    void release(){
        if(!pack.isEmpty()){var old=pack;pack=ItemStack.EMPTY;drop(old);}
        if(aerial){aerial=false;drop(Part.AERIAL.stack());}
        if(n.station!=null && n.station.wireless()){n.station.radio.remove();drop(Part.RADIO.stack());}
        if(wallPaid && n.lined()){wallPaid=false;drop(new ItemStack(n.lining.getBlock()));}
    }
    void save(CompoundTag t,HolderLookup.Provider lookup){
        if(!pack.isEmpty())t.put("fieldBattery",pack.save(lookup));
        if(n.type().portable())n.station.radio.save(t);
        if(aerial)t.putBoolean("aerial",true);
        if(wallPaid && n.lined())t.putBoolean("wallPaid",true);
    }
    void load(CompoundTag t,HolderLookup.Provider lookup){
        if(n.type().portable()){
            n.station.radio.load(t);
            var old=ItemStack.parseOptional(lookup,t.getCompound("fieldBattery"));
            pack=Part.PACK.is(old) && old.getCount()==1?old:ItemStack.EMPTY;
        }
        aerial=n.type()==DISPATCH && t.getBoolean("aerial");
        wallPaid=n.lined() && t.getBoolean("wallPaid");
    }
}
