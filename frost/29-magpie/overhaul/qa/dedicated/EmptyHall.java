package fw.theatre;

import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import static fw.theatre.Pilot.*;

/** Only for the disposable test mod. Skip the approach to exercise the exact 29/30 tick boundary. */
final class EmptyHall {
    private static Fight first;
    private static int pause,frame,at,tracked;
    private static float health;
    private static Bot partner;
    private static void test(boolean ok,String name){
        if(!ok)throw new IllegalStateException(name+" t="+t);
        log("verified "+name);
    }
    private static void leave(Bot player){
        player.stopUsingItem();
        w.removePlayerImmediately(player,Entity.RemovalReason.DISCARDED);
    }
    private static long actors(){
        return w.getEntitiesOfClass(Performer.class,new AABB(Theatre.SITE).inflate(20),
            a->a.isAlive()&&a.part()!=3&&!a.roomElite()).size();
    }
    private static void bar(Fight f,int count){
        test(f!=null&&f.bar.getPlayers().size()==count&&
            f.bar.getName().getString().equals("Сорока · Фаза I")&&
            Theatre.members.size()==count&&Theatre.previous.size()==count,"audience="+count);
        for(Performer a:List.of(f.bird,f.doll[0],f.doll[1])){
            if(a.hasCustomName()||a.isCustomNameVisible())throw new IllegalStateException("label");
        }
    }
    static void step()throws Exception{
        if(t==45){
            for(String gate:List.of("jump","light1","light2","lights","masks","guard","rest"))SnowPlay.complete(gate);
            w.getChunk(Theatre.SITE);
            p.teleportTo(Theatre.ORIGIN.x,Theatre.ORIGIN.y,Theatre.ORIGIN.z);
            stop();p.fallDistance=0;
            return;
        }
        if(pause==0){
            if(t>2000||!p.isAlive())throw new IllegalStateException("first window");
            if(t<50&&Theatre.fight==null)return;
            first=Theatre.fight;
            if(first.punishes==0){finalBattle();return;}
            bar(first,1);
            test(actors()==3&&first.bird.getHealth()<first.bird.getMaxHealth(),"one cast after real punish");
            pause=t;frame=first.ai.time();health=first.bird.getHealth();
            leave(p);return;
        }
        int gap=t-pause;
        if(gap==1)bar(first,0);
        if(gap==29){
            test(Theatre.fight==first&&first.ai.time()==frame&&first.bird.getHealth()==health,"no contacts for 29 empty ticks");
            p=spawn(0,Theatre.SITE);return;
        }
        if(gap>=30&&at==0){
            log("rejoin fight="+(Theatre.fight==first)+" tick="+first.ai.time()+" prior="+frame+" hp="+first.bird.getHealth()+" priorHp="+health+
                " viewer="+first.bar.getPlayers().contains(p)+" actors="+actors()+" bird="+first.bird.isRemoved()+" ghost="+first.doll[0].isRemoved()+
                " section="+w.isLoaded(Theatre.SITE)+" tracked="+(w.getEntity(first.bird.getId())==first.bird));
            if(actors()==3&&w.getEntity(first.bird.getId())==first.bird)tracked++;
            if(tracked<6){
                if(first.ai.time()!=frame||first.low()||gap>100)throw new IllegalStateException("contact before pairing");
                return;
            }
            test(first.ai.time()==frame+1&&Theatre.fight==first&&first.bird.getHealth()==health&&
                first.bar.getPlayers().contains(p)&&actors()==3,"same UUID resumes only after 6 tracked ticks, no heal");
            at=gap;
            bar(first,1);partner=spawn(1,Theatre.SITE.west(2));
        }
        if(at==0)return;
        int offset=gap-at;
        if(offset==2){
            bar(first,2);
            p.hurt(w.damageSources().fellOutOfWorld(),9999);
        }
        if(offset==4){
            test(!p.isAlive()&&Theatre.fight==first&&first.bar.getPlayers().contains(partner),"one death leaves partner in combat");
            bar(first,1);leave(p);leave(partner);
            frame=first.ai.time();
        }
        if(offset==33)test(Theatre.fight==first&&first.ai.time()==frame,"grace reset by rejoin");
        if(offset==34){
            test(Theatre.fight==null&&first.bar.getPlayers().isEmpty()&&actors()==0&&
                 first.bird.isRemoved()&&first.doll[0].isRemoved()&&first.doll[1].isRemoved()&&
                 w.getEntitiesOfClass(Performer.class,new AABB(Theatre.SITE).inflate(20)).isEmpty(),
                 "all actors, knots and bar removed at tick 30");
            p=spawn(0,Theatre.SITE);return;
        }
        if(offset>=37&&(offset>=115||actors()==3)){
            var next=Theatre.fight;
            bar(next,1);
            test(next!=first&&next.bird.getHealth()==next.bird.getMaxHealth()&&actors()==3&&
                SnowPlay.done("rest")&&!SnowPlay.done("victory")&&!Theatre.waitEmpty,
                "fresh fight after wipe with checkpoint and no reward");
            exit(true,"empty hall");
        }
    }
}
