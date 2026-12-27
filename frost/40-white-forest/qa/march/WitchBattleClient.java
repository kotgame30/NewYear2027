package fw.forestproof;
import fw.witchvisual.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

/** Client-side survival driver: uses normal movement keys and attack/use packets. No server combat writes. */
public final class WitchBattleClient {
    // Optional input recognition delay in simulated ticks after the start of a tell.
    // Reactive controls resume at the current animation frame, never replay a stale action.
    private static final int NOTICE=Math.min(12,Math.max(0,Integer.getInteger("fw.witch.battleqa.notice",0)));
    private static int lostUntil;
    private static boolean hadCopies;
    private static final boolean WAVE_STEP=Boolean.getBoolean("fw.witch.battleqa.waveStep");
    private static final boolean SWORD_ONLY=Boolean.getBoolean("fw.witch.battleqa.swordOnly");
    private static final boolean MELEE=SWORD_ONLY||Boolean.getBoolean("fw.witch.battleqa.melee");
    private static int ticks,lastShot=-100,lastSwing=-100,lastCapture=-100,side=1,lastPhase=-1,lastClip=-1,lastMask,stuck,foodStart;
    private static boolean shotUse,shieldUse,eating;private static Vec3 oldPos;private static final Set<String> snapshots=new HashSet<>();
    private static void keys(Minecraft m,boolean up,boolean down,boolean left,boolean right,boolean jump,boolean sprint){m.options.keyUp.setDown(up);m.options.keyDown.setDown(down);m.options.keyLeft.setDown(left);m.options.keyRight.setDown(right);m.options.keyJump.setDown(jump);m.options.keySprint.setDown(sprint);}
    private static void release(Minecraft m){m.options.keyUse.setDown(false);if(m.player!=null&&m.gameMode!=null&&m.player.isUsingItem())m.gameMode.releaseUsingItem(m.player);}
    private static void use(Minecraft m,InteractionHand hand){m.options.keyUse.setDown(true);m.gameMode.useItem(m.player,hand);}
    private static void stop(Minecraft m){keys(m,false,false,false,false,false,false);release(m);eating=shieldUse=shotUse=false;}
    private static void look(LocalPlayer p,Vec3 target){Vec3 d=target.subtract(p.getEyePosition());p.setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance())));}
    private static boolean seen(Minecraft m,LocalPlayer p,Entity e){return m.level.clip(new ClipContext(p.getEyePosition(),e.getBoundingBox().getCenter(),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;}
    private static boolean safe(Minecraft m,LocalPlayer p,Vec3 v,double step){
        double x=p.getX()+v.x*step,z=p.getZ()+v.z*step;
        double y=WitchTerrain.floor(m.level,x,z,p.getY(),1.25,1.05);if(!Double.isFinite(y))return false;
        AABB box=p.getBoundingBox().move(x-p.getX(),y-p.getY()+.015,z-p.getZ()).deflate(.01);
        return !m.level.getBlockCollisions(p,box).iterator().hasNext();
    }
    private static void move(Minecraft m,LocalPlayer p,Vec3 wish,boolean jump,boolean sprint){
        Vec3 dir=wish.multiply(1,0,1);if(dir.horizontalDistance()<.02){keys(m,false,false,false,false,jump,false);return;}dir=dir.normalize();Vec3 best=null;double score=-999;
        for(int i=0;i<16;i++){double a=i*Math.PI/8;Vec3 v=new Vec3(Math.cos(a),0,Math.sin(a));if(!safe(m,p,v,.65))continue;double s=v.dot(dir)*2+(safe(m,p,v,1.3)?.45:0);if(WitchBattleQA.anchor!=null&&p.position().add(v.scale(2)).distanceToSqr(WitchBattleQA.anchor)>27*27)s-=4;if(s>score){score=s;best=v;}}
        if(best==null){keys(m,false,false,false,false,true,false);return;}double yaw=Math.toRadians(p.getYRot());Vec3 f=new Vec3(-Math.sin(yaw),0,Math.cos(yaw)),left=new Vec3(Math.cos(yaw),0,Math.sin(yaw));double fw=best.dot(f),lr=best.dot(left);double y=WitchTerrain.floor(m.level,p.getX()+best.x*.8,p.getZ()+best.z*.8,p.getY(),1.25,1.05);boolean step=Double.isFinite(y)&&y-p.getY()>.46;
        keys(m,fw>.28,fw<-.28,lr>.28,lr<-.28,jump||step&&p.onGround(),sprint&&fw>.28);
    }
    private static EntityHitResult ray(Minecraft m,LocalPlayer p){Vec3 a=p.getEyePosition(),b=a.add(p.getViewVector(1).scale(p.entityInteractionRange()));var block=m.level.clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));double limit=block.getType()==HitResult.Type.MISS?a.distanceToSqr(b):a.distanceToSqr(block.getLocation());return ProjectileUtil.getEntityHitResult(p,a,b,p.getBoundingBox().expandTowards(b.subtract(a)).inflate(1),e->e.isPickable()&&!e.isSpectator(),limit);}
    private static void snap(Minecraft m,String name){try{Files.createDirectories(Path.of("battle-shots"));try(var im=Screenshot.takeScreenshot(m.getMainRenderTarget())){im.writeToFile(Path.of("battle-shots",String.format("%05d_%s.png",ticks,name)));}System.out.println("WITCH_BATTLE_CAPTURE t="+ticks+" "+name);}catch(Exception ex){ex.printStackTrace();}}
    public static void tick(Minecraft m){
        if(m.player==null||m.level==null||m.gameMode==null)return;
        if(!WitchBattleQA.ready||WitchBattleQA.done){stop(m);return;}
        LocalPlayer p=m.player;Entity entity=m.level.getEntity(WitchBattleQA.bossId);if(!(entity instanceof WitchMob boss))return;
        ticks++;if(!p.isAlive()){stop(m);return;}
        if(boss.isDeadOrDying()){look(p,boss.position().add(0,1,0));stop(m);if(snapshots.add("death"))snap(m,"death");for(int f:new int[]{20,40,58})if(boss.frame(0)>=f&&snapshots.add("death"+f))snap(m,"death_frame"+f);return;}
        if(oldPos!=null&&oldPos.distanceToSqr(p.position())<.001)stuck++;else stuck=0;oldPos=p.position();
        var copies=m.level.getEntitiesOfClass(WitchMob.class,p.getBoundingBox().inflate(30),w->w.isReflection()&&w.isAlive());var needles=m.level.getEntitiesOfClass(WitchNeedle.class,p.getBoundingBox().inflate(24));
        int clip=boss.clip(),phase=boss.phase(),mask=boss.destroyedMask();float frame=boss.frame(0);
        if(phase!=lastPhase){lastPhase=phase;snap(m,"phase"+phase);}
        if(mask!=lastMask){lastMask=mask;snap(m,"crystals_mask"+mask);}
        if(clip!=lastClip){lastClip=clip;if(clip>=10&&snapshots.add(phase+"-"+clip))snap(m,"first_p"+phase+"_clip"+clip);}
        int mid=switch(clip){case 10->13;case 11->15;case 12->30;case 13->35;case 14->19;case 15->24;case 16->34;case 17->15;default->-1;};if(mid>0&&frame>=mid&&snapshots.add("mid-"+phase+"-"+clip))snap(m,"cue_p"+phase+"_clip"+clip);
        if(phase==2&&!copies.isEmpty()&&!needles.isEmpty()&&(clip==12||copies.stream().anyMatch(w->w.clip()==12))&&snapshots.add("joint"))snap(m,"joint_ground_needles_copies");
        if(phase==2&&!copies.isEmpty()&&(!needles.isEmpty()||clip==12||copies.stream().anyMatch(w->w.clip()==12))&&ticks-lastCapture>30){lastCapture=ticks;snap(m,"overlap_c"+copies.size()+"_n"+needles.size()+"_clip"+clip);}
        if(ticks%200==0)snap(m,"continuous");
        Vec3 to=boss.position().subtract(p.position()),unit=to.multiply(1,0,1).normalize();double d=to.horizontalDistance();Vec3 lateral=new Vec3(-unit.z,0,unit.x).scale(side);
        if(ticks%65==0||stuck==16)side=-side;
        // Player varies melee and ranged distance organically rather than forcing boss attacks.
        boolean closeMode=MELEE||(ticks/150)%3==1;double preferred=closeMode?2.15:7.5;
        if(WitchBattleQA.anchor!=null&&boss.position().distanceTo(WitchBattleQA.anchor)>22)preferred=4.5;
        Vec3 want=d>preferred+1?unit.add(lateral.scale(.23)):d<preferred-1?unit.scale(-1).add(lateral.scale(.35)):lateral.scale(.7);
        if(!seen(m,p,boss))want=unit.add(lateral.scale(.8));
        if(WitchBattleQA.anchor!=null&&p.position().distanceTo(WitchBattleQA.anchor)>23)want=want.add(WitchBattleQA.anchor.subtract(p.position()).multiply(1,0,1).normalize().scale(1.7));
        if(!hadCopies&&!copies.isEmpty())lostUntil=ticks+NOTICE*2;
        hadCopies=!copies.isEmpty();
        boolean reacted=NOTICE==0||(frame>=NOTICE&&ticks>=lostUntil);
        boolean shield=reacted&&((clip==10&&frame<=19&&d<4.2)||(clip==13&&frame>=18&&frame<=44&&d<7)||(clip==11&&frame>=8&&frame<=32)||(clip==17&&frame>=8&&frame<=61));
        boolean root=reacted&&clip==12&&frame<47&&p.position().subtract(boss.lockedPoint()).horizontalDistance()<2.45;
        boolean abyss=reacted&&clip==15&&frame>=9&&frame<=34&&d<8.5;
        if(root){Vec3 away=p.position().subtract(boss.lockedPoint()).multiply(1,0,1);want=away.lengthSqr()<.03?lateral.add(unit.scale(-.5)):away.normalize().add(lateral.scale(.35));}
        if(abyss){want=unit.scale(-1).add(lateral.scale(.35));}
        if(shield){want=lateral.scale(.8).add(unit.scale(d<3?-1:.15));}
        // Optional practice run: time the jump from the approaching lip instead of the
        // old fixed frame 16. The normal R2 comparison driver is unchanged.
        boolean clearWave=abyss&&frame>=16&&frame<=30;
        if(WAVE_STEP&&abyss) {
            double gap=d-WitchSpellGeometry.abyssRadius((int)frame);
            clearWave=frame>=14&&frame<30&&gap<2.7;
            if(d<6.2)want=unit.scale(.45).add(lateral.scale(.68));
        }
        boolean heal=p.getHealth()<8&&p.getInventory().getItem(3).is(Items.GOLDEN_APPLE);boolean hungry=p.getFoodData().getFoodLevel()<16&&p.getInventory().getItem(2).is(Items.COOKED_BEEF);
        if(eating){if(p.isUsingItem()&&ticks-foodStart<40){m.options.keyUse.setDown(true);move(m,p,unit.scale(-1),false,false);return;}release(m);eating=false;lastShot=ticks;}
        if((heal||hungry)&&!shield&&!root&&!abyss&&d>3){release(m);shotUse=shieldUse=false;p.getInventory().selected=heal?3:2;use(m,InteractionHand.MAIN_HAND);eating=true;foodStart=ticks;move(m,p,unit.scale(-1),false,false);return;}
        // Simulate checking the masks after a split. The driver still knows the boss ID.
        if(ticks<lostUntil){
            if(shotUse||shieldUse){release(m);shotUse=shieldUse=false;}
            move(m,p,lateral.scale(.8).subtract(unit.scale(.4)),false,false);return;
        }
        Entity target=boss;
        // For this scripted QA driver, the known original ID is used to aim; human mask readability is evaluated separately from screenshots.
        if(phase==2&&mask==0&&(WitchBattleQA.elapsed%170)>35){var crystals=m.level.getEntitiesOfClass(WitchCrystal.class,p.getBoundingBox().inflate(16),c->c.active()&&c.owner()==boss);target=crystals.stream().filter(c->seen(m,p,c)).min(Comparator.comparingDouble(p::distanceToSqr)).<Entity>map(c->c).orElse(boss);}
        boolean bow=(MELEE?d>8.5:d>3.1)||target instanceof WitchCrystal&&p.getEyePosition().distanceTo(target.getBoundingBox().getCenter())>2.65;
        if (SWORD_ONLY)bow=false;
        Vec3 aim=target.getBoundingBox().getCenter();if(bow){double dist=p.getEyePosition().distanceTo(aim);aim=aim.add(0,.003*dist*dist,0);}
        look(p,shield?boss.getBoundingBox().getCenter():aim);
        if(shield){if(shotUse){release(m);shotUse=false;}p.getInventory().selected=0;if(!p.isUsingItem())use(m,InteractionHand.OFF_HAND);else m.options.keyUse.setDown(true);shieldUse=true;move(m,p,want,abyss&&frame>=15,false);return;}
        if(shieldUse){release(m);shieldUse=false;}
        if(root||abyss||!seen(m,p,target)){if(shotUse){release(m);shotUse=false;lastShot=ticks;}move(m,p,want,clearWave,true);return;}
        if(bow&&p.getInventory().countItem(Items.ARROW)>0){
            p.getInventory().selected=1;
            if(shotUse&&p.isUsingItem()){m.options.keyUse.setDown(true);if(p.getTicksUsingItem()>=21){System.out.println("WITCH_BATTLE_PLAYER_BOW t="+ticks+" draw="+p.getTicksUsingItem()+" target="+target.getId());release(m);shotUse=false;lastShot=ticks;}move(m,p,want,false,false);return;}
            if(shotUse&&!p.isUsingItem()){release(m);shotUse=false;}
            if(ticks-lastShot>=27&&d<18){use(m,InteractionHand.MAIN_HAND);shotUse=true;}
        }else{
            if(shotUse){release(m);shotUse=false;lastShot=ticks;}
            release(m);p.getInventory().selected=0;var r=ray(m,p);
            if(r!=null&&p.getAttackStrengthScale(0)>.92&&ticks-lastSwing>=15&&(r.getEntity()==target||r.getEntity() instanceof WitchMob w&&w.isReflection())){System.out.println("WITCH_BATTLE_PLAYER_MELEE t="+ticks+" target="+r.getEntity().getId()+" range="+p.distanceTo(r.getEntity()));m.gameMode.attack(p,r.getEntity());p.swing(InteractionHand.MAIN_HAND);lastSwing=ticks;}
            if(d>2.4)want=unit.add(lateral.scale(MELEE?.12:.18));
        }
        move(m,p,want,false,d>preferred+2);
    }
}

final class WitchBattleQA {static volatile Vec3 anchor;static volatile boolean ready,done;static volatile int elapsed,bossId;}
