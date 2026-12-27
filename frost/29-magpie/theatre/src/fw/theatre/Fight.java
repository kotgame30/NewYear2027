package fw.theatre;

import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.*;
import static fw.theatre.Theatre.*;

final class Fight extends RakedStage {
 final Duel ai=new Duel();
 final fw.trials.Participation shares=new fw.trials.Participation();
 final Performer bird;
 final Performer[] doll=new Performer[2],knot=new Performer[2];
 final Vec3 beam=ORIGIN.add(0,5,-4);
 final BossPhases phases=new BossPhases();
 final ServerBossEvent bar=new ServerBossEvent(Component.literal("Сорока · Фаза I"),BossEvent.BossBarColor.RED,BossEvent.BossBarOverlay.PROGRESS);
 final String[] last={"",""};
 final Vec3[] before=new Vec3[2];
 final double[] stride={0,0};
 final int[] hitCount={0,0,0};
 private int entrance=-1,side=-1,cutter=-1;
 private boolean angry,jumpMiss;
 // Single cuts animate the slack arm through gesture(). Only a real pair
 // can open a stagger. Remember the player who completed that pair.
 void severed(int which,ServerPlayer player){
  shares.assist(player.getUUID(),world.getGameTime());
  line(which,"thread_release");
  if(ai.exposed()){side=which;cutter=player.getId();angry=ai.phase2();}
 }
 private int performance(Ringleader b,Vec3 point){
  if(ai.time()<13){
   if(ai.time()==7){
    sound(point,SoundEvents.TRIPWIRE_DETACH,1.52f);
    if(TRACE)LOG.info("STRINGS LIFT tick={} player={}",ai.time(),entrance);
   }
   return StageCues.NOTICE;
  }
  if(side<0||!b.clip().equals("stagger")||!ai.exposed())return 0;
  if(b.age()>=21){side=-1;cutter=-1;return 0;}
  if(TRACE&&b.age()==0)LOG.info("STRINGS LOOK tick={} cycle={} side={} cutter={} phase={} window={}",ai.time(),cycle,side,cutter,angry?2:1,window);
  if(angry&&b.age()==8){
   // A low copper latch, distinct from the high shear cue before a strike.
   world.playSound(null,point.x,point.y+2,point.z,SoundEvents.COPPER_BULB_TURN_OFF,SoundSource.HOSTILE,.66f,1.22f);
   if(TRACE)LOG.info("STRINGS SNAP tick={} cycle={} cutter={} phase=2",ai.time(),cycle,cutter);
  }
  return StageCues.CUT_LOOK|(side==1?StageCues.LEFT:0)|(angry?StageCues.ANGRY:0);
 }
 // Load the visual cue once the audience actually sees the stage. If a
 // chunk wasn't ready at the door, retry while the audience walks down.
 static void line(int i,String clip){
  SnowDecor.play(world,SnowPlay.at(i==0?97:109,-20,64),clip);
 }
 Fight(){
  SnowPlay.openCurtain(world);
  bird=create(Performer.BIRD.get(),beam);
  bird.getAttribute(Attributes.MAX_HEALTH).setBaseValue(bird.getMaxHealth()*.5);
  bird.setHealth(bird.getMaxHealth());
  for(int i=0;i<2;i++)doll[i]=create(i==0?Performer.JUMPER.get():Performer.WARDEN.get(),foot(ai.doll(i)));
  LOG.info("THEATRE BEGIN actors={}/{}/{}",bird.getId(),doll[0].getId(),doll[1].getId());
  LOG.info("ENCORE START hp={} three per descent, two per window",bird.getHealth());
 }
 Performer create(EntityType<Performer> type,Vec3 at){
  var e=new Performer(type,world);
  e.state(at,0,"idle",0,0,-1,0,0,Vec3.ZERO);
  if(e.part()==3)publish(e);
  return e;
 }
 private void publish(Performer e){
  if(!world.addFreshEntity(e))throw new IllegalStateException("Stage actor unavailable");
 }
 void clear(){
  bar.removeAllPlayers();bird.discard();
  for(int i=0;i<2;i++){doll[i].discard();if(knot[i]!=null)knot[i].discard();}
  LOG.info("THEATRE CLEAN hits={}/{}/{} remaining={} ticks={} cycles={} windows={} punishes={} hp={}",hitCount[0],hitCount[1],hitCount[2],world.getEntitiesOfClass(Performer.class,new AABB(SITE).inflate(20)).size(),ai.time(),cycle,window,punishes,ending()?0:bird.getHealth());
 }
 // Terminal state is local to this practice performance. No more AI steps or contacts.
 private int endingAge=-1;
 boolean ending(){return endingAge>=0;}
 void curtain(ServerPlayer winner){
  if(ending())return;
  endingAge=0;
  line(0,"thread_release");line(1,"thread_release");
  SnowPlay.complete("victory");
  if(!fw.trials.Returns.victory(fw.trials.Dungeon.THEATRE,winner,shares,Theatre::inHall))
   Trophies.of(world).win(winner);
  bar.setProgress(0);
  for(int i=0;i<2;i++){
   if(knot[i]!=null){knot[i].discard();knot[i]=null;}
   var a=doll[i];
   a.state(a.position(),a.facing(),"cut",a.clip().equals("cut")?a.age():0,8,-1,0,0,Vec3.ZERO);
   a.cue(0,0,0,cycle);
  }
  bird.cue(0,0,0,cycle);
  bird.state(bird.position(),bird.facing(),"defeat",0,8,-1,68,68,Vec3.ZERO);
  sound(bird.position(),SoundEvents.TRIPWIRE_DETACH,.68f);
  LOG.info("THEATRE CURTAIN begin tick={} actor={} windows={} position={}",ai.time(),winner.getId(),window,bird.position());
 }
 boolean finalBow(List<ServerPlayer> audience){
  for(var p:List.copyOf(bar.getPlayers()))if(!audience.contains(p))bar.removePlayer(p);
  for(var p:audience)if(!bar.getPlayers().contains(p))bar.addPlayer(p);
  var v=bird.position();
  int frame=endingAge++;
  bird.state(v,bird.facing(),"defeat",Math.min(frame,36),8,-1,68,68,Vec3.ZERO);
  for(var a:doll)if(a.age()<40)a.state(a.position(),a.facing(),"cut",a.age()+1,8,-1,0,0,Vec3.ZERO);
  if(frame==16){
   sound(v,SoundEvents.WOOD_FALL,.73f);
   world.sendParticles(ParticleTypes.POOF,v.x,v.y+.10,v.z,5,.24,.02,.22,.006);
  }
  if(frame==26)sound(v,SoundEvents.CHAIN_HIT,.64f);
  if(frame<37)return false; // 0..36 inclusive, including a final held pose.
  world.sendParticles(ParticleTypes.ENCHANTED_HIT,v.x,v.y+.57,v.z,17,.4,.32,.4,.04);
  sound(v,SoundEvents.AMETHYST_BLOCK_CHIME,1.28f);
  LOG.info("THEATRE CURTAIN end frames=0..36 players={}",audience.size());
  return true;
 }
 // When the last player disconnects Minecraft may stop tracking the sections
 // containing the cast before it unloads the chunks. Keep both sides of the
 // duel paused until the same three actors are published again. There is no
 // region ticket and no extra damage window during the handover.
 private int reentry;
 void emptySeats(){
  bar.removeAllPlayers();
  if(reentry==0)bird.closeWindow();
  reentry=6;
 }
 boolean returning(){return reentry>0;}
 private boolean visible(Performer a){return world.getEntity(a.getId())==a;}
 boolean low(){return !returning()&&!ending()&&!phases.transitioning()&&ai.boss().open()&&taken<2&&totalTaken<3&&ai.cycle()==cycle&&ai.window()==window;}
 int cycle,window,taken,totalTaken,punishes;
 String state="";
 void defeatedPhase(ServerPlayer who){
  if(phases.phase()==1){
   if(phases.drainFirst()){
    bar.setProgress(0);
    bird.closeWindow();
    Foley.SHUTTER.at(world,bird.blockPosition(),.56f,.71f);
    LOG.info("ENCORE PHASE I depleted tick={} world={}",ai.time(),world.getGameTime());
   }
  }else curtain(who);
 }
 void punish(ServerPlayer who,float before,float after){
  taken++;totalTaken++;punishes++;
  LOG.info("ENCORE PUNISH tick={} cycle={} window={} used={}/{} actor={} hp={}->{}",ai.time(),cycle,window,taken,totalTaken,who.getId(),before,after);
 }
 Vec3 foot(Duel.Doll d){return ORIGIN.add(d.x(),Apron.floor(d.x(),d.z(),.58),d.z());}
 int gesture(int i){
  var d=ai.doll(i);
  if(d.attacking())return (i==0?86:142)+(int)Math.round(Rig.attackTime(i,d.age(),d.impactTick()));
  if(d.clip().equals("tug"))return 13+d.age();
  if(d.clip().equals("wake"))return 44+d.age();
  if(ai.time()<13)return ai.time();
  if(d.cut())return Math.min(219,204+d.age());
  return i==0?68:40;
 }
 void direct(){
  var b=ai.boss();
  if(cycle!=ai.cycle()){cycle=ai.cycle();totalTaken=0;}
  if(window!=ai.window()){window=ai.window();taken=0;}
  Vec3 point=ORIGIN.add(b.x(),b.y(),b.z()),zone=ORIGIN.add(b.zoneX(),0,b.zoneZ());
  int flags=(b.warning()?2:0)|(b.attack()&&b.age()>=b.impactTick()&&b.age()<b.impactTick()+3?4:0)
    |(low()?16:0)|(ai.phase2()?64:0)|(ai.doll(0).attacking()||ai.doll(1).attacking()?128:0);
  int acting=performance(b,point);
  int audience=(acting&StageCues.NOTICE)!=0?entrance:(acting&StageCues.CUT_LOOK)!=0?cutter:-1;
  bird.state(point,b.yaw(),b.clip(),b.age(),flags|acting,audience,gesture(0),gesture(1),zone);
  bird.cue(b.clip().equals("drop")?b.dropTicks():b.impactTick(),b.radius(),window,cycle);
  if(!state.equals(b.clip())||b.age()==0){
   state=b.clip();
   if(TRACE)LOG.info("ENCORE BOSS tick={} phase={} clip={} target={} at={}/{}/{} zone={}/{} radius={} impact={} cycle={} window={} open={}",
    ai.time(),ai.phase2()?2:1,state,b.targetId(),Math.round(b.x()*100),Math.round(b.y()*100),Math.round(b.z()*100),
    Math.round(b.zoneX()*100),Math.round(b.zoneZ()*100),b.radius(),b.impactTick(),cycle,window,low());
   switch(state){
    case "dive" -> Foley.FLIGHT.at(world,net.minecraft.core.BlockPos.containing(point),.94f,ai.phase2()?1.06f:.91f);
    case "slash" -> sound(point,SoundEvents.IRON_TRAPDOOR_OPEN,1.2f);
    case "thrust" -> sound(point,SoundEvents.GRINDSTONE_USE,.78f);
    case "backhand" -> sound(point,SoundEvents.IRON_TRAPDOOR_OPEN,1.65f);
    case "rise" -> sound(point,SoundEvents.CHAIN_PLACE,.75f);
    case "drop" -> sound(point,SoundEvents.IRON_GOLEM_REPAIR,.64f);
    case "stagger","recover" -> {if(low())sound(point,SoundEvents.AMETHYST_BLOCK_CHIME,1.5f);}
   }
  }
  if(b.warning()&&b.age()+5==b.impactTick())sound(zone,SoundEvents.SHEEP_SHEAR,1.45f);
  if(b.contact()){
   boolean dive=state.equals("dive");
   sound(point,dive?SoundEvents.IRON_GOLEM_ATTACK:SoundEvents.PLAYER_ATTACK_SWEEP,dive?.63f:1.04f);
   world.sendParticles(ParticleTypes.CRIT,zone.x,zone.y+.18,zone.z,25,.68,.26,.68,.12);
   if(TRACE)LOG.info("ENCORE CONTACT tick={} clip={} target={} frame={} radius={} at={}/{}/{}",ai.time(),state,b.targetId(),b.age(),b.radius(),b.x(),b.y(),b.z());
  }
  bar.setProgress(phases.progress(bird.getHealth(),bird.getMaxHealth()));
 }
 void animate(int i){
  var d=ai.doll(i);var actor=doll[i];
  Vec3 point=foot(d), zone=ORIGIN.add(d.zoneX(),Apron.floor(d.zoneX(),d.zoneZ(),.025),d.zoneZ());
  int flags=(ai.time()>=10&&ai.time()<13?32:0)|(d.canCut()?1:0)|(d.warning()?2:0)|(d.attacking()&&d.age()>=d.impactTick()&&d.age()<d.impactTick()+3?4:0)|(d.cut()?8:0);
  if(ai.time()<13)flags|=StageCues.NOTICE;
  if(i==0&&jumpMiss&&d.attacking()&&d.age()>=d.impactTick())flags|=StageCues.MISSED;
  int age=d.age();
  if(d.cut()){
   int until=ai.exposed()?ai.exposedTicks():Duel.CUT_HOLD-d.age();
   age=Math.min(age,Math.min(20,until)*2);
  }
  if(!d.clip().equals(last[i])){
   if(TRACE)LOG.info("THEATRE ACTION tick={} doll={} {} target={} x={} z={} zone={} {}",ai.time(),i,d.clip(),d.targetId(),
     Math.round(100*d.x()),Math.round(100*d.z()),Math.round(100*d.zoneX()),Math.round(100*d.zoneZ()));
   if(d.attacking())sound(point,SoundEvents.TRIPWIRE_CLICK_ON,i==0?1.35f:.73f);
   if(d.clip().equals("tug"))sound(point,SoundEvents.CHAIN_PLACE,1.4f);
   if(d.attacking()||d.clip().equals("wake"))line(i,"thread_tense");
   else if(!d.cut()&&!last[i].isEmpty())line(i,"thread_release");
   last[i]=d.clip();stride[i]=0;
  }
  if(d.clip().equals("walk")&&before[i]!=null){
   stride[i]+=point.distanceTo(before[i])*(i==0?18/2.95:32/3.75);
   age=(int)Math.round(stride[i]);
  }
  before[i]=point;
  actor.state(point,d.yaw(),d.clip(),age,flags,d.cut()?-1:bird.getId(),d.impactTick(),d.targetId(),zone);
  actor.cue(d.impactTick(),d.radius(),0,cycle);
  if(d.canCut()){
   // The pickable entity moves via vanilla position tracking. The gem itself
   // is rendered from the doll's socket. Sending another pose stream is redundant.
   var pos=Rig.knot(actor).add(0,-.245,0);
   if(knot[i]==null||knot[i].isRemoved()){
    knot[i]=create(Performer.KNOT.get(),pos);
    knot[i].state(pos,0,"knot",0,1,actor.getId(),i,0,Vec3.ZERO);
   }else knot[i].setPos(pos);
  }else if(knot[i]!=null){knot[i].discard();knot[i]=null;}
  if(d.attacking()&&d.age()==d.impactTick()){
   sound(zone,i==0?SoundEvents.PLAYER_ATTACK_SWEEP:SoundEvents.IRON_GOLEM_ATTACK,i==0?1.2f:.64f);
   world.sendParticles(ParticleTypes.CRIT,zone.x,zone.y+.15,zone.z,16,.47,.12,.47,.14);
   if(TRACE)LOG.info("THEATRE CONTACT actor={} frame={} tick={} target={} radius={} gesture={}",i,d.age(),ai.time(),d.targetId(),d.radius(),gesture(i));
  }
 }
 private final List<Duel.Target> targets=new ArrayList<>(4);
 private final List<ServerPlayer> departed=new ArrayList<>(2);
 void step(List<ServerPlayer> players){
  for(var p:players)shares.present(p.getUUID(),world.getGameTime());
  targets.clear();departed.clear();
  for(var p:bar.getPlayers())if(!players.contains(p))departed.add(p);
  for(var p:departed){bar.removePlayer(p);members.remove(p.getUUID());previous.remove(p.getUUID());}
  departed.clear();
  for(var p:players){
   if(members.add(p.getUUID())){
    bar.addPlayer(p);LOG.info("ENCORE ENTRY tick={} actor={} hp={} armor={} ironSword={}",ai.time()+1,p.getId(),p.getHealth(),p.getArmorValue(),p.getMainHandItem().is(net.minecraft.world.item.Items.IRON_SWORD));
   }
   var pos=p.position();var old=previous.put(p.getUUID(),pos);
   // If someone climbs to an upper box, keep them in the audience and
   // keep the fight alive. Never aim an attack at the deck below their feet.
   if(Math.abs(pos.y-ORIGIN.y-Apron.floor(pos.x-ORIGIN.x,pos.z-ORIGIN.z,.30))>2.65)continue;
   targets.add(new Duel.Target(p.getId(),pos.x-ORIGIN.x,pos.z-ORIGIN.z,old==null?0:pos.x-old.x,old==null?0:pos.z-old.z));
  }
  if(returning()){
   if(!visible(bird)||!visible(doll[0])||!visible(doll[1])||--reentry>0)return;
   if(TRACE)LOG.info("THEATRE RESUME tick={} hp={} audience={}",ai.time(),bird.getHealth(),players.size());
  }
  if(ai.time()>=0&&ai.time()<180&&ai.time()%20==0)SnowPlay.openCurtain(world);
  if(phases.transitioning()){
   if(!phases.tick())return;
   bird.setHealth(bird.getMaxHealth());
   ai.boss().closeAct();
   ai.phase2(true);
   bar.setName(Component.literal("Сорока · Фаза II"));
   bar.setProgress(1);
   Foley.CHATTER.at(world,bird.blockPosition(),1f,.85f);
   LOG.info("ENCORE PHASE II tick={} hp={} world={}",ai.time()+1,bird.getHealth(),world.getGameTime());
  }
  if(ai.time()<0)entrance=players.getFirst().getId();
  var hits=ai.tick(targets,this);
  // A geometric hit remains a hit even if armour or immunity absorbs damage.
  var j=ai.doll(0);
  if(!j.attacking())jumpMiss=false;
  else if(j.age()==j.impactTick()){
   jumpMiss=true;
   for(var h:hits)if(h.doll()==0){jumpMiss=false;break;}
   if(TRACE)LOG.info("STRINGS LAND tick={} missed={}",ai.time(),jumpMiss);
  }
  direct();animate(0);animate(1);
  // First pairing must already carry NOTICE, the beam pose and both peers.
  // Sending the temporary construction pose used to leave a frame with no cords.
  if(ai.time()==0){
   publish(bird);publish(doll[0]);publish(doll[1]);
   Foley.CHATTER.at(world,players.getFirst().blockPosition(),.76f,1.1f);
  }
  for(var h:hits)for(var player:players)if(h.targetId()==player.getId()){
   int i=h.doll();var attacker=i==2?bird:doll[i];
   if(Math.abs(player.getY()-attacker.getY())>2.45||!attacker.hasLineOfSight(player))continue;
   float hp=player.getHealth();
   boolean applied=player.hurt(attacker.damageSources().mobAttack(attacker),h.damage());
   if(applied)hitCount[i]++;
   if(TRACE)LOG.info("THEATRE HIT doll={} frame={} tick={} target={} hp={}->{} applied={} clip={} raw={} armor={}",i,attacker.age(),ai.time(),player.getId(),hp,player.getHealth(),applied,attacker.clip(),h.damage(),player.getArmorValue());
  }
 }
}
