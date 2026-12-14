package groundwork;

import java.io.IOException;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.*;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** One voluntary overworld activity at a time. Never force-load a location or change its blocks. */
final class WinterEvents {
    enum Kind {
        BAG("Потерянный мешок Деда Мороза"), LIGHTS("Праздничные огни"), RUSH("Золотая лихорадка");
        final String title;
        Kind(String title) { this.title=title; }
        String id() { return name().toLowerCase(Locale.ROOT); }
    }

    private final Integrated mod;
    private final List<BlockPos> sites=new ArrayList<>();
    private Settings.Winter cfg;
    private Kind kind;
    private BlockPos target;
    private int ticks;
    private UUID partner;
    private int partnerTicks;
    private final Set<UUID> tracking=new HashSet<>();

    WinterEvents(Integrated mod) { this.mod=mod; }
    void addSite(BlockPos pos) { sites.add(pos); }
    boolean active() { return kind!=null; }
    private CompoundTag state() { return mod.store.view().getCompoundOrEmpty("winter"); }
    private boolean disabled() { return state().getBooleanOr("disabled",false); }
    private int interval() { return cfg.interval()*20; }
    private int weight(Kind type) {
        return switch(type) {
            case BAG -> cfg.bagWeight();
            case LIGHTS -> cfg.lightsWeight();
            case RUSH -> cfg.rushWeight();
        };
    }
    private int reward() {
        return switch(kind) {
            case BAG -> cfg.bagCoins();
            case LIGHTS -> cfg.lightsCoins();
            case RUSH -> cfg.rushCoins();
        };
    }

    void load() throws IOException {
        cfg=mod.settings.winter();
        var spawn=mod.server.overworld().getSharedSpawnPos();
        sites.removeIf(pos -> {
            double distance=Math.hypot(pos.getX()-spawn.getX(),pos.getZ()-spawn.getZ());
            return distance>cfg.maxDistance() || distance<120;
        });
        var saved=state();
        String id=saved.getStringOr("kind","");
        ticks=Math.clamp(saved.getIntOr("ticks",interval()),0,interval());
        if (id.isEmpty()) return;
        kind=Kind.valueOf(id);
        target=BlockPos.of(saved.getLongOr("target",0));
        if (disabled() || weight(kind)==0 || !sites.contains(target)) {
            reset();
            save();
            return;
        }
        ticks=Math.clamp(saved.getIntOr("ticks",1),1,cfg.duration()*20);
        log("restored");
    }

    private void write(CompoundTag root) {
        var record=SurvivalStore.child(root,"winter");
        record.putInt("ticks",ticks);
        if (active()) {
            record.putString("kind",kind.name());
            record.putLong("target",target.asLong());
        } else {
            record.remove("kind");
            record.remove("target");
            record.remove("paid");
        }
    }

    private boolean commit(CompoundTag next) {
        write(next);
        try { mod.store.commit(next); return true; }
        catch (IOException failure) { mod.fail(failure); return false; }
    }
    void save() { commit(mod.store.edit()); }

    void commands(RegisterCommandsEvent event) {
        var admin=Commands.literal("event").requires(s -> s.source==s.getServer() && s.getEntity()==null);
        for (var type:Kind.values())
            admin.then(Commands.literal(type.id()).executes(c -> start(type)));
        admin.then(Commands.literal("status").executes(c -> {
            if (!mod.ready()) return 0;
            log(disabled()?"disabled":active()?"active":"idle");
            return 1;
        }));
        admin.then(Commands.literal("stop").executes(c -> control("stop")));
        admin.then(Commands.literal("off").executes(c -> control("off")));
        admin.then(Commands.literal("on").executes(c -> control("on")));
        event.getDispatcher().register(Commands.literal("frost").then(admin)
            .then(Commands.literal("trail").executes(c -> hint(c.getSource().getPlayerOrException()))
                .then(Commands.literal("off").executes(c -> {
                    var player=c.getSource().getPlayerOrException();
                    tracking.remove(player.getUUID());
                    player.displayClientMessage(Component.literal("След скрыт"),true);
                    return 1;
                })))
            .then(Commands.literal("claim").executes(c -> claim(c.getSource().getPlayerOrException()))));
    }

    private int control(String action) {
        if (!mod.ready()) return 0;
        var next=mod.store.edit();
        if (!action.equals("on") && active()) {
            broadcast(Component.literal(kind.title+" • событие остановлено организатором."));
            reset();
        }
        if (!action.equals("stop")) SurvivalStore.child(next,"winter").putBoolean("disabled",action.equals("off"));
        if (!commit(next)) return 0;
        log(action);
        return 1;
    }

    private boolean participant(ServerPlayer p) {
        return p!=null && p.isAlive() && !p.isRemoved() && Integrated.survival(p)
            && p.level()==mod.server.overworld() && !mod.arena.pending(p);
    }

    private int online() {
        return (int)mod.server.getPlayerList().getPlayers().stream().filter(this::participant).count();
    }

    private boolean allowed(Kind type,int count) {
        return weight(type)>0 && count>=cfg.minimum() && (type!=Kind.LIGHTS || count>=2);
    }

    private int start(Kind type) {
        if (!mod.ready() || active() || disabled() || mod.arena.active() || mod.arena.inviting()
                || !allowed(type,online())) {
            System.out.println("FROST WINTER refused: check online, configuration, race and active events");
            return 0;
        }
        var used=mod.store.view().getCompoundOrEmpty("used");
        var available=type==Kind.RUSH ? sites.stream().filter(p->!used.contains(Long.toString(p.asLong()))).toList() : sites;
        if (available.isEmpty()) {
            System.out.println("FROST WINTER refused: no available sites");
            return 0;
        }
        target=available.get(mod.server.overworld().random.nextInt(available.size()));
        kind=type;
        ticks=cfg.duration()*20;
        var next=mod.store.edit();
        SurvivalStore.child(next,"winter").putString("id",UUID.randomUUID().toString());
        if (!commit(next)) return 0;
        log("start");
        broadcast(invite());
        return 1;
    }

    private void log(String action) {
        System.out.println("FROST WINTER "+action+" kind="+(active()?kind.id():"none")+" ticks="+ticks+
            (active()?" site="+target.getX()+","+target.getY()+","+target.getZ():""));
    }
    private void reset() {
        tracking.clear();
        kind=null;
        target=null;
        partner=null;
        ticks=interval();
    }

    void tick() {
        if (mod.arena.active()) { partner=null; return; }
        if (mod.server.getPlayerCount()==0 || disabled()) return;
        if (!active()) {
            if (interval()==0 || mod.arena.inviting()) return;
            if (ticks>0) { ticks--; return; }
            int count=online();
            var pool=Arrays.stream(Kind.values()).filter(k -> allowed(k,count)).toList();
            int total=pool.stream().mapToInt(this::weight).sum();
            if (total>0) {
                int roll=mod.server.overworld().random.nextInt(total);
                for (Kind k:pool) {
                    roll-=weight(k);
                    if (roll<0) {
                        if (start(k)==1) return;
                        break;
                    }
                }
            }
            ticks=Math.min(interval(),20*30);
            return;
        }
        if (--ticks<=0) {
            log("timeout");
            var message=Component.literal(kind.title+" • время вышло. До следующей встречи!");
            reset();
            if (commit(mod.store.edit())) broadcast(message);
            return;
        }
        if (partner!=null && (--partnerTicks<=0 || !inReach(mod.server.getPlayerList().getPlayer(partner)))) partner=null;
        if (ticks%600==0) save();
        if (ticks==1200 && cfg.duration()>60) broadcast(invite());
        if (ticks%10==0) {
            for (var player:mod.server.getPlayerList().getPlayers()) {
                if (!participant(player)) continue;
                double distance=distance(player);
                if (distance<=40) WinterTrail.show(player,target,kind);
                if (ticks%20==0 && tracking.contains(player.getUUID())) {
                    var guide=WinterTrail.guide(player,target,kind,distance,cfg);
                    if (player.getUUID().equals(partner))
                        guide=Component.literal("Ждём напарника • "+((partnerTicks+19)/20)+" сек.");
                    player.displayClientMessage(guide,true);
                }
            }
        }
    }

    void leave(ServerPlayer player) {
        if (player.getUUID().equals(partner)) partner=null;
        tracking.remove(player.getUUID());
    }
    void welcome(ServerPlayer player) {
        if (active() && !mod.arena.active()) player.sendSystemMessage(invite());
    }
    private void broadcast(Component text) { mod.server.getPlayerList().broadcastSystemMessage(text,false); }

    private double distance(ServerPlayer player) {
        return Math.hypot(player.getX()-target.getX()-.5,player.getZ()-target.getZ()-.5);
    }
    private boolean inReach(ServerPlayer player) {
        return participant(player) && distance(player)<=cfg.radius() && Math.abs(player.getY()-target.getY()-1)<=cfg.radius();
    }

    String summary() {
        return kind.title+" • осталось "+((ticks+19)/20)+" сек. • /frost trail";
    }
    private String task() {
        return switch(kind) {
            case BAG -> "Найди красные искры. Первый забирает мешок командой /frost claim.";
            case LIGHTS -> "У зелёных огней двое должны нажать /frost claim с интервалом до "+cfg.window()+" сек. Оставайтесь рядом.";
            case RUSH -> "Открой исходный Lucky Block в радиусе "+cfg.zone()+" блоков. Бонус один раз на каждого.";
        };
    }
    private MutableComponent invite() {
        return Component.literal("❄ "+summary()+"\n").withStyle(ChatFormatting.GOLD)
            .append(Component.literal(task()+" Награда в монетах за участника — "+reward()+". ").withStyle(ChatFormatting.WHITE))
            .append(WinterTrail.button("Взять след","trail"));
    }

    private int hint(ServerPlayer p) {
        if (!mod.ready() || !active() || mod.arena.active()) {
            p.sendSystemMessage(Component.literal("Сейчас в мире нет доступного события."));
            return 0;
        }
        p.sendSystemMessage(invite());
        if (!participant(p)) {
            p.sendSystemMessage(Component.literal("След виден в обычном мире в режиме выживания."));
            return 0;
        }
        tracking.add(p.getUUID());
        var guide=WinterTrail.guide(p,target,kind,distance(p),cfg);
        p.displayClientMessage(guide,true);
        var reply=Component.empty().append(guide).append(" ");
        if (kind!=Kind.RUSH)
            reply.append(WinterTrail.button(kind==Kind.BAG?"Забрать мешок":"Зажечь огни","claim")).append(" ");
        p.sendSystemMessage(reply.append(WinterTrail.button("Скрыть след","trail off")));
        return 1;
    }

    private void award(CompoundTag root,UUID player) {
        String id="winter-"+state().getStringOr("id","")+"-"+player;
        mod.stats.add(root,player,WinterStats.Score.EVENTS,1);
        mod.grant(root,id,player,reward());
    }

    private int claim(ServerPlayer player) {
        if (!mod.ready() || !active() || mod.arena.active() || kind==Kind.RUSH || !inReach(player)) return hint(player);
        var next=mod.store.edit();
        UUID id=player.getUUID();
        if (kind==Kind.LIGHTS) {
            var first=partner==null?null:mod.server.getPlayerList().getPlayer(partner);
            if (first==null || !inReach(first)) {
                partner=id;
                partnerTicks=cfg.window()*20;
                tracking.add(id);
                WinterTrail.chime(player);
                player.sendSystemMessage(Component.literal("Первая гирлянда горит! Останься у огней. У напарника "+cfg.window()+" сек. на /frost claim."));
                log("waiting");
                return 1;
            }
            if (partner.equals(id)) {
                player.sendSystemMessage(Component.literal("Нужен второй игрок у огней. Осталось "+((partnerTicks+19)/20)+" сек."));
                return 0;
            }
            award(next,partner);
        }
        award(next,id);
        var other=partner==null?null:mod.server.getPlayerList().getPlayer(partner);
        log("claimed");
        var result=Component.literal(kind==Kind.LIGHTS?"Две гирлянды зажглись! Оба участника получают монеты.":"Мешок Деда Мороза найден!");
        reset();
        if (!commit(next)) return 0;
        WinterTrail.chime(player);
        if (other!=null) WinterTrail.chime(other);
        broadcast(result.withStyle(ChatFormatting.GOLD));
        return 1;
    }

    // Add the bonus and retire the original Lucky Block in the same journal transaction.
    boolean rush(CompoundTag next,BlockPos pos,UUID player) {
        if (kind!=Kind.RUSH || mod.arena.active() ||
            Math.hypot(pos.getX()-target.getX(),pos.getZ()-target.getZ())>cfg.zone()) return false;
        var paid=SurvivalStore.child(SurvivalStore.child(next,"winter"),"paid");
        if (paid.contains(player.toString())) return false;
        paid.putBoolean(player.toString(),true);
        award(next,player);
        return true;
    }

    void bonusMessage(UUID id) {
        var p=mod.server.getPlayerList().getPlayer(id);
        if (p!=null) p.sendSystemMessage(Component.literal("Золотая лихорадка • бонус за первый блок получен!"));
        log("bonus");
    }
}
