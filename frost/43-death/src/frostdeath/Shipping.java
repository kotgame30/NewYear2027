package frostdeath;

import java.io.IOException;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.resources.ResourceLocation;
import static frostdeath.Contraband.*;

/** An active route is a right in the original journal. No transferable item, menu or entity owns the goods. */
final class Shipping {
    interface Training {
        void record(Lot lot,UUID victor,Rates rates);
        boolean loanOnly();
    }
    final Service game;
    final Ledger store;
    final JourneyClock clock;
    final Garage garage;
    final Exchange desk;
    final Stand menus;
    final Workshop workshop;
    long placement;
    final GarageCues.Queue actor;
    final ShopFloor floor;
    final Chatter speech;
    final GarageDirection.Session direction;
    final GarageMove move;
    final Rules rules;
    final ParcelPage parcels;
    final StrapIndex straps=new StrapIndex(this);
    final RoadNotes notes=new RoadNotes(this);
    boolean enabled;
    Partner partner;
    Site site;
    private static final ResourceLocation WEIGHT=ResourceLocation.fromNamespaceAndPath("frostdeath","load");
    private final Map<UUID,List<Integer>> seen=new HashMap<>();
    private final Map<UUID,BlockPos> last=new HashMap<>();
    Shipping(Service game) throws IOException {
        this.game=game;
        rules=game.rates.route;
        store=game.ledger;
        clock=new JourneyClock(game.server);
        garage=new Garage(game,this);
        desk=new Exchange(this);
        menus=new Stand(this);
        parcels=new ParcelPage(this);
        workshop=new Workshop(this);
        speech=new Chatter(this);
        direction=new GarageDirection.Session(this);
        floor=new ShopFloor(this);
        actor=new GarageCues.Queue(this);
        move=new GarageMove(this);
        if(Campaign.DEMO){
            if(!game.server.isDedicatedServer()||!"127.0.0.1".equals(game.server.getLocalIp()))
                throw new IOException("This counter requires the dedicated local copy on 127.0.0.1");
            // No mock receipt issuer or accelerated clock is linked into the normal jar.
            try{
                register((Partner)Class.forName("frostdeath.YardPartner").getDeclaredConstructor(Shipping.class).newInstance(this));
            }catch(ReflectiveOperationException ex){throw new IOException("Install the isolated counter adapter on the range only",ex);}
        }
    }
    Desk register(Partner target){
        var spot=Objects.requireNonNull(target.site());
        if(!spot.dimension().equals(game.server.overworld().dimension().location()))
            throw new IllegalArgumentException("Only the primary survival world can host the desk");
        if(enabled&&(partner!=target||!spot.equals(site)))throw new IllegalStateException("Reception already registered");
        site=spot;partner=target;enabled=true;
        return desk;
    }
    boolean desk(BlockPos pos){return enabled&&site.desk().equals(pos);}
    boolean here(ServerPlayer p){return garage.access(p).available();}
    List<Lot> bags(UUID player){
        return store.all().stream().filter(l->Dispatch.sameCourier(l,player))
            .sorted(Comparator.comparingLong(Dispatch::until).thenComparing(l->l.id)).toList();
    }
    Lot bag(UUID who){var list=bags(who);return list.isEmpty()?null:list.getFirst();}
    void note(UUID who,String msg){
        if(who==null)return;
        var p=game.server.getPlayerList().getPlayer(who);
        if(p!=null&&Campaign.present(p))p.sendSystemMessage(Component.literal(msg));
    }
    private void guide(UUID who,Lot l,String msg){
        if(who==null)return;
        var p=game.server.getPlayerList().getPlayer(who);
        if(p!=null){game.follow(p,l.id);note(who,msg);}
    }
    void intake(ServerPlayer p,Lot fresh,Incident cause){
        TrailLog.death(p,fresh,cause);
        long now=clock.now();
        var victim=p.getUUID();UUID winner=cause.victor();
        List<Lot> updates=new ArrayList<>();
        Set<BlockPos> reserved=new HashSet<>();
        if(!fresh.empty()){
            if(enabled&&garage.online()){
                int fraction=Pursuit.factor(store,winner,victim,now,rules);
                Dispatch.begin(fresh,game.rates,winner,now,fraction);
                if(p instanceof Training actor)actor.record(fresh,winner,game.rates);
            }
            updates.add(fresh);
            reserved.add(fresh.place);
        }
        // Keep the first minute and original expiry. The killer inherits only an unfinished priority.
        // Each travelling bag falls with its seal intact, even on a PvE death.
        if(enabled)for(var original:store.all()){
            if(!Dispatch.active(original)||!Dispatch.holder(original,victim))continue;
            var l=store.edit(original);
            if(Dispatch.pending(original)){
                // Final payout has priority. On a definitive refusal reconstruct this fall exactly once.
                if(!l.policy.contains("pending_fall")){
                    var fall=new net.minecraft.nbt.CompoundTag();
                    fall.putUUID("death",fresh.id);
                    if(winner!=null)fall.putUUID("killer",winner);
                    boolean destroyed=p.getY()<p.level().getMinBuildHeight()||p.isInLava();
                    fall.putBoolean("destroyed",destroyed);
                    if(!destroyed){
                        var spot=game.sites.beside(p,reserved);
                        reserved.add(spot);fall.putLong("place",spot.asLong());
                    }
                    l.policy.put("pending_fall",fall);updates.add(l);
                }
                continue;
            }
            if(now>=Dispatch.until(l)){
                Dispatch.release(l,now,"timeout",!Satchel.choosing(l));
            }else if(Dispatch.hauled(l)){
                boolean voided=p.getY()<p.level().getMinBuildHeight()||p.isInLava();
                if(voided)Dispatch.release(l,now,"destroyed",true);
                else{
                    l.place=fresh.empty()&&reserved.isEmpty()?fresh.place:game.sites.beside(p,reserved);
                    reserved.add(l.place);
                    Dispatch.ground(l,fresh.id,winner,now,winner==null?"fallen":"ambush");
                }
            }else if(Satchel.choosing(l)&&now<Dispatch.priority(l)&&(winner==null||winner.equals(l.owner))){
                Dispatch.release(l,now,winner==null?"claim_lost":"claim_recovered",false);
            }else if(winner!=null&&now<Dispatch.priority(l)){
                Dispatch.transferPriority(l,winner,now);
            }else continue;
            updates.add(l);
        }
        if(fresh.empty()&&!(p instanceof Training))p.sendSystemMessage(Component.literal(
            updates.isEmpty()?"У тебя не было вещей для возврата. Огонь не появился.":
                updates.stream().anyMatch(Dispatch::ground)?"Чужой груз остался на месте боя. Своих вещей для возврата не было.":
                "Приоритет у прежнего огня потерян. Своих вещей для возврата не было."));
        if(fresh.empty()&&winner!=null&&updates.stream().noneMatch(Dispatch::ground))
            note(winner,"У противника не осталось вещей для отдельной могилы.");
        if(updates.isEmpty())return;
        if(winner!=null&&game.server.getPlayerList().getPlayer(winner) instanceof Training)
            for(var changed:updates)if(Dispatch.holder(changed,winner))changed.policy.putUUID("training_courier",winner);
        clock.save();
        store.commit(p,null,updates.toArray(Lot[]::new));
        if(!fresh.empty())game.follow(p,fresh.id);
        if(enabled&&winner!=null&&!Dispatch.active(fresh)&&!fresh.empty()){
            if(Dispatch.student(fresh,winner))guide(winner,fresh,"Цена выше лимита. Нажми ПКМ у учебного огня для разбора.");
            else note(winner,"Нет доступных трофеев. Вещи остаются у хозяина.");
        }
        for(var changed:updates){
            if(Dispatch.phase(changed)==Dispatch.READY){
                var who=Dispatch.uid(changed,"holder");
                if(changed==fresh)guide(who,changed,"У огня выбери добычу. Твоё преимущество ещё "+format(Dispatch.priority(changed)-now)+".");
                else guide(who,changed,changed.owner.equals(who)?"Можешь забрать своё на месте первой гибели.":
                    "К тебе перешло право на ещё одну могилу. Осталось "+format(Dispatch.priority(changed)-now)+".");
            }else if(changed!=fresh&&Dispatch.phase(changed)==Dispatch.PERSONAL){
                guide(changed.owner,changed,"Угроза миновала. Все оставшиеся вещи можно забрать у своего огня.");
            }else if(Dispatch.ground(changed)&&!changed.owner.equals(winner))
                note(winner,"Запечатанный мешок на земле. Его может забрать любой.");
        }
        refreshLoads();
    }
    void declined(Lot next){
        if(!next.policy.contains("pending_fall"))return;
        var fall=next.policy.getCompound("pending_fall");
        next.policy.remove("pending_fall");
        long now=clock.now();
        if(now>=Dispatch.until(next)||fall.getBoolean("destroyed"))Dispatch.release(next,now,"lost_during_payment",true);
        else{
            next.place=BlockPos.of(fall.getLong("place"));
            UUID killer=fall.hasUUID("killer")?fall.getUUID("killer"):null;
            Dispatch.ground(next,fall.getUUID("death"),killer,now,"unpaid_drop");
        }
    }
    static String format(long ticks){
        return Wire.time(ticks);
    }
    String timer(Lot l){return format(Dispatch.left(l,clock.now()));}
    boolean expire(Lot l){
        if(!Dispatch.active(l)||Dispatch.pending(l))return true;
        if(enabled&&Dispatch.until(l)>clock.now())return false;
        if(!store.ready()||Campaign.frozen(game.server))return true;
        release(l,enabled?"timeout":"counter_unavailable");
        return true;
    }
    void release(Lot l,String reason){
        if(!Dispatch.active(l)||Dispatch.pending(l))return;
        var old=Dispatch.uid(l,"holder");
        var next=store.edit(l);
        boolean local=Satchel.choosing(l)||!enabled||reason.equals("training_left")||reason.equals("counter_unavailable");
        Dispatch.release(next,clock.now(),reason,!local);
        clock.save();store.commit(null,null,next);
        if(!next.empty()){
            var p=game.server.getPlayerList().getPlayer(next.owner);
            if(p!=null)game.follow(p,next.id);
        }
        if(local&&Satchel.choosing(l))note(l.owner,"Огонь теперь личный. Можно забрать всё оставшееся.");
        if(!reason.equals("waived"))note(old,"Печать снята. Оставшееся имущество снова принадлежит хозяину.");
        refreshLoads();
    }
    private void migrate(Lot l){
        var next=store.edit(l);
        var p=next.policy;
        var route=p.getList("route",net.minecraft.nbt.Tag.TAG_COMPOUND);
        long start=route.isEmpty()?Math.max(0,Dispatch.until(l)-420*20):Math.max(0,route.getCompound(0).getLong("tick"));
        // A 0.3/0.4 ticket was already travelling. Do not restart the trip or invent any prior bonus.
        Dispatch.schedule(next,rules,start,game.rates.hold(),Dispatch.raid(l));
        Dispatch.event(next,clock.now(),"migration",null);
        store.commit(null,null,next);
    }
    private void departure(Lot l,BlockPos pos){
        var next=store.edit(l);
        next.policy.putLong("left",clock.now()+rules.reconnect());
        next.policy.putLong("exit_pos",pos.asLong());
        Dispatch.event(next,clock.now(),"disconnected",Dispatch.uid(l,"holder"));
        clock.save();store.commit(null,null,next);
    }
    private void connection(Lot l){
        UUID who=Dispatch.uid(l,"holder");
        var player=game.server.getPlayerList().getPlayer(who);
        var online=player!=null&&Campaign.present(player);
        if(!l.policy.contains("left")){
            if(online){
                if(game.server.getTickCount()%10==0)last.put(who,player.blockPosition().immutable());
            }else departure(l,last.getOrDefault(who,lastKnown(who,l)));
            return;
        }
        if(l.policy.getLong("left")<=clock.now()){
            var next=store.edit(l);
            BlockPos pos=BlockPos.of(l.policy.getLong("exit_pos"));
            var spot=game.sites.dropped(game.server.overworld(),pos);
            if(spot==null){release(l,"unsafe_cache");return;}
            next.place=spot;
            Dispatch.ground(next,null,null,clock.now(),"abandoned");
            store.commit(null,null,next);
            note(who,"Связь долго отсутствовала. Груз остался там, где ты вышел.");
        }else if(online){
            var next=store.edit(l);next.policy.remove("left");next.policy.remove("exit_pos");
            Dispatch.event(next,clock.now(),"reconnected",who);
            store.commit(null,null,next);
        }
    }
    private BlockPos lastKnown(UUID id,Lot l){
        try{
            var at=game.server.getWorldPath(net.minecraft.world.level.storage.LevelResource.PLAYER_DATA_DIR).resolve(id+".dat");
            if(java.nio.file.Files.exists(at)){
                var pos=Integrity.read(at).getList("Pos",net.minecraft.nbt.Tag.TAG_DOUBLE);
                if(pos.size()==3)return BlockPos.containing(pos.getDouble(0),pos.getDouble(1),pos.getDouble(2));
            }
        }catch(IOException ignored){}
        return l.place;
    }
    private boolean suspended;
    private void pauseLoads(){
        // Campaign swaps a player inventory for a separate arena snapshot. No bag item is in
        // either inventory. Invalidate the old clicks and remove the visible load and its drag too.
        invitations.clear();
        for(var p:game.server.getPlayerList().getPlayers()){
            straps.sync(p,List.of(),false);
            if(seen.remove(p.getUUID())!=null)Wire.send(p,new Wire.Packs(List.of()));
            burden(p,0);
            menus.leave(p);
            if(game.session(p)!=null)game.close(p,"");
        }
    }
    void tick(){
        var s=game.server;
        if(!store.ready())return;
        if(Campaign.frozen(s)){
            if(!suspended){suspended=true;pauseLoads();}
            return;
        }
        if(suspended){suspended=false;refreshLoads();}
        if(move.blocked())return;
        if(partner instanceof Reception&&s.getTickCount()%20==0&&!move.intact())return;
        if(enabled)clock.tick(s.getPlayerList().getPlayers().stream().anyMatch(p->Campaign.present(p)&&!(p instanceof Training)));
        if(enabled){
            workshop.tick();floor.tick();direction.tick();speech.tick(floor.root());actor.tick();
            for(var p:s.getPlayerList().getPlayers()){
                garage.check(p);
                if(p.isSprinting()&&bags(p.getUUID()).size()>=3)p.setSprinting(false);
            }
        }
        long now=clock.now();
        boolean pulse=s.getTickCount()%20==0;
        if(store.active()||store.pendingReturns())for(var l:store.all()){
            if(store.get(l.id)!=l)continue;
            if(Dispatch.pending(l)){
                if(enabled&&pulse)desk.recover(l);
                continue;
            }
            if(Dispatch.active(l)){
                if(enabled&&l.policy.getInt("route_format")<2){migrate(l);continue;}
                if(expire(l))continue;
                if(Dispatch.phase(l)==Dispatch.READY&&l.policy.hasUUID("holder")){
                    long first=Dispatch.priority(l)-now;
                    if(first>0){
                        if(first<=64&&Dispatch.priority(l)<Dispatch.until(l)
                            &&(first==1||(first+(l.id.hashCode()&7))%8==0))store.prepareOpening(l);
                        continue;
                    }
                    var next=store.edit(l);Dispatch.transferPriority(next,null,now);
                    var recipient=Dispatch.uid(l,"holder");
                    store.commit(null,null,next);
                    note(recipient,"Преимущество закончилось. Огонь скоро останется только хозяину.");
                    note(l.owner,"Приоритет истёк. Если груз ещё у огня, ты можешь вернуть своё.");
                    continue;
                }
                if(Dispatch.hauled(l))connection(l);
                if(Dispatch.ground(l)&&pulse&&!game.sites.maintain(s.overworld(),l))release(l,"destroyed");
            }else if(Dispatch.counter(l)){
                if(!enabled){
                    if(Dispatch.sale(l)||Dispatch.phase(l)==Dispatch.BIND||Dispatch.phase(l)==Dispatch.PAID)continue;
                    var next=store.edit(l);
                    Dispatch.release(next,now,"counter_unavailable",false);
                    store.commit(null,null,next);
                }else desk.advance(l);
            }
        }
        if(s.getTickCount()%5==0)refreshLoads();
        if(pulse)menus.refresh();
    }
    void leave(ServerPlayer p){
        var who=p.getUUID();
        invitations.remove(who);invitations.values().removeIf(t->who.equals(t.from()));
        direction.leave(who);speech.leave(who);actor.leave(who);seen.remove(who);straps.clear(who);garage.leave(p);menus.leave(p);
        clock.save();
        // Esc only closes a draft. Leaving survival forfeits a personal first choice, never a signed bag.
        // On a whole-server stop/freeze all players keep the remaining campaign time.
        if(store.ready()&&game.server.isRunning()&&!Campaign.frozen(game.server)){
            for(var l:store.all())if(Satchel.choosing(l)&&Dispatch.holder(l,who)&&clock.now()<Dispatch.priority(l))
                release(l,"claim_left");
        }
        if(store.ready())for(var l:bags(who))if(!l.policy.contains("left")&&!l.policy.contains("pending_fall")){
            // A logout on the arena must never leave a parcel at arena coordinates.
            boolean field=p.level()==game.server.overworld()&&!Campaign.frozen(game.server);
            departure(l,field?p.blockPosition():last.getOrDefault(who,l.place));
        }
        last.remove(who);
        burden(p,0);
    }
    private int penalty(int n){return n<2?0:n==2?rules.secondSlow():rules.thirdSlow();}
    String loadChange(int n){
        if(n>rules.bags())return "Нет креплений";
        int slow=penalty(n);
        if(n>=3)return slow>0?"−"+slow+"% · без спринта":"Без спринта";
        return slow>0?"Скорость −"+slow+"%":"";
    }
    String nextLoad(ServerPlayer p){return loadChange(bags(p.getUUID()).size()+1);}
    private void burden(ServerPlayer p,int n){
        var speed=p.getAttribute(Attributes.MOVEMENT_SPEED);
        if(speed==null)return;
        var slow=penalty(n);
        var old=speed.getModifier(WEIGHT);
        double value=-slow/100d;
        if(old!=null&&old.amount()!=value){speed.removeModifier(WEIGHT);old=null;}
        if(old==null&&slow>0)speed.addTransientModifier(new AttributeModifier(WEIGHT,value,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        if(n>=3&&p.isSprinting())p.setSprinting(false);
    }
    void refreshLoads(){
        var online=game.server.getPlayerList().getPlayers();
        var couriers=new LinkedHashMap<ServerPlayer,Integer>();
        for(var p:online){
            var loads=Campaign.present(p)?bags(p.getUUID()):List.<Lot>of();
            int n=loads.size();
            straps.sync(p,loads,game.server.getTickCount()%80==0);
            burden(p,n);
            if(n>0)couriers.put(p,n);
        }
        if(Campaign.DEMO)for(var l:store.all())if(Dispatch.hauled(l)&&l.policy.hasUUID("training_courier")){
            var actor=game.server.getPlayerList().getPlayer(l.policy.getUUID("training_courier"));
            if(actor instanceof Training&&Campaign.present(actor))couriers.put(actor,bags(actor.getUUID()).size());
        }
        for(var viewer:online){
            var list=new ArrayList<Integer>();
            if(Campaign.present(viewer))couriers.forEach((c,n)->{
                if(viewer.level()==c.level()&&c.distanceToSqr(viewer)<=24*24&&
                    (viewer==c||!c.isInvisibleTo(viewer)&&viewer.hasLineOfSight(c)))
                    for(int i=0;i<Math.min(n,3);i++)list.add(c.getId());
            });
            var old=seen.getOrDefault(viewer.getUUID(),List.of());
            if(!list.equals(old))Wire.send(viewer,new Wire.Packs(list));
            if(list.isEmpty())seen.remove(viewer.getUUID());else seen.put(viewer.getUUID(),list);
        }
    }
    private Lot isolate(Lot l){
        var mine=l.split(store,l.owner,l.ownerName(),"Личное у огня");
        Surrender.closeFast(l,mine);
        Set<Integer> sealed=Dispatch.locked(l);
        for(int i=0;i<l.size();i++)if(!sealed.contains(i)&&!l.item(i).isEmpty())l.moveWhole(mine,i);
        if(mine.empty())return null;
        Dispatch.event(mine,clock.now(),"protected",l.owner);
        return mine;
    }
    String pickup(ServerPlayer p,Lot l){
        var who=p.getUUID();
        if(!valid(p,l)||!Dispatch.allowed(l,who,clock.now())||Dispatch.hauled(l)||!Sites.accessible(p,l.place))
            return "Печать уже недоступна.";
        if(who.equals(l.owner)){
            var next=store.edit(l);
            Dispatch.release(next,clock.now(),"intercept",false);
            clock.save();
            store.commit(null,null,next);
            game.follow(p,next.id);
            return "";
        }
        if(Satchel.choosing(l))return "Выбери добычу у огня.";
        if(!Surrender.cargo(l))return "Перевозить нечего. Забери доступную россыпь у огня.";
        if(bags(who).size()>=rules.bags())return "Все крепления заняты. Спрячь или передай один из мешков.";
        var next=store.edit(l);
        var mine=Satchel.fixed(l)?null:isolate(next);
        boolean bonus=Dispatch.carry(next,who,clock.now());
        if(p instanceof Training)next.policy.putUUID("training_courier",who);
        clock.save();
        Exposure.commit(p);
        if(mine!=null)store.commit(null,null,next,mine);else store.commit(null,null,next);
        game.follow(p,l.id);
        refreshLoads();
        Contact.SLING.only(p,.81f);
        if(bonus)note(who,"Перехват · +"+format(Dispatch.until(next)-Dispatch.until(l))+" · осталось "+timer(next));
        return "";
    }
    boolean valid(ServerPlayer p,Lot l){
        return enabled&&store.ready()&&!move.blocked()&&l!=null&&store.get(l.id)==l&&Campaign.present(p)&&!expire(l);
    }
    String fast(ServerPlayer p,Lot l,Map<Integer,Integer> items){
        if(Satchel.current(l))return "Проверь весь набор у огня.";
        if(!valid(p,l)||p.getUUID().equals(l.owner)||!Dispatch.allowed(l,p.getUUID(),clock.now())||
            !Sites.accessible(p,l.place))return "Ты не у огня или права изменились.";
        if(!CashPort.allow(game.server,p.getUUID()))return "Закрой другую сделку. Вещи остаются у огня.";
        int cost=Quick.total(l,items);
        if(cost<0)return "Эта порция превышает остаток на всю партию.";
        var pack=new Packing(p);
        for(var e:items.entrySet())if(pack.insert(Pockets.foreign(l,e.getKey()),e.getValue(),-1)!=e.getValue())
            return "В инвентаре не хватило места. Ничего не списано.";
        var next=store.edit(l);
        Exposure.commit(p);
        Quick.take(next,items,cost,p.getUUID(),clock.now());
        clock.save();store.commit(p,pack,next);
        if(!Dispatch.active(next)){
            note(p.getUUID(),"Доля исчерпана. Нести мешок не нужно.");
            if(!next.empty())guide(l.owner,next,"Обыск закончен. Остаток можно забрать бесплатно у огня.");
            else note(l.owner,"Обыск закончен. У огня ничего не осталось.");
        }
        return "";
    }
    String drop(ServerPlayer p,Lot l){
        if(!valid(p,l)||Dispatch.pending(l)||!Dispatch.sameCourier(l,p.getUUID()))return "Этот мешок уже не у тебя.";
        if(garage.near(p)||site.safe().contains(p.position()))return "Мешок у тебя. Выйди за пределы гаража.";
        var q=game.sites.cache(p,site.safe());
        if(q==null)return Campaign.held(p.level(),p.blockPosition())?
            "Мешок у тебя. Выйди из защищённой зоны.":"Мешок у тебя. Встань на ровное открытое место.";
        var next=store.edit(l);next.place=q;
        Dispatch.ground(next,null,null,clock.now(),"hidden");
        clock.save();store.commit(null,null,next);
        refreshLoads();
        return "";
    }
    static boolean together(ServerPlayer p,ServerPlayer other){
        return other!=null&&p!=other&&Campaign.present(other)&&p.level()==other.level()&&
            p.distanceToSqr(other)<=4*4&&!other.isInvisibleTo(p)&&p.hasLineOfSight(other);
    }
    private record Invitation(UUID from,UUID lot,int revision,int already,int expires){}
    private final Map<UUID,Invitation> invitations=new HashMap<>();
    private Invitation invite(ServerPlayer p){
        var id=p.getUUID();
        var offer=invitations.get(id);
        if(offer==null)return null;
        var l=store.get(offer.lot());
        var giver=game.server.getPlayerList().getPlayer(offer.from());
        if(l==null||l.revision!=offer.revision()||!Dispatch.sameCourier(l,offer.from())||
            offer.expires()<=game.server.getTickCount()||Dispatch.pending(l)||!together(p,giver)||!together(giver,p)||
            bags(id).size()!=offer.already()||clock.now()>=Dispatch.until(l)){
            invitations.remove(id);return null;
        }
        return offer;
    }
    boolean invited(ServerPlayer p){return invite(p)!=null;}
    boolean proposal(ServerPlayer p){
        var v=invite(p);if(v==null)return false;
        var actor=game.server.getPlayerList().getPlayer(v.from());
        var l=store.get(v.lot());int n=v.already()+1;
        String cost=loadChange(n);
        if(cost.isBlank())cost="Без замедления";
        String note=actor.getGameProfile().getName()+" предлагает мешок "+n+" из "+rules.bags()+". "+cost+".";
        if(Exposure.inside(p))note+=" Защита после возрождения спадёт.";
        // Show only the offered units, without private collateral or an atlas key.
        var rows=ParcelPage.contents(l,Satchel.manifest(l),Wire.INCLUDED,"Выдача в гараже");
        if(rows.isEmpty()||rows.size()>Wire.MAX)rows=List.of(new Wire.Line(0,"minecraft:lead","Запечатанный мешок",
            cost,"При гибели уронишь груз. Срок доставки не изменится.",1,0,1,1));
        var menu=game.issue(p,Wire.PROPOSAL,l,List.of(v.from()));
        int time=ParcelPage.ticks(Dispatch.left(l,clock.now()));
        int decision=Math.min(time,v.expires()-game.server.getTickCount());
        Wire.send(p,new Wire.Page(menu.nonce(),Wire.PROPOSAL,"Принять груз?",note,"Принять",0,rows,
            time,"","",0,Math.max(0,decision)));
        return true;
    }
    void answer(ServerPlayer p,Service.Session session,boolean yes){
        var v=invite(p);
        if(v==null||!v.lot().equals(session.lot())||session.revision()!=v.revision()||
            !session.choices().equals(List.of(v.from()))){game.close(p,"Предложение уже недоступно.");return;}
        invitations.remove(p.getUUID());
        if(!yes){note(v.from(),"Передачу отклонили. Мешок остаётся у тебя.");game.close(p,"Передача отменена.");return;}
        var giver=game.server.getPlayerList().getPlayer(v.from());
        String error=handoff(giver,store.get(v.lot()),p);
        game.close(p,error.isEmpty()?"Мешок принят. Путь до гаража отмечен.":error);
        if(error.isEmpty())note(v.from(),"Мешок принят. Право на долю перешло получателю.");
    }
    String pass(ServerPlayer p,Lot l,ServerPlayer other){
        if(!valid(p,l)||!Dispatch.sameCourier(l,p.getUUID())||Dispatch.pending(l)||!together(p,other)||!together(other,p))
            return "Встаньте рядом в пределах четырёх блоков.";
        if(l.owner.equals(other.getUUID()))return handoff(p,l,other);
        int n=bags(other.getUUID()).size();
        if(n>=rules.bags())return "Крепления получателя заняты.";
        if(invite(other)!=null)return "Получатель уже рассматривает предложение.";
        invitations.put(other.getUUID(),new Invitation(p.getUUID(),l.id,l.revision,n,game.server.getTickCount()+400));
        note(other.getUUID(),p.getGameProfile().getName()+" предлагает груз. Открой «Белый след» рядом с ним в течение 20 секунд.");
        game.refresh(other);
        return "Запрос отправлен. До согласия груз остаётся у тебя.";
    }
    private String handoff(ServerPlayer p,Lot l,ServerPlayer other){
        if(!valid(p,l)||!Dispatch.sameCourier(l,p.getUUID())||!together(p,other))
            return "Подойди к получателю. Он должен быть перед тобой.";
        boolean restore=l.owner.equals(other.getUUID());
        if(!restore&&bags(other.getUUID()).size()>=rules.bags())return "У получателя нет свободного крепления.";
        var next=store.edit(l);
        if(restore){
            next.place=game.sites.locate(other);
            Dispatch.release(next,clock.now(),"handed_back",false);
        }else {Exposure.commit(other);Dispatch.setCarrier(next,other.getUUID(),clock.now(),"handoff");}
        clock.save();store.commit(null,null,next);
        guide(other.getUUID(),next,restore?"Вещи вернули. Забери их у огня рядом.":"Груз за спиной · доставь к приёмщику. Осталось "+timer(next));
        refreshLoads();
        if(restore&&other.containerMenu==other.inventoryMenu)game.open(other,next,"Тебе вернули груз. Выбери способ получения.");
        return "";
    }
    void lesson(ServerPlayer p,Lot l){
        if(!enabled||!Dispatch.student(l,p.getUUID())||!Sites.accessible(p,l.place))return;
        var t=Terms.read(l.policy.getCompound("lesson"));
        var session=game.issue(p,Wire.LESSON,l,List.of());
        Wire.send(p,new Wire.Page(session.nonce(),Wire.LESSON,"Почему нет трофея",
            "Цена выше лимита. Оружие остаётся у бойца. Перевозить нечего.",
            "Понятно",t.cap(),t.options(l)));
    }

    void offer(ServerPlayer p,Lot l){menus.offer(p,l,"");}
    void respond(ServerPlayer p,Lot l,Wire.Intent r){menus.respond(p,l,r);}
    void counter(ServerPlayer p){menus.counter(p,"");}
    void show(ServerPlayer p,Lot l,String note){menus.show(p,l,note);}
    void settle(ServerPlayer p,Lot l,Wire.Intent r){menus.settle(p,l,r);}
}
