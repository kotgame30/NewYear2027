package fw.season;

import com.google.gson.Gson;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Small, map-independent decorations. Entities never touch block or player storage. */
public final class Pieces {
    private static final DeferredRegister.Items ITEMS=DeferredRegister.createItems("frostseason");
    static void register(IEventBus bus){
        ITEMS.registerSimpleItem("detail",new net.minecraft.world.item.Item.Properties().stacksTo(1));
        ITEMS.register(bus);
    }
    private Pieces(){}
    private record Curve(String channel,List<com.google.gson.JsonArray> frames){}
    private record Part(int model,float[] pivot,Curve curve0,Curve curve1,int[] files,List<Part> children){}
    private record Data(Map<String,Part> markers){}
    private static final class Table {
        static final Data VALUE=read();
        private static Data read(){
            try(var stream=Pieces.class.getResourceAsStream("/assets/frostseason/parts.json")){
                if(stream==null)return null;
                return new Gson().fromJson(new InputStreamReader(stream,StandardCharsets.UTF_8),Data.class);
            }catch(RuntimeException|IOException e){return null;}
        }
    }

    private static ListTag vec(float... values) {
        var list=new ListTag();
        for(float n:values)list.add(FloatTag.valueOf(n));
        return list;
    }
    private static final class Item extends Display.ItemDisplay {
        private final UUID viewer;
        final CompoundTag state=new CompoundTag();
        final CompoundTag tr=new CompoundTag();
        Item(ServerLevel world,Vec3 at,int model,float scale,float yaw,boolean plane,UUID viewer){
            super(EntityType.ITEM_DISPLAY,world);
            this.viewer=viewer;
            var what=new CompoundTag();
            what.putString("id","frostseason:detail");
            what.putInt("count",1);
            CompoundTag components=new CompoundTag();
            components.putInt("minecraft:custom_model_data",model);
            what.put("components",components);
            state.put("item",what);
            state.putString("item_display","none");
            state.putString("billboard",plane?"vertical":"fixed");
            state.putFloat("view_range",.45f);
            state.putFloat("shadow_radius",plane?0:.18f);
            state.putFloat("shadow_strength",.23f);
            state.put("transformation",tr);
            tr.put("right_rotation",vec(0f,1f,0f,0f));
            tr.put("scale",vec(scale,scale,scale));
            pose(new Vector3f(),new Quaternionf(),0);
            moveTo(at.x,at.y,at.z,yaw,0);
            addTag("fw30_visual");
            setNoGravity(true);setInvulnerable(true);
        }
        void pose(Vector3f off,Quaternionf rot,int duration){
            tr.put("translation",vec(off.x,off.y,off.z));
            tr.put("left_rotation",vec(rot.x,rot.y,rot.z,rot.w));
            state.putInt("start_interpolation",0);
            state.putInt("interpolation_duration",duration);
            readAdditionalSaveData(state);
        }
        @Override public boolean broadcastToPlayer(ServerPlayer p){
            return (viewer==null||viewer.equals(p.getUUID())) && super.broadcastToPlayer(p);
        }
        @Override public boolean shouldBeSaved(){return false;}
        @Override public boolean saveAsPassenger(CompoundTag t){return false;}
    }
    private record Limb(Item item,Part part) {}
    public static final class Figure implements AutoCloseable {
        private final List<Item> all=new ArrayList<>(4);
        private final List<Limb> motion=new ArrayList<>(3);
        private final float scale;
        private final UUID viewer;
        private Figure(float size,UUID id){scale=size;viewer=id;}
        @Override public void close(){
            for(Item item:all)if(!item.isRemoved())item.discard();
            all.clear();motion.clear();
        }
        public boolean alive(){return !all.isEmpty()&&all.stream().noneMatch(Item::isRemoved);}
        private Item add(ServerLevel world,Vec3 at,int id,float yaw,boolean plane){
            var item=new Item(world,at,id,scale,yaw,plane,viewer);
            if(!world.addFreshEntity(item))throw new IllegalStateException("FW30 V01");
            all.add(item);return item;
        }
        public void pose(boolean returning,int tick){
            if(tick<0||tick>24||!alive())return;
            var parentOffset=new Vector3f();
            for(int i=0;i<motion.size();i++){
                var limb=motion.get(i);
                Part part=limb.part;
                Curve curve=returning?part.curve1:part.curve0;
                Vector3f v=sample(curve,tick);
                Vector3f move=new Vector3f();
                Quaternionf q=new Quaternionf();
                if(curve.channel.equals("rotation")){
                    float[] p=part.pivot;
                    var pivot=new Vector3f(p[0]-8,p[1]-8,p[2]-8).mul(scale/16f);
                    float d=(float)(Math.PI/180);
                    q.rotationXYZ(v.x*d,v.y*d,v.z*d);
                    move.set(pivot).sub(new Vector3f(pivot).rotate(q));
                }else move.set(v).mul(scale/16f);
                if(i==0)parentOffset.set(move);else move.add(parentOffset);
                limb.item.pose(move,q,tick==0?0:2);
            }
        }
        private static Vector3f sample(Curve curve,int tick){
            int last=0;
            Vector3f previous=new Vector3f();
            for(var key:curve.frames){
                int when=key.get(0).getAsInt();
                var v=key.get(1).getAsJsonArray();
                var next=new Vector3f(v.get(0).getAsFloat(),v.get(1).getAsFloat(),v.get(2).getAsFloat());
                if(when>=tick)return when==last?next:previous.lerp(next,(tick-last)/(float)(when-last));
                last=when;previous=next;
            }
            return previous;
        }
    }

    public static Figure show(ServerLevel world,Vec3 at,int index,float size,float yaw,boolean drawing){
        return show(world,at,index,size,yaw,drawing,null);
    }

    /** The normal entity tracker handles local decorations, including unload and disconnect. */
    public static Figure show(ServerLevel world,Vec3 at,int index,float size,float yaw,boolean drawing,UUID viewer){
        Figure figure=new Figure(Math.clamp(size,.2f,3.5f),viewer);
        var b=BlockPos.containing(at);
        if(!world.getChunkSource().hasChunk(b.getX()>>4,b.getZ()>>4)||!world.getWorldBorder().isWithinBounds(b))return figure;
        try{
            if(drawing)figure.add(world,at,43200+Math.floorMod(index,22),yaw,true);
            else{
                Part body=Objects.requireNonNull(Table.VALUE).markers.get(Integer.toString(Math.floorMod(index,8)));
                figure.add(world,at,body.files[0],yaw,false);
                figure.motion.add(new Limb(figure.add(world,at,body.files[1],yaw,false),body));
                if(body.children!=null)for(var part:body.children)
                    figure.motion.add(new Limb(figure.add(world,at,part.model,yaw,false),part));
            }
        }catch(RuntimeException | LinkageError ex){figure.close();Season.warn("V02");}
        return figure;
    }

    public static boolean play(ServerPlayer p,Vec3 source,int index,float gain,float tone,double radius,long seed){
        if(p==null||p.hasDisconnected()||index<1||index>18||!p.isAlive())return false;
        double d=source.distanceTo(p.getEyePosition());
        if(d>=radius||radius>36||gain<=0)return false;
        var level=p.serverLevel();
        var pos=BlockPos.containing(source);
        if(!level.getChunkSource().hasChunk(pos.getX()>>4,pos.getZ()>>4))return false;
        boolean blocked=level.clip(new ClipContext(p.getEyePosition(),source,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p))
            .getType()!=HitResult.Type.MISS;
        float volume=(float)Math.min(1,gain*(blocked?.36:1)*Math.min(1,(1-d/radius)*2.1));
        float pitch=Math.clamp(tone*(blocked?.92f:1f),.68f,1.35f);
        if(volume<.018)return false;
        var key=ResourceLocation.fromNamespaceAndPath("frostseason","n"+(index<10?"0":"")+index);
        var sound=Holder.direct(SoundEvent.createFixedRangeEvent(key,(float)radius));
        p.connection.send(new ClientboundSoundPacket(sound,SoundSource.BLOCKS,source.x,source.y,source.z,volume,pitch,seed));
        return true;
    }
}
