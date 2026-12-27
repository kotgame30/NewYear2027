package d03;

import com.mojang.authlib.GameProfile;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.level.*;
import net.minecraft.stats.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import static d03.GlassQA.*;

/**
 * Opt-in second walker on a disposable, unpublished integrated game.
 * No connections. The profile belongs to the level only. The first walker operates
 * the machinery. The second uses movement input on the server and its own inventory.
 */
final class Partner {
    static final UUID BOSS=UUID.nameUUIDFromBytes("fwnocturne--1".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    static final class Scout extends FakePlayer {
        Scout(ServerLevel level){super(level,new GameProfile(new UUID(413030,24),"D03Partner"));}
        // FakePlayerNetHandler.teleport returns without doing anything. Execute
        // only the two actual, absolute W11 tp commands on this networkless body.
        // Never initiate travel from its AI or substitute the destination.
        final Map<String,Vec3> expected=new HashMap<>();
        String transport;
        int transports;
        void authorize(Path dir,String key,String hash)throws Exception{
            var file=dir.resolve(key+".mcfunction");
            String actual=HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
            if(!actual.equals(hash))throw new IllegalStateException("Changed W11 transport "+key);
            var lines=Files.readAllLines(file).stream().filter(l->l.startsWith("tp @s ")).toList();
            if(lines.size()!=1)throw new AssertionError("Travel function");
            String[] v=lines.getFirst().split(" ");
            expected.put("aurora:"+key,new Vec3(Double.parseDouble(v[2]),Double.parseDouble(v[3]),Double.parseDouble(v[4])));
        }
        @Override public boolean teleportTo(ServerLevel l,double x,double y,double z,Set<RelativeMovement> relative,float yaw,float pitch){
            Vec3 target=new Vec3(x,y,z);
            if(l!=serverLevel()||!relative.isEmpty()||transport==null||!target.equals(expected.get(transport))
                    ||transports>=2||!transport.equals(transports==0?"aurora:down":"aurora:escape"))
                throw new AssertionError("Unexpected action "+transport+" "+relative+" "+target);
            Vec3 from=position();
            if(!super.teleportTo(l,x,y,z,relative,yaw,pitch))throw new AssertionError("Rejected travel "+transport);
            if(!position().equals(target))moveTo(x,y,z,yaw,pitch);
            System.out.printf("D03 ALLY transport %s from=%s target=%s%n",transport,from,target);
            transports++;
            return true;
        }
        @Override public boolean isInvulnerableTo(DamageSource s){return isInvulnerable();}
        @Override public boolean canHarmPlayer(Player p){return getServer().isPvpAllowed()&&!isAlliedTo(p);}
        @Override public void awardStat(Stat<?> stat,int n){
            if(stat==Stats.CUSTOM.get(Stats.CROUCH_TIME))getScoreboard().forAllObjectives(stat,this,score->score.add(n));
            if(stat==Stats.ITEM_USED.get(Items.COOKED_BEEF))steak+=n;
            if(stat==Stats.ITEM_USED.get(Items.GOLDEN_APPLE))apples+=n;
        }
        @Override public boolean hurt(DamageSource source,float n){
            float old=getHealth();
            boolean result=super.hurt(source,n);
            if(old>getHealth()){hits++;lost+=old-getHealth();}
            return result;
        }
        int steak,apples,hits;
        float lost;
    }
    final StringBuilder trace=new StringBuilder("time,stage,x,y,z,hp,hostX,hostY,hostZ,onGround,arena,hits,boss\n");
    final List<String> rules=new ArrayList<>();
    final List<List<Vec3>> path=new ArrayList<>();
    final List<String> names=new ArrayList<>();
    ServerPlayer host;
    ServerLevel level;
    Scout p;
    boolean running,admitted,escaped;
    volatile boolean down,started;
    volatile boolean complete;
    volatile String failure;
    volatile int leader,waypoint;
    volatile double gap;
    volatile int leg;
    int index,ticks,cooldown,stale;
    double best=1e6;
    int contacts,attempts,strokes,defences,sprint,jumps;
    float low=20;
    Vec3 last;
    void start(Walk walk,ServerPlayer host) {
        try {
            if(!(host.getServer() instanceof IntegratedServer s)||s.isPublished()||!s.isDemo()
                    ||s.getPlayerList().getPlayerCount()!=1||!Files.isRegularFile(Path.of(".d03"))||!mode.equals("steam"))
                throw new IllegalStateException("Companion limited to the isolated, unpublished demo");
            this.host=host;
            level=host.serverLevel();
            if(level!=s.overworld()||level.players().size()!=1)throw new IllegalStateException("Private demo only");
            for(var leg:walk.path)path.add(List.copyOf(leg));
            names.addAll(walk.names);
            // Global @a selectors omit a level-only FakePlayer. Reuse just the W11
            // transport and key-release lines, with this entity as the sole subject.
            // No puzzle-state writes, teleport commands or substitutions of coordinates.
            Path script=Path.of("saves/Demo_World/datapacks/aurora/data/aurora/function/tick.mcfunction");
            String sha=HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(script)));
            if(!sha.equals("301441699731b6bd6a95ee67ff3720138b9471010e942175536b48f8fc65f2cd"))throw new IllegalStateException("Unrecognised travel logic");
            for(String line:Files.readAllLines(script)){
                if(line.startsWith("scoreboard players remove @a[scores={aurLock=")
                   ||line.startsWith("execute as @a[scores={aurLock=")
                   ||line.startsWith("scoreboard players set @a[tag=aurora_init] aurSneak ")
                   ||line.startsWith("execute as @a[gamemode=!creative,gamemode=!spectator,tag=aurora_init] at @s ")
                     &&(line.contains(" run function aurora:")||line.endsWith("run tag @s remove aurora_arena")))
                    rules.add(line.replace("@a[","@s["));
            }
            if(rules.size()!=12)throw new IllegalStateException("Transport rules "+rules.size());
            p=new Scout(level);
            p.authorize(script.getParent(),"down","1228269f836ef5663c348ea9013441066d84df774b8e603195c919aba21e586f");
            p.authorize(script.getParent(),"escape","91768188da0ea401b09ccc08845bb5d8cc930cc7d48b267ce20f2163060706d1");
            p.setGameMode(GameType.SURVIVAL);
            var grace=ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");grace.setAccessible(true);
            grace.setInt(p,0);
            p.setInvulnerable(false);
            p.setPos(2169.5,69,-2675.5);
            for(var slot:List.of(EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,
                    EquipmentSlot.FEET,EquipmentSlot.MAINHAND,EquipmentSlot.OFFHAND))
                p.setItemSlot(slot,host.getItemBySlot(slot).copy());
            for(int i=1;i<=2;i++)p.getInventory().items.set(i,host.getInventory().items.get(i).copy());
            if(p.isInvulnerable()||!p.getMainHandItem().is(Items.DIAMOND_SWORD)
               ||!p.getActiveEffects().isEmpty())throw new IllegalStateException("Partner loadout");
            host.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(p)));
            level.addNewPlayer(p);
            last=p.position();running=true;
            System.out.printf("D03 ALLY start pos=%s attack=%s armor=%d rules=%d sha=%s%n",p.position(),
                    p.getMainHandItem(),p.getArmorValue(),rules.size(),sha);
        } catch(Throwable ex){problem(ex);}
    }
    void problem(Throwable ex){
        running=false;ex.printStackTrace();
        failure=ex.toString();
        System.out.println("D03 ALLY FAIL "+failure);
    }
    void observe(int a,int b){
        waypoint=b;leader=a;
    }
    boolean waitFor(int stage,boolean nearEnd){
        if(!started||failure!=null||complete)return false;
        String name=names.get(stage);
        if(name.equals("escape"))return false;
        if(name.equals("boss")||name.equals("valve")||name.equals("return"))return false;
        if(name.equals("heat")&&!down)return true;
        if(name.equals("gate")&&nearEnd)return leg<stage||gap>4;
        if(name.equals("threshold")&&nearEnd)return leg<stage||gap>3.1;
        return gap>10;
    }
    void tick(ServerTickEvent.Post event){
        if(!running||event.getServer()!=level.getServer())return;
        try {
            if(((IntegratedServer)event.getServer()).isPublished()||event.getServer().getPlayerList().getPlayerCount()!=1)
                throw new IllegalStateException("No LAN or other client allowed");
            if(!started)return;
            drive();
        }catch(Throwable ex){problem(ex);}
    }
    void drive()throws Exception{
        ticks++;
        gap=p.distanceTo(host);
        low=Math.min(low,p.getHealth());
        if(!p.isAlive()||p.isRemoved()||p.isInvulnerable()||p.getAbilities().flying)throw new AssertionError("Partner unavailable");
        if(ticks==3){
            System.out.printf("D03 ALLY loadout hp=%s armor=%d sword=%s active=%s%n",p.getHealth(),p.getArmorValue(),p.getMainHandItem(),p.getActiveEffects());
            // Equipment is detected and its attributes installed on the first living tick.
            if(p.getArmorValue()!=20||!p.getMainHandItem().is(Items.DIAMOND_SWORD)||!p.getActiveEffects().isEmpty())
                throw new AssertionError("Unequipped partner");
        }
        if(ticks>15500||stale>440)throw new AssertionError("Partner stalled "+leg+" "+index+" "+p.position());
        String stage=names.get(leg);
        boolean boss=stage.equals("boss"),exit=stage.equals("escape");
        if(ticks%2==1||boss||exit){
            trace.append(ticks).append(',').append(stage);
            for(double n:new double[]{p.getX(),p.getY(),p.getZ(),p.getHealth(),host.getX(),host.getY(),host.getZ()})
                trace.append(',').append(Math.round(n*100.)/100.);
            trace.append(',').append(p.onGround()?1:0).append(',').append(p.getTags().contains("aurora_arena")?1:0)
                .append(',').append(contacts).append(',').append(strokes).append('\n');
        }
        if(ticks==21||ticks%120==1||stale>90&&stale%32==0)
            System.out.printf(Locale.US,"D03 ALLY at t=%d %s[%d] lead=%d,%d pos=%s hp=%.2f ground=%s gap=%.1f stale=%d init=%s%n",
                ticks,stage,index,leader,waypoint,p.position(),p.getHealth(),p.onGround(),gap,stale,p.getTags().contains("aurora_init"));
        if(p.getTags().contains("aurora_arena")&&!admitted){
            admitted=true;
            System.out.printf("D03 ALLY crossed t=%d pos=%s stage=%s%n",ticks,p.position(),stage);
        }
        if(p.getY()<120&&stage.equals("lift")){
            if(!p.getTags().contains("aurora_init")||val(p,"vent")!=1||p.distanceToSqr(2195.5,103,-2831.5)>6)
                throw new AssertionError("Unexpected descent");
            down=true;next();stage=names.get(leg);
        }
        if(exit&&p.getY()>120){
            escaped=true;
            if(host.getY()>120){finish();return;}
        }
        p.zza=p.xxa=0;
        p.setSprinting(false);p.setShiftKeyDown(false);
        if(escaped){step();return;}
        if(boss&&value(p,"llposts","cleared")==1){
            next();
            path.set(leg,ExitPath.adapt(level,p.position(),path.get(leg)));
            step();return;
        }
        if(p.isUsingItem()&&p.getUsedItemHand()==InteractionHand.MAIN_HAND){step();return;}
        if(p.getHealth()<12&&!p.getInventory().items.get(2).isEmpty()
            ||p.getFoodData().getFoodLevel()<16&&!p.getInventory().items.get(1).isEmpty()){
            p.stopUsingItem();p.getInventory().selected=p.getHealth()<12?2:1;
            p.getMainHandItem().use(level,p,InteractionHand.MAIN_HAND);step();return;
        }
        p.getInventory().selected=0;
        if(boss&&admitted&&level.getEntity(BOSS) instanceof LivingEntity a&&a.isAlive()){
            fight(a,true);step();return;
        }
        if(p.isUsingItem())p.releaseUsingItem();
        if(!exit&&!boss&&p.getAttackStrengthScale(0)>.93){
            var foe=near();
            if(foe!=null){fight(foe,false);step();return;}
        }
        var route=path.get(leg);
        while(index<route.size()){
            Vec3 v=route.get(index),diff=v.subtract(p.position());
            if((diff.horizontalDistance()>.5&&!(stage.equals("stairs")&&p.getZ()<=v.z+.43))||v.y!=0&&Math.abs(diff.y)>1.04)break;
            index++;best=1e6;stale=0;
        }
        if(index>=route.size()){
            if(stage.equals("lift")||exit){
                Vec3 dest=stage.equals("lift")?new Vec3(2195.5,141,-2831.5):new Vec3(2168.5,65,-2803.5);
                if(p.position().subtract(dest).horizontalDistance()>.92)gotoPoint(dest,false);
                else {p.setShiftKeyDown(true);stale++;}
            }else if(leader>leg||leader==leg&&(stage.equals("threshold")||stage.equals("stairs"))){
                next();
            }else if(boss&&!admitted)throw new AssertionError("No entry by foot");
        }else if(leg<leader||leg==leader&&(boss||exit||waypoint-index>1||gap>2.42||waypoint>=route.size())){
            gotoPoint(route.get(index),gap>4.5&&!stage.equals("threshold")&&!stage.equals("stairs"));
        }
        step();
    }
    void step(){
        Vec3 before=p.position();
        p.doTick();
        Vec3 delta=p.position().subtract(before);
        p.setKnownMovement(delta);
        // ServerPlayer.travel already accounts for this movement once.
        if(p.getTags().contains("aurora_init")){
            var current=level.getServer();
            for(String line:rules){
                p.transport=line.contains(" run function ")?line.substring(line.lastIndexOf(' ')+1):null;
                try{
                    current.getCommands().performPrefixedCommand(
                        current.createCommandSourceStack().withEntity(p).withPosition(p.position()).withSuppressedOutput(),line);
                }finally{p.transport=null;}
            }
        }
        double separation=p.position().distanceTo(last);
        if(separation>1.8)System.out.printf("D03 ALLY transition t=%d from=%s to=%s%n",ticks,last,p.position());
        last=p.position();
    }
    void gotoPoint(Vec3 pos,boolean fast){
        Vec3 d=pos.subtract(p.position());double dist=d.horizontalDistance();
        if(dist<best-.03){best=dist;stale=0;}else stale++;
        if(dist>.12){
            p.lookAt(EntityAnchorArgument.Anchor.EYES,new Vec3(pos.x,p.getEyeY(),pos.z));
            p.zza=(float)Math.min(1,dist*3);
            if(fast&&dist>.72&&p.getFoodData().getFoodLevel()>6){p.setSprinting(true);sprint++;}
        }
        if(p.onGround()&&(d.y>.55&&!names.get(leg).equals("gate")||stale>=18&&stale%15==3)){
            p.jumpFromGround();jumps++;
        }
    }
    LivingEntity near(){
        LivingEntity closest=null;double best=8.75;
        for(var e:level.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(3.2))){
            if(!e.isAlive()||!id(e).startsWith("fwnocturne:"))continue;
            double d=e.getBoundingBox().distanceToSqr(p.getEyePosition());
            if(d<=best&&p.hasLineOfSight(e)){closest=e;best=d;}
        }
        return closest;
    }
    void fight(LivingEntity a,boolean finalFight){
        p.lookAt(EntityAnchorArgument.Anchor.EYES,a.getBoundingBox().getCenter());
        boolean reach=a.getBoundingBox().distanceToSqr(p.getEyePosition())<=8.78&&p.hasLineOfSight(a);
        // Close the gap first. Slow-walking behind the shield allows a mobile
        // target to kite the second fighter all the way around the dead tree.
        if(finalFight&&!reach){
            if(p.isUsingItem())p.releaseUsingItem();
            p.zza=1;
            if(p.distanceTo(a)>5&&p.getFoodData().getFoodLevel()>6){p.setSprinting(true);sprint++;}
            if(p.onGround()&&p.horizontalCollision&&ticks%14==3)p.jumpFromGround();
            return;
        }
        if(reach&&p.getAttackStrengthScale(0)>.95&&ticks>=cooldown){
            if(p.isUsingItem())p.releaseUsingItem();
            float hp=a.getHealth();
            p.attack(a);p.swing(InteractionHand.MAIN_HAND);attempts++;
            if(a.getHealth()<hp){
                contacts++;
                if(finalFight){
                    strokes++;
                    System.out.printf(Locale.US,"D03 ALLY hit t=%d hp=%.3f after=%.3f distance=%.2f%n",ticks,hp,a.getHealth(),p.distanceTo(a));
                }
            }
            cooldown=ticks+(finalFight?17:12);
        }else if(finalFight&&!p.isUsingItem()&&p.getOffhandItem().is(Items.SHIELD)&&!p.getCooldowns().isOnCooldown(Items.SHIELD)){
            p.getOffhandItem().use(level,p,InteractionHand.OFF_HAND);defences++;
        }
        if(finalFight&&p.distanceTo(a)>2.57){
            p.zza=p.isUsingItem()?.23f:1;
            p.xxa=.18f;
        }
    }
    void next(){
        System.out.printf("D03 ALLY passed %s t=%d at=%s hits=%d boss=%d%n",names.get(leg),ticks,p.position(),contacts,strokes);
        leg++;index=stale=0;best=1e6;
    }
    void finish()throws Exception{
        int trophy=p.getInventory().countItem(Items.SPYGLASS)+host.getInventory().countItem(Items.SPYGLASS);
        int a=host.getInventory().countItem(Items.POTION),b=p.getInventory().countItem(Items.POTION);
        Files.writeString(out.resolve("partner.csv"),trace,StandardOpenOption.CREATE_NEW);
        if(p.transports!=2||!admitted||!down||!escaped||strokes<1||contacts<=strokes||low<=0||trophy!=1||a==0||b==0||value(p,"llposts","cleared")!=1
           ||p.getTags().contains("aurora_arena")||host.getTags().contains("aurora_arena")
           ||p.distanceToSqr(2168.5,141,-2782.5)>15||host.distanceToSqr(2168.5,141,-2782.5)>15)
            throw new AssertionError("Incomplete duo "+p.position()+" "+host.position()+" boss="+strokes+" receipts="+a+"/"+b+" trophy="+trophy);
        System.out.printf(Locale.US,"D03 ALLY PASS t=%d attacks=%d landed=%d boss=%d guards=%d hurt=%d lost=%.3f min=%.3f steak=%d apples=%d jumps=%d receipts=%d,%d trophy=%d%n",
                ticks,attempts,contacts,strokes,defences,p.hits,p.lost,low,p.steak,p.apples,jumps,a,b,trophy);
        running=false;complete=true;
    }
}
