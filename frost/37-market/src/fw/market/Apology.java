package fw.market;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/** A genuine remark directed at one customer gives that customer one later conversation.
 * A warning in self-defence, overhearing a joke or declining a price do not count. */
final class Apology {
    private static final String KEY="fomaWords";
    private Apology(){}
    private static boolean owes(CompoundTag history,ServerPlayer p){
        return history.contains(p.getStringUUID());
    }
    static void remember(ServerPlayer p,long after){
        Ledger.update(root->{
            var history=root.getCompound(KEY);
            history.putLong(p.getStringUUID(),after);
            root.put(KEY,history);
            return null;
        });
    }
    static boolean due(ServerPlayer p){
        var history=Ledger.data().getCompound(KEY);
        return owes(history,p)&&history.getLong(p.getStringUUID())<=Ledger.now()
            &&history.getLong("quietUntil")<=Ledger.now();
    }
    static boolean extended(){return !Ledger.data().getCompound(KEY).getBoolean("company");}
    static boolean settle(ServerPlayer p,boolean full){
        // Commit first. A stale page or a second visitor clicking during this same tick cannot
        // spend the same occasion twice, even if the shop closes before the line finishes.
        return Ledger.update(root->{
            var history=root.getCompound(KEY);
            if(!owes(history,p)||history.getLong("quietUntil")>Ledger.now()||
                history.getLong(p.getStringUUID())>Ledger.now()||full&&history.getBoolean("company"))
                return "Поговорим позже.";
            history.remove(p.getStringUUID());
            history.putLong("quietUntil",Ledger.now()+900);
            if(full)history.putBoolean("company",true);
            return null;
        })==null;
    }
}
