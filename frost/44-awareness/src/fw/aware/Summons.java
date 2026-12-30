package fw.aware;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import static fw.aware.Chapters.*;

final class Summons {
    static final class State{
        Eidolon companion,guard,job,credited;
        long start,morph,graveEnd,til;
        int command;
        boolean enhanced,used,spent,stepped,arm;
        LivingEntity patient,ward,debtor;
        double reach;
        Vec3 grave,at,spear,tip;
    }
    static final Map<ServerPlayer,State> records=new IdentityHashMap<>();
    static final Map<LivingEntity,Long> footing=new WeakHashMap<>();
    static State state(ServerPlayer p){return records.computeIfAbsent(p,a->new State());}
    static void forget(ServerPlayer p){records.remove(p);footing.remove(p);}
    static void hurt(ServerPlayer p){
        var s=records.get(p);
        if(s!=null&&s.command==HORN){
            s.command=0;s.job=null;ChapterFX.at(p,HORN,ChapterFX.END,p.position(),1,0);Cloak.msg(p,"Сигнал прерван");
        }
    }
    static void knock(LivingKnockBackEvent e){
        var x=e.getEntity();if(footing.getOrDefault(x,0L)>=x.level().getGameTime()&&footing.containsKey(x)){
            e.setStrength(e.getStrength()*.5f);footing.remove(x);
        }
    }
    static int memory(ServerPlayer p){return 200+rankOf(p,FEATHER)*80;}
    static void guardian(Magic m){
        var s=state(m.p);
        s.used=false;s.spent=false;s.credited=null;s.ward=null;s.command=0;s.morph=0;s.companion=m.keeper;
    }
    static void link(Magic m){
        var s=state(m.p);s.stepped=false;s.guard=m.guard;s.reach=s.guard.distanceTo(s.guard.chosen);
    }
    static void wolf(Eidolon wolf,LivingEntity x){
        var m=wolf.m;var p=m.p;var k=m.keeper;var s=state(p);
        if(k==null||k.isRemoved()||k.order<=m.now()||k.distanceToSqr(x)>64||s.credited==wolf||!has(p,WOLF))return;
        k.order=Math.max(m.now(),k.order-60);s.credited=wolf;ChapterFX.hit(p,WOLF,wolf);Mastery.sound(p,WOLF);
    }
    static void order(Magic m){
        var p=m.p;var k=m.keeper;var s=state(p);
        if(s.command!=0||s.morph>m.now()||k==null)return;
        if(!possible(m,k)){Cloak.msg(p,"Проверьте ману, расстояние и время до приказа");return;}
        s.job=k;s.start=m.now();s.command=HORN;s.patient=null;
        if(k.kind()==155&&has(p,PAW)&&p.isShiftKeyDown())s.patient=Mastery.look(p,6,true);
        s.arm=k.orders==2&&has(p,TOTEM)&&p.isShiftKeyDown()&&p.getLookAngle().y<-.87;
        if(!has(p,HORN)||s.used||k.energy<30)give(m,s,false);
        else ChapterFX.at(p,HORN,ChapterFX.BUILD,p.position(),16,1);
    }
    static boolean possible(Magic m,Eidolon k){
        return Aim.live(m.p,k)&&k.remaining()>0&&k.orders<3&&k.energy>=15&&k.order<=m.now()&&m.mana()>=Magic.cost(m.p,10)&&
            k.distanceToSqr(m.p)<=36&&m.p.hasLineOfSight(k);
    }
    static void give(Magic m,State s,boolean horn){
        s.command=0;
        var k=m.keeper;var p=m.p;
        if(k==null||k!=s.job||!possible(m,k)||horn&&k.energy<30||s.arm&&k.remaining()<=10)return;
        if(s.patient!=null&&(!Mastery.ally(p,s.patient)||s.patient.distanceToSqr(k)>36||!k.hasLineOfSight(s.patient)))return;
        k.order=m.now()+160;k.orders++;k.energy-=horn?30:15;m.spend(Magic.cost(p,10));k.motion(18);k.imbue(k.orders);
        if(horn){s.used=true;p.level().playSound(null,p.blockPosition(),SoundEvents.RAID_HORN.value(),SoundSource.PLAYERS,.48f,1.53f);}
        s.enhanced=horn;
        Omen.emit(p,k,155,Omen.COMMAND,k.kind()==155?0:1,16,Omen.middle(p),Omen.middle(k));
        if(s.arm){
            s.morph=m.now()+10;
            ChapterFX.send(p,TOTEM,ChapterFX.SWAP,k,15,k.kind(),k.position(),p.position());return;
        }
        execute(m,s,k);
    }
    static void execute(Magic m,State s,Eidolon k){
        var p=m.p;long t=m.now();
        if(k.kind()==155){
            s.ward=s.patient==null?p:s.patient;s.spent=false;
            k.guarding=t+(s.enhanced?80:60);k.cover=2;
            Omen.aura(p,s.ward,155,0,(int)(k.guarding-t));
            if(s.ward!=p)ChapterFX.send(p,PAW,ChapterFX.LINK,s.ward,(int)(k.guarding-t),2,k.position(),s.ward.position());
            return;
        }
        int n=0;Vec3 last=null;
        for(var seen:m.path){
            if(t-seen.time()>memory(p)||seen.pos().distanceToSqr(p.position())>36||last!=null&&last.distanceToSqr(seen.pos())<1.9||
                !Melee.clear(p,p.getEyePosition(),seen.pos()))continue;
            Omen.local(p,k,155,Omen.RECALL,n,54,seen.pos());
            if(has(p,FEATHER)||s.enhanced){
                var pos=seen.pos().add(0,.29,0);
                var cue=new ChapterFX(FEATHER,ChapterFX.MARKER,p.getId(),k.getId(),80-n*13,n,pos,pos.add(0,1,0));
                cue.owner(p);
                if(s.enhanced)for(var ally:m.level.players())if(ally!=p&&Mastery.ally(p,ally)&&ally.distanceToSqr(p)<=576&&Melee.clear(ally,ally.getEyePosition(),pos))cue.owner(ally);
            }
            last=seen.pos();if(++n==3)break;
        }
        if(n==0)Cloak.msg(p,"Нет недавних наблюдений");
    }
    static boolean forMe(Eidolon k){
        var s=records.get(k.m.p);return s==null||s.ward==null||s.ward==k.m.p;
    }
    static float take(LivingEntity x,float hp,float alternative){
        State best=null;float shield=alternative;
        for(var s:records.values()){
            if(s.ward!=x||s.companion==null||s.companion.m.p==x)continue;
            var k=s.companion;
            if(!Mastery.ally(k.m.p,x)||!k.isAlive()||k.kind()!=155||k.distanceToSqr(x)>36||
                !k.hasLineOfSight(x)||k.guarding<=k.m.now()||k.cover<=0)continue;
            float part=Math.min(hp*.20f,Math.min(k.getHealth(),k.cover));
            if(part>shield){shield=part;best=s;}
        }
        if(best==null)return hp;
        var k=best.companion;k.cover-=shield;k.setHealth(k.getHealth()-shield);
        if(!best.spent){footing.put(x,k.m.now()+3);best.spent=true;}
        ChapterFX.hit(k.m.p,PAW,x);if(k.getHealth()<=0)k.discard();
        return hp-shield;
    }
    static void grave(Magic m,float absorbed){
        if(absorbed<2||!has(m.p,GRAVE))return;
        var s=state(m.p);s.graveEnd=m.now()+80;s.grave=m.guard.position();
        ChapterFX.mark(m.p,GRAVE,ChapterFX.PLACE,null,80,0,s.grave,s.grave.add(0,1,0));
    }
    static void debt(Magic m){
        var s=state(m.p);var g=m.guard;
        if(g==null||g.swing!=0||s.command!=0||g.remaining()<3)return;
        s.job=g;s.start=m.now();
        if(has(m.p,OFFERING)&&m.p.isShiftKeyDown()){
            if(g.getHealth()<1){Cloak.msg(m.p,"Стражу нужна 1 единица здоровья");return;}
            s.command=OFFERING;
            if(!has(m.p,OSSUARY))offer(m,s,false);
            else ChapterFX.send(m.p,OSSUARY,ChapterFX.BUILD,g,12,0,g.position(),m.p.position());
        }else{
            if(!Aim.enemy(m.p,g.chosen)||g.remaining()<14){Cloak.msg(m.p,"Страж не успеет ударить");return;}
            g.swing=m.now()+14;g.motion(14);s.at=g.chosen.getBoundingBox().getCenter();g.getNavigation().stop();
            if(has(m.p,LANCE)&&g.remaining()>=20)s.command=LANCE;
            Omen.emit(m.p,g,DEBT,Omen.COMMAND,1,14,Omen.middle(g),s.at);
        }
    }
    static void offer(Magic m,State s,boolean shield){
        s.command=0;var g=m.guard;var p=m.p;
        if(g==null||g!=s.job||g.swing!=0||!g.isAlive()||g.getHealth()<1)return;
        if(shield){
            if(Runes.shielded(p)){Cloak.msg(p,"Щит уже действует");return;}
            float hp=Math.min(2,g.getHealth()*.5f);
            Runes.shield(m,p,157,80,hp,1);ChapterFX.at(p,OSSUARY,ChapterFX.GUARD,p.position(),80,Math.round(hp*10));
        }else m.give(Math.min(8,(int)g.getHealth()*2));
        ChapterFX.send(p,shield?OSSUARY:OFFERING,ChapterFX.RIBBON,g,14,1,g.getBoundingBox().getCenter(),p.getEyePosition());
        g.discard();m.guard=null;
    }
    static void step(Eidolon g){
        var m=g.m;var s=records.get(m.p);if(s==null||s.guard!=g||g.swing>0||g.chosen==null||!has(m.p,TETHER))return;
        var x=g.chosen;double d=x.distanceTo(g);
        if(!g.hasLineOfSight(x)||!m.p.hasLineOfSight(x)||!m.p.hasLineOfSight(g)||d>12)return;
        if(m.now()%4==0)ChapterFX.mark(m.p,TETHER,ChapterFX.LINK,x,6,d<=3?1:0,g.getEyePosition(),x.getEyePosition());
        if(s.stepped||d<s.reach+.42||d<2.1)return;
        Vec3 dir=x.position().subtract(g.position()).multiply(1,0,1).normalize();
        Vec3 spot=g.position();int n=5*rankOf(m.p,TETHER);
        for(int i=1;i<=n;i++){
            var to=Aim.floor(m.p,g.position().add(dir.scale(i*.2)),.59,.66);
            if(to==null||!Aim.dry(m.p,to,.62,1.86)||!Aim.permitted(m.p,net.minecraft.core.BlockPos.containing(to))||Aim.door(m.p,to))break;
            spot=to;
        }
        if(spot.distanceToSqr(g.position())<.05)return;
        g.getNavigation().stop();g.getNavigation().moveTo(spot.x,spot.y,spot.z,1.03);s.til=m.now()+12;s.stepped=true;
        ChapterFX.send(m.p,TETHER,ChapterFX.STEP,g,12,1,g.position(),spot);
    }
    static boolean waiting(Eidolon g){var s=records.get(g.m.p);return s!=null&&s.guard==g&&s.til>g.m.now();}
    static boolean throwNow(Eidolon g){
        var m=g.m;var p=m.p;var s=records.get(p);
        if(s==null||s.job!=g||s.command!=LANCE)return false;
        s.command=0;s.debtor=g.chosen;s.spear=g.getEyePosition();s.tip=s.spear;
        var v=s.at.subtract(s.spear);s.at=s.spear.add(v.normalize().scale(Math.min(7,v.length()+.67)));
        ChapterFX.send(p,LANCE,ChapterFX.CUT,g,8,1,s.spear,s.at);return true;
    }
    static void flight(Magic m,State s){
        var p=m.p;
        var to=s.tip.add(s.at.subtract(s.tip).normalize().scale(Math.min(1.11,s.tip.distanceTo(s.at))));
        var block=m.level.clip(new ClipContext(s.tip,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        to=block.getLocation();var wall=Fields.wall(m.level,s.tip,to);if(wall!=null)to=wall.at();
        var victim=s.debtor;
        if(Aim.enemy(p,victim)&&victim.getBoundingBox().inflate(.09).clip(s.tip,to).isPresent()){
            var direction=s.spear.subtract(victim.position()).multiply(1,0,1).normalize();
            if(victim.isBlocking()&&victim.getLookAngle().dot(direction)>.07){
                ChapterFX.hit(p,OSSUARY,victim);Mastery.sound(p,CROSS);
            }else if(Runes.damage(m,victim,DEBT,4)>0)ChapterFX.hit(p,LANCE,victim);
            s.tip=null;return;
        }
        if(wall!=null)wall.pane().block(wall.book(),to,false,4);
        s.tip=wall!=null||block.getType()!=HitResult.Type.MISS||to.distanceToSqr(s.at)<.001?null:to;
    }
    static void tick(Magic m,long t){
        var p=m.p;var s=records.get(p);if(s==null)return;
        if(s.command!=0){
            long age=t-s.start;
            if(s.job==null||!s.job.isAlive()||s.job.isRemoved()||!m.available()){s.command=0;}
            else if(s.command==HORN){
                if(age>=2&&!HighMagic.held(p,GUARDIAN))give(m,s,false);else if(age>=16)give(m,s,true);
            }else if(s.command==OFFERING){
                if(age>=2&&!HighMagic.held(p,DEBT))offer(m,s,false);else if(age>=12)offer(m,s,true);
            }else if(s.command==LANCE){
                if(age>=2&&!HighMagic.held(p,DEBT)){s.command=0;s.job.swing=s.start+14;}
                else if(age>=3&&s.job.swing==s.start+14){
                    s.job.swing=s.start+20;s.job.motion(17);
                    ChapterFX.send(p,LANCE,ChapterFX.BUILD,s.job,17,1,s.job.getEyePosition(),s.at);
                }
            }
        }
        if(s.morph>0&&s.morph<=t){
            s.morph=0;Eidolon k=m.keeper;
            if(k!=null&&k==s.job&&k.isAlive()){
                boolean crow=k.kind()==Eidolon.CROW;
                Vec3 dest=crow?Eidolon.spawnPoint(p):p.position().add(0,2.1,0);
                if(dest!=null){
                    k.getEntityData().set(Eidolon.KIND,crow?155:Eidolon.CROW);k.setNoGravity(!crow);
                    k.getNavigation().stop();k.setPos(dest);k.setDeltaMovement(Vec3.ZERO);s.patient=null;execute(m,s,k);
                }
            }
        }
        if(s.graveEnd>t&&s.grave!=null&&p.distanceToSqr(s.grave)<=1&&Melee.clear(p,p.getEyePosition(),s.grave.add(0,.3,0))){
            var debuff=p.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
            if(debuff!=null&&!debuff.isInfiniteDuration()&&!Runes.scripted(p)){
                p.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);s.grave=null;ChapterFX.local(p,GRAVE,ChapterFX.END,1,0);
            }
        }
        if(s.tip!=null)flight(m,s);
    }
}
