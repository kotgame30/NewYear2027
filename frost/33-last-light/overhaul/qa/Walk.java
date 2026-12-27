package d03;
import java.nio.file.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.*;
import static d03.GlassQA.*;

/** Known path, actual client movement/aim and vanilla interaction range. No world writes after staging. */
final class Walk {
 final GlassQA q;
 final Minecraft m;
 // Survey the actual client's positions in memory. Write only to the closed test's proof directory.
 final StringBuilder trace=new StringBuilder("tick,leg,x,y,z,yaw,hp\n");
 int lastLeg=-1,lastSample=-1;
 void sample(boolean closing){
    if(started<=0||leg>=names.size()||age==lastSample)return;
    if(!closing&&lastLeg==leg&&(age-started)%2!=0)return;
    trace.append(age-started).append(',').append(names.get(leg));
    for(double n:new double[]{m.player.getX(),m.player.getY(),m.player.getZ(),m.player.getYRot(),m.player.getHealth()})
        trace.append(',').append(Math.round(n*100.)/100.);
    trace.append('\n');lastLeg=leg;lastSample=age;
 }
 void finishTrace()throws Exception{
    if(started>0)Files.writeString(GlassQA.out.resolve("walk.csv"),trace,StandardOpenOption.CREATE_NEW);
 }
 final List<List<Vec3>> path=new ArrayList<>();
 final List<String> names=new ArrayList<>();
 volatile int petals;
 int leg,index,hold,stuck,ate,eating,stageTick,swings,age,shots,started,lastAttack;
 int initialFood,initialApples,pressed=0,purgeTries,bossContact=-1;
 float minLife=20;
 double best=1e6;
 volatile int vent,heat,m1,m2,solved,travel,drain,purge,cleared,kills;
 volatile boolean ready;
 int keepers,pursuit,downAt=-1,requestAt=-1;
 volatile boolean respawnSurvey,stillArena;
 LivingEntity keeper;
 volatile int seenPosts;
 static final UUID ROOT=UUID.nameUUIDFromBytes("fwnocturne-44".getBytes(java.nio.charset.StandardCharsets.UTF_8));
 static final UUID GLASS=UUID.nameUUIDFromBytes("fwnocturne-137".getBytes(java.nio.charset.StandardCharsets.UTF_8));
 boolean bossSeen;
 final boolean branch;
 CacheTour tour;
 final Second repeat=mode.startsWith("second")?new Second():null;
 final Set<String> seen=new HashSet<>();
 Walk(GlassQA qa) throws Exception{
    q=qa;m=qa.m;
    branch=mode.contains("steam");
    List<List<Vec3>> old=new ArrayList<>();
    for(int i=0;i<9;i++)old.add(new ArrayList<>());
    for(String l:Files.readAllLines(Path.of("route.txt"))){
        int[] p=Arrays.stream(l.split(" ")).mapToInt(Integer::parseInt).toArray();
        old.get(p[0]).add(new Vec3(p[1]+2144.5,p[2],p[3]-2831.5));
    }
    if(mode.equals("walkhome")){
        add("escape",old.get(8));return;
    }
    if(mode.startsWith("reenter")){
        List<Vec3> lift=new ArrayList<>(old.get(0).subList(0,75));
        lift.add(new Vec3(2195.5,141,-2831.5));
        add("lift",lift);
        add("shortcut",List.of(at(2198,-2832),at(2202,-2832)));
        add("threshold",old.get(6));add("boss",old.get(7));add("escape",old.get(8));
        return;
    }
    List<Vec3> stairs=new ArrayList<>();
    for(int z=-2676;z> -2783;z--)stairs.add(new Vec3(2168.5,0,z+.5));
    add("stairs",stairs);
    List<Vec3> approach=new ArrayList<>(old.get(0));
    if(mode.contains("wet")){
        List<Vec3> lower=new ArrayList<>();
        for(String l:Files.readAllLines(Path.of("lower.txt"))){
            int[] p=Arrays.stream(l.split(" ")).mapToInt(Integer::parseInt).toArray();
            lower.add(new Vec3(p[0]+.5,p[1],p[2]+.5));
        }
        approach.subList(90,115).clear();
        approach.addAll(90,lower);
    }
    if(mode.contains("garden")){
        List<List<Vec3>> extra=new ArrayList<>();
        for(int i=0;i<4;i++)extra.add(new ArrayList<>());
        for(String l:Files.readAllLines(Path.of("gallery.txt"))){
            int[] p=Arrays.stream(l.split(" ")).mapToInt(Integer::parseInt).toArray();
            extra.get(p[0]).add(new Vec3(p[1]+.5,p[2],p[3]+.5));
        }
        add("atrium",old.get(0).subList(0,47));
        for(int i=0;i<4;i++)add("petal"+i,extra.get(i));
        add("vent",approach.subList(50,approach.size()));
    }else add("vent",approach);
    add("lift",old.get(1));add("heat",old.get(2));
    if(branch){
        add("drive",List.of(at(2127,-2841),at(2127,-2832),at(2110,-2832),at(2109,-2827)));
        add("valve",List.of(at(2098,-2827)));
        if(mode.contains("caches"))tour=new CacheTour(this);
        else add("return",List.of(at(2109,-2827),at(2110,-2832),at(2127,-2832),at(2127,-2846)));
    }
    add("mirror1",old.get(3));add("mirror2",old.get(4));add("gate",old.get(5));add("threshold",old.get(6));add("boss",old.get(7));add("escape",old.get(8));
 }
 static Vec3 at(int x,int z){return new Vec3(x+.5,103,z+.5);}
 void add(String name,List<Vec3> route){path.add(route);names.add(name);}
 void setup(ServerPlayer p){
    if(mode.startsWith("reenter")||mode.equals("walkhome")){
        read(p);
        System.out.println("D03 REJOIN "+p.position()+" "+state()+" armor="+p.getArmorValue()+" game="+p.gameMode.getGameModeForPlayer());
        ready=true;
        return;
    }
    String mat=mode.contains("iron")?"iron":"diamond";
    String ench=mode.contains("plain")||mode.contains("iron")?"":"[minecraft:enchantments={levels:{\"minecraft:protection\":4}}]";
    p.teleportTo(p.serverLevel(),2168.5,69,-2675.5,180,0);
    cmd(p,"gamemode survival @s");
    cmd(p,"clear @s");
    for(String s:List.of("head helmet","chest chestplate","legs leggings","feet boots")){
        String[] parts=s.split(" ");
        cmd(p,"item replace entity @s armor."+parts[0]+" with minecraft:"+mat+"_"+parts[1]+ench);
    }
    cmd(p,"item replace entity @s hotbar.0 with minecraft:"+mat+"_sword"+(ench.isEmpty()?"":"[minecraft:enchantments={levels:{\"minecraft:sharpness\":5}}]"));
    cmd(p,"item replace entity @s hotbar.1 with minecraft:cooked_beef 64");
    cmd(p,"item replace entity @s hotbar.2 with minecraft:golden_apple 16");
    cmd(p,"item replace entity @s weapon.offhand with minecraft:shield");
    System.out.println("D03 START "+p.gameMode.getGameModeForPlayer()+" "+p.serverLevel().getDifficulty()+" armor="+p.getArmorValue()+" sword="+p.getMainHandItem()+" effects="+p.getActiveEffects()+" mode="+mode);
    if(q.partner!=null)q.partner.start(this,p);
    ready=true;
 }
 void read(ServerPlayer p){
    q.measures.read(p);
    petals=Math.max(0,val(p,"sunWest"))+Math.max(0,val(p,"sunSouth"))+Math.max(0,val(p,"sunEast"));
    vent=val(p,"vent");heat=val(p,"heat");m1=val(p,"mirror1");m2=val(p,"mirror2");
    solved=val(p,"solved");travel=val(p,"gateTravel");drain=val(p,"drain");purge=val(p,"purge");
    cleared=value(p,"llposts","cleared");int cnt=0;
    for(int i=0;i<168;i++)if(value(p,"llposts","post"+i)>0)cnt++;
    kills=cnt;
    int pair=(value(p,"llposts","post44")>0?1:0)+(value(p,"llposts","post137")>0?2:0);
    if(pair!=seenPosts){
        System.out.println("D03 KEEPER POSTS root="+(pair%2)+" prism="+(pair/2)+" t="+p.level().getGameTime());
        seenPosts=pair;
    }
 }
 void stop(){
    for(var key:List.of(m.options.keyUp,m.options.keyDown,m.options.keySprint,m.options.keyJump,m.options.keyLeft,m.options.keyRight,m.options.keyShift,m.options.keyUse))key.setDown(false);
 }
 String state(){return names.get(leg)+" buds="+petals+" wp="+index+" kills="+kills+" apples="+ate+" v="+vent+" h="+heat+" mirrors="+m1+","+m2+" gate="+travel+" drain="+drain+" cleared="+cleared;}
 void supplies(){
    q.mark("SUPPLIES appleDelta="+(initialApples-m.player.getInventory().items.get(2).getCount())+
        " steakDelta="+(initialFood-m.player.getInventory().items.get(1).getCount())+" minHP="+minLife+" raised="+pressed+q.measures.results());
 }
 void advance(){
    sample(true);
    q.shot("done-"+names.get(leg));
    q.mark("PASS "+state()+" elapsed="+(age-stageTick));stageTick=age;
    stop();leg++;q.step=leg;hold=index=stuck=0;best=1e6;
    if(leg<path.size()&&names.get(leg).equals("escape")){
        path.set(leg,ExitPath.adapt(m.level,m.player.position(),path.get(leg)));
    }
    if(leg>=path.size()){supplies();q.mark("COMPLETE swings="+swings+" apples="+ate+" posts="+kills+" t="+(age-started));q.finished=true;}
 }
 void fail(String why){stop();supplies();q.mark("FAIL "+why+" "+state());q.shot("failure");q.finished=true;}
 LivingEntity nearest(double radius){
    LivingEntity best=null;double dist=radius;
    for(Entity e:m.level.entitiesForRendering()){
        if(!(e instanceof LivingEntity a)||!a.isAlive()||!id(e).startsWith("fwnocturne:"))continue;
        double d=m.player.getEyePosition().distanceTo(e.getBoundingBox().getCenter());
        if(d>dist||!m.player.hasLineOfSight(e))continue;
        best=a;dist=d;
    }
    return best;
 }
 boolean finishKeeper(){
    if(!mode.contains("hunt")||keeper==null)return false;
    if(!keeper.isAlive()||keeper.isRemoved()||age>=pursuit||m.player.distanceTo(keeper)>5.5||
        !m.player.hasLineOfSight(keeper)){keeper=null;return false;}
    if(fight(keeper,false))return true;
    Vec3 d=keeper.position().subtract(m.player.position()).multiply(1,0,1);
    if(d.length()<2.45)return false;
    var box=m.player.getBoundingBox().move(d.normalize().scale(.48));
    if(!m.level.noCollision(m.player,box)||m.level.noCollision(m.player,box.move(0,-.8,0)))return false;
    m.options.keyUp.setDown(true);
    return true;
 }
 boolean fight(LivingEntity e,boolean boss){
    Vec3 center=e.getBoundingBox().getCenter();
    double d=m.player.position().subtract(e.position()).horizontalDistance();
    q.look(center);m.gameRenderer.pick(1);
    if(seen.add(id(e))){q.mark("CONTACT "+id(e));}
    if(boss&&!bossSeen){bossSeen=true;bossContact=age;q.shot("first-boss");}
    if(boss&&age%100==0){q.mark("BOSS hp="+e.getHealth());if(shots++<10)q.shot("duel-"+shots);}
    boolean canHit=m.hitResult instanceof EntityHitResult hit&&id(hit.getEntity()).startsWith("fwnocturne:");
    if(canHit&&m.player.getAttackStrengthScale(0)>.93){
        if(m.player.isUsingItem())m.gameMode.releaseUsingItem(m.player);
        m.gameMode.attack(m.player,((EntityHitResult)m.hitResult).getEntity());
        m.player.swing(InteractionHand.MAIN_HAND);swings++;lastAttack=age;
        return true;
    }
    if(boss&&d>2.42){m.options.keyUp.setDown(true);m.options.keySprint.setDown(d>4);}
    else if(d<1.6&&!boss)m.options.keyDown.setDown(true);
    if(boss&&d<3.5&&age-lastAttack>=1&&m.player.getAttackStrengthScale(0)<.91){
        m.options.keyUse.setDown(true);
        if(!m.player.isUsingItem()){pressed++;m.gameMode.useItem(m.player,InteractionHand.OFF_HAND);}
    }
    return canHit||boss;
 }
 void click(Vec3 aim){
    q.look(aim);m.gameRenderer.pick(1);
    if(hold%16!=6)return;
    String result="miss "+m.hitResult;
    if(m.hitResult instanceof EntityHitResult h){
        var e=h.getEntity();
        var r=m.gameMode.interactAt(m.player,e,h,InteractionHand.MAIN_HAND);
        if(!r.consumesAction())r=m.gameMode.interact(m.player,e,InteractionHand.MAIN_HAND);
        result=id(e)+" "+e.position()+" "+r;
    }else if(m.hitResult instanceof BlockHitResult h&&h.getType()==HitResult.Type.BLOCK)
        result=h.getBlockPos()+" "+m.gameMode.useItemOn(m.player,InteractionHand.MAIN_HAND,h);
    q.mark("CLICK "+state()+" result="+result);
 }
 void act(String name){
    hold++;
    var nodes=path.get(leg);var last=nodes.getLast();
    if(hold>14&&hold%25==0
        &&!name.equals("boss")&&!name.equals("stairs")&&!name.equals("shortcut")
        &&m.player.position().subtract(last).horizontalDistance()>1.18
        &&Math.abs(m.player.getY()-last.y)<1.1&&age-stageTick<2000){
        // A hit can knock a player off a pressure plate. Step back to it before interacting again.
        index=nodes.size()-1;best=1e6;hold=stuck=0;return;
    }
    if(tour!=null&&tour.act(name))return;
    switch(name){
    case "petal0","petal1","petal2" -> {
        int i=name.charAt(5)-'0',n=new int[]{92,78,66}[i];
        if(petals>i){advance();return;}
        q.look(new Vec3(2168.5,145,-2831.5));
        m.player.setXRot(64);
        long phase=m.level.getGameTime()%n;
        m.options.keyShift.setDown(phase>=n-5||phase<=3);
    }
    case "shortcut" -> {if(m.player.getX()>2253){advance();return;}m.options.keyShift.setDown(hold>5);}
    case "vent" -> {if(vent==1){advance();return;}click(new Vec3(2255.282,147.27,-2839.823));}
    case "lift" -> {if(m.player.getY()<120){advance();return;}m.options.keyShift.setDown(hold>5);}
    case "heat" -> {if(heat==1){advance();return;}click(new Vec3(2127.5,104,-2847.5));}
    case "drive" -> {if(purge>0||drain==1){advance();return;}click(new Vec3(2111.62,104.51,-2826.5));}
    case "valve" -> {
        if(drain==1){advance();return;}
        if(hold>32&&purge==0&&purgeTries++<2){
            q.mark("RETRY drive");leg--;index=path.get(leg).size()-1;hold=stuck=0;best=1e6;return;
        }
        click(new Vec3(2096.15,105.5,-2826.5));
    }
    case "mirror1" -> {if(m1==Math.floorMod(5-m2,4)){advance();return;}click(new Vec3(2234,104.7,-2822));}
    case "mirror2" -> {if(travel>=36){advance();return;}if(m2!=3)click(new Vec3(2234,106.7,-2832));}
    case "boss" -> {if(cleared==1){advance();return;}if(hold<160)m.options.keyUp.setDown(true);}
    case "escape" -> {if(m.player.getY()>120){
        if(q.partner==null||q.partner.complete)advance();
        else if(hold>470)fail("partner return");
        return;}m.options.keyShift.setDown(hold>5);}
    default -> {advance();return;}
    }
    if(hold==5)q.shot("action-"+name);
    if(hold>220)fail("action "+name);
 }
 // Negative test only: stop defending on the last island. Let vanilla process lethal
 // damage and the normal respawn packet. No commands, saved data edits or forced damage.
 boolean deathTrial(){
    if(!mode.contains("fall")||bossContact<0)return false;
    if(age-bossContact>2700){fail("death probe timeout");return true;}
    if(downAt<0&&(m.screen instanceof DeathScreen||!m.player.isAlive())){
        downAt=age;q.mark("FALL "+state());q.shot("fell");supplies();
    }
    if(downAt<0){
        if(age-bossContact<50)return false;
        if(m.player.isUsingItem())m.gameMode.releaseUsingItem(m.player);
        if(age-bossContact==50)q.shot("stand-ground");
        var target=nearest(42);
        if(target!=null)q.look(target.getBoundingBox().getCenter());
        if(cleared==1)fail("expected a genuine wipe");
        return true;
    }
    if(age-downAt==31){
        q.shot("fallen-screen");
        if(!m.player.isAlive())m.player.respawn();
        requestAt=age;
    }
    if(requestAt>=0&&m.player.isAlive()&&!(m.screen instanceof DeathScreen)){
        if(age-requestAt>80&&!respawnSurvey){
            q.server(p->{read(p);stillArena=p.getTags().contains("aurora_arena");respawnSurvey=true;});
        }
        if(respawnSurvey){
            if(stillArena||solved!=1||heat!=1||vent!=1||travel!=36||cleared>0){fail("lost state after death");return true;}
            q.shot("respawn");
            q.mark("RESPAWN "+state()+" arena=false armor="+m.player.getArmorValue());
            q.finished=true;
        }
    }
    return true;
 }
 void tick(){
    age++;stop();
    if(repeat!=null){if(repeat.stage(this))return;}
    else if(age==1){q.server(this::setup);return;}
    if((mode.startsWith("reenter")||mode.equals("walkhome"))&&age==65)q.server(this::read);
    if(!ready||age<85)return;
    if(started==0){
        if(mode.equals("walkhome")){
            if(vent!=1||heat!=1||solved!=1||travel!=36||cleared!=1||drain!=1||!m.player.isAlive()){
                fail("wrong cleared visit");return;
            }
            q.mark("HOME entered "+state());
            if(m.player.getY()>120){
                if(m.player.distanceToSqr(2168.5,141,-2782.5)>16){fail("wrong return landing");return;}
                q.mark("HOME returned by W11");q.shot("home");q.finished=true;return;
            }
            path.set(0,ExitPath.adapt(m.level,m.player.position(),path.get(0)));
        }
        initialFood=m.player.getInventory().items.get(1).getCount();initialApples=m.player.getInventory().items.get(2).getCount();
        if(mode.startsWith("reenter")&&(vent!=1||heat!=1||solved!=1||travel!=36||cleared>0
                ||m.player.distanceToSqr(2168.5,141,-2782.5)>16)){
            fail("wrong re-entry state");return;
        }
        if(q.partner!=null)q.partner.started=true;
        started=stageTick=age;q.shot("start");q.server(p->System.out.println("D03 EQUIPPED armor="+p.getArmorValue()+" sword="+p.getMainHandItem().getEnchantments()+" effects="+p.getActiveEffects()));}
    if(q.partner!=null){
        if(q.partner.failure!=null){fail("partner "+q.partner.failure);return;}
        q.partner.observe(leg,index);
    }
    sample(false);
    minLife=Math.min(minLife,m.player.getHealth());
    if(age%4==0)q.server(this::read);
    if(bossContact>=0&&mode.contains("leave")&&age-bossContact>=48){
        q.shot("disconnected");q.mark("DISCONNECT "+state());supplies();q.finished=true;return;
    }
    if(deathTrial())return;
    if(m.screen instanceof DeathScreen||!m.player.isAlive()){fail("death");return;}
    if(age%200==0)q.mark("route "+state());
    if(age>24000){fail("timeout");return;}
    String name=names.get(leg);
    boolean race=name.equals("valve")&&drain==0;
    if(eating>0){
        m.options.keyUse.setDown(true);
        if(--eating==0){m.options.keyUse.setDown(false);m.player.getInventory().selected=0;}
        return;
    }
    var inv=m.player.getInventory();
    if(!race&&(m.player.getHealth()<12&&!inv.items.get(2).isEmpty()||m.player.getFoodData().getFoodLevel()<17&&!inv.items.get(1).isEmpty())){
        boolean apple=m.player.getHealth()<12&&!inv.items.get(2).isEmpty();
        if(m.player.isUsingItem())m.gameMode.releaseUsingItem(m.player);
        inv.selected=apple?2:1;
        if(apple)ate++;
        eating=35;m.gameMode.useItem(m.player,InteractionHand.MAIN_HAND);m.options.keyUse.setDown(true);return;
    }
    boolean boss=name.equals("boss")&&cleared!=1;
    if(!race&&!boss&&finishKeeper())return;
    var mob=nearest(boss?32:3.18);
    if(!race&&mob!=null&&(boss||m.player.getAttackStrengthScale(0)>.93||stuck>8)){
        boolean root=mob.getUUID().equals(ROOT),glass=mob.getUUID().equals(GLASS);
        if((root||glass)&&seen.add(root?"root":"glass")){
            keeper=mob;pursuit=age+95;
            q.mark("KEEPER "+(root?44:137)+" "+mob.getName().getString());
            q.shot(root?"keeper-root":"keeper-glass");keepers++;
        }
        if(fight(mob,boss&&id(mob).endsWith("glazier")))return;
    }
    if(name.equals("boss")&&cleared==1){advance();return;}
    var nodes=path.get(leg);
    if(q.partner!=null&&q.partner.waitFor(leg,index>=nodes.size()))return;
    if(index>=nodes.size()){act(name);return;}
    Vec3 pos=m.player.position(),goal=nodes.get(index);
    if(mode.contains("wet")&&name.equals("vent")&&pos.y<138){
        if(pos.z> -2809&&pos.x>2217&&seen.add("rill"))q.shot("irrigation");
        if(pos.z< -2823&&pos.x>2246&&seen.add("store"))q.shot("store");
    }
    double d=goal.subtract(pos).horizontalDistance();
    if((d<.48||name.equals("stairs")&&pos.z<=goal.z+.42)&&(goal.y==0||Math.abs(pos.y-goal.y)<1.02)){
        index++;stuck=0;best=1e6;
        if(index>=nodes.size())return;
        goal=nodes.get(index);d=goal.subtract(pos).horizontalDistance();
    }
    if(d<best-.03){best=d;stuck=0;}else stuck++;
    q.look(goal);m.player.setXRot(4);
    m.options.keyUp.setDown(true);
    m.options.keySprint.setDown(race);
    m.options.keyJump.setDown((goal.y>pos.y+.55&&!name.equals("gate"))||stuck>22&&stuck%24<7);
    if(stuck>160)fail("stuck "+goal);
 }
}
