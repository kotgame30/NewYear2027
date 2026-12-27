package magpieqa;

import java.lang.reflect.Method;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.common.NeoForge;
import fw.theatre.*;
import static net.minecraft.world.item.Items.*;

/** Long-form client trial in the built-in demo. Prepare equipment and the initial
 * forest spawn once, then use Minecraft's movement keys, actual item use and sword.
 * The room completion probe reads only the same campaign flags used by the gates.
 * The timings used to defend are the pose data already replicated to this client.
 * No tick sprint, forced progress, healing, teleporting between scenes or entity edits. */
final class Journey {
    static boolean wanted(){return Gallery.run.startsWith("journey");}
    private final Path folder=Path.of("shots",Gallery.run);
    private final List<Mark> route=new ArrayList<>();
    private final Set<String> visited=new HashSet<>();
    private final Live fight=new Live();
    private Recorder recorder;
    private Method completed;
    private final Set<String> checked=java.util.concurrent.ConcurrentHashMap.newKeySet();
    private volatile Throwable error;
    private volatile boolean ready;
    private boolean started,rolling,task,won;
    private int t,idx,at,settle,visit,lastUse,stall,swings,meal,ride,plate,attempts,rests;
    private Vec3 previous=Vec3.ZERO;
    private record Mark(String id,BlockPos block){}
    private String bill,action="";
    private int slashes;
    private String diagnostic="";
    private float lastHealth=20;
    private static BlockPos at(int x,int y,int d){return new BlockPos(-429+x,y,-3308-d);}
    private static void log(String s){System.out.println("JOURNEY "+s);}
    Journey(){if(wanted())NeoForge.EVENT_BUS.addListener(this::message);}
    private void message(ClientChatReceivedEvent e){
        var s=net.minecraft.ChatFormatting.stripFormatting(e.getMessage().getString());
        if(s==null||!s.contains("Афиша")||!s.contains("→"))return;
        StringBuilder text=new StringBuilder();
        for(String word:s.toLowerCase(Locale.ROOT).split("→")){
            if(word.contains("луна"))text.append("0");
            if(word.contains("перо"))text.append("1");
            if(word.contains("колокол"))text.append("2");
        }
        if(text.length()==3){bill=text.toString();log("bill "+bill);}
    }
    private void setup(ServerPlayer p)throws Exception{
        if(!p.serverLevel().getServer().isSingleplayer()||!Files.isRegularFile(Path.of("gallery.qa"))||!wanted())throw new IllegalStateException();
        for(String ln:Files.readAllLines(Path.of("journey.txt"))){
            var v=ln.split(" ");
            route.add(new Mark(v[0],at(Integer.parseInt(v[1]),Integer.parseInt(v[2]),Integer.parseInt(v[3]))));
        }
        completed=Class.forName("fw.theatre.SnowPlay").getDeclaredMethod("done",String.class);
        completed.setAccessible(true);
        if((boolean)completed.invoke(null,"jump")||(boolean)completed.invoke(null,"cast.in"))
            throw new IllegalStateException("Start from an unplayed world");
        p.getInventory().clearContent();p.getInventory().selected=0;
        p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(DIAMOND_HELMET));
        p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(DIAMOND_CHESTPLATE));
        p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(DIAMOND_LEGGINGS));
        p.setItemSlot(EquipmentSlot.FEET,new ItemStack(DIAMOND_BOOTS));
        p.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(DIAMOND_SWORD));
        p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(SHIELD));
        p.getInventory().setItem(1,new ItemStack(COOKED_BEEF,64));
        if(!Gallery.run.contains("skill"))for(int i=2;i<7;i++)p.getInventory().setItem(i,new ItemStack(SHIELD));
        p.teleportTo(p.serverLevel(),-428.5,71.01,-3286.5,180,9);
        p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
        p.inventoryMenu.broadcastFullState();
        log("forest "+p.position()+" difficulty="+p.serverLevel().getDifficulty()+" steps="+route.size());
        ready=true;
    }
    private static final Map<Class<?>,Method[]> pose=new HashMap<>();
    private static int warning(LivingEntity a)throws Exception{
        if(a instanceof Performer v)return v.impact()>0?v.impact()-v.age():999;
        Class<?> type=a.getClass();
        var methods=pose.get(type);
        if(methods==null){
            methods=new Method[]{type.getDeclaredMethod("activeClip"),type.getDeclaredMethod("clipAge")};
            for(var method:methods)method.setAccessible(true);
            pose.put(type,methods);
        }
        String id=(String)methods[0].invoke(a);
        int age=(int)methods[1].invoke(a);
        return switch(id){
            case "claw"->8-age;
            case "pounce"->14-age;
            case "string_line"->13-age;
            case "curtain_snap"->14-age;
            case "sound_cone"->age<4?999:Math.min(9,20-age);
            default->999;
        };
    }
    private static boolean acting(LocalPlayer p,LivingEntity a){
        if(!a.isAlive()||!a.isPickable()||Math.abs(a.getY()-p.getY())>3)return false;
        if(a instanceof Performer v){
            if(v.part()>1)return false;
            BlockPos center=v.part()==0?at(55,47,71):at(45,-18,38);
            var d=p.position().subtract(Vec3.atBottomCenterOf(center));
            return d.y>=-.18&&d.y<2.8&&Math.abs(d.x)<7.5&&Math.abs(d.z)<6.5;
        }
        return (a instanceof StageMob||a instanceof Ragling||a instanceof Threader)&&!((Mob)a).isNoAi();
    }
    private void release(Minecraft m){
        if(m.player.isUsingItem())m.gameMode.releaseUsingItem(m.player);
        m.options.keyUse.setDown(false);
    }
    private static void look(LocalPlayer p,Vec3 q){
        Live.look(p,q);
        p.setYHeadRot(p.getYRot());
    }
    private boolean approach(Minecraft m,Vec3 point,double radius,boolean attack){
        var p=m.player;
        var d=point.subtract(p.position());
        if(d.horizontalDistance()<radius&&Math.abs(d.y)<1.17)return true;
        if(!attack)look(p,point.add(0,1.52,0));
        m.options.keyJump.setDown(p.onGround()&&(d.y>.62||p.horizontalCollision&&stall>4));
        if(stall>10&&stall%20<9){
            var side=new Vec3(-d.z,0,d.x).normalize().scale(stall/20%2==0?1.39:-1.39);
            point=point.add(side);
        }
        Live.move(m,point,.055);
        return false;
    }
    private boolean swap(Minecraft m){
        var p=m.player;
        if(!p.getOffhandItem().isEmpty())return false;
        for(int i=2;i<7;i++)if(p.getInventory().getItem(i).is(SHIELD)){
            release(m);
            m.gameMode.handleInventoryMouseClick(p.inventoryMenu.containerId,36+i,40,ClickType.SWAP,p);
            log("replace shield "+t+" slot="+i);
            return true;
        }
        return false;
    }
    private Vec3 avoid=Vec3.ZERO;
    private int actor=-1,until,stepped;
    private boolean lane(Minecraft m,Vec3 v){
        var p=m.player;
        for(int i=1;i<=6;i++){
            AABB test=p.getBoundingBox().move(v.scale(.24*i));
            if(!m.level.noCollision(p,test)||!m.level.getBlockCollisions(p,test.move(0,-.8,0)).iterator().hasNext())return false;
        }
        return true;
    }
    private boolean sidestep(Minecraft m,LivingEntity a)throws Exception{
        if(a instanceof Performer||!Gallery.run.contains("skill"))return false;
        var p=m.player;
        if(t>until||a.getId()!=actor){
            Vec3 d=p.position().subtract(a.position()).multiply(1,0,1).normalize();
            if(d.lengthSqr()<.8)return false;
            Vec3 left=new Vec3(-d.z,0,d.x);
            String clip=String.valueOf(pose.get(a.getClass())[0].invoke(a));
            boolean back=clip.equals("curtain_snap")||clip.equals("claw");
            var first=back?d:left;
            var second=back?d.add(left).normalize():left.scale(-1);
            if(lane(m,first))avoid=first;
            else if(lane(m,second))avoid=second;
            else if(lane(m,d))avoid=d;
            else return false;
            until=t+15;actor=a.getId();stepped++;
        }
        release(m);
        look(p,a.getBoundingBox().getCenter());
        Live.move(m,p.position().add(avoid),.04);
        diagnostic="sidestep "+a.getType().toShortString();
        return true;
    }
    private boolean skirmish(Minecraft m)throws Exception{
        var p=m.player;
        LivingEntity enemy=null,incoming=null;
        double best=1.e7;
        int soon=11;
        for(var a:m.level.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(15,4,15),a->acting(p,a)&&p.hasLineOfSight(a))){
            double d=p.distanceToSqr(a);
            if(d<best){best=d;enemy=a;}
            int warn=warning(a);
            if(warn>=-1&&warn<soon){soon=warn;incoming=a;}
        }
        if(enemy==null)return false;
        if(p.getInventory().selected!=0){release(m);p.getInventory().selected=0;meal=0;}
        if(incoming==enemy&&enemy.getHealth()<=7&&p.canInteractWithEntity(enemy,0)&&p.getAttackStrengthScale(.5f)>=.99f)incoming=null;
        if(incoming!=null&&sidestep(m,incoming))return true;
        if(incoming!=null&&p.getOffhandItem().is(SHIELD)){
            diagnostic="raise "+incoming.getType().toShortString()+" in "+soon;
            look(p,incoming.getBoundingBox().getCenter());
            if(!p.isUsingItem())m.gameMode.useItem(p,InteractionHand.OFF_HAND);
            m.options.keyUse.setDown(true);
            return true;
        }
        release(m);
        Vec3 q=enemy.getBoundingBox().getCenter();
        diagnostic="enemy "+enemy.getType().toShortString()+" "+enemy.getHealth()+" at "+enemy.position();
        look(p,q);
        approach(m,enemy.position(),2.03,true);
        if(p.getAttackStrengthScale(.5f)<.99f||!p.canInteractWithEntity(enemy,0))return true;
        Vec3 eye=p.getEyePosition();
        var aim=eye.add(p.getViewVector(1).scale(p.entityInteractionRange()));
        if(!enemy.getBoundingBox().inflate(enemy.getPickRadius()).contains(eye)&&
                enemy.getBoundingBox().inflate(enemy.getPickRadius()).clip(eye,aim).isEmpty())return true;
        m.gameMode.attack(p,enemy);p.swing(InteractionHand.MAIN_HAND);swings++;
        return true;
    }
    private boolean use(Minecraft m,BlockPos b){
        var p=m.player;
        diagnostic="panel "+b;
        var state=m.level.getBlockState(b);
        look(p,state.is(Blocks.LEVER)?b.getCenter().add(0,0,-.36):b.getCenter());
        if(t-lastUse<10)return false;
        var hit=p.pick(p.blockInteractionRange(),1,false);
        if(!(hit instanceof BlockHitResult pick)||pick.getType()!=HitResult.Type.BLOCK||!pick.getBlockPos().equals(b))return false;
        var result=m.gameMode.useItemOn(p,InteractionHand.MAIN_HAND,pick);
        p.swing(InteractionHand.MAIN_HAND);
        log("use "+t+" "+b+" "+result);
        lastUse=t;
        return true;
    }
    private boolean flag(Minecraft m,String gate){
        if(checked.contains(gate))return true;
        m.getSingleplayerServer().execute(()->{
            try{if((boolean)completed.invoke(null,gate))checked.add(gate);}catch(Throwable ex){error=ex;}
        });
        return false;
    }
    private void next(){
        idx++;at=t;task=false;stall=0;attempts=0;
    }
    private boolean eat(Minecraft m){
        var p=m.player;
        if(meal>0){
            if(t-meal>40||t-meal>4&&!p.isUsingItem()){
                release(m);p.getInventory().selected=0;meal=0;rests++;
                return true;
            }
            m.options.keyUse.setDown(true);
            return true;
        }
        // A red warning can start while we recover. Cross the tracks before resting.
        if(new AABB(at(69,3,57)).inflate(2,1.35,2.7).intersects(p.getBoundingBox()))return false;
        int hunger=p.getFoodData().getFoodLevel();
        boolean landing=!visited.contains("step")&&p.getY()<-16&&p.getY()>-20&&p.distanceToSqr(Vec3.atCenterOf(at(103,-18,30)))<12*12;
        if((hunger<=15||hunger<20&&(p.getHealth()<17||landing))&&p.getInventory().getItem(1).is(COOKED_BEEF)){
            release(m);p.getInventory().selected=1;
            m.gameMode.useItem(p,InteractionHand.MAIN_HAND);m.options.keyUse.setDown(true);meal=t;
            return true;
        }
        return p.getHealth()<17&&hunger>=18&&t-at<490;
    }
    private int lightSeat;
    private static boolean lit(Minecraft m,BlockPos b){
        return m.level.getBlockState(b).getValue(net.minecraft.world.level.block.LeverBlock.POWERED);
    }
    private boolean lighting(Minecraft m,Mark c){
        if(lightSeat==0){
            if(!approach(m,Vec3.atBottomCenterOf(c.block),.24,false))return false;
            lightSeat=t;log("seat "+t+" "+m.player.position());
        }
        var warm=at(60,13,-30);
        var cold=at(66,13,-30);
        int mode=lit(m,warm)?1:lit(m,cold)?2:0;
        int age=t-lightSeat;
        int wants=age<25?0:age<113?1:age<215?2:0;
        diagnostic="seat "+age+" cue="+mode;
        if(mode!=wants){
            if(t-lastUse>11&&use(m,wants==1?warm:cold))log("desk "+t+" wants="+wants);
            return false;
        }
        // Pan up from the counters to the wheel, then to the icefall.
        double angle=Math.sin(.024*age);
        look(m.player,Vec3.atCenterOf(at(63,12,10)).add(angle*13,1.58+Math.sin(.04*age)*4.7,0));
        if(age>239){log("left seat "+t);next();}
        return false;
    }
    private boolean travel(Minecraft m,Mark c)throws Exception{
        var p=m.player;
        if(ride!=0){
            diagnostic="lift";
            if(p.getY()<=-17.99&&t-ride>127){ride=0;next();}
            else if(t-ride>195&&p.getY()>=2.99){ride=0;log("retry lift after "+t);}
            return false;
        }
        if(c.block.equals(at(63,12,-30)))return lighting(m,c);
        if(c.block.equals(at(39,6,7))&&!m.level.getBlockState(at(40,6,7)).isAir()){
            for(int i=0;i<7;i++)if(m.level.getBlockState(at(40,10,4+i)).is(Blocks.OCHRE_FROGLIGHT)){
                if(use(m,at(40,7,i>3?5:9))&&++attempts>9)throw new IllegalStateException("peg");
                return false;
            }
            return false;
        }
        if(!task){
            if(!approach(m,Vec3.atBottomCenterOf(c.block),c.id.equals("walk")?.39:.345,false))return false;
            if(c.id.equals("walk")){next();return false;}
            task=true;visit=t;
            log("visit "+t+" "+c.id+" pos="+p.position()+" hp="+p.getHealth());
            boolean fresh=visited.add(c.id);
            if(fresh)diagnostic="entered "+c.id;
        }
        String k=c.id;
        if(!Set.of("step","stage","out","box").contains(k)){
            String flag=(k.equals("jump")||k.equals("guard"))?k:"cast."+k;
            if(!flag(m,flag)){
                if(t-visit>12){
                    double angle=(t-visit)*Math.PI/192;
                    approach(m,Vec3.atBottomCenterOf(c.block).add(Math.sin(angle)*2.22,0,Math.cos(angle)*2.22),.36,false);
                }
                return false;
            }
        }
        if(k.startsWith("light")&&!flag(m,k)){
            var b=k.equals("light1")?at(79,38,74):at(78,32,37);
            if(!approach(m,Vec3.atBottomCenterOf(b.south(2).below()),.41,false))return false;
            look(p,b.getCenter());
            if((attempts==0||m.level.getBlockState(b.above()).is(Blocks.SEA_LANTERN)||t-lastUse>110)&&use(m,b))attempts++;
            return false;
        }
        if(k.equals("poster")&&bill==null){
            var b=at(36,17,61);
            if(approach(m,Vec3.atBottomCenterOf(b.west(2).south(2).below()),.37,false))use(m,b);
            return false;
        }
        if(k.equals("masks")&&!flag(m,"masks")){
            if(!approach(m,Vec3.atBottomCenterOf(at(56,16,57)),.35,false))return false;
            if(bill==null)throw new IllegalStateException("bill missing");
            plate=0;
            while(plate<3&&m.level.getBlockState(at(55+bill.charAt(plate)-48,17,60)).is(Blocks.SEA_LANTERN))plate++;
            if(plate<3)use(m,at(55+bill.charAt(plate)-48,17,60));
            return false;
        }
        if(k.equals("booth")&&visited.contains("view")){
            if(!approach(m,Vec3.atBottomCenterOf(at(92,3,75)),.39,false))return false;
            if(attempts==0){if(use(m,at(92,4,78)))attempts++;return false;}
            if(t-lastUse<23)return false;
        }
        if(k.equals("lift")){
            if(!approach(m,Vec3.atBottomCenterOf(c.block),.43,false))return false;
            if(use(m,at(26,4,55)))ride=t;
            return false;
        }
        if(k.equals("rest")&&!flag(m,"rest")){
            if(approach(m,Vec3.atBottomCenterOf(at(62,-18,39)),.41,false))use(m,at(62,-17,42));
            return false;
        }
        if(k.equals("out")){
            if(attempts==0){if(use(m,at(122,-30,66)))attempts++;return false;}
            if(t-lastUse<20)return false;
            if(p.getY()<66){attempts=0;return false;}
            if(visited.size()!=69||!won)throw new IllegalStateException("exit before completing the theatre");
            return true;
        }
        next();return false;
    }
    private boolean drive(Minecraft m)throws Exception{
        var p=m.player;
        Live.still(m);m.options.keyJump.setDown(false);
        var c=route.get(idx);
        if(previous.distanceToSqr(p.position())<.0004)stall++;else stall=0;
        previous=p.position();
        if(t%120==0||p.getHealth()<lastHealth||stall>40&&t%40==0)log("tick "+t+" index="+idx+" target="+c+" pos="+p.position()+
                " hp="+p.getHealth()+" food="+p.getFoodData().getFoodLevel()+" swings="+swings+" "+diagnostic);
        lastHealth=p.getHealth();
        if(!p.isAlive())throw new IllegalStateException("death at "+p.position());
        if(t-at>8000||t>50000)throw new IllegalStateException("timeout "+idx+" "+p.position());
        if(t-at>1800&&!visited.contains("step"))throw new IllegalStateException("stuck "+idx+" "+diagnostic);
        if(m.screen!=null){if(p.containerMenu!=p.inventoryMenu)p.closeContainer();else m.setScreen(null);return false;}
        if(swap(m))return false;
        diagnostic="walking";
        if(visited.contains("step")&&!won){
            String move=fight.play(m);
            String frameName=(fight.secondPhase()?"second_":"first_")+move;
            if(!action.equals(frameName)||slashes!=fight.attacks()){
                log("battle "+t+" "+frameName+" swings="+fight.attacks()+" hp="+p.getHealth());
                action=frameName;slashes=fight.attacks();
            }
            diagnostic="arena "+move;
            if(fight.passed&&diagnostic.endsWith("bow")&&flag(m,"victory")){
                won=true;
                while(idx<route.size()&&!route.get(idx).id.equals("stage"))next();
                task=false;
                log("stage clear "+t+" "+p.position());
            }
            return false;
        }
        if(skirmish(m)||eat(m))return false;
        release(m);
        return travel(m,c);
    }
    void tick(Minecraft m)throws Exception{
        if(error!=null)throw new IllegalStateException(error);
        var s=m.getSingleplayerServer();
        m.options.hideGui=false;
        if(!started){
            started=true;m.options.fov().set(77);
            s.execute(()->{try{setup(s.getPlayerList().getPlayers().getFirst());}catch(Throwable ex){error=ex;}});
            return;
        }
        if(!ready)return;
        if(!rolling){
            if(++settle<145)return;
            if(settle==145){
                s.execute(()->s.getPlayerList().getPlayers().getFirst().setGameMode(GameType.SURVIVAL));
                return;
            }
            if(m.gameMode.getPlayerMode()!=GameType.SURVIVAL||settle<182)return;
            if(!m.player.getMainHandItem().is(DIAMOND_SWORD)||m.player.getArmorValue()!=20)throw new IllegalStateException("kit");
            log("START "+Gallery.run+" "+m.gameMode.getPlayerMode()+" "+m.player.position()+" armor="+m.player.getArmorValue());
            recorder=new Recorder(m,folder);
            rolling=true;
            return;
        }
        boolean ok=false;
        try{
            SoundCheck.mark(m,t);
            ok=drive(m);
            var shot=ok?"exit":t==0?"forest":diagnostic.startsWith("entered ")?diagnostic.substring(8):null;
            recorder.frame(m,shot==null?null:folder.resolve(shot+".png"));
            t++;
        }catch(Throwable ex){
            log("FAIL "+ex+" tick="+t+" room="+route.get(idx)+" stopped="+m.player.position()+" goal="+diagnostic);
            recorder.frame(m,folder.resolve("problem.png"));recorder.close();throw ex;
        }
        if(ok){
            recorder.close();
            log("END ticks="+t+" all="+visited.size()+" roomSwings="+swings+" bossSwings="+fight.attacks()+" meals="+rests+" sidesteps="+stepped+" hp="+m.player.getHealth()+" exit="+m.player.position());
            System.out.println("GALLERY DONE");m.stop();
        }
    }
}
