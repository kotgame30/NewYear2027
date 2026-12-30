package fw.season;

import frostwar.table.*;
import groundwork.*;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.*;

/** Server-thread table coordinator. A table has one owner even when the overworld is frozen.
 * Choosing a game doubles as consent to move once all six are free. */
final class Games implements TableRoom.Host {
    private static Games current;
    private static final Set<String> STATIONS=Set.of("generator","filter","radio");
    private static final int TIMEOUT=20*180, CHECK=20;
    private final MinecraftServer server;
    private final TableRoom room;
    private final Map<UUID,Integer> strikes=new HashMap<>();
    private final Map<UUID,Table.Game> ballots=new HashMap<>();
    private final Map<UUID,ServerPlayer> connected=new HashMap<>();
    private final Map<UUID,UUID> menus=new HashMap<>();
    private final Set<UUID> replay=new HashSet<>();
    private final Random rng=new java.security.SecureRandom();
    private UUID session;
    private Table table;
    private List<Table.Guest> roster=List.of();
    private Table.Game kind, suggested;
    private Table.State state;
    private int deadline, phase;
    private boolean stations;

    private Games(MinecraftServer server){
        this.server=server;
        room=TableRoom.connect(server,this);
    }
    static void install(IEventBus mod){
        mod.addListener(TableWire::register);
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(EventPriority.LOWEST,(ServerStartedEvent e)->{
            if(!e.getServer().isDedicatedServer() || Boolean.getBoolean("frost.season.off") || !Integrated.privateAwards())return;
            try {
                current=new Games(e.getServer());
                System.out.println("FROST TABLE READY");
            }catch(RuntimeException|LinkageError bad){Season.warn("T11");}
        });
        bus.addListener((ServerStoppedEvent e)->{if(current!=null&&current.server==e.getServer())current=null;});
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e)->{
            if(current!=null && e.getEntity() instanceof ServerPlayer p && p.getServer()==current.server)current.leave(p);
        });
        bus.addListener(Games::commands);
    }
    private static void commands(RegisterCommandsEvent e){
        e.getDispatcher().register(Commands.literal("frost").then(Commands.literal("table")
            .executes(c->{
                var p=c.getSource().getPlayerOrException();
                if(current==null || !current.permit(p))return 0;
                current.show(p);return 1;
            })
            .then(Commands.literal("start").requires(s->s.source==s.getServer()&&s.getEntity()==null)
                .then(Commands.literal("mafia").executes(c->propose(Table.Game.MAFIA)))
                .then(Commands.literal("shelter").executes(c->propose(Table.Game.SHELTER))))
            .then(Commands.literal("cancel").requires(s->s.source==s.getServer()&&s.getEntity()==null)
                .executes(c->{
                    if(current==null)return 0;
                    if(current.table!=null)current.table.abort();
                    else current.reset(true);
                    return 1;
                }))
            .then(Commands.literal("status").requires(s->s.source==s.getServer()&&s.getEntity()==null)
                .executes(c->{
                    if(current==null)return 0;
                    System.out.println("FROST TABLE "+(current.table==null?(current.room.held()?"RETURN":"IDLE"):current.table.state())
                        +" seats="+current.ballots.size()+" desk="+current.desk());
                    return 1;
                }))));
    }
    private static int propose(Table.Game requested){
        var host=current;
        if(host==null || !host.room.allowed() || host.table!=null || host.server.getPlayerCount()!=6)return 0;
        host.reset(true);
        host.invite(requested);
        return 1;
    }
    private static String label(Table.Game game){return game==Table.Game.MAFIA?"Мафия":"Бункер";}
    private int now(){return server.getTickCount();}
    private List<ServerPlayer> online(){return List.copyOf(server.getPlayerList().getPlayers());}
    private ServerPlayer player(UUID id){return server.getPlayerList().getPlayer(id);}
    private boolean permit(ServerPlayer p){
        if(p.getServer()!=server || !server.isSameThread() || player(p.getUUID())!=p ||
            p.isFakePlayer() || !p.isAlive() || p.hasDisconnected() || !p.connection.isAcceptingMessages())return false;
        int now=now();
        if(now-strikes.getOrDefault(p.getUUID(),now-10)<3)return false;
        strikes.put(p.getUUID(),now);
        return true;
    }
    private void leave(ServerPlayer p){
        UUID id=p.getUUID();
        menus.remove(id);
        strikes.remove(id);
        ballots.remove(id);
        connected.remove(id,p);
        replay.remove(id);
    }
    private void invite(Table.Game game){
        suggested=game;
        deadline=now()+TIMEOUT;
        var line=Component.literal("У камина собирают стол • "+label(game)+". ")
            .append(Component.literal("[Выбрать игру]").withStyle(s->s.withColor(net.minecraft.ChatFormatting.GOLD)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/frost table"))));
        for(var p:online())p.sendSystemMessage(line);
    }
    private void reset(boolean close){
        if(close)menus.forEach((id,token)->{
            var p=player(id);
            if(p!=null)TableWire.close(p,token);
        });
        ballots.clear();menus.clear();suggested=null;deadline=0;
    }
    private int count(Table.Game game){return Collections.frequency(ballots.values(),game);}
    private Table.Game majority(){
        for(var g:Table.Game.values())if(count(g)>=4)return g;
        return null;
    }
    private String desk(){return room.separate()?"SEPARATE":BreakSafety.desk(server);}
    private void menu(ServerPlayer p,boolean force){
        if(table!=null || room.held() || !p.isAlive() || p.isFakePlayer() || player(p.getUUID())!=p)return;
        UUID token=force?UUID.randomUUID():menus.get(p.getUUID());
        if(token==null)return;
        menus.put(p.getUUID(),token);
        var my=ballots.get(p.getUUID());
        int seconds=suggested==null?0:Math.max(1,(deadline-now()+19)/20);
        String note=room.allowed() ? ballots.size()==6 ?
            (majority()==null?"Поровну. Кто-то должен передумать.":"Ждём безопасного перерыва. Перенос произойдёт автоматически.") :
            "Нужны шесть согласий и минимум четыре голоса за одну игру." : "Стол откроется после текущего дела.";
        if(room.allowed()&&!room.inLodge())note=switch(desk()){
            case "PENDING"->"Приёмка в гараже ещё не подключена. Организатору нужно проверить привязку.";
            case "CHECK"->"Организатору нужно проверить подключение гаража.";
            default->note;
        };
        String shared=(suggested==null?"Зимняя резиденция":"Предложена игра «"+label(suggested)+"»")+
            "\nСогласны на перерыв  "+ballots.size()+" / 6     •     В сети  "+server.getPlayerCount()+"\n"+note+
            "\n\nМафия   ·   "+count(Table.Game.MAFIA)+"\nОдин преступник, врач, сыщик и трое мирных. Спор в голосе, тайные решения на карточке."+
            "\n\nБункер   ·   "+count(Table.Game.SHELTER)+"\nШесть кандидатов на три места. Вскрывайте чужие слабости и соберите рабочую вахту.";
        String mine=(my==null?"Пока без голоса.":"Ваш голос — "+label(my)+".")+
            "\nВыбор игры означает согласие на перенос всей группы, даже если большинство выберет другую игру. Можно передумать до начала."+
            "\n\nВещи, место и время мира сохранятся. Партия не приносит добычи. Вернуться к карточке можно через /frost table.";
        var choices=new ArrayList<Round.Option>();
        if(room.allowed()){
            choices.add(new Round.Option("mafia","За Мафию"));
            choices.add(new Round.Option("shelter","За Бункер"));
        }
        if(my!=null)choices.add(new Round.Option("withdraw","Снять голос"));
        TableWire.send(p,new TableWire.Hand(token,TableWire.HALL,0,seconds,0,force?1:0,
            "Игровой стол",shared,mine,"",choices));
    }
    @Override public void show(ServerPlayer p){
        if(p.getServer()!=server || player(p.getUUID())!=p || p.containerMenu!=p.inventoryMenu)return;
        if(table==null){
            if(!room.inLodge()&&!Season.active(p) || room.inLodge()&&!room.inside(p))return;
            menu(p,true);
        }else if(room.inside(p))send(p,true);
    }
    private void vote(ServerPlayer p,TableWire.Move m){
        var id=p.getUUID();
        if(!m.token().equals(menus.get(id)) || m.revision()!=0 || room.held())return;
        if(m.key().equals("withdraw"))ballots.remove(id);
        else {
            if(!room.allowed() || server.getPlayerCount()!=6 || !(room.inLodge()?room.inside(p):Season.active(p))){
                p.displayClientMessage(Component.literal("Для выбора нужны шесть участников и свободный стол."),true);
                menu(p,true);
                return;
            }
            var choice=switch(m.key()){case "mafia"->Table.Game.MAFIA;case "shelter"->Table.Game.SHELTER;default->null;};
            if(choice==null)return;
            if(suggested==null)invite(choice);
            ballots.put(id,choice);
        }
        menu(p,true);
    }
    static void receive(ServerPlayer p,TableWire.Move m){
        var h=current;
        if(h==null || !h.permit(p))return;
        if(m.phase()==TableWire.HALL && m.token().equals(TableWire.NONE) && m.key().equals("open")){
            h.show(p);return;
        }
        if(h.table==null){if(m.phase()==TableWire.HALL)h.vote(p,m);return;}
        if(!h.room.inside(p) || !m.token().equals(h.session) || !h.connected.containsKey(p.getUUID()))return;
        if(h.table.state()==Table.State.RESULTS && m.key().equals("again")){
            var f=h.table.frame(p.getUUID()).orElse(null);
            if(f!=null && m.phase()==f.phase() && m.revision()==f.revision() && h.replay.add(p.getUUID()))h.send(p,false);
            return;
        }
        if(h.stations && STATIONS.contains(m.key()))return;
        if(h.table.choose(p.getUUID(),m.token(),m.phase(),m.revision(),m.key()))h.send(p,false);
    }
    @Override public void test(ServerPlayer p,String station){
        if(table==null || !stations || !STATIONS.contains(station) || !permit(p) ||
            !room.inside(p) || connected.get(p.getUUID())!=p)return;
        var f=table.frame(p.getUUID()).orElse(null);
        if(f!=null && table.choose(p.getUUID(),f.token(),f.phase(),f.revision(),station))send(p,true);
    }
    private void send(ServerPlayer p,boolean force){
        var f=table.frame(p.getUUID()).orElse(null);
        if(f==null)return;
        var view=f.view();
        var actions=new ArrayList<>(view.options());
        boolean physical=stations && actions.removeIf(o->STATIONS.contains(o.key()));
        boolean result=f.state()==Table.State.RESULTS;
        String note=view.privateText();
        if(physical)note+="\n\nEsc — в зал. У камина нажмите ПКМ пустой рукой. Слева лампа — генератор, в центре решётка — фильтр, справа проигрыватель — радио. Повторный выбор снимает отметку.";
        if(result){
            if(!replay.contains(p.getUUID()))actions.add(new Round.Option("again","Ещё партию"));
            else note+="\nПовтор запрошен.";
            note+="\nЗа повтор "+replay.size()+" / 4. Нужен прежний состав.";
        }
        TableWire.send(p,new TableWire.Hand(f.token(),f.phase(),f.revision(),f.secondsLeft(),f.reconnectLeft(),
            (force?1:0)|(result?2:0)|(physical?4:0),label(kind)+"  /  "+view.heading(),view.publicText(),note,view.log(),actions));
    }
    private void begin(List<ServerPlayer> players,Table.Game game,boolean repeat)throws java.io.IOException {
        List<ServerPlayer> seats=new ArrayList<>(players);
        Collections.shuffle(seats,rng);
        var order=seats.stream().map(p->new Table.Guest(p.getUUID(),p.getGameProfile().getName())).toList();
        var next=new Table(game,order);
        if(!repeat&&!room.begin(seats))return;
        if(repeat)for(int i=0;i<6;i++)room.seat(seats.get(i),i);
        reset(true);
        replay.clear();
        roster=order;
        table=next;
        session=table.frame(roster.getFirst().id()).orElseThrow().token();
        state=table.state();
        phase=0;
        kind=game;
        stations=game==Table.Game.SHELTER&&room.stations();
        connected.clear();
        for(var p:seats){
            Pages.close(p);
            connected.put(p.getUUID(),p);
            send(p,true);
        }
        System.out.println("FROST TABLE START");
    }
    private void end(){
        for(var p:connected.values())if(!p.hasDisconnected())TableWire.close(p,session);
        connected.clear();roster=List.of();table=null;session=null;replay.clear();
        room.requestReturn();
        System.out.println("FROST TABLE FINISHED");
    }
    private void run()throws java.io.IOException{
        int tick=now();
        if(table==null){
            if(suggested!=null && tick>=deadline){reset(true);return;}
            if(tick%CHECK!=0 || suggested==null)return;
            var group=online();
            for(var p:group)if(menus.containsKey(p.getUUID()))menu(p,false);
            var choice=majority();
            if(ballots.size()==6 && choice!=null && group.size()==6 &&
                group.stream().allMatch(p->ballots.containsKey(p.getUUID())))begin(group,choice,false);
            return;
        }
        boolean rejoin=false;
        for(int i=0;i<roster.size();i++){
            UUID id=roster.get(i).id();var p=player(id);
            if(!room.inside(p)){connected.remove(id);continue;}
            if(connected.put(id,p)!=p){room.seat(p,i);rejoin=true;}
        }
        table.tick(connected.keySet());
        if(table.takeReturn()){
            if(table.state()==Table.State.RETURN && connected.size()==6 && server.getPlayerCount()==6 &&
                replay.size()>=4 && !Season.conflicts(1500)){
                begin(List.copyOf(connected.values()),kind,true);
            }else end();
            return;
        }
        int nextPhase=table.frame(roster.getFirst().id()).orElseThrow().phase();
        boolean change=state!=table.state() || phase!=nextPhase;
        phase=nextPhase;
        state=table.state();
        if(change || rejoin || tick%40==0)
            for(var p:connected.values())send(p,change||rejoin);
    }
    @Override public void tick(){
        try{run();}
        catch(RuntimeException|java.io.IOException|LinkageError bad){
            Season.warn("T12");
            reset(false);
            if(table!=null){
                table.abort();
                table.takeReturn();
                try{end();}finally{room.requestReturn();}
            }else if(room.held())room.requestReturn();
        }
    }
    @Override public void worn(ServerPlayer p,net.minecraft.nbt.CompoundTag snapshot,boolean restore)throws java.io.IOException{
        if(net.neoforged.fml.ModList.get().isLoaded("travelersbackpack"))PackSlot.apply(p,snapshot,restore);
    }
    @Override public boolean clear(List<ServerPlayer> players){return BreakSafety.clear(server,players);}
    @Override public boolean safeExit(ServerLevel level,Vec3 at){return BreakSafety.safeExit(level,at);}
}
