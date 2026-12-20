package fw.theatre;

import java.util.List;

/** Java 21 tests of the exact wing geometry and the original Duel template for comparison. See SoloCastTest for revised room actors. */
public final class RoomFightTest {
    private static int assertions;
    private static void check(boolean ok,String message){
        assertions++;
        if(!ok)throw new AssertionError(message);
    }
    private static final RoomPlan plan=new RoomPlan(6,5);
    private static Duel.Target at(int id,double x,double z){return new Duel.Target(id,x,z,0,0);}
    private static final Duel.Board FLOOR=new Duel.Board(){
        public boolean clear(double x,double z){return plan.fits(x,z,.6);}
        public boolean visible(double x,double z){return plan.fits(x,z,.075);}
    };
    private static void bounds(){
        check(plan.contains(6.49,-.1,5.49),"inside footprint");
        check(!plan.contains(6.5,0,0)&&!plan.contains(0,0,5.5),"neighbouring room");
        check(!plan.contains(0,-1,0)&&!plan.contains(0,2.8,0),"adjacent levels");
        check(!plan.contains(Double.NaN,0,0),"invalid position");
        for(double margin:new double[]{.58,.605,.5225,.565}){
            for(double x=-5;x<=5;x+=.5)for(double z=-4;z<=4;z+=.5){
                for(double velocity:new double[]{-10,-.3,.3,10}){
                    double endX=x+plan.dx(x,velocity,margin),endZ=z+plan.dz(z,-velocity,margin);
                    check(plan.fits(endX,endZ,margin-.019),"knockback must be contained");
                }
            }
        }
        check(RoomPlan.formation("rag").stream().map(RoomPlan.Part::delay).toList().equals(List.of(0,9,18)),"rag delay");
        check(RoomPlan.formation("duet").stream().map(RoomPlan.Part::type).toList().equals(List.of(RoomPlan.Type.THREAD,RoomPlan.Type.PROMPT)),"duet");
        for(var kind:List.of("rag","duet","thread","prompt","curtain","jumper","guard")){
            check(!RoomPlan.hint(kind).isBlank(),"missing cue");
            check(RoomPlan.formation(kind).stream().allMatch(p->p.type().elite()==(kind.equals("jumper")||kind.equals("guard"))),"wrong cast");
        }
        try{RoomPlan.formation("cart");throw new AssertionError("obsolete cart");}
        catch(IllegalArgumentException expected){}
    }

    private static void scenario(int index,int mode){
        Duel ai=new Duel();
        var doll=ai.enterSolo(index,0,0);
        int start=index==0?86:142,contact=start+(index==0?18:23);
        double radius=index==0?1.45:2.1;
        Duel.Target target=at(10,0,index==0?2.45:1.55);
        boolean moved=false;
        int contacts=0,damage=0;
        for(int tick=0;tick<=contact+17;tick++){
            var players=List.of(target);
            Duel.Board board=FLOOR;
            if(tick>start){
                switch(mode){
                    case 1->players=List.of(at(10,radius+.03,target.z()));
                    case 2->players=List.of(at(11,0,target.z()));
                    case 3->players=List.of(target,target,at(12,.1,target.z()));
                    case 4->board=(x,z)->(z<.4||z>.8)&&FLOOR.clear(x,z);
                    case 5->players=List.of();
                }
            }
            List<Duel.Hit> hits=ai.tickSolo(players,board);
            check(!ai.boss().attack()&&!ai.doll(1-index).attacking(),"extra actor");
            check(FLOOR.clear(doll.x(),doll.z()),"wall crossed");
            if(tick>=start&&tick<contact && mode!=2&&mode!=4&&mode!=5){
                check(doll.warning()&&doll.impactTick()==(index==0?18:23),"telegraph");
                check(Math.abs(doll.zoneZ()-target.z())<.01 || index==1&&Math.abs(doll.zoneZ()-1.05)<.01,"zone shifted");
            }
            if(tick>start&&doll.z()>.5)moved=true;
            for(var hit:hits){
                check(hit.doll()==index&&tick==contact,"wrong attack timing or binder");
                check(hit.damage()==(index==0?9f:10f),"raw damage");
                contacts++;damage+=hit.damage();
            }
        }
        check(contacts==(mode==0?1:mode==3?2:0),"victim count "+index+" "+mode+" "+contacts);
        if(mode==0)check(moved==(index==0),"lunge versus hammer");
        if(mode==0)System.out.println("PASS original Duel reference "+(index==0?"jumper":"guard")+" impact="+(contact-start)+" raw="+damage);
    }
    private static void chase(int i){
        var ai=new Duel();
        var actor=ai.enterSolo(i,-3,-2);
        int strikes=0;
        var board=new Duel.Board(){
            public boolean clear(double x,double z){return FLOOR.clear(x,z)&&(Math.abs(x)>1||z>1.3);}
        };
        for(int tick=0;tick<360;tick++){
            var hits=ai.tickSolo(List.of(at(1,4,-2)),board);
            check(board.clear(actor.x(),actor.z()),"through wall");
            strikes+=hits.size();
        }
        check(strikes>=1,"no detour or closing movement");
    }
    public static void main(String[] args){
        bounds();
        for(int i=0;i<2;i++){
            for(int j=0;j<6;j++)scenario(i,j);
            chase(i);
        }
        System.out.println("PASS RoomFightTest bounds, casts, delays, solo attack, dodge, departure, target change, double input, walls, route "+assertions);
    }
}
