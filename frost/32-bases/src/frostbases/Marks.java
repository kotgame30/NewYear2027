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
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Optional, additive overworld ledger. The permanent record contains neither a carrier
 * nor a position. Only an opaque random reference travels with the vanilla item. */
public final class Marks extends SavedData {
    private static final String KEY="frostbases_tuning";
    private static final int CAP=256;
    private static final Set<Item> TRADE=Set.of(Items.IRON_AXE,Items.IRON_PICKAXE,Items.IRON_SWORD,
        Items.DIAMOND_AXE,Items.DIAMOND_PICKAXE,Items.DIAMOND_SWORD,Items.DIAMOND_SHOVEL,
        Items.DIAMOND_HELMET,Items.DIAMOND_BOOTS,Items.DIAMOND_CHESTPLATE,Items.DIAMOND_LEGGINGS,
        Items.BOW,Items.CROSSBOW,Items.SHIELD,Items.SPYGLASS,Items.FISHING_ROD);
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
            if(!TRADE.contains(item))continue;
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
            active.keySet().retainAll(rows.keySet());conflict.keySet().retainAll(rows.keySet());setDirty();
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
    private static void hint(ServerPlayer p,String text){ShelterService.hint(p,text);}
    private static void attach(ServerPlayer p,ItemStack kit){
        var service=ShelterService.forLevel(p.level());
        if(service==null || !service.player(p) || p.containerMenu!=p.inventoryMenu || !p.containerMenu.getCarried().isEmpty())return;
        if(id(kit)!=null){hint(p,"Снятый маячок · оставьте как приманку или погасите ножницами");return;}
        ItemStack cargo=p.getOffhandItem();
        if(!TRADE.contains(cargo.getItem()) || cargo.getCount()!=1 || cargo.getMaxStackSize()!=1 ||
                !VaultActions.depositable(cargo) || cargo.has(DataComponents.CUSTOM_DATA)){
            hint(p,"В другую руку · один обычный инструмент, оружие или доспех без особых данных");return;
        }
        var state=at(p.serverLevel());state.prune(service.store.now);
        int slot=0;
        while(slot<Rules.TAG_LIMIT.get() && state.select(p.getUUID(),slot)!=null)slot++;
        if(slot>=Rules.TAG_LIMIT.get() || state.rows.size()>=CAP){hint(p,"Нет свободной частоты");return;}
        var key=UUID.randomUUID();
        var end=service.store.until(Rules.TAG_TIME.get()*1200L);
        Row row=new Row(key,p.getUUID(),slot,cargo.getItem(),end,false);
        seal(cargo,key);kit.shrink(1);
        state.rows.put(key,row);state.setDirty();
        p.getInventory().setChanged();
        p.playNotifySound(SoundEvents.TRIPWIRE_CLICK_ON,SoundSource.PLAYERS,.6f,.87f);
        p.displayClientMessage(Component.literal("Метка "+(slot+1)+" · ").append(cargo.getHoverName()).append(" · "+time(row,service.store.now)),true);
    }
    static void inspect(ServerPlayer p,ItemStack s){
        UUID key=id(s);
        if(key==null){hint(p,"Следов маячка нет");return;}
        var item=at(p.serverLevel()).rows.get(key);
        long now=ShelterService.forLevel(p.level()).store.now;
        String signal=item==null || item.end<=now || !item.matches(s)?"разряжен":"ещё "+time(item,now);
        hint(p,"Маячок · "+signal+"  /  ножницы + Shift + ПКМ");
        p.playNotifySound(SoundEvents.LEVER_CLICK,SoundSource.PLAYERS,.28f,.8f);
    }
    @SubscribeEvent public static void shear(PlayerInteractEvent.RightClickItem e){
        if(e.getHand()!=InteractionHand.MAIN_HAND || !e.getItemStack().is(Items.SHEARS) ||
            !e.getEntity().isShiftKeyDown() || !(e.getEntity() instanceof ServerPlayer p))return;
        var service=ShelterService.forLevel(p.level());
        if(service==null || !service.player(p) || p.containerMenu!=p.inventoryMenu || !p.containerMenu.getCarried().isEmpty())return;
        var cargo=p.getOffhandItem();
        UUID key=id(cargo);
        if(key==null || cargo.getCount()!=1 || !(TRADE.contains(cargo.getItem()) || cargo.is(FrostBases.MARK.get())))return;
        var data=at(p.serverLevel());data.prune(service.store.now);
        var r=data.rows.get(key);
        boolean loose=cargo.is(FrostBases.MARK.get());
        boolean alive=r!=null && r.matches(cargo);
        // Never create a copy of the object. Strip only our data key and move the one
        // live signal to a non-reusable housing. A second cut destroys that housing.
        if(loose)cargo.shrink(1);
        else CustomData.update(DataComponents.CUSTOM_DATA,cargo,n->n.remove(KEY));
        if(alive){
            data.active.remove(key);data.conflict.remove(key);
            if(loose)data.rows.remove(key);
            else {
                data.rows.put(key,new Row(key,r.owner,r.slot,r.target,r.end,true));
                ItemStack lure=new ItemStack(FrostBases.MARK.get());
                seal(lure,key);
                if(p.getInventory().getFreeSlot()<0 || !p.getInventory().add(lure))p.drop(lure,false);
            }
            data.setDirty();
        }
        p.getInventory().setChanged();
        p.playNotifySound(SoundEvents.SHEEP_SHEAR,SoundSource.PLAYERS,.45f,.85f);
        e.getItemStack().hurtAndBreak(1,p,EquipmentSlot.MAINHAND);
        hint(p,loose?"Маячок погашен":alive?"Снят · сигнал в маячке. Разрежьте его или оставьте как приманку":"Пустой корпус снят");
        e.setCancellationResult(InteractionResult.CONSUME);e.setCanceled(true);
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
    static FieldPing listen(ServerPlayer p,int index){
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
        int range=Rules.TAG_RANGE.get();
        var match=data.active.get(r.key);
        var user=match==null?null:match.current(r,w,w.getGameTime());
        // Dropped items are queried only inside the small receiver window, and only on demand.
        List<ItemEntity> drops=new ArrayList<>(2);
        w.getEntities(EntityType.ITEM,p.getBoundingBox().inflate(range),drop->r.matches(drop.getItem()),drops,2);
        if(drops.size()+(user==null?0:1)!=1)return absent;
        Entity source=user!=null?user:drops.getFirst();
        if(!source.isAlive() || source.isRemoved() || source.isSpectator() || user!=null && !service.player(user) ||
            w!=source.level() || !w.hasChunkAt(source.blockPosition()) ||
            !w.shouldTickBlocksAt(ChunkPos.asLong(source.blockPosition())) ||
            RaidPolicy.frozen(w,source.blockPosition()) || service.reserved(source.blockPosition()))return absent;
        double distance=Radio.loss(w,p.getEyePosition(),source.getBoundingBox().getCenter(),range);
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
            if(p instanceof ServerPlayer sp)attach(sp,kit);
            return InteractionResultHolder.sidedSuccess(kit,w.isClientSide);
        }
        @Override public void appendHoverText(ItemStack s,TooltipContext ctx,List<Component> lines,TooltipFlag flag) {
            lines.add(Component.translatable(id(s)==null?"field.frostbases.mark":"field.frostbases.loose").withStyle(ChatFormatting.GOLD));
        }
    }
}
