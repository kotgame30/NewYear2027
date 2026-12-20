package fw.theatre;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Random;

/** Deterministic production-controller test; no game login and no client emulation. */
public final class SoloCastTest {
    private static int assertions;
    private static void must(boolean ok,String message){
        assertions++;
        if(!ok)throw new AssertionError(message);
    }
    private static final RoomPlan plan=new RoomPlan(7,6);
    private static final Duel.Board FLOOR=new Duel.Board(){
        public boolean clear(double x,double z){return plan.fits(x,z,.6);}
        public boolean visible(double x,double z){return plan.fits(x,z,.075);}
    };
    private static Duel.Target at(int id,double x,double z){return new Duel.Target(id,x,z,0,0);}
    private static void roster(){
        List<CastTable> cast=CastTable.load();
        must(cast.size()==65,"all branches including cache rooms");
        Set<String> keys=new HashSet<>(), dead=new HashSet<>();
        int count=0,solo=0;
        for(var room:cast){
            int n=room.marks().size();
            var restored=room.restored(dead::contains);
            var col=new RoomPlan(room.rx(),room.rz());
            for(int i=0;i<n;i++){
                var site=room.marks().get(i);
                must(col.fits(site.x(),site.z(),.61),"outside casting bounds");
                must(!restored[i],"fresh room starts populated");
                String key=CastTable.slotKey(room.key(),n,i);
                must(keys.add(key),"duplicate slot");
                if(site.type().elite())solo++;
                count++;
            }
            dead.add(CastTable.slotKey(room.key(),n,0));
            for(int iteration=0;iteration<2;iteration++){
                boolean[] after=room.restored(dead::contains);
                must(after[0],"defeated slot respawns after restart");
                for(int i=1;i<n;i++)must(!after[i],"survivor lost on restart");
            }
            dead.add(CastTable.clearKey(room.key()));
            for(boolean defeated:room.restored(dead::contains))must(defeated,"completed room refilled");
        }
        must(solo==2,"elite introductions");
        for(String control:List.of("mask0","mask1","mask2","rest","light1","light2")){
            String id=CastTable.lock(control);
            must(id!=null && dead.contains(CastTable.clearKey(id))&&!dead.contains(id),"collision with puzzle flag "+id);
        }
        for(String control:List.of("up","down","resume","bill","home","exit"))
            must(CastTable.lock(control)==null,"cannot block return or lift "+control);
        System.out.println("PASS baked placements="+count+" slots, 65 rooms. Two independent ledger reloads, no respawn of defeated slot, controls separate");
    }
    private static void target(int index,int mode){
        var actor=new SoloBrain(index,0,0,0);
        var profile=SoloBrain.profile(index);
        int start=profile.first(),impact=start+profile.windup();
        boolean jump=index==0;
        double distance=jump?4.1:2.4;
        double hitZ=0,markedX=0,markedZ=0;
        float heading=0;
        int contacts=0,warning=0;
        for(int tick=0;tick<=impact+12;tick++){
            var players=List.of(at(1,0,distance));
            Duel.Board board=FLOOR;
            if(tick>start)switch(mode){
                case 1->players=List.of(at(1,actor.radius()+.04,distance));
                case 2->players=List.of(at(5,0,distance));
                case 3->players=List.of(at(1,0,distance),at(1,0,distance),at(2,.1,distance));
                case 4->board=(x,z)->(z<.4||z>.8)&&FLOOR.clear(x,z);
                case 5->players=List.of();
                case 6->players=List.of(at(1,tick<impact?0:4,distance));
            }
            var hits=actor.tick(players,board);
            if(tick==start){
                must(actor.warning()&&actor.age()==0,"windup starts");
                markedX=actor.zoneX();markedZ=actor.zoneZ();heading=actor.yaw();
            }
            if(actor.warning())warning++;
            if(mode==4)must(actor.z()<.4,"passed through wall");
            if(tick>=start&&tick<=impact&&mode!=2&&mode!=4&&mode!=5){
                must(actor.yaw()==heading&&actor.zoneX()==markedX&&actor.zoneZ()==markedZ,"late rotation or moving marker");
                must(actor.age()==tick-start,"clip age");
            }
            if(tick==impact)hitZ=actor.z();
            for(var h:hits){
                must(h.doll()==index && tick==impact && actor.age()==actor.impactTick(),"wrong contact tick");
                must(h.damage()==profile.damage(),"wrong damage");
                contacts++;
            }
        }
        must(contacts==(mode==0?1:mode==3?2:0),"damage count "+mode+"/"+contacts);
        if(mode==0){
            must(warning==profile.windup(),"readable telegraph");
            must(hitZ>(jump?3:1),"physical advance");
            must(Math.hypot(actor.x(),actor.z()-hitZ)>.55,"post-contact recovery motion");
            must(profile.damage()==(jump?12f:14f)&&profile.windup()==(jump?12:15),"R3 solo timing and R2 damage");
            must(profile.hp()>=36*1.5 && profile.hp()<=36*1.8,"elite health");
            must(profile.windup()<(jump?18:23)*.75,"faster warning");
        }
    }
    private static void stress(int index){
        var ai=new SoloBrain(index,-3,0,0);
        var board=new Duel.Board(){
            public boolean clear(double x,double z){return FLOOR.clear(x,z)&&(Math.abs(x)>1||z>1.3);}
        };
        int contact=0;
        for(int tick=0;tick<430;tick++){
            contact+=ai.tick(List.of(at(1,4,-2)),board).size();
            must(board.clear(ai.x(),ai.z()),"walk through partition");
        }
        must(contact>=1,"no detour");
        var random=new Random(1203+index);
        for(int i=0;i<800;i++){
            int side=(i/8)%4;
            double x=(side==0?-6.65:side==1?6.65:random.nextDouble()*9-4);
            double z=(side==2?-5.65:side==3?5.65:random.nextDouble()*8-4);
            ai.tick(List.of(at(1,x,z)),FLOOR);
            must(FLOOR.clear(ai.x(),ai.z()),"crossed rail");
        }
    }
    private static void pacing(int i){
        var p=SoloBrain.profile(i);
        var ai=new SoloBrain(i,0,0,0);
        var ticks=new ArrayList<Integer>();
        for(int t=0;t<240;t++){
            ai.tick(List.of(at(1,0,2.1)),FLOOR);
            if(ai.attacking()&&ai.age()==0)ticks.add(t);
        }
        must(ticks.size()>=4,"not enough attacks");
        for(int t=1;t<4;t++)must(ticks.get(t)-ticks.get(t-1)==p.period()+new int[]{6,0,12}[t-1],"rhythm");
        // Illustrative unenchanted diamond armour, 20 defence and 8 toughness. No regeneration or blocking.
        double armour=Math.clamp(20-p.damage()/4.0,4.0,20.0);
        double after=p.damage()*(1-armour/25);
        must(after>3 && after<6,"unexpected armour calculation");
        System.out.printf(java.util.Locale.ROOT,
            "PASS solo part %d hp=%d raw=%.0f warning=%d first=%d intervals=%d/%d/%d diamond calculation=%.2f HP%n",
            i,p.hp(),p.damage(),p.windup(),p.first(),p.period()+6,p.period(),p.period()+12,after);
        must(Math.abs(p.radius()-(i==0?1.45:2.10)*1.5)<1e-9,"solo radius x1.5");
        var duo=new Duel();
        must(duo.doll(i).impactTick()==(i==0?18:23),"final duet affected");
    }
    public static void main(String[] args){
        roster();
        for(int i=0;i<2;i++){
            for(int mode=0;mode<7;mode++)target(i,mode);
            stress(i);pacing(i);
        }
        System.out.println("PASS SoloCastTest "+assertions+" checks, both contacts, both dodges, lock, curtain rail, wall, departure, target change and multi-hit rejection");
    }
}
