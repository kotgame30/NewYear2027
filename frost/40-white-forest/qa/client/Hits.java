package fw.forestproof;
import fw.witchvisual.*;
import net.minecraft.client.Minecraft;

import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.minecraft.server.level.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.EquipmentSlot;
import java.util.*;

public final class Hits {
    public static volatile boolean done,jumpRequested;
    private static WitchMob mob;private static ServerPlayer player;private static Vec3 home,target;
    private static long since,castStart;
    private static int i,stage,passed,failed;
    private static volatile boolean faceAway;
    static volatile boolean shieldRequested;
    static boolean faceAway(){return faceAway;}
    private static boolean shield(Trial trial){return trial.mode.equals("shield")||trial.mode.equals("rearShield");}
    private static boolean setup,checkedWindup,changed,checkedFog; private static final String FOCUS=System.getProperty("fw.witch.hitqa.focus",""); private static double jumpHeightAtWave;
    private static final List<BlockPos> wall=new ArrayList<>();
    record Trial(String name,WitchBrain.Spell spell,double range,int low,int high,String mode){}
    private static final Trial[] TRIALS={
        new Trial("slash stationary",WitchBrain.Spell.SLASH,2.1,12,12,"hold"),
        new Trial("slash sidestep",WitchBrain.Spell.SLASH,2.1,0,0,"dodge"),
        new Trial("slash wall cover",WitchBrain.Spell.SLASH,2.1,0,0,"wall"),
        new Trial("slash shield",WitchBrain.Spell.SLASH,2.1,0,0,"shield"),
        new Trial("fan near",WitchBrain.Spell.FAN,8,7,14,"hold"),
        new Trial("fan long range",WitchBrain.Spell.FAN,16,7,14,"hold"),
        new Trial("fan close crossing",WitchBrain.Spell.FAN,4,7,14,"fanClose"),
        new Trial("fan sidestep",WitchBrain.Spell.FAN,8,0,0,"dodge"),
        new Trial("fan tree wall",WitchBrain.Spell.FAN,8,0,0,"wall"),
        new Trial("fan shield",WitchBrain.Spell.FAN,8,0,0,"shield"),
        new Trial("roots locked center",WitchBrain.Spell.ROOTS,6,10,10,"hold"),
        new Trial("roots leave circle",WitchBrain.Spell.ROOTS,6,0,0,"dodge"),
        new Trial("roots wall",WitchBrain.Spell.ROOTS,6,0,0,"wall"),
        new Trial("dash slash",WitchBrain.Spell.DASH,9.3,13,13,"hold"),
        new Trial("dash dodge",WitchBrain.Spell.DASH,9.3,0,0,"dodge"),
        new Trial("reflection no damage",WitchBrain.Spell.REFLECTION,6,0,0,"hold"),
        new Trial("abyss expanding wave",WitchBrain.Spell.ABYSS,4,11,11,"hold"),
        new Trial("abyss jump",WitchBrain.Spell.ABYSS,4,0,0,"jump"),
        new Trial("abyss outside radius",WitchBrain.Spell.ABYSS,8.5,0,0,"hold"),
        new Trial("silence zone no damage",WitchBrain.Spell.SILENCE,6,0,0,"hold"),
        new Trial("crystals three shots",WitchBrain.Spell.CRYSTALS,7,18,18,"hold"),
        new Trial("crystals near unguarded",WitchBrain.Spell.CRYSTALS,2.2,18,18,"hold"),
        new Trial("crystals near front block",WitchBrain.Spell.CRYSTALS,2.2,0,0,"shield"),
        new Trial("crystals near sidestep",WitchBrain.Spell.CRYSTALS,2.2,0,0,"dodge"),
        new Trial("crystals destroyed masks",WitchBrain.Spell.CRYSTALS,7,6,6,"mask"),
        new Trial("crystals wall",WitchBrain.Spell.CRYSTALS,7,0,0,"wall"),
        new Trial("crystals avoid",WitchBrain.Spell.CRYSTALS,7,0,0,"dodge"),
        new Trial("lethal cancel roots",WitchBrain.Spell.ROOTS,6,0,0,"lethal"),
        new Trial("phase cancel roots",WitchBrain.Spell.ROOTS,6,0,0,"transition"),
        new Trial("fake clone role cannot damage",WitchBrain.Spell.SLASH,2,0,0,"clone"),
        new Trial("operator preview no damage",WitchBrain.Spell.SLASH,2,0,0,"preview"),
        new Trial("fan three-contact cap",WitchBrain.Spell.FAN,8,14,14,"cap"),
        new Trial("root close",WitchBrain.Spell.ROOTS,2.4,10,10,"hold"),
        new Trial("phase II root close",WitchBrain.Spell.ROOTS,2.4,12,12,"hold"),
        new Trial("phase II slash stationary",WitchBrain.Spell.SLASH,2.1,15,15,"hold"),
        new Trial("phase II fan",WitchBrain.Spell.FAN,8,8,16,"hold"),
        new Trial("phase II abyss",WitchBrain.Spell.ABYSS,4,14,14,"hold"),
        new Trial("phase II dash",WitchBrain.Spell.DASH,9.3,16,16,"hold"),
        new Trial("root far",WitchBrain.Spell.ROOTS,9.6,10,10,"hold"),
        new Trial("phase II root far",WitchBrain.Spell.ROOTS,9.6,12,12,"hold"),
        new Trial("slash shield turned away",WitchBrain.Spell.SLASH,2.1,12,12,"rearShield"),
        new Trial("dash shield",WitchBrain.Spell.DASH,9.3,0,0,"shield"),
        new Trial("ground wave bypasses shield",WitchBrain.Spell.ABYSS,4,11,11,"shield"),
        new Trial("fan wall inside launch",WitchBrain.Spell.FAN,8,0,0,"closeWall"),
        new Trial("crystals wall inside launch",WitchBrain.Spell.CRYSTALS,7,0,0,"closeWall"),
        new Trial("crystal shield",WitchBrain.Spell.CRYSTALS,7,0,0,"shield"),
        new Trial("silence step out and return",WitchBrain.Spell.SILENCE,6,0,0,"mistDodge"),
        new Trial("silence follow up",WitchBrain.Spell.SILENCE,6,0,0,"mistNext")
    };
    private static boolean second(Trial t){return t.spell.phaseTwo()||t.name.startsWith("phase II");}
    private static void test(boolean ok,String name){if(ok)passed++;else failed++;System.out.println("WITCH_HITQA_"+(ok?"PASS ":"FAIL ")+name);}
    private static void clearWall(ServerLevel l){for(BlockPos p:wall)l.setBlockAndUpdate(p,Blocks.AIR.defaultBlockState());wall.clear();}
    private static void reset(ServerLevel l,long now){
        faceAway=false;shieldRequested=false;clearWall(l);if(mob!=null&&!mob.isRemoved())mob.discard();
        if(i>=TRIALS.length){done=true;System.out.println("WITCH_HITQA_COMPLETE pass="+passed+" fail="+failed);return;}
        Trial t=TRIALS[i];faceAway=t.mode.equals("rearShield");player.stopUsingItem();player.removeAllEffects();player.setGameMode(GameType.SURVIVAL);
        for(EquipmentSlot slot:new EquipmentSlot[]{EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET,EquipmentSlot.OFFHAND,EquipmentSlot.MAINHAND})player.setItemSlot(slot,ItemStack.EMPTY);
        player.setHealth(20);player.setAbsorptionAmount(0);player.invulnerableTime=0;player.getFoodData().setFoodLevel(20);target=home.add(0,0,t.range);
        player.teleportTo(l,target.x,target.y,target.z,180f,0f);player.setDeltaMovement(Vec3.ZERO);player.fallDistance=0;
        mob=WitchMod.WITCH.get().create(l);mob.moveTo(home.x,home.y,home.z,0,0);mob.setOnGround(true);l.addFreshEntity(mob);
        if(shield(t)){shieldRequested=true;player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.SHIELD));player.startUsingItem(InteractionHand.OFF_HAND);}
        if(second(t))mob.hurt(l.damageSources().generic(),WitchBalance.BOSS_HP*.5f+1);
        checkedWindup=changed=checkedFog=false;jumpRequested=false;jumpHeightAtWave=0;stage=1;since=now;
        System.out.println("WITCH_HITQA_CASE "+i+" "+t.name);
    }
    private static void hold(ServerLevel l){
        if(player.position().distanceToSqr(target)>.0064)player.teleportTo(l,target.x,target.y,target.z,180f,0f);
        player.setDeltaMovement(Vec3.ZERO);player.setYRot(faceAway?0f:180f);player.setXRot(0);
    }
    private static void wall(ServerLevel l,double range){
        int z=range<3?1:3;for(int x=-5;x<=5;x++)for(int y=0;y<3;y++){
            BlockPos p=BlockPos.containing(home.add(x,y,z));l.setBlockAndUpdate(p,Blocks.STONE_BRICKS.defaultBlockState());wall.add(p);
        }
    }
    public static void tick(ServerTickEvent.Post e){
        if(done||!ForestProof.MODE.equals("hits")||e.getServer().isDedicatedServer()||e.getServer().getPlayerList().getPlayers().isEmpty())return;
        try{
            player=e.getServer().getPlayerList().getPlayers().getFirst();ServerLevel l=player.serverLevel();long now=l.getGameTime();
            if(!setup){if(player.tickCount<40)return;setup=true;if(!FOCUS.isEmpty()){i=java.util.stream.IntStream.range(0,TRIALS.length).filter(n->TRIALS[n].name.equals(FOCUS)).findFirst().orElseThrow();}player.setGameMode(GameType.SURVIVAL);l.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false,e.getServer());l.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,e.getServer());l.setDayTime(6000);
                // Avoid the old safe zone around world spawn. Work above the lake on a test platform.
                int x=32,z=818,y=245;
                player.teleportTo(l,x+.5,y,z+.5,180f,0f);
                for(int a=-2;a<=2;a++)for(int b=-2;b<=2;b++)l.getChunk((x>>4)+a,(z>>4)+b);
                home=new Vec3(x+.5,y,z+.5);for(int dx=-23;dx<=23;dx++)for(int dz=-23;dz<=23;dz++)l.setBlockAndUpdate(new BlockPos(x+dx,y-1,z+dz),Blocks.STONE_BRICKS.defaultBlockState());reset(l,now);return;}
            if(i>=TRIALS.length)return;
            Trial trial=TRIALS[i];
            if(stage==1){
                hold(l);
                long delay=second(trial)?79:8;if(now-since<delay)return;
                if(trial.mode.equals("mask"))mob.setDestroyedMask(5);
                if(trial.mode.equals("preview"))mob.play(10,1);
                else if(!startCast(trial.spell,player,now)){test(false,trial.name+" start unavailable");i++;reset(l,now);return;}
                if(trial.mode.equals("clone"))mob.setActorRole(2);castStart=now;stage=2;return;
            }
            int t=(int)(now-castStart);String mode=trial.mode;
            if(mode.equals("hold")||mode.equals("mask")||shield(trial)||mode.equals("fanClose"))hold(l); if(mode.equals("jump")&&t>=20&&t<=27){if(t>=24&&t<=26)jumpHeightAtWave=Math.max(jumpHeightAtWave,player.getY()-home.y);System.out.println("WITCH_HITQA_JUMP frame="+t+" feet="+(player.getY()-home.y));} if(mode.equals("jump")&&t>=24)jumpRequested=false;
            if(shield(trial)&&!player.isUsingItem())player.startUsingItem(InteractionHand.OFF_HAND);
            if(mode.equals("closeWall")&&t==4){wall(l,1);changed=true;}
            if(mode.equals("closeWall")&&t==trial.spell.commitTick+2){
                test(mob.launchedProjectiles()==0,trial.name+" first shot blocked before creation");
            }
            if(shield(trial)&&t==trial.spell.commitTick-1){
                test(player.isBlocking()&&player.getViewVector(1).z*(faceAway?1:-1)>.90,trial.name+" shield orientation at release, ticks="+player.getTicksUsingItem()
                        +" blocking="+player.isBlocking()+" z="+player.getViewVector(1).z);
            }
            if(trial.spell==WitchBrain.Spell.SILENCE){
                if(t==40){
                    test(!mob.castLocked()&&call("currentSpell")==null,"curse gesture releases on tick 40");
                    if(!mode.equals("mistNext")){
                        // Hold back subsequent attacks for this isolated 120-tick no-damage assertion only.
                        holdAI(castStart+130);
                    }
                }
                if(t==60)test(mob.mistCenter()!=null&&mob.mistCenter().distanceToSqr(home.add(0,0,trial.range))<.0001
                        &&mob.mistFrame(0)==60,"curse stays on its original ground point after gesture");
                if(mode.equals("mistDodge")){
                    if(t==45||t==80){
                        target=home.add(t==45?6:0,0,trial.range);
                        player.teleportTo(l,target.x,target.y,target.z,180f,0);player.setDeltaMovement(Vec3.ZERO);
                    }
                    if(t==53)test(fogCount()==0&&!(boolean)invoke("readsMist",ServerPlayer.class,player),"leaving curse clears occupancy");
                    if(t==85)test(fogCount()==1&&(boolean)invoke("readsMist",ServerPlayer.class,player),"re-entering curse restores occupancy");
                }
                if(mode.equals("mistNext")){
                    if(t==71)test(!mob.castLocked(),"full movement window before follow up");
                    if(t>=72&&(mob.castLocked()||t>=106)){
                        test(mob.castLocked()&&call("currentSpell")!=trial.spell&&fogCount()==1&&mob.mistCenter()!=null,
                            "natural next cast while independent curse remains active");
                        test(player.getHealth()==20,"curse has no direct damage during natural follow up");
                        i=FOCUS.isEmpty()?i+1:TRIALS.length;reset(l,now);return;
                    }
                }
                if(t==116)test(mob.mistCenter()==null&&fogCount()==0&&!(boolean)invoke("readsMist",ServerPlayer.class,player),"curse expires exactly on tick 116");
            }
            if(!changed){
                if(mode.equals("dodge")&&t>=(trial.spell==WitchBrain.Spell.DASH?24:5)){double x=trial.spell==WitchBrain.Spell.FAN?9:4;player.teleportTo(l,target.x+x,target.y,target.z,180f,0);player.setDeltaMovement(Vec3.ZERO);changed=true;}
                else if(mode.equals("wall")&&t>=4){wall(l,trial.range);changed=true;}
                else if(mode.equals("jump")&&t>=20){jumpRequested=true;changed=true;} else if(mode.equals("fanClose")&&t>=17){target=home.add(.77,0,2.8);player.teleportTo(l,target.x,target.y,target.z,180f,0);changed=true;}
                else if(mode.equals("lethal")&&t>=8){mob.hurt(l.damageSources().generic(),500);changed=true;}
                else if(mode.equals("transition")&&t>=8){mob.hurt(l.damageSources().generic(),WitchBalance.BOSS_HP*.5f+1);changed=true;}
            }
            if(mode.equals("cap")&&t>=22&&t<=24){int shot=(t-22)*2;WitchAttackLayout aim=new WitchAttackLayout(11,mob.castOrigin(),mob.lockedPoint(),mob.lockedYaw(),0);Vec3 pos=aim.world(aim.fan(WitchHitTracks.sample(11,mob.phase(),shot,t+1),t+1));player.teleportTo(l,pos.x,pos.y-.8,pos.z,180f,0);player.setDeltaMovement(Vec3.ZERO);} if(mode.equals("cap")&&t==26)test(Integer.bitCount(mob.spentProjectiles()&31)>=3,"at least three distinct projectiles made contact, damage capped"); if(!checkedWindup&&t>=trial.spell.commitTick-1){checkedWindup=true;test(Math.abs(player.getHealth()-20)<.01,trial.name+" no damage in warning");}
            if(trial.spell==WitchBrain.Spell.SILENCE&&!checkedFog&&t>=25){checkedFog=true;test(fogCount()==1,"silence occupied zone detected server side");}
            if(t>=(trial.spell==WitchBrain.Spell.REFLECTION?28:trial.spell.duration+3)){if(mode.equals("jump"))test(jumpHeightAtWave>.58,"actual client jump clears wave height "+jumpHeightAtWave);float loss=20-player.getHealth();test(loss>=trial.low-.01&&loss<=trial.high+.01,trial.name+" loss="+loss+" expected="+trial.low+".."+trial.high);i=FOCUS.isEmpty()?i+1:TRIALS.length;reset(l,now);}
        }catch(Throwable ex){failed++;done=true;ex.printStackTrace();System.out.println("WITCH_HITQA_EXCEPTION case="+i+" "+ex);System.out.println("WITCH_HITQA_COMPLETE pass="+passed+" fail="+failed);}
    }
    // External fixture against the shipped bytecode. No QA switches on the production entity.
    private static Object invoke(String name,Class<?> parameter,Object value)throws ReflectiveOperationException{
        var m=WitchMob.class.getDeclaredMethod(name,parameter);m.setAccessible(true);
        return m.invoke(mob,value);
    }
    private static Object call(String name)throws ReflectiveOperationException{
        var m=WitchMob.class.getDeclaredMethod(name);m.setAccessible(true);return m.invoke(mob);
    }
    private static boolean startCast(WitchBrain.Spell spell,ServerPlayer target,long t)throws ReflectiveOperationException{
        if(mob.isReflection()&&spell==WitchBrain.Spell.REFLECTION||spell==WitchBrain.Spell.CRYSTALS&&mob.destroyedMask()==7)return false;
        if(spell.phaseTwo()&&mob.phase()!=2||spell==WitchBrain.Spell.DASH&&invoke("dashPoint",ServerPlayer.class,target)==null)return false;
        var m=WitchMob.class.getDeclaredMethod("beginCast",WitchBrain.Spell.class,ServerPlayer.class,long.class);
        m.setAccessible(true);m.invoke(mob,spell,target,t);return true;
    }
    private static void holdAI(long t)throws ReflectiveOperationException{
        var field=WitchMob.class.getDeclaredField("nextDecision");field.setAccessible(true);field.setLong(mob,Math.max(field.getLong(mob),t));
    }
    private static int fogCount()throws ReflectiveOperationException{
        var field=WitchMob.class.getDeclaredField("mist");field.setAccessible(true);Object v=field.get(mob);
        if(v==null)return 0;
        var m=v.getClass().getDeclaredMethod("fogCount");m.setAccessible(true);
        return (int)m.invoke(v);
    }

    private static boolean holdingTestShield,jumped;
    static void client(Minecraft m){
        if(shieldRequested){
            holdingTestShield=true;
            m.options.keyUse.setDown(true);
            if(!m.player.isUsingItem()&&m.gameMode!=null&&m.player.getOffhandItem().is(Items.SHIELD))
                m.gameMode.useItem(m.player,InteractionHand.OFF_HAND);
        }else if(holdingTestShield){
            m.options.keyUse.setDown(false);
            if(m.gameMode!=null&&m.player.isUsingItem())m.gameMode.releaseUsingItem(m.player);
            holdingTestShield=false;
        }
        if(jumpRequested&&!jumped&&m.player.onGround()){m.player.jumpFromGround();jumped=true;}
        if(!jumpRequested)jumped=false;
        m.player.setYRot(faceAway?0f:180f);m.player.setXRot(0);
    }
}
