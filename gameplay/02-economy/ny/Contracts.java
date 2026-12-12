package ny;

import java.util.*;
import java.util.function.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import static ny.InteractiveMarkers.Point;

final class Contracts implements Listener {
    enum Job {
        SCOUT(10,Material.SPYGLASS,"Разведчик",
            "От ёлки иди на запад к Лисьей слободе.",
            "На первой развилке прочти книгу следов.",
            "Следуй её подсказке до тайного знака."),
        COURIER(16,Material.BARREL,"Курьер",
            "Забери хлеб у бочки в центре рынка на востоке.",
            "От ели к воротам до перекрёстка.",
            "Поверни на восток к Еловой башне Соснового яра.");
        final int slot;
        final Material icon;
        final String name;
        final String[] route;
        Job(int slot,Material icon,String name,String...route) {
            this.slot=slot; this.icon=icon; this.name=name; this.route=route;
        }
    }

    private enum Site {
        BOOK(Job.SCOUT,false,Point.HINT,1603,70,-1577,"Разведчик · книга следов"),
        SIGN(Job.SCOUT,true,Point.EVENT_TOWER,1526,86,-1576,"Разведчик · знак лисы"),
        BREAD(Job.COURIER,false,Point.EVENT_CARAVAN,1723,75,-1576,"Курьер · заказ с хлебом"),
        POST(Job.COURIER,true,Point.DELIVERY,1806,89,-1679,"Курьер · приём в Сосновом яру");
        final Job job;
        final boolean last;
        final Point point;
        final int x,y,z;
        final String label;
        Site(Job job,boolean last,Point point,int x,int y,int z,String label) {
            this.job=job; this.last=last; this.point=point;
            this.x=x;this.y=y;this.z=z;this.label=label;
        }
        Location at(World w){return new Location(w,x+0.5,y,z+0.5);}
    }

    private final FestivalGame game;
    private final BooleanSupplier active;
    private final Predicate<Location> raid;
    private final Consumer<Player> enroll;
    private final InteractiveMarkers markers=new InteractiveMarkers();
    private final QuestClickGuard clicks=new QuestClickGuard();
    private final Map<UUID,Job> jobs=new HashMap<>();
    private final Set<UUID> collected=new HashSet<>();
    private World world;

    Contracts(GatePlugin plugin,FestivalGame game,BooleanSupplier active,Consumer<Player> enroll,Predicate<Location> raid) {
        this.game=game;this.active=active;this.enroll=enroll;this.raid=raid;
        Bukkit.getPluginManager().registerEvents(this,plugin);
    }

    void configure(World w){world=w;}
    boolean open(){return world!=null && active.getAsBoolean();}
    void hide(){markers.remove(); clicks.clear();}
    void reset(){hide();jobs.clear();collected.clear();}

    void draw(Inventory inv,UUID id,Job pending,boolean readyPhase) {
        Job current=jobs.get(id);
        boolean done=game.contractDone(id) && game.running();
        Job chosen=readyPhase?pending:current;
        for(Job job:Job.values()){
            String state=done ? "Контракт уже выполнен" : !readyPhase && !open() ? "Сейчас недоступно" : chosen==job ?
                (readyPhase?"Выбрано · проверь готовность":"Твой маршрут · напомнить") :
                chosen!=null?(readyPhase?"Сменить выбор":"Уже выбран другой маршрут"):readyPhase || open()?"Выбрать по желанию":"Сейчас недоступно";
            inv.setItem(job.slot,WinterUi.card(job.icon,job.name+" · +1 очко",
                job.route[0],job.route[1],job.route[2],"Один контракт за фестиваль. Монеты отдельно.",state));
        }
        inv.setItem(17,readyPhase && pending!=null ? WinterUi.card(Material.PAPER,"Снять выбор","Можно играть без контракта.") : null);
    }

    void accept(Player p,Job job,boolean visitor){
        UUID id=p.getUniqueId();
        if(!open() || p.getWorld()!=world || p.getGameMode()==GameMode.SPECTATOR || p.isDead())return;
        if(visitor && !game.joined(id)) enroll.accept(p);
        if(!game.joined(id))return;
        if(game.contractDone(id)){p.sendMessage("Контракт уже выполнен. Новые задания в следующем фестивале.");return;}
        if(jobs.putIfAbsent(id,job)==null) WinterUi.confirm(p);
        brief(p);
        refresh();
    }
    private Site destination(Player p) {
        UUID id=p.getUniqueId();
        if(!open() || jobs.get(id)!=Job.SCOUT || game.contractDone(id) || p.getWorld()!=world
            || p.isDead() || p.getGameMode()==GameMode.SPECTATOR || raid.test(p.getLocation()))return null;
        Site site=collected.contains(id)?Site.SIGN:Site.BOOK;
        return raid.test(site.at(world))?null:site;
    }

    boolean canGuide(Player p){return destination(p)!=null;}

    void guide(Player p){
        if(!game.compass(p.getUniqueId()))return;
        Site site=destination(p);
        if(site==null)return;
        Location from=p.getLocation(), to=site.at(world);
        double x=to.getX()-from.getX(), z=to.getZ()-from.getZ();
        double bearing=Math.toDegrees(Math.atan2(-x,z))-from.getYaw();
        int sector=Math.floorMod((int)Math.round(bearing/45),8);
        String[] arrow={"↑","↗","→","↘","↓","↙","←","↖"};
        String direction=from.distanceSquared(to)<=9?"ПКМ":arrow[sector]+" "+Math.round(Math.hypot(x,z))+" м";
        p.sendActionBar(Component.text("Компас · "+(site==Site.BOOK?"Книга следов":"Знак лисы")+" · "+direction,NamedTextColor.AQUA));
    }

    void brief(Player p){
        UUID id=p.getUniqueId();
        Job job=jobs.get(id);
        if(job==null || !open() || game.contractDone(id))return;
        String clue=collected.contains(id) ? job==Job.SCOUT ?
            "Лисьи следы уходят дальше на запад. Под ледяной аркой ищи колокол у западного края навеса." :
            "Хлеб закреплён за тобой. От ёлки иди к воротам. На перекрёстке направо к Еловой башне Соснового яра. Сдай у золотой стойки." :
            job.route[0]+" "+job.route[1];
        p.sendMessage(Component.text(job.name+" · "+clue+" ПКМ.",NamedTextColor.AQUA));
    }
    void refresh(){
        if(!open())return;
        for(Site s:Site.values()){
            boolean needed=jobs.entrySet().stream().anyMatch(e->e.getValue()==s.job && !game.contractDone(e.getKey())
                && collected.contains(e.getKey())==s.last);
            markers.configure(s.point,needed && !raid.test(s.at(world)) ? s.at(world) : null);
        }
        markers.refresh();
        for(Site s:Site.values())markers.eventLabel(s.point,Component.text(s.label+"\nПКМ · "+(s.last?"+1 очко":"первый шаг"),NamedTextColor.GOLD));
    }
    @EventHandler public void use(PlayerInteractEntityEvent e){click(e);}
    @EventHandler public void useAt(PlayerInteractAtEntityEvent e){click(e);}
    private void click(PlayerInteractEntityEvent e){
        Point point=markers.identify(e.getRightClicked());
        if(point==null)return;
        e.setCancelled(true);
        Player p=e.getPlayer();
        UUID id=p.getUniqueId();
        if(!open() || !game.joined(id) || p.isDead() || p.getGameMode()==GameMode.SPECTATOR
            || !clicks.accept(id,e.getHand()==EquipmentSlot.HAND,Bukkit.getCurrentTick()))return;
        for(Site s:Site.values()){
            if(s.point!=point)continue;
            Location at=s.at(world);
            if(raid.test(at) || !Festival.matches(p,at,null))return;
            if(game.contractDone(id) || jobs.get(id)!=s.job || collected.contains(id)!=s.last){
                p.sendMessage("Это не твой этап. Контракт выбирают у Распорядителя.");
                return;
            }
            if(!s.last){
                collected.add(id);
                brief(p);
            }else if(game.completeContract(id)){
                collected.remove(id);
                p.sendMessage(s.job.name+" · контракт выполнен! +1 очко победы. Всего: "+game.score(id).points()+".");
            }
            WinterUi.confirm(p);
            refresh();
            return;
        }
    }
}



