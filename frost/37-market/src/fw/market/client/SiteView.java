package fw.market.client;

import com.google.gson.JsonObject;
import fw.market.SiteFrame;
import java.lang.reflect.*;
import java.lang.invoke.*;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class SiteView {
    private static final Map<String,BlockPos> pins=new HashMap<>();
    private static final Map<Object,Object> props=new IdentityHashMap<>();
    private static SiteFrame atelier;
    private static final Map<String,SiteFrame> place=new HashMap<>();
    private static final List<AABB> protectedAreas=new ArrayList<>();
    public static boolean covered(BlockPos pos){
        for(var area:protectedAreas)if(area.contains(pos.getX(),pos.getY(),pos.getZ()))return true;
        return false;
    }
    private static boolean legacyDrive,roma31;
    static void clear(){atelier=null;legacyDrive=false;roma31=false;pins.clear();props.clear();place.clear();protectedAreas.clear();}
    public static boolean legacyDrive(){return legacyDrive;}
    public static BlockPos legacyMineDrive(){return roma31?new BlockPos(2901,66,-2521):new BlockPos(1605,66,-1609);}
    public static SiteFrame place(String id){return place.get(id);}
    // ClientLevel.hasChunk returns true even for the placeholder outside
    // the render area. Never request data or draw props against a missing chunk.
    static boolean loaded(net.minecraft.client.multiplayer.ClientLevel world,BlockPos pos){
        return world!=null&&world.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)!=null;
    }
    static Collection<SiteFrame> frames(){return place.values();}
    private static Constructor<?> placement;
    private static Method[] components;
    public static void accept(JsonObject obj){
        if(obj.has("closeDesk")){
            var mc=Minecraft.getInstance();var screen=mc.screen;
            if(screen==null||!screen.getClass().getName().equals("northatlas.QuestDialog"))return;
            try{
                var id=screen.getClass().getDeclaredField("npc");id.setAccessible(true);
                if(id.getInt(screen)==obj.get("closeDesk").getAsInt())mc.setScreen(null);
            }catch(ReflectiveOperationException ignored){}
            return;
        }
        Workshop.cast(obj);
        clear();legacyDrive=obj.has("legacyDrive")&&obj.get("legacyDrive").getAsBoolean();roma31=obj.has("roma31")&&obj.get("roma31").getAsBoolean();
        for(var raw:obj.getAsJsonArray("places")){
            var e=raw.getAsJsonObject();String id=e.get("id").getAsString();
            if(e.has("off")){pins.put(id,new BlockPos(900000,0,900000));continue;}
            pins.put(id,BlockPos.of(e.get("pin").getAsLong()));
            var frame=new SiteFrame(id,BlockPos.of(e.get("origin").getAsLong()),
                BlockPos.of(e.get("anchor").getAsLong()),e.get("yaw").getAsInt(),e.get("rev").getAsLong(),e.has("mode")?e.get("mode").getAsString():"client",e.has("design")?e.get("design").getAsString():"v1");
            place.put(id,frame);
            if(e.has("low")&&e.has("high"))protectedAreas.add(AABB.encapsulatingFullBlocks(
                BlockPos.of(e.get("low").getAsLong()),BlockPos.of(e.get("high").getAsLong())));
            if(id.equals("sable"))atelier=frame;
        }
    }
    public static int pin(Object site,boolean x){
        BlockPos p=pins.get(((Enum<?>)site).name().toLowerCase(Locale.ROOT));
        if(p!=null)return x?p.getX():p.getZ();
        try{
            var field=site.getClass().getDeclaredField(x?"x":"z");field.setAccessible(true);
            return field.getInt(site);
        }catch(ReflectiveOperationException bad){throw new IllegalStateException(bad);}
    }
    public static SiteFrame shop(){return atelier;}
    public static AABB bounds(){
        var f=atelier;
        int dx=roma31?-1440:0,dz=roma31?-2221:0;
        if(f==null)return new AABB(1699+dx,78,-1553+dz,1710+dx,88,-1542+dz);
        return new AABB(f.map(1699+dx,78,-1553+dz),f.map(1710+dx,88,-1542+dz));
    }
    // Placement is private in Groundwork. A generated mixin Args class must never
    // link against that type. Keep the original draw call, including its light sample.
    private static MethodHandle renderer;
    public static void draw(PoseStack stack,Minecraft mc,Vec3 camera,Object prop,float partial){
        if(atelier!=null&&!loaded(mc.level,atelier.anchor()))return;
        try{
            if(renderer==null){
                var type=prop.getClass();
                var draw=type.getEnclosingClass().getDeclaredMethod("draw",PoseStack.class,Minecraft.class,Vec3.class,type,float.class);
                draw.setAccessible(true);
                renderer=MethodHandles.lookup().unreflect(draw).asType(MethodType.methodType(void.class,
                    PoseStack.class,Minecraft.class,Vec3.class,Object.class,float.class));
            }
            var placed=prop(prop);
            if(placed!=null)renderer.invokeExact(stack,mc,camera,placed,partial);
        }catch(RuntimeException|Error bad){throw bad;}
        catch(Throwable bad){throw new IllegalStateException("Workshop drawing method",bad);}
    }
    private static Object prop(Object p){
        var f=atelier;
        if(f==null&&!Workshop.dressed("sable"))return p;
        Object hit=props.get(p);if(hit!=null)return hit;
        try{
            if(placement==null){
                var type=p.getClass();
                components=Arrays.stream(type.getRecordComponents()).map(RecordComponent::getAccessor).toArray(Method[]::new);
                for(var m:components)m.setAccessible(true);
                placement=type.getDeclaredConstructor(String.class,double.class,double.class,double.class,float.class,float.class,float.class);
                placement.setAccessible(true);
            }
            float scale=(float)components[5].invoke(p);
            if(Workshop.dressed("sable")){
                var key=(String)components[0].invoke(p);
                if(key.equals("needle_thread")||key.startsWith("bag_")&&(scale==.78F||scale==.65F))return null;
            }
            if(f==null||scale==.65F)return p; // The carried bag already follows the real model's hand.
            var v=f.map((double)components[1].invoke(p),(double)components[2].invoke(p),(double)components[3].invoke(p));
            Object shifted=placement.newInstance(components[0].invoke(p),v.x,v.y,v.z,(float)components[4].invoke(p)-f.degrees(),scale,components[6].invoke(p));
            if(props.size()<16)props.put(p,shifted);
            return shifted;
        }catch(ReflectiveOperationException e){throw new IllegalStateException("Workshop attachment",e);}
    }
}
