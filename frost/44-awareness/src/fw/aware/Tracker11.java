package fw.aware;

import fw.tracks.Tracks;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import northatlas.AtlasPoints;
import static fw.aware.Mastery.now;
import static fw.aware.Chapters.*;

final class Tracker11 {
    record Trace(UUID chain,Vec3 at,long expires,int id,Vec3 forward) {}
    static final class State {
        UUID selected,examining;long end,first,examAt=-1;
        final List<Trace> drops=new ArrayList<>();
        final Set<Integer> probed=new HashSet<>();
        Vec3 last;long step;int lastId,index,run;
        boolean blood,dirty;
    }
    static final Map<ServerPlayer,State> records=new IdentityHashMap<>();
    static State state(ServerPlayer p){return records.computeIfAbsent(p,a->new State());}
    static void forget(ServerPlayer p){records.remove(p);p.getPersistentData().remove("fwPursuit");}
    static double score(ServerPlayer p,Vec3 point,double r){
        Vec3 eye=p.getEyePosition(),end=point.add(0,.032,0),d=end.subtract(eye);
        if(d.lengthSqr()>r*r||d.dot(p.getLookAngle())<=0)return Double.MAX_VALUE;
        double miss=d.cross(p.getLookAngle()).length();
        if(miss>.245+d.length()*.011||!Melee.clear(p,eye,end)||Smoke.blocked(p.serverLevel(),eye,end))return Double.MAX_VALUE;
        return miss;
    }
    static Tracks.Print pick(ServerPlayer p,double r){
        var at=Tracks.near(p,r);Tracks.Print choice=null;double best=Double.MAX_VALUE;
        for(var f:at){
            double s=score(p,f.pos(),r);
            if(s<best){best=s;choice=f;}
        }
        return choice;
    }
    static Vec3 dir(Tracks.Print f){
        double a=f.dir()*Math.PI/128.;return new Vec3(Math.cos(a),0,Math.sin(a));
    }
    static boolean read(ServerPlayer p){
        if(!AtlasPoints.canUse(p)||!p.isShiftKeyDown()||!p.getMainHandItem().isEmpty())return false;
        var f=pick(p,4);
        if(Trials11.read(p,f))return true;
        if(!has(p,AGE)||f==null)return false;
        var s=state(p);long t=now(p);if(s.examAt==t)return true;s.examAt=t;
        if(!f.chain().equals(s.examining)||t-s.first>120){
            s.examining=f.chain();s.first=t;s.probed.clear();
        }
        s.probed.add(f.id());
        if(s.probed.size()>=3&&f.decoy()!=null&&has(p,FALSE_TRAIL)){
            Set<Integer> seen=new HashSet<>();
            for(var step:Tracks.near(p,24))if(step.chain().equals(s.examining)&&s.probed.contains(step.id()))seen.add(step.id());
            if(seen.size()>=3&&Tracks.erase(p.serverLevel(),f)){
                s.probed.clear();Mastery.sound(p,FALSE_TRAIL);
                ChapterFX.at(p,FALSE_TRAIL,ChapterFX.BREAK,f.pos(),12,0);
                Cloak.msg(p,"Ложная дорожка");return true;
            }
        }
        long lo=(t-f.born())/200*10;
        String[] dirs={"Восток","Юго-восток","Юг","Юго-запад","Запад","Северо-запад","Север","Северо-восток"};
        Cloak.msg(p,dirs[((f.dir()+16)/32)%8]+" · "+lo+"–"+(lo+10)+" с");
        ChapterFX.mark(p,AGE,ChapterFX.TRACK,null,33,1,f.pos(),f.pos().add(dir(f)));return true;
    }
    static boolean release(ServerPlayer p){
        var s=records.get(p);if(s==null||s.selected==null)return false;
        s.selected=null;s.last=null;s.run=0;Cloak.msg(p,"След отпущен");ChapterFX.local(p,THREAD,ChapterFX.END,1,0);return true;
    }
    static void blood(ServerPlayer p,LivingEntity x,Vec3 at,long end,Vec3 d){
        if(!has(p,SCENT))return;
        var s=state(p);
        if(s.drops.size()>=96)s.drops.remove(0);
        s.drops.add(new Trace(x.getUUID(),at,end,++s.index,d.normalize()));
    }
    static boolean clean(ServerPlayer p,Trace drop){
        var l=p.serverLevel();var b=BlockPos.containing(drop.at);
        return drop.expires>now(p)&&l.hasChunkAt(b)&&l.getFluidState(b).isEmpty()&&l.getFluidState(b.above()).isEmpty();
    }
    static boolean select(ServerPlayer p){
        State s=state(p);double r=rankOf(p,THREAD)>1?12:8;
        var f=pick(p,r);Trace hit=null;double best=f==null?Double.MAX_VALUE:score(p,f.pos(),r);
        if(has(p,SCENT))for(var d:s.drops){double off=score(p,d.at,r);if(off<best&&clean(p,d)){hit=d;best=off;}}
        if(f==null&&hit==null)return Mastery.reject(p,"Наведитесь на видимый след");
        s.blood=hit!=null;s.selected=hit!=null?hit.chain:f.chain();s.end=now(p)+300;
        s.dirty=hit==null&&f.decoy()!=null;s.last=null;s.step=0;s.lastId=0;s.run=0;
        Cloak.msg(p,"След взят");p.playNotifySound(SoundEvents.SNOW_STEP,SoundSource.PLAYERS,.65f,.73f);
        return true;
    }
    static void check(ServerPlayer p,State s,Vec3 at,Vec3 direction,int id,long t){
        if(!Melee.clear(p,p.getEyePosition(),at.add(0,.03,0))||Smoke.blocked(p.serverLevel(),p.getEyePosition(),at))return;
        ChapterFX.mark(p,THREAD,ChapterFX.TRACK,null,(int)Math.min(9,s.end-t),s.blood?2:0,at,at.add(direction));
        if(!has(p,CHASE)||!p.isSprinting()||s.dirty||s.selected.equals(p.getUUID())||p.distanceToSqr(at)>1.21||s.lastId>=id)return;
        if(s.last!=null&&at.subtract(s.last).dot(direction)<=.04)return;
        if(s.last==null||t-s.step>40||s.last.distanceToSqr(at)>5.76)s.run=0;
        s.step=t;s.last=at;s.lastId=id;
        if(++s.run>=3){
            var nbt=p.getPersistentData();
            if(nbt.getLong("fwPursuit")<=t)ChapterFX.local(p,CHASE,ChapterFX.STANCE,120,1);
            nbt.putLong("fwPursuit",t+120);
        }
    }
    static void tick(ServerPlayer p,long t){
        State s=records.get(p);if(s==null||t%5!=0)return;
        s.drops.removeIf(d->!clean(p,d));
        if(s.selected==null)return;
        if(t>=s.end||!has(p,THREAD)){release(p);return;}
        double r=rankOf(p,THREAD)>1?12:8;
        if(s.blood){
            for(var v:s.drops)if(v.chain.equals(s.selected)&&v.at.distanceToSqr(p.position())<=r*r)check(p,s,v.at,v.forward,v.id,t);
        }else for(var v:Tracks.near(p,r))if(v.chain().equals(s.selected))check(p,s,v.pos(),dir(v),v.id(),t);
    }
}
