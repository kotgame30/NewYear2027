package fw.theatre;

import com.mojang.authlib.GameProfile;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import static fw.theatre.SnowPlay.at;
import static net.minecraft.world.item.Items.*;

/** Inserted ONLY in the private instrumented jar. The walker uses the exported
 * path, vanilla movement/collision, attack cooldown, equipment and item use. */
@EventBusSubscriber(modid="frosttheatre")
public final class Pilot {
    static final String run=System.getProperty("magpie.qa","");
    static ServerLevel w;
    static Bot p;
    static int t,idx,last,attacks,blocks,hits,stuck,food,death;
    static int commandAt,ride,lit,score;
    static boolean sampleTaken,wrongKey;
    static int lightStart,railClick,railTurns;
    static boolean enteredWhite,missedCue;
    static final boolean iron=run.contains("walker");
    static final boolean skilled=iron||run.contains("skill")||run.startsWith("party");
    static int sidesteps;
    static boolean ended;
    static String task="";
    static Vec3 previous=Vec3.ZERO;
    static record Mark(String id,BlockPos pos){}
    static List<Mark> route=new ArrayList<>();
    static Set<String> visited=new HashSet<>();
    static Set<String> cast=new HashSet<>();
    static void log(String s){System.out.println("PILOT "+s);}
    static void exit(boolean ok,String s){
        ended=true;
        Response.report();
        log((ok?"END ":"FAIL ")+s+" t="+t+" stops="+visited.size()+" attacks="+attacks+" blocked="+blocks+" hits="+hits+" meals="+food+" deaths="+death+" dodge="+sidesteps+" shieldleft="+(p==null?0:p.getOffhandItem().getMaxDamage()-p.getOffhandItem().getDamageValue()));
    }
    static class Bot extends FakePlayer{
        Bot(int n){super(w,new GameProfile(new UUID(20270101L,59312+n),"TheatreQA"+n));}
        // NeoForge's FakePlayer always returns OptionalInt.empty(). For the reachability test
        // construct the real server menu supplied to openMenu without sending a client packet.
        @Override public OptionalInt openMenu(MenuProvider provider,java.util.function.Consumer<net.minecraft.network.RegistryFriendlyByteBuf> extra){
            if(!Pilot.run.startsWith("sealsfull")||provider==null)return OptionalInt.empty();
            var menu=provider.createMenu(1,getInventory(),this);
            if(menu==null)return OptionalInt.empty();
            containerMenu=menu;
            return OptionalInt.of(1);
        }
        int sidestepUntil,against=-1;
        Vec3 sidestep=Vec3.ZERO;
        public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource ds){return false;}
        public void teleportTo(ServerLevel level,double x,double y,double z,float yaw,float pitch){moveTo(x,y,z,yaw,pitch);}
        public void teleportTo(double x,double y,double z){moveTo(x,y,z,getYRot(),getXRot());}
        public boolean hurt(net.minecraft.world.damagesource.DamageSource ds,float power){
            float before=getHealth();boolean shield=isDamageSourceBlocked(ds);boolean ok=super.hurt(ds,power);
            if(ok)hits++;else if(shield)blocks++;
            if(ok||shield)log("damage "+t+" "+ds.getMsgId()+" "+power+" lost="+(before-getHealth())+" block="+shield+" hp="+getHealth());
            return ok;
        }
    }
    static Bot spawn(int n,BlockPos pos)throws Exception{
        Bot a=new Bot(n);
        a.setGameMode(GameType.SURVIVAL);
        var inv=ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");inv.setAccessible(true);inv.setInt(a,0);
        a.setItemSlot(EquipmentSlot.HEAD,new ItemStack(iron?IRON_HELMET:DIAMOND_HELMET));
        a.setItemSlot(EquipmentSlot.CHEST,new ItemStack(iron?IRON_CHESTPLATE:DIAMOND_CHESTPLATE));
        a.setItemSlot(EquipmentSlot.LEGS,new ItemStack(iron?IRON_LEGGINGS:DIAMOND_LEGGINGS));
        a.setItemSlot(EquipmentSlot.FEET,new ItemStack(iron?IRON_BOOTS:DIAMOND_BOOTS));
        a.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(iron?IRON_SWORD:DIAMOND_SWORD));
        a.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(SHIELD));
        a.getInventory().setItem(1,new ItemStack(COOKED_BEEF,64));
        if(iron){
            a.getInventory().setItem(2,new ItemStack(SHIELD));
            for(int i=3;i<5;i++)a.getInventory().setItem(i,new ItemStack(IRON_SWORD));
        }
        if(!skilled)for(int i=2;i<7;i++)a.getInventory().setItem(i,new ItemStack(SHIELD));
        a.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,180,0);
        w.addNewPlayer(a);
        return a;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onTick(ServerTickEvent.Post event){
        if(ended||run.isBlank()||!event.getServer().isDedicatedServer()||Theatre.world==null)return;
        try{
            if(++t==1){
                if(!Files.exists(Path.of("magpie.qa"))||event.getServer().getPort()!=39312)throw new IllegalStateException("Wrong profile");
                w=Theatre.world;
                boolean moved=SnowPlay.BASE.getX()==-429;
                if(moved)for(int south=20;south>=1;south--){
                    int y=south>16?71:south==16?72:south>=7?68+(south-7)/2:68;
                    route.add(new Mark("walk",at(0,y,-south)));
                }
                for(String line:Files.readAllLines(Path.of("route.txt"))){
                    var a=line.split(" ");
                    route.add(new Mark(a[0],at(Integer.parseInt(a[1]),Integer.parseInt(a[2]),Integer.parseInt(a[3]))));
                }
                for(var r:CastTable.load())cast.add(r.key());
                if(run.startsWith("deadline")){Cooldown.start();return;}
                if(run.contains("encore")){
                    if(!SnowPlay.done("victory"))throw new IllegalStateException("not a cleared theatre");
                    log("START encore");
                    return;
                }
                if(run.startsWith("seals")){
                    log("START gates");Inspector.gates();return;
                }
                if(run.startsWith("forest")){Forest.step();return;}
                if(run.startsWith("basescout")||run.startsWith("natural")){
                    log("START scout");

                    return;
                }
                var start=moved?at(0,71,-21):at(0,68,0);
                w.getChunk(start);
                p=spawn(0,start);
                Duet.start(start);
                log("approach "+start);
                log("START "+run+" points="+route.size()+" "+p.gameMode.getGameModeForPlayer());
            }
            if(run.startsWith("deadline")){Cooldown.step();return;}
            if(run.contains("encore")){
                int round=fw.trials.Returns.round(w,fw.trials.Dungeon.THEATRE);
                if(round==2||t>2000){
                    exit(round==2&&!SnowPlay.done("victory")&&!SnowPlay.done("jump")&&!SnowPlay.done("light1")&&!SnowPlay.done("masks"),"rearm round="+round);
                }
                return;
            }
            if(run.startsWith("forest")){Forest.step();return;}
            if(run.startsWith("natural")){
                int i=t-2;
                w.getChunk(102+i/10,-107+i%10);
                if(i==109)exit(true,"natural");
                return;
            }
            if(run.startsWith("basescout")){
                int i=t-2,x=-35+i/25,z=-220+i%25;
                w.getChunk(x,z);
                if(i%25==0)log("scout "+x);
                if(i>=524)exit(true,"scout");
                return;
            }
            // FakePlayer.tick is empty. ServerPlayer normally decrements this outside doTick.
            Duet.tick();
            if(ended)return;
            if(p.invulnerableTime>0)--p.invulnerableTime;
            if(t<45){p.doTick();return;}
            if(run.startsWith("stroke")){p.doTick();w.getChunkSource().move(p);Stroke.step();return;}
            if(run.startsWith("treads")){Parapet.step();return;}
            if(run.startsWith("casing")){p.doTick();w.getChunkSource().move(p);Casing.step();return;}
            if(run.startsWith("fixtures")){p.doTick();w.getChunkSource().move(p);Fixtures.step();return;}
            if(run.startsWith("brake")){p.doTick();w.getChunkSource().move(p);BrakeCheck.step();return;}
            if(run.startsWith("cue")){p.doTick();w.getChunkSource().move(p);Cues.step();return;}
            if(run.startsWith("intermission")||run.startsWith("returning")||run.startsWith("aftershow")){
                if(p.isAlive()&&!p.isRemoved()){p.doTick();w.getChunkSource().move(p);}
                Reentry.step();return;
            }
            if(run.startsWith("emptyhall")){
                if(p.isAlive()&&!p.isRemoved()){p.doTick();w.getChunkSource().move(p);}
                EmptyHall.step();return;
            }
            if(run.startsWith("bounds")){
                if(p.isAlive()){p.doTick();w.getChunkSource().move(p);}
                Bounds.step();return;
            }
            if(run.startsWith("revisit")&&SecondVisit.step())return;
            if(!p.isAlive()){death++;exit(false,"death "+current()+" "+p.position());return;}
            p.doTick();w.getChunkSource().move(p);
            if(iron&&p.getInventory().selected==0&&p.getMainHandItem().isEmpty()){
                for(int i=3;i<5;i++)if(p.getInventory().getItem(i).is(IRON_SWORD)){
                    p.stopUsingItem();p.setItemSlot(EquipmentSlot.MAINHAND,p.getInventory().removeItemNoUpdate(i));
                    log("sword swap "+t+" slot="+i);break;
                }
                if(p.getMainHandItem().isEmpty()){exit(false,"out of steel");return;}
            }
            if(p.getOffhandItem().isEmpty()){
                for(int i=2;i<7;i++)if(p.getInventory().getItem(i).is(SHIELD)){
                    p.stopUsingItem();p.setItemSlot(EquipmentSlot.OFFHAND,p.getInventory().removeItemNoUpdate(i));
                    log("shield swap "+t+" slot="+i);break;
                }
            }
            if(t%400==0)log("at "+t+" idx="+idx+" "+current()+" "+p.position()+" hp="+p.getHealth()+" armor="+p.getArmorValue()+" dmg="+p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)+" cool="+p.getAttackStrengthScale(.5f)+" food="+p.getFoodData().getFoodLevel());
            if(t-last>(current().id.equals("stage")?7200:2300)||t>60000){exit(false,"timeout "+current()+" "+p.position());return;}
            act();
        }catch(Throwable ex){ex.printStackTrace();exit(false,"exception "+ex);}
    }
    static Mark current(){return route.get(Math.min(idx,route.size()-1));}
    static void advance(){idx++;last=t;commandAt=0;task="";stuck=0;}
    static void face(Vec3 q){
        var d=q.subtract(p.getEyePosition());
        p.setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));
        p.setYHeadRot(p.getYRot());
        p.setXRot((float)Math.toDegrees(-Math.atan2(d.y,d.horizontalDistance())));
    }
    static boolean approach(Vec3 target,double range,boolean combat){
        var d=target.subtract(p.position());
        if(d.horizontalDistance()<range&&Math.abs(d.y)<1.17)return true;
        if(!combat)face(target.add(0,1.55,0));
        if(previous.distanceToSqr(p.position())<.0002)stuck++;else stuck=0;
        previous=p.position();
        var dir=new Vec3(d.x,0,d.z).normalize();
        if(stuck>7)dir=dir.yRot((stuck/14%2==0?1:-1)*1.15f);
        if(p.onGround()&&(d.y>.62||p.horizontalCollision&&stuck>2))p.jumpFromGround();
        var speed=Math.min(d.horizontalDistance(),p.isBlocking()?.042:iron?.191:combat?.21:.255);
        p.setSprinting(!iron&&!combat&&!p.isUsingItem());
        var v=p.getDeltaMovement();
        p.setDeltaMovement(dir.x*speed,v.y,dir.z*speed);
        return false;
    }
    static void stop(){p.setDeltaMovement(0,p.getDeltaMovement().y,0);}
    static boolean use(BlockPos pos){return use(pos,pos.getCenter());}
    static boolean use(BlockPos pos,Vec3 goal){
        Vec3 eye=p.getEyePosition();
        face(goal);
        var pick=w.clip(new ClipContext(eye,goal.add(goal.subtract(eye).normalize().scale(.8)),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        if(pick.getType()!=HitResult.Type.BLOCK||!p.canInteractWithBlock(pick.getBlockPos(),0))return false;
        p.stopUsingItem();
        var result=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,pick);
        log("use "+t+" goal="+pos+" real="+pick.getBlockPos()+" "+result);
        commandAt=t;
        return true;
    }
    // The W11 jar has the authored sequence without the longer crouch.
    private static int attackTime(){
        try{return RagRules.class.getDeclaredField("IMPACT").getInt(null);}
        catch(NoSuchFieldException old){return RagRules.CONTACT;}
        catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
    }
    private static final int POUNCE=attackTime();
    static int danger(LivingEntity a){
        if(a instanceof Ragling m)return switch(m.activeClip()){case "claw"->8-m.clipAge();case "pounce"->POUNCE-m.clipAge();default->999;};
        if(a instanceof Threader m&&m.activeClip().equals("string_line"))return 13-m.clipAge();
        if(a instanceof StageMob m)return switch(m.activeClip()){case "sound_cone"->m.clipAge()<(iron&&!run.contains("late")?9:6)?999:Math.min(iron&&!run.contains("late")?7:9,20-m.clipAge());case "curtain_snap"->14-m.clipAge();default->999;};
        if(a instanceof Performer v&&v.impact()>0)return v.impact()-v.age();
        return 999;
    }
    static boolean lane(Vec3 v){
        for(int i=1;i<=5;i++){
            var box=p.getBoundingBox().move(v.scale(.24*i));
            if(!w.noCollision(p,box)||!w.getBlockCollisions(p,box.move(0,-.8,0)).iterator().hasNext())return false;
        }
        return true;
    }
    static boolean sidestep(LivingEntity a){
        if(!skilled||a instanceof Performer)return false;
        if(t>p.sidestepUntil||a.getId()!=p.against){
            Vec3 d=p.position().subtract(a.position());
            d=new Vec3(d.x,0,d.z).normalize();
            var left=new Vec3(-d.z,0,d.x);
            boolean back=a instanceof StageMob m&&m.activeClip().equals("curtain_snap")||
                         a instanceof Ragling r&&r.activeClip().equals("claw");
            var first=back?d:left;
            var second=back?d.add(left).normalize():left.scale(-1);
            if(lane(first))p.sidestep=first;
            else if(lane(second))p.sidestep=second;
            else if(lane(d))p.sidestep=d;
            else return false;
            p.sidestepUntil=t+15;p.against=a.getId();sidesteps++;
        }
        p.stopUsingItem();face(a.getBoundingBox().getCenter());
        p.setSprinting(false);var v=p.sidestep.scale(.207);
        p.setDeltaMovement(v.x,p.getDeltaMovement().y,v.z);
        return true;
    }
    static void strike(Entity a){
        face(a.getBoundingBox().getCenter());
        if(!p.canInteractWithEntity(a,0)||!p.hasLineOfSight(a))return;
        if(p.getAttackStrengthScale(.5f)<.99f||iron&&t%4!=0)return;
        p.stopUsingItem();p.attack(a);p.swing(InteractionHand.MAIN_HAND);attacks++;
    }
    static void guard(LivingEntity a){
        face(a.getBoundingBox().getCenter());
        if(!p.isUsingItem()&&!p.getCooldowns().isOnCooldown(SHIELD))p.startUsingItem(InteractionHand.OFF_HAND);
    }
    static boolean fight(){
        List<LivingEntity> active=w.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(15,4,15),a->
            a.isAlive()&&((a instanceof RoomActor m&&m.slot!=null&&m.eligible(p))||
            (a instanceof Performer v&&v.roomElite()&&v.elite.room.contains(p)))&&p.hasLineOfSight(a));
        if(active.isEmpty())return false;
        LivingEntity enemy=active.stream().min(Comparator.comparingDouble(a->p.distanceToSqr(a))).orElseThrow();
        if(t%200==0)log("enemy "+enemy.getClass().getSimpleName()+" "+enemy.getHealth()+" pos="+enemy.position()+" age="+enemy.tickCount+" immune="+enemy.invulnerableTime);
        LivingEntity incoming=active.stream().filter(a->Response.signal(a)&&danger(a)>=0&&danger(a)<=(iron?7:9))
            .min(Comparator.comparingInt(Pilot::danger)).orElse(null);
        if(incoming!=null&&!(incoming==enemy&&enemy.getHealth()<=(iron?6:7)&&p.canInteractWithEntity(enemy,0)&&p.getAttackStrengthScale(.5f)>=.99f)){
            if(sidestep(incoming))return true;
            guard(incoming);stop();return true;
        }
        p.stopUsingItem();
        if(approach(enemy.position(),2.13,true))stop();
        strike(enemy);
        return true;
    }
    static boolean evade(Fight fight){
        var b=fight.ai.boss();
        if(!Response.bird(fight))return false;
        Vec3 zone=Theatre.ORIGIN.add(b.zoneX(),0,b.zoneZ());
        if(b.clip().equals("dive")||b.clip().equals("thrust")||skilled&&p.getOffhandItem().isEmpty()){
            p.stopUsingItem();
            var out=p.position().subtract(zone);
            Vec3 step;
            if(out.horizontalDistance()>.7)step=new Vec3(out.x,0,out.z).normalize();
            else step=new Vec3(0,0,b.zoneZ()>.1?-1:1);
            if(out.horizontalDistance()>b.radius()+.46)stop();
            else approach(zone.add(step.scale(b.radius()+.72)),.1,true);
            face(fight.bird.getBoundingBox().getCenter());return true;
        }
        guard(fight.bird);stop();return true;
    }
    static boolean finalBattle(){
        var f=Theatre.fight;
        if(f==null||f.ending())return false;
        var bird=f.bird;
        if(evade(f))return true;
        if(Response.punish(f)){
            p.stopUsingItem();
            if(approach(bird.position(),1.72,true))stop();
            strike(bird);return true;
        }
        for(int j=0;j<2;j++){
            int i=(j+Duet.prefer())%2;
            if(!Response.cutting(f,i))continue;
            var v=f.doll[i];
            p.stopUsingItem();
            if(approach(v.position(),1.64,true))stop();
            if(p.canInteractWithEntity(v,0)&&p.hasLineOfSight(v)){face(v.getBoundingBox().getCenter());p.attack(v);p.swing(InteractionHand.MAIN_HAND);Duet.cut();}
            return true;
        }
        for(int i=0;i<2;i++)if(Response.warning(f,i)&&f.ai.doll(i).impactTick()-f.ai.doll(i).age()<10){
            guard(f.doll[i]);stop();return true;
        }
        p.stopUsingItem();
        Vec3 goal=Theatre.ORIGIN;
        if(f.ai.exposed()&&bird.getY()<-29)goal=bird.position();
        if(approach(goal,1.3,true))stop();
        face(bird.position());return true;
    }
    static void act(){
        if(idx>=route.size()){exit((!run.contains("span")||railTurns>0)&&visited.size()==69&&SnowPlay.done("victory")&&Duet.ready(),"route");return;}
        if(current().id.equals("stage")&&finalBattle()||fight())return;
        if(Theatre.fight!=null&&!Theatre.fight.ending()&&current().id.equals("walk")){
            var f=Theatre.fight;
            if(evade(f))return;
            LivingEntity source=Response.warning(f,0)?f.doll[0]:Response.warning(f,1)?f.doll[1]:null;
            if(source!=null){guard(source);stop();return;}
        }
        if(Duet.waitForPartner()){p.stopUsingItem();stop();return;}
        if(p.getInventory().selected==1){
            if(p.isUsingItem())return;
            p.getInventory().selected=0;food++;
        }
        p.stopUsingItem();
        if((p.getFoodData().getFoodLevel()<=15||p.getFoodData().getFoodLevel()<20&&p.getHealth()<17)&&!p.getInventory().getItem(1).isEmpty()){
            stop();p.getInventory().selected=1;p.startUsingItem(InteractionHand.MAIN_HAND);return;
        }
        if(p.getHealth()<17&&p.getFoodData().getFoodLevel()>=18&&t-last<540){stop();return;}
        if(ride>0){
            stop();
            if(p.getY()<=-17.99&&t-ride>127){ride=0;advance();}
            return;
        }
        var c=current();
        if(run.contains("span")&&c.id.equals("walk")&&c.pos.equals(at(39,6,7))&&!w.getBlockState(at(40,6,7)).isAir()){
            stop();
            if(t-railClick<10)return;
            int k=-1;
            for(int i=0;i<7;i++)if(w.getBlockState(at(40,10,4+i)).is(Blocks.OCHRE_FROGLIGHT))k=i;
            log("flyrail peg="+k+" x="+p.position());
            if(k<0||railTurns++>7){exit(false,"flywheel");return;}
            if(use(at(40,7,k>3?5:9)))railClick=t;
            return;
        }
        if(task.isEmpty()){
            if(!approach(Vec3.atBottomCenterOf(c.pos),.31,false))return;
            if(c.id.equals("walk")){
                if(BoxSeat.seat(c.pos))return;
                if(run.contains("stair")&&visited.contains("lift")&&!visited.contains("orch"))
                    log("stairs "+t+" "+c.pos.toShortString()+" feet="+p.position());
                advance();return;
            }
            stop();
            task=c.id;
            log("visit "+t+" "+task+" pos="+p.position()+" hp="+p.getHealth());
            visited.add(task);
        }
        if(cast.contains(task)&&!SnowPlay.done(CastTable.clearKey(task))){
            double theta=(t-last)/48*Math.PI/4;
            if(approach(Vec3.atBottomCenterOf(c.pos).add(Math.sin(theta)*2.35,0,Math.cos(theta)*2.35),.4,false))stop();
            if(t%170==0)for(var m:w.getEntitiesOfClass(RoomActor.class,new AABB(c.pos).inflate(14),a->a.slot!=null&&a.slot.room.id.equals(task)))
                log("search "+task+" "+m.position()+" "+m.pursuing()+" seen="+p.hasLineOfSight(m));
            return;
        }
        if(run.startsWith("basepartial")&&task.equals("springs")&&!sampleTaken){
            // QA only. Simulate an existing, looted W11 save via a real vanilla shift-click on slot contents.
            var stock=((SnowDecor.Prop)w.getBlockEntity(at(36,47,40))).cache;
            if(!stock.stillValid(p))throw new IllegalStateException("Inventory out of range");
            var menu=net.minecraft.world.inventory.ChestMenu.threeRows(1,p.getInventory(),stock);
            for(int i=0;i<27;i++)if(!stock.getItem(i).isEmpty()){
                var taken=menu.quickMoveStack(p,i);
                if(taken.isEmpty())throw new IllegalStateException("Cannot take sample");
                log("existing W11 stock shift-click slot="+i+" remaining="+stock.getItem(i).getCount());
                sampleTaken=true;break;
            }
            menu.removed(p);if(!sampleTaken)throw new IllegalStateException("No stock");
        }
        if(task.startsWith("light")&&!SnowPlay.done(task)){
            boolean up=task.equals("light1");
            var b=up?at(79,38,74):at(78,32,37);
            if(!approach(Vec3.atBottomCenterOf(b.south(2).below()),.42,false))return;
            stop();
            if(up&&run.contains("span")&&!missedCue){
                var lens=(SnowDecor.Prop)w.getBlockEntity(at(81,37,74));
                if(lightStart==0){
                    if(!use(b))return;
                    lightStart=t;return;
                }
                if(t-lightStart==8){use(b);log("early click solved="+SnowPlay.done(task));}
                if(SnowPlay.done(task))throw new IllegalStateException("Early light");
                if(t-lightStart>128)throw new IllegalStateException("Cue timeout");
                if(w.getBlockState(b.above()).is(Blocks.SEA_LANTERN)){
                    if(lens.motion==null||!lens.motion.name().equals("power_on"))throw new IllegalStateException("Lens cold");
                    enteredWhite=true;
                }else if(enteredWhite&&w.getBlockState(b.above()).is(Blocks.GRAY_CONCRETE)){
                    if(lens.motion==null||!lens.motion.name().equals("power_off"))throw new IllegalStateException("Still lit");
                    use(b);missedCue=true;
                    log("late click and shutter off solved="+SnowPlay.done(task));
                    if(SnowPlay.done(task))throw new IllegalStateException("Late light");
                }
            }else if(commandAt==0||w.getBlockState(b.above()).is(Blocks.SEA_LANTERN)&&t-commandAt>6)use(b);
            return;
        }
        if(task.equals("poster")&&score==0){
            var b=at(36,17,61);
            if(!approach(Vec3.atBottomCenterOf(b.west(2).south(2).below()),.35,false))return;
            stop();if(!use(b))return;score=run.startsWith("resume")?2:1;
        }
        if(task.equals("masks")&&!SnowPlay.done(task)){
            if(!approach(Vec3.atBottomCenterOf(at(56,16,57)),.32,false))return;
            stop();
            if((commandAt==0||t-commandAt>9)&&score<=3){
                int key=fw.trials.Rotation.score(fw.trials.Returns.round(w,fw.trials.Dungeon.THEATRE)).charAt(score-1)-48;
                if(run.contains("span")&&!wrongKey){
                    wrongKey=use(at(55+(key+1)%3,17,60));
                    log("wrong key solved="+SnowPlay.done("masks"));
                    return;
                }
                if(use(at(55+key,17,60)))score++;
                if(run.startsWith("basepartial")&&score==2){exit(sampleTaken,"partial");return;}
            }
            return;
        }
        if(task.equals("booth")&&(!run.contains("reverse")||visited.contains("view"))){
            if(!approach(Vec3.atBottomCenterOf(at(92,3,75)),.34,false))return;
            stop();
            if(commandAt==0){use(StageBrake.HANDLE);return;}
            if(t-commandAt<20)return;
        }
        if(task.equals("lift")&&!run.contains("stair")){
            stop();
            if(Duet.waitForPartner())return;
            if(use(at(26,4,55)))ride=t;
            return;
        }
        if(task.equals("rest")&&!SnowPlay.done("rest")){
            if(!approach(Vec3.atBottomCenterOf(at(62,-18,39)),.4,false))return;
            stop();if(t-commandAt>10)use(at(62,-17,42));return;
        }
        if(run.startsWith("dress")&&task.equals("stageway")&&visited.contains("ruin")){
            if(visited.size()!=66||!SnowPlay.done("rest")||SnowPlay.done("victory")||Theatre.fight!=null)
                throw new IllegalStateException("Incorrect pre-show state");
            var outfit=new net.minecraft.nbt.CompoundTag();
            for(var slot:EquipmentSlot.values()){
                var stack=p.getItemBySlot(slot);
                if(!stack.isEmpty())outfit.put(slot.getName(),stack.save(w.registryAccess()));
            }
            outfit.putFloat("health",p.getHealth());
            outfit.putInt("food",p.getFoodData().getFoodLevel());
            outfit.putFloat("saturation",p.getFoodData().getSaturationLevel());
            try{net.minecraft.nbt.NbtIo.writeCompressed(outfit,Path.of("Frost1211","qa-costume.nbt"));}
            catch(java.io.IOException ex){throw new java.io.UncheckedIOException(ex);}
            exit(true,"before auditorium");return;
        }
        if(task.equals("stage")&&!SnowPlay.done("victory"))return;
        if(task.equals("out")){
            stop();
            if(commandAt==0){use(at(122,-30,66));return;}
            if(t-commandAt<12)return;
            if(p.getY()<66){exit(false,"exit panel");return;}
        }
        advance();
    }
}
