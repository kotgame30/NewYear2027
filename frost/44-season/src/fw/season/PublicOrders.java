package fw.season;

import groundwork.CampaignLine;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.server.MinecraftServer;
import net.neoforged.fml.ModList;

/** Optional MarketEvents API 1 extension. A version without the method keeps the signal rotation.
 * No cash desk, transaction, reward or per-player state lives on this side of the contract. */
final class PublicOrders implements CampaignLine.Orders {
    private final Method signal;
    private PublicOrders(Method signal){this.signal=signal;}
    static void attach(MinecraftServer server){
        if(!ModList.get().isLoaded("frostmarket"))return;
        try{
            var type=Class.forName("fw.market.MarketEvents",false,PublicOrders.class.getClassLoader());
            var method=type.getMethod("urgent",MinecraftServer.class,String.class,String.class,long.class,boolean.class);
            if(!Modifier.isStatic(method.getModifiers()) || method.getReturnType()!=String.class ||
                type.getField("API").getInt(null)!=1)throw new IllegalStateException();
            CampaignLine.registerOrders(server,new PublicOrders(method));
            System.out.println("FW30 ORDERS READY");
        }catch(NoSuchMethodException|ClassNotFoundException absent){
            // The base market has no order handoff.
        }catch(ReflectiveOperationException|LinkageError|RuntimeException bad){Season.warn("R14");}
    }
    public boolean available(MinecraftServer server){
        return server.isSameThread() && fw.market.MarketCash.find(server)!=null;
    }
    public CampaignLine.Status signal(MinecraftServer server,long batch,boolean open){
        if(!available(server)||batch<=0)return CampaignLine.Status.DEFERRED;
        try{
            String result=(String)signal.invoke(null,server,"frostseason:freight","hoist",batch,open);
            return switch(result){
                case "open" -> CampaignLine.Status.ACTIVE;
                case "ready" -> CampaignLine.Status.READY;
                case "closed","stale" -> CampaignLine.Status.CLOSED;
                case "deferred" -> CampaignLine.Status.DEFERRED;
                default -> throw new IllegalStateException();
            };
        }catch(ReflectiveOperationException|RuntimeException|LinkageError bad){
            Season.warn("R15");return CampaignLine.Status.DEFERRED;
        }
    }
}
