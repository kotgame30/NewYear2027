package fw.wander;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;
import static fw.wander.Move.*;

/** Server-authoritative fights. Every aimed move tracks the player only during
 * its wind-up. The final frames keep the last telegraphed direction. */
final class Tactics {
    final Walker m;
    int wait=12,cycle,ward;
    final Set<UUID> waveHits=new HashSet<>();
    Walker mirror;
    UUID marked;
    long markEnds;
    Tactics(Walker mob){m=mob;}
    void clear(){
        if(mirror!=null){mirror.discard();mirror=null;}
        waveHits.clear();
    }
    void tick(ServerLevel w,ServerPlayer p){
        double d=m.distanceTo(p);
        Move a=m.motion();
        if(a==IDLE){
            m.getLookControl().setLookAt(p,40,35);
            if(wait==0&&m.blind==0){
                Move selected=choose(p,d);
                if(selected!=IDLE){start(p,selected);return;}
            }
            pursue(w,p,d);
            return;
        }
        int f=m.phase();
        if(f>=a.length){
            clear();
            if(a==FORGE){start(p,INLAY);return;}
            wait=switch(a){case WARD->6;case SCRIPT->12;case DRAW->10;case TOLL,CROSS->16;default->13;};
            m.begin(IDLE);return;
        }
        if(f<=a.lock()&&m.blind==0&&f%2==0)track(p,a);
        face();
        switch(a){
            case CUT,CRUSH,STAB,RIPOSTE,BUTT->quick(w,p,a,f);
            case WARD->{
                // Brass transient after the feathers open, at the beginning of protection.
                if(f==3)m.sound(GrouseSounds.FAN,.90f,1);
                if(f==27)m.sound(SoundEvents.CHAIN_HIT,.64f,.9f);
            }
            case TOLL->toll(w,f);
            case CROSS->cross(w,f);
            case FADE->fade(w,p,f);
            case SCRIPT->script(w,p,f);
            case LEAP->leap(p,f);
            case FORGE->forge(w,f);
            case INLAY->{
                if(f==a.impact){
                    m.charge((m.charge()+1)%3);m.sound(SmithSounds.SET,.73f,1);
                    Trails.burst(w,m.position().add(0,1.2,0),Trails.gem(m),5,.27);
                }
            }
            case DRAW,FAN,SCOPE->shoot(w,p,a,f);
            default->{}
        }
    }
    Move choose(ServerPlayer p,double d){
        return switch(m.kind){
            case CAPERCAILLIE->ward==0&&(d>3.1||cycle%3==0)?WARD:d<4.2?CUT:IDLE;
            case BELL->d<9&&ward==0?TOLL:d<3.65?CRUSH:IDLE;
            case DANCER->d<6.3&&ward==0?CROSS:d<3.55?RIPOSTE:IDLE;
            case WIDOW->d<9&&ward==0?FADE:d<3.45?STAB:IDLE;
            case LYNX->d<17&&ward==0?SCRIPT:d<6.8&&m.onGround()?LEAP:IDLE;
            case SMITH->d<5.4&&ward==0?FORGE:d<3.45?CRUSH:IDLE;
            case STAG->d<2.8&&ward==0?BUTT:d<34?(m.charge()>=5?FAN:DRAW):IDLE;
            case OWL->d<3.8&&ward==0?BUTT:d<44?SCOPE:IDLE;
        };
    }
    void pursue(ServerLevel w,ServerPlayer p,double d){
        if(--m.path>0)return;
        m.path=7+m.getRandom().nextInt(5);
        if(m.kind.archer()&&m.blind==0&&d<m.kind.range*.90){
            double min=m.kind==Kind.OWL?13:9;
            if(d<min){
                if(Frontier.loaded(w,m.blockPosition(),11)&&m.patrol(w,LandRandomPos.getPosAway(m,8,3,p.position()),1.19))return;
                // Transparent lake ice also rejects vanilla escape targets.
                // Keep several ways to break contact, all behind the marksman.
                Vec3 away=flat(m.position().subtract(p.position()));
                float sign=m.getRandom().nextBoolean()?1:-1;
                for(int i=0;i<5;i++){
                    var side=away.yRot(sign*(i%2==0?1:-1)*((i+1)/2)*.49f);
                    var to=BlockPos.containing(m.position().add(side.scale(i<3?7:5)));
                    var v=Frontier.surface(w,m.kind,to.getX(),to.getZ(),false);
                    if(v!=null&&Math.abs(v.y-m.getY())<=3&&v.distanceToSqr(p.position())>(d+2)*(d+2)&&m.patrol(w,v,1.19))return;
                }
            }
            m.getNavigation().stop();return;
        }
        if(d>1.8||m.blind>0)m.getNavigation().moveTo(p,1.13);
    }
    void track(ServerPlayer p,Move a){
        var at=p.position();
        if(a.aims())at=at.add(0,p.getBbHeight()*.6,0);
        if(a==CROSS){
            Vec3 from=m.position();
            Vec3 dir=flat(at.subtract(from));
            at=from.add(dir.scale(Math.clamp(from.distanceTo(at),1.35,5)));
        }
        m.aim(at);
    }
    void start(ServerPlayer p,Move a){
        m.begin(a);
        cycle++;waveHits.clear();
        track(p,a);face();
        switch(a){
            case WARD->ward=128;
            case TOLL->{ward=173;m.sound(BellSounds.LIFT,.67f,1);}
            case CRUSH->{
                if(m.kind==Kind.SMITH)m.sound(SmithSounds.LIFT,.78f,1);
            }
            case CROSS->{ward=95;m.sound(DancerSounds.READY,.81f,1);}
            case FADE->{ward=130;m.sound(WidowSounds.CAST,.88f,1);}
            case SCRIPT->{ward=122;m.sound(LynxSounds.FOCUS,.88f,1);}
            case RIPOSTE,STAB->{}
            case LEAP->m.sound(LynxSounds.FOCUS,.75f,1);
            case FORGE->{ward=100;m.sound(SmithSounds.STOKE,.9f,1);}
            case DRAW,FAN->m.sound(a==FAN?StagSounds.GATHER:StagSounds.DRAW,.85f,1);
            case SCOPE->m.sound(OwlSounds.RAISE,.82f,1);
            case BUTT->{ward=75;m.sound(m.kind==Kind.STAG?StagSounds.BRACE:OwlSounds.BRACE,.86f,1);}
            case INLAY->m.sound(SmithSounds.REMOVE,.68f,1);
            default->m.sound(SoundEvents.CHAIN_HIT,.65f,1.05f);
        }
    }
    static Vec3 flat(Vec3 v){
        double d=Math.hypot(v.x,v.z);return d<.0001?new Vec3(0,0,1):new Vec3(v.x/d,0,v.z/d);
    }
    static Vec3 forward(Walker m){return flat(m.focus().subtract(m.position()));}
    void face(){
        var v=forward(m);
        float y=(float)Math.toDegrees(Math.atan2(-v.x,v.z));
        m.setYRot(y);m.setYBodyRot(y);m.setYHeadRot(y);Vec3 at=m.focus();m.getLookControl().setLookAt(at.x,at.y,at.z,45,35);
    }
    boolean hit(ServerPlayer p,float power,double shove){
        if(!m.valid(p)||!m.hasLineOfSight(p)||!p.hurt(m.damageSources().mobAttack(m),power))return false;
        if(shove>0)p.knockback(shove,m.getX()-p.getX(),m.getZ()-p.getZ());
        return true;
    }
    boolean inArc(ServerPlayer p,double reach,Vec3 dir){
        return m.distanceToSqr(p)<=reach*reach&&Math.abs(m.getY()-p.getY())<2.75
            &&flat(p.position().subtract(m.position())).dot(dir)>-.08;
    }
    void quick(ServerLevel w,ServerPlayer p,Move a,int f){
        // The sabre clip has 106 ms of air before its cutting transient.
        if(a==CRUSH&&m.kind==Kind.SMITH&&f==a.impact-4)m.sound(SmithSounds.SWING,.85f,1);
        if(a==CRUSH&&m.kind==Kind.BELL&&f==3)m.sound(BellSounds.LIFT,.74f,1);
        if(a==RIPOSTE&&f==a.impact-4)m.sound(DancerSounds.RIPOSTE,1,1);
        if(a==STAB&&f==a.impact-2)m.sound(WidowSounds.STAB,1,1);
        if(a==CUT&&f==a.impact-2)m.sound(GrouseSounds.SABRE,1,1);
        if(f==a.impact-4&&m.onGround()&&(a==CUT||a==STAB||a==RIPOSTE))jump(.39,.09);
        if(f!=a.impact)return;
        var dir=forward(m);
        if(a==CRUSH&&m.kind==Kind.BELL)m.sound(BellSounds.CRUSH,1.22f,1);
        else if(a==CRUSH)m.sound(SmithSounds.CRUSH,1.04f,1);
        else if(a==BUTT)m.sound(m.kind==Kind.STAG?StagSounds.BUTT:OwlSounds.BUTT,1.08f,1);
        else if(a!=CUT&&a!=STAB&&a!=RIPOSTE)m.sound(SoundEvents.PLAYER_ATTACK_SWEEP,.94f,1.35f);
        Trails.burst(w,m.position().add(dir.scale(1.48)).add(0,a==CRUSH?.15:1.04,0),m.kind.color,13,.44);
        double reach=a==CRUSH?3.9:a==BUTT?3.3:3.26;
        if(inArc(p,reach,dir)&&hit(p,a==BUTT?4:m.kind.attack,a==BUTT?1.38:a==CRUSH?.84:.25)){
            if(a==CUT){
                Silence.strike(p,m.aura()>0?32:20);m.aura(0);
            }
            if(a==BUTT)m.push(dir.scale(-.42).add(0,.15,0));
        }
    }
    float defend(DamageSource s,ServerPlayer p,float power){
        var a=m.motion();int f=m.phase();
        if(a==WARD&&f>=7&&f<=26&&(s.is(DamageTypeTags.IS_PROJECTILE)||magic(s))
             &&forward(m).dot(flat(p.position().subtract(m.position())))>.15){
            if(m.aura()<85){
                m.aura(96);m.sound(GrouseSounds.PARRY,.95f,1);
                Trails.burst((ServerLevel)m.level(),m.getEyePosition(),m.kind.color,22,.55);
                if(m.distanceToSqr(p)<24*24&&m.hasLineOfSight(p))Silence.strike(p,25);
            }
            return 0;
        }
        if(a==FORGE&&m.charge()==1&&f<FORGE.impact&&magic(s)&&m.hasLineOfSight(p)&&m.aura()==0){
            m.aura(15);m.sound(SoundEvents.AMETHYST_BLOCK_CHIME,1.2f,.77f);
            p.hurt(m.damageSources().indirectMagic(m,m),Math.min(4f,power*.3f));
            return power*.65f;
        }
        if(a==TOLL&&f>60||a==CROSS&&f>=36||a==INLAY&&f<20||a==WARD&&f>26)return power*1.35f;
        // A shattered mirror cancels the lunge and rewards the player who
        // breaks it. Ranged and mobile enemies open up on their recovery.
        if(a==FADE&&m.aura()>0||a==SCRIPT&&f>=SCRIPT.impact+17||
           a==FAN&&f>=FAN.impact+5||a==SCOPE&&f>=SCOPE.impact+5)return power*1.25f;
        if(m.kind==Kind.BELL&&m.aura()>0)return power*.72f;
        return power;
    }
    boolean magic(DamageSource s){
        return s.is(DamageTypes.MAGIC)||s.is(DamageTypes.INDIRECT_MAGIC)
              ||s.is(DamageTypes.SONIC_BOOM)||s.getMsgId().contains("spell");
    }
    void toll(ServerLevel w,int f){
        int since=f-TOLL.impact;
        if(since<0||since>=60)return;
        int n=since/20,t=since%20;
        if(t==0){
            waveHits.clear();m.sound(BellSounds.peal(n),1.35f+.16f*n,1);
            if(n==2)m.aura(42);
        }
        if(t>=14)return;
        double r=Trails.wave(t);
        for(var p:w.players()){
            Vec3 d=p.position().subtract(m.position());
            if(Math.abs(d.y)>2.0||Math.abs(d.horizontalDistance()-r)>.76||waveHits.contains(p.getUUID()))continue;
            if(Trails.gap(m,n,flat(d)))continue;
            if(hit(p,n==0?6:n==1?3:5,.32)&&n==1)p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,25,0));
            waveHits.add(p.getUUID());
        }
    }
    void cross(ServerLevel w,int f){
        // Lead the hit by the air transient in each recording.
        if(f==CROSS.impact-3)m.sound(DancerSounds.MOON,1.08f,1);
        if(f==CROSS.impact+3)m.sound(DancerSounds.SPIN,.74f,1);
        if(f==CROSS.impact+14-2)m.sound(DancerSounds.SUN,1.08f,1);
        if(f==36)m.sound(DancerSounds.BOW,.62f,1);
        if(f!=CROSS.impact&&f!=CROSS.impact+14)return;
        boolean second=f!=CROSS.impact;
        Vec3 line=Trails.slash(m,second);
        for(var p:w.players()){
            var offset=p.position().subtract(m.focus());
            if(Math.abs(offset.y)>2.2||offset.horizontalDistance()>Trails.CROSS_RADIUS)continue;
            if(Math.abs(offset.x*line.z-offset.z*line.x)<Trails.CROSS_HALF){
                boolean dual=second&&waveHits.contains(p.getUUID());
                if(hit(p,dual?8:5,.12))waveHits.add(p.getUUID());
            }
        }
    }
    void fade(ServerLevel w,ServerPlayer p,int f){
        if(f==FADE.impact){
            var dir=forward(m);
            for(int i=0;i<6;i++){
                double angle=(i%2==0?1:-1)*(.85+.21*i);
                var site=p.position().subtract(dir.yRot((float)angle).scale(3.2));
                var dest=Frontier.surface(w,m.kind,(int)Math.floor(site.x),(int)Math.floor(site.z),false);
                if(dest==null||Math.abs(dest.y-m.getY())>2||!lane(w,m.position(),dest))continue;
                Walker copy=Wanderers.ECHO.get().create(w);
                if(copy==null)break;
                copy.moveTo(m.getX(),m.getY(),m.getZ(),m.getYRot(),0);copy.original=m.getUUID();
                copy.setYBodyRot(m.yBodyRot);copy.setYHeadRot(m.yHeadRot);
                if(!w.addFreshEntity(copy))break;
                mirror=copy;
                warp(w,dest);break;
            }
        }
        if(f==24){
            if(mirror!=null&&mirror.isAlive()&&m.distanceToSqr(mirror)<144&&lane(w,m.position(),mirror.position())){
                Vec3 dest=mirror.position();
                mirror.discard();mirror=null;
                if(!Frontier.restricted(w,BlockPos.containing(dest))&&w.noCollision(m,m.getBoundingBox().move(dest.subtract(m.position()))))
                    warp(w,dest);
            }else if(mirror!=null){m.aura(21);return;}
            m.aim(p.position());
        }
        if(f==29&&m.aura()==0&&m.onGround())jump(.54,.075);
        if(f==30&&m.aura()==0)m.sound(WidowSounds.LUNGE,1.12f,1);
        if(f==33&&m.aura()==0){
            if(inArc(p,3.8,forward(m)))hit(p,8,.31);
        }
    }
    boolean lane(ServerLevel w,Vec3 a,Vec3 b){
        if(!Frontier.clear(w,a.add(0,1,0),b.add(0,1,0)))return false;
        int n=Math.max(1,(int)Math.ceil(a.distanceTo(b)*2));
        for(int i=1;i<=n;i++){
            Vec3 v=a.lerp(b,(double)i/n);
            if(Frontier.restricted(w,BlockPos.containing(v))||!w.noCollision(m,m.getBoundingBox()
                    .deflate(.08,.14,.08).move(v.subtract(m.position())).move(0,.18,0)))return false;
        }
        return true;
    }
    void warp(ServerLevel w,Vec3 point){
        Trails.shatter(m);m.teleportTo(point.x,point.y,point.z);m.setDeltaMovement(Vec3.ZERO);
        m.sound(mirror==null?WidowSounds.RETURN:WidowSounds.SPLIT,1,1);Trails.shatter(m);
    }
    void script(ServerLevel w,ServerPlayer p,int f){
        if(f==5||f==12||f==19)m.sound(LynxSounds.rune((f-5)/7),.76f,1);
        touchdown(f,SCRIPT.impact+9);
        if(f==SCRIPT.impact){
            Vec3 at=m.position().add(0,1.99,0);
            Comet.fire(m,at,m.focus().add(0,.92,0),Comet.BLADE,1.27f,0);
            m.sound(LynxSounds.BLADE,1,1);
        }
        if(f==SCRIPT.impact+9){
            m.aim(p.position());
            if(m.onGround()&&m.distanceToSqr(p)<62)jump(.68,.37);
        }
        if(f==SCRIPT.impact+16&&m.distanceToSqr(p)<=10)hit(p,5,.54);
    }
    // Lynx only. The synced charge field is zero when grounded, one in
    // flight, then the contact tick until the next move resets it.
    void touchdown(int f,int start){
        if(f>start+1&&m.charge()==1&&m.onGround()){
            m.charge(f);
            m.sound(LynxSounds.LAND,.91f,1);
        }
    }
    void jump(double amount,double lift){
        if(m.kind==Kind.LYNX){
            m.charge(1);m.sound(LynxSounds.POUNCE,1,1);
        }
        m.setDeltaMovement(forward(m).scale(amount).add(0,lift,0));m.hasImpulse=true;
    }
    void leap(ServerPlayer p,int f){
        touchdown(f,LEAP.impact);
        if(f==LEAP.impact&&m.onGround())jump(Math.clamp(m.distanceTo(p)*.132,.19,.82),.32);
        if(f>=LEAP.impact&&f<LEAP.impact+10&&inArc(p,2.9,forward(m))&&waveHits.add(p.getUUID()))hit(p,m.kind.attack,.64);
    }
    void forge(ServerLevel w,int f){
        if(f==FORGE.impact-4)m.sound(SmithSounds.SWING,.95f,1);
        if(f!=FORGE.impact)return;
        int gem=m.charge();
        var center=m.position().add(forward(m).scale(1.4));
        m.sound(SmithSounds.impact(gem),1.25f,1);
        Trails.burst(w,center.add(0,.3,0),Trails.gem(m),11,.53);
        if(gem==2)m.heal(5);
        for(var p:w.players()){
            if(p.position().distanceToSqr(center)>16||!hit(p,gem==2?5:m.kind.attack,.57))continue;
            if(gem==0)p.igniteForSeconds(2);
        }
    }
    void shoot(ServerLevel w,ServerPlayer p,Move a,int f){
        boolean shot=a==SCOPE;
        if(!shot&&f==a.lock())m.sound(a==FAN?StagSounds.FAN:StagSounds.LOCK,.75f,1);
        if(shot&&f==a.lock())m.sound(OwlSounds.LOCK,1.6f,1);
        // Only cycle the action if the chamber cleared the obstruction test.
        if(shot&&m.charge()==1){
            if(f==a.impact+8)m.sound(OwlSounds.OPEN,.8f,1);
            if(f==a.impact+14)m.sound(OwlSounds.CLOSE,.81f,1);
        }
        if(f!=a.impact)return;
        var origin=m.position().add(0,m.kind.eyes-(shot?.32:.47),0);
        Vec3 muzzle=origin.add(forward(m).scale(.82));
        if(!Frontier.clear(w,origin,muzzle))return;
        if(a==FAN){
            for(int i=-2;i<=2;i++)Comet.fire(m,muzzle,m.focus(),Comet.STAR,1.7f,9*i);
            m.charge(0);
        }else if(shot)Comet.fire(m,muzzle,m.focus(),Comet.ICE,3.65f,0);
        else{Comet.fire(m,muzzle,m.focus(),Comet.STAR,1.38f,0);m.charge(m.charge()+1);}
        if(shot){m.charge(1);m.sound(OwlSounds.SHOT,1.45f,1);}
        else m.sound(a==FAN?StagSounds.VOLLEY:StagSounds.LOOSE,a==FAN?1.26f:1.02f,1);
        if(!shot)Trails.burst(w,muzzle,m.kind.color,10,.18);
    }
    void frost(ServerLevel w){
        if(marked==null)return;
        long t=w.getGameTime();
        if(t>=markEnds){marked=null;return;}
        if(t%8!=0)return;
        if(!(w.getEntity(marked) instanceof ServerPlayer p)||!m.valid(p)||p.distanceToSqr(m)>62*62){
            marked=null;return;
        }
        // Keep the cadence sparse, the target should not lose sight of the shooter.
        Vec3 spark=p.position().add(Trails.turn(.13*t).scale(.43)).add(0,.66,0);
        Trails.burst(w,spark,0xc0eaff,3,.11);
    }
    void impact(Comet projectile,ServerPlayer p){
        int type=projectile.form();
        long t=m.level().getGameTime();
        boolean split=type==Comet.ICE&&p.getUUID().equals(marked)&&t<markEnds;
        float power=type==Comet.BLADE?8:split?10:m.kind.attack;
        if(!m.valid(p)||!p.hurt(m.damageSources().mobProjectile(projectile,m),power))return;
        if(type==Comet.ICE){
            marked=split?null:p.getUUID();markEnds=t+200;
            // Keep ice below the sight line even on the shattering hit.
            var shards=p.position().add(0,.92,0);
            if(split){
                Trails.burst(p.serverLevel(),shards,0xc6f4ff,15,.51);
                p.serverLevel().sendParticles(ParticleTypes.SNOWFLAKE,shards.x,shards.y,shards.z,12,.29,.19,.29,.14);
                p.serverLevel().playSound(null,p.blockPosition(),OwlSounds.SHATTER,m.getSoundSource(),.92f,1);
                Wanderers.notice(p,net.minecraft.network.chat.Component.literal("Филин  ·  Лёд расколот").withColor(0xDBF5FF),false);
            }else{
                p.serverLevel().sendParticles(ParticleTypes.SNOWFLAKE,shards.x,shards.y,shards.z,6,.24,.14,.24,.036);
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,26,0));
                Wanderers.notice(p,net.minecraft.network.chat.Component.literal("Осколок льда  ·  Второй выстрел опаснее  ·  10 с").withColor(0xABDFFF),false);
                p.serverLevel().playSound(null,p.blockPosition(),OwlSounds.MARK,m.getSoundSource(),.9f,1);
            }
        }
    }
}
