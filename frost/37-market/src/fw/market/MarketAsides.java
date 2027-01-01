package fw.market;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
final class MarketAsides {
 private static final java.lang.reflect.Method BOARD=method("boardClosed",ServerPlayer.class), BUY=method("purchased",ServerPlayer.class,BlockPos.class);
 private static java.lang.reflect.Method method(String name,Class<?>... args){try{return Class.forName("fw.asides.Asides").getMethod(name,args);}catch(ReflectiveOperationException|LinkageError|RuntimeException e){return null;}}
 private static void invoke(java.lang.reflect.Method m,Object... args){if(m==null)return;try{m.invoke(null,args);}catch(ReflectiveOperationException|LinkageError|RuntimeException ignored){}}
 static void boardClosed(ServerPlayer p){invoke(BOARD,p);}
 static void purchased(ServerPlayer p,BlockPos npc){invoke(BUY,p,npc);}
}
