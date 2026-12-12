package ny;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.TextDisplay;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

final class FestivalZones {
    static final String RAID_REWARD = "raid:reward";
    private final List<TextDisplay> signs = new ArrayList<>();
    private final List<Location> positions = new ArrayList<>();
    private Location market, trader;
    private World winterWorld;

    void configure(Location market,Location trader,Location raid,Location lobby) {
        clear();
        positions.clear();
        this.market=market;
        this.trader=trader;
        winterWorld=lobby!=null && Math.abs(lobby.getX()-1680.5)<4 && Math.abs(lobby.getZ()+1726.5)<4
            ? lobby.getWorld() : null;
        if (raid!=null && raid.getWorld().equals(winterWorld)
            && raid.getX()==1803.5 && raid.getZ()==-1463.5) {
            positions.add(new Location(winterWorld,1850.5,104,-1458.5));
            positions.add(new Location(winterWorld,1818.5,80,-1397.5));
        }
    }

    boolean safeStarter(Location at) {
        if (within(at,market,18) || within(at,trader,18)) return true;
        return at.getWorld().equals(winterWorld) && Math.abs(at.getX()-1680.5)<=17
            && at.getZ()>=-1746 && at.getZ()<=-1555;
    }

    private static boolean within(Location at,Location center,int radius) {
        return center!=null && at.getWorld().equals(center.getWorld()) && at.distanceSquared(center)<=radius*radius;
    }

    static String raidState(int warning,int remaining) {
        if (warning > 0) return "Рейд через " + warning + " с · защити базу";
        if (remaining > 0) return "Рейд открыт · до закрытия " + remaining + " с";
        return "Рейд закрыт · добыча недоступна";
    }

    void refresh(String state,boolean open) {
        Component label=Component.text(state,open ? NamedTextColor.RED : NamedTextColor.AQUA)
            .append(Component.newline()).append(Component.text(state.startsWith("Соло")?"Синие метки · сигнал в центре":open?"Синие метки · внутри PvP и кража 1 монеты":"Синие метки · PvP выключено",NamedTextColor.WHITE));
        for (int i=0;i<positions.size();i++) {
            Location at=positions.get(i);
            while (signs.size()<=i) signs.add(null);
            TextDisplay display=signs.get(i);
            if (!at.isWorldLoaded() || !at.getWorld().isChunkLoaded(at.getBlockX()>>4,at.getBlockZ()>>4)) {
                if (display!=null) display.remove();
                signs.set(i,null);
                continue;
            }
            if (display==null || !display.isValid()) {
                display=at.getWorld().spawn(at,TextDisplay.class,marker-> {
                    marker.setPersistent(false);
                    marker.setBillboard(Display.Billboard.CENTER);
                    marker.setShadowed(true);
                    marker.setBrightness(new Display.Brightness(15,15));
                    marker.addScoreboardTag("newyeargate.zone.raid");
                });
                signs.set(i,display);
            }
            if (!label.equals(display.text())) display.text(label);
        }
    }

    void clear() {
        for (TextDisplay sign : signs) if (sign!=null) sign.remove();
        signs.clear();
    }
}

