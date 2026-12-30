package fw.aware;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import static fw.aware.Chapters.*;

final class NorthernBow {
    record Hold(ItemStack bow,InteractionHand hand,int slot,int bit,long start,Vec3 origin){}
    record Ice(long end,double strength){}
    static final Map<ServerPlayer,Hold> aiming=new IdentityHashMap<>();
    static final Map<LivingEntity,Ice> frost=new IdentityHashMap<>();
    static final net.minecraft.resources.ResourceLocation frostId=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("frosteye","rime_flight");
    static final Vec3 Y=new Vec3(0,1,0);
    static boolean begin(ServerPlayer p,InteractionHand hand,ItemStack bow){
        if(!has(p,SIGNAL)&&!has(p,AURORA))return ArrowRain.cast(p,hand,bow);
        var at=ArrowRain.target(p);if(at==null)return Mastery.reject(p,"Выберите видимую точку для сигнала");
        if(!p.level().canSeeSky(BlockPos.containing(p.getEyePosition())))return Mastery.reject(p,"Нужно открытое небо");
        for(int i=0;i<3;i++)if(Loadout.get(p,i)==RAIN){
            var h=new Hold(bow,hand,p.getInventory().selected,4<<i,Mastery.now(p),at);
            aiming.put(p,h);preview(p,h,at);return true;
        }
        return false;
    }
    static boolean high(ServerPlayer p,Vec3 at){return p.getY()-at.y>=4-.017;}
    static Vec3 delta(ServerPlayer p,Hold h,Vec3 to){
        var v=to.subtract(h.origin).multiply(1,0,1);
        return v.lengthSqr()<9||!has(p,AURORA)?Vec3.ZERO:v.normalize().scale(Math.min(8,v.length()));
    }
    static void preview(ServerPlayer p,Hold hold,Vec3 to){
        var v=delta(p,hold,to);
        int radius=v.lengthSqr()>0?2:p.isShiftKeyDown()&&has(p,NARROW)?3:5;
        var a=radius==2?hold.origin:to;
        var cue=new ChapterFX(SIGNAL,ChapterFX.SKY,p.getId(),-1,6,radius,a,a.add(v));
        cue.owner(p);
        if(has(p,SIGNAL))for(var ally:p.serverLevel().players())if(ally!=p&&Mastery.ally(p,ally)&&p.distanceToSqr(ally)<=576)cue.owner(ally);
        if(has(p,WATCH)&&high(p,a)){
            // Sample block centres, not a coarse grid: a one-block awning is still cover.
            int marked=0;
            Vec3 b=a.add(v);
            int minX=(int)Math.floor(Math.min(a.x,b.x))-radius,minZ=(int)Math.floor(Math.min(a.z,b.z))-radius;
            int maxX=(int)Math.floor(Math.max(a.x,b.x))+radius,maxZ=(int)Math.floor(Math.max(a.z,b.z))+radius;
            for(int i=minX;i<=maxX&&marked<24;i++)for(int k=minZ;k<=maxZ&&marked<24;k++){
                Vec3 probe=new Vec3(i+.5,a.y,k+.5);
                double portion=v.lengthSqr()>0?Math.clamp(probe.subtract(a).dot(v)/v.lengthSqr(),0,1):0;
                if(probe.distanceToSqr(a.add(v.scale(portion)))>radius*radius)continue;
                BlockPos bp=BlockPos.containing(probe);if(!p.level().hasChunkAt(bp))continue;
                int roof=p.level().getHeight(Heightmap.Types.MOTION_BLOCKING,i,k);
                if(roof>probe.y+1.9&&roof<p.getEyeY()+.1){
                    var top=new Vec3(probe.x,roof+.05,probe.z);
                    if(Melee.clear(p,p.getEyePosition(),top)&&!Smoke.blocked(p.level(),p.getEyePosition(),top)){
                        ChapterFX.mark(p,WATCH,ChapterFX.MARKER,null,6,radius,top,top.add(Y));marked++;
                    }
                }
            }
        }
    }
    static void stop(ServerPlayer p){
        if(aiming.remove(p)!=null)ChapterFX.local(p,SIGNAL,ChapterFX.END,1,0);
    }
    static void aim(ServerPlayer p,Hold h){
        long age=Mastery.now(p)-h.start;
        if(!Defense.valid(p)||p.getItemInHand(h.hand)!=h.bow||p.getInventory().selected!=h.slot||!Mastery.assigned(p,RAIN)
            ||p.containerMenu!=p.inventoryMenu||p.isUsingItem()||p.isSleeping()||p.isPassenger()||age>80){
            stop(p);return;
        }
        var end=ArrowRain.target(p);
        if(end==null){stop(p);Cloak.msg(p,"Сигнал отменён");return;}
        if(Mastery.held(p,h.bit)||age<2){if(age%4==0)preview(p,h,end);return;}
        stop(p);
        if(Archery.busy(p)||!Archery.funded(p,RAIN)||!Archery.ammunition(p,p.getProjectile(h.bow),1))return;
        var v=delta(p,h,end);
        if(v==Vec3.ZERO)ArrowRain.cast(p,h.hand,h.bow);
        else if(Melee.energy(p)<Archery.cost(RAIN,rankOf(p,RAIN))+10)Cloak.msg(p,"На полярную дугу нужно ещё 10 выносливости");
        else if(Melee.clear(p,p.getEyePosition(),h.origin.add(0,.15,0))&&ArrowRain.launch(p,h.hand,h.bow,h.origin,v))
            Melee.energy(p,Melee.energy(p)-10);
    }
    static void cold(ServerPlayer p,ArrowRain.Volley rain,LivingEntity x){
        if(rain==null||!rain.icy||!rain.hit.add(x.getUUID())||DefenseTargets.boss(x)||!x.isAlive())return;
        var b=x.blockPosition();var level=x.level();boolean snow=level.getBlockState(b).is(Blocks.SNOW)||level.getBlockState(b.below()).is(Blocks.SNOW_BLOCK);
        long end=Mastery.now(p)+30;
        var old=frost.get(x);
        if(old==null||old.end<=Mastery.now(p))frost.put(x,new Ice(end,snow?.20:.10));
        ChapterFX.send(p,FROST,ChapterFX.GUARD,x,30,snow?2:1,x.position(),x.position().add(Y));
    }
    static boolean melt(LivingEntity x,Ice effect){
        var a=x.getAttribute(Attributes.MOVEMENT_SPEED);if(a==null)return true;
        boolean remove=!x.isAlive()||x.level().getGameTime()>=effect.end;
        double other=0;
        if(!remove)for(var m:a.getModifiers())if(!m.id().equals(frostId)&&m.amount()<0&&
            !m.id().getPath().contains("armor")&&!m.id().getPath().contains("equipment"))other=Math.max(other,-m.amount());
        double desired=remove?0:Math.max(0,(effect.strength-other)/Math.max(.001,1-other));
        var prev=a.getModifier(frostId);
        if(prev!=null&&desired==0)a.removeModifier(frostId);
        else if(desired>0&&(prev==null||Math.abs(prev.amount()+desired)>.0001))
            a.addOrUpdateTransientModifier(new AttributeModifier(frostId,-desired,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        return remove;
    }
    static void tick(){
        for(var p:new ArrayList<>(aiming.keySet())){var h=aiming.get(p);if(h!=null)aim(p,h);}
        frost.entrySet().removeIf(entry->melt(entry.getKey(),entry.getValue()));
    }
    static void reset(){
        aiming.clear();frost.keySet().forEach(x->melt(x,new Ice(0,0)));frost.clear();
    }
}
