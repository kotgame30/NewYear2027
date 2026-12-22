package privateatlas;

import com.mojang.logging.LogUtils;
import hunternif.mc.impl.atlas.AntiqueAtlas;
import hunternif.mc.impl.atlas.item.AntiqueAtlasItems;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import privateatlas.mixin.ClientScanner;
import static privateatlas.Folio.*;
import static privateatlas.PrivateAtlas.*;
import static privateatlas.Transfers.check;

/** All authority, including debits, destruction and trail recording, runs on the logical server thread. */
@EventBusSubscriber(modid=PrivateAtlas.ID)
public final class FolioService {
    private static final Map<UUID,Session> sessions=new HashMap<>();
    // Paused navigation is transient. Every key must still match a physical book
    // in the same living player's current inventory (including the inventory cursor).
    private record Pause(ServerPlayer p,UUID id,ResourceLocation dim,Expedition trip,UUID guide,int step,int direction){}
    private static final Map<UUID,Map<UUID,Pause>> paused=new HashMap<>();
    private static Pause takePause(ServerPlayer p,UUID id){
        var books=paused.get(p.getUUID());if(books==null)return null;
        var hold=books.remove(id);
        if(books.isEmpty())paused.remove(p.getUUID());
        return hold;
    }
    private static void pause(Session s){
        if(s.volume.sheet||s.trip.map==null&&s.guide.equals(NONE)&&s.page.journal.size()==0)return;
        s.trip.interrupt();
        var hold=new Pause(s.p,s.id,s.dim,s.trip,s.guide,s.step,s.direction);
        paused.computeIfAbsent(s.p.getUUID(),k->new HashMap<>()).put(s.id,hold);
    }
    private static final int HOLD=50;
    private static final String ACTIVE="frost:last_folio";
    private static final int[] SLOTS=java.util.stream.IntStream.concat(java.util.stream.IntStream.range(0,36),java.util.stream.IntStream.of(40)).toArray();
    private static final int[][] RINGS;
    static{
        var v=new ArrayList<int[]>();
        for(int r=0;r<=4;r++)for(int z=-r;z<=r;z++)for(int x=-r;x<=r;x++)if(Math.max(Math.abs(x),Math.abs(z))==r)v.add(new int[]{x,z});
        RINGS=v.toArray(int[][]::new);
    }
    private static long nonce(){return UUID.randomUUID().getLeastSignificantBits();}
    @SubscribeEvent public static void started(net.neoforged.neoforge.event.server.ServerStartedEvent e){CampaignGate.start(e);}
    private static boolean alive(ServerPlayer p){return CampaignGate.available(p)&&p.isAlive()&&!p.isSpectator()&&!p.isRemoved()&&!p.hasDisconnected();}
    private static boolean free(ServerPlayer p){return alive(p)&&p.containerMenu==p.inventoryMenu&&p.inventoryMenu.getCarried().isEmpty();}
    static int locate(ServerPlayer p,UUID id){
        if(id.equals(NONE))return -1;
        int found=-1;
        for(int slot:SLOTS)if(id.equals(key(p.getInventory().getItem(slot)))){
            if(found>=0)return -1;
            found=slot;
        }
        return found;
    }
    private static boolean exclusive(ServerPlayer p,UUID id){
        for(var other:p.serverLevel().getServer().getPlayerList().getPlayers()){
            if(other!=p)for(int slot:SLOTS)if(id.equals(key(other.getInventory().getItem(slot))))return false;
        }
        return true;
    }
    private static int handSlot(ServerPlayer p,InteractionHand hand){
        return hand==InteractionHand.OFF_HAND?40:p.getInventory().selected;
    }
    private static FolioStore store(ServerPlayer p){return FolioStore.get(p.serverLevel().getServer());}
    private static void warn(ServerPlayer p,String s){p.displayClientMessage(Component.literal(s),true);}
    private static ItemStack bind(ServerPlayer p,int slot,FolioStore store){
        var stack=p.getInventory().getItem(slot);
        if(!store.room()||stack.getCount()!=1||tagged(stack))return stack;
        Folio v;
        if(book(stack))v=Legacy.bind(p,stack,store);
        else if(stack.is(Items.PAPER)&&stack.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA)){
            v=Legacy.sheet(p,stack);if(v==null)return stack;
            stack=new ItemStack(SHEET.get());
        }else return stack;
        if(v==null)return null;
        var id=UUID.randomUUID();identify(stack,id,v);store.put(id,v);
        p.getInventory().setItem(slot,stack);return stack;
    }
    public static boolean allowed(ServerPlayer p){
        if(!CampaignGate.available(p)){
            warn(p,"Атлас на паузе · дождись продолжения кампании");return false;
        }
        if(!free(p))return false;
        if(!store(p).writable()){
            warn(p,"Сохранение Атласа несовместимо · нужна резервная копия");return false;
        }
        return true;
    }
    public static boolean allowBlank(ServerPlayer p,InteractionHand hand){
        if(!allowed(p))return false;
        if(!store(p).room()){warn(p,"Хранилище мира заполнено · пустая книга сохранена");return false;}
        // The native item otherwise inserts the result or drops it on the ground. Keep
        // the opening copy in its original hand and make room *before* allocating an ID.
        var blank=p.getItemInHand(hand);
        if(blank.getCount()>1){
            int rest=p.getInventory().getFreeSlot();
            if(rest<0){warn(p,"Освободи одно место для остальных книг");return false;}
            p.getInventory().setItem(rest,blank.split(blank.getCount()-1));
        }
        return true;
    }
    /** A number allocated today is never evidence of ownership of a 0.7.x client folder.
     * Identify before the native use() inserts or drops the result of a stack of blanks. */
    public static ItemStack fresh(ServerPlayer p,int number){
        var stack=AntiqueAtlasItems.getAtlasFromId(number);
        var book=new Folio(false,"Полевой атлас");
        var id=UUID.randomUUID();identify(stack,id,book);store(p).put(id,book);
        return stack;
    }
    public static void open(ServerPlayer p,InteractionHand hand){
        if(!allowed(p))return;
        int slot=handSlot(p,hand);
        var ledger=store(p);
        if(!ledger.room()&&!tagged(p.getItemInHand(hand))){warn(p,"Хранилище мира заполнено · старая книга сохранена");return;}
        var stack=bind(p,slot,ledger);if(stack==null)return;
        var id=key(stack);
        Folio volume=ledger.volumes.get(id);
        if(volume==null||volume.sheet!=sheet(stack)||locate(p,id)!=slot||!exclusive(p,id)){
            warn(p,"Страницы недоступны. Проверь книгу и сохранение мира");return;
        }
        p.inventoryMenu.broadcastChanges();
        var s=activate(p,ledger,id,volume);
        if(p.tickCount-s.lastOpen<3)return;
        s.lastOpen=p.tickCount;
        s.hand=hand;s.slot=slot;s.view=nonce();s.cancelPending();s.fire=-1;
        if(!s.writing()&&!volume.sheet)s.journal();
        if(s.writing()){
            s.trip.tick(p,true);
            if(s.trip.surface(p)){
                s.survey(12);s.sight.observe(p,s.page.streets,true);
            }
            s.changed();s.journal();
        }
        s.flushLand();
        s.live(false);
        var t=new CompoundTag();t.putLong("view",s.view);t.putInt("slot",slot);
        s.send("open",t);
    }
    public static void gone(ItemEntity entity){
        var stack=entity.getItem();
        if(entity.level().isClientSide()||!carrier(stack)||entity.getServer()==null)return;
        UUID id=key(stack);if(id.equals(NONE))return;
        for(var p:entity.getServer().getPlayerList().getPlayers())if(locate(p,id)>=0)return;
        FolioStore.get(entity.getServer()).remove(id);
    }
    private static Session activate(ServerPlayer p,FolioStore ledger,UUID id,Folio v){
        var old=sessions.get(p.getUUID());var dim=p.level().dimension().location();
        if(old!=null&&old.p==p&&old.id.equals(id)&&old.volume==v&&old.dim.equals(dim))return old;
        var hold=takePause(p,id);
        if(old!=null){
            if(old.p==p&&old.dim.equals(dim)&&old.possessed())pause(old);
            old.revoke();
        }
        var s=new Session(p,ledger,id,v);sessions.put(p.getUUID(),s);
        if(hold!=null&&hold.p==p&&hold.dim.equals(dim)&&!v.sheet){
            if(hold.trip.page==s.page)s.trip=hold.trip;
            var route=s.page.routes.get(hold.guide);
            if(s.page.pins.containsKey(hold.guide)||route!=null&&!route.done()&&hold.step>=0&&(route.exact()||hold.step<route.total())){
                s.guide=hold.guide;s.step=hold.step;s.direction=hold.direction;
                if(route!=null&&route.exact()){
                    s.navigator.begin(route,s.direction<0,s.step);
                    s.navigator.cursor=Math.clamp(s.step,0,s.navigator.leg.last());
                }
            }
        }
        if(!v.sheet)p.getPersistentData().putUUID(ACTIVE,id);
        s.begin();return s;
    }
    @SubscribeEvent public static void exit(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p){sessions.remove(p.getUUID());paused.remove(p.getUUID());}
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent e){sessions.clear();paused.clear();}
    // A brief move between inventory slots must not erase the expedition. Never authorise a
    // request from the cursor. Only keep navigation while the same stack is actually held.
    private static boolean onCursor(ServerPlayer p,UUID id){
        return !id.equals(NONE)&&id.equals(key(p.containerMenu.getCarried()))&&exclusive(p,id);
    }
    public static void walked(ServerPlayer p){
        if(!p.serverLevel().getServer().isSameThread())return;
        var s=sessions.get(p.getUUID());
        if(s!=null&&s.p==p&&s.writing()&&s.trip.follows(p)&&s.possessed()){
            s.trip.walked(p);s.changed();
        }
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        var held=paused.get(p.getUUID());
        if(held!=null){
            if(!alive(p))held.clear();
            else held.values().removeIf(t->p!=t.p||!t.dim.equals(p.level().dimension().location())
                ||(locate(p,t.id)<0&&!onCursor(p,t.id))||!exclusive(p,t.id));
            if(held.isEmpty())paused.remove(p.getUUID());
        }
        var s=sessions.get(p.getUUID());
        if(s!=null&&s.volume.sheet&&s.view==0&&s.guide.equals(NONE)&&p.tickCount-s.lastOpen>=5&&p.tickCount>=s.hintEnd){
            s.revoke();sessions.remove(p.getUUID());s=null;
        }
        if(s!=null&&!s.possessed()){
            if(s.p==p&&alive(p)&&s.dim.equals(p.level().dimension().location())&&
                s.ledger.volumes.get(s.id)==s.volume&&onCursor(p,s.id))pause(s);
            s.revoke();sessions.remove(p.getUUID());s=null;
        }
        if(!alive(p))return;
        var ledger=store(p);
        if(!ledger.writable())return;
        // Old books may depend on staged files. Only bind those on a deliberate use.
        if(p.tickCount%10==1&&free(p))for(int slot:SLOTS)
            if(p.getInventory().getItem(slot).is(Items.PAPER))bind(p,slot,ledger);
        if(s==null){
            if(!p.containerMenu.getCarried().isEmpty())return;
            UUID id=id(p.getPersistentData(),ACTIVE);
            if(locate(p,id)<0){
                var hand=p.getMainHandItem();
                if(!book(hand))hand=p.getOffhandItem();
                id=book(hand)?key(hand):NONE;
                if(id.equals(NONE)){
                    // One unambiguous, already identified field book can be surveyed in
                    // a free slot after pickup. Do not choose among different owners' books.
                    if(p.tickCount%10!=1)return;
                    for(int slot:SLOTS){
                        var item=p.getInventory().getItem(slot);
                        if(!book(item))continue;
                        var book=ledger.volumes.get(key(item));
                        if(book==null||book.archive||book.sheet)continue;
                        if(!id.equals(NONE))return;
                        id=key(item);
                    }
                    if(id.equals(NONE))return;
                }
            }
            var v=ledger.volumes.get(id);
            if(v==null||v.sheet||locate(p,id)<0||!exclusive(p,id))return;
            p.inventoryMenu.broadcastChanges();
            s=activate(p,ledger,id,v);
        }
        s.tick();
    }
    public static void handle(ServerPlayer p,FolioNet.Request m){
        var s=sessions.get(p.getUUID());
        if(s==null||s.p!=p||m.session()!=s.session||m.seq()<=s.seq||m.data()==null||s.view==0
            ||m.data().getLong("view")!=s.view||!s.canAct())return;
        s.seq=m.seq();
        if(++s.commands>8){if(s.commands==9)s.fail("Слишком быстро. Повтори действие");return;}
        try{s.action(m.op(),m.data());}
        catch(Transfers.Refusal ex){s.fail(ex.getMessage());}
        catch(IllegalArgumentException|IndexOutOfBoundsException ex){s.fail("Проверь данные страницы");}
    }
    private record Pending(long nonce,int end,UUID dest,int slot,Folio target,int rev,Folio result,boolean replace){}
    private static final class Session {
        final ServerPlayer p;final FolioStore ledger;final UUID id;final Folio volume;final ResourceLocation dim;
        final Page page;final long session=nonce();Expedition trip;
        final Guide navigator=new Guide();
        final Streets.Sight sight=new Streets.Sight();
        Route improvised;
        boolean historyChanged;
        void changed(){
            if(page.journal.consumeDirty()){historyChanged=true;ledger.setDirty();}
            if(trip.changed()||page.streets.changed())ledger.setDirty();
        }
        void journal(){
            if(!volume.sheet){send("journey",page.journal.tag());historyChanged=false;}
        }
        long seq,view;int slot=-1,commands,fire=-1,heartbeat,lastPreview=-100,lastOpen=-100;
        int scan,refresh;long center=Long.MIN_VALUE;
        InteractionHand hand;
        final ArrayDeque<Long> queue=new ArrayDeque<>();
        final ArrayDeque<UUID> plans=new ArrayDeque<>();
        final LinkedHashMap<Long,Terrain> changed=new LinkedHashMap<>();
        Pending pending;
        final ArrayDeque<Survey> proofPlans=new ArrayDeque<>();
        UUID guide=NONE;int step,direction;
        Session(ServerPlayer p,FolioStore ledger,UUID id,Folio v){
            this.p=p;this.ledger=ledger;this.id=id;this.volume=v;
            dim=p.level().dimension().location();
            // A sheet never learns the terrain or dimensions of a recipient.
            page=v.sheet?v.pages.getOrDefault(dim,new Page()):v.page(dim);
            trip=new Expedition(page);
        }
        boolean writing(){return !volume.sheet&&!volume.archive;}
        boolean possessed(){
            if(!alive(p)||!p.level().dimension().location().equals(dim)||ledger.volumes.get(id)!=volume)return false;
            int at=locate(p,id);return at>=0&&sheet(p.getInventory().getItem(at))==volume.sheet&&exclusive(p,id);
        }
        boolean canAct(){
            return view!=0&&free(p)&&hand!=null&&handSlot(p,hand)==slot&&id.equals(key(p.getItemInHand(hand)))&&possessed();
        }
        void send(String op,CompoundTag t){FolioNet.send(p,session,op,t);}
        void msg(String op,String text){var t=new CompoundTag();t.putString("text",text);send(op,t);}
        void fail(String text){msg("error",text);}
        void cancelPending(){pending=null;proofPlans.clear();}
        void close(){view=0;fire=-1;cancelPending();hand=null;slot=-1;send("close",new CompoundTag());}
        void revoke(){if(!p.hasDisconnected())send("revoke",new CompoundTag());}
        void begin(){
            var t=ref(id);t.putString("dim",dim.toString());t.putString("name",volume.name);
            t.putBoolean("sheet",volume.sheet);t.putBoolean("archive",volume.archive);
            t.putBoolean("away",volume.sheet&&!volume.pages.containsKey(dim));
            send("begin",t);index();
            // The very first batch should show the reader's surroundings even if they were
            // surveyed most recently. This only reorders already authorised data in this dimension.
            if(page.land.size()>512){
                var pos=p.chunkPosition();
                for(int z=pos.z-9;z<=pos.z+9;z++)for(int x=pos.x-9;x<=pos.x+9;x++){
                    long k=ChunkPos.asLong(x,z);var cell=page.land.get(k);
                    if(cell!=null)changed.put(k,cell);
                }
                for(long k:page.land.keySet())if(Math.abs(ChunkPos.getX(k)-pos.x)>9||Math.abs(ChunkPos.getZ(k)-pos.z)>9)queue.addLast(k);
            }else queue.addAll(page.land.keySet());
            plans.addAll(page.plans.keySet());
            if(trip.map!=null)live(true);
            if(!page.streets.isEmpty())send("streets",page.streets.tag());
            focus();
        }
        void index(){
            var t=page.index(true,true);t.putString("name",volume.name);t.putBoolean("archive",volume.archive);send("index",t);
            for(var path:page.routes.values())send("routePage",path.tag(true));
        }
        void cover(){
            var t=new CompoundTag();t.putString("name",volume.name);t.putBoolean("archive",volume.archive);send("cover",t);
        }
        void live(boolean full){if(full||trip.changed())send("live",trip.send(full));}
        void tick(){
            commands=0;
            if(view!=0&&!canAct())close();
            if(pending!=null&&pending.end<p.tickCount)cancelPending();
            if(!proofPlans.isEmpty()&&canAct())sendProof();
            if(fire>=0&&(p.tickCount-heartbeat>10||p.hurtTime>0)){fire=-1;fail("Уничтожение прервано");}
            if(writing()){
                trip.tick(p,false);
                if(p.tickCount%4==0&&trip.surface(p))sight.observe(p,page.streets,false);
                if(p.tickCount%6==0&&trip.surface(p))survey(6);
                changed();live(false);
                if(view!=0&&historyChanged&&p.tickCount%20==0)journal();
            }
            if(!guide.equals(NONE)&&(navigator.leg!=null||p.tickCount%4==0))advance();
            flushLand();
        }
        void survey(int budget){
            var level=p.serverLevel();var cp=p.chunkPosition();
            if(center!=cp.toLong()){scan=0;center=cp.toLong();}
            boolean heights=level.dimension().equals(Level.OVERWORLD);
            var detector=((ClientScanner)AntiqueAtlas.worldScanner).frost$detector(level.dimension());
            if(detector==null)return;
            // Only already present chunks, ordered from the current position. Never read world or POI overlays.
            boolean revisit=p.tickCount%60==0;
            int attempts=0;
            while(budget>0&&attempts++<RINGS.length){
                var d=RINGS[(scan++%RINGS.length)];int x=cp.x+d[0],z=cp.z+d[1];
                long key=ChunkPos.asLong(x,z);var previous=page.land.get(key);
                boolean rescan=revisit&&refresh%RINGS.length==Math.floorMod(scan-1,RINGS.length);
                if(previous!=null&&(!heights||previous.height()!=NO_HEIGHT)&&!rescan)continue;
                if(previous==null&&page.land.size()>=TILES)continue;
                var chunk=level.getChunkSource().getChunkNow(x,z);
                if(chunk==null||!level.getWorldBorder().isWithinBounds(chunk.getPos()))continue;
                budget--;
                var tile=detector.getBiomeID(level,chunk);
                if(tile==null)continue;
                long h=heights?ReliefField.measure(chunk):NO_HEIGHT;
                var cell=new Terrain(tile,h);
                if(!cell.equals(previous)){
                    page.land.put(key,cell);changed.put(key,cell);ledger.setDirty();
                }
            }
            if(revisit)refresh++;
            scan%=RINGS.length;refresh%=RINGS.length;
        }
        void flushLand(){
            if(page.streets.changed())send("streets",page.streets.patch());
            int bytes=0;
            while(!plans.isEmpty()&&bytes<16000){
                var plan=page.plans.get(plans.removeFirst());
                if(plan!=null){
                    send("plan",plan.tag());
                    bytes+=plan.cells.size()*9+plan.notes.size()*800+plan.links.size()*16;
                }
            }
            while(changed.size()<512&&!queue.isEmpty()){
                var key=queue.removeFirst();changed.put(key,page.land.get(key));
            }
            if(!changed.isEmpty()){
                var t=ground(changed);t.putInt("left",queue.size());send("land",t);changed.clear();
            }
        }
        void focus(){
            var t=ref(guide);t.putInt("step",step);t.putInt("dir",direction);send("focus",t);
        }
        void clearGuide(){
            guide=NONE;step=direction=0;improvised=null;navigator.leg=null;focus();
        }
        void guide(UUID key,boolean reverse,int start){
            var r=improvised!=null&&key.equals(improvised.id())?improvised:page.routes.get(key);
            check(page.pins.containsKey(key)||r!=null&&!r.done(),"Цель уже недоступна");
            if(improvised!=r)improvised=null;
            cautionAt=-1;guide=key;direction=reverse&&r!=null&&!r.sealed()?-1:1;
            navigator.leg=null;step=direction<0?r.total()-1:0;
            if(r!=null&&r.exact()){
                navigator.begin(r,reverse,start);step=navigator.cursor;
            }
            trip.stopReturn();live(false);focus();
        }
        void goBack(CompoundTag t){
            var j=page.journal;
            check(j.size()>=2,"Пройди несколько шагов с книгой");
            int at=j.entry();
            if(t.contains("serial")){
                long n=t.getLong("serial");
                check(n>=j.first()&&n<j.end(),"Обнови запись пути");at=(int)(n-j.first());
            }
            check(at<j.size()-1&&!j.trail().point(at).equals(j.last()),"Ты уже здесь");
            var path=j.wayBack(at);
            boolean reverse=path.size()<2;
            if(reverse)path=j.trail().slice(at,j.size()-1);
            check(path.size()>=2,"Ты уже здесь");
            improvised=Route.recorded(UUID.randomUUID(),"Возвращение","",path,-1);
            send("return",improvised.tag(true));guide(improvised.id(),reverse,-1);
        }
        int hintEnd;
        int cautionAt=-1;
        void hint(Trail.Sign sign){
            hintEnd=p.tickCount+105;
            var t=new CompoundTag();t.putInt("kind",sign.type());t.putString("text",sign.caption());send("advice",t);
        }
        void advance(){
            var pin=page.pins.get(guide);
            if(pin!=null){
                if(Math.hypot(pin.x()+0.5-p.getX(),pin.z()+0.5-p.getZ())<=3){clearGuide();hint(new Trail.Sign(0,"Цель рядом"));}
                return;
            }
            var r=improvised!=null?improvised:page.routes.get(guide);
            if(r==null||r.done()){clearGuide();return;}
            if(r.exact()){
                if(r.sealed()&&(fire>=0||pending!=null))return;
                if(improvised!=null&&navigator.cursor!=cautionAt){
                    int edge=direction>0?navigator.cursor:navigator.cursor+1;
                    if(edge<navigator.leg.size()){
                        var s=navigator.leg.steps.get(edge);
                        if(s.uncertain()&&(edge==0||navigator.leg.steps.get(edge-1).edge()!=s.edge())){
                            cautionAt=navigator.cursor;
                            hint(new Trail.Sign(2,s.edge()==Trail.DROP?"Высокий уступ. Может понадобиться подъём":
                                s.edge()==Trail.BREAK?"Проход не записан. Дальше виден прежний след":
                                Trail.warning(s.edge())+" · проверь обратный путь"));
                        }
                    }
                }
                var move=navigator.advance(p);
                if(!move.moved())return;
                if(move.sign()!=null)hint(move.sign());
                if(move.done()){
                    if(r.sealed()){
                        r=r.advance();page.routes.put(guide,r);touch();send("clue",r.tag(true));
                        if(!r.done()){
                            navigator.begin(r,false,0);
                            if(navigator.leg.size()>1)navigator.cursor=1;
                            step=navigator.cursor;focus();return;
                        }
                    }
                    clearGuide();if(move.sign()==null)hint(new Trail.Sign(6,"Путь пройден"));return;
                }
                step=navigator.cursor;focus();return;
            }
            var stop=r.sealed()?r.visible():r.points().get(step);
            if(!stop.reached(p.getBlockX(),p.getBlockZ()))return;
            if(r.sealed()){
                if(fire>=0||pending!=null)return;
                r=r.advance();page.routes.put(guide,r);touch();send("clue",r.tag(true));
                if(!r.done()){warn(p,"Открыта следующая печать");focus();return;}
            }else{
                step+=direction;
                if(step>=0&&step<r.total()){warn(p,"Следующая точка");focus();return;}
            }
            clearGuide();warn(p,"Конец маршрута");
        }
        void touch(){volume.revision++;ledger.setDirty();cancelPending();}
        void action(String op,CompoundTag t){
            var key=id(t,"id");
            switch(op){
                case "close" -> close();
                case "cancel" -> cancelPending();
                case "guide" -> {guide(key,t.getBoolean("reverse"),t.contains("start")?t.getInt("start"):-1);msg("ok","Направление выбрано");}
                case "adjust" -> {
                    var r=improvised!=null?improvised:page.routes.get(guide);
                    check(r!=null&&r.exact()&&guide.equals(key),"Выбери прохождение");
                    navigator.adjust(t.getInt("delta"),r.sealed());step=navigator.cursor;focus();
                }
                case "stop" -> {clearGuide();msg("ok","Ведение остановлено");}
                case "merge" -> propose(t,key);
                case "confirm" -> commit(t);
                case "burn" -> {
                    check(p.hurtTime==0,"Подожди после удара");
                    cancelPending();heartbeat=fire=p.tickCount;send("burn",new CompoundTag());
                }
                case "holding" -> {if(fire>=0)heartbeat=p.tickCount;}
                case "letgo" -> fire=-1;
                case "finish" -> {
                    check(fire>=0&&p.hurtTime==0&&p.tickCount-heartbeat<=10,"Удержание прервано");
                    if(p.tickCount-fire>=HOLD)consume("Носитель уничтожен");
                    else send("hold",new CompoundTag());
                }
                default -> {
                    check(!volume.sheet,"Лист доступен только для чтения");
                    edit(op,t,key);
                }
            }
        }
        void edit(String op,CompoundTag t,UUID key){
            switch(op){
                case "rename" -> {
                    var name=t.getString("name").strip();
                    check(name(name)&&name.length()<=40,"Название от 1 до 40 букв");
                    volume.name=name;identify(p.getItemInHand(hand),id,volume);touch();cover();msg("ok","Книга подписана");
                }
                case "survey" -> {
                    volume.archive=!volume.archive;touch();cover();
                    if(volume.archive){trip.automatic=false;trip.manual=false;trip.stopReturn();live(true);}
                    msg("ok",volume.archive?"Разведка приостановлена":"Книга собирает разведку");
                }
                case "pin" -> {
                    var pin=Pin.read(t);
                    check(pin.plan().equals(NONE)||page.plans.containsKey(pin.plan()),"Выбери доступный план");
                    if(t.getBoolean("new")){
                        check(page.pins.size()<PINS,"В журнале уже "+PINS+" меток");
                        pin=pin.identity(UUID.randomUUID(),pin.plan());
                    }else check(page.pins.containsKey(pin.id()),"Метка уже удалена");
                    page.pins.put(pin.id(),pin);touch();send("pinned",pin.tag());
                }
                case "capture" -> {
                    boolean fresh=t.getBoolean("new");
                    Route r;
                    if(fresh){
                        check(page.routes.size()<ROUTES,"В книге уже "+ROUTES+" пути");
                        var path=page.journal.snapshot(t).edit(t,false);
                        r=Route.recorded(UUID.randomUUID(),t.getString("title").strip(),t.getString("about").strip(),path,-1);
                    }else{
                        var original=page.routes.get(key);
                        check(original!=null&&original.exact()&&!original.sealed(),"Открой свой путь заново");
                        r=original.redact(key,t,false);
                        if(guide.equals(key))clearGuide();
                    }
                    page.routes.put(r.id(),r);touch();send("routed",r.tag(true));
                }
                case "travelNote" -> {
                    check(writing(),"Книга на паузе");
                    page.journal.note(t.getLong("serial"),t.getBoolean("remove")?null:
                        new Trail.Sign(t.getInt("kind"),t.getString("text").strip()));
                    touch();journal();msg("inscribed","Отметка в пути");
                }
                case "return" -> {goBack(t);msg("ok","Веду по известному пути");}
                case "route" -> {
                    require(!t.contains("trail"));
                    var r=Route.read(t,false);require(!r.sealed());
                    if(t.getBoolean("new")){
                        check(page.routes.size()<ROUTES,"В книге уже "+ROUTES+" пути");
                        r=r.key(UUID.randomUUID());
                    }else check(page.routes.containsKey(key)&&!page.routes.get(key).sealed(),"Нельзя переписать печать");
                    if(guide.equals(key))clearGuide();
                    page.routes.put(r.id(),r);touch();send("routed",r.tag(true));
                }
                case "erase" -> {
                    boolean removed=switch(t.getString("kind")){
                        case "pin" -> page.pins.remove(key)!=null;
                        case "route" -> page.routes.remove(key)!=null;
                        case "plan" -> {
                            if(page.plans.remove(key)==null)yield false;
                            trip.deleted(key);
                            page.pins.replaceAll((k,pin)->pin.plan().equals(key)?pin.identity(k,NONE):pin);
                            yield true;
                        }
                        default -> false;
                    };
                    check(removed,"Запись уже удалена");
                    if(guide.equals(key))clearGuide();
                    touch();
                    var result=ref(key);result.putString("kind",t.getString("kind"));
                    result.putString("text","Запись удалена");send("erased",result);
                }
                case "manual" -> {
                    check(writing(),"Включи разведку в книге");
                    trip.manual(p,t.getBoolean("on"));trip.tick(p,true);live(false);
                }
                case "back" -> {
                    check(writing()&&trip.active(),"Нужен живой след");
                    trip.toggle();if(trip.back)clearGuide();live(false);
                }
                case "savePlan" -> {
                    check(trip.map!=null&&!trip.map.cells.isEmpty(),"Осмотрись рядом с проходом");
                    check(page.plans.size()<PLANS,"В книге нет свободных страниц");
                    var copy=trip.map.copy(UUID.randomUUID());copy.impression=true;copy.title="Оттиск "+(page.plans.size()+1);
                    page.plans.put(copy.id,copy);touch();send("plan",copy.tag());send("saved",ref(copy.id));
                }
                case "annotate" -> {
                    var plan=page.plans.get(key);var at=BlockPos.of(t.getLong("at"));
                    check(plan!=null&&plan.cells.containsKey(at),"Выбери разведанный участок плана");
                    var ink=Ink.read(t);
                    if(ink.empty())plan.notes.remove(at);
                    else{
                        check(plan.notes.containsKey(at)||plan.notes.size()<Survey.NOTES,"Нет места для новой записи");
                        plan.notes.put(at,ink);
                    }
                    touch();send("plan",plan.tag());msg("noted",ink.empty()?"Запись удалена":"Запись сохранена");
                }
                case "titlePlan" -> {
                    var plan=page.plans.get(key);check(plan!=null&&name(t.getString("title")),"Дай плану название");
                    plan.title=t.getString("title");touch();send("plan",plan.tag());msg("ok","План подписан");
                }
                case "print" -> preview(t);
                default -> fail("Неизвестное действие");
            }
        }
        void throttle(){
            check(p.tickCount-lastPreview>=4,"Погоди, страница ещё сохнет");
            lastPreview=p.tickCount;cancelPending();
        }
        void preview(CompoundTag t){
            throttle();var result=Transfers.print(page,dim,t);
            var pending=new Pending(nonce(),p.tickCount+2400,NONE,-1,null,0,result,false);
            this.pending=pending;
            var summary=result.page(dim).index(true);summary.putLong("request",seq);summary.putLong("nonce",pending.nonce);summary.putString("name",result.name);
            send("proof",summary);
            var sub=result.page(dim);
            if(!sub.land.isEmpty())send("proofLand",ground(sub.land));
            if(!sub.streets.isEmpty())send("proofStreets",sub.streets.tag());
            proofPlans.addAll(sub.plans.values());
            sendProof();
        }
        // At most one large drawing per step, and only while the same book remains in this hand.
        void sendProof(){
            if(pending==null)return;
            if(!proofPlans.isEmpty())send("proofPlan",proofPlans.removeFirst().tag());
            if(proofPlans.isEmpty()){
                var ready=new CompoundTag();ready.putLong("nonce",pending.nonce);send("ready",ready);
            }
        }
        void propose(CompoundTag t,UUID dest){
            throttle();
            boolean fresh=dest.equals(NONE);
            int target=fresh?t.getInt("slot"):locate(p,dest);
            check(!dest.equals(id)&&(target>=0&&target<36||target==40),"Выбери другую книгу в инвентаре");
            var item=p.getInventory().getItem(target);
            if(fresh){
                check(t.contains("slot",Tag.TAG_INT)&&blank(item),"Нужен пустой атлас");
                check(item.getCount()==1||volume.sheet||p.getInventory().getFreeSlot()>=0,
                    "Освободи одно место для остальных книг");
                check(ledger.room(),"Хранилище мира заполнено");
            }else check(book(item)&&exclusive(p,dest),"Эта книга недоступна");
            Folio other=fresh?new Folio(false,"Полевой атлас"):ledger.volumes.get(dest);
            check(other!=null&&!other.sheet,"Эта книга недоступна");
            boolean replace=!volume.sheet&&t.getBoolean("replace");
            check(!volume.empty()&&(!volume.sheet||volume.pages.containsKey(dim)),"Открой лист в его измерении");
            var merge=Transfers.merge(other,volume,replace);
            var result=merge.volume();
            String name=t.getString("name").strip();
            if(replace){
                check(name(name)&&name.length()<=40,"Назови архив");
                result.name=name;result.archive=true;
            }
            pending=new Pending(nonce(),p.tickCount+1200,dest,target,other,other.revision,result,replace);
            var summary=merge.report().tag();
            summary.putLong("request",seq);summary.putLong("nonce",pending.nonce);summary.putBoolean("replace",replace);
            summary.putBoolean("empty",other.empty());summary.putString("name",result.name);
            summary.putString("to",other.name);summary.putInt("before",other.tiles());send("summary",summary);
        }
        void commit(CompoundTag t){
            check(proofPlans.isEmpty(),"Дождись всех чертежей");
            Pending a=pending;cancelPending();
            check(a!=null&&a.nonce==t.getLong("nonce")&&a.end>=p.tickCount,"Открой предпросмотр заново");
            if(a.target==null){
                check(ledger.room(),"Хранилище мира заполнено");
                var paper=SheetPaper.find(p);check(!paper.isEmpty(),"Нужна обычная бумага");
                var printed=new ItemStack(SHEET.get());var newId=UUID.randomUUID();
                identify(printed,newId,a.result);
                int free=p.getInventory().getFreeSlot();
                if(free<0&&paper.getCount()==1)for(int slot:SLOTS)if(p.getInventory().getItem(slot)==paper){free=slot;break;}
                check(free>=0,"Освободи одно место для листа");
                // No asynchronous work past this point. Slot and consumable have just been checked.
                paper.shrink(1);ledger.put(newId,a.result);p.getInventory().setItem(free,printed);
                p.inventoryMenu.broadcastChanges();msg("printed","Готовый лист в инвентаре");return;
            }
            var target=p.getInventory().getItem(a.slot);
            UUID dest=a.dest;
            int rest=-1;ItemStack unused=ItemStack.EMPTY;
            if(dest.equals(NONE)){
                check(blank(target)&&ledger.room(),"Пустая книга недоступна");
                if(target.getCount()>1){
                    rest=p.getInventory().getFreeSlot();
                    if(rest<0&&volume.sheet)rest=slot;
                    check(rest>=0,"Освободи одно место для остальных книг");
                    unused=target.copyWithCount(target.getCount()-1);
                }
                dest=UUID.randomUUID();
                target=AntiqueAtlasItems.getAtlasFromId(AntiqueAtlas.getAtlasIdData(p.level()).getNextAtlasId());
            }else{
                check(locate(p,dest)==a.slot&&ledger.volumes.get(dest)==a.target&&a.target.revision==a.rev&&exclusive(p,dest),
                    "Книга изменилась. Выбери её снова");
                check(book(target),"Книга недоступна");
            }
            identify(target,dest,a.result);ledger.put(dest,a.result);p.getInventory().setItem(a.slot,target);
            if(rest>=0&&rest!=slot)p.getInventory().setItem(rest,unused);
            takePause(p,dest);
            if(volume.sheet){
                consume("Лист вклеен в «"+a.result.name+"»",rest==slot?unused:ItemStack.EMPTY);
                activate(p,ledger,dest,a.result);
            }else{
                p.inventoryMenu.broadcastChanges();
                msg("merged",a.replace?"Архив обновлён. Разведка в нём выключена":"Вторая книга дополнена");
            }
        }
        void consume(String message){consume(message,ItemStack.EMPTY);}
        void consume(String message,ItemStack remainder){
            ledger.remove(id);sessions.remove(p.getUUID());revoke();
            p.setItemInHand(hand,remainder);p.inventoryMenu.broadcastChanges();warn(p,message);
        }
    }
    private FolioService(){}
}
