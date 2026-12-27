package fw.forestproof;
import static fw.forestproof.ForestProof.*;
import static fw.forestproof.Probe.*;
import fw.witchvisual.*;
import java.util.*;
import java.nio.file.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.api.distmarker.Dist;

/** Uses the QA client like a player. Portal, block placement, scripted kills and server-side motion are not used in this test. */
@EventBusSubscriber(modid="forestproof",value=Dist.CLIENT)
public class March implements ForestProof.Driver {
    public void serverStep()throws Exception{tick();}
    public void clientStep(Minecraft m){drive(m);}

    record Goal(String id,Vec3 v){}
    static ArrayList<Goal> goals=new ArrayList<>();
    static volatile boolean walking,finish,win;
    static volatile int node;
    static int t,stuck,noHit,foodTicks,shotTicks,lastBolt=-50,lastUse,lastHit=-20,lastShot,wait,step,age,obstruct,died,kills,idxPeak,lastProg,backoff,hold,shotId,close;
    static String label="1";
    static boolean down=false;
    static Set<String> kinds=new TreeSet<>(),flags=new TreeSet<>();
    static WitchMob boss;
    static Map<String,Integer> slain=new TreeMap<>();
    static int phase,ending,peakStamp;
    static volatile int spawned=-200;
    static volatile boolean entering;
    static void event(String msg){log("MARCH "+t+" "+node+" "+msg);}
    static String fmt(Vec3 a){return String.format(Locale.ROOT,"%.2f %.2f %.2f",a.x,a.y,a.z);}
    static String kind(Entity b){return BuiltInRegistries.ENTITY_TYPE.getKey(b.getType()).getPath();}
    @SubscribeEvent public static void death(LivingDeathEvent e){
        if(!MODE.startsWith("march")||!walking||e.getEntity().level().isClientSide)return;
        LivingEntity v=e.getEntity();
        if(v==p){event("DEATH "+fmt(p.position())+" cause="+e.getSource().getMsgId()+" camp="+p.getRespawnPosition());died++;}
        else if(v.getTags().contains("whiteforest")){
            int kill=slain.merge(kind(v),1,Integer::sum);
            if(e.getSource().getEntity()==p)kills++;
            if(kill<=2||v.getMaxHealth()>100)event("DOWN "+kind(v)+" "+fmt(v.position())+" cause="+e.getSource().getMsgId());
        }
    }
    static void setup(){
        // Disposable client only. Move the issued atlas, equip once and arrive at the bottom of the trail.
        var inv=p.getInventory();
        for(int i=0;i<9;i++)if(!inv.getItem(i).isEmpty()){
            for(int j=35;j>=9;j--)if(inv.getItem(j).isEmpty()){inv.setItem(j,inv.removeItemNoUpdate(i));break;}
        }
        var items=new net.minecraft.world.item.Item[]{Items.DIAMOND_SWORD,Items.BOW,Items.COOKED_BEEF,Items.GOLDEN_APPLE,Items.ARROW,Items.ARROW,Items.IRON_SWORD,Items.SHIELD};
        int[] counts={1,1,48,18,64,64,1,1};
        for(int i=0;i<items.length;i++)inv.setItem(i,new net.minecraft.world.item.ItemStack(items[i],counts[i]));
        p.setItemSlot(EquipmentSlot.OFFHAND,new net.minecraft.world.item.ItemStack(Items.SHIELD));
        p.setItemSlot(EquipmentSlot.HEAD,new net.minecraft.world.item.ItemStack(Items.DIAMOND_HELMET));
        p.setItemSlot(EquipmentSlot.CHEST,new net.minecraft.world.item.ItemStack(Items.DIAMOND_CHESTPLATE));
        p.setItemSlot(EquipmentSlot.LEGS,new net.minecraft.world.item.ItemStack(Items.DIAMOND_LEGGINGS));
        p.setItemSlot(EquipmentSlot.FEET,new net.minecraft.world.item.ItemStack(Items.DIAMOND_BOOTS));
        p.containerMenu.broadcastChanges();
        var v=goals.getFirst().v;
        p.teleportTo(l,v.x,v.y,v.z,90f,0f);
    }
    static void tick()throws Exception{
        if(goals.isEmpty()){
            for(var line:Files.readAllLines(Path.of("march.txt"))){
                var a=line.split(" ");goals.add(new Goal(a[0],new Vec3(Double.parseDouble(a[1]),Double.parseDouble(a[2]),Double.parseDouble(a[3]))));
            }
            if(!Files.exists(Path.of("continue.txt")))setup();
            event("ENTRY "+p.position()+" mode="+p.gameMode.getGameModeForPlayer()+" armor="+p.getArmorValue()+" realm="+p.getServer().getWorldData().getLevelName()+" goals="+goals.size());
        }
        if(clock<100)return;
        if(!walking){
            p.setGameMode(GameType.SURVIVAL);
            if(Files.exists(Path.of("continue.txt")))node=Math.min(goals.size()-1,Integer.parseInt(Files.readString(Path.of("continue.txt")).strip()));
            for(int i=0;i<node;i++)if(goals.get(i).id.equals("pack"))packed=true;
            walking=true;
        }
        if(!p.isAlive()){spawned=t;return;}
        if(!goals.getLast().id.equals("14")&&node>=goals.size()){
            win=p.position().distanceTo(goals.getLast().v)<2&&(!MODE.equals("marchHart")||marked().contains("hart"));
            result("reached "+goals.getLast().id);return;
        }
        if(!finish&&goals.getLast().id.equals("14")&&node>=goals.size()-21){
            for(var e:l.getAllEntities())if(e instanceof WitchMob w&&!w.isReflection()&&w.getTags().contains("mistress"))boss=w;
            if(boss!=null&&boss.distanceTo(p)<25.5){
                WitchBattleQA.anchor=at(.5,-15,66.5);WitchBattleQA.bossId=boss.getId();
                event("LAKE "+fmt(p.position())+" hp="+p.getHealth()+" arrows="+p.getInventory().countItem(Items.ARROW)+" blade="+p.getInventory().getItem(0)+" kills="+kills+" deaths="+died);
                WitchBattleQA.ready=true;finish=true;
            }
        }
        if(finish){
            WitchBattleQA.elapsed++;
            if(WitchBattleQA.elapsed%92==1||boss.phase()!=phase)
                frame=String.format("lake_%05d_phase%d_action%d",t,boss.phase(),boss.clip());
            if(phase!=boss.phase()||WitchBattleQA.elapsed%200==0){
                phase=boss.phase();event("DUEL "+phase+" boss="+boss.getHealth()+" player="+p.getHealth()+" mask="+boss.destroyedMask()+" dist="+p.distanceTo(boss));
            }
            if(!boss.isAlive()&&++ending>109){
                event("MONOLITH beat="+Probe.value(l,"mistress"));
                win=marked().contains("mistress");result("finished");
            }else if(WitchBattleQA.elapsed>6000)result("duel exceeded 5 minutes");
        }
        if(t%180==7&&t>0&&node<goals.size())event("STEP "+label+" "+fmt(p.position())+" to="+fmt(goals.get(node).v)+" hp="+p.getHealth()+" hunger="+p.getFoodData().getFoodLevel()+" armor="+p.getArmorValue()+" kills="+kills+" deaths="+died+" camp="+p.getRespawnPosition());
        if(t>60000)result("limit");
    }
    static void result(String why){
        if(done)return;
        WitchBattleQA.done=true;
        progress();event("RESULT "+why+" end="+win+" kills="+kills+" deaths="+died+" fallen="+slain+" flags="+flags+" types="+kinds);exit("march");
    }
    static void move(Minecraft m,boolean up,boolean jump){
        m.options.keyUp.setDown(up);m.options.keyDown.setDown(false);m.options.keyLeft.setDown(false);m.options.keyRight.setDown(false);m.options.keyJump.setDown(jump);m.options.keySprint.setDown(false);
    }
    static void release(Minecraft m){
        m.options.keyUse.setDown(false);
        if(m.player.isUsingItem())m.gameMode.releaseUsingItem(m.player);
        foodTicks=0;shotTicks=0;
    }
    static void look(LocalPlayer q,Vec3 v){Vec3 d=v.subtract(q.getEyePosition());
        q.setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));q.setXRot((float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance())));}
    static void start(Minecraft m,int slot){
        m.player.getInventory().selected=slot;m.options.keyUse.setDown(true);m.gameMode.useItem(m.player,InteractionHand.MAIN_HAND);
    }
    static Vec3 center(Entity e){var c=e.getBoundingBox().getCenter();return c.add(0,Math.min(.4,e.getBbHeight()*.13),0);}
    static boolean see(Minecraft m,Vec3 point){
        var q=m.player;return m.level.clip(new ClipContext(q.getEyePosition(),point,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,q)).getType()==HitResult.Type.MISS;
    }
    static Entity ray(Minecraft m){
        var q=m.player;Vec3 a=q.getEyePosition(),b=a.add(q.getViewVector(1).scale(q.entityInteractionRange()));
        var hit=m.level.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,q));
        double max=hit.getType()==HitResult.Type.MISS?a.distanceToSqr(b):a.distanceToSqr(hit.getLocation());
        var r=ProjectileUtil.getEntityHitResult(q,a,b,q.getBoundingBox().expandTowards(b.subtract(a)).inflate(1.0),v->v.isPickable()&&!v.isSpectator(),max);
        return r==null?null:r.getEntity();
    }
    static boolean enemy(Entity e){
        var id=BuiltInRegistries.ENTITY_TYPE.getKey(e.getType());
        return id.getNamespace().equals("rimewild")&&!id.getPath().equals("snowhare")&&e instanceof LivingEntity&&e.isAlive()&&e.isPickable();
    }
    static boolean fight(Minecraft m){
        LocalPlayer q=m.player;
        var all=m.level.getEntities(q,q.getBoundingBox().inflate(14),March::enemy);
        var e=all.stream().filter(x->see(m,center(x))).min(Comparator.comparingDouble(q::distanceToSqr)).orElse(null);
        var inv=q.getInventory();double gap=e==null?1e6:q.distanceTo(e);
        if(e!=null&&kinds.add(kind(e)))event("CONTACT "+kind(e)+" at "+fmt(e.position()));
        boolean heal=q.getHealth()<(packed?14:11)&&inv.getItem(3).is(Items.GOLDEN_APPLE);
        boolean hunger=q.getFoodData().getFoodLevel()<=(q.getHealth()<12?18:15)&&inv.getItem(2).is(Items.COOKED_BEEF);
        if(foodTicks>0){
            if(q.isUsingItem()&&t-foodTicks<37){m.options.keyUse.setDown(true);move(m,false,false);return true;}
            release(m);lastUse=t;
        }
        if((heal||hunger)&&t-lastUse>30&&(gap>4||heal)){
            release(m);
            if(packed&&q.distanceToSqr(at(31.5,-5.,122.5))<32)look(q,q.getEyePosition().add(0,1.3,-1));
            foodTicks=t;start(m,heal?3:2);move(m,false,false);return true;
        }
        if(e==null||gap>13){if(shotTicks>0)release(m);return false;}
        var aim=center(e);
        if(gap<3.51){
            if(shotTicks>0)release(m);
            if(!inv.getItem(0).is(Items.DIAMOND_SWORD)&&!inv.getItem(0).is(Items.IRON_SWORD)&&inv.getItem(6).is(Items.IRON_SWORD))inv.selected=6;else inv.selected=0;
            look(q,aim);
            var target=ray(m);
            if(target!=null&&enemy(target)){
                if(q.getAttackStrengthScale(0)>.917&&t-lastHit>12){
                    m.gameMode.attack(q,target);q.swing(InteractionHand.MAIN_HAND);lastHit=t;
                }
                move(m,false,false);
                return true;
            }
        }
        boolean flying=kind(e).equals("snowowl")||kind(e).equals("hushbell");
        boolean shoot=(gap>6&&gap<11&&inv.countItem(Items.ARROW)>24||flying&&gap<12||e instanceof LivingEntity v&&v.getMaxHealth()>=130);
        if(shoot&&inv.getItem(1).is(Items.BOW)&&inv.countItem(Items.ARROW)>0&&gap>3.1&&t-lastBolt>10){
            aim=aim.add(0,.00284*gap*gap,0);look(q,aim);
            move(m,false,false);
            if(shotTicks==0){start(m,1);shotTicks=t;shotId=e.getId();}
            else if(q.isUsingItem()&&q.getTicksUsingItem()<20&&t-shotTicks<25){m.options.keyUse.setDown(true);}
            else{release(m);lastBolt=t;}
            return true;
        }
        if(shotTicks>0){release(m);lastBolt=t;}
        return false;
    }
    static boolean use(Minecraft m,String k){
        if(Probe.value(m.level,k)>0){
            if(flags.add(k))event("ACTIVATED "+k);
            if(Probe.value(m.level,k)<15){move(m,false,false);return false;}
            return true;
        }
        LocalPlayer q=m.player;
        for(var s:Probe.click.entrySet())if(s.getValue().equals(k)){
            var at=BlockPos.of(s.getKey());
            var shape=m.level.getBlockState(at).getShape(m.level,at);
            if(shape.isEmpty())continue;
            Vec3 v=shape.bounds().getCenter().add(at.getX(),at.getY(),at.getZ());
            if(q.getEyePosition().distanceTo(v)>4.47)continue;
            var hit=m.level.clip(new ClipContext(q.getEyePosition(),v,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,q));
            if(hit.getType()==HitResult.Type.MISS||!k.equals(Probe.click.get(hit.getBlockPos().asLong())))continue;
            look(q,v);move(m,false,false);
            if(t-lastUse>9){
                q.getInventory().selected=0;
                m.gameMode.useItemOn(q,InteractionHand.MAIN_HAND,hit);q.swing(InteractionHand.MAIN_HAND);lastUse=t;
            }
            return false;
        }
        return false;
    }
    static void resume(LocalPlayer q){
        int from=Math.max(node-380,0);int to=Math.min(node+7,goals.size()-1);int best=from;
        for(int i=from;i<=to;i++)if(q.position().distanceTo(goals.get(i).v)<q.position().distanceTo(goals.get(best).v))best=i;
        node=best;stuck=0;lastProg=t;
        event("REJOIN "+fmt(q.position())+" waypoint="+fmt(goals.get(best).v));
    }
    // Real container clicks only. Refill from the last cache, including a new sword and shield.
    static int browsing;
    static boolean packed;
    static void supply(Minecraft m, LocalPlayer q){
        var box=q.containerMenu;
        if(!(box instanceof net.minecraft.world.inventory.ChestMenu))return;
        if(++browsing==5)event("CACHE viewed slots="+box.slots.size());
        if(browsing==8||browsing==13||browsing==18||browsing==23||browsing==28){
            int src=switch(browsing){case 8->5; case 13->15; case 18->18; case 23->13; default->20;};
            int dst=switch(browsing){case 23->3; case 28->40; default->0;};
            var type=browsing<=13?net.minecraft.world.inventory.ClickType.QUICK_MOVE:net.minecraft.world.inventory.ClickType.SWAP;
            if(box.getSlot(src).hasItem()){
                event("CACHE pickup "+box.getSlot(src).getItem());
                m.gameMode.handleInventoryMouseClick(box.containerId,src,dst,type,q);
            }
        }
        if(browsing==38){
            q.closeContainer();packed=true;release(m);move(m,false,false);
            look(q,q.getEyePosition().add(-1,.8,0));
            event("CACHE supplies arrows="+q.getInventory().countItem(Items.ARROW)+" apples="+q.getInventory().getItem(3)+" blade="+q.getInventory().getItem(0));
        }
    }
    static void drive(Minecraft m){
        if(!walking||done)return;
        t++;
        LocalPlayer q=m.player;
        if(!q.isAlive()||m.screen instanceof DeathScreen){
            move(m,false,false);
            if(finish){result("died at lake");return;}
            if(m.screen instanceof DeathScreen&&++hold>32){q.respawn();m.setScreen(null);hold=0;}
            down=true;return;
        }
        if(down){if(t-spawned<12)return;resume(q);down=false;}
        if(node<goals.size()&&goals.get(node).id.equals("pack")&&!packed&&q.containerMenu instanceof net.minecraft.world.inventory.ChestMenu){supply(m,q);return;}
        if(q.containerMenu instanceof net.minecraft.world.inventory.ChestMenu){release(m);q.closeContainer();event("CLOSE unwanted menu");return;}
        if(m.screen!=null)return;
        if(finish){WitchBattleClient.tick(m);return;}
        m.options.hideGui=false;
        if(t%620==95)frame="march_"+String.format("%05d",t);
        if(node>=goals.size()){move(m,false,false);if(++wait>120)result("no boss");return;}
        Goal g=goals.get(node);Vec3 pos=q.position();double gap=pos.distanceTo(g.v);
        if(node>idxPeak){idxPeak=node;peakStamp=t;}
        if(t-peakStamp>3400||t-lastProg>1320||died>14){
            frame="stalled";event("OBSTRUCTION "+fmt(pos)+" facing "+fmt(g.v)+" gap="+gap+" at "+label);result("stalled");return;
        }
        if(gap>7&&pos.distanceTo(goals.get(Math.max(0,node-1)).v)>4&&t-lastProg>15&&q.onGround()){resume(q);return;}
        if(fight(m))return;
        if(gap<.435||gap<.749&&Math.abs(q.getY()-g.v.y)<.13&&node+1<goals.size()&&pos.distanceTo(goals.get(node+1).v)<1.02){
            if(!g.id.equals("-")){
                if(g.id.equals("pack")&&!packed){
                    release(m);move(m,false,false);use(m,"chest_last");return;
                }
                if(g.id.startsWith("lock")||List.of("dawn","crown","night","secret").contains(g.id)){
                    if(!use(m,g.id)){move(m,false,false);return;}
                }
                label=g.id;event("REACH "+label+" "+fmt(pos)+" hp="+q.getHealth());frame=String.format("%05d_",t)+label;
            }
            node++;lastProg=t;stuck=0;
            if(node>=goals.size())return;
            g=goals.get(node);
        }
        if(++stuck==57)event("DELAY "+fmt(q.position())+" aim "+fmt(g.v)+" blocked="+q.horizontalCollision);
        if(stuck>90&&node+1<goals.size()&&g.id.equals("-")&&q.position().distanceTo(goals.get(node+1).v)<1.8){
            node++;stuck=0;
        }
        if(stuck>93&&stuck%91==0&&node>2){
            event("BACKSTEP "+node+" at "+fmt(q.position()));
            node-=2;stuck=0;return;
        }
        var dir=g.v.subtract(pos);
        if(dir.horizontalDistance()<.28&&Math.abs(dir.y)>.475&&g.id.equals("-")&&node+1<goals.size()){
            dir=goals.get(node+1).v.subtract(pos);
        }
        var d=dir.multiply(1,0,1).normalize();
        if(stuck>30&&stuck%33<11)d=d.add(-d.z*.89,0,d.x*.89).normalize();
        look(q,q.getEyePosition().add(d.scale(3.2)).add(0,Math.min(.15,dir.y*.65)-.37,0));
        move(m,true,q.onGround()&&(stuck>18||dir.y>.61&&dir.horizontalDistance()<1.29));
    }
}
