package workshoptrial;

import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Check the game's actual resolved sound registry with the shipped client mod. */
@EventBusSubscriber(modid="frostbases_upgrade",value=Dist.CLIENT)
public final class VoiceCheck {
    private static boolean done;
    @SubscribeEvent public static void verify(ClientTickEvent.Post event){
        var m=Minecraft.getInstance();
        if(done || !Boolean.getBoolean("frostbases.checkVoices") || m.player==null || m.player.tickCount<34)return;
        done=true;
        try{
            int count=0;
            for(var key:new String[]{"sounds","voice_routes/field15","voice_index/field15"}){
                var path=ResourceLocation.parse("frostbases:"+key+".json");
                var resource=m.getResourceManager().getResourceOrThrow(path);
                try(var in=resource.openAsReader()){
                    var rows=JsonParser.parseReader(in).getAsJsonObject();
                    if(key.equals("sounds")){
                        for(String id:rows.keySet()){
                            var sound=m.getSoundManager().getSoundEvent(ResourceLocation.parse("frostbases:"+id));
                            Upgrade.check(sound!=null && sound.getWeight()>0,"silent "+id);
                            count++;
                        }
                    }else Upgrade.check(rows.size()==(key.startsWith("voice_routes")?112:123),key);
                    System.out.println("BASECOPY "+key+" "+rows.size()+" from "+resource.sourcePackId());
                }
            }
            Upgrade.check(count==487,"events "+count);
            System.out.println("BASECOPY CLIENT PASS sounds="+count);
        }catch(Throwable failure){
            System.out.println("BASECOPY FAIL client "+failure);failure.printStackTrace();
        }
    }
}
