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
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.*;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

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
    // The listener sees the original item and the original deadline, even
    // when the same physical clip has since moved to different equipment.
    private record Row(UUID key,UUID owner,int slot,Item target,long end,boolean loose,Item carrier) {
        boolean matches(ItemStack s){
            return s.getCount()==1 && (loose?s.is(FrostBases.MARK.get()):s.is(carrier)) && key.equals(id(s));
        }
    }
    private static final class Contact {
        final WeakReference<ServerPlayer> user;
        final int slot;
        long at;
        Contact(ServerPlayer p,int slot,long time){
            user=new WeakReference<>(p);this.slot=slot;at=time;
        }
        ServerPlayer current(Row row,ServerLevel w,long time){
            var p=user.get();
            if(p==null || p.serverLevel()!=w || !p.isAlive() || p.isRemoved() || time-at>12 || time<at ||
                !row.matches(p.getInventory().getItem(slot)))return null;
            return p;
        }
    }
    private final Map<UUID,Row> rows=new LinkedHashMap<>();
    private long nextExpiry=Long.MAX_VALUE;
    private void register(Row row){
        rows.put(row.key,row);
        nextExpiry=Math.min(nextExpiry,row.end);
    }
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
            Item carrier=item;
            if(n.contains("body")){
                var name=ResourceLocation.tryParse(n.getString("body"));
                if(name==null || n.getBoolean("loose"))continue;
                carrier=BuiltInRegistries.ITEM.get(name);
                if(!trade(carrier))continue;
            }
            data.register(new Row(id,n.getUUID("owner"),n.getInt("slot"),item,n.getLong("end"),n.getBoolean("loose"),carrier));
        }
        return data;
    }
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider ignored){
        ListTag list=new ListTag();
        for(Row r:rows.values()){
            CompoundTag t=new CompoundTag();
            t.putUUID("key",r.key);t.putUUID("owner",r.owner);t.putInt("slot",r.slot);
            t.putString("kind",BuiltInRegistries.ITEM.getKey(r.target).toString());
            if(!r.loose && r.target!=r.carrier)t.putString("body",BuiltInRegistries.ITEM.getKey(r.carrier).toString());
            t.putLong("end",r.end);t.putBoolean("loose",r.loose);list.add(t);
        }
        root.put("seals",list);root.putInt("format",1);return root;
    }
    private void prune(long now){
        if(now<nextExpiry)return;
        nextExpiry=Long.MAX_VALUE;
        boolean expired=false;
        for(var it=rows.values().iterator();it.hasNext();){
            var row=it.next();
            if(row.end<=now){it.remove();expired=true;}
            else nextExpiry=Math.min(nextExpiry,row.end);
        }
        if(expired){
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
        if(item==null || item.end<=ShelterService.forLevel(p.level()).store.now || !item.matches(s))return DEAD;
        return item.loose?LOOSE:LIVE;
    }
    // A frequency shows its original equipment and time remaining. It gives
    // no way to detect a substituted lure or to identify the current carrier.
    static void channels(ServerPlayer p,net.minecraft.world.inventory.ContainerData view,int start){
        var state=at(p.serverLevel());
        long now=ShelterService.forLevel(p.level()).store.now;
        state.prune(now);
        int limit=Rules.TAG_LIMIT.get(),filled=0;
        var id=p.getUUID();
        for(int i=0;i<limit*2;i++)view.set(start+i,0);
        for(var row:state.rows.values()){
            if(!id.equals(row.owner) || row.slot>=limit)continue;
            int k=start+2*row.slot;
            if(view.get(k)!=0)continue;
            view.set(k,Item.getId(row.target));
            view.set(k+1,(int)Math.clamp((row.end-now+19)/20,0L,32767L));
            if(++filled==limit)break;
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
    // The sample at the counter belongs to the expedition, just as a
    // purchased tool would belong to a different operator. It must not
    // reveal itself in the student's own *transmitting* channels.
    private static final UUID EXPEDITION=UUID.nameUUIDFromBytes(
        "frostbases:street/66".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    static boolean schoolSignal(ServerPlayer p,ItemStack stack){
        var key=id(stack);
        if(key==null)return false;
        var row=at(p.serverLevel()).rows.get(key);
        return row!=null && EXPEDITION.equals(row.owner) && row.matches(stack) &&
            row.end>ShelterService.forLevel(p.level()).store.now;
    }
    static boolean schoolClip(ServerPlayer p,ItemStack cargo,ItemStack kit){
        return attach(p,cargo,kit,EXPEDITION)>=0;
    }
    static int attach(ServerPlayer p,ItemStack cargo,ItemStack kit){
        return attach(p,cargo,kit,p.getUUID());
    }
    private static int attach(ServerPlayer p,ItemStack cargo,ItemStack kit,UUID operator){
        if(!newKit(kit) || !suitable(cargo))return -1;
        var service=ShelterService.forLevel(p.level());
        var state=at(p.serverLevel());state.prune(service.store.now);
        int slot=0;
        int limit=Rules.TAG_LIMIT.get();
        while(slot<limit && state.select(operator,slot)!=null)slot++;
        // On repeated visits only the school transmitter may retune its
        // oldest channel. Player transmitters always require confirmation.
        if(slot==limit && limit>0 && EXPEDITION.equals(operator)){
            Row oldest=state.select(EXPEDITION,0);
            for(int i=1;i<limit;i++){
                var r=state.select(EXPEDITION,i);
                if(r.end<oldest.end)oldest=r;
            }
            slot=oldest.slot;
            state.forget(oldest.key);
        }
        if(slot>=limit || state.rows.size()>=CAP)return -1;
        var key=UUID.randomUUID();
        var end=service.store.until(Rules.TAG_TIME.get()*1200L);
        Row row=new Row(key,operator,slot,cargo.getItem(),end,false,cargo.getItem());
        seal(cargo,key);kit.shrink(1);
        state.register(row);state.setDirty();
        p.getInventory().setChanged();
        // The training shovel is issued already tagged. No sound for
        // quietly provisioning it or a tag the operator has not seen.
        if(operator.equals(p.getUUID()))clasp(p);
        return slot;
    }
    private static void clasp(ServerPlayer p){
        p.playNotifySound(DeviceSound.event(EquipmentSeries.STANDARD,EquipmentSeries.Signal.INSTALL),
            SoundSource.PLAYERS,.27f,1.16f);
    }
    enum Removal { REJECTED, BAG, GROUND, STOPPED, SPENT }
    static Removal remove(ServerPlayer p,ItemStack cargo,ItemStack cutters){
        UUID key=id(cargo);
        boolean loose=loose(cargo);
        if(key==null || !candidate(cargo) || !loose && !Part.CUTTERS.is(cutters))return Removal.REJECTED;
        var data=at(p.serverLevel());
        data.prune(ShelterService.forLevel(p.level()).store.now);
        var r=data.rows.get(key);
        boolean alive=r!=null && r.matches(cargo);
        Removal result=alive?Removal.STOPPED:Removal.SPENT;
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
                // Invalidate any obsolete equipment snapshot. Only the
                // token on this physical, loose clip can now be received.
                var fresh=UUID.randomUUID();
                var detached=new Row(fresh,r.owner,r.slot,r.target,r.end,true,r.target);
                data.register(detached);
                ItemStack lure=new ItemStack(FrostBases.MARK.get());
                seal(lure,fresh);
                Fittings.give(p,lure);
                // The physical clip may have landed on the ground. Do not
                // point to an older lure just because it has the same icon.
                result=Removal.GROUND;
                var inv=p.getInventory();
                for(int slot=0;slot<inv.getContainerSize();slot++){
                    if(detached.matches(inv.getItem(slot))){result=Removal.BAG;break;}
                }
            }
        }
        p.getInventory().setChanged();
        p.playNotifySound(SoundEvents.SHEEP_SHEAR,SoundSource.PLAYERS,.45f,.85f);
        return result;
    }
    /** A transfer is local to the holder. A second visible copy, a stale
     * frequency, a changed slot or a tag in a container cannot authorise it. */
    private Row heldClip(ServerPlayer p,ItemStack clip){
        var w=p.serverLevel();
        var s=ShelterService.forLevel(w);
        if(s==null || !s.player(p) || p.isCreative() || p.getMainHandItem()!=clip || !loose(clip) ||
            clip.getMaxStackSize()!=1 || clip.get(DataComponents.CUSTOM_DATA).getUnsafe().size()!=1 ||
            clip.has(DataComponents.CONTAINER) || clip.has(DataComponents.BUNDLE_CONTENTS) || clip.has(DataComponents.BLOCK_ENTITY_DATA) ||
            !p.containerMenu.getCarried().isEmpty() || s.reserved(p.blockPosition()) ||
            RaidPolicy.frozen(w,p.blockPosition()))return null;
        var key=id(clip);
        var r=rows.get(key);
        if(r==null || !r.loose || r.end<=s.store.now || !r.matches(clip) ||
            conflict.getOrDefault(key,-1L)>w.getGameTime())return null;
        var inv=p.getInventory();
        for(int i=0;i<inv.getContainerSize();i++)if(i!=inv.selected && r.matches(inv.getItem(i)))return null;
        var seen=active.get(key);
        if(seen!=null && seen.user.get()!=p && seen.current(r,w,w.getGameTime())!=null)return null;
        var list=drops.get(key);
        if(list!=null)for(var reference:list){
            var drop=reference.get();
            if(drop!=null && drop.isAlive() && !drop.isRemoved() && r.matches(drop.getItem()))return null;
        }
        return r;
    }
    static boolean refit(ServerPlayer p,int slot,ItemStack clip,ItemStack item){
        if(slot<0 || slot>=p.getInventory().getContainerSize() || p.getInventory().getItem(slot)!=item ||
            clip==item || !suitable(item))return false;
        var data=at(p.serverLevel());
        var row=data.heldClip(p,clip);
        if(row==null)return false;
        // Retire the detached representation. An old stack can never start
        // transmitting again when this clip is removed for the second time.
        var next=new Row(UUID.randomUUID(),row.owner,row.slot,row.target,row.end,false,item.getItem());
        seal(item,next.key);
        clip.shrink(1);
        data.forget(row.key);
        data.register(next);
        p.getInventory().setChanged();
        clasp(p);
        return true;
    }

    /** One physical ItemEntity rides in the seat of an ordinary minecart.
     * No tag on the cart, owner data or extra moving-target registry. The
     * ordinary dropped-item listener handles pickup, unloading and hoppers. */
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void onCart(PlayerInteractEvent.EntityInteract e){
        if(e.getHand()!=InteractionHand.MAIN_HAND || !(e.getTarget() instanceof Minecart cart) ||
            cart.getType()!=EntityType.MINECART || !e.getEntity().isShiftKeyDown() ||
            !loose(e.getEntity().getMainHandItem()))return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        var w=p.serverLevel();
        var clip=p.getMainHandItem();
        var r=at(w).heldClip(p,clip);
        if(r==null){ShelterService.hint(p,"Проверь метку в руке и место запуска");return;}
        var s=ShelterService.forLevel(w);
        var at=cart.blockPosition();
        if(p.containerMenu!=p.inventoryMenu || cart.level()!=w || !cart.isAlive() || cart.isRemoved() ||
            cart.isPassenger() || cart.isVehicle() || p.isPassenger() || !p.mayBuild() ||
            !w.hasChunkAt(at) || !w.shouldTickBlocksAt(ChunkPos.asLong(at)) ||
            !w.getWorldBorder().isWithinBounds(at) || s.reserved(at) || RaidPolicy.frozen(w,at) ||
            cart.getDeltaMovement().lengthSqr()>.0025 || !cart.isOnRails() ||
            !p.canInteractWithEntity(cart,0) || !p.hasLineOfSight(cart)){
            ShelterService.hint(p,"Подойди к пустой вагонетке на рельсах и останови её");return;
        }
        var bait=new ItemEntity(w,cart.getX(),cart.getY()+.35,cart.getZ(),clip.split(1),0,0,0);
        bait.setPickUpDelay(40);
        bait.lifespan=(int)Math.clamp(r.end-s.store.now,1L,108000L);
        // Only a failed spawn can return the item. On a refused mount it
        // remains a single visible drop, with its normal pickup rules.
        if(!w.addFreshEntity(bait)){
            if(!bait.isAddedToLevel() && !bait.isRemoved() && !bait.getItem().isEmpty()){
                var returned=bait.getItem();
                bait.setItem(ItemStack.EMPTY);
                bait.discard();
                Fittings.give(p,returned);
            }
            return;
        }
        boolean aboard=bait.isAlive() && !cart.isVehicle() && bait.startRiding(cart);
        p.getInventory().setChanged();
        p.inventoryMenu.broadcastChanges();
        if(aboard)clasp(p);
        ShelterService.hint(p,aboard?"Метка на сиденье · запускай вагонетку":"Метка осталась у рельсов");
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
        if(last!=null){
            if(last.user.get()==p && last.slot==slot){last.at=time;return;}
            if(last.current(row,w,time)!=null)data.conflict.put(key,time+20);
        }
        data.active.put(key,new Contact(p,slot,time));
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
            if(loose(s))lines.add(Component.literal("ПКМ · переставить на другую вещь").withStyle(ChatFormatting.AQUA));
            if(loose(s))lines.add(Component.literal("Shift + ПКМ · открытая вагонетка").withStyle(ChatFormatting.AQUA));
        }
    }
}
