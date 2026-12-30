package fw.wander;

import java.lang.reflect.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Narrow, optional bridge to the same transient cast/lockout that the
 * mage-hunter saber uses in R13. Never changes unlocks or permanent player data. */
final class Silence {
    static Method find,stop,state;
    static Field end;
    static boolean ready;
    static {
        try{
            Class<?> magic=Class.forName("fw.aware.Magic"),oaths=Class.forName("fw.aware.Oaths");
            find=magic.getDeclaredMethod("of",ServerPlayer.class);stop=magic.getDeclaredMethod("breakCast");
            state=oaths.getDeclaredMethod("of",ServerPlayer.class);
            end=state.getReturnType().getDeclaredField("silence");
            find.setAccessible(true);stop.setAccessible(true);state.setAccessible(true);end.setAccessible(true);
            ready=true;
        }catch(ReflectiveOperationException|RuntimeException ex){Wanderers.LOG.warn("No R13 counterspell API",ex);}
    }
    static void strike(ServerPlayer player,int ticks){
        if(!ready)return;
        try{
            stop.invoke(find.invoke(null,player));
            Object target=state.invoke(null,player);
            end.setLong(target,Math.max(end.getLong(target),player.level().getGameTime()+ticks));
            Wanderers.notice(player,Component.literal("Глухарь  ·  Молчание").withColor(Kind.CAPERCAILLIE.color),false);
        }catch(ReflectiveOperationException|RuntimeException ex){ready=false;Wanderers.LOG.warn("Counterspell unavailable",ex);}
    }
}
