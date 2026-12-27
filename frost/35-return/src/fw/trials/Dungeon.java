package fw.trials;

/** Stable save keys, also used by the private expedition journal. */
public enum Dungeon {
    THEATRE("theatre", "Театр под снегом", "Сорока", 60, -429,68,-3304),
    LYNX("watch", "Синий дозор", "Рысь", 75, 3856,124,-64),
    GLASS("glass", "Оранжерея последнего света", "Стекольщик", 90, 2168,141,-2783);

    public final String key, title, boss;
    public final int minutes,x,y,z;

    Dungeon(String key,String title,String boss,int minutes,int x,int y,int z){
        this.key=key; this.title=title; this.boss=boss; this.minutes=minutes;
        this.x=x;this.y=y;this.z=z;
    }
    long delay(){return minutes*60_000L;}
}
