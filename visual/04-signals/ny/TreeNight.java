package ny;

import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.block.data.BlockData;
import net.kyori.adventure.text.Component;
import static ny.InteractiveMarkers.Point;

final class TreeNight {
    private final FestivalGame game;
    private final InteractiveMarkers markers=new InteractiveMarkers();
    private final Map<Point,Location> sites=new EnumMap<>(Point.class);
    private final Set<UUID> members=new HashSet<>();
    private final Map<UUID,Point> carrying=new HashMap<>();
    private final Set<Point> installed=EnumSet.noneOf(Point.class);
    private final Set<UUID> helpers=new HashSet<>();
    private final Map<Location,BlockData> lights=new HashMap<>();
    private final Map<Location,BlockData> dimmed=new HashMap<>();
    private int seconds;
    private boolean played;

    TreeNight(FestivalGame game) { this.game=game; }
    boolean live() { return seconds>0; }
    String timer() { return "Ёлка · "+installed.size()+"/2 · "+seconds+" с"; }

    boolean start(World world,java.util.function.Predicate<Location> raid) {
        if(played || game.remaining()<=180) return false;
        members.clear();
        for(Player player:world.getPlayers())
            if(game.joined(player.getUniqueId()) && player.getGameMode()!=GameMode.SPECTATOR)
                members.add(player.getUniqueId());
        if(members.isEmpty()) return false;
        boolean solo=members.size()==1;
        sites.put(Point.EVENT_CACHE,solo ? new Location(world,1680.5,72,-1587.5) : new Location(world,1529.5,86,-1575.5));
        sites.put(Point.EVENT_CARAVAN,solo ? new Location(world,1693.5,72,-1585.5) : new Location(world,1557.5,77,-1679.5));
        sites.put(Point.EVENT_TOWER,new Location(world,1678.5,72,-1596.5));
        if(sites.values().stream().anyMatch(raid)) return false;
        for(int x=1672;x<=1688;x++) for(int z=-1584;z<=-1568;z++) for(int y=76;y<=97;y++) {
            var block=world.getBlockAt(x,y,z);
            if(switch(block.getType()) {case SHROOMLIGHT,GLOWSTONE,OCHRE_FROGLIGHT,GOLD_BLOCK -> true; default -> false;})
                lights.put(block.getLocation(),block.getBlockData());
        }
        lights.keySet().forEach(at->dimmed.put(at,DARK));
        played=true;
        seconds=180;
        cue("dark",0.7f);
        message("Ёлка погасла! "+directions()+" ПКМ по детали, затем по звезде севернее ели. За успех +2 монеты каждому участнику.");
        refresh();
        return true;
    }

    private String directions() {
        return members.size()==1 ? "Две детали на площади — перед елью и восточнее золотой стойки."
            : "Два разных мастера нужны в Лисьей слободе на западе и на Брусничной опушке на северо-западе. Ищи под центральными навесами.";
    }

    void brief(Player p) {
        if(members.contains(p.getUniqueId())) p.sendMessage(directions()+" Сдача у звезды севернее ели.");
    }

    void refresh() {
        for(var entry:sites.entrySet()) markers.configure(entry.getKey(),entry.getValue());
        markers.refresh();
        for(Point point:sites.keySet()) {
            String label=point==Point.EVENT_TOWER ? "★ Включить ёлку · ПКМ" :
                installed.contains(point) ? "Уже установлено" : point==Point.EVENT_CACHE ? "Кристалл · ПКМ" : "Фитиль · ПКМ";
            markers.eventLabel(point,Component.text(label+"\n"+timer()));
        }
        for(UUID id:members) {
            Player p=Bukkit.getPlayer(id);
            if(p==null || !p.getWorld().equals(sites.get(Point.EVENT_TOWER).getWorld())) continue;
            if(p.getLocation().distanceSquared(sites.get(Point.EVENT_TOWER))<3600)
                p.sendMultiBlockChange(dimmed);
        }
    }

    private static final BlockData DARK=Material.GREEN_WOOL.createBlockData();

    boolean click(Player p,org.bukkit.entity.Entity entity) {
        Point key=markers.identify(entity);
        if(key==null) return false;
        UUID id=p.getUniqueId();
        if(!members.contains(id) || !Festival.matches(p,sites.get(key),null)) return true;
        if(key!=Point.EVENT_TOWER) {
            if(installed.contains(key) || carrying.containsKey(id) || members.size()>1 && helpers.contains(id)) {
                p.sendMessage("Нужна другая деталь или второй мастер.");
            } else {
                carrying.put(id,key);
                WinterUi.confirm(p);
                p.sendMessage("Деталь получена. Сдай у звезды севернее ели по ПКМ.");
            }
        } else {
            Point part=carrying.remove(id);
            if(part==null || !installed.add(part)) {
                p.sendMessage("Нужна недостающая деталь. "+directions());
                return true;
            }
            helpers.add(id);
            message("Установлено деталей: "+installed.size()+"/2.");
            if(installed.size()==2) {
                for(UUID member:members) game.grantEventCoins(member,2);
                cue("lit",1.35f);
                message("Ёлка зажглась! +2 монеты.");
                finish();
            }
        }
        return true;
    }

    private void cue(String name,float pitch) {
        for(UUID id:members) {
            Player p=Bukkit.getPlayer(id);
            if(p==null || !p.getWorld().equals(sites.get(Point.EVENT_TOWER).getWorld())) continue;
            p.playSound(p.getLocation(),org.bukkit.Sound.BLOCK_NOTE_BLOCK_BELL,org.bukkit.SoundCategory.PLAYERS,0.32f,pitch);
            p.playSound(p.getLocation(),"newyeargate:cue."+name,org.bukkit.SoundCategory.PLAYERS,0.44f,1f);
        }
    }

    void tick() {
        if(--seconds==0) {
            cue("end",0.95f);
            message("Время вышло. Свет восстановлен без бонуса.");
            finish();
        } else refresh();
    }
    private void message(String text) {
        for(UUID id:members) {
            Player p=Bukkit.getPlayer(id);
            if(p!=null) p.sendMessage(text);
        }
    }
    void hide() {
        markers.remove();
        for(UUID id:members) {
            Player p=Bukkit.getPlayer(id);
            if(p!=null && p.getWorld().equals(sites.get(Point.EVENT_TOWER).getWorld())) p.sendMultiBlockChange(lights);
        }
    }
    private void finish() {
        hide();
        seconds=0;
        lights.clear();
        dimmed.clear();
        members.clear();
        sites.clear();
        helpers.clear();
        installed.clear();
        carrying.clear();
    }
    void reset() { finish(); played=false; }
}



