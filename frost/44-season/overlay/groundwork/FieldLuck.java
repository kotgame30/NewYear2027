package groundwork;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

final class FieldLuck {
    private static final DustParticleOptions[] TINT={
        color(.96f,.80f,.24f),color(.38f,1,.54f),color(.90f,.17f,.50f)
    };
    private static DustParticleOptions color(float r,float g,float b){return new DustParticleOptions(new Vector3f(r,g,b),1.25f);}
    private final CampaignOdds odds;
    private final FieldAct.Cue parade,lunch;
    private final List<FieldAct> acts=new ArrayList<>();
    private final Map<UUID,Scatter> threats=new HashMap<>();
    private final Integrated mod;
    private static FieldAct.Cue cue(Properties p,String id,String caption,SoundEvent sound)throws IOException{
        var text=p.getProperty(id+".text",caption).strip();
        if(text.length()>62||text.chars().anyMatch(x->Character.isISOControl(x)||x=='§'||Character.getType(x)==Character.FORMAT))
            throw new IOException("Field caption");
        String resource=p.getProperty(id+".sound","").strip();
        if(!resource.isEmpty()){
            var key=ResourceLocation.tryParse(resource);
            if(key==null||!BuiltInRegistries.SOUND_EVENT.containsKey(key))throw new IOException("Field audio");
            sound=BuiltInRegistries.SOUND_EVENT.get(key);
        }
        return new FieldAct.Cue(text,sound);
    }
    FieldLuck(Integrated main)throws IOException{
        mod=main;
        odds=new CampaignOdds(mod.settings.outcomes(),id->{
            Item item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
            return item==Items.AIR?0:new ItemStack(item).getMaxStackSize();
        });
        var p=new Properties();
        Path f=main.server.getServerDirectory().resolve("config/fw-reactions.properties");
        if(Files.exists(f)){
            if(!Files.isRegularFile(f,LinkOption.NOFOLLOW_LINKS)||Files.size(f)>8192)throw new IOException("Field cue table");
            try(var in=Files.newBufferedReader(f,StandardCharsets.UTF_8)){p.load(in);}
        }
        parade=cue(p,"parade","Примерка окончена. Ваш размер сбежал.",SoundEvents.VILLAGER_NO);
        lunch=cue(p,"lunch","Обед был до вашего прихода.",SoundEvents.PLAYER_BURP);
        System.out.println("FROST FIELD READY");
    }
    private CampaignOdds.Area area(BlockPos p){
        var level=mod.server.overworld();
        var border=level.getWorldBorder();
        double diameter=border.getSize();
        var origin=diameter>=59_000_000 ? level.getSharedSpawnPos()
             :BlockPos.containing(border.getCenterX(),0,border.getCenterZ());
        return CampaignOdds.area(p.getX(),p.getZ(),origin.getX(),origin.getZ(),diameter);
    }
    LuckyTable table(BlockPos p){return odds.at(area(p));}
    boolean open(ServerLevel w,BlockPos pos,UUID actor,int tier,LuckyTable.Row row){
        boolean allowed=CampaignLine.permitsEffect(w,pos);
        if(CampaignOdds.danger(row.effect())){
            if(allowed&&!threats.containsKey(actor))
                threats.put(actor,new Scatter(pos,actor,row.effect()==LuckyTable.Effect.FROST,tier,w));
            return true;
        }
        if(row.id().equals("fw_parade")||row.id().equals("fw_lunch")){
            boolean food=row.id().equals("fw_lunch");
            if(acts.size()<6&&allowed)acts.add(new FieldAct(w,pos,food,food?lunch:parade));
            return true;
        }
        return false;
    }
    /** Only nearby, visible, unspent sites have a subtle colour and one, two or three glints. */
    void glint(ServerLevel w,ServerPlayer p,BlockPos site){
        if(!Integrated.questAvailable(p)||!Integrated.survival(p)||p.distanceToSqr(Vec3.atCenterOf(site))>11*11||
            !w.getChunkSource().hasChunk(site.getX()>>4,site.getZ()>>4))return;
        int tier=Fortune.tier(w.getBlockState(site));
        if(tier<0)return;
        Vec3 at=Vec3.atBottomCenterOf(site).add(0,1.08,0);
        if(!Scatter.clear(w,p,p.getEyePosition(),at))return;
        int n=area(site).ordinal()+1;
        for(int k=0;k<n;k++){
            double dx=.29*(k-(n-1)*.5);
            w.sendParticles(p,TINT[tier],false,at.x+dx,at.y+.08*Math.abs(k-1),at.z,2,.014,.06,.02,.004);
        }
    }
    void tick(ServerLevel w){
        acts.removeIf(a->a.step(w));
        threats.values().removeIf(t->t.update(w));
        if(w.getServer().getTickCount()%20==0){
            for(var p:w.players())if(Integrated.survival(p))mod.glints(w,p,this);
        }
    }
    void clear(){
        for(var a:acts)a.clear();
        acts.clear();threats.clear();
    }
}
