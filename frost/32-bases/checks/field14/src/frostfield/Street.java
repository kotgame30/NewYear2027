package frostfield;

import frostbases.EquipmentSeries;
import frostbases.EquipmentSeries.Signal;
import frostbases.PracticeBench;
import frostbases.PowerNode;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import static net.minecraft.ChatFormatting.*;

/** Street 16 exists only in the sealed single-player exhibition copy.
 * The client shares immutable drawings and snapshots, never server objects. */
final class Street {
    private Street(){}
    static final boolean ENABLED=Boolean.getBoolean("frostbases.street16") && Exercises.ENABLED && !Exercises.EMERGENCY;
    static final boolean BAKE=ENABLED && Boolean.getBoolean("frostbases.streetBake");
    static final int AXIS=139;
    static final String[] STYLES={"НИИ «Мороз»","Грю","Фуфелшмертц"};
    static final String[] CONTROL={"Повтор","Серия","Звук","Роль"};
    static final String[] DISTRICTS={"Проходная","Сигнализация","Наблюдение","Огневой рубеж",
        "Вентиляция","Гидравлика","Двери","Энергоцех","Мастерская","Полевая школа","Три мастерские","На слух"};
    static int district(int row){
        return row>=40?11:row<4?0:row<8?1:row<11?2:row<15?3:row<18?4:row<20?5:row<23?6:row<29?7:row<32?8:row<36?9:10;
    }
    record Bay(int id,String plan,String title,String role,String kit,int style,int z,int half,int x,int side,
               BlockPos device,List<Signal> cues,String shortText,String manual) {
        String sheet(){return "s_"+plan;}
        boolean tour(){return plan.startsWith("mix_");}
        String key(){return KEYS[id];}
        boolean voiceButton(){return tour() || key().equals("horn") || key().equals("dummy");}
        int row(){return id/2;}
        String number(){return id<9?"0"+(id+1):Integer.toString(id+1);}
        float yaw(){return side* -90f;}
        String location(){return (side<0?"Слева":"Справа")+" · "+DISTRICTS[district(row())];}
        BlockPos button(int i){return new BlockPos(x-side,61,z+3+i);}
        double depth(double px){return (px-x-.5)*side;}
        boolean isCourse(){return !role.equals("owner") && !role.equals("crew");}
        boolean comparison(){return plan.startsWith("compare_");}
        String finishName(int style){return comparison()?"Все три серии":STYLES[style-1];}
        boolean lane(){return row()>=11 && row()<=14 || key().equals("dummy");}
        boolean contains(net.minecraft.world.entity.player.Player p){
            double u=depth(p.getX());
            return u>-.55 && u<=(side>0?24.55:14.55) && Math.abs(p.getZ()-z-.5)<=half+.5;
        }
    }
    private static int i(String[] r,int n){return Integer.parseInt(r[n]);}
    static final List<Bay> ALL=read();
    private static final String[] KEYS=ALL.stream().map(b->b.tour()?b.plan.substring(4):b.plan).toArray(String[]::new);
    private static List<Bay> read(){
        var out=new ArrayList<Bay>();
        try(var stream=Objects.requireNonNull(Street.class.getResourceAsStream("/street16.tsv"));
            var r=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))){
            for(String s;(s=r.readLine())!=null;){
                if(s.isBlank())continue;
                var a=s.split("\\t",-1);
                int n=out.size(),dir=i(a,8);
                var b=new Bay(n,a[0],a[1],a[2],a[3],i(a,4),i(a,5),i(a,6),i(a,7),dir,
                    new BlockPos(i(a,9),i(a,10),i(a,11)),
                    Arrays.stream(a[12].split(",")).map(Signal::valueOf).toList(),a[13],a[14]);
                if(a.length!=15 || dir!=(n%2==0?-1:1) || b.x!=AXIS+4*dir || b.half<7 || b.half>10 ||
                    b.style<1 || b.style>3 || b.z>PracticeBench.STREET_MAX || b.z<PracticeBench.STREET_MIN || b.cues.isEmpty() ||
                    n%2==1 && out.get(n-1).z!=b.z)throw new IOException("Street sheet "+n);
                out.add(b);
            }
            if(out.size()!=92)throw new IOException("Street index incomplete");
        }catch(IOException e){throw new UncheckedIOException(e);}
        return List.copyOf(out);
    }
    static Bay lookup(String key){
        if(key.equals("vault"))key="core";
        for(var b:ALL)if(b.plan.equals(key))return b;
        return null;
    }
    // The six rows of the listening walk were added at the other
    // end of the road. Stable Z order keeps the left bay first and
    // avoids a full search on both the simulation and render threads.
    static final List<Bay> BY_Z=ALL.stream().sorted(Comparator.comparingInt(Bay::z)).toList();
    static int first(double z){
        int lo=0,hi=BY_Z.size();
        while(lo<hi){
            int mid=(lo+hi)>>>1;
            if(BY_Z.get(mid).z<z)lo=mid+1;else hi=mid;
        }
        return lo;
    }
    static int nearest(double z){
        int i=first(z-.5);
        if(i==0)return BY_Z.getFirst().row();
        var a=BY_Z.get(i-1);
        if(i==BY_Z.size())return a.row();
        var b=BY_Z.get(i);
        double da=Math.abs(a.z+.5-z),db=Math.abs(b.z+.5-z);
        return da<db?a.row():da>db?b.row():Math.min(a.row(),b.row());
    }
    private static ServerPlayer visitor;
    private static int current=-1,inside=-1,loaded=-1;
    private static int[] finishes=new int[ALL.size()],roles=new int[ALL.size()];
    private static long cooldown;
    private static boolean prepared,locker;
    private static int apron;
    private static PracticeBench.Run run;
    private static PracticeBench.Trial trial;
    private static int lastCourse=-1,shownFeet;
    private static boolean pit,cleaned;
    private static PracticeBench.Result shownResult;
    private static StreetRunner race;
    private static Bay redraw;
    private static int shownShots,shownHits;
    private static float shownLoss;
    private static float lowest;
    private static final String[] results=new String[ALL.size()];
    private static volatile Panel panel;
    record Panel(int current,int inside,int[] finishes,int[] roles,String[] results,boolean guest,int loaded){}
    static Panel view(){return panel;}
    static boolean active(){return ENABLED && panel!=null;}
    static boolean allowed(ServerPlayer p){
        return ENABLED && p!=null && p.getServer()!=null && FieldTravel.permitted(p.getServer(),p)
            && p.getTags().contains("street16") && p.getTags().contains("field15")
            && PracticeBench.shelter(p)!=null;
    }
    static void clear(){
        visitor=null;panel=null;inside=current=loaded=-1;run=null;trial=null;lastCourse=-1;cooldown=0;
        if(race!=null)race.release();
        race=null;redraw=null;prepared=false;apron=0;
        Arrays.fill(results,"");
    }
    private static void publish(){
        // Once published, arrays belong to that snapshot forever. A
        // change to the result board never has to recopy all the kits.
        var old=panel;
        var skins=old!=null && Arrays.equals(old.finishes,finishes)?old.finishes:finishes.clone();
        var jobs=old!=null && Arrays.equals(old.roles,roles)?old.roles:roles.clone();
        var scores=old!=null && Arrays.equals(old.results,results)?old.results:results.clone();
        panel=new Panel(current,inside,skins,jobs,scores,visitor!=null && PracticeBench.visitor(visitor),loaded);
    }
    private static final String BUILT="s16_row_", SKIN="s16_skin_";
    private static void init(ServerPlayer p){
        clear();visitor=p;
        finishes=new int[ALL.size()];roles=new int[ALL.size()];
        for(var b:ALL){
            finishes[b.id]=b.style;
            for(int i=1;i<=3;i++)if(p.getTags().contains(SKIN+b.id+"_"+i))finishes[b.id]=i;
        }
        PracticeBench.enterCourse(p,false,true);
        var core=lookup("core");
        // A save can resume a kilometre from the vault. Its own entry
        // and rebuild paths both apply the finish with the chunk loaded.
        if(p.serverLevel().hasChunkAt(core.device))PracticeBench.finish(p,Exercises.skin(finishes[core.id]));
        for(var b:ALL)if(b.lane() && p.getTags().contains(StreetRunner.REDRAW+b.id))redraw=b;
        StreetKit.start(p);
    }
    private static void build(ServerPlayer p,UUID home,Bay b){build(p,home,b,false);}
    private static void build(ServerPlayer p,UUID home,Bay b,boolean target){
        var style=Exercises.skin(finishes[b.id]);
        String sheet=target && b.key().equals("dummy")?b.sheet()+"_range":b.sheet();
        Plots.set(p,home,style,true,target,sheet);
        if(b.key().equals("core"))PracticeBench.finish(p,style);
        if(b.key().equals("last_seal"))PracticeBench.installedSeal(p);
        var w=p.serverLevel();
        if(!(w.getBlockEntity(b.device) instanceof PowerNode) &&
            !Set.of("core","decoy_lens").contains(b.key()))throw new IllegalStateException("Missing device at "+b.key()+" "+b.device);
    }
    static void ready(ServerPlayer p,int row){
        if(row<0 || row>=ALL.size()/2 || p.getTags().contains(BUILT+row))return;
        var home=PracticeBench.shelter(p);if(home==null || !allowed(p))return;
        if(row==40)Plots.set(p,home,EquipmentSeries.STANDARD,true,false,"road_front");
        Plots.set(p,home,EquipmentSeries.STANDARD,true,false,"road_"+row);
        for(int i=2*row;i<=2*row+1;i++)build(p,home,ALL.get(i));
        p.addTag(BUILT+row);
    }
    // Only during preparation of a fresh, private template. The normal
    // profile never walks, tickets, forces or retains chunks here. Leave
    // real terrain at viewing distance from both ends of a quick jump.
    private static final boolean TEMPLATE=BAKE && !Boolean.getBoolean("frostbases.streetVisit");
    private static final int LOW_Z=(ALL.stream().mapToInt(b->b.z-b.half).min().orElseThrow()>>4)-11;
    private static final int HIGH_Z=(Math.max(184,ALL.stream().mapToInt(b->b.z+b.half).max().orElseThrow())>>4)+11;
    private static boolean terrain(ServerPlayer p){
        int total=HIGH_Z-LOW_Z+1;
        if(apron<total){
            int z=HIGH_Z-apron;
            int center=AXIS>>4;
            for(int i=-12;i<=12;i++)p.serverLevel().getChunk(center+((apron&1)==0?i:-i),z);
            ++apron;
            if(apron%16==0 || apron==total)System.out.println("STREET16 surroundings "+apron+"/"+total);
            return false;
        }
        // Give generation, lighting and unload callbacks time to settle.
        return ++apron>total+45;
    }
    private static void nextRows(ServerPlayer p,int row){
        // Pre-built releases skip this entirely. A new copy without the
        // bake pass assembles ahead of the walk, one pair at a time.
        if(prepared)return;
        ready(p,row);
        for(int n=1;n<=(BAKE?ALL.size()/2:4);n++){
            for(int r:new int[]{row+n,row-n})if(r>=0 && r<ALL.size()/2 && !p.getTags().contains(BUILT+r)){
                ready(p,r);return;
            }
        }
        if(TEMPLATE && !terrain(p))return;
        prepared=true;
        if(BAKE)System.out.println("STREET16 prepared "+ALL.size()+" bays");
    }
    private static void finishRace(ServerPlayer p){
        if(race!=null){
            race.release();race=null;
        }
        if(redraw!=null && !redraw.contains(p)){
            var b=redraw;
            build(p,PracticeBench.shelter(p),b);
            p.removeTag(StreetRunner.REDRAW+b.id);
            redraw=null;
        }
    }
    private static void startRace(ServerPlayer p,Bay b,boolean across){
        if(!b.lane())return;
        if(inside>=0 || p.distanceToSqr(new Vec3(AXIS+.5,61,b.z+.5))>55){
            message(p,"Для запуска отойди к воротам на улицу и встань напротив мишени.",YELLOW);
            return;
        }
        if(race!=null && race.bay==b){
            finishRace(p);results[b.id]="Забег окончен. Полоса свободна.";return;
        }
        finishRace(p);
        if(redraw!=null){
            message(p,"Освободи полосу у стенда "+redraw.number()+".",YELLOW);
            return;
        }
        StreetAudition.cancel();
        Exercises.episode++;
        redraw=b;p.addTag(StreetRunner.REDRAW+b.id);
        build(p,PracticeBench.shelter(p),b,true);
        race=new StreetRunner(b,across,p.getMainHandItem().is(net.minecraft.world.item.Items.SHIELD));
        results[b.id]=race.score;
    }
    private static void advanceRace(ServerPlayer p){
        if(race==null){
            if(redraw!=null)finishRace(p);
            return;
        }
        var b=race.bay;
        if(Math.abs(p.getZ()-b.z)>27 || b.depth(p.getX())< -10){
            finishRace(p);results[b.id]="Забег остановлен";publish();return;
        }
        boolean done=race.step(p);
        String score=race.score;
        if(done){
            finishRace(p);
            if(redraw!=null)score+=" · Выйди к пульту";
        }
        if(!score.equals(results[b.id])){results[b.id]=score;publish();}
    }
    private static void healthy(ServerPlayer p){
        p.setHealth(p.getMaxHealth());p.removeAllEffects();p.clearFire();p.setTicksFrozen(0);
        p.getFoodData().setFoodLevel(20);p.getFoodData().setSaturation(10f);
        p.setAirSupply(p.getMaxAirSupply());
    }
    private static void exit(ServerPlayer p){
        if(inside<0)return;
        record(p);
        // Fire and blindness on the pavement spoil the next experiment.
        // Real injury stays visible in the report at the exit.
        if(ALL.get(inside).isCourse() && p.isAlive())healthy(p);
        PracticeBench.enterCourse(p,false,false);
        run=null;trial=null;inside=-1;
        publish();
    }
    private static void watchFloor(ServerPlayer p,Bay b){
        trial=redraw!=b && b.isCourse() && PracticeBench.visitor(p)?PracticeBench.observeTrap(p,b.device):null;
        shownResult=PracticeBench.Result.NONE;
        shownFeet=0;cleaned=pit=false;
    }
    private static boolean reportFloor(ServerPlayer p){
        var result=trial.result();
        int feet=trial.prints();
        boolean clean=trial.washed();
        boolean below=pit || p.getY()<57 && ALL.get(inside).contains(p);
        float loss=Math.max(0,p.getMaxHealth()-lowest);
        if(result==shownResult && clean==cleaned && feet==shownFeet && below==pit && loss==shownLoss)return false;
        shownFeet=feet;cleaned=clean;shownResult=result;pit=below;shownLoss=loss;
        String note=switch(result){
            case BRACED->below?"Щит смягчил удар · падение":"Удар пришёлся в щит";
            case PUSHED->below?"Сброс в приямок":"Удар толкателя";
            case FALLEN->"Провал под настил";
            case PAINTED->(clean?"Краска смыта":"Попадание")+" · следов "+feet;
            case CLOSED->"Решётка перекрыла путь";
            case LIFTED->"Скоба поднята вручную";
            case HURT->"Зубцы задели тебя";
            case SLOWED->ALL.get(inside).key().equals("snare")?"Петля замедлила шаг":"Снежок замедлил шаг";
            case MISSED->"Механизм сработал мимо";
            default->"";
        };
        results[inside]=loss>.005f?note+" · урон "+hearts(loss)+" ♥":note;
        return true;
    }
    private static boolean record(ServerPlayer p){
        if(inside<0)return false;
        lowest=Math.min(lowest,p.getHealth());
        if(trial!=null && trial.result()!=PracticeBench.Result.NONE)return reportFloor(p);
        if(run!=null && run.blanks()>0){
            if(shownShots==run.blanks())return false;
            shownShots=run.blanks();
            results[inside]="Холостых выстрелов "+shownShots+" · без урона";
            return true;
        }
        if(run!=null && (run.seen()>=0 || run.shots()>0)){
            int shots=run.shots(),hits=run.hits();
            float loss=run.loss();
            if(shownShots==shots && shownHits==hits && shownLoss==loss)return false;
            shownShots=shots;shownHits=hits;shownLoss=loss;
            results[inside]="Залпы "+shots+"   Попадания "+hits+"   Урон "+hearts(loss)+" ♥";
        }else if(lowest<p.getMaxHealth()-.005f && ALL.get(inside).isCourse()){
            float loss=p.getMaxHealth()-lowest;
            if(shownShots<0 && shownLoss==loss)return false;
            shownShots=-1;shownLoss=loss;
            results[inside]="Получено "+hearts(loss)+" ♥ урона";
        }else return false;
        return true;
    }
    private static String hearts(float health){
        return String.format(Locale.ROOT,"%.1f",health/2).replace('.',',');
    }
    private static boolean wantsGuest(Bay b,ServerPlayer p){
        if(b.role.equals("crew") && p.getZ()-b.z-.5< -3.4)return false;
        if(roles[b.id]!=0)return roles[b.id]==2;
        // The glass is the boundary. Standing against the back of the
        // flask must never hand the controls back to the intruder.
        double boundary=b.key().equals("diffuser")?-2.5:-3.4;
        return b.isCourse() && (!b.role.equals("patrol") || p.getZ()-b.z-.5>boundary);
    }
    static void lessonHint(Bay b,String note){
        results[b.id]=note;
    }
    private static void enter(ServerPlayer p,Bay b){
        if(inside!=b.id){exit(p);inside=b.id;}
        boolean guest=wantsGuest(b,p);
        // Adjacent lessons share a private training claim. A snow grace
        // or a previous ram must not protect the runner in the next lane.
        if(!PracticeBench.enterCourse(p,guest,b.isCourse() && lastCourse!=b.id))return;
        if(b.isCourse())lastCourse=b.id;
        if(b.isCourse())healthy(p);
        if(b.key().equals("core"))PracticeBench.finish(p,Exercises.skin(finishes[b.id]));
        lowest=p.getHealth();
        shownShots=-1;shownHits=0;shownLoss=-1;
        run=redraw==b?null:PracticeBench.observe(p,b.device);
        watchFloor(p,b);
        if(redraw!=b && b.isCourse())results[b.id]="";
        if(b.key().equals("moth")){
            // The jammer's prepaid 16 s start with the visit rather than
            // while someone is halfway down the previous camera lane.
            var home=PracticeBench.shelter(p);
            if(home!=null && b.depth(p.getX())<2)build(p,home,b);
        }
        var problem=StreetKit.equip(p,b,false);
        if(!problem.isEmpty())message(p,problem,YELLOW);
        p.setRespawnPosition(Level.OVERWORLD,new BlockPos(AXIS,61,b.z),b.yaw(),true,false);
        publish();
    }
    static void tick(ServerPlayer p){
        // A real menu suspends street commands. Do not lose the visitor,
        // re-issue their loadout or interrupt a vault job when the menu closes.
        if(visitor==p && FieldTravel.present(p.getServer(),p) && p.getTags().contains("street16") &&
            (p.containerMenu!=p.inventoryMenu || !p.containerMenu.getCarried().isEmpty()))return;
        if(!allowed(p)){if(visitor!=null)clear();return;}
        if(visitor!=p)init(p);
        int row=nearest(p.getZ());
        boolean arrived=row!=loaded;
        if(arrived){loaded=row;prepared=false;}
        nextRows(p,row);
        if(!BAKE && (arrived || !locker && p.tickCount%20==0))
            locker=StreetReturns.offerLocker(p,ALL.get(2*row).z);
        advanceRace(p);
        double across=p.getX()-AXIS-.5;
        int spot=row*2+(across>0?1:0);
        // F6 from the centre of the road should control the display
        // being looked at. Keep the last side when looking down the road.
        if(Math.abs(across)<=1){
            double aim=-Math.sin(Math.toRadians(p.getYRot()));
            if(Math.abs(aim)>.52)spot=row*2+(aim>0?1:0);
            else if(current>=0 && current/2==row)spot=current;
        }
        Bay b=ALL.get(spot);
        if(current!=b.id){current=b.id;publish();}
        if(!b.contains(p)){
            exit(p);
        }else if(inside!=b.id){
            enter(p,b);
        }else{
            boolean expected=wantsGuest(b,p);
            if(expected!=PracticeBench.visitor(p)){
                PracticeBench.enterCourse(p,expected,false);
                watchFloor(p,b);publish();
            }
            if(record(p))publish();
        }
        if(p.tickCount%60==0 && p.getFoodData().getFoodLevel()<18)p.getFoodData().setFoodLevel(20);
    }
    static void cloneTags(ServerPlayer p,net.minecraft.world.entity.player.Player old){
        if(!ENABLED || !old.getTags().contains("street16"))return;
        for(var t:old.getTags())if(t.equals("street16") || t.startsWith(BUILT) || t.startsWith(SKIN) || t.startsWith(StreetKit.LOAN) || t.equals("street16_bag") || t.startsWith(StreetRunner.REDRAW))p.addTag(t);
    }
    record Control(Bay bay,int action){}
    // Same hit test on both logical sides. Only the coloured plate, the
    // real button and its caption are switches. The score and heading
    // above them, and the back wall inside the room, are not controls.
    static Control control(net.minecraft.world.entity.player.Player p,BlockPos at){
        int n=nearest(at.getZ()+.5)*2+(at.getX()>AXIS?1:0);
        var b=ALL.get(n);
        if(b.depth(p.getX())>0)return null;
        int i=at.getZ()-b.z-3,y=at.getY();
        boolean column=at.getX()==b.x,button=at.getX()==b.x-b.side;
        if((y==62 || y==63) && (column || button && y==62)){
            if(b.lane() && (i==-1 || i==-5))return new Control(b,i==-1?5:6);
            if(i==-1 && b.key().equals("horn"))return new Control(b,4);
        }
        if(i<0 || i>=(b.voiceButton()?5:4) || y<61 || y>62 || !(column || button && y==61))return null;
        return new Control(b,i==4?7:i);
    }
    static boolean hit(ServerPlayer p,BlockPos at){
        if(!allowed(p))return false;
        var hit=control(p,at);
        if(hit==null)return false;
        if(p.serverLevel().getGameTime()>=cooldown)action(p,hit.bay,hit.action);
        return true;
    }
    static void jump(Bay b,int desired){
        FieldTravel.toGate(new BlockPos(AXIS,61,b.z),b.number(),p->{
            if(!allowed(p))return;
            ready(p,b.row());
            boolean changeRow=nearest(p.getZ())!=b.row();
            // If all landing pads are occupied the old run, role and
            // finish remain intact. Do not report a move that failed.
            if(!FieldTravel.move(p,new Vec3(AXIS+.5,61,b.z+.5),b.yaw(),4f))return;
            exit(p);
            if(redraw!=null && redraw!=b){
                if(race!=null)results[redraw.id]="Забег остановлен";
                finishRace(p);
            }
            current=b.id;
            if(desired>0 && desired<=3 && desired!=finishes[b.id])reload(p,b,desired);
            else if(changeRow){
                // Moving without a refit is a site change too. Keep the
                // previous rehearsal out of the next room after a jump.
                StreetAudition.cancel();
                Exercises.episode++;
            }
            publish();
        });
    }
    private static void change(ServerPlayer p,Bay b,int next){
        for(int i=1;i<=3;i++)p.removeTag(SKIN+b.id+"_"+i);
        p.addTag(SKIN+b.id+"_"+next);finishes[b.id]=next;
    }
    private static boolean reload(ServerPlayer p,Bay b,int desired){
        var home=PracticeBench.shelter(p);if(home==null)return false;
        if(b.contains(p)){
            // Commit the new finish only after safely leaving the room.
            if(!FieldTravel.move(p,new Vec3(AXIS+.5,61,b.z+.5),b.yaw(),4) || b.contains(p))return false;
            exit(p);
        }
        if(desired>0)change(p,b,desired);
        StreetAudition.cancel();
        if(redraw==b)finishRace(p);else build(p,home,b);
        healthy(p);PracticeBench.enterCourse(p,false,true);
        results[b.id]="";Exercises.episode++;
        var problem=StreetKit.equip(p,b,desired==0);
        if(!problem.isEmpty()){message(p,problem,YELLOW);return false;}
        return true;
    }
    static void action(ServerPlayer p,Bay b,int code){
        if(!allowed(p) || b==null || p.distanceToSqr(new Vec3(AXIS+.5,61,b.z+.5))>34*34)return;
        ready(p,b.row());
        current=b.id;cooldown=p.serverLevel().getGameTime()+6;
        switch(code){
            case 0->{
                if(reload(p,b,0))message(p,"Стенд "+b.number()+" готов",GREEN);
            }
            case 1->{
                if(reload(p,b,finishes[b.id]%3+1))
                    message(p,(b.comparison()?"В центре · ":"")+STYLES[finishes[b.id]-1],GOLD);
            }
            case 2->StreetAudition.request(b,Exercises.skin(finishes[b.id]));
            case 5,6->startRace(p,b,code==6);
            case 7->{if(b.voiceButton())StreetAudition.toggle();}
            case 4->{
                if(!b.key().equals("horn"))return;
                StreetAudition.cancel();
                if(!PracticeBench.alarmDemo(p,b.device))
                    message(p,"Проверь питание рупора и поста или нажми «Повтор».",YELLOW);
            }
            case 3->{
                int id=b.id;
                if(roles[id]==0)roles[id]=b.isCourse()?1:2;
                else roles[id]=0;
                if(inside==id){
                    PracticeBench.enterCourse(p,wantsGuest(b,p),false);
                    watchFloor(p,b);
                }
                message(p,"На стенде "+b.number()+" ты "+role(b,roles[id]),YELLOW);
            }
        }
        publish();
    }
    static boolean visitorAt(Bay b,int setting){
        return setting==0?b.isCourse():setting==2;
    }
    static String role(Bay b,int setting){
        return visitorAt(b,setting)?"нарушитель":"хозяин";
    }
    private static void message(ServerPlayer p,String text,net.minecraft.ChatFormatting color){
        p.displayClientMessage(Component.literal(text).withStyle(color),true);
    }
}
