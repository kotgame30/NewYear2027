package fw.aware;

import java.lang.reflect.Constructor;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import northatlas.Season;
import privateatlas.PrivateAtlas;

/**
 * An ephemeral bearing for this player. Nothing is added to a Page or sent to its
 * owner, the journal, the sheet printer, the route recorder or the terrain layer.
 */
@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class FieldCompass {
    private static final UUID NONE=new UUID(0,0);
    private static final String[] HEADINGS={"север","северо-восток","восток","юго-восток","юг","юго-запад","запад","северо-запад"};
    private static int selected=-1;
    private static Object marker;
    private static boolean busy;
    private static Constructor<?> make;
    private FieldCompass(){}
    static int selected(){return selected;}
    public static boolean active(){return selected>=0;}
    public static void stop(){selected=-1;marker=null;busy=false;}
    @SubscribeEvent public static void leave(ClientPlayerNetworkEvent.LoggingOut event){stop();}
    static void seen(int mask){if(selected>=0&&(mask&1<<selected)!=0)stop();}
    static boolean held(){
        var player=Minecraft.getInstance().player;
        if(player!=null)for(var hand:InteractionHand.values()){
            var item=player.getItemInHand(hand);
            if(PrivateAtlas.book(item)&&!NONE.equals(PrivateAtlas.key(item)))return true;
        }
        return false;
    }
    static boolean choose(int id){
        if(id<0||id>=Season.SITES.length)return false;
        if(selected==id){stop();return true;}
        var s=Season.SITES[id];
        try{
            // 0.9.0 has no public factory for the package-private Folio.Stop record.
            // Resolve once on selection. Its renderer consumes the same immutable
            // object for the parchment, edge arrows, footer and held map.
            if(make==null){
                var ctor=Class.forName("privateatlas.Folio$Stop").getDeclaredConstructor(int.class,int.class,String.class);
                if(!ctor.trySetAccessible())return false;
                make=ctor;
            }
            marker=make.newInstance(s.x(),s.z(),s.name());
            selected=id;busy=false;return true;
        }catch(ReflectiveOperationException|LinkageError ex){
            com.mojang.logging.LogUtils.getLogger().warn("Field atlas bearing unavailable",ex);
            return false;
        }
    }
    public static Object fallback(UUID guide){
        if(selected<0)return null;
        var m=Minecraft.getInstance();
        if(m.player==null||m.level==null||m.level.dimension()!=Level.OVERWORLD)return null;
        busy=!NONE.equals(guide);
        return busy?null:marker;
    }
    static boolean busy(){return busy;}
    static String heading(Season.Landmark s){
        var player=Minecraft.getInstance().player;
        if(player==null||player.level().dimension()!=Level.OVERWORLD)return "На поверхности";
        double x=player.getX(),z=player.getZ();
        int d=s.distance(x,z);
        if(s.near(x,z)){
            if(player.getY()<s.y()-16)return "Рядом · поднимитесь выше";
            if(player.getY()>s.y()+16)return "Рядом · спуститесь ниже";
            return "Рядом · встаньте на поверхность";
        }
        return HEADINGS[s.octant(x,z)]+" · "+d+" бл.";
    }
}
