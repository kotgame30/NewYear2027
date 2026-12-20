package fw.theatre;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Java 21 regression test. Run with or without -ea. No Minecraft libraries or account needed. */
public final class DuelTest {
    private static final Duel.Board FLOOR = (x,z) -> true;
    private static final Duel.Board WALLS = new Duel.Board() {
        public boolean clear(double x, double z) { return Math.abs(x)+.58<=11.5 && Math.abs(z)+.58<=9.5; }
        public boolean visible(double x, double z) { return Math.abs(x)+.10<=11.5 && Math.abs(z)+.10<=9.5; }
    };
    private static final List<Duel.Target> CLOSE = List.of(at(1,-3,-2.5), at(2,3,-2.5));
    private static int checks;

    private static Duel.Target at(int id, double x, double z) {
        return new Duel.Target(id, x, z, 0, 0);
    }
    private static void check(boolean ok, String what) {
        checks++;
        if (!ok) throw new AssertionError(what);
    }
    private static long count(List<Duel.Hit> hits, int index, int player) {
        return hits.stream().filter(h -> h.doll()==index && h.targetId()==player).count();
    }
    private static void advance(Duel duel, List<Duel.Target> players, int until) {
        while (duel.time() < until) duel.tick(players, FLOOR);
    }
    private static int windup(int i) { return i == 0 ? 86 : 142; }
    private static int contact(int i) { return windup(i) + (i == 0 ? 18 : 23); }

    private static void timeline() {
        Duel duel = new Duel();
        int[] totals = {0,0,0};
        for (int t = 0; t <= 210; t++) {
            List<Duel.Hit> hits = duel.tick(CLOSE, FLOOR);
            check(duel.time()==t, "clock");
            if (t==13) check(duel.doll(0).clip().equals("tug") && duel.doll(1).clip().equals("tug"), "paired pull");
            if (t==44) check(duel.doll(1).clip().equals("wake") && duel.doll(1).age()==0, "wake");
            if (t==37) check(duel.boss().warning() && duel.boss().age()==0, "opening dive");
            if (t==62) check(count(hits,2,1)==1 && duel.boss().contact(), "first boss impact");
            for (int i=0;i<2;i++) {
                Duel.Doll d = duel.doll(i);
                check(d.targetId()==i+1, "two different players");
                if (t==windup(i)) check(d.warning() && d.age()==0 && d.canCut(), "windup");
                if (t==contact(i)) {
                    check(!d.warning() && !d.canCut(), "window closes at impact");
                    check(count(hits,i,i+1)==1, "point blank "+i);
                }
                if (t==windup(i)+(i==0?54:47)) check(d.attacking(), "full recovery");
            }
            for (Duel.Hit hit : hits) {
                int i = hit.doll();
                check(i==2?duel.boss().contact():duel.doll(i).age()==(i==0?18:23), "correct strike age");
                check(hit.damage()==(i==0?9f:i==1?10f:12f), "damage");
                totals[i]++;
            }
        }
        check(totals[0]==2 && totals[1]==1 && totals[2]==2, "one hit per swing "+java.util.Arrays.toString(totals));
        System.out.println("PASS shared clock 13/37/44/62/86/104/142/165, point-blank and recovery");
    }

    private static void strikeGeometry(int i) {
        int id = i+1;
        double sx = i==0?-3:3;
        for (int mode=0;mode<5;mode++) {
            Duel duel = new Duel();
            Duel.Doll d = duel.doll(i);
            advance(duel, CLOSE, windup(i)-1);
            double aimedZ = d.z() + (i==0 ? 4.7:2.7), startZ=d.z();
            Duel.Target victim = at(id,sx,aimedZ);
            Duel.Target other = CLOSE.get(1-i);
            duel.tick(List.of(victim,other), FLOOR);
            double zx=d.zoneX(), zz=d.zoneZ(), r=d.radius();
            check(d.warning() && Math.abs(d.yaw())<1.e-5 && zx==sx, "facing +Z");
            check(Math.abs(zz-aimedZ)<=r, "target outside warning on frame zero");
            if (mode==1) victim=at(id,zx+r+0.01,zz);
            if (mode==2) victim=at(id,zx+r-0.01,zz);
            if (mode==3) victim=at(id,zx,zz+6);
            double wallAt = i==0 ? startZ+2 : startZ+0.5;
            Duel.Board board = mode==4 ? (x,z)->(z<wallAt || z>wallAt+0.5) : FLOOR;
            long total=0;
            while (duel.time()<contact(i)+2) {
                List<Duel.Hit> hits = duel.tick(List.of(victim,other,victim), board);
                total+=count(hits,i,id);
                if (d.attacking()) check(d.zoneX()==zx && d.zoneZ()==zz && d.yaw()==0, "tracking after windup");
                if (mode==4) check(d.z()<wallAt, "walked through wall");
                if (duel.time()==contact(i) && mode==0) {
                    check(i==0 ? d.z()>startZ+3.7 : d.z()==startZ, "lunge vs hammer");
                }
            }
            check(total==((mode==0 || mode==2)?1:0), "radius, late sidestep or wall: "+i+" mode "+mode);
        }
        Duel duo = new Duel();
        advance(duo, CLOSE, contact(i)-1);
        Duel.Doll d = duo.doll(i);
        Duel.Target bystander = at(9,d.zoneX()+0.3,d.zoneZ());
        List<Duel.Hit> aoe = duo.tick(List.of(CLOSE.get(i),CLOSE.get(1-i),bystander,bystander),FLOOR);
        check(count(aoe,i,id)==1 && count(aoe,i,9)==1, "one signal per victim in area");
        System.out.println("PASS doll "+i+" locked direction and circle, close/far, dodge, AOE, duplicate target, wall");
    }

    private static void cuts() {
        Duel duel = new Duel();
        check(!duel.cut(1),"idle cut");
        for (int i=0;i<2;i++) {
            advance(duel, CLOSE, contact(i)-1);
            check(duel.cut(i) && !duel.cut(i), "last chance and repeated cut");
            check(duel.doll(i).cut() && duel.doll(i).age()==0 && !duel.doll(i).canCut(), "detach immediately");
            check(duel.tick(CLOSE,FLOOR).isEmpty(), "impact damage after cut");
            check(duel.doll(i).age()==0 && duel.exposed()==(i==1), "sync cut");
        }
        int openTicks=0;
        while (duel.exposed() && duel.time()<520) {
            check(duel.doll(0).cut() && duel.doll(1).cut(), "early reattach");
            List<Duel.Hit> hits=duel.tick(CLOSE,FLOOR);
            for (Duel.Hit h:hits) check(h.doll()==2 && !duel.boss().open(),"damage from cut or vulnerable actor");
            if(duel.boss().open()) openTicks++;
        }
        check(!duel.exposed() && !duel.doll(0).cut() && !duel.doll(1).cut(), "rethread both");
        check(openTicks==48 && duel.window()==2 && duel.cycle()==1,"two short openings");
        check(!duel.doll(0).canCut() && !duel.doll(1).canCut(),"early repeat");
        while (!duel.doll(0).canCut() && duel.time()<700) duel.tick(CLOSE,FLOOR);
        check(duel.cut(0), "single cut");
        for (int i=0;i<Duel.CUT_HOLD;i++) {
            duel.tick(CLOSE,FLOOR);
            check(duel.doll(0).cut() && !duel.exposed(), "single thread hold");
        }
        duel.tick(CLOSE,FLOOR);
        check(!duel.doll(0).cut(), "single thread reattach");
        System.out.println("PASS last-tick cancel, double input, detached until return, 26+22 punish and 240 single hold");
    }

    private static void routing() {
        Duel duel = new Duel();
        List<Duel.Target> goals=List.of(at(1,-9,7),at(2,9,7));
        Duel.Board partition = (x,z) -> Math.abs(z)>0.8 || Math.abs(x)<2;
        boolean[] crossed={false,false}, landed={false,false};
        for (int t=0;t<400;t++) {
            List<Duel.Hit> hits=duel.tick(goals,partition);
            for (int i=0;i<2;i++) {
                Duel.Doll d=duel.doll(i);
                check(partition.clear(d.x(),d.z()), "partition crossed");
                if (Math.abs(d.z())<0.7 && Math.abs(d.x())<2) crossed[i]=true;
                if (count(hits,i,i+1)>0) landed[i]=true;
            }
        }
        for (int i=0;i<2;i++) check(crossed[i] && landed[i], "no route through gap for "+i+" at "+duel.doll(i).x()+","+duel.doll(i).z());
        Duel lead = new Duel();
        advance(lead,CLOSE,83);
        lead.tick(List.of(CLOSE.get(0),new Duel.Target(2,3,7,0.2,0)),FLOOR);
        check(lead.doll(1).x()>3,"warden intercept");
        Duel leave = new Duel();
        advance(leave,CLOSE,contact(0)-1);
        check(leave.tick(List.of(CLOSE.get(1)),FLOOR).isEmpty() && leave.doll(0).targetId()==2,"departed target");
        check(leave.tick(List.of(),FLOOR).isEmpty() && leave.doll(0).targetId()==-1,"empty");
        System.out.println("PASS both dolls through gap, independent goal selection, lead and departure");
    }

    private static void moving() {
        Duel duel=new Duel();
        Random rng = new Random(31);
        int[] total={0,0,0};
        int lastContact=-100;
        for (int t=0;t<5000;t++) {
            duel.phase2(t>=2500);
            List<Duel.Target> players = new ArrayList<>();
            for (int j=1;j<=2;j++) {
                double a=(t+j*160)*0.012, b=(t+j*71)*0.017;
                players.add(new Duel.Target(j,10.7*Math.cos(a),8.8*Math.sin(b),-0.1284*Math.sin(a),0.1496*Math.cos(b)));
            }
            Collections.shuffle(players,rng);
            List<Duel.Hit> hits=duel.tick(players,FLOOR);
            int contacts=duel.boss().contact()?1:0;
            for (int j=0;j<2;j++) {
                Duel.Doll d=duel.doll(j);
                if(d.attacking() && d.age()==d.impactTick()) contacts++;
                check(Math.abs(d.x())<=10.45 && Math.abs(d.z())<=8.45, "board clamp");
                check(d.targetId()!=duel.doll(1-j).targetId(),"distinct still present");
            }
            if(contacts>0) {
                check(contacts==1 && t-lastContact>=14,"pressure gap at "+t+" after "+lastContact);
                lastContact=t;
            }
            for (Duel.Hit h:hits) {
                Duel.Target victim=players.stream().filter(p->p.id()==h.targetId()).findFirst().orElseThrow();
                if(h.doll()==2) {
                    Ringleader r=duel.boss();
                    check(r.contact() && Math.hypot(r.zoneX()-victim.x(),r.zoneZ()-victim.z())<=r.radius(),"ghost dive");
                } else {
                    Duel.Doll d=duel.doll(h.doll());
                    check(d.age()==d.impactTick() && Math.hypot(d.zoneX()-victim.x(),d.zoneZ()-victim.z())<=d.radius(),"ghost hit");
                }
                total[h.doll()]++;
            }
        }
        System.out.println("PASS 5000 ticks, two moving targets, contacts >=14t apart, hits "+total[0]+"/"+total[1]+"/"+total[2]);
    }

    private static void solo() {
        int samples = 0;
        for (Duel.Board floor:List.of(FLOOR,WALLS))
        for (double x : new double[]{-11.2,-6.5,0,6.5,11.2}) {
            for (double z : new double[]{-9.2,-4.5,0,4.5,9.2}) {
                Duel duel = new Duel();
                List<Duel.Target> standing = List.of(at(17,x,z));
                boolean[] hit = new boolean[3];
                for (int t = 0; t<=240; t++) {
                    for (Duel.Hit h : duel.tick(standing,floor)) hit[h.doll()]=true;
                    for (int i=0;i<2;i++) {
                        Duel.Doll d=duel.doll(i);
                        check(floor.clear(d.x(),d.z()),"doll overlaps wall");
                    }
                    if (hit[0] && hit[1] && hit[2]) break;
                }
                check(hit[0] && hit[1] && hit[2],"one player missed at "+x+","+z);
                samples++;
            }
        }
        Duel duel = new Duel();
        List<Duel.Target> guest = List.of(at(3,0,8));
        advance(duel, guest, contact(0)-5);
        Duel.Doll d = duel.doll(0);
        double sx = d.x(), sz = d.z();
        check(duel.time()==99 && d.warning(),"last frame before leap");
        for (int j=1;j<=5;j++) {
            duel.tick(guest,FLOOR);
            double travel=Math.max(0,Math.hypot(sx-d.zoneX(),sz-d.zoneZ())-.8);
            double expected=travel*((13+j)*19./18-14)/5;
            check(Math.abs(Math.hypot(sx-d.x(),sz-d.z())-expected)<1e-5,"match authored stride "+j);
        }
        check(duel.time()==contact(0),"contact exactly on 104");
        check(Math.hypot(sx-d.x(),sz-d.z())>1.8,"real first lunge");
        System.out.println("PASS one player, "+samples+" cases (25 positions x open/walled floor), plus approach from door");
    }

    private static void boundary() {
        check(!WALLS.clear(11.2,9.2) && WALLS.visible(11.2,9.2),"edge sample misconfigured");
        for (int index=0;index<2;index++) for (int mode=0;mode<3;mode++) {
            Duel duel=new Duel();
            Duel.Doll d=duel.doll(index);
            List<Duel.Target> edge=List.of(at(1,11.2,9.2));
            while (!d.warning() && duel.time()<240) duel.tick(edge,WALLS);
            check(d.warning(),"corner never targeted");
            double cx=d.zoneX(),cz=d.zoneZ();
            while(d.age()<d.impactTick()-1) {
                check(duel.time()<300 && d.warning(),"lost locked swing");
                duel.tick(edge,WALLS);
                check(d.zoneX()==cx && d.zoneZ()==cz,"edge retarget");
            }
            if(mode==1) check(duel.cut(index),"last input refused at edge");
            List<Duel.Target> targets=mode==2?List.of(at(1,11.2,5.1)):edge;
            long hits=count(duel.tick(targets,WALLS),index,1);
            check(hits==(mode==0?1:0),"corner contact, interruption or dodge "+index+"/"+mode);
            for(int t=0;t<6;t++) check(count(duel.tick(edge,WALLS),index,1)==0,"late duplicate at edge");
        }

        // A narrow slit admits a ray, but the jump itself still has to fit.
        Duel slit=new Duel();
        advance(slit,CLOSE,85);
        Duel.Board narrow=new Duel.Board(){
            public boolean clear(double x,double z) {return z<-.9 || z>.9;}
            public boolean visible(double x,double z) {return true;}
        };
        for(int t=86;t<=106;t++) {
            List<Duel.Hit> hits=slit.tick(List.of(at(1,-3,2),CLOSE.get(1)),narrow);
            if(t==86) check(slit.doll(0).warning(),"thin sight obstructed");
            check(slit.doll(0).z()<-.9 && count(hits,0,1)==0,"body passed slit");
        }
        check(!slit.doll(0).attacking(),"blocked lunge still active");
        System.out.println("PASS separate sight/body clearance, corner hold, last-tick cut/dodge, blocked lunge");
    }

    private static void pressure() {
        List<Duel.Target> standing = List.of(at(1,0,1.8));
        Duel duel = new Duel();
        Ringleader r = duel.boss();
        ArrayList<String> pattern = new ArrayList<>();
        int lastContact = -100, windows = 0, drops = 0, openTicks = 0;
        int lastOpen = -1;
        for (int tick=0; tick<2400; tick++) {
            if (duel.cycle()>=2 && duel.window()==4 && !r.open()) duel.phase2(true);
            if (duel.phase2()) {
                duel.phase2(false);
                check(duel.phase2(),"phase rolled back");
            }
            for(int i=0;i<2;i++) if(duel.doll(i).canCut()) check(duel.cut(i),"cut once");
            List<Duel.Hit> hits=duel.tick(standing,WALLS);
            if(r.clip().equals("drop")){
                if(r.age()==0) check(duel.cycle()==++drops,"descent counter");
                check(r.zoneX()==(drops==3?3.5:0) && r.zoneZ()==0 && duel.exposed(),"landing mark");
                check(r.dropTicks()==(drops==3 ? 22 : 16),"landing duration");
            }
            if(r.open()) {
                if(r.age()==0) {
                    check(r.openTicks()==(r.clip().equals("stagger")?26:22),"opening duration");
                    check(duel.window()==++windows && tick-lastOpen>14,"new opening");
                }
                check(duel.exposed() && !r.attack() && r.y()==0,"false opening");
                lastOpen=tick;
                openTicks++;
            }
            if(r.contact()) {
                check(tick-lastContact>=14 && !r.open(),"overlapping contact");
                check(count(hits,2,1)==1,"no punishment for standing still");
                check(hits.getFirst().damage()==(r.clip().equals("dive")||r.clip().equals("thrust")?12f:11f),"bird damage");
                if(pattern.isEmpty()) check(tick==62,"double early cut skipped dive");
                pattern.add(r.clip());
                lastContact=tick;
            } else check(hits.isEmpty(),"late damage or damage from cut puppet");
            if(!duel.exposed() && duel.cycle()==3) break;
        }
        check(drops==3 && windows==6 && openTicks==144,"three complete descents");
        check(pattern.equals(List.of("dive","slash","backhand","dive","slash","thrust",
                "dive","thrust","slash","backhand")),"ground patterns "+pattern);
        System.out.println("PASS paired cuts cannot skip dive; 3 descents, 6 short openings, phases "+pattern);
    }

    // Sample the bird's collision box at the tick and between the poses the client interpolates.
    private static void clearance(double x, double y, double z) {
        double half = .525;
        check(Math.abs(x)+half<11.5 && Math.abs(z)+half<9.5 && y>=-1.e-5,"bird outside stage");
        boolean support = Math.abs(x)-half<=2.5 || Math.abs(x)+half>=4.5;
        if (support && Math.abs(z+4)<.5+half)
            check(y>=5-1.e-5 || y+2.77<=4,"beam clip x="+x+" y="+y+" z="+z);
        if (Math.abs(x)+half>=9.5 && Math.abs(z-4*Math.round(z/4))<.5+half)
            check(y+2.77<=6,"pendant clip x="+x+" y="+y+" z="+z);
    }

    private static void sweep() {
        int n=0;
        double highest=0;
        for (double tx:new double[]{-11.2,-6.8,0,6.8,11.2}) {
            for (double tz:new double[]{-9.2,-5.24,-4.75,-4,-3.3,-2.76,0,4,9.2}) {
                Duel duel=new Duel();
                Ringleader r=duel.boss();
                List<Duel.Target> stationary=List.of(at(1,tx,tz));
                boolean hit=false;
                int shears=0;
                for(int t=0;t<=420;t++) {
                    double sx=r.x(),sy=r.y(),sz=r.z();
                    if(t==14) {
                        check(duel.cut(0) && duel.doll(1).targetId()==1,"single cut interrupted partner");
                        check(duel.cut(1),"early partner cut");
                    }
                    List<Duel.Hit> hits=duel.tick(stationary,WALLS);
                    for(int i=1;i<=5;i++)
                        clearance(sx+(r.x()-sx)*i/5,sy+(r.y()-sy)*i/5,sz+(r.z()-sz)*i/5);
                    highest=Math.max(highest,r.y());
                    if(r.contact()) {
                        if(r.clip().equals("dive")) hit=count(hits,2,1)==1;
                        else shears+=(int)count(hits,2,1);
                    }
                    if(duel.cycle()>0 && !duel.exposed()) break;
                }
                check(hit && shears==2 && !duel.exposed(),"bird stalled, no pursuit at "+tx+"/"+tz);
                n++;
            }
        }
        check(highest>5.6 && highest<=5.72,"did not clear beam gaps");
        System.out.println("PASS bird "+n+" stationary aims including corners/under perch, shears, beam, lamp and wall clearance");
    }

    private static void birdGeometry() {
        for(String clip:List.of("dive","slash","backhand","thrust"))
        for(int mode=0;mode<5;mode++) {
            Duel duel=new Duel();
            Ringleader r=duel.boss();
            duel.phase2(clip.equals("thrust"));
            List<Duel.Target> atRest=List.of(at(1,0,2.7));
            advance(duel,atRest,13);
            check(duel.cut(0) && duel.cut(1),"paired input");
            while(!r.clip().equals(clip) && duel.time()<330) duel.tick(atRest,WALLS);
            check(r.warning() && r.age()==0,"missing telegraph "+clip);
            double cx=r.zoneX(),cz=r.zoneZ(),radius=r.radius(),yaw=r.yaw();
            int tick=r.impactTick();
            check(tick>=14 && radius>=1.9,"telegraph length");
            Duel.Target victim=at(1,cx+switch(mode){
                case 0 -> 0;
                case 1 -> radius+.01;
                case 2 -> radius-.01;
                default -> 1;
            },cz);
            // An intervening screen or a second visitor behind the on-screen circle.
            Duel.Board board=mode==3 ? (x,z)->(x<cx+.4 || x>cx+.7) : WALLS;
            List<Duel.Target> players=mode==4?List.of(at(7,cx,cz),victim,victim):List.of(victim,victim);
            long total=0;
            for(int t=1;t<=tick+2;t++) {
                List<Duel.Hit> hits=duel.tick(players,board);
                total+=count(hits,2,1);
                if(t<=tick && mode!=3) {
                    check(r.clip().equals(clip) && r.yaw()==yaw && r.zoneX()==cx && r.zoneZ()==cz,"turned after lock");
                    check(r.warning()==(t<tick) && r.contact()==(t==tick),"impact outside displayed tell");
                }
                if(t==tick && mode==4) check(count(hits,2,7)==1,"missing bystander");
                if(t!=tick) check(hits.isEmpty(),"extra damage outside contact");
            }
            check(total==((mode==1 || mode==3)?0:1),"radius/occlusion "+clip+" mode "+mode);
        }
        Duel duel = new Duel();
        List<Duel.Target> guest = List.of(at(1,0,7));
        advance(duel,guest,37);
        Duel.Board barrier=(x,z)->Math.abs(z)>0.5;
        while(duel.time()<85) {
            check(duel.tick(guest,barrier).stream().noneMatch(h->h.doll()==2),"dive through wall");
            check(duel.boss().z()<-.5,"crossed new wall");
        }
        System.out.println("PASS all 4 bird attacks locked circle and facing, dodge, AOE, duplicate target, wall and moving obstacle");
    }

    private static void stageGrid() {
        int samples=0, slowest=0;
        for(int x=-11;x<=11;x++) for(int z=-9;z<=9;z++) {
            Duel duel=new Duel();
            List<Duel.Target> standing=List.of(at(1,x,z));
            int seen=0;
            for(int t=0;t<=310;t++) {
                for(Duel.Hit h:duel.tick(standing,WALLS)) seen|=1<<h.doll();
                if(seen==7) { slowest=Math.max(t,slowest); break; }
            }
            check(seen==7,"unreachable floor centre "+x+"/"+z+", actors="+seen);
            samples++;
        }
        check(samples==437,"stage dimensions");
        System.out.println("PASS "+samples+" stationary floor centres, all three actors reached every centre by tick "+slowest);
    }

    private static void changes() {
        Duel duel = new Duel();
        advance(duel,CLOSE,160);
        check(duel.doll(1).warning(),"expected second attack");
        check(!duel.doll(0).cut() && duel.cut(1),"warden cut");
        int other = -1;
        for(int t=161;t<250;t++) {
            var hits=duel.tick(CLOSE,WALLS);
            check(hits.stream().noneMatch(h->h.doll()==1),"cut puppet attacked");
            if(count(hits,0,1)==1) other=t;
        }
        check(other>160,"other puppet ceased attacking");
        Duel swap = new Duel();
        advance(swap,CLOSE,37);
        Ringleader r=swap.boss();
        double x=r.zoneX(),z=r.zoneZ();
        while(swap.time()<62) {
            var hits=swap.tick(List.of(CLOSE.get(1)),WALLS);
            check(r.zoneX()==x && r.zoneZ()==z && hits.isEmpty(),"retarget or ghost hit on departure");
        }
        while(!r.warning() && swap.time()<240) swap.tick(List.of(CLOSE.get(1)), WALLS);
        check(r.warning() && r.targetId()==2,"lost remaining player");
        Duel doubles = new Duel();
        advance(doubles,CLOSE,62);
        check(doubles.boss().targetId()==1,"opening target");
        while(!doubles.boss().warning() && doubles.time()<240) doubles.tick(CLOSE,WALLS);
        check(doubles.boss().targetId()==2,"both dives chosen for one player");
        System.out.println("PASS partner pressure after single cut, no dive retarget on departure, alternate dives in duo");
    }

    private static void spread() {
        Duel duel = new Duel();
        Ringleader r = duel.boss();
        List<Duel.Target> standing = List.of(at(1,0,0));
        int[] cuts={0,0};
        double[] lastX={0,0},lastZ={0,0};
        double minMove=99, minGap=99;
        int dropAt=-1, landings=0;
        double mark=0;
        for(int tick=0;tick<2800;tick++){
            if(duel.cycle()>=1) duel.phase2(true);
            for(int i=0;i<2;i++){
                var d=duel.doll(i);
                if(d.warning() && d.age()==3){
                    double distance=Math.hypot(d.x(),d.z());
                    check(distance<3.01,"outside sword reach "+i+" d="+distance);
                    if(cuts[i]>0) {
                        double movement=Math.hypot(lastX[i]-d.x(),lastZ[i]-d.z());
                        minMove=Math.min(minMove,movement);
                        check(movement>1.0,"repeated position "+i+" after "+cuts[i]+" moves, d="+movement);
                        check(distance>(i==0?2.45:1.35),"on top of player");
                        if(duel.doll(1-i).cut()){
                            double gap=Math.hypot(lastX[1-i]-d.x(),lastZ[1-i]-d.z());
                            minGap=Math.min(gap,minGap);
                            check(gap>2.3,"puppets overlap "+gap);
                        }
                    }
                    lastX[i]=d.x(); lastZ[i]=d.z();
                    cuts[i]++;
                    check(duel.cut(i),"cut after flanking");
                }
            }
            duel.tick(standing,WALLS);
            for(int i=0;i<2;i++)check(WALLS.clear(duel.doll(i).x(),duel.doll(i).z()),"flank crossed wall");
            if(r.clip().equals("drop")) {
                if(r.age()==0) {
                    dropAt=tick;
                    double next=r.zoneX();
                    check(landings==0 ? next==0 : Math.abs(next)==3.5 && next!=mark,"change of landing");
                    mark=next;
                }
                check(!r.open() && r.zoneX()==mark && r.zoneZ()==0,"shifted or open in flight");
            }
            if(r.clip().equals("stagger") && r.age()==0){
                check(r.x()==mark && r.y()==0 && r.z()==0 && tick-dropAt==(landings==0?16:22),"mark mismatch");
                if(++landings==6) break;
            }
        }
        check(landings==6 && cuts[0]==6 && cuts[1]==6,"missing rethread");
        System.out.printf(java.util.Locale.ROOT,"PASS 6 descents, alternating Act II marks (+/-3.50), minimum new stance %.2f and pair gap %.2f, within sword reach%n",minMove,minGap);
    }

    public static void main(String[] args) {
        timeline();
        strikeGeometry(0);
        strikeGeometry(1);
        cuts();
        routing();
        moving();
        solo();
        boundary();
        pressure();
        sweep();
        birdGeometry();
        stageGrid();
        changes();
        spread();
        System.out.println("PASS Duel checks="+checks);
    }
}
