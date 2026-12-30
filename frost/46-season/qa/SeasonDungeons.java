package fw.trials;
import net.minecraft.server.level.ServerPlayer;
public final class SeasonDungeons {
    public static void record(ServerPlayer p,int n,int count){
        var db=RunLedger.of(p.serverLevel());
        var d=new Dungeon[]{Dungeon.LYNX,Dungeon.THEATRE,Dungeon.GLASS}[n];
        db.entries.get(d).member(p.getUUID()).clears=count;db.setDirty();
    }
}
