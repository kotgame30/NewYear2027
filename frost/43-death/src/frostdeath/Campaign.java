package frostdeath;

import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.*;
import net.neoforged.fml.ModList;

/** Public 0.9.16 gates. No calls that change skills, arena snapshots, Recovery or Talisman. */
final class Campaign {
    static final boolean DEMO=Boolean.getBoolean("frost.death.range");
    private static final boolean LUCK=ModList.get().isLoaded("luckygroundwork");
    private static final Method READY=lookup(LUCK,"groundwork.Integrated","questAvailable",ServerPlayer.class);
    private static final Method FREEZE=lookup(LUCK,"groundwork.Integrated","freezes",Level.class);
    private static final Method HELD=lookup(ModList.get().isLoaded("frostbases"),"frostbases.RaidPolicy","frozen",Level.class,BlockPos.class);
    private static Method lookup(boolean loaded,String type,String name,Class<?>... params){
        if(!loaded)return null;
        try{return Class.forName(type).getMethod(name,params);}
        catch(ReflectiveOperationException e){throw new IllegalStateException("Unsupported campaign "+name,e);}
    }
    private static boolean call(Method m,Object... args){
        try{return (boolean)m.invoke(null,args);}
        catch(ReflectiveOperationException e){throw new IllegalStateException("Campaign state unavailable",e);}
    }
    static boolean frozen(MinecraftServer s){
        return s.isPaused()||s.tickRateManager().isFrozen()||Boolean.getBoolean("frost.lodge")
            ||(LUCK&&call(FREEZE,s.overworld()));
    }
    static boolean held(Level level,BlockPos pos){return HELD!=null&&call(HELD,level,pos);}
    /** A clean, loopback-only survival copy has no campaign quests. Never active on a network
     * server, in a lodge, on a range, or without both explicit test switches. */
    static boolean practice(MinecraftServer server){
        return !DEMO&&Boolean.getBoolean("frost.death.practice")&&Boolean.getBoolean("frost.market.cashOnly")&&
            server.isDedicatedServer()&&"127.0.0.1".equals(server.getLocalIp())&&!Boolean.getBoolean("frost.fjord")&&
            !Boolean.getBoolean("frost.lodge");
    }
    static boolean eligible(ServerPlayer p){
        return !p.isFakePlayer()&&p.level()==p.server.overworld()
            &&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&!frozen(p.server)
            &&(!LUCK||call(READY,p)||practice(p.server));
    }
    static boolean present(ServerPlayer p){
        return eligible(p)&&p.isAlive()&&!p.isRemoved()&&p.connection!=null&&p.connection.isAcceptingMessages()
            &&p.server.getPlayerList().getPlayer(p.getUUID())==p;
    }
    static boolean drops(ServerPlayer p){
        return eligible(p)&&!p.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY);
    }
}
