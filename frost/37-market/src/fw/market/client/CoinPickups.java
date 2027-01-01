package fw.market.client;

import fw.market.CoinSounds;
import java.util.HashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Fold nearby pickups from one collector in the same tick into a single sound.
 * A trail of drops cannot start a separate voice for each item entity. */
@EventBusSubscriber(modid="frostmarket",value=Dist.CLIENT)
public final class CoinPickups {
    private static final class Burst {
        Vec3 at;
        int count,wait;
    }
    private static final HashMap<Integer,Burst> pending=new HashMap<>();
    private static ClientLevel scene;
    public static void take(ClientLevel level,int collector,Vec3 at,int count){
        if(count<=0)return;
        if(scene!=level){pending.clear();scene=level;}
        var burst=pending.computeIfAbsent(collector,id->new Burst());
        burst.at=at;
        burst.count+=Math.min(count,64);
    }
    @SubscribeEvent public static void flush(ClientTickEvent.Post event){
        if(scene==null)return;
        if(Minecraft.getInstance().level!=scene){scene=null;pending.clear();return;}
        var i=pending.values().iterator();
        while(i.hasNext()){
            var b=i.next();
            if(b.wait-- > 0)continue;
            if(b.count==0){i.remove();continue;}
            var cue=CoinSounds.Cue.PICKUP;
            scene.playLocalSound(b.at.x,b.at.y,b.at.z,cue.sound(b.count),SoundSource.PLAYERS,
                cue.volume(b.count),CoinSounds.pitch(),false);
            b.wait=b.count>3?4:2;
            b.count=0;
        }
        if(pending.isEmpty())scene=null;
    }
}
