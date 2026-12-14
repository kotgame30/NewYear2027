package groundwork;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** The counters commit with the corresponding site, award or race result, never on delivery. */
final class WinterStats {
    enum Score {
        BLOCKS("Lucky Blocks","Любимчик судьбы"),
        EVENTS("Зимние события","Дух Нового года"),
        RACES("Победы в забегах","Король льда"),
        COINS("Начислено монет","Золотой запас");
        final String label,title;
        Score(String label,String title) { this.label=label; this.title=title; }
    }

    private final Integrated mod;
    WinterStats(Integrated mod) { this.mod=mod; }

    void add(CompoundTag root,UUID id,Score score,int amount) {
        var row=SurvivalStore.child(SurvivalStore.child(root,"winterStats"),id.toString());
        var player=mod.server.getPlayerList().getPlayer(id);
        if (player!=null) row.putString("name",player.getGameProfile().getName());
        row.putLong(score.name(),row.getLong(score.name())+amount);
    }

    void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("frost")
            .then(Commands.literal("stats").executes(c -> personal(c.getSource().getPlayerOrException())))
            .then(Commands.literal("awards").requires(s -> s.source==s.getServer() && s.getEntity()==null)
                .then(Commands.literal("preview").executes(c -> awards(false)))
                .then(Commands.literal("show").executes(c -> awards(true)))));
    }

    private int personal(ServerPlayer p) {
        if (!mod.ready()) return 0;
        var row=mod.store.view().getCompound("winterStats").getCompound(p.getStringUUID());
        var text=Component.literal("❄ Твои итоги").withStyle(ChatFormatting.AQUA);
        for (Score score:Score.values())
            text.append(Component.literal("\n"+score.label+" • "+row.getLong(score.name())).withStyle(ChatFormatting.WHITE));
        p.sendSystemMessage(text);
        return 1;
    }

    private int awards(boolean show) {
        if (!mod.ready()) return 0;
        var scores=mod.store.view().getCompound("winterStats");
        var text=Component.literal("❄ FROST WAR • Итоги вечера").withStyle(ChatFormatting.GOLD);
        int categories=0;
        for (Score score:Score.values()) {
            long best=0;
            var leaders=new ArrayList<String>();
            for (String id:scores.getAllKeys()) {
                var row=scores.getCompound(id);
                long value=row.getLong(score.name());
                if (value<=0 || value<best) continue;
                if (value>best) { best=value; leaders.clear(); }
                leaders.add(row.contains("name")?row.getString("name"):"Участник");
            }
            if (leaders.isEmpty()) continue;
            Collections.sort(leaders);
            text.append(Component.literal("\n"+score.title+" • ").withStyle(ChatFormatting.AQUA))
                .append(Component.literal(String.join(", ",leaders)+" — "+score.label.toLowerCase(Locale.ROOT)+", "+best)
                    .withStyle(ChatFormatting.WHITE));
            categories++;
        }
        if (categories==0) text.append("\nРезультатов пока нет.");
        System.out.println("FROST AWARDS "+(show?"show":"preview")+" categories="+categories+"\n"+text.getString());
        if (show) mod.server.getPlayerList().broadcastSystemMessage(text,false);
        return 1;
    }
}
