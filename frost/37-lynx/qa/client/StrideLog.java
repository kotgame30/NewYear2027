package lynx.qa;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import net.minecraft.world.entity.LivingEntity;

/** QA-only, read-only stream of the phase actually selected by the local
 * client on approach. No new events or work in the distributed game. */
final class StrideLog {
    private final StringBuilder rows=new StringBuilder("tick,actor,kind,clip,x,y,z,yaw,ground,phase\n");
    private final HashMap<String,Field> seen=new HashMap<>();
    private boolean unsupported;
    private Object get(Object subject,String name)throws ReflectiveOperationException{
        String key=subject.getClass().getName()+'.'+name;
        var field=seen.get(key);
        if(field==null){
            field=subject.getClass().getDeclaredField(name);
            field.setAccessible(true);
            seen.put(key,field);
        }
        return field.get(subject);
    }
    void sample(int tick,LivingEntity body,String kind,String clip){
        if(unsupported||(!"walk".equals(clip)&&!"run".equals(clip)))return;
        try{
            Object phase=switch(kind){
                case "lamplighter"->get(get(body,"stride"),"phase");
                case "snow_hound"->get(body,"cycle");
                case "ice","toad","watchman"->get(body,"gait");
                default->null;
            };
            if(phase instanceof Double value)rows.append(tick).append(',').append(body.getId()).append(',')
                .append(kind).append(',').append(clip).append(',').append(body.getX()).append(',')
                .append(body.getY()).append(',').append(body.getZ()).append(',').append(body.getYRot())
                .append(',').append(body.onGround()).append(',').append(value).append('\n');
        }catch(ReflectiveOperationException ex){
            // A legacy control build may not expose the new phase names.
            unsupported=true;
            System.out.println("LYS STRIDE unavailable "+ex.getMessage());
        }
    }
    void seal()throws java.io.IOException{
        Files.writeString(Path.of("shots","stride.csv"),rows);
    }
}
