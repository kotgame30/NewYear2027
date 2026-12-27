package lynx.qa;

import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ChunkPos;

/** Adversarial fixtures on a throwaway copy. The two patrol leaders come from
 * the campaign's real post registry. Charge damage and movement are simulated
 * here so the exact shield and wave edges can be tested independently. */
final class PatrolCheck {
    final FjordTest q;
    final ServerLevel level;
    final ServerPlayer a,b;
    final List<Vec3> posts=new ArrayList<>();
    final Map<String,PathfinderMob> live=new HashMap<>();
    final Map<String,String> first=new TreeMap<>();
    final Map<String,Integer> incoming=new HashMap<>();
    int phase,since,loading;
    PatrolCheck(FjordTest test)throws Exception{
        q=test;level=q.w;
        for(var row:Files.readAllLines(Path.of("mobspots.csv"))){
            if(row.isBlank()||row.startsWith("#"))continue;
            String[] s=row.split(",");
            posts.add(new Vec3(Double.parseDouble(s[2]),Double.parseDouble(s[3]),Double.parseDouble(s[4])));
        }
        a=q.player(31);b=q.player(32);
        q.check(posts.size()==250,"post count 250");
    }
    void harm(ServerPlayer victim,Entity source,float hp){
        if(source==null)return;
        var post=source.getPersistentData().getString("spot");
        if("guard27".equals(post)||"guard14".equals(post)){
            incoming.merge(post+(victim==a?"A":"B"),1,Integer::sum);
            q.say("attempt "+post+" hp="+hp+" to="+(victim==a?"A":"B"));
        }
    }
    void at(int t){phase=t;since=q.tick;}
    void census(int variant){
        live.clear();
        for(Entity e:level.getAllEntities()){
            if(!(e instanceof PathfinderMob m)||!e.isAlive())continue;
            var n=e.getPersistentData();
            if(!n.contains("spot"))continue;
            String id=n.getString("spot");
            if(variant!=n.getInt("fwShift")||live.put(id,m)!=null)throw new AssertionError("stale or duplicate "+id);
            if(!id.equals("guard14")&&!id.equals("guard27"))m.setNoAi(true);
        }
    }
    // Choose opposite positions without modifying the floor or walls.
    void face(PathfinderMob mob){
        for(int i=0;i<16;i++){
            Vec3 d=new Vec3(1.81,0,0).yRot(i*.3926991f);
            Vec3 u=mob.position().add(d),v=mob.position().subtract(d.scale(1.27));
            q.move(a,u.x,u.y,u.z);q.move(b,v.x,v.y,v.z);
            if(level.noCollision(a)&&level.noCollision(b)&&a.hasLineOfSight(mob)&&b.hasLineOfSight(mob))return;
        }
        throw new AssertionError("no open flank");
    }
    void combat()throws Exception{
        int elapsed=q.tick-since;
        if(elapsed>560)throw new AssertionError("patrol timeout "+phase+" count="+live.size());
        if(phase==0){
            int i=(q.tick-11)*8;
            for(int j=i;j<Math.min(i+8,posts.size());j++){
                var v=posts.get(j);q.load((int)Math.floor(v.x),(int)Math.floor(v.z),0);
            }
            if(i+8>=posts.size())at(1);
            return;
        }
        if(phase==1||phase==8){
            if(elapsed%10!=0)return;
            census(phase==1?0:1);
            if(live.size()!=posts.size()){
                if(elapsed%100==0)q.say("patrol pending "+live.size());return;
            }
            q.check(true,"all 250 unique and loaded generation "+(phase==1?0:1));
            if(phase==8){
                long swaps=live.entrySet().stream().filter(e->!first.get(e.getKey()).equals(e.getValue().getType().toString())).count();
                q.check(swaps>0,"W11 rotation changed "+swaps+" posts");
                q.roof(true);
                q.check(!q.flags().containsKey("dl_echo")&&!q.flags().containsKey("dl_calm"),"D1 reset on rearm");
                q.check(q.flags().keySet().stream().anyMatch(k->k.startsWith("dl_works_")),"geometry marker survived rearm");
                q.done();return;
            }
            live.forEach((id,m)->first.put(id,m.getType().toString()));
            for(String k:List.of("guard14","guard27")){
                var m=live.get(k);
                q.check(m.hasCustomName()&&m.getPersistentData().getBoolean("dlOfficer"),"named officer "+k);
            }
            var guard=live.get("guard14");face(guard);guard.setHealth(15);
            at(2);return;
        }
        if(phase==2){
            var guard=live.get("guard14");
            if(!guard.getPersistentData().getBoolean("dlAnswered"))return;
            q.check(a.canInteractWithEntity(guard,0)&&a.hasLineOfSight(guard),"front in reach");
            float hp=guard.getHealth();
            q.check(!guard.hurt(level.damageSources().playerAttack(a),2)&&hp==guard.getHealth(),"raised shield stops frontal hit");
            q.check(b.canInteractWithEntity(guard,0)&&b.hasLineOfSight(guard),"flank in reach");
            q.check(guard.hurt(level.damageSources().playerAttack(b),2)&&guard.getHealth()<hp-2,"second player interrupts from flank");
            q.say("flank loss "+(hp-guard.getHealth()));
            at(3);return;
        }
        if(phase==3&&elapsed==19){
            q.check(incoming.isEmpty(),"flank cancelled sweep");
            var sluice=live.get("guard27");face(sluice);sluice.setHealth(14);
            at(4);return;
        }
        if(phase==4||phase==5){
            var m=live.get("guard27");
            if(!m.getPersistentData().getBoolean("dlAnswered"))return;
            if(phase==4){at(5);return;}
            if(elapsed>19&&elapsed<40)q.move(b,b.getX(),m.getY()+.94,b.getZ());
            if(elapsed!=40)return;
            q.check(incoming.getOrDefault("guard27A",0)==1,"one low wave for grounded actor");
            q.check(!incoming.containsKey("guard27B"),"jump clears wave");
            q.move(a,4017.5,74,-164.5);q.move(b,4017.5,74,-162.5);
            q.load(4019,-164,1);
            at(6);return;
        }
        if(phase==6&&elapsed==12){
            a.discard();b.discard();
            // Now traverse the real control sequence, including the sluice.
            q.party=new Party(q);q.party.skipped=q.tick-10;
        }
    }
    void resume()throws Exception{
        int t=q.tick-11-loading;
        if(phase==8){combat();return;}
        if(t==0){
            q.load(4019,-164,1);
            var cells=new HashSet<ChunkPos>();
            new trace.FreshSnow().chunks(level,cells);
            for(ChunkPos c:cells)q.load(c.getMinBlockX(),c.getMinBlockZ(),0);
            for(var p:posts)q.load((int)Math.floor(p.x),(int)Math.floor(p.z),0);
        }
        if(t==30){
            census(0);
            if(live.size()<250&&loading<500){
                if(loading%25==0)q.say("entities still streaming "+live.size());
                loading++;return;
            }
            q.roof(false);
            q.check(q.flags().getOrDefault("dl_echo",0)==2,"relay progress after actual stop and start");
            q.check(live.size()==250,"250 after reload, live="+live.size());
            live.forEach((id,m)->first.put(id,m.getType().toString()));
            for(String id:List.of("guard14","guard27"))q.check(live.get(id).getPersistentData().getBoolean("dlAnswered"),"no second special after reload "+id);
        }
        if(t==47)q.click(b,4017,74,-163,4019,75,-162);
        if(t==64){
            q.click(a,4017,74,-165,4019,75,-166);
            q.check(q.flags().containsKey("dl_calm"),"relay can finish after restart");
        }
        if(t==86){
            new trace.FreshSnow().restore(level,2);
            at(8);
        }
    }
}
