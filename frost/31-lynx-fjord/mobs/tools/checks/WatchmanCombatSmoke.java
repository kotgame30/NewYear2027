package fw.lynxlab;
import static fw.lynxlab.WatchmanCombat.*;
public class WatchmanCombatSmoke {
    static final Aim F=new Aim(0,1), B=new Aim(0,-1);
    static Target target(double d){return new Target(3,0,0,d,true,true);}
    static Input input(Target t,Aim a){return new Input(t,a,true,false);}
    static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);}
    static void run(Attack a,double dist,int miss) {
        var c=new WatchmanCombat();var launch=c.tick(input(target(dist),F));
        check(launch.attack()==a&&launch.frame()==0,"start");
        int hits=0; double last=0;
        for(int i=1;i<=(miss==0?a.repeatHit:a.repeatMiss);i++){
            Target t=i==a.impactTick?switch(miss){
                case 1->new Target(3,0,0,dist,false,true);
                case 2->target(-dist);
                case 3->new Target(4,0,0,dist,true,true);
                case 4->target(a.reach+.01);
                default->target(dist);
            }:target(dist);
            var p=c.tick(input(t,i==a.impactTick?B:F));
            if(i<=a.endTick) {
                check(p.movementScale()>0&&p.frame()>=last,"motion and time");
                last=p.frame();
            }
            if(i==a.impactTick) check(p.frame()==a.impactFrame&&p.aim().equals(F)&&p.lockAim()&&p.trail(),"contact sync");
            if(p.strike()!=null){
                hits++;check(i==a.impactTick&&p.strike().rawHp()==a.hp,"damage and timing");
                check(!c.confirmDamage(p.strike(),false),"no sparks for rejected damage");
                check(c.confirmDamage(p.strike(),true),"sparks only once on engine hit");
                check(!c.confirmDamage(p.strike(),true),"no duplicates");
            }
            if(i>a.endTick) check((p.attack()!=null)==(i==(miss==0?a.repeatHit:a.repeatMiss)),"repeat timing");
        }
        check(hits==(miss==0?1:0),"single contact or miss");
        check(a.igniteFrame<a.trailStart&&a.trailStart<a.impactFrame&&a.impactFrame<a.trailEnd,"VFX sequence");
    }
    public static void main(String[] args) {
        check(Attack.BASH.hp==5f&&Attack.SWEEP.hp==7.5f&&Attack.BASH.impactTick==11&&Attack.SWEEP.impactTick==16,"agreed balance");
        for(int i=0;i<5;i++){run(Attack.BASH,1.4,i);run(Attack.SWEEP,2.1,i);}
        var c=new WatchmanCombat();
        check(c.tick(input(target(3),F)).attack()==null,"outside range");
        check(c.tick(input(target(1.4),F)).attack()==Attack.BASH,"started");
        check(c.tick(new Input(target(1.4),F,true,true)).attack()==null,"interrupted");
        for(int i=0;i<4;i++)check(c.tick(input(target(1.4),F)).attack()==null,"cancel recovery");
        System.out.println("PASS: both attacks, hit/miss, animation + FX, recovery and interruption");
    }
}