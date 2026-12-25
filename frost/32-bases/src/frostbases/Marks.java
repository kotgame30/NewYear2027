package frostbases;

import java.lang.ref.WeakReference;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** Optional, additive overworld ledger. The permanent record contains neither a carrier
 * nor a position. Only an opaque random reference travels with the vanilla item. */
public final class Marks extends SavedData {
    private static final String KEY="frostbases_tuning";
    private static final int CAP=256;
    // A clip may sit on named or trimmed equipment. The vault independently
    // validates every component and never displays the clip on a preview.
    private static boolean trade(Item item){
        if(!BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("minecraft") || item instanceof BlockItem)return false;
        return item==Items.SPYGLASS || item.components().has(DataComponents.MAX_DAMAGE);
    }
    private record Row(UUID key,UUID owner,int slot,Item target,long end,boolean loose) {
        boolean matches(ItemStack s){
            return s.getCount()==1 && (loose?s.is(FrostBases.MARK.get()):s.is(target)) && key.equals(id(s));
        }
    }
    private record Contact(WeakReference<ServerPlayer> user,int slot,long at) {
        ServerPlayer current(Row row,ServerLevel w,long time){
            var p=user.get();
            if(p==null || p.serverLevel()!=w || !p.isAlive() || p.isRemoved() || time-at>12 || time<at ||
                !row.matches(p.getInventory().getItem(slot)))return null;
            return p;
        }
    }
    private final Map<UUID,Row> rows=new LinkedHashMap<>();
    private final Map<UUID,Contact> active=new HashMap<>();
    private final Map<UUID,List<WeakReference<ItemEntity>>> drops=new HashMap<>();
    private final Map<UUID,Long> conflict=new HashMap<>();
    private static final Factory<Marks> FACTORY=new Factory<>(Marks::new,Marks::load);
    private static Marks at(ServerLevel w){return w.getDataStorage().computeIfAbsent(FACTORY,"frostbases_tuning");}
    private static Marks load(CompoundTag root,HolderLookup.Provider ignored){
        Marks data=new Marks();
        for(var t:root.getList("seals",Tag.TAG_COMPOUND)){
            if(data.rows.size()>=CAP)break;
            var n=(CompoundTag)t;
            var code=ResourceLocation.tryParse(n.getString("kind"));
            if(code==null || !n.hasUUID("key") || !n.hasUUID("owner") || n.getInt("slot")<0 || n.getInt("slot")>3)continue;
            var item=BuiltInRegistries.ITEM.get(code);
            if(!trade(item))continue;
            UUID id=n.getUUID("key");
            data.rows.put(id,new Row(id,n.getUUID("owner"),n.getInt("slot"),item,n.getLong("end"),n.getBoolean("loose")));
        }
        return data;
    }
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider ignored){
        ListTag list=new ListTag();
        for(Row r:rows.values()){
            CompoundTag t=new CompoundTag();
            t.putUUID("key",r.key);t.putUUID("owner",r.owner);t.putInt("slot",r.slot);
            t.putString("kind",BuiltInRegistries.ITEM.getKey(r.target).toString());
            t.putLong("end",r.end);t.putBoolean("loose",r.loose);list.add(t);
        }
        root.put("seals",list);root.putInt("format",1);return root;
    }
    private void prune(long now){
        if(rows.values().removeIf(t->t.end<=now)){
            drops.keySet().retainAll(rows.keySet());active.keySet().retainAll(rows.keySet());conflict.keySet().retainAll(rows.keySet());setDirty();
        }
    }
    private Row select(UUID person,int index) {
        for(var row:rows.values())if(person.equals(row.owner) && row.slot==index)return row;
        return null;
    }
    private static UUID id(ItemStack stack){
        var data=stack.get(DataComponents.CUSTOM_DATA);
        if(data==null || !data.getUnsafe().hasUUID(KEY))return null;
        return data.getUnsafe().getUUID(KEY);
    }
    private static void seal(ItemStack s,UUID id){
        CustomData.update(DataComponents.CUSTOM_DATA,s,n->n.putUUID(KEY,id));
    }
    private static String time(Row row,long now){
        long left=Math.max(0,(row.end-now+19)/20);
        return (left/60)+":"+(left%60<10?"0":"")+left%60;
    }

    static final int EMPTY=0,CLEAR=1,DEAD=2,LIVE=3,LOOSE=4;
    static boolean clipOnly(ItemStack s){
        var data=s.get(DataComponents.CUSTOM_DATA);
        return data!=null && s.getCount()==1 && s.getMaxStackSize()==1 && trade(s.getItem()) &&
            data.getUnsafe().size()==1 && data.getUnsafe().hasUUID(KEY);
    }
    static boolean loose(ItemStack s){return s.is(FrostBases.MARK.get()) && id(s)!=null;}
    static boolean newKit(ItemStack s){return s.is(FrostBases.MARK.get()) && s.getCount()==1 && s.getComponentsPatch().isEmpty();}
    static boolean candidate(ItemStack s){return s.getCount()==1 && (trade(s.getItem()) || loose(s));}
    static boolean suitable(ItemStack s){
        if(!candidate(s) || !trade(s.getItem()) || s.getMaxStackSize()!=1 ||
            s.has(DataComponents.CUSTOM_DATA) || s.has(DataComponents.CONTAINER) ||
            s.has(DataComponents.BUNDLE_CONTENTS) || s.has(DataComponents.BLOCK_ENTITY_DATA))return false;
        for(var part:s.getComponentsPatch().entrySet()){
            var key=part.getKey();
            if(key!=DataComponents.CUSTOM_NAME && key!=DataComponents.DAMAGE && key!=DataComponents.ENCHANTMENTS &&
                key!=DataComponents.REPAIR_COST && key!=DataComponents.TRIM && key!=DataComponents.DYED_COLOR)return false;
        }
        return true;
    }
    static int scan(ServerPlayer p,ItemStack s){
        if(!candidate(s))return EMPTY;
        UUID key=id(s);if(key==null)return CLEAR;
        var item=at(p.serverLevel()).rows.get(key);
        if(loose(s))return LOOSE;
        return item!=null && item.end>ShelterService.forLevel(p.level()).store.now && item.matches(s)?LIVE:DEAD;
    }
    // A frequency shows its original equipment and time remaining. It gives
    // no way to detect a substituted lure or to identify the current carrier.
    static void channels(ServerPlayer p,net.minecraft.world.inventory.ContainerData view,int start){
        var state=at(p.serverLevel());
        long now=ShelterService.forLevel(p.level()).store.now;
        state.prune(now);
        for(int i=0;i<Rules.TAG_LIMIT.get();i++){
            var row=state.select(p.getUUID(),i);
            view.set(start+2*i,row==null?0:Item.getId(row.target));
            view.set(start+2*i+1,row==null?0:(int)Math.clamp((row.end-now+19)/20,0L,32767L));
        }
    }
    private void forget(UUID key){
        drops.remove(key);active.remove(key);conflict.remove(key);
        rows.remove(key);setDirty();
    }
    static boolean release(ServerPlayer p,int slot){
        var data=at(p.serverLevel());
        var row=data.select(p.getUUID(),slot);
        if(row==null)return false;
        data.forget(row.key);return true;
    }
    static int attach(ServerPlayer p,ItemStack cargo,ItemStack kit){
        if(!newKit(kit) || !suitable(cargo))return -1;
        var service=ShelterService.forLevel(p.level());
        var state=at(p.serverLevel());state.prune(service.store.now);
        int slot=0;
        while(slot<Rules.TAG_LIMIT.get() && state.select(p.getUUID(),slot)!=null)slot++;
        if(slot>=Rules.TAG_LIMIT.get() || state.rows.size()>=CAP)return -1;
        var key=UUID.randomUUID();
        var end=service.store.until(Rules.TAG_TIME.get()*1200L);
        Row row=new Row(key,p.getUUID(),slot,cargo.getItem(),end,false);
        seal(cargo,key);kit.shrink(1);
        state.rows.put(key,row);state.setDirty();
        p.getInventory().setChanged();
        p.playNotifySound(SoundEvents.TRIPWIRE_CLICK_ON,SoundSource.PLAYERS,.6f,.87f);
        return slot;
    }
    static boolean remove(ServerPlayer p,ItemStack cargo,ItemStack cutters){
        UUID key=id(cargo);
        boolean loose=loose(cargo);
        if(key==null || !candidate(cargo) || !loose && !Part.CUTTERS.is(cutters))return false;
        var data=at(p.serverLevel());
        data.prune(ShelterService.forLevel(p.level()).store.now);
        var r=data.rows.get(key);
        boolean alive=r!=null && r.matches(cargo);
        // Keep the entire object. Only our private reference is transferred,
        // never its name, components, original durability or enchantments.
        if(loose)cargo.shrink(1);
        else {
            CustomData.update(DataComponents.CUSTOM_DATA,cargo,n->n.remove(KEY));
            cutters.hurtAndBreak(1,p.serverLevel(),p,it->p.playNotifySound(SoundEvents.ITEM_BREAK,SoundSource.PLAYERS,.65f,.91f));
        }
        if(alive){
            data.forget(key);
            if(!loose){
                data.rows.put(key,new Row(key,r.owner,r.slot,r.target,r.end,true));
                ItemStack lure=new ItemStack(FrostBases.MARK.get());
                seal(lure,key);
                Fittings.give(p,lure);
            }
        }
        p.getInventory().setChanged();
        p.playNotifySound(SoundEvents.SHEEP_SHEAR,SoundSource.PLAYERS,.45f,.85f);
        return true;
    }
    @SubscribeEvent public static void dropped(EntityJoinLevelEvent e){
        if(!(e.getEntity() instanceof ItemEntity item) || !(e.getLevel() instanceof ServerLevel w))return;
        UUID key=id(item.getItem());
        if(key==null)return;
        var data=at(w);
        var row=data.rows.get(key);
        if(row==null || !row.matches(item.getItem()))return;
        var list=data.drops.computeIfAbsent(key,k->new ArrayList<>(2));
        list.removeIf(ref->{var old=ref.get();return old==null || old==item || old.isRemoved();});
        if(list.size()<4)list.add(new WeakReference<>(item));
        else data.conflict.put(key,w.getGameTime()+20);
    }

    /** Called from the item's own vanilla update. No extra player inventory walk. The
     * exact stack in the public inventory slot must still match when someone listens. */
    public static void carried(ItemStack stack,ServerPlayer p,int slot){
        UUID key=id(stack);
        if(key==null || slot<0 || slot>=p.getInventory().getContainerSize() || p.getInventory().getItem(slot)!=stack)return;
        var w=p.serverLevel();
        var service=ShelterService.forLevel(w);
        if(service==null || !service.player(p))return;
        Marks data=at(w);
        Row row=data.rows.get(key);
        if(row==null || !row.matches(stack))return;
        if(service.store.now>=row.end){data.prune(service.store.now);return;}
        long time=w.getGameTime();
        Contact last=data.active.get(key);
        if(last!=null && (last.user.get()!=p || last.slot!=slot) && last.current(row,w,time)!=null)
            data.conflict.put(key,time+20);
        data.active.put(key,new Contact(new WeakReference<>(p),slot,time));
    }
    static FieldPing listen(ServerPlayer p,int index,int range){
        var w=p.serverLevel();
        var service=ShelterService.forLevel(w);
        var data=at(w);
        long now=service.store.now;
        data.prune(now);
        Row r=data.select(p.getUUID(),index);
        String band="Метка "+(index+1);
        if(r==null)return new FieldPing(band,"Частота свободна",-1,0);
        String name=r.target.getDescriptionId();
        band+=" · "+time(r,now);
        FieldPing absent=new FieldPing(band,name+" · нет связи",-1,0);
        if(data.conflict.getOrDefault(r.key,-1L)>w.getGameTime())return absent;
        var match=data.active.get(r.key);
        var user=match==null?null:match.current(r,w,w.getGameTime());
        // Only the live carriers of this random reference. No radius query,
        // world enumeration, force-loading or last-known position.
        Entity source=user;
        var drops=data.drops.get(r.key);
        if(drops!=null)for(var reference:drops){
            var drop=reference.get();
            if(drop==null || !drop.isAlive() || drop.isRemoved() || drop.level()!=w ||
                !r.matches(drop.getItem()))continue;
            if(source!=null)return absent;
            source=drop;
        }
        if(source==null || source==p)return source==p?new FieldPing(band,name+" · у вас",8,4):absent;
        if(!source.isAlive() || source.isRemoved() || source.isSpectator() || user!=null && !service.player(user) ||
            w!=source.level() || !w.hasChunkAt(source.blockPosition()) ||
            !w.shouldTickBlocksAt(ChunkPos.asLong(source.blockPosition())) ||
            RaidPolicy.frozen(w,source.blockPosition()) || service.reserved(source.blockPosition()) ||
            Radio.jammed(w,source.blockPosition()))return absent;
        double distance=Radio.path(w,p.getEyePosition(),source.getBoundingBox().getCenter(),range);
        if(distance>range)return absent;
        return new FieldPing(band,name,Radio.bearing(p,source.position()),Radio.bars(distance/range));
    }
    static final class Seal extends Item {
        Seal(){super(new Properties().stacksTo(1));}
        @Override public Component getName(ItemStack s) {
            return id(s)==null?super.getName(s):Component.translatable("field.frostbases.bait");
        }
        @Override public InteractionResultHolder<ItemStack> use(Level w,Player p,InteractionHand hand){
            var kit=p.getItemInHand(hand);
            if(hand!=InteractionHand.MAIN_HAND)return InteractionResultHolder.pass(kit);
            if(p instanceof ServerPlayer sp)ReceiverMenu.open(sp,kit);
            return InteractionResultHolder.sidedSuccess(kit,w.isClientSide);
        }
        @Override public void appendHoverText(ItemStack s,TooltipContext ctx,List<Component> lines,TooltipFlag flag) {
            BenchNotes.detail(lines,id(s)==null?"mark":"loose",null);
        }
    }
}
