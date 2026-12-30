package frostdeath;

import java.io.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

final class Ledger {
    final MinecraftServer server;
    final Integrity disk;
    final Post post=new Post();
    private final Map<UUID,Lot> lots=new LinkedHashMap<>();
    private final Map<BlockPos,Set<UUID>> markers=new HashMap<>();
    // Closed rows contain receipts and history, never a second physical balance.
    private final Map<UUID,Lot> retired=new HashMap<>();
    private final List<java.util.function.BiConsumer<Lot,Lot>> observers=new ArrayList<>();
    void observe(java.util.function.BiConsumer<Lot,Lot> listener){observers.add(listener);}
    Lot history(UUID id){var active=get(id);return active==null?retired.get(id):active;}
    Collection<Lot> closed(){return Collections.unmodifiableCollection(retired.values());}
    private final Map<UUID,Integer> numbers=new HashMap<>();
    private int roads,returns;
    boolean active(){return roads>0;}
    boolean pendingReturns(){return returns>0;}
    boolean recorded(UUID id){return lots.containsKey(id)||retired.containsKey(id);}
    Ledger(MinecraftServer server) throws IOException {
        this.server=server;
        disk=new Integrity(server);
        for(var record:disk.records()){
            var lot=Lot.fromDisk(server.registryAccess(),record);
            install(lot);
        }
    }
    boolean ready(){return disk.ready();}
    private void install(Lot next) {
        post.install(next);
        Lot old=lots.remove(next.id);
        if(old!=null){
            var set=markers.get(old.place);
            if(set!=null&&set.remove(old.id)&&set.isEmpty())markers.remove(old.place);
            if(Dispatch.active(old))roads--;
            if(Dispatch.counter(old))returns--;
        }
        numbers.merge(next.owner,next.number,Math::max);
        if(next.empty()){retired.put(next.id,next);return;}
        lots.put(next.id,next);
        if(Dispatch.active(next))roads++;
        if(Dispatch.counter(next))returns++;
        // Keep the original site free for automatic release, even while the lamp is hidden.
        if(Dispatch.anchor(next))markers.computeIfAbsent(next.place,k->new LinkedHashSet<>()).add(next.id);
    }
    boolean shows(Lot lot){return !lot.empty()&&Dispatch.anchor(lot);}
    boolean reserved(BlockPos pos){return markers.containsKey(pos);}
    Lot at(BlockPos pos){
        return at(pos,null);
    }
    Lot at(BlockPos pos,UUID visitor){
        var ids=markers.get(pos);
        if(ids==null)return null;
        Lot first=null;
        for(var id:ids){
            var lot=lots.get(id);
            if(lot==null||!shows(lot))continue;
            if(visitor!=null&&Dispatch.knows(lot,visitor))return lot;
            first=lot;
        }
        return first;
    }
    Lot get(UUID id){return lots.get(id);}
    int next(UUID owner){return numbers.getOrDefault(owner,0)+1;}
    Lot edit(Lot l){return l.copy(server.registryAccess());}
    List<Lot> all(){return List.copyOf(lots.values());}
    // Opening the same READY lot on a known tick has a deterministic image.
    // Do not install it or notify anyone. commit still revalidates the live lot.
    void prepareOpening(Lot lot){
        if(!disk.canPrepare(lot.id)||lot!=get(lot.id))return;
        var copy=edit(lot);
        Dispatch.transferPriority(copy,null,Dispatch.priority(lot));
        copy.revision++;
        copy.compact();
        disk.prepare(lot.id,copy.encode(server.registryAccess()));
    }
    void commit(ServerPlayer player,Packing packing,Lot... changes) {
        ListTag encoded=new ListTag();
        Set<UUID> touched=new HashSet<>();
        for(var next:changes) {
            var old=lots.get(next.id);
            if(!touched.add(next.id)||retired.containsKey(next.id)||old==next||(old==null?next.revision!=0:
                    old.revision!=next.revision||!old.owner.equals(next.owner)))
                throw new IllegalStateException("Stale lot");
            next.revision++;
            post.prepare(old,next);
            next.compact();
            var tag=next.encode(server.registryAccess());
            next.verify(Lot.read(server.registryAccess(),tag));
            encoded.add(tag);
        }
        if(packing!=null&&(player==null||!CashPort.allow(server,player.getUUID())))throw new IllegalStateException("Inventory settlement in progress");
        disk.commit(player,packing,encoded);
        if(packing!=null)CashPort.received(server,player.getUUID());
        // Complete the whole in-memory commit before touching any block or firing a world callback.
        Map<UUID,Lot> previous=new HashMap<>();
        for(var next:changes){previous.put(next.id,lots.get(next.id));install(next);}
        for(var next:changes) {
            var old=previous.get(next.id);
            TrailLog.committed(this,old,next,player);
            TrailEvents.committed(next);
            for(var listener:observers)try{listener.accept(old,next);}catch(RuntimeException err){
                System.err.println("[FrostDeath] Menu observer offline. Reopen for current status.");
            }
            if(!shows(next)&&old==null)continue;
            if(old!=null&&shows(old)&&at(old.place)==null)Sites.clear(server.overworld(),old.place);
            if(shows(next)&&(old==null||!shows(old)||!next.place.equals(old.place)||Dispatch.phase(old)!=Dispatch.phase(next)))
                Sites.mark(server.overworld(),next);
        }
    }
}
