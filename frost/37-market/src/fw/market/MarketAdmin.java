package fw.market;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Operational tools stay on the server. No usernames, product descriptions or positions in receipts. */
final class MarketAdmin {
    static void register(RegisterCommandsEvent event) {
        var command=literal("frostmarket").requires(s->s.hasPermission(3))
            .then(literal("receipt").then(argument("operation",UuidArgument.uuid()).executes(ctx->{
                var src=ctx.getSource();
                if(!Ledger.live(src.getServer())){
                    src.sendFailure(Component.literal("В этом мире касса не активна."));return 0;
                }
                var operation=UuidArgument.getUuid(ctx,"operation");
                var message=MarketCash.diagnostics(operation);
                src.sendSuccess(()->Component.literal(operation+" · "+message),false);return 1;
            })));
        command.then(literal("catalog").then(argument("label",com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c->{
            var src=c.getSource();
            try{
                var result=MarketSnapshot.write(src.getServer(),com.mojang.brigadier.arguments.StringArgumentType.getString(c,"label"));
                src.sendSuccess(()->Component.literal(result),false);return 1;
            }catch(Exception invalid){
                src.sendFailure(Component.literal("FrostMarket · "+invalid.getMessage()));return 0;
            }
        })));
        command.then(literal("disabled").executes(c->{
            var src=c.getSource();
            if(!Ledger.live(src.getServer())||Shops.catalog==null){
                src.sendFailure(Component.literal("Рынок не активен."));return 0;
            }
            var entries=Shops.catalog.disabled();
            src.sendSuccess(()->Component.literal("Недоступно · "+entries.size()+" предложений. Полная выгрузка через /frostmarket catalog <имя>."),false);
            entries.stream().limit(18).forEach(e->src.sendSuccess(()->Component.literal(e.id()+" · "+e.resource()+" · "+e.reason()),false));
            return 1;
        }));
        command.then(literal("status").executes(c->{
            var src=c.getSource();
            if(!Ledger.live(src.getServer())||Shops.catalog==null){
                src.sendFailure(Component.literal("Расчёты приостановлены."));return 0;
            }
            if(Market.cashOnly()){
                src.sendSuccess(()->Component.literal("Только касса · API 1"),false);return 1;
            }
            String cast=String.join(", ",SitePlan.HOMES.stream().filter(Settlement::active).toList());
            String mood=Dispute.closed()?" · восстанавливается ещё "+((Dispute.until()-Ledger.now()+19)/20)+" с":
                Foma.live!=null?" · машина в мире":" · вне видимости";
            String summary="Смена "+(Shops.active()+1)+" · касса API 1 · облики "+cast+
                "\nФома · "+Journey.location()+mood;
            src.sendSuccess(()->Component.literal(summary),false);return 1;
        }));
        sites(command);
        event.getDispatcher().register(command);
    }

    private static void sites(com.mojang.brigadier.builder.LiteralArgumentBuilder<net.minecraft.commands.CommandSourceStack> command){
        var root=literal("sites");
        for(String verb:java.util.List.of("list","example","warm","check","apply","audit","undoWarm","undoCheck","undo","recoverWarm","recover","verify")){
            var action=literal(verb).executes(c->handle(c.getSource(),verb,""));
            if(java.util.Set.of("warm","check","apply","verify").contains(verb))
                action.then(argument("line",com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                    .executes(c->handle(c.getSource(),verb,com.mojang.brigadier.arguments.StringArgumentType.getString(c,"line"))));
            root.then(action);
        }
        command.then(root);
    }
    private static int handle(net.minecraft.commands.CommandSourceStack src,String verb,String line){
        try{
            var b=SiteBook.current;
            if(b==null||!b.ready||b.level.getServer()!=src.getServer())throw new java.io.IOException("Привязки в этом мире выключены");
            String result=execute(b,verb,line);
            src.sendSuccess(()->Component.literal(result),false);return 1;
        }catch(Exception e){
            src.sendFailure(Component.literal("FrostMarket · "+e.getMessage()));return 0;
        }
    }
    static String execute(SiteBook b,String verb,String line)throws java.io.IOException{
        if(verb.equals("list")){
            StringBuilder t=new StringBuilder("Карта · ревизия "+b.edition+" "+b.issue+"\n");
            for(String id:b.defaults.keySet())t.append(b.get(id).line()).append(" · ").append(b.get(id).revision()).append('\n');
            return t.toString().strip();
        }
        if(verb.equals("example")){
            b.examples();return "Шаблон plan.tsv и пример loop.csv в папке мира frost-market-sites. Текущие опоры в current.tsv.";
        }
        if(verb.equals("audit"))return SiteAudit.templates(b);
        if(verb.equals("verify"))return SiteAudit.installed(b,line);
        if(verb.startsWith("recover"))return SiteMove.recover(b,verb.endsWith("Warm"));
        boolean undo=verb.startsWith("undo");
        SiteCheck check;
        if(undo)check=SiteMove.rewind(b,SiteMove.undoData(b));
        else if(line.isBlank())check=SiteMove.from(b,b.proposals());
        else{
            var frame=b.parse(line);check=SiteMove.from(b,java.util.Map.of(frame.id(),frame));
        }
        if(check.proposed.isEmpty())return "Привязки уже совпадают. Мир не изменялся.";
        if(verb.equals("warm")||verb.equals("undoWarm"))return "Подгружаю чанки · "+check.warm()+" · держу 60 секунд.";
        if(verb.equals("apply")||verb.equals("undo"))return SiteMove.apply(check,undo);
        var preview=SiteMove.plan(check,undo);StringBuilder out=new StringBuilder("Проверено без записи · чанков "+check.chunks.size());
        for(var c:check.proposed.values()){
            out.append("\n").append(c.id()).append(" · ").append(c.box().line()).append(" · блоков к изменению ")
               .append(preview.getCompound("changes").getList(c.id(),10).size());
        }
        return out.toString();
    }
}
