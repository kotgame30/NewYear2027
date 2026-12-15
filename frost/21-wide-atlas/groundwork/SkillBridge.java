package groundwork;
import java.util.function.ToIntBiFunction;
import net.minecraft.server.level.ServerPlayer;
public final class SkillBridge {
    public static ToIntBiFunction<ServerPlayer,Integer> bonus=(p,id)->0;
    public static java.util.function.Consumer<ServerPlayer> luckyAwarded=p->{};
    private static final java.util.Random POINT_RANDOM=new java.util.Random();
    static boolean pointRoll(int roll){return roll>=0 && roll<4;}
    static boolean rollPoint(){return pointRoll(POINT_RANDOM.nextInt(100));}
    public static int luckyPoints(ServerPlayer p){return Integrated.skillLuckyPoints(p);}
    private SkillBridge(){}
    public static int value(ServerPlayer p,int id){return p==null?0:bonus.applyAsInt(p,id);}
    public static boolean paused(ServerPlayer p){return Integrated.freezes(p.level());}
    public static boolean paired(ServerPlayer a,ServerPlayer b){return Integrated.skillPaired(a,b);}
}
