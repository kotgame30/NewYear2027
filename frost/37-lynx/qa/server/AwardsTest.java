package lynx.qa;

import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;

/**
 * W11 first-group rules. This is a staged accounting test on a fresh copy.
 * Six synthetic bodies cross E1, four qualify, one goes offline. The other
 * deferred owner has no free space. Only the campaign may create awards.
 * The fixture sets positions and submits fixed hits. It measures neither
 * reach nor Survival DPS. It does not touch the campaign RNG or award data.
 */
final class AwardsTest {
    final Party q;
    final FjordTest r;
    final ServerPlayer lead,last,full,idle,leaver;
    ServerPlayer gone;
    final String[] roles={"lead","last","full","absent","idle","left"};
    final Map<String,String> delivered=new LinkedHashMap<>();
    int hits,won,quit;
    AwardsTest(Party group){
        q=group;r=q.r;lead=q.a;last=q.b;
        full=q.add(43);gone=q.add(44);idle=q.add(45);leaver=q.add(46);
        for(int i=0;i<36;i++)full.getInventory().setItem(i,new ItemStack(Items.COBBLESTONE,64));
    }
    List<ServerPlayer> seats(){return List.of(lead,last,full,gone,idle,leaver);}
    int count(ServerPlayer p,Item item){return p.getInventory().countItem(item);}
    Map<String,Integer> collect(ServerPlayer p){
        var items=new TreeMap<String,Integer>();
        for(var s:p.getInventory().items)if(!s.isEmpty()){
            var key=BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
            items.merge(key,s.getCount(),Integer::sum);
        }
        return items;
    }
    void inspect(boolean finalCheck){
        var party=seats();
        for(int i=0;i<party.size();i++){
            var p=party.get(i);
            String role=roles[i];
            var bag=collect(p);
            if(i<=3){
                int first=i==0?1:0;
                if(count(p,Items.POTION)!=1||count(p,Items.GOLDEN_CARROT)!=6||
                   count(p,Items.SPECTRAL_ARROW)!=18||count(p,Items.GOLDEN_APPLE)!=1+2*first||
                   count(p,Items.DIAMOND)!=2*first||bag.getOrDefault("frostlynx:lynx_stash",0)!=first)
                    throw new AssertionError(role+" unexpected W11 share "+bag);
                if(p==full&&count(p,Items.COBBLESTONE)!=27*64)
                    throw new AssertionError("Replaced owner inventory");
            }else if(!bag.isEmpty())throw new AssertionError("Paid "+role+" "+bag);
            String s=bag.toString();
            if(finalCheck&&!s.equals(delivered.get(role)))throw new AssertionError("Duplicate delivery "+role);
            if(!finalCheck)delivered.put(role,s);
            r.say("SHARE "+role+(finalCheck?" stable ":" first ")+s);
        }
    }
    void step(int t){
        if(t<=40){
            int i=0;
            for(var p:seats()){
                q.move(p,4105.5+(i%3-1)*.76,72,Math.min(-91,-118+t*.78)-i/3);
                i++;
            }
            return;
        }
        if(t==41)r.check(seats().stream().allMatch(q::admitted)&&q.boss()!=null,"six entries, one Lynx");
        if(won==0){
            if(t>600)throw new AssertionError("Accounting test timeout "+hits);
            if(t%12!=0)return;
            var boss=q.boss();
            if(boss==null)throw new AssertionError("Missing Lynx");
            float hp=boss.getHealth();
            var actor=switch(hits){case 0->leaver;case 1->gone;case 2->full;default->hp<=35?last:lead;};
            float damage=hits<3?16:hp<=35?50:Math.min(70,hp-16);
            if(!actor.hasLineOfSight(boss)||!boss.hurt(q.w.damageSources().playerAttack(actor),damage))return;
            r.say("AWARD_HIT "+actor.getGameProfile().getName()+" "+hp+" -> "+boss.getHealth());
            if(actor==leaver)q.move(leaver,4012.5,72,-139.5);
            if(actor==gone){quit=t;q.remove(gone);}
            hits++;
            if(lead.getTags().contains("trace_lynx_won")||last.getTags().contains("trace_lynx_won")){
                r.check(actor==last&&quit>0&&t-quit<400,"finisher differs from contributor, recent disconnect");
                won=t;
            }
        }else if(t-won==40){
            r.check(count(lead,Items.DIAMOND)==2&&count(last,Items.DIAMOND)==0,"only top contributor receives bonus");
            r.check(count(full,Items.COBBLESTONE)==36*64&&collect(full).size()==1,"full backpack intact until free space");
            r.check(gone.isRemoved()&&gone.getInventory().isEmpty(),"disconnected actor not paid in the void");
            r.check(idle.getInventory().isEmpty()&&leaver.getInventory().isEmpty(),"idling and voluntary exit ineligible");
            for(int i=0;i<9;i++)full.getInventory().setItem(i,ItemStack.EMPTY);
            gone=q.add(44);
        }else if(t-won==110)inspect(false);
        else if(t-won==183){
            inspect(true);q.close();r.done();
        }
    }
}
