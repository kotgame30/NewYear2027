package fw.market;

import java.io.IOException;
import java.nio.file.*;
import java.util.UUID;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

/** A write-ahead entry only contains changed slots. The normal player save is the input
 * checkpoint, never a post-image to restore over somebody else's delivery. */
final class InventoryFence {
    static final String KEY="fw_market_generation";
    private static Path file(MinecraftServer server,UUID who){
        return server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(who+".dat");
    }
    private static long gen(CompoundTag data){return data.getCompound("NeoForgeData").getLong(KEY);}
    private static void stamp(CompoundTag data,long generation){
        var extra=data.getCompound("NeoForgeData");extra.putLong(KEY,generation);data.put("NeoForgeData",extra);
    }
    private static CompoundTag read(Path p)throws IOException{
        return NbtIo.readCompressed(p,NbtAccounter.create(128L*1024*1024));
    }
    private static CompoundTag at(ListTag inventory,int slot){
        for(int i=0;i<inventory.size();i++){
            CompoundTag t=inventory.getCompound(i);
            if(t.getByte("Slot")==slot)return t;
        }
        return new CompoundTag();
    }
    private static CompoundTag stack(ServerPlayer p,ItemStack s,int slot){
        if(s.isEmpty())return new CompoundTag();
        var out=(CompoundTag)s.save(p.registryAccess());out.putByte("Slot",(byte)slot);return out;
    }
    static CompoundTag prepare(ServerPlayer p,Bag before,Bag after,CompoundTag next)throws IOException{
        ListTag edits=new ListTag();
        for(int i=0;i<37;i++){
            if(ItemStack.matches(before.get(i),after.get(i)))continue;
            int slot=i==36?-106:i;
            CompoundTag t=new CompoundTag();t.putInt("slot",slot);
            t.put("before",stack(p,before.get(i),slot));t.put("after",stack(p,after.get(i),slot));
            edits.add(t);
        }
        if(edits.isEmpty()&&after.change()==null)return null;
        var id=p.getUUID();var save=p.saveWithoutId(new CompoundTag());
        if(!save.hasUUID("UUID")||!id.equals(save.getUUID("UUID"))||!save.contains("Inventory",Tag.TAG_LIST))
            throw new IOException("Malformed player save");
        var inventory=save.getList("Inventory",Tag.TAG_COMPOUND);
        for(Tag item:edits){
            var edit=(CompoundTag)item;
            if(!at(inventory,edit.getInt("slot")).equals(edit.getCompound("before")))
                throw new IOException("Inventory changed during checkpoint");
        }
        long prev=gen(save),revision=Math.addExact(Math.max(prev,next.getLong("generation")),1);
        var row=new CompoundTag();
        row.putUUID("UUID",id);row.putLong("previous",prev);row.putLong("generation",revision);row.put("edits",edits);
        if(after.change()!=null)row.put("outfit",after.change().journal(p,save));
        next.putLong("generation",revision);
        // Persist the actual live input first, including pickups since the most recent autosave.
        Ledger.write(file(p.getServer(),id),save);
        return row;
    }
    static boolean foreign(MinecraftServer server,UUID who){
        var path=server.getWorldPath(LevelResource.ROOT).resolve("frost-death/commit.nbt");
        if(Files.notExists(path))return false;
        try{
            var player=read(path).getCompound("player");
            return player.hasUUID("UUID")&&who.equals(player.getUUID("UUID"));
        }catch(IOException unreadable){return true;}
    }
    static boolean replay(MinecraftServer server,UUID who,CompoundTag row)throws IOException{
        if(!row.hasUUID("UUID")||!who.equals(row.getUUID("UUID")))return false;
        Path path=file(server,who);
        if(!Files.isRegularFile(path))return false;
        CompoundTag current=read(path);
        if(!current.hasUUID("UUID")||!who.equals(current.getUUID("UUID"))||!current.contains("Inventory",Tag.TAG_LIST))return false;
        var inventory=current.getList("Inventory",Tag.TAG_COMPOUND);
        if(!row.contains("edits",Tag.TAG_LIST)){
            // 0.9.3 stored a complete post-image without an input generation.
            // No evidence of equality = preserve for operator review, never guess.
            return row.contains("Inventory",Tag.TAG_LIST)&&row.get("Inventory").equals(inventory);
        }
        long revision=row.getLong("generation");
        if(revision<=row.getLong("previous")||revision<1)return false;
        if(gen(current)>=revision)return true;
        if(gen(current)!=row.getLong("previous")||foreign(server,who))return false;
        ListTag edits=row.getList("edits",Tag.TAG_COMPOUND);
        if((edits.isEmpty()&&!row.contains("outfit"))||edits.size()>37)return false;
        if(row.contains("outfit")&&!Outfit.replay(current,row.getCompound("outfit")))return false;
        java.util.HashSet<Integer> seen=new java.util.HashSet<>();
        for(Tag item:edits){
            var edit=(CompoundTag)item;int slot=edit.getInt("slot");
            if(!seen.add(slot)||slot!=-106&&(slot<0||slot>=36))return false;
            var old=edit.getCompound("before");var after=edit.getCompound("after");
            if(!at(inventory,slot).equals(old)||!after.isEmpty()&&after.getByte("Slot")!=slot)return false;
            if(!old.isEmpty())inventory.remove(old);
            if(!after.isEmpty())inventory.add(after.copy());
        }
        current.put("Inventory",inventory);stamp(current,revision);
        Ledger.write(path,current);
        return true;
    }

    /** Vanilla integrated worlds may read the owner from level.dat before playerdata.
     * Only prefer the owner's own newer generation, before the player is instantiated.
     * Unrelated newer level data and dedicated servers are never replaced. */
    static void ownerOnLoad(MinecraftServer server)throws IOException{
        if(server.isDedicatedServer())return;
        var player=server.getWorldData().getLoadedPlayerTag();
        if(player==null||!player.hasUUID("UUID"))return;
        UUID id=player.getUUID("UUID");var path=file(server,id);
        if(!Files.isRegularFile(path))return;
        var fresh=read(path);
        if(gen(fresh)<=gen(player)||!fresh.hasUUID("UUID")||!fresh.getUUID("UUID").equals(id))return;
        if(!fresh.contains("Inventory",Tag.TAG_LIST))return;
        // Use the canonical current inventory only. Position, XP, attributes, owner data
        // and unrelated attachments in the loaded world retain vanilla priority.
        Outfit.owner(player,fresh);
        player.put("Inventory",fresh.get("Inventory").copy());stamp(player,gen(fresh));
    }
    static void grant(ServerPlayer p,CompoundTag next)throws IOException{
        long n=Math.addExact(Math.max(p.getPersistentData().getLong(KEY),next.getLong("generation")),1);
        p.getPersistentData().putLong(KEY,n);next.putLong("generation",n);
        Ledger.write(file(p.getServer(),p.getUUID()),p.saveWithoutId(new CompoundTag()));
    }
}
