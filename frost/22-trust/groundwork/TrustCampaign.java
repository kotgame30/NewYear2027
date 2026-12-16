package groundwork;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** One opening per world. Arena owns the survival snapshots and the return receipt. */
final class TrustCampaign {
    private static final String KEY="trustIntro";
    private final Integrated mod;
    private final Arena arena;
    final TrustGathering gather;
    private final Random dice=new java.security.SecureRandom();
    private final Map<UUID,Integer> opening=new HashMap<>();
    private final Map<UUID,net.minecraft.world.phys.Vec3> held=new HashMap<>();
    private TrustRules.Plan plan;
    private int left;
    private boolean disconnected;
    private long shieldUntil;

    TrustCampaign(Integrated mod,Arena arena){
        this.mod=mod;
        this.arena=arena;
        this.gather=new TrustGathering(mod,arena,this::testSize);
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(this::commands);
        bus.addListener(EventPriority.HIGHEST,this::chat);
        bus.addListener(EventPriority.HIGHEST,this::command);
        bus.addListener(EventPriority.HIGHEST,this::lectern);
    }
    private CompoundTag state(){return mod.store.view().getCompound(KEY);}
    private static CompoundTag seat(CompoundTag state,int i){return state.getCompound("seat"+i);}
    private int count(){return state().getInt("size");}
    boolean playing(){return plan!=null;}
    boolean frozen(){return playing()&&disconnected;}
    private UUID uuid(int i){return seat(state(),i).getUUID("uuid");}
    private ServerPlayer player(int i){return mod.server.getPlayerList().getPlayer(uuid(i));}
    private int index(ServerPlayer p){
        for(int i=0;i<count();i++)if(p.getUUID().equals(uuid(i)))return i;
        return -1;
    }
    private boolean online(){
        for(int i=0;i<count();i++){
            var p=player(i);
            if(p==null||p.hasDisconnected()||p.isRemoved()||arena.pending(p)&&!p.isAlive())return false;
        }
        return true;
    }
    private boolean shelter(CompoundTag record){
        var pos=BlockPos.containing(record.getDouble("x"),record.getDouble("y"),record.getDouble("z"));
        return record.getString("dimension").equals(Level.OVERWORLD.location().toString())
            &&Groundwork.protects(mod.server.overworld(),pos);
    }
    private static int free(CompoundTag record){
        var used=new BitSet();
        for(Tag item:record.getCompound("snapshot").getList("Inventory",Tag.TAG_COMPOUND))
            used.set(((CompoundTag)item).getByte("Slot")&255);
        return used.nextClearBit(0);
    }
    private int testSize(){
        var root=mod.server.getWorldPath(LevelResource.ROOT);
        return Boolean.getBoolean("frost.trust.test")&&Files.isRegularFile(root.normalize().resolveSibling("test-fixture"))
            &&!mod.server.usesAuthentication()?2:6;
    }
    private void commands(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("frost")
            .then(Commands.literal("trust")
                .requires(s->s.source==s.getServer()&&s.getEntity()==null)
                .then(Commands.literal("gather").executes(c->gather.begin()))
                .then(Commands.literal("cancel").executes(c->gather.cancel()))
                .then(Commands.literal("start").executes(c->start()))
                .then(Commands.literal("status").executes(c->{
                    if(!mod.ready())return 0;
                    String phase=gather.active()?"gather":state().getString("phase");
                    System.out.println("FROST TRUST STATUS "+(phase.isBlank()?"idle":phase)
                        +" paused="+(arena.inLodge()||frozen())+" shield="+protectedNow()
                        +(gather.active()?" online="+mod.server.getPlayerCount()+" ready="+arena.readyCount()+"/"+testSize():""));
                    return 1;
                }))));
    }
    private int refuse(String reason){
        System.out.println("FROST TRUST REFUSED "+reason);
        return 0;
    }
    private int start(){
        if(!mod.ready())return refuse("Сервер ещё загружается.");
        if(mod.store.view().contains(KEY))return refuse("Кампания уже начата.");
        if(!arena.inLodge())return refuse("Сначала соберите всех в резиденции через frost trust gather.");
        int n=testSize();
        var group=new ArrayList<>(mod.server.getPlayerList().getPlayers());
        var records=mod.store.view().getCompound("event").getCompound("players");
        // Arena retains detached players' snapshots for a future return. Only the live roster counts here.
        if(group.size()!=n)return refuse("В резиденции должны быть все участники. Нужно "+n+".");
        for(var p:group){
            var record=records.getCompound(p.getStringUUID());
            if(arena.pending(p)&&!record.getString("id").equals(mod.store.view().getCompound("event").getString("id")))
                return refuse("Остался незавершённый возврат. "+(gather.active()?"Отмените сбор через frost trust cancel. ":"")
                    +"При всех участниках введите frost resume и начните новый сбор.");
            if(!arena.pending(p)||!WinterLodge.contains(p)||!p.isAlive()||p.hasDisconnected()
                    ||!shelter(record)||free(record)>=36)
                return refuse("Все должны прийти с защищённой площади со свободной ячейкой рюкзака.");
            if(gather.active()&&!arena.ready(p))return refuse("Ждём готовности у колокола. Готовы "+arena.readyCount()+"/"+n+".");
        }
        String config;
        try{
            var file=mod.server.getWorldPath(LevelResource.ROOT).resolve("frost-trust.properties");
            if(Files.notExists(file))Files.writeString(file,TrustRules.DEFAULTS,StandardOpenOption.CREATE_NEW);
            config=Files.readString(file);
            if(config.length()>4096)throw new IllegalArgumentException("Файл больше 4096 символов.");
            TrustRules.parse(config);
        }catch(IOException|IllegalArgumentException ex){
            return refuse("Проверьте frost-trust.properties. "+ex.getMessage());
        }
        Collections.shuffle(group,dice);
        var next=mod.store.edit();
        gather.clearFlag(next);
        var s=SurvivalStore.child(next,KEY);
        s.putInt("size",n);
        s.putString("rules",config);
        s.putString("phase","vote");
        for(int i=0;i<n;i++){
            var member=SurvivalStore.child(s,"seat"+i);
            member.putUUID("uuid",group.get(i).getUUID());
            member.putString("name",group.get(i).getGameProfile().getName());
        }
        try{
            mod.store.commit(next);
            gather.close();
            load();
            disconnected=false;
            for(int i=0;i<n;i++){
                var p=group.get(i);
                enter(p,i);
                p.connection.send(new ClientboundSetTitlesAnimationPacket(5,20,10));
                p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("Решение останется между вами")));
                p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("Два обещания")
                    .withStyle(net.minecraft.ChatFormatting.GOLD)));
            }
            System.out.println("FROST TRUST START size="+n);
            return 1;
        }catch(Exception e){mod.fail(e);return 0;}
    }
    void load() throws IOException{
        plan=null;
        shieldUntil=0;
        opening.clear();
        held.clear();
        disconnected=false;
        gather.load();
        if(!mod.store.view().contains(KEY))return;
        var s=state();
        if(s.getString("phase").equals("done")){
            shieldUntil=s.getLong("shieldUntil");
            return;
        }
        if(!Set.of("vote","result","queue").contains(s.getString("phase"))||count()!=testSize())
            throw new IOException("Unexpected trust journal or incompatible trial size");
        var ids=new HashSet<UUID>();
        for(int i=0;i<count();i++)if(!ids.add(uuid(i)))throw new IOException("Duplicate trust seat");
        plan=TrustRules.parse(s.getString("rules"));
        left=s.getInt("left");
        disconnected=true;
        TrustRooms.build(arena.level(),count());
    }
    private void bell(ServerPlayer p, float pitch){
        p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,1.0f,pitch);
    }
    private void enter(ServerPlayer p,int i) throws IOException{
        p.closeContainer();
        arena.prepareGuest(p);
        TrustRooms.enter(p,arena.level(),i);
        opening.put(p.getUUID(),p.tickCount+(state().getString("phase").equals("vote")?120:16));
        bell(p,.65f);
    }
    boolean join(ServerPlayer p)throws IOException{
        int i=index(p);
        if(i<0){
            p.connection.disconnect(Component.literal("Идёт закрытое вступление. Возвращайся после старта кампании."));
            return false;
        }
        if(arena.pending(p)&&arena.alreadyRestored(p))arena.restore(p);
        if(!arena.pending(p))return true;
        enter(p,i);
        return false;
    }
    boolean inRoom(ServerPlayer p){
        if(!playing()||!p.isAlive()||p.hasDisconnected()||!arena.pending(p)||p.level()!=arena.level())return false;
        int i=index(p);
        return i>=0&&TrustRooms.contains(p,i);
    }
    private void open(ServerPlayer p){
        if(!inRoom(p)||p.containerMenu instanceof TrustMenu)return;
        int i=index(p);
        opening.remove(p.getUUID());
        p.openMenu(new SimpleMenuProvider((id,inv,user)->new TrustMenu(id,this,p),
            Component.literal(seat(state(),i^1).getString("name"))));
    }
    private void lectern(PlayerInteractEvent.RightClickBlock e){
        if(gather.interact(e))return;
        if(!playing()||!(e.getEntity() instanceof ServerPlayer p)||!arena.pending(p))return;
        if(e.getHand()==InteractionHand.MAIN_HAND&&inRoom(p)&&e.getPos().equals(TrustRooms.desk(index(p))))open(p);
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
    }
    private void hush(ServerPlayer p){
        p.displayClientMessage(Component.literal("В залах тишина. Общение вернётся после последнего выхода."),true);
    }
    private void chat(ServerChatEvent e){
        if(playing()){e.setCanceled(true);hush(e.getPlayer());}
    }
    private void command(CommandEvent e){
        if(playing()&&e.getParseResults().getContext().getSource().getEntity() instanceof ServerPlayer p){
            e.setCanceled(true);
            hush(p);
        }
    }

    record View(int phase,int seal,int result,int left,boolean paused,int reward){}
    View view(ServerPlayer p){
        if(!playing())return null;
        int i=index(p);
        if(i<0)return null;
        var s=state();
        var self=seat(s,i);
        int seal=self.getInt("seal");
        int result=self.getInt("result");
        int phase=seal==0?0:result==0?1:!self.getBoolean("claimed")?2:3;
        if(s.getString("phase").equals("queue")&&s.getIntArray("order")[s.getInt("next")]==i)phase=4;
        return new View(phase,seal,result,phase==4?(left+19)/20:0,disconnected,self.getInt("reward"));
    }
    ItemStack option(int result,int i){
        if(!TrustRules.bonus(result))return ItemStack.EMPTY;
        var supply=(result==TrustRules.MUTUAL?plan.trust():plan.betray()).get(i);
        var item=BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(supply.id()));
        return new ItemStack(item,supply.count());
    }
    void seal(ServerPlayer p,int choice){
        if(!inRoom(p)||!online()||disconnected||!state().getString("phase").equals("vote"))return;
        int idx=index(p);
        if(seat(state(),idx).getInt("seal")!=0||choice<1||choice>2)return;
        var next=mod.store.edit();
        var s=next.getCompound(KEY);
        seat(s,idx).putInt("seal",choice);
        int[] outcomes=new int[count()];
        boolean all=true;
        for(int i=0;i<count();i++){
            outcomes[i]=TrustRules.outcome(seat(s,i).getInt("seal"),seat(s,i^1).getInt("seal"));
            if(outcomes[i]==0)all=false;
        }
        // No per-partner completion event. Reveal the result only at the common barrier.
        if(all){
            for(int i=0;i<count();i++)seat(s,i).putInt("result",outcomes[i]);
            s.putIntArray("order",TrustRules.order(outcomes,dice));
            s.putString("phase","result");
        }
        try{
            mod.store.commit(next);
            bell(p,.85f);
            if(all){
                for(int i=0;i<count();i++){
                    var guest=player(i);
                    bell(guest,1.3f);
                    if(!(guest.containerMenu instanceof TrustMenu))open(guest);
                }
            }
        }catch(IOException e){mod.fail(e);}
    }

    void claim(ServerPlayer p,int pick){
        if(!inRoom(p)||!online()||disconnected||!state().getString("phase").equals("result"))return;
        var next=mod.store.edit();
        var s=next.getCompound(KEY);
        var self=seat(s,index(p));
        int result=self.getInt("result");
        if(self.getBoolean("claimed")||!TrustRules.accept(result,pick+20))return;
        try{
            if(pick>0){
                // Save the reward in the existing survival snapshot and mark the selection in ONE commit.
                // Arena.restore subsequently persists this inventory with the usual lucky_restored receipt.
                var record=next.getCompound("event").getCompound("players").getCompound(p.getStringUUID());
                int slot=free(record);
                if(slot>=36||!record.contains("snapshot",Tag.TAG_COMPOUND))
                    throw new IOException("Missing reserved space in survival snapshot");
                var items=record.getCompound("snapshot").getList("Inventory",Tag.TAG_COMPOUND);
                var item=(CompoundTag)option(result,pick-1).save(p.registryAccess());
                item.putByte("Slot",(byte)slot);
                items.add(item);
                record.getCompound("snapshot").put("Inventory",items);
            }
            self.putBoolean("claimed",true);
            self.putInt("reward",pick);
            boolean all=true;
            for(int i=0;i<count();i++)if(!seat(s,i).getBoolean("claimed"))all=false;
            if(all){
                left=plan.gap()*20;
                s.putString("phase","queue");
                s.putInt("left",left);
            }
            mod.store.commit(next);
            bell(p,1.7f);
        }catch(IOException|RuntimeException e){mod.fail(e);}
    }

    boolean protectedNow(){
        return playing()||shieldUntil>0&&mod.server.overworld().getGameTime()<shieldUntil;
    }
    void leave(ServerPlayer p){
        gather.leave(p);
        opening.remove(p.getUUID());
        held.remove(p.getUUID());
        if(playing()&&index(p)>=0)disconnected=true;
    }
    void checkpoint()throws IOException{
        if(!playing()||!state().getString("phase").equals("queue"))return;
        var next=mod.store.edit();
        next.getCompound(KEY).putInt("left",left);
        mod.store.commit(next);
    }
    private void release(int idx)throws IOException{
        var p=player(idx);
        if(arena.inLodge())arena.leaveLodge();
        if(arena.pending(p)){
            p.closeContainer();
            arena.restore(p);
            bell(p,1.9f);
            p.connection.send(new ClientboundSetTitlesAnimationPacket(6,28,12));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("Выберите своё направление")));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("Север открыт")
                .withStyle(net.minecraft.ChatFormatting.AQUA)));
        }
        var next=mod.store.edit();
        var s=next.getCompound(KEY);
        int cursor=s.getInt("next")+1;
        s.putInt("next",cursor);
        left=plan.gap()*20;
        s.putInt("left",left);
        if(cursor==count()){
            s.putString("phase","done");
            shieldUntil=mod.server.overworld().getGameTime()+20L*plan.shield();
            s.putLong("shieldUntil",shieldUntil);
        }
        mod.store.commit(next);
        System.out.println("FROST TRUST RELEASE "+cursor+"/"+count()+" tick="+mod.server.getTickCount());
        if(cursor==count()){
            plan=null;
            held.clear();
            opening.clear();
            arena.reschedule();
            System.out.println("FROST TRUST COMPLETE");
        }
    }
    void tick(){
        if(!playing()){
            if(gather.active())gather.tick();
            if(shieldUntil>0&&mod.server.getTickCount()%20==0){
                long remaining=shieldUntil-mod.server.overworld().getGameTime();
                if(remaining<=0){
                    shieldUntil=0;
                    mod.server.getPlayerList().broadcastSystemMessage(Component.literal("Начальная защита закончилась. PvP открыто."),false);
                }else if(!arena.active()&&(remaining<240||mod.server.getTickCount()%200==0))
                    for(var p:mod.server.getPlayerList().getPlayers())
                        p.displayClientMessage(Component.literal("Защита от PvP  •  "+((remaining+19)/20)+" с"),true);
            }
            return;
        }
        try{
            disconnected=!online();
            if(!disconnected)held.clear();
            for(int i=0;i<count();i++){
                var p=player(i);
                if(p==null||p.hasDisconnected()||p.isRemoved())continue;
                if(!p.isAlive()){held.remove(p.getUUID());continue;}
                if(!arena.pending(p)){
                    // A disconnect during the exits should not give the runners more time to explore.
                    if(disconnected){
                        var at=held.computeIfAbsent(p.getUUID(),id->p.position());
                        if(at.distanceToSqr(p.position())>.04)p.teleportTo(at.x,at.y,at.z);
                    }
                    if(p.tickCount%20==0)p.displayClientMessage(Component.literal(disconnected?
                        "Выход приостановлен. Ждём возвращения участников.":"Защита от PvP  •  до выхода всех участников и ещё "+plan.shield()+" с"),true);
                    continue;
                }
                if(!inRoom(p)){enter(p,i);continue;}
                p.getFoodData().setFoodLevel(20);
                Integer when=opening.get(p.getUUID());
                if(when!=null&&p.tickCount>=when)open(p);
                if(!(p.containerMenu instanceof TrustMenu)&&p.tickCount%20==0){
                    String hint=when==null?"ПКМ по кафедре  •  открыть печать":
                        "Испытание доверием  •  ваш напарник — "+seat(state(),i^1).getString("name");
                    if(disconnected)hint="Пауза  •  ждём возвращения участников";
                    else if(view(p).phase()==4)hint="Выход через "+((left+19)/20)+" с";
                    p.displayClientMessage(Component.literal(hint),true);
                }
            }
            if(disconnected||!state().getString("phase").equals("queue"))return;
            int idx=state().getIntArray("order")[state().getInt("next")];
            if(left<=60&&left%20==0)bell(player(idx),1.6f-left/100f);
            if(--left<=0)release(idx);
            else if(left%20==0)checkpoint();
        }catch(Exception e){mod.fail(e);}
    }
}
