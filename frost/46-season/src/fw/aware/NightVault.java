package fw.aware;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.saveddata.SavedData;
import static fw.aware.NightRelics.*;

/** A campaign-wide register, shared by all dimensions. Only the server creates an active seal.
 * Pending deliveries retain their identity while the inventory is full or the hunter is offline. */
public final class NightVault extends SavedData {
    static final String FILE="fw_long_night_v1";
    final CompoundTag data;
    NightVault(){this(new CompoundTag());}
    NightVault(CompoundTag n){data=n;}
    static NightVault of(ServerLevel l){
        return l.getServer().overworld().getDataStorage().computeIfAbsent(
            new Factory<>(NightVault::new,(tag,regs)->new NightVault(tag)),FILE);
    }
    @Override public CompoundTag save(CompoundTag out,HolderLookup.Provider regs){return out.merge(data);}
    String key(int i){return "seal."+entries[i].id();}
    boolean taken(int i){return data.contains(key(i));}
    boolean mine(UUID u,int i){
        var mark=data.getCompound(key(i));
        return mark.hasUUID("owner")&&mark.getUUID("owner").equals(u);
    }
    boolean valid(ServerPlayer p,ItemStack s,int i){
        if(i<0||index(s)!=i||s.getCount()!=1)return false;
        if(!entries[i].legend())return true;
        var d=Alchemy.data(s);var mark=data.getCompound(key(i));
        return mine(p.getUUID(),i)&&mark.hasUUID("seal")&&d.hasUUID("seal")&&mark.getUUID("seal").equals(d.getUUID("seal"));
    }
    CompoundTag user(UUID u){
        String k="hero."+u;
        if(!data.contains(k))data.put(k,new CompoundTag());
        return data.getCompound(k);
    }
    void queue(UUID u,int i,long t){
        if(entries[i].legend()){
            if(taken(i))return;
            var mark=new CompoundTag();
            mark.putUUID("owner",u);mark.putLong("earned",t);mark.putUUID("seal",UUID.randomUUID());
            data.put(key(i),mark);
        }
        var inbox=user(u);String id=entries[i].id();
        inbox.putInt(id,inbox.getInt(id)+1);inbox.putBoolean("mail",true);
        inbox.putLong("found",inbox.getLong("found")|(1L<<i));
        setDirty();
    }
    ItemStack produce(ServerPlayer p,int i){
        var item=stack(i);
        if(entries[i].legend()){
            var d=new CompoundTag();d.putUUID("seal",data.getCompound(key(i)).getUUID("seal"));
            d.putString("holder",p.getGameProfile().getName());
            item.set(DataComponents.CUSTOM_DATA,CustomData.of(d));
        }
        return item;
    }
    boolean grant(ServerPlayer p,int i){
        if(i<0||i>=40||entries[i].legend()&&taken(i))return false;
        queue(p.getUUID(),i,Melee.now(p));deliver(p);
        return true;
    }
    boolean deliver(ServerPlayer p){
        var n=user(p.getUUID());if(!n.getBoolean("mail"))return false;
        for(int i=0;i<40;i++){
            var row=entries[i];
            int count=n.getInt(row.id());
            if(count<=0)continue;
            if(p.getInventory().getFreeSlot()<0){
                if(p.tickCount%200==1)note(p,"Для находки нужна свободная ячейка");
                return false;
            }
            if(row.legend()&&!mine(p.getUUID(),i))continue;
            if(!p.getInventory().add(produce(p,i)))return false;
            n.putInt(row.id(),count-1);setDirty();
            if(p.connection!=null){
                p.sendSystemMessage(net.minecraft.network.chat.Component.literal(PLACES[row.place()]+"  ✦  "+row.name()+"   ·   ПКМ, чтобы надеть").withColor(row.color()));
                NightSignal.fx(p,p,500+i,0,38,p.position(),p.getEyePosition());
                NightGear.sync(p);
            }
            return true;
        }
        n.remove("mail");setDirty();return false;
    }
    // An owner can recall a lost legendary item. Rotation revokes every older copy before delivery.
    boolean recall(ServerPlayer p,int i){
        if(i<0||i>=40||!mine(p.getUUID(),i)||NightGear.has(p,i)||p.containerMenu!=p.inventoryMenu)return false;
        var inv=p.getInventory();var n=user(p.getUUID());var mark=data.getCompound(key(i));
        if(inv.getFreeSlot()<0||n.getInt(entries[i].id())!=0||Melee.now(p)<mark.getLong("recall"))return false;
        for(int k=0;k<inv.getContainerSize();k++)if(valid(p,inv.getItem(k),i))return false;
        mark.putUUID("seal",UUID.randomUUID());mark.putLong("recall",Melee.now(p)+1200);
        mark.putInt("copies_revoked",mark.getInt("copies_revoked")+1);
        n.putInt(entries[i].id(),1);n.putBoolean("mail",true);setDirty();
        return deliver(p);
    }
    int roll(ServerLevel level,UUID id,int place){
        var n=user(id);
        var pool=new ArrayList<Integer>();var rest=new ArrayList<Integer>();
        for(int i=0;i<40;i++)if(entries[i].place()==place){
            if(entries[i].legend()&&taken(i))continue;
            if(!entries[i].legend())rest.add(i);
            if((n.getLong("found")&(1L<<i))==0)pool.add(i);
        }
        if(pool.isEmpty())pool=rest;
        int total=0;
        for(int i:pool)total+=weight(i);
        int score=level.random.nextInt(total);
        for(int i:pool)if((score-=weight(i))<0)return i;
        throw new IllegalStateException("Empty dungeon pool");
    }
    int weight(int i){return switch(entries[i].tier()){case 0->8;case 1->6;case 2->4;default->1;};}
    public static void victory(ServerLevel l,UUID u,int place){
        if(place<0||place>3||!l.getServer().isSameThread())return;
        var book=of(l);var n=book.user(u);long now=l.getGameTime();
        String key="victory."+place;
        if(n.contains(key)&&n.getLong(key)==now)return;
        // The White Forest does not have a RunLedger. Persist its personal repeats here.
        if(place==3){
            int before=n.contains(key)?Math.max(1,n.getInt("mistressClears")):0;
            n.putInt("mistressClears",Math.min(2,before+1));
            book.setDirty();
        }
        n.putLong(key,now);book.queue(u,book.roll(l,u,place),now);
        var player=l.getServer().getPlayerList().getPlayer(u);
        if(player!=null&&player.isAlive())book.deliver(player);
    }
}
