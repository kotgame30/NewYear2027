package lynx.qa;

import java.util.*;
import java.lang.reflect.Field;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector4f;

/** Sample the real hand pose after entities and before the lantern pass.
 * The W11 fixture has no such pass, so a missing class there is expected. */
final class Carried {
    private Field batch,point,tint;
    private final Map<String,String> seen=new LinkedHashMap<>();
    private boolean disabled;
    void sample(Cast cast,RenderLevelStageEvent event){
        if(disabled||cast==null||cast.model==null||
                event.getStage()!=RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES)return;
        int frame=(cast.t-115)%60;
        if(frame!=19&&frame!=41&&frame!=57)return;
        String subject=cast.kinds[cast.index];
        boolean cold=subject.equals("lamplighter");
        if(!cold&&!subject.startsWith("watchman"))return;
        try{
            if(batch==null){
                batch=Class.forName("fw.north.FrostGlass").getDeclaredField("moving");
                point=Class.forName("fw.north.FrostGlass$Lamp").getDeclaredField("p");
                tint=point.getDeclaringClass().getDeclaredField("tint");
                batch.setAccessible(true);point.setAccessible(true);tint.setAccessible(true);
            }
            String name=subject+"-"+(frame+1);
            for(Object item:(List<?>)batch.get(null)){
                if(!tint.get(item).equals(cold?"lynx":"patrol"))continue;
                Vec3 pos=(Vec3)point.get(item);
                Vec3 a=pos.subtract(event.getCamera().getPosition());
                var screen=new Vector4f((float)a.x,(float)a.y,(float)a.z,1);
                event.getModelViewMatrix().transform(screen);
                event.getProjectionMatrix().transform(screen);
                var local=pos.subtract(cast.model.position());
                String msg=String.format(Locale.ROOT,"%.4f %.4f %.4f %.2f %.2f",local.x,local.y,local.z,
                       640*(1+screen.x/screen.w),360*(1-screen.y/screen.w));
                seen.put(name,msg);
            }
        }catch(ClassNotFoundException legacy){disabled=true;}
        catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
    }
    void report(){
        for(var row:seen.entrySet())System.out.println("LYS HAND "+row.getKey()+" "+row.getValue());
    }
}
