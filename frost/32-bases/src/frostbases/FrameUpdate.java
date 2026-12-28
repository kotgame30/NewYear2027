package frostbases;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Optional clientbound channel. Its only reference is the preceding
 * authorized picture in this very menu. Ordinary Report remains the keyframe. */
record FrameUpdate(int window,CompoundTag state) implements CustomPacketPayload {
    static final Type<FrameUpdate> TYPE=new Type<>(FrostBases.key("frame_update"));
    private static final StreamCodec<io.netty.buffer.ByteBuf,FrameUpdate> CODEC=StreamCodec.composite(
        ByteBufCodecs.VAR_INT,FrameUpdate::window,ByteBufCodecs.COMPOUND_TAG,FrameUpdate::state,FrameUpdate::new);
    @Override public Type<FrameUpdate> type(){return TYPE;}

    static void register(RegisterPayloadHandlersEvent event){
        event.registrar("b19_1").optional().playToClient(TYPE,CODEC,(update,ctx)->{
            if(!(ctx.player().containerMenu instanceof StationMenu m) ||
                m.containerId!=update.window || m.type!=PowerType.VIEWER)return;
            var frame=update.restore(m.panel);
            if(frame==null){
                // No prior frame or a missing link. Wait for the next
                // scheduled full frame without ever displaying stale data.
                frame=new CompoundTag();
                frame.putString("video","Настройка сигнала");
            }
            m.panel=frame;
        });
    }

    private static boolean follows(CompoundTag prev,CompoundTag now){
        return prev!=null && prev.contains("seq",Tag.TAG_INT) && now.contains("seq",Tag.TAG_INT) &&
            now.getInt("seq")==prev.getInt("seq")+1 &&
            now.getInt("width")==prev.getInt("width") && now.getInt("source")==prev.getInt("source") &&
            now.getBoolean("owner")==prev.getBoolean("owner") && FrameDelta.valid(prev.getByteArray("rgb"),prev.getInt("width"));
    }

    static FrameUpdate between(int window,CompoundTag prev,CompoundTag now){
        if(!follows(prev,now))return null;
        var delta=FrameDelta.encode(prev.getByteArray("rgb"),now.getByteArray("rgb"));
        if(delta==null)return null;
        var state=new CompoundTag();
        for(String key:now.getAllKeys())if(!key.equals("rgb"))state.put(key,now.get(key));
        state.putByteArray("runs",delta);
        return new FrameUpdate(window,state);
    }

    CompoundTag restore(CompoundTag prev){
        if(!follows(prev,state) || !state.contains("runs",Tag.TAG_BYTE_ARRAY) ||
            state.contains("rgb") || state.contains("dispatch"))return null;
        var old=prev.getByteArray("rgb");
        var rgb=FrameDelta.decode(old,state.getByteArray("runs"));
        if(rgb==null)return null;
        var next=new CompoundTag();
        for(String key:state.getAllKeys())if(!key.equals("runs"))next.put(key,state.get(key));
        if(rgb==old)next.put("rgb",prev.get("rgb"));
        else next.putByteArray("rgb",rgb);
        return next;
    }
}
