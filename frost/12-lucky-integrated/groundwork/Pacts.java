package groundwork;

import java.io.IOException;
import java.util.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

final class Pacts {
    private final Integrated mod;
    private record Invite(UUID from,long until) {}
    private final Map<UUID,Invite> invites=new HashMap<>();
    Pacts(Integrated mod) { this.mod=mod; }

    private long now() { return mod.server.overworld().getGameTime(); }
    private boolean eligible(ServerPlayer p) {
        return mod.ready() && !mod.arena.active() && p!=null && p.isAlive() && !p.isRemoved() &&
            p.level()==mod.server.overworld() && Integrated.survival(p) && !mod.arena.pending(p);
    }
    private CompoundTag find(CompoundTag root,UUID player) {
        var all=root.getCompoundOrEmpty("pacts");
        for (String id:all.keySet()) {
            var record=all.getCompoundOrEmpty(id);
            if (record.getLongOr("until",0)>now() && (player.toString().equals(record.getStringOr("a",""))
                    || player.toString().equals(record.getStringOr("b","")))) return record;
        }
        return null;
    }
    private ServerPlayer member(CompoundTag record,String side) {
        return mod.server.getPlayerList().getPlayer(UUID.fromString(record.getStringOr(side,"")));
    }
    private int tell(ServerPlayer p,String text) {
        p.sendSystemMessage(Component.literal("♦ "+text).withStyle(ChatFormatting.AQUA));
        return 0;
    }
    private int seconds(long deadline) { return (int)Math.max(0,(deadline-now()+19)/20); }
    private long cooldown(ServerPlayer p) {
        return mod.store.view().getCompoundOrEmpty("pactCooldown").getLongOr(p.getStringUUID(),0);
    }
    private boolean free(ServerPlayer p) {
        return eligible(p) && cooldown(p)<=now() && find(mod.store.view(),p.getUUID())==null;
    }

    void commands(RegisterCommandsEvent event) {
        var root=Commands.literal("pact").executes(c -> status(c.getSource().getPlayerOrException()));
        for (String action:List.of("invite","accept"))
            root.then(Commands.literal(action).then(Commands.argument("name",StringArgumentType.word())
                .executes(c -> pair(c.getSource().getPlayerOrException(),StringArgumentType.getString(c,"name"),action))));
        for (String action:List.of("split","steal","leave"))
            root.then(Commands.literal(action).executes(c -> settle(c.getSource().getPlayerOrException(),action)));
        event.getDispatcher().register(root);
    }

    private int status(ServerPlayer p) {
        if (!eligible(p)) return tell(p,"Договор доступен в обычном мире в режиме выживания.");
        var record=find(mod.store.view(),p.getUUID());
        if (record!=null) {
            tell(p,summary(record));
            if (record.contains("ready") && record.getLongOr("ready",0)<=now()) choices(p);
            return 1;
        }
        if (cooldown(p)>now()) return tell(p,"Следующий договор через "+seconds(cooldown(p))+" сек.");
        return tell(p,"Рядом с другом введи /pact invite Ник. Каждый открывает по блоку рядом с другим. "+
            "Приз — две монеты. Добычу можно разделить или присвоить. PvP сохраняется.");
    }

    private int pair(ServerPlayer p,String name,String action) {
        var other=mod.server.getPlayerList().getPlayerByName(name);
        if (!free(p) || p==other || !free(other) || p.distanceToSqr(other)>144)
            return tell(p,"Оба должны быть свободны, в выживании и не дальше 12 блоков друг от друга.");
        if (action.equals("invite")) {
            var pending=invites.get(other.getUUID());
            if (pending!=null && pending.until>now()) return tell(p,"У напарника уже есть приглашение.");
            invites.put(other.getUUID(),new Invite(p.getUUID(),now()+600));
            String from=p.getGameProfile().getName();
            other.sendSystemMessage(Component.literal("♦ "+from+" предлагает договор. Можно забрать обе монеты себе. "+
                "PvP остаётся. У тебя 30 сек. ").append(Component.literal("[Принять]").withStyle(s->s
                    .withColor(ChatFormatting.AQUA).withUnderlined(true)
                    .withClickEvent(new ClickEvent.RunCommand("/pact accept "+from)))));
            tell(p,"Предложение отправлено. Дождись ответа рядом.");
            return 1;
        }
        var pending=invites.get(p.getUUID());
        if (pending==null || pending.until<=now() || !pending.from.equals(other.getUUID()))
            return tell(p,"Такого приглашения нет или время вышло.");
        var next=mod.store.edit();
        var all=SurvivalStore.child(next,"pacts");
        for (String old:Set.copyOf(all.keySet()))
            if (all.getCompoundOrEmpty(old).getLongOr("until",0)<=now()) all.remove(old);
        String id=UUID.randomUUID().toString();
        var record=SurvivalStore.child(all,id);
        record.putString("id",id);
        record.putString("a",other.getStringUUID());
        record.putString("b",p.getStringUUID());
        record.putString("nameA",other.getGameProfile().getName());
        record.putString("nameB",p.getGameProfile().getName());
        record.putLong("until",now()+20L*mod.settings.wild().pactTime());
        if (!commit(next)) return 0;
        invites.entrySet().removeIf(e->e.getKey().equals(p.getUUID()) || e.getKey().equals(other.getUUID()) ||
            e.getValue().from.equals(p.getUUID()) || e.getValue().from.equals(other.getUUID()));
        report(record);
        System.out.println("FROST PACT formed");
        return 1;
    }

    // Contribute in the same commit that permanently retires the Lucky Block.
    CompoundTag opened(CompoundTag next,UUID player) {
        var record=find(next,player);
        if (record==null) return null;
        String key=player.toString().equals(record.getStringOr("a",""))?"first":"second";
        if (record.getBooleanOr(key,false)) return null;
        var a=member(record,"a");
        var b=member(record,"b");
        if (!eligible(a) || !eligible(b) || a.distanceToSqr(b)>32*32) return null;
        record.putBoolean(key,true);
        if (record.getBooleanOr("first",false) && record.getBooleanOr("second",false)) {
            record.putLong("ready",now()+200);
            record.putLong("until",Math.max(record.getLongOr("until",0),now()+1400));
        }
        System.out.println("FROST PACT contribution ready="+record.contains("ready"));
        return record;
    }
    private String summary(CompoundTag record) {
        String pair=record.getStringOr("nameA","")+" + "+record.getStringOr("nameB","")+" • "+
            seconds(record.getLongOr("until",0))+" сек. ";
        if (record.contains("ready")) return pair+"Приз через "+seconds(record.getLongOr("ready",0))+
            " сек. /pact split — по одной. /pact steal — обе тебе и свечение на "+
            mod.settings.wild().reveal()+" сек. Решит первая команда.";
        return pair+"Каждый открывает свой Lucky Block, пока вы в 32 блоках друг от друга. "+
            "Вклад • "+(record.getBooleanOr("first",false)?"✓":"–")+" / "+
            (record.getBooleanOr("second",false)?"✓":"–")+". Выйти без приза — /pact leave.";
    }
    void report(CompoundTag record) {
        for (String side:List.of("a","b")) {
            var p=member(record,side);
            if (p!=null) tell(p,summary(record));
        }
    }

    private int settle(ServerPlayer p,String action) {
        if (!eligible(p)) return status(p);
        var next=mod.store.edit();
        var record=find(next,p.getUUID());
        if (record==null) return status(p);
        boolean leave=action.equals("leave");
        if (leave && record.contains("ready")) return tell(p,"Приз уже собран. Выбери раздел или кражу.");
        if (!leave && (!record.contains("ready") || now()<record.getLongOr("ready",0))) return status(p);
        String id=record.getStringOr("id","");
        boolean steal=action.equals("steal");
        if (steal && Groundwork.protects(p.level(),p.blockPosition()))
            return tell(p,"Под защитой укрытия можно только разделить награду.");
        SurvivalStore.child(next,"pacts").remove(id);
        if (!leave) {
            var cooldown=SurvivalStore.child(next,"pactCooldown");
            for (String side:List.of("a","b")) {
                String uuid=record.getStringOr(side,"");
                cooldown.putLong(uuid,now()+20L*mod.settings.wild().cooldown());
                if (!steal) mod.grant(next,"pact-"+id+"-"+side,UUID.fromString(uuid),1);
            }
            if (steal) {
                mod.grant(next,"pact-"+id,p.getUUID(),2);
                SurvivalStore.child(next,"betrayals").putLong(p.getStringUUID(),now()+20L*mod.settings.wild().reveal());
            }
        }
        if (!commit(next)) return 0;
        String result=leave?"Договор расторгнут.":steal?p.getGameProfile().getName()+
            " присвоил обе монеты! Метка предательства светится.":"Договор выполнен. Каждому по монете!";
        for (String side:List.of("a","b")) {
            var person=member(record,side);
            if (person!=null) tell(person,result);
        }
        if (steal) glow(p);
        System.out.println("FROST PACT settled="+action);
        return 1;
    }

    private boolean commit(CompoundTag next) {
        try { mod.store.commit(next); return true; }
        catch (IOException failure) { mod.fail(failure); return false; }
    }

    private void glow(ServerPlayer p) {
        p.addEffect(new MobEffectInstance(MobEffects.GLOWING,30,0,false,false,true));
    }
    private void choices(ServerPlayer p) {
        p.sendSystemMessage(Component.literal("♦ Решай первым! ")
            .append(Component.literal("[По монете каждому]").withStyle(s->s.withColor(ChatFormatting.GREEN)
                .withClickEvent(new ClickEvent.RunCommand("/pact split"))))
            .append(Component.literal(" [Забрать обе и светиться]").withStyle(s->s.withColor(ChatFormatting.RED)
                .withClickEvent(new ClickEvent.RunCommand("/pact steal")))));
        WinterTrail.chime(p);
    }
    void tick() {
        if (mod.server.getTickCount()%20!=0) return;
        invites.values().removeIf(invite->invite.until<=now());
        var marked=mod.store.view().getCompoundOrEmpty("betrayals");
        var all=mod.store.view().getCompoundOrEmpty("pacts");
        for (String id:all.keySet()) {
            var record=all.getCompoundOrEmpty(id);
            if (!record.contains("ready") || now()>=record.getLongOr("until",0)) continue;
            long delta=record.getLongOr("ready",0)-now();
            if (delta<=-20) continue;
            for (String side:List.of("a","b")) {
                var p=member(record,side);
                if (!eligible(p)) continue;
                if (delta<=0) choices(p);
                else p.displayClientMessage(Component.literal("♦ Решение через "+((delta+19)/20)+" сек."),true);
            }
        }
        for (var player:mod.server.getPlayerList().getPlayers())
            if (marked.getLongOr(player.getStringUUID(),0)>now()) glow(player);
    }
}
