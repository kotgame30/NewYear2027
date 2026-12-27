package lynx.qa;

import java.nio.file.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.*;
import net.minecraft.util.Mth;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerPlayer;
import fw.lynx.Lynx;

/** Drives a local demo through normal client movement, reach, use and attacks. */
final class Runner {
    final Minecraft m;
    final Recorder recorder=new Recorder();
    final TrailMeter meter=(!recorder.enabled&&Set.of("walk","tour").contains(System.getProperty("lynx.qa","")))?new TrailMeter(this):null;
    final StrideLog strideLog=new StrideLog();
    final boolean detour="tour".equals(System.getProperty("lynx.qa"));
    final boolean continuous=recorder.enabled&&(detour||"walk".equals(System.getProperty("lynx.qa")));
    // Only the second walk uses the vanilla F5 camera. It clips against the
    // real terrain and does not change aim, input, reach or the player entity.
    static final Set<String> OVER_SHOULDER=Set.of("A1","A5","roof","B5","C5","D2",
        "D4","eastRim","D6","D5","D3","D5b","D6b","D7","E1","E2");
    final boolean mortal="mortal".equals(System.getProperty("lynx.qa"));
    final boolean camp="walk".equals(System.getProperty("lynx.qa"))&&"camp".equals(System.getenv("LYNX_KIT"));
    boolean unguarded;
    int fallenAt,requested,aliveAgain;
    volatile Boolean reset;
    String lastGoal;
    int moment;
    final List<String> plan;
    int index,t,start,delay,combat,nextFood,eating,lastClick=-100,bloc,slip,stuck,quiet,frames;
    double best=1e6;
    String goal;
    BlockPos dest,target;
    List<BlockPos> path=List.of();
    int cursor,replan;
    volatile boolean won;
    boolean done;
    final Set<Integer> leaders=new HashSet<>();
    final Set<String> pics=new HashSet<>();
    LocalPlayer p;
    Vec3 prev;
    double travelled,peakStep;
    float low=Float.MAX_VALUE,previousLife=-1;
    int firstTick;
    final StringBuilder trail=new StringBuilder("tick,index,x,y,z,hp\n");
    void vitals(){
        if(prev==null){
            firstTick=t;
            log("DIFFICULTY "+p.level().getDifficulty()+" start="+p.position());
        }else{
            double step=prev.distanceTo(p.position());
            travelled+=step;
            if(step>peakStep)peakStep=step;
            if(step>3)log("DISPLACED "+prev+" -> "+p.position()+" step="+step);
        }
        prev=p.position();
        float hp=p.getHealth();
        if(hp<low)low=hp;
        if(hp<previousLife)log("HEALTH "+hp+" absorbed="+p.getAbsorptionAmount());
        previousLife=hp;
        if(meter!=null||(t-firstTick)%5==0)trail.append(t).append(',').append(index).append(',').append(p.getX()).append(',')
                .append(p.getY()).append(',').append(p.getZ()).append(',').append(hp).append('\n');
    }
    Runner(Minecraft mc){
        m=mc;
        try{
            plan=Files.readAllLines(Path.of("route.csv"));
            if(Files.exists(Path.of("resume.txt")))index=Integer.parseInt(Files.readString(Path.of("resume.txt")).trim());
        }catch(Exception e){throw new RuntimeException(e);}
    }
    void arm(ServerPlayer s){
        s.setGameMode(GameType.SURVIVAL);
        s.teleportTo(s.serverLevel(),3863.5,114,22.5,180,4);
        s.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
        s.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
        s.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));
        s.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));
        s.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.SHIELD));
        var inv=s.getInventory();
        inv.setItem(0,new ItemStack(Items.IRON_SWORD));
        if(camp){
            inv.setItem(1,new ItemStack(Items.COOKED_BEEF,24));
            for(int i=3;i<5;i++)inv.setItem(i,new ItemStack(Items.IRON_SWORD));
            for(int i=9;i<11;i++)inv.setItem(i,new ItemStack(Items.SHIELD));
        }else{
            inv.setItem(1,new ItemStack(Items.GOLDEN_CARROT,48));
            inv.setItem(2,new ItemStack(Items.GOLDEN_APPLE,3));
            for(int i=3;i<7;i++)inv.setItem(i,new ItemStack(Items.IRON_SWORD));
            inv.setItem(7,new ItemStack(Items.BOW));
            inv.setItem(8,new ItemStack(Items.ARROW,64));
            for(int i=9;i<13;i++)inv.setItem(i,new ItemStack(Items.SHIELD));
        }
        s.inventoryMenu.broadcastChanges();
        System.out.println("LYS ARM "+s.position()+" survival="+s.gameMode.getGameModeForPlayer());
    }
    void log(String s){System.out.println("LYS "+t+" "+goal+" "+s);}
    // Timed and restart checks use the final frame and the journey log.
    // Avoid synchronous writes during measurements or duplicate checkpoint photos.
    void pic(String name){if(continuous&&pics.add(name))Survey.frame(m,name);}
    void supplies(String when){
        var bag=p.getInventory();
        int swords=0,shields=0,armor=0;
        for(int i=0;i<bag.getContainerSize();i++){
            var stack=bag.getItem(i);
            if(stack.isEmpty()||!stack.isDamageableItem())continue;
            int left=stack.getMaxDamage()-stack.getDamageValue();
            if(stack.is(Items.IRON_SWORD))swords+=left;
            else if(stack.is(Items.SHIELD))shields+=left;
            else if(i>=36&&i<40&&stack.getItem() instanceof ArmorItem)armor+=left;
        }
        log("KIT 1 "+when+" steak="+bag.countItem(Items.COOKED_BEEF)+
            " gold="+(bag.countItem(Items.GOLDEN_APPLE)+bag.countItem(Items.GOLDEN_CARROT))+
            " sword="+swords+" shield="+shields+" armor="+armor+" food="+p.getFoodData().getFoodLevel());
    }
    void next(){
        if(meter!=null)meter.note(goal);
        if(camp&&Set.of("A6","B8","C7","threshold","E2","D1exit").contains(goal))supplies(goal);
        log("REACHED "+index+" "+p.position()+" hp="+p.getHealth()+" duration="+(t-start));
        pic(String.format("%02d-%s",index,goal));
        index++;goal=null;path=List.of();delay=8;start=t;stuck=0;best=1e6;
        try{Files.writeString(Path.of("progress.txt"),""+index);}catch(Exception ex){throw new RuntimeException(ex);}
    }
    void finish(String reason){
        if(done)return;
        recorder.close();done=true;
        try{
            if(meter!=null)meter.close();
            Files.writeString(Path.of("shots","steps.csv"),trail);
            if(continuous)strideLog.seal();
        }catch(Exception e){throw new RuntimeException(e);}
        var bag=p.getInventory();
        log("JOURNEY elapsed="+(t-firstTick)+" length="+travelled+" maxStep="+peakStep+" min="+low+" carrots="+
                bag.countItem(Items.GOLDEN_CARROT)+" apples="+bag.countItem(Items.GOLDEN_APPLE)+
                " shields="+bag.countItem(Items.SHIELD)+" swords="+bag.countItem(Items.IRON_SWORD));
        log("FINISH "+reason+" won="+won);
        Survey.frame(m,"finish");
        if(Set.of("complete","cliff_closed","relay_saved","court_saved","respawned").contains(reason))System.out.println("LYS DONE");
        m.stop();
    }
    void keys(){
        var o=m.options;
        for(var k:List.of(o.keyUp,o.keyDown,o.keyLeft,o.keyRight,o.keyJump,o.keySprint,o.keyUse))k.setDown(false);
    }
    void face(Vec3 b){
        var d=b.subtract(p.getEyePosition());
        p.setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));
        p.setXRot((float)Math.toDegrees(Math.atan2(-d.y,d.horizontalDistance())));
    }
    void use(boolean hold,InteractionHand hand){
        if(hold&&!p.isUsingItem())m.gameMode.useItem(p,hand);
        if(!hold&&p.isUsingItem())m.gameMode.releaseUsingItem(p);
        m.options.keyUse.setDown(hold);
    }
    static String id(Entity e){return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();}
    static Object state(Entity e,String k){
        try{
            var f=e.getClass().getDeclaredField(k);f.setAccessible(true);
            return e.getEntityData().get((EntityDataAccessor<?>)f.get(null));
        }catch(NoSuchFieldException x){
            if(k.equals("LEAD"))return false; // W11 reference client
            throw new RuntimeException(x);
        }catch(Exception x){throw new RuntimeException(x);}
    }
    record Threat(LivingEntity e,String clip,int age,boolean block,boolean brace,double dist){}
    Threat threat(LivingEntity e){
        double dist=p.distanceTo(e);
        String c;int age;boolean block=false,brace=false;
        if(e instanceof Lynx l){
            c=l.clip();age=l.clipTicks();
            brace=c.equals("brace")&&age<19;
            block=switch(c){
                case "rush","retrace"->age>=4&&age<27||c.equals("retrace")&&age>=34&&age<45;
                case "arc","pendulum"->age>=2&&age<=16;
                case "riposte"->age<=15;
                case "vault"->age>=16&&age<=31;
                case "bell"->age>=14&&age<43;
                case "volley","draw_ice"->age<=14;
                case "plunge","flurry"->age>=16&&age<=35;
                case "pounce","stalk"->true;
                default->false;
            };
            if(c.equals("toll")){
                double travel=p.position().subtract(l.attackOrigin()).horizontalDistance()/1.12;
                for(int i=0;i<3;i++)if(Math.abs(age+5-22-i*28-travel)<2)m.options.keyJump.setDown(true);
            }
            if(t%20==0)log("BOSS "+c+" "+age+" hp="+e.getHealth()+" mine="+p.getHealth());
        }else if(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace().equals("frostlynxlab")){
            c=(String)state(e,"CLIP");
            if(id(e).equals("snow_hound")){
                age=(int)e.level().getGameTime()-(int)state(e,"START");
                block=c.equals("bite")&&age<=10||c.equals("dash")&&age>=7&&age<=19;
            }else{
                if((boolean)state(e,"LEAD")&&leaders.add(e.getId())){
                    log("LEADER "+e.getName().getString()+" "+e.position()+" hp="+e.getHealth()+" actor="+e.getId());
                    pic("chief-"+goal);
                }
                age=(int)(float)state(e,"FRAME");
                block=switch(c){
                    case "sweep"->age>=11&&age<=38;
                    case "ward"->age>=20&&age<=57;
                    case "bash"->age<=29;
                    case "swipe"->age<=32;
                    case "spit"->age>=28&&age<83;
                    case "claw"->age<=54;
                    case "ambush"->age>12&&age<=115;
                    case "pollen"->age>=28&&age<=91;
                    default->false;
                };
            }
        }else{c="hostile";age=0;}
        return new Threat(e,c,age,block,brace,dist);
    }
    boolean fight(){
        Threat foe=null;double best=1e9;
        for(Entity e:m.level.entitiesForRendering()){
            if(!(e instanceof LivingEntity a)||!a.isAlive()||e==p)continue;
            boolean boss=e instanceof Lynx;
            if(!boss&&(!(e instanceof net.minecraft.world.entity.monster.Enemy)&&!BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace().equals("frostlynxlab")||e.distanceToSqr(p)>84))continue;
            if(!boss&&(!p.hasLineOfSight(e)||Math.abs(e.getY()-p.getY())>3.4))continue;
            var risk=threat(a);
            if(continuous)strideLog.sample(t,a,id(a),risk.clip);
            if(risk.clip.equals("hang_idle")||risk.clip.equals("defeat"))continue;
            double score=risk.dist-(risk.block?2.45:0)-(boss?100:0);
            if(score<best){best=score;foe=risk;}
        }
        if(foe==null){use(false,InteractionHand.OFF_HAND);return false;}
        var e=foe.e;boolean boss=e instanceof Lynx;
        if(continuous&&(t%5==0||foe.age==0))
            log("FILM "+recorder.frames+" "+id(e)+" "+foe.clip+" "+foe.age+" "+e.getHealth()+" "+foe.dist+" actor="+e.getId());
        if(mortal&&boss&&goal.equals("E2")){
            unguarded=true;use(false,InteractionHand.OFF_HAND);
            face(e.getBoundingBox().getCenter());
            log("HOLD still in court at "+p.position()+" hp="+p.getHealth());
            return true;
        }
        if(boss&&goal.equals("E2")&&System.getProperty("lynx.qa","").equals("reenter")
                &&e.getHealth()<=178&&e.getHealth()>40){
            log("PAUSE inside court at "+p.position()+" boss="+e.getHealth());
            finish("court_saved");return true;
        }
        var center=e.getBoundingBox().getCenter();face(center);
        double r=e.position().subtract(p.position()).horizontalDistance();
        if(t%60==0)log("FOE "+id(e)+" "+foe.clip+" "+foe.age+" d="+r+" hp="+e.getHealth()+" my="+p.getHealth()+" block="+p.isBlocking());
        if(r>2.4&&r<7)pic("mob-"+id(e));
        if(boss&&foe.age>=6)pic("boss-"+foe.clip);
        use(foe.block,InteractionHand.OFF_HAND);
        if(!foe.block&&!foe.brace&&!p.isUsingItem()){
            if(p.getAttackStrengthScale(.25f)>.97&&p.canInteractWithEntity(e,0)&&p.hasLineOfSight(e)){
                m.gameMode.attack(p,e);p.swing(InteractionHand.MAIN_HAND);
                if(e.getHealth()<7)log("HIT "+id(e)+" "+e.getHealth());
            }
            if(r>2.28&&(!boss||e.getY()<p.getY()+3)){
                m.options.keyUp.setDown(true);
                m.options.keyJump.setDown(p.horizontalCollision&&r>3.4);
            }else if(r<1.38&&p.onGround()&&!boss){
                var pos=BlockPos.containing(p.position().add(p.getLookAngle().multiply(-1.3,0,-1.3)));
                if(!m.level.getBlockState(pos.below()).isAir()&&m.level.getBlockState(pos).isAir())m.options.keyDown.setDown(true);
            }
        }
        combat=t;path=List.of();return true;
    }
    void walk(){
        var destV=Vec3.atBottomCenterOf(dest);
        double gap=p.position().distanceTo(destV);
        if(gap<best-.18){best=gap;stuck=0;}else stuck++;
        if(System.getProperty("lynx.qa","").equals("ridge")&&goal.equals("B2")&&path.isEmpty()&&stuck>112){
            finish("cliff_closed");return;
        }
        if(stuck>600){finish("stuck");return;}
        if(path.isEmpty()||t>=replan||cursor>=path.size()){
            path=new Walk(m.level,goal.equals("runout")).path(p.blockPosition(),dest);cursor=0;replan=t+33;
            if(path.isEmpty()){
                if(t%40==0)log("NO PATH "+p.position()+" -> "+dest);
                return;
            }
        }
        while(cursor<path.size()-1&&Vec3.atBottomCenterOf(path.get(cursor)).subtract(p.position()).horizontalDistance()<.61)cursor++;
        var aim=path.get(cursor);
        if(cursor+1<path.size()){
            var after=path.get(cursor+1);
            if(aim.getX()==after.getX()&&Math.abs(p.getX()-aim.getX()-.5)<.48||aim.getZ()==after.getZ()&&Math.abs(p.getZ()-aim.getZ()-.5)<.48)aim=after;
        }
        var dir=Vec3.atBottomCenterOf(aim);
        face(dir.add(0,p.getEyeHeight()-.09,0));
        m.options.keyUp.setDown(true);
        var ground=m.level.getBlockState(aim.below());
        boolean step=ground.getBlock() instanceof StairBlock||ground.getBlock() instanceof SlabBlock;
        m.options.keyJump.setDown(p.onGround()&&(p.horizontalCollision||aim.getY()>p.getY()+.65&&!step||stuck>30));
        if(stuck>54&&stuck%45<14)m.options.keyLeft.setDown(true);
        if(stuck>54&&stuck%45>=24&&stuck%45<38)m.options.keyRight.setDown(true);
        if(t%80==0)log("WALK "+p.position()+" to "+aim+" gap="+gap+" stuck="+stuck);
    }
    void click(){
        if(t-lastClick<15)return;
        Vec3 b=Vec3.atCenterOf(target);
        var state=m.level.getBlockState(target);
        var shape=state.getShape(m.level,target);
        if(!shape.isEmpty())b=shape.bounds().getCenter().add(Vec3.atLowerCornerOf(target));
        if(goal.equals("hatch")&&!shape.isEmpty())b=new Vec3(b.x,target.getY()+shape.bounds().maxY-.015,b.z);
        face(b);
        var eye=p.getEyePosition();
        var hit=m.level.clip(new ClipContext(eye,eye.add(b.subtract(eye).normalize().scale(p.blockInteractionRange())),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        boolean menu=Set.of("arsenal","hatch","locker","closet","floe","relic").contains(goal);
        if(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().distManhattan(target)<=(menu?0:1)){
            var result=m.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,hit);
            p.swing(InteractionHand.MAIN_HAND);lastClick=t;
            log("CLICK "+hit.getBlockPos()+" "+result);
            next();delay=23;
        }else if(t%20==0)log("MISS "+target+" "+hit.getBlockPos()+" "+p.position());
    }
    final IceRoute iceRoute=new IceRoute();
    void ice(){
        if(m.level.getBlockState(dest.below()).is(Blocks.CHEST)){
            target=dest.below();
            if(p.getEyePosition().distanceTo(Vec3.atCenterOf(target))<=4.2){click();return;}
        }
        Vec3 aim=m.level.getBlockState(dest.below()).is(Blocks.CHEST)
                 ?IceRoute.aim(p,Vec3.atBottomCenterOf(dest)):iceRoute.input(p,dest,t);
        face(p.getEyePosition().add(aim.x,-.8,aim.z));
        m.options.keyUp.setDown(aim.horizontalDistance()>.16);
        if(p.getY()<98.95||p.horizontalCollision)m.options.keyJump.setDown(true);
    }
    void observeRespawn(){
        if(fallenAt==0){
            fallenAt=t;
            log("FALL "+p.position()+" hp="+p.getHealth());
        }
        if(t-fallenAt>400){finish("respawn_timeout");return;}
        if(p.isDeadOrDying()){
            if(requested==0&&t-fallenAt>=28&&m.screen instanceof net.minecraft.client.gui.screens.DeathScreen){
                Survey.frame(m,"fallen");
                log("RESPAWN requested");
                requested=t;
                p.respawn();m.setScreen(null);
            }
            return;
        }
        if(aliveAgain==0){aliveAgain=t;log("REVIVE "+p.position()+" hp="+p.getHealth());}
        if(t-aliveAgain==64){
            var srv=m.getSingleplayerServer();
            var id=p.getUUID();
            srv.execute(()->{
                var a=srv.getPlayerList().getPlayer(id);
                reset=a!=null&&a.isAlive()&&a.gameMode.getGameModeForPlayer()==GameType.SURVIVAL
                    &&!a.getTags().contains("trace_admit")&&!a.getTags().contains("trace_lynx_won");
            });
        }
        if(t-aliveAgain>=84&&reset!=null&&m.screen==null&&p.onGround()){
            log("CHECKPOINT "+p.position()+" hp="+p.getHealth()+" reset="+reset);
            finish(reset?"respawned":"stale_pass");
        }
    }
    void tick(){
        if(done)return;
        p=m.player;keys();t++;
        if(t==40&&!Files.exists(Path.of("resume.txt"))){
            var srv=m.getSingleplayerServer();
            srv.execute(()->arm(srv.getPlayerList().getPlayers().getFirst()));
        }
        if(t<100)return;
        if(meter!=null&&t==100)meter.begin();
        if(camp&&t==100)supplies("start");
        if(mortal&&unguarded&&(fallenAt!=0||p.isDeadOrDying())){observeRespawn();return;}
        vitals();
        // Keep menu frames and the last tick. Chapters are cut only at a
        // reached landmark. The delivered replay joins the H.264 streams
        // without rendering, cutting or rewriting any picture.
        if(continuous)recorder.write(m,"play-"+plan.get(Math.min(index,plan.size()-1)).split(",")[0]);
        if(p.isDeadOrDying()){finish("death");return;}
        if(m.screen!=null){
            if(p.containerMenu instanceof ChestMenu menu){
                if(t-lastClick>5){
                    String items="";
                    for(int i=0;i<27;i++)if(menu.getSlot(i).hasItem())items+=i+"="+menu.getSlot(i).getItem()+" ";
                    log("LOOT "+items);pic("menu-"+index);p.closeContainer();
                }
            }
            return;
        }
        if(index>=plan.size()){finish("complete");return;}
        if(goal==null){
            var row=plan.get(index).split(",");
            goal=row[0];dest=pos(row,1);target=row.length>4?pos(row,4):null;
            if(detour){
                var camera=OVER_SHOULDER.contains(goal)?CameraType.THIRD_PERSON_BACK:CameraType.FIRST_PERSON;
                if(m.options.getCameraType()!=camera){
                    m.options.setCameraType(camera);
                    m.levelRenderer.needsUpdate();
                }
                log("CAMERA "+m.options.getCameraType().name());
            }
            log("GO "+index+" "+p.position());
        }
        if(continuous&&goal.equals("E2")&&t%10==0)log("FILM_E2 "+recorder.frames);
        if(recorder.enabled&&!continuous){
            if(!goal.equals(lastGoal)){recorder.close();lastGoal=goal;moment=0;}
            int duration=switch(goal){
                case "ridge10","B2"->System.getProperty("lynx.qa","").equals("ridge")?480:0;
                case "A1"->197;case "A5"->1550;case "B5","C5"->1700;
                case "handle","cellar","D7","tunnelBack"->320;
                case "A6"->123;case "B3"->230;case "D2"->214;
                case "lookout","echo1","echo2","echo3","echo4"->235;
                case "left1","left2","right1","weight","sluice"->150;
                case "floe"->900;case "crank","east","west"->100;
                case "D5"->300;case "D6"->340;case "E1"->125;
                case "E2"->2400;case "E3"->170;case "westStair","gallery","sill","runout","reachD1"->260;default->0;};
            if(++moment<=duration)recorder.write(m,"play-"+goal);
            else recorder.close();
        }
        if(goal.equals("echo3")&&delay==0&&System.getProperty("lynx.qa","").equals("halt")){
            log("PAUSE relay at "+p.position());
            finish("relay_saved");return;
        }
        if(t-start>4000){finish("timeout");return;}
        if(mortal&&unguarded)return;
        if(t%100==0)log("STATE "+p.position()+" hp="+p.getHealth()+" shield="+p.getOffhandItem().getDamageValue()+" food="+p.getFoodData().getFoodLevel()+" FPS="+m.getFps());
        if(delay>0){delay--;return;}
        if(eating>0){
            if(--eating==0){use(false,InteractionHand.MAIN_HAND);p.getInventory().selected=0;}
            else use(true,InteractionHand.MAIN_HAND);
            return;
        }
        if(p.getOffhandItem().isEmpty()){
            for(int i=9;i<=12;i++)if(p.getInventory().getItem(i).is(Items.SHIELD)){
                m.gameMode.handleInventoryMouseClick(0,i,40,ClickType.SWAP,p);break;
            }
        }
        if(p.getMainHandItem().isEmpty()||!p.getMainHandItem().is(Items.IRON_SWORD)){
            for(int i:new int[]{0,3,4,5,6})if(p.getInventory().getItem(i).is(Items.IRON_SWORD)){p.getInventory().selected=i;break;}
        }
        if(t>nextFood&&(p.getFoodData().getFoodLevel()<19||p.getFoodData().needsFood()&&p.getHealth()<19||p.getHealth()<8)){
            int slot=!camp&&p.getHealth()<8&&!p.getInventory().getItem(2).isEmpty()?2:1;
            if((slot==2||p.getFoodData().needsFood())&&(!camp||p.getInventory().getItem(slot).is(Items.COOKED_BEEF))){
                if(camp)log("RATION beef");
                use(false,InteractionHand.OFF_HAND);p.getInventory().selected=slot;eating=35;nextFood=t+55;return;
            }
        }
        if(fight())return;
        if(goal.equals("E2")){
            var srv=m.getSingleplayerServer();
            if(!won){
                var id=p.getUUID();
                srv.execute(()->{
                    var actor=srv.getPlayerList().getPlayer(id);
                    if(actor!=null&&actor.getTags().contains("trace_lynx_won"))won=true;
                });
            }
            if(!won&&p.getZ()>-102)return;
        }
        if(goal.equals("floe")){ice();return;}
        if(Vec3.atBottomCenterOf(dest).distanceTo(p.position())<(target==null?1.12:.52)){
            if(target==null)next();else click();
        }else walk();
    }
    static BlockPos pos(String[] s,int i){return new BlockPos(Integer.parseInt(s[i]),Integer.parseInt(s[i+1]),Integer.parseInt(s[i+2]));}
}
