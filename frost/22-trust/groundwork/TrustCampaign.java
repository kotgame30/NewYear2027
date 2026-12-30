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
import net.minecraft.server.level.ServerBossEvent;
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
    private final Map<UUID,ServerBossEvent> clocks=new HashMap<>();
    private final int[] winding=new int[6];
    private int restoreLeft,closing;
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
                .then(Commands.literal("skip").executes(c->skip()))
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
        s.putInt("left",TrustRules.CLOCK+TrustRules.READ);
        s.putInt("close",TrustRules.latch(dice));
        s.putInt("restore",TrustRules.RECOVER);
        s.putInt("clock",2);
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
        clearClocks();
        Arrays.fill(winding,0);
        disconnected=false;
        gather.load();
        if(!mod.store.view().contains(KEY))return;
        var s=state();
        if(s.getString("phase").equals("done")){
            shieldUntil=s.getLong("shieldUntil");
            return;
        }
        if(!Set.of("vote","result","queue","return").contains(s.getString("phase"))||count()!=testSize())
            throw new IOException("Unexpected trust journal or incompatible trial size");
        var ids=new HashSet<UUID>();
        for(int i=0;i<count();i++)if(!ids.add(uuid(i)))throw new IOException("Duplicate trust seat");
        plan=TrustRules.parse(s.getString("rules"));
        // A pre-upgrade vote has no physical timer. Retain the draw and restart just the minute.
        if(s.getInt("clock")!=2){
            var next=mod.store.edit();
            var legacy=next.getCompound(KEY);
            if(legacy.getString("phase").equals("vote")){
                for(int i=0;i<count();i++)seat(legacy,i).remove("seal");
                legacy.putInt("left",TrustRules.CLOCK+TrustRules.READ);
            }else if(legacy.getString("phase").equals("result"))legacy.putInt("left",TrustRules.reveal(plan));
            legacy.putInt("close",TrustRules.latch(dice));
            legacy.putInt("restore",TrustRules.RECOVER);
            legacy.putInt("clock",2);
            mod.store.commit(next);
            s=state();
        }
        left=s.getInt("left");
        closing=s.getInt("close");
        restoreLeft=s.getInt("restore");
        if(closing<TrustRules.FIRST||closing>TrustRules.LAST||restoreLeft<0||restoreLeft>TrustRules.RECOVER||
            left<0||left>2400)throw new IOException("Invalid group clock");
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
        if(state().getString("phase").equals("vote"))timer(p,i);
        else if(state().getString("phase").equals("result"))open(p);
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
        p.openMenu(new SimpleMenuProvider((id,inv,user)->new TrustMenu(id,this,p),
            Component.literal(seat(state(),i^1).getString("name"))));
    }
    private void lectern(PlayerInteractEvent.RightClickBlock e){
        if(gather.interact(e))return;
        if(!playing()||!(e.getEntity() instanceof ServerPlayer p)||!arena.pending(p))return;
        if(e.getHand()==InteractionHand.MAIN_HAND&&inRoom(p)){
            int i=index(p);
            if(e.getPos().equals(TrustRooms.desk(i)))open(p);
            else if(TrustRooms.doorHit(e.getPos(),i)&&voting()&&!disconnected&&winding[i]==0&&
                    TrustRules.canBegin(TrustRules.CLOCK-left,closing)&&seat(state(),i).getInt("seal")==0){
                if(TrustRooms.close(p,i) && p.containerMenu==p.inventoryMenu){
                    winding[i]=1;
                    bell(p,.78f);
                    progress(p,1);
                }else p.displayClientMessage(Component.literal("Встань на медь, зажми приседание и нажми ПКМ по двери"),true);
            }
        }
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
    }
    private void hush(ServerPlayer p){
        p.displayClientMessage(Component.literal("В залах тишина. Общение вернётся за воротами."),true);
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
    private boolean voting(){return state().getString("phase").equals("vote");}
    View view(ServerPlayer p){
        if(!playing())return null;
        int i=index(p);
        if(i<0)return null;
        var self=seat(state(),i);
        int seal=self.getInt("seal");
        int result=self.getInt("result");
        int phase=voting()?(seal==2?1:0):result==0||self.getBoolean("claimed")?3:2;
        return new View(phase,seal,result,Math.max(0,(left+19)/20),disconnected,self.getInt("reward"));
    }
    private void clearClocks(){
        for(var bar:clocks.values())bar.removeAllPlayers();
        clocks.clear();
    }
    private void timer(ServerPlayer p,int i){
        var b=clocks.computeIfAbsent(p.getUUID(),id->new ServerBossEvent(Component.empty(),
            BossEvent.BossBarColor.YELLOW,BossEvent.BossBarOverlay.NOTCHED_12));
        b.addPlayer(p);
        var s=state();
        String other=seat(s,i^1).getString("name");
        boolean gone=seat(s,i).getInt("seal")==2;
        boolean shut=TrustRules.CLOCK-left>=closing;
        int sec=(Math.min(TrustRules.CLOCK,left)+19)/20;
        String t=disconnected?"Пауза  ·  возвращение участников":
            left>TrustRules.CLOCK?"Ваша пара  ·  "+other+"  /  начало через "+((left-TrustRules.CLOCK+19)/20):
            (gone?"Ты ушёл":shut?"Засов закрыт":"Твой напарник  ·  "+other)+"    "+sec+" с";
        b.setName(Component.literal(t));
        b.setProgress(Math.clamp(left/(float)TrustRules.CLOCK,0f,1f));
        b.setColor(gone?BossEvent.BossBarColor.BLUE:shut?BossEvent.BossBarColor.WHITE:BossEvent.BossBarColor.YELLOW);
    }
    private void progress(ServerPlayer p,int n){
        int m=Math.clamp(n/8,0,10);
        p.displayClientMessage(Component.literal("Не отпускай приседание     "+"▰".repeat(m)+"▱".repeat(10-m)+"    "+
            ((TrustRules.HOLD-n+19)/20)+" с"),true);
    }
    private void hand(ServerPlayer p,int i)throws IOException{
        int elapsed=TrustRules.CLOCK-left;
        if(winding[i]!=0){
            if(p.containerMenu!=p.inventoryMenu||!TrustRooms.close(p,i)||disconnected||elapsed>closing){
                winding[i]=0;
                p.displayClientMessage(Component.literal(elapsed>closing?"Засов уже закрыт":"Ты отпустил ручку"),true);
            }else if(++winding[i]>TrustRules.HOLD){
                winding[i]=0;
                if(TrustRules.canFinish(elapsed,closing)&&seat(state(),i).getInt("seal")==0){
                    var next=mod.store.edit();
                    var s=next.getCompound(KEY);
                    seat(s,i).putInt("seal",2);
                    seat(s,i).putInt("tier",TrustRules.tier(elapsed));
                    saveTimer(s);
                    mod.store.commit(next);
                    p.displayClientMessage(Component.literal("Ты ушёл. До общего сигнала оставайся здесь."),true);
                    timer(p,i);
                    bell(p,.82f);
                }
            }else if(winding[i]%4==0)progress(p,winding[i]);
            return;
        }
        if(disconnected||left%20!=0||p.containerMenu instanceof TrustMenu)return;
        if(elapsed>=0 && left>0){
            float pitch=(left/20%2==0?1.27f:.98f);
            p.playNotifySound(SoundEvents.LEVER_CLICK,SoundSource.PLAYERS,left<=200?.32f:.18f,pitch);
        }
        boolean gone=seat(state(),i).getInt("seal")==2;
        int j=Math.floorMod(elapsed/20,12);
        String t=gone?"Твоё решение принято. Дождись сигнала.":
            elapsed>=closing?"Осталось дождаться сигнала.":
            elapsed<0?"Можно просто ждать. Правила на кафедре.":
            j<4?"Если оба останетесь, припасы получит каждый.":
            j<8?"Чтобы уйти, присядь у медной двери и нажми ПКМ. Держи 4 с.":
               "Позже добыча ценнее. Дверь может закрыться раньше.";
        p.displayClientMessage(Component.literal(t),true);
    }
    private void reveal()throws IOException{
        var next=mod.store.edit();
        var s=next.getCompound(KEY);
        for(int i=0;i<count();i++)if(seat(s,i).getInt("seal")==0)seat(s,i).putInt("seal",1);
        for(int i=0;i<count();i++)seat(s,i).putInt("result",
            TrustRules.outcome(seat(s,i).getInt("seal"),seat(s,i^1).getInt("seal")));
        s.putString("phase","result");
        left=TrustRules.reveal(plan);
        saveTimer(s);
        mod.store.commit(next);
        clearClocks();
        for(int i=0;i<count();i++){
            var guest=player(i);
            if(guest==null||guest.hasDisconnected())continue;
            guest.closeContainer();open(guest);
            bell(guest,1.3f);
        }
        System.out.println("FROST TRUST REVEAL");
    }
    ItemStack option(ServerPlayer viewer,int result,int i){
        if(!TrustRules.bonus(result)||viewer==null||index(viewer)<0)return ItemStack.EMPTY;
        var self=seat(state(),index(viewer));
        if(self.getInt("result")!=result)return ItemStack.EMPTY;
        return supply(self,i);
    }
    private ItemStack supply(CompoundTag self,int i){
        var item=TrustRules.supply(plan,self.getInt("result"),self.getInt("tier"),i);
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(item.id())),item.count());
    }
    private void put(CompoundTag next,int i,int pick)throws IOException{
        var self=seat(next.getCompound(KEY),i);
        if(self.getBoolean("claimed"))return;
        if(!TrustRules.accept(self.getInt("result"),pick+20))throw new IOException("Invalid trust option");
        if(pick>0){
            var record=next.getCompound("event").getCompound("players").getCompound(self.getUUID("uuid").toString());
            int slot=free(record);
            if(slot>=36||!record.contains("snapshot",Tag.TAG_COMPOUND))
                throw new IOException("No reserved guest space");
            var snapshot=record.getCompound("snapshot");
            var items=snapshot.getList("Inventory",Tag.TAG_COMPOUND);
            var item=(CompoundTag)supply(self,pick-1).save(mod.server.registryAccess());
            item.putByte("Slot",(byte)slot);
            items.add(item);
            snapshot.put("Inventory",items);
        }
        self.putBoolean("claimed",true);
        self.putInt("reward",pick);
    }
    void claim(ServerPlayer p,int pick){
        if(!inRoom(p)||!state().getString("phase").equals("result"))return;
        int i=index(p);
        var self=seat(state(),i);
        if(self.getBoolean("claimed")||!TrustRules.accept(self.getInt("result"),pick+20))return;
        try{
            var next=mod.store.edit();
            put(next,i,pick);
            saveTimer(next.getCompound(KEY));
            mod.store.commit(next);
            bell(p,1.7f);
        }catch(IOException|RuntimeException ex){mod.fail(ex);}
    }
    boolean protectedNow(){
        return playing()||shieldUntil>0&&mod.server.overworld().getGameTime()<shieldUntil;
    }
    void leave(ServerPlayer p){
        gather.leave(p);
        var bar=clocks.remove(p.getUUID());if(bar!=null)bar.removeAllPlayers();
        if(playing() && index(p)>=0){
            if(voting())disconnected=true;
            Arrays.fill(winding,0);
        }
    }
    private void saveTimer(CompoundTag s){
        s.putInt("left",left);
        s.putInt("restore",restoreLeft);
    }
    void checkpoint()throws IOException{
        if(!playing())return;
        var next=mod.store.edit();
        saveTimer(next.getCompound(KEY));
        mod.store.commit(next);
    }
    private int skip(){
        if(!mod.ready()||!playing())return 0;
        try{
            release();
            System.out.println("FROST TRUST GROUP RETURNED");
            return 1;
        }catch(Exception ex){mod.fail(ex);return 0;}
    }
    private void release()throws IOException{
        // Persist every unpaid selection and its receipt together before touching any live inventory.
        clearClocks();
        var next=mod.store.edit();
        var s=next.getCompound(KEY);
        if(s.getString("phase").equals("result")){
            for(int i=0;i<count();i++){
                var a=seat(s,i);
                if(!a.getBoolean("claimed"))put(next,i,TrustRules.bonus(a.getInt("result"))?1:0);
            }
        }
        s.putString("phase","return");
        mod.store.commit(next);
        if(arena.inLodge())arena.leaveLodge();
        // One server tick. Detached guests keep their ordinary pending-return receipt.
        for(int i=0;i<count();i++){
            var guest=player(i);
            if(guest==null||guest.hasDisconnected()||guest.isRemoved()||!guest.isAlive())continue;
            guest.closeContainer();
            if(arena.pending(guest))arena.restore(guest);
        }
        next=mod.store.edit();
        s=next.getCompound(KEY);
        s.putString("phase","done");
        shieldUntil=mod.server.overworld().getGameTime()+20L*plan.shield();
        s.putLong("shieldUntil",shieldUntil);
        mod.store.commit(next);
        plan=null;
        disconnected=false;
        Arrays.fill(winding,0);
        arena.reschedule();
        for(int i=0;i<count();i++){
            var p=player(i);
            if(p==null||p.hasDisconnected()||arena.pending(p))continue;
            bell(p,1.9f);
            p.connection.send(new ClientboundSetTitlesAnimationPacket(6,28,12));
            p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("Выберите своё направление")));
            p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("Север открыт")
                .withStyle(net.minecraft.ChatFormatting.AQUA)));
        }
        System.out.println("FROST TRUST COMPLETE");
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
            String phase=state().getString("phase");
            if(phase.equals("queue")||phase.equals("return")){release();return;}
            boolean vote=phase.equals("vote");
            boolean before=disconnected;
            disconnected=vote&&!online();
            if(disconnected){
                Arrays.fill(winding,0);
                if(mod.server.getPlayerCount()>0 && --restoreLeft<=0){
                    System.out.println("FROST TRUST GROUP TIMEOUT");
                    release();return;
                }
                if(before!=disconnected||restoreLeft%100==0)checkpoint();
            }
            for(int i=0;i<count();i++){
                var p=player(i);
                if(p==null||p.hasDisconnected()||p.isRemoved()||!p.isAlive()||!arena.pending(p))continue;
                if(!inRoom(p)){enter(p,i);continue;}
                p.getFoodData().setFoodLevel(20);
                if(vote){
                    if(before!=disconnected||mod.server.getTickCount()%5==0)timer(p,i);
                    hand(p,i);
                }else if(left%20==0 && !(p.containerMenu instanceof TrustMenu)){
                    p.displayClientMessage(Component.literal("Общий старт через "+((left+19)/20)+" с  ·  ПКМ по кафедре"),true);
                }
            }
            if(disconnected)return;
            if(--left<=0){
                if(vote)reveal();
                else release();
            }else if(left%100==0)checkpoint();
        }catch(Exception e){mod.fail(e);}
    }
}
