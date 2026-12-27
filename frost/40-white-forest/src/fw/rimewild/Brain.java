package fw.rimewild;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

/** Local decisions. Every non-loop has a finite recovery, even when the target disappears. */
final class Brain {
    final Denizen m;
    final Rig.Pose castPose;
    final Map<String,Integer> ready=new HashMap<>();
    final List<Denizen> twins=new ArrayList<>(2);
    Vec3 home,bait,teleport;
    BlockPos guide;
    Player target;
    int expiry=70,fright,rest,seen,alert,tempt,buried,wind,linger,nextPath,guideTime,copyAt,echoAge,memoryT;
    boolean first=true,frenzy,duel,guideSeen,missed,returned;
    String closing="";
    int closeBy;
    String memory="riposte",sample="",last="",prior="";
    Brain(Denizen m){this.m=m;castPose=new Rig.Pose(m.kin);}
    void save(CompoundTag t){
        if(home!=null){t.putDouble("RWHX",home.x);t.putDouble("RWHY",home.y);t.putDouble("RWHZ",home.z);}
        if(guide!=null)t.putLong("RWGuide",guide.asLong());
        t.putBoolean("RWFirst",first);t.putBoolean("RWRage",frenzy);t.putBoolean("RWDuel",duel);
        t.putString("RWLast",last);
        CompoundTag wait=new CompoundTag();
        ready.forEach((s,v)->{if(v>m.life)wait.putInt(s,v-m.life);});
        t.put("RWReady",wait);
    }
    void load(CompoundTag t){
        if(t.contains("RWHX"))home=new Vec3(t.getDouble("RWHX"),t.getDouble("RWHY"),t.getDouble("RWHZ"));
        if(t.contains("RWGuide"))guide=BlockPos.of(t.getLong("RWGuide"));
        if(t.contains("RWFirst"))first=t.getBoolean("RWFirst");
        frenzy=t.getBoolean("RWRage");duel=t.getBoolean("RWDuel");last=t.getString("RWLast");
        CompoundTag wait=t.getCompound("RWReady");
        for(String k:m.kin.book.keySet())if(wait.contains(k))ready.put(k,Math.clamp(wait.getInt(k),0,400)+m.life);
        rest=m.life+14;
    }
    void clearMirrors(){for(Denizen x:twins)if(!x.isRemoved())x.discard();twins.clear();}
    void clear(){clearMirrors();closing="";target=null;m.setTarget(null);}
    void lure(Vec3 v,Player who){
        if(m.copy()||m.kin!=Kin.RUSTLE||!Combat.valid(who)||m.life<alert)return;
        if(m.busy()&&!m.on("listen"))return;
        Vec3 q=Combat.floor(m,v,.87,2);
        if(q!=null&&m.distanceToSqr(q)<121 && Combat.fit(m,q)){
            bait=q;tempt=m.life+51;alert=m.life+96;
            target=null;m.setTarget(null);if(!m.on("burrow"))m.play("listen",q);else m.focus(q);
        }
    }
    void notice(Player p){
        if(!Combat.valid(p)||p.level()!=m.level()||m.kin==Kin.SNOWHARE)return;
        seen=m.life+110;target=p;tempt=0;m.setTarget(p);
    }
    boolean visible(Player p){
        return Combat.valid(p)&&p.level()==m.level()&&Combat.clear(m,Combat.chest(m),Combat.chest(p));
    }
    Player pick(){
        Player found=null;double best=m.kin.notice*m.kin.notice;
        for(var p:m.realm().players()){
            double d=m.distanceToSqr(p);
            if(!Combat.valid(p)||d>best||!visible(p))continue;
            if(m.kin==Kin.RUSTLE&&d>8&&(p.isCrouching()||p.isSteppingCarefully()||p.isInvisible()))continue;
            if(d>25 &&p.isInvisible())continue;
            found=p;best=d;
        }
        return found;
    }
    void awake(){
        first=false;
        Vec3 point=target!=null?target.position():m.position().add(Vec3.directionFromRotation(0,m.getYRot()));
        switch(m.kin){
            case WHITEHART -> m.play("awaken",point);
            case SNOWOWL -> {m.setNoGravity(true);m.bit(Denizen.AIR,true);m.play("lift",point);}
            case INVERSE -> {m.play("emerge",point);Scar.make(m,Scar.Kind.ICE,m.position(),m.position(),0,26,1.12);}
            case PUPIL -> m.play("ritual",point);
            default -> m.play("listen",point);
        }
    }
    void scan(){
        if(target!=null){
            boolean valid=Combat.valid(target)&&target.level()==m.level()&&target.distanceToSqr(home)<Math.pow(m.kin.notice+19,2);
            if(valid&&visible(target))seen=m.life+102;
            if(!valid||m.life>seen){clear();linger=m.life+35;}
        }
        if(target==null&&m.life>=tempt&&(m.life<=1||(m.life+m.getId())%5==0)){
            var p=pick();if(p!=null)notice(p);
        }
        if(m.kin==Kin.INVERSE&&target!=null&&visible(target)){
            if(target.isBlocking())remember("guard");
            else if(target.isUsingItem() && (target.getUseItem().is(net.minecraft.world.item.Items.BOW)||target.getUseItem().is(net.minecraft.world.item.Items.CROSSBOW)))
                remember("arrow");
            else if(target.swinging)remember("riposte");
            if(m.life%4==0)for(var a:m.level().getEntitiesOfClass(AbstractArrow.class,m.getBoundingBox().inflate(9),a->a.getOwner()==target)){
                if(a.getDeltaMovement().lengthSqr()>.05){remember("arrow");break;}
            }
        }
    }
    void remember(String key){memory=key;memoryT=m.life;}
    void walk(Vec3 dest,double speed){
        if(m.life>=nextPath||m.getNavigation().isDone()&&m.life>=nextPath-3){
            nextPath=m.life+6+m.getRandom().nextInt(3);
            m.getNavigation().moveTo(dest.x,dest.y,dest.z,speed);
        }
        double d=m.lastFoot==null?0:Combat.flat(m.lastFoot.subtract(m.position())).length();
        if(d<.011 && !m.getNavigation().isInProgress()){m.mood("idle");return;}
        m.mood(speed>1.05?"run":"walk");
    }
    void look(Vec3 dest){
        Vec3 d=dest.subtract(m.position());if(d.horizontalDistanceSqr()<.001)return;
        m.align(Mth.approachDegrees(m.getYRot(),Combat.yaw(d),m.kin.large()?11:24));
    }
    void fly(Vec3 dest,double speed){
        Vec3 dif=dest.subtract(m.position());
        if(dif.lengthSqr()<.08){m.mood("idle");return;}
        Vec3 d=dif.normalize().scale(Math.min(speed,dif.length()));
        if(!Combat.fit(m,m.position().add(d))){
            Vec3 up=new Vec3(0,.122,0),side=Combat.side(d);
            if(Combat.fit(m,m.position().add(d.scale(1.7)).add(up.scale(4)))&&Combat.fit(m,m.position().add(up)))d=up;
            else if(Combat.fit(m,m.position().add(side)))d=side;
            else if(Combat.fit(m,m.position().subtract(side)))d=side.reverse();
            else {m.mood("idle");return;}
        }
        Combat.move(m,d);
        m.mood(speed>.154?"run":"walk");
    }
    boolean ready(String id){return m.life>=ready.getOrDefault(id,0);}
    // The intent radius and the actual weapon path are different. A half-step here
    // uses ordinary gait below. There is no aim correction after the wind-up starts.
    static double plantRange(String key){
        return switch(key){
            case "needle" -> 2.045;
            case "sweep" -> 2.91;
            case "antler_l","antler_r" -> 3.27;
            case "cross","final" -> 2.025;
            case "riposte" -> 2.64;
            default -> Double.POSITIVE_INFINITY;
        };
    }
    void cast(String key,Vec3 v){
        closing="";
        double radius=plantRange(key);
        if(m.distanceToSqr(v)>radius*radius){
            closing=key;closeBy=m.life+21;
            if(advance(v))return;
            rest=m.life+4;return;
        }
        begin(key,v);
    }
    boolean advance(Vec3 v){
        String key=closing;
        double gap=m.position().distanceTo(v)-plantRange(key);
        if(m.life>closeBy||gap>2.42||!Combat.clear(m,Combat.chest(m),v.add(0,1.01,0))){
            closing="";return false;
        }
        look(v);
        if(gap<=0){
            closing="";begin(key,v);return true;
        }
        Vec3 front=Combat.flat(v.subtract(m.position())).normalize();
        if(Math.abs(Mth.wrapDegrees(Combat.yaw(front)-m.getYRot()))>29){closing="";return false;}
        // A duellist takes the first long step at run pace, then plants normally.
        String stride=gap>.46&&(m.kin==Kin.PUPIL||m.kin==Kin.INVERSE)?"run":"walk";
        var gait=m.kin.get(stride);
        double speed=Math.min(gap+.046,gait.stride()/gait.ticks());
        Vec3 step=front.scale(speed),next=m.position().add(step);
        Vec3 ground=Combat.floor(m,next,.59,.78);
        if(ground==null||!Combat.fit(m,ground)){
            closing="";return false;
        }
        if(!Combat.move(m,step)){closing="";return false;}
        m.mood(stride);
        return true;
    }
    void begin(String key,Vec3 v){
        int hold=switch(key){
            case "wake"->212;case "mute"->207;case "toll"->91;
            case "bind"->103;case "thread"->116;case "bury"->119;
            case "smash"->117;case "ram"->94;case "dive"->119;
            case "needles"->72;case "gust"->116;
            case "rush"->frenzy?78:107;case "thicket"->148;
            case "double","phantoms"->177;case "phase"->113;case "volley"->88;
            case "lunge"->duel?44:71;case "guard"->87;case "record"->60;
            default->m.kin.get(key).ticks()+3;
        };
        ready.put(key,m.life+hold);
        prior=last;last=key;
        if(key.equals("record"))sample=memory;
        teleport=null;
        m.play(key,v);
    }
    boolean castAny(double dist,Vec3 v){
        switch(m.kin){
            case RUSTLE -> {
                if(dist<=1.59){cast("bite",v);return true;}
                if(dist<8.5&&ready("bury")&&Combat.frost(m.level(),m.position())&&Combat.frost(m.level(),v)){
                    cast("bury",v);return true;
                }
            }
            case SPINNER -> {
                if(dist<2.1&&!last.equals("needle"))cast("needle",v);
                else if(dist<7.94&&ready("thread")&&dist>1.54)cast("thread",v);
                else if(dist<7.94&&ready("bind"))cast("bind",v);
                else if(dist<2.25)cast("needle",v);
                else return false;
                return true;
            }
            case WINDFALL -> {
                if(dist>3.64&&dist<8.6&&ready("ram")&&!last.equals("ram"))cast("ram",v);
                else if(dist<5.2&&ready("smash")&&(!last.equals("smash")||dist>3.2))cast("smash",v);
                else if(dist<3.13)cast("sweep",v);
                else return false;
                return true;
            }
            case HUSHBELL -> {
                boolean summoned=false;
                if(ready("wake"))for(var x:m.level().getEntitiesOfClass(Denizen.class,m.getBoundingBox().inflate(14),x->x!=m&&!x.copy()&&x.isAlive()&&x.kin!=Kin.SNOWHARE&&x.kin!=Kin.HUSHBELL&&!x.kin.large()&&x.brain.target==null)){
                    if(Combat.clear(m,Combat.chest(m),Combat.chest(x))){summoned=true;break;}
                }
                if(summoned)cast("wake",v);
                else if(dist<11.77&&ready("toll"))cast("toll",v);
                else if(dist<7.9&&ready("mute"))cast("mute",v);
                else return false;
                return true;
            }
            case INVERSE -> {
                if(dist<12&&ready("record")&&memoryT>0&&m.life-memoryT<76)cast("record",v);
                else if(dist<9&&ready("double")&&twins.stream().noneMatch(Entity::isAlive))cast("double",v);
                else if(dist<2.72)cast("riposte",v);
                else if(dist<12&&ready("record")&&memory.equals("arrow"))cast("record",v);
                else return false;
                return true;
            }
            case SNOWOWL -> {
                if(!m.air()){awake();return true;}
                if(dist<=6.1&&ready("gust")&&(last.equals("dive")||dist<2.9))cast("gust",v);
                else if(dist<6.89&&ready("dive")&&m.getY()>v.y+.34)cast("dive",v);
                else if(dist<13.45&&ready("needles"))cast("needles",v);
                else return false;
                return true;
            }
            case WHITEHART -> {
                if(dist>4.7&&dist<14.5&&ready("rush"))cast("rush",v);
                else if(dist<8.5&&ready("thicket")&&(last.equals("trample")||last.equals("rage")))cast("thicket",v);
                else if(dist<3.66&& (frenzy||last.startsWith("antler")||dist<1.46))cast("trample",v);
                else if(dist<4.2&&!frenzy){
                    boolean left=m.lost(1)||(!m.lost(0)&&!last.equals("antler_l")&&Combat.side(Vec3.directionFromRotation(0,m.getYRot())).dot(v.subtract(m.position()))>=-.38);
                    cast(left?"antler_l":"antler_r",v);
                }else if(dist<11.9&&ready("thicket"))cast("thicket",v);
                else return false;
                return true;
            }
            case PUPIL -> {
                if(!m.lost(2)&&dist<8.6&&ready("phase")&& (last.equals("cross")||last.equals("lunge")||dist<2.25))cast("phase",v);
                else if(!m.lost(1)&&dist<12&&ready("phantoms")&&twins.stream().noneMatch(Entity::isAlive))cast("phantoms",v);
                else if(!m.lost(0)&&dist>4.25&&dist<14.4&&ready("volley"))cast("volley",v);
                else if(dist>2.42&&dist<6.53&&ready("lunge"))cast("lunge",v);
                else if(dist<2.08&&(!last.equals("counter")&&target.swinging||last.equals("cross")))cast("counter",v);
                else if(dist<2.72)cast(duel&&!last.equals("final")?"final":"cross",v);
                else if(!m.lost(2)&&dist<8.6&&ready("phase"))cast("phase",v);
                else return false;
                return true;
            }
            default -> {return false;}
        }
        return false;
    }

    void think(){
        if(m.kin==Kin.SNOWHARE){guide();return;}
        scan();
        if(m.on("burrow")){below();return;}
        if(m.busy()){
            closing="";
            execute();
            if(m.busy()&&m.age()>=m.act().ticks())finish();
            return;
        }
        if(m.kin==Kin.RUSTLE&&bait!=null&&m.life<tempt){
            if(m.distanceToSqr(bait)>1.21)walk(bait,1.32);
            else {m.getNavigation().stop();look(bait);m.mood("nose");}return;
        }
        if(target==null){
            if(m.asleep())return;
            settle();return;
        }
        if(first||m.asleep()){awake();return;}
        if(!closing.isEmpty()&&advance(target.position()))return;
        if(m.kin==Kin.WHITEHART&&m.loss()==3&&!frenzy){
            frenzy=true;cast("rage",target.position());return;
        }
        if(m.kin==Kin.PUPIL&&m.loss()==7&&!duel){
            duel=true;
            if(m.distanceToSqr(target)<19.36&&visible(target)){
                cast("final",target.position());return;
            }
        }
        Vec3 v=target.position();double range=m.position().distanceTo(v);
        boolean sight=visible(target);
        if(sight){
            look(v);
            float error=Math.abs(Mth.wrapDegrees(Combat.yaw(v.subtract(m.position()))-m.getYRot()));
            if(range<.49||error<26){
                if(m.life>=rest&&castAny(range,v))return;
            }
        }
        if(m.kin==Kin.WHITEHART&&last.equals("trample")&&m.life<rest&&sight){
            // Let the stag break contact instead of pinning the player under both forefeet.
            Vec3 back=Combat.flat(m.position().subtract(v)).normalize();
            Vec3 gap=m.position().add(back.scale(3.41));
            if(Combat.fit(m,gap)&&Combat.floor(m,gap,.68,1.08)!=null){
                walk(gap,frenzy?1.12:.94);
                return;
            }
        }
        if(m.kin.flying()){
            Vec3 out=Combat.flat(m.position().subtract(v)).normalize();
            double d=m.kin==Kin.SNOWOWL?4.7:4.08;
            Vec3 q=v.add(out.scale(sight?d:0)).add(0,m.kin==Kin.SNOWOWL?2.36:.48,0);
            q=q.add(Combat.side(out).scale(Math.sin(m.life*.047+m.getId())*1.77));
            fly(q,m.kin==Kin.SNOWOWL?.21:.128);return;
        }
        if(range>1.46||!sight){
            double speed=m.kin==Kin.WINDFALL?.96:m.kin==Kin.RUSTLE?1.13:m.kin.large()?frenzy||duel?1.3:1.13:1.09;
            walk(v,speed);
        }else{
            m.getNavigation().stop();m.mood("idle");
        }
    }
    void settle(){
        if(m.kin==Kin.SNOWOWL&&m.air()){
            Vec3 goal=home.add(0,.15,0);
            boolean dock=m.distanceToSqr(goal)<.62;
            if(dock||m.life>linger+101){
                Vec3 f=Combat.floor(m,dock&&Combat.fit(m,home)?home:m.position(),.45,3);
                if(f!=null&&!Combat.clear(m,m.position().add(0,.5,0),f.add(0,.5,0)))f=null;
                if(f!=null&&Combat.fit(m,f)){m.play("land",f);return;}
            }
            look(home);fly(goal,.146);return;
        }
        if(m.distanceToSqr(home)>2.25&&m.life>=linger){
            if(m.kin.flying()){look(home);fly(home,.134);}else walk(home,.82);
        }else{
            if(!m.getNavigation().isDone())m.getNavigation().stop();
            m.mood(m.kin.idle());
        }
    }
    void guide(){
        if(m.busy()){execute();if(m.age()>=m.act().ticks())finish();return;}
        var p=pick();
        if(m.life%12==1){
            var scare=m.level().getEntitiesOfClass(Denizen.class,m.getBoundingBox().inflate(5),x->x.kin!=Kin.SNOWHARE&&x.isAlive()&&!x.copy());
            if(!scare.isEmpty()){
                Vec3 away=Combat.flat(m.position().subtract(scare.get(0).position())).normalize();
                Vec3 safe=Combat.floor(m,m.position().add(away.scale(4)),1,2);
                if(safe!=null&&Combat.fit(m,safe))bait=safe;fright=m.life+42;
            }
        }
        if(fright>m.life){
            if(bait!=null&&m.distanceToSqr(bait)>1)walk(bait,1.15);
            else if(ready("hide"))cast("hide",m.position());
            else m.mood("idle");return;
        }
        if(p==null){m.getNavigation().stop();m.mood("forage");return;}
        if(guide==null&&(m.life==1||m.life%120==0)){
            guide=BlockPos.findClosestMatch(m.blockPosition(),9,3,b->m.level().hasChunkAt(b)&&
                (m.level().getBlockState(b).is(Blocks.CHEST)||m.level().getBlockState(b).is(Blocks.BARREL))).orElse(null);
        }
        if(guide!=null){
            Vec3 dest=Vec3.atBottomCenterOf(guide);
            boolean arrival=m.distanceToSqr(dest)<3.15;
            if(m.life>=guideTime&&(!guideSeen||arrival||m.distanceToSqr(p)>42.25)){
                guideSeen=true;guideTime=m.life+101;m.play("signal",dest);return;
            }
            if(!arrival&&m.distanceToSqr(p)<44.89){
                walk(dest,1.085);
                if(m.life%9==0)Flake.PETAL.emit(m.realm(),m.position().add(0,.11,0),2,.046,.017);
            }else {m.getNavigation().stop();look(p.position());m.mood(arrival?"forage":"idle");}
        }else{
            if(m.distanceToSqr(p)<3.24&&ready("listen")){cast("listen",p.position());ready.put("listen",m.life+153);}
            else {look(p.position());m.mood("forage");}
        }
    }
    void below(){
        Vec3 goal=m.life<tempt&&bait!=null?bait:m.aim;
        Vec3 delta=Combat.flat(goal.subtract(m.position()));
        m.align(Combat.yaw(delta));Vec3 next=delta.normalize().scale(.187);
        Vec3 surface=Combat.floor(m,m.position().add(next),.53,.61);
        if(m.age()>=36||delta.length()<2.48||surface==null||!Combat.frost(m.level(),surface)||
            !Combat.fit(m,surface)||!Combat.move(m,next)){
            m.play("leap",goal);return;
        }
        if(m.age()%2==0){
            Vec3 puff=m.position().add(0,.115,0);
            Flake.POWDER.emit(m.realm(),puff,4,.1,.041);
            Scar.make(m,Scar.Kind.FOOT,m.position().add(0,.034,0),puff.add(m.forward()),0,9,.27);
        }
    }
    void finish(){
        String old=m.action();
        Vec3 v=m.aim;int recovery=m.kin.large()?6:10;
        switch(old){
            case "lift" -> recovery=3;
            case "land" -> {m.setNoGravity(false);m.bit(Denizen.AIR,false);m.play("perch");return;}
            case "skid" -> recovery=6;
            case "record" -> {
                if(visible(target)){
                    String chosen=sample;
                    if(chosen.equals("guard")&&!ready("guard"))chosen="riposte";
                    if(!chosen.equals("riposte")||m.distanceToSqr(target)<24.01){
                        cast(chosen,target.position());
                        if(!m.on("record"))return;
                    }
                }
            }
            case "bury" -> {m.play("burrow",v);return;}
            case "leap" -> {m.play("skid",v);return;}
            case "smash" -> {if(!m.resolve){m.play("stuck");return;}}
            case "snag","tumble","stifle","stuck","lost","shed" -> recovery=4;
            case "listen","emerge","awaken","ritual","hurt","core" -> recovery=2;
            case "double","phantoms" -> recovery=2;
        }
        if(m.kin==Kin.PUPIL)recovery=Math.max(2,recovery-Integer.bitCount(m.loss()));
        if(frenzy)recovery=Math.max(3,recovery-2);
        if(old.equals("trample"))recovery+=6;
        rest=Math.max(rest,m.life+recovery);
        m.play(m.kin==Kin.SNOWOWL&&!m.air()?"perch":"idle");
    }
    void echo(){
        if(m.copy()||!Combat.valid(target)||target.level()!=m.level())return;
        clearMirrors();
        Vec3 side=Combat.side(m.forward());
        for(int sign:new int[]{-1,1}){
            Vec3 v=Combat.floor(m,m.position().add(side.scale(sign*1.95)).add(m.forward().scale(.49)),1.02,1.7);
            if(!Combat.fit(m,v)||!Combat.clear(m,Combat.chest(m),v.add(0,1.17,0)))continue;
            Denizen e=Rimewild.FOLK.get(m.kin).get().create(m.level());if(e==null)continue;
            e.bit(Denizen.FRAUD,true);e.original=m;
            e.getEntityData().set(Denizen.LOST,m.loss());
            e.moveTo(v,m.getYRot(),0);e.brain.home=v;e.brain.first=false;e.brain.expiry=92;
            e.brain.target=target;e.brain.echoAge=m.kin==Kin.PUPIL?9:15;
            e.play(m.kin==Kin.INVERSE?"emerge":"idle",target.position());
            if(m.realm().addFreshEntity(e))twins.add(e);
        }
    }
    void mirror(){
        if(!Combat.valid(target)){m.discard();return;}
        if(m.busy()){
            execute();
            if(m.busy()&&m.age()>=m.act().ticks())m.play("idle");
            return;
        }
        if(m.life<echoAge)return;
        look(target.position());
        if(m.life>expiry-16){if(m.kin==Kin.INVERSE)m.play("refract");return;}
        String c=m.kin==Kin.INVERSE?(m.distanceToSqr(target)<8?"riposte":"arrow"):
            (m.distanceToSqr(target)<8?"cross":m.lost(0)?"lunge":"volley");
        m.play(c,target.position());echoAge=m.life+m.act().ticks()+8;
    }
    void preparePhase(){
        if(!visible(target))return;
        Vec3 vec=Combat.flat(m.aim.subtract(m.start)).normalize();
        for(double delta:new double[]{.08,1.36,-1.36,2.77}){
            Vec3 spot=m.aim.add(vec.yRot((float)delta).scale(1.86));
            Vec3 v=Combat.floor(m,spot,.78,1.23);
            if(!Combat.fit(m,v)||!Combat.clear(m,Combat.chest(m),v.add(0,.9,0))||!Combat.clear(m,v.add(0,.9,0),m.aim.add(0,1.03,0)))continue;
            teleport=v;Scar.make(m,Scar.Kind.TRANSIT,v,v,9,10,.56);break;
        }
    }
    void rush(int t,boolean hart){
        Burst path=hart?Burst.CHARGE:Burst.RAM;
        if(!path.live(t))return;
        double span=path.pace(t,m.loss()==3);
        if(span<=0)return;
        Vec3 step=m.forward().scale(span);
        Vec3 next=m.position().add(step);
        if(hart){
            for(int i=0;i<2;i++){
                if(m.lost(i))continue;
                Vec3 a=m.at(i==0?"rackL":"rackR");
                Vec3 b=a.add(step).add(0,.77,0);
                if(!Combat.clear(m,a,b)||!Combat.clear(m,a.add(0,.59,0),a.add(step).add(0,.59,0))){
                    m.play("snag");Flake.ROOT.emit(m.realm(),a,12,.14,.08);return;
                }
            }
        }
        if(Combat.floor(m,next,.82,1.21)==null||!Combat.move(m,step)){
            m.play(hart?"snag":"stuck");return;
        }
        if(t%2==0)Flake.POWDER.emit(m.realm(),m.position().add(0,.16,0),5,.27,.055);
        if(t>=m.act().hit()){
            Vec3 front=m.position().add(m.forward().scale(hart?1.14:.61));
            Combat.disk(m,front,hart?1.16:.914,1.49,hart?1.06:.84,-.19);
        }
    }

    void execute(){
        int t=m.age(),strike=m.act().hit(),u=t-strike;
        if(t==0)return;
        switch(m.action()){
            case "lift" -> {
                if(t>=5&&t<=18)Combat.move(m,new Vec3(0,.141*Rig.ease((t-4)/4f),0));
                if(t==6)Flake.QUILL.emit(m.realm(),m.position(),6,.27,.061);
            }
            case "land" -> {
                if(t<=17)Combat.move(m,m.start.subtract(m.aim).scale(Rig.ease((t-1)/17f)-Rig.ease(t/17f)));
                if(t==17)Flake.POWDER.emit(m.realm(),m.position(),5,.19,.04);
            }
            case "signal" -> {if(t==15||t==21)Flake.PETAL.emit(m.realm(),m.at("nose"),3,.047,.044);}
            case "bury" -> {
                if(t==8||t==11)Flake.POWDER.emit(m.realm(),m.position().add(0,.14,0),9,.19,.094);
            }
            case "leap" -> {
                if(t==4)Flake.POWDER.emit(m.realm(),m.position().add(0,.23,0),12,.22,.11);
                Burst.LEAP.advance(m,t);
                if(u>=0&&u<=2)Combat.sweep(m,"teeth",.28,.327);
            }
            case "skid" -> {
                if(t<=7){
                    Vec3 back=m.forward().scale(-.128);
                    if(Combat.floor(m,m.position().add(back),.56,.74)!=null)Combat.move(m,back);
                }
            }
            case "bite" -> {if(u>=0&&u<=2)Combat.sweep(m,"teeth",.251,.194);}
            case "thread" -> {if(t==14)Scar.thread(m);}
            case "bind","thicket" -> {
                boolean bind=m.on("bind");if(t==(bind?7:11))Scar.roots(m,bind);
                if(u==0)Flake.ROOT.emit(m.realm(),m.aim.add(0,.21,0),6,.19,.081);
            }
            case "needle" -> {if(u>=0&&u<=2)Combat.sweep(m,"needle",.236,.244);}
            case "smash" -> {
                if(u==0){
                    Vec3 a=m.at("club");Flake.BARK.emit(m.realm(),a,12,.23,.112);
                    Combat.disk(m,a,1.05,1.31,.51,-.22);
                    if(!m.struck.isEmpty())m.resolve=true;
                    Scar.quake(m);
                }
                if(u>0&&u<19&&!m.struck.isEmpty())m.resolve=true;
                if(u==13&&!m.resolve)m.play("stuck");
            }
            case "sweep" -> {if(u>=0&&u<=3)Combat.sweep(m,"club",.496,.68);}
            case "ram","rush" -> rush(t,m.on("rush"));
            case "toll" -> {if(u==0)Scar.wave(m,Scar.Kind.NOTE,"note",12,16,1.59f);}
            case "wake" -> {
                if(u==0){
                    Vec3 v=m.at("note");Scar.make(m,Scar.Kind.CALL,v,v,0,26,14);
                    if(target!=null)for(var d:m.level().getEntitiesOfClass(Denizen.class,m.getBoundingBox().inflate(14),x->
                        x!=m&&!x.kin.large()&&x.kin!=Kin.SNOWHARE&&!x.copy()&&x.isAlive()&&x.distanceToSqr(m)<=196)){
                        if(Combat.clear(m,v,Combat.chest(d)))d.brain.notice(target);
                    }
                }
            }
            case "mute" -> {
                if(u==0){
                    Vec3 v=m.at("note");Scar.make(m,Scar.Kind.SILENCE,v,v,0,83,8);
                    Flake.BRASS.emit(m.realm(),v,9,.16,.053);
                }
            }
            case "double","phantoms" -> {if(u==0)echo();}
            case "record" -> {
                if(t>=3&&t<17&&t%3==0)Flake.ECHO.emit(m.realm(),m.at("glass"),1,.052,.025);
            }
            case "arrow" -> {if(u==0)Lance.fire(m,"handR",m.aim.add(0,1.07,0),1,0,1.06);}
            case "riposte","lunge","cross","final","phase" -> {
                if(m.on("lunge"))Burst.LUNGE.advance(m,t);
                if(m.on("phase")){
                    if(t==4)preparePhase();
                    if(t==13&&Combat.fit(m,teleport)&&Combat.clear(m,Combat.chest(m),teleport.add(0,.94,0))){
                        Flake.SHARD.emit(m.realm(),m.position().add(0,.9,0),9,.32,.076);
                        m.teleportTo(teleport.x,teleport.y,teleport.z);
                        m.align(Combat.yaw(m.aim.subtract(m.position())));
                    }
                    if(t==18)Flake.SHARD.emit(m.realm(),m.position().add(0,.9,0),8,.29,.054);
                }
                if(u>=0&&u<=2)Combat.sweep(m,"bladetip",.269,.247);
                if(m.on("cross")||m.on("final")){
                    if(u==12)m.struck.clear();
                    if(u>=12&&u<=14)Combat.sweep(m,"bladetip",.288,.336);
                }
            }
            case "needles" -> {
                if(u==0){
                    Lance.fire(m,"beak",m.aim.add(0,1.04,0),5,.136f,.854);
                    Flake.QUILL.emit(m.realm(),m.at("tipL"),4,.104,.033);
                    Flake.QUILL.emit(m.realm(),m.at("tipR"),4,.104,.033);
                }
            }
            case "gust" -> {
                if(u==0){Scar.wave(m,Scar.Kind.GUST,"beak",6.5,10,2.1f);Flake.QUILL.emit(m.realm(),m.at("beak"),7,.25,.102);}
            }
            case "dive" -> {
                Burst.DIVE.advance(m,t);
                if(u>=0&&u<=2){Combat.sweep(m,"clawR",.32,.414);Combat.sweep(m,"clawL",.32,.414);}
                if(t>=17&&t<=27)Combat.move(m,m.forward().scale(.139).add(0,.154,0));
            }
            case "awaken" -> {if(t==19||t==39||t==53)Flake.ROOT.emit(m.realm(),m.position().add(0,.15,0),12,.59,.071);}
            case "antler_l","antler_r" -> {
                if(u>=0&&u<=4){
                    Combat.sweep(m,m.on("antler_l")?"rackL":"rackR",.534,.682);
                    Combat.disk(m,m.position().add(m.forward().scale(1.47)),1.54,1.43,.67,.61);
                }
            }
            case "trample","rage" -> {
                boolean a=m.on("rage");
                if(u==0||!a&&t==23){
                    if(!a&&t==23)m.struck.clear();
                    Vec3 at=m.position().add(m.forward().scale(a?0:1.32));
                    double r=a?4.7:2.08;
                    Scar.make(m,Scar.Kind.POUND,at,at,0,9,r);
                    Combat.disk(m,at,r,.93,a?.915:.541,a?-1:-.09);
                    Flake.POWDER.emit(m.realm(),at.add(0,.16,0),16,.53,.107);
                }
            }
            case "ritual" -> {
                if(t==12||t==22||t==32){
                    int j=t/10-1;
                    if(!m.lost(j))(j==2?Flake.SHARD:Flake.PRISM).emit(m.realm(),m.at("source"+j),8,.091,.068);
                }
            }
            case "volley" -> {if(u==0&&!m.lost(0))Lance.fire(m,"source0",m.aim.add(0,1.032,0),3,.14f,1.142);}
            case "counter" -> {
                if(u>=0&&u<=1){
                    Combat.disk(m,m.position().add(m.forward().scale(.72)),1.21,1.2,.687,.24);
                }
            }
        }
    }
}
