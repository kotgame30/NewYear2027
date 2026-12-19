package groundwork;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Server-only adapter for a separate, disposable lodge. No campaign inventory or payout path. */
final class LodgeParty {
    private final Integrated mod;
    private final Arena arena;
    private final Set<UUID> registered = new LinkedHashSet<>(), racing = new HashSet<>();
    private long deadline;
    LodgeParty(Integrated mod,Arena arena) { this.mod=mod; this.arena=arena; }
    static final boolean ENABLED=Boolean.getBoolean("frost.lodge");
    static void validate(Path root,Path server) throws IOException {
        var local=server.resolve(".party-server");
        var marker=root.resolve(".lodge-only");
        if (!ENABLED) {
            if (Files.exists(local) || Files.exists(marker))
                throw new IOException("This installation requires -Party");
            return;
        }
        if (!"party".equals(Files.readString(local).trim()) ||
            !"lodge-1".equals(Files.readString(marker).trim()) ||
            !root.toRealPath().equals(server.toRealPath().resolve("Frost1211")))
            throw new IOException("Use only a new isolated lodge directory");
    }
    // The pinned 0.9.7 map already contains the initial event clock, with no player state.
    private static boolean pristineJournal(net.minecraft.nbt.CompoundTag journal) {
        var winter=journal.getCompound("winter");
        return journal.getAllKeys().equals(Set.of("format","winter"))
            && journal.getInt("format")==1 && winter.getAllKeys().equals(Set.of("ticks"))
            && winter.getInt("ticks")==18000;
    }
    void open() throws IOException {
        var journal=mod.store.view();
        if (!journal.getBoolean("lodgeParty") && !pristineJournal(journal))
            throw new IOException("Campaign saves cannot be used for a party");
        if (journal.contains("event") || journal.contains("trustIntro") || journal.contains("used")
                || journal.contains("grants") || journal.contains("winterStats"))
            throw new IOException("This is not an empty lodge journal");
        if (!journal.getBoolean("lodgeParty")) {
            var next=mod.store.edit();
            next.putBoolean("lodgeParty",true);
            mod.store.commit(next);
        }
        System.out.println("FROST LODGE OPEN");
    }
    private long now() { return mod.server.getTickCount(); }
    private List<ServerPlayer> guests() { return List.copyOf(mod.server.getPlayerList().getPlayers()); }
    boolean participating(ServerPlayer p) { return racing.contains(p.getUUID()); }
    private Component hint() {
        String text = deadline > 0 ? "Ледовый забег через "+((deadline-now()+19)/20)+" с. " :
            racing.isEmpty() ? "Вечеринка • можно ждать у ёлки. " : "Идёт забег • следующий старт в резиденции. ";
        var msg=Component.literal(text);
        if (deadline>0) {
            msg.append(Component.literal("[Бежать]").withStyle(s->s.withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/race join"))));
            msg.append(Component.literal(" [Пропустить]").withStyle(s->s.withColor(ChatFormatting.YELLOW)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/race leave"))));
        }
        return msg;
    }
    private void broadcast(Component text) { mod.server.getPlayerList().broadcastSystemMessage(text,false); }
    private int invite(){
        if (!mod.ready() || deadline!=0 || !racing.isEmpty() || guests().size()<mod.settings.minimum())return 0;
        registered.clear();
        deadline=now()+20L*mod.settings.warning();
        broadcast(hint());
        System.out.println("FROST LODGE INVITE");
        return 1;
    }
    private int choose(ServerPlayer p, boolean join) {
        if (!mod.ready())return 0;
        if(!join && participating(p)){
            leave(p);
            arrive(p);
            p.sendSystemMessage(Component.literal("Забег покинут. Ты снова у ёлки."));
            return 1;
        }
        if(deadline==0 || now()>=deadline || !WinterLodge.contains(p) || !p.isAlive()){
            p.sendSystemMessage(Component.literal("Сейчас нет записи на забег."));
            return 0;
        }
        if(join)registered.add(p.getUUID()); else registered.remove(p.getUUID());
        p.sendSystemMessage(Component.literal(join?"Участвуешь. Снять заявку — /race leave.":"Можно остаться в зале."));
        System.out.println("FROST LODGE READY "+registered.size());
        return 1;
    }
    void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("luckyevent")
            .requires(s -> s.source==s.getServer() && s.getEntity()==null)
            .then(Commands.literal("start").executes(c->{
                int result=invite();
                if (result==0) c.getSource().sendFailure(Component.literal("Дождитесь гостей и окончания предыдущего забега."));
                return result;
            }))
            .then(Commands.literal("cancel").executes(c->{
                if(!mod.ready() || deadline==0 && racing.isEmpty())return 0;
                finish(null,"Забег отменён. Все в резиденции.");
                return 1;
            })));
        e.getDispatcher().register(Commands.literal("race")
            .then(Commands.literal("join").executes(c->choose(c.getSource().getPlayerOrException(),true)))
            .then(Commands.literal("leave").executes(c->choose(c.getSource().getPlayerOrException(),false))));
        e.getDispatcher().register(Commands.literal("frost")
            .executes(c->{c.getSource().sendSuccess(this::hint,false);return 1;})
            .then(Commands.literal("status").executes(c->{c.getSource().sendSuccess(this::hint,false);return 1;}))
            .then(Commands.literal("ready").executes(c->{
                var p=c.getSource().getPlayerOrException();return choose(p,!registered.contains(p.getUUID()));
            })));
    }
    void leave(ServerPlayer p) {
        registered.remove(p.getUUID());
        racing.remove(p.getUUID());
    }
    void arrive(ServerPlayer p) {
        leave(p);
        try{
            p.closeContainer();
            arena.prepareGuest(p);
            WinterLodge.enter(p,arena.level());
            p.sendSystemMessage(hint());
        }catch(Exception err){mod.fail(err);}
    }
    private void begin() throws IOException {
        var group=guests().stream().filter(p->registered.contains(p.getUUID()) && p.isAlive()
            && !p.hasDisconnected() && WinterLodge.contains(p)).toList();
        deadline=0;registered.clear();
        if(group.size()<mod.settings.minimum() || group.size()>12){
            broadcast(Component.literal("Недостаточно заявок для забега. Остаёмся в резиденции."));
            System.out.println("FROST LODGE SKIPPED");
            return;
        }
        group.forEach(p->racing.add(p.getUUID()));
        arena.startPartyRace(group);
        System.out.println("FROST LODGE START "+group.size());
    }
    void tick(boolean running) {
        if (!mod.ready()) return;
        try{
            if (deadline>0 && now()>=deadline) begin();
            else if(running) arena.score();
            if(now()%20==0)for(var p:guests()){
                if(p.hasDisconnected()||!p.isAlive()||participating(p))continue;
                if(!WinterLodge.contains(p))arrive(p);
                p.getFoodData().setFoodLevel(20);
                if (deadline>0)p.displayClientMessage(Component.literal(
                    "Забег через "+((deadline-now()+19)/20)+" с • "+
                    (registered.contains(p.getUUID())?"ты в списке":"запись в чате")),true);
            }
        }catch(Exception err){mod.fail(err);}
    }
    void finish(ServerPlayer winner,String message){
        boolean win=winner!=null && participating(winner);
        arena.endPartyRace();
        deadline=0;
        registered.clear();
        var group=guests().stream().filter(this::participating).toList();
        racing.clear();
        for(var p:group)if(p.isAlive()&&!p.hasDisconnected())arrive(p);
        broadcast(Component.literal(message));
        if(win)winner.sendSystemMessage(Component.literal("Титул вечера • Король льда! В кампанию он не переносится."));
        System.out.println("FROST LODGE END winner="+win);
    }
}
