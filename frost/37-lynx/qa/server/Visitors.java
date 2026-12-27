package lynx.qa;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.Vec3;

/** Two ordinary night visitors, just as recorded during the unmodified
 * two-player walk. Check the same AI target slot before, during and after E2. */
final class Visitors {
    final FjordTest q;
    final Party g;
    Monster spider,chilled;
    Vec3 start;
    final boolean after;

    Visitors(FjordTest test)throws Exception{
        q=test;g=q.party=new Party(q);
        after=q.flags().containsKey("dl_works_3");
    }
    Monster at(String id,double x,double z){
        var type=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(id));
        if(!(type.create(q.w) instanceof Monster m))throw new AssertionError("unknown monster "+id);
        m.moveTo(x,72,z,180,0);
        q.check(q.w.noCollision(m)&&q.w.addFreshEntity(m)&&m.isAlive(),"fixture "+id);
        return m;
    }
    void tick()throws Exception{
        int t=q.tick-10-g.skipped;
        if(t<=329)g.play();
        if(t==308)q.w.setDayTime(17000);
        if(t==311){
            spider=at("minecraft:spider",4099.5,-95.5);
            chilled=at("windswept:chilled",4111.5,-95.5);
        }
        if(t==322){
            spider.setTarget(g.a);chilled.setTarget(g.b);
            q.check(g.boss()==null&&spider.getTarget()==g.a&&chilled.getTarget()==g.b,
                "before E1 both can target");
        }
        if(t==333){
            q.check(g.admitted(g.a)&&g.admitted(g.b)&&g.boss()!=null,"two admissions and the boss");
            if(after)q.check(spider.getTarget()==null&&chilled.getTarget()==null,"preexisting pursuit released");
            spider.setTarget(g.a);chilled.setTarget(g.b);
            if(!after){
                q.check(spider.getTarget()==g.a&&chilled.getTarget()==g.b,"W11 overnight interference reproduced");
                g.close();q.done();return;
            }
            q.check(spider.getTarget()==null&&chilled.getTarget()==null,"no simultaneous night aggro");
            start=chilled.position();
            spider.setCustomName(Component.literal("QA"));
            spider.setTarget(g.a);
            q.check(spider.getTarget()==g.a,"custom named body unchanged");
            spider.setTarget(null);spider.setCustomName(null);
            spider.moveTo(4105.5,72,-109.5,0,0);
            spider.setTarget(g.a);
            q.check(spider.getTarget()==g.a,"outside courtyard unchanged");
            spider.moveTo(4099.5,72,-95.5,0,0);
        }
        if(t==346){
            q.check(spider.getTarget()==null,"entered with old target and let go");
            q.check(spider.hurt(q.w.damageSources().playerAttack(g.a),1)&&spider.isAlive(),"voluntary retaliation trigger");
            spider.setTarget(g.a);
            q.check(spider.getTarget()==g.a,"attacked monster can fight back");
        }
        if(t==365){
            q.check(spider.isAlive()&&chilled.isAlive()&&chilled.getTarget()==null,"visitors retained without duplicate targeting");
            q.check(chilled.position().distanceTo(start)>.35,"visitor can walk while the lanterns are lit");
            q.move(g.a,4076.5,72,-83.5);q.move(g.b,4076.5,72,-83.5);
        }
        if(t==389){
            q.check(g.boss()==null,"no remaining participants");
            chilled.setTarget(g.a);
            q.check(chilled.getTarget()==g.a,"normal target restored after exit");
            g.close();q.done();
        }
    }
}
