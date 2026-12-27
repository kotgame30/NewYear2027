package fw.rimewild;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** Persistent spell geometry for both sides. Server ticks are authoritative. */
final class Scar extends Entity {
    enum Kind { TRIP, KNOT, BRIAR, QUAKE, NOTE, GUST, CALL, SILENCE, TRANSIT, CROWN, POUND, FOOT, ICE }
    private static EntityDataAccessor<Integer> integer(){return SynchedEntityData.defineId(Scar.class,EntityDataSerializers.INT);}
    private static EntityDataAccessor<Float> decimal(){return SynchedEntityData.defineId(Scar.class,EntityDataSerializers.FLOAT);}
    static final EntityDataAccessor<Integer> STYLE=integer(),START=integer(),DELAY=integer(),SPAN=integer(),USER=integer();
    static final EntityDataAccessor<Float> DX=decimal(),DY=decimal(),DZ=decimal(),R=decimal();
    Denizen owner;String action;int epoch;float damage;
    Set<UUID> ledger=new HashSet<>();
    Scar(EntityType<? extends Scar> t,Level w){super(t,w);setNoGravity(true);noPhysics=true;}
    static Scar make(Denizen m,Kind kind,Vec3 pos,Vec3 end,int wait,int life,double radius){
        if(!m.level().hasChunkAt(BlockPos.containing(pos)))return null;
        Scar s=Rimewild.TRACE.get().create(m.level());
        if(s==null)return null;
        s.owner=m;s.action=m.action();s.epoch=m.stamp();s.damage=m.copy()?0:m.act().damage();
        s.setPos(pos);s.setOldPosAndRot();
        Vec3 delta=end.subtract(pos);
        s.entityData.set(STYLE,kind.ordinal());s.entityData.set(START,(int)m.level().getGameTime());
        s.entityData.set(DELAY,wait);s.entityData.set(SPAN,wait+life);s.entityData.set(USER,m.getId());
        s.entityData.set(DX,(float)delta.x);s.entityData.set(DY,(float)delta.y);s.entityData.set(DZ,(float)delta.z);s.entityData.set(R,(float)radius);
        m.realm().addFreshEntity(s);return s;
    }
    static void wave(Denizen m,Kind type,String socket,double dist,int time,float radius){
        Vec3 a=m.at(socket);
        if(!Combat.clear(m,Combat.chest(m),a))return;
        Vec3 b=m.aim.add(0,1.04,0);
        Vec3 dir=b.subtract(a).normalize();if(dir.lengthSqr()<.1)dir=m.forward();
        make(m,type,a,Combat.shorten(m,a,a.add(dir.scale(dist))),0,time,radius);
    }
    // A pin can be driven only into the same tread. Stop a span before an open edge
    // or a riser. Keep the two rendered pin bases on solid ground, even near grates.
    static Vec3 pin(Denizen m,Vec3 centre,Vec3 side){
        Vec3 end=Combat.shorten(m,centre,centre.add(side));
        int n=(int)Math.ceil(end.distanceTo(centre)/.18);
        Vec3 result=centre;
        for(int i=1;i<=n;i++){
            Vec3 b=centre.lerp(end,(double)i/n);
            Vec3 foot=Combat.floor(m,b,.014,.47);
            if(foot==null||Math.abs(foot.y+.39-centre.y)>.03)break;
            result=b;
        }
        return result;
    }
    static void thread(Denizen m){
        Vec3 v=Combat.floor(m,m.aim,.99,1.38);if(v==null)return;
        Vec3 a=v.add(0,.39,0);
        if(!Combat.clear(m,Combat.chest(m),a))return;
        Vec3 across=Combat.side(m.forward()).scale(2.42);
        Vec3 left=pin(m,a,across.reverse()),right=pin(m,a,across);
        if(left.distanceToSqr(right)<.45)return;
        make(m,Kind.TRIP,left,right,12,43,.07);
    }
    static void roots(Denizen m,boolean bind){
        Vec3 base=Combat.floor(m,m.aim,.99,1.62);if(base==null)return;
        Set<UUID> one=new HashSet<>();
        Vec3 line=m.forward(),side=Combat.side(line);
        double[][] points=bind?new double[][]{{0,0}}:new double[][]{
            {0,0},{.91,-.9},{.91,.9},{-.74,1.47},{-.74,-1.47},{-1.82,.33},{1.91,-.3}};
        int i=0;
        for(var c:points){
            Vec3 at=Combat.floor(m,base.add(line.scale(c[0])).add(side.scale(c[1])),1.08,1.28);
            if(at==null||!Combat.clear(m,Combat.chest(m),at.add(0,.29,0)))continue;
            var s=make(m,bind?Kind.KNOT:Kind.BRIAR,at,at,bind?15:16+i/2*2,15,bind?1.12:.772);
            if(s!=null)s.ledger=one;
            i++;
        }
    }
    static void quake(Denizen m){
        Vec3 p=m.at("club");
        Vec3 a=Combat.floor(m,p,.87,1.15);
        if(a==null||!Combat.clear(m,Combat.chest(m),a.add(0,.24,0)))return;
        Set<UUID> one=m.struck;
        Vec3 last=a;
        for(int i=0;i<6;i++){
            Vec3 sample=a.add(m.forward().scale(i*.756)).add(Combat.side(m.forward()).scale(i*.101));
            Vec3 v=Combat.floor(m,new Vec3(sample.x,last.y,sample.z),.98,1.09);
            if(v==null||Math.abs(last.y-v.y)>.61)break;
            // Test the horizontal edge above the higher tread, then both risers.
            double crest=Math.max(last.y,v.y)+.16;
            Vec3 q=new Vec3(last.x,crest,last.z),w=new Vec3(v.x,crest,v.z);
            if(!Combat.clear(m,q,w)||!Combat.clear(m,last,q)||!Combat.clear(m,v,w))break;
            Scar s=make(m,Kind.QUAKE,v,v,i*2,10,1.06);
            if(s!=null)s.ledger=one;last=v;
        }
    }
    Kind style(){return Kind.values()[entityData.get(STYLE)];}
    int t(){return Math.max(0,(int)level().getGameTime()-entityData.get(START));}
    int waitTicks(){return entityData.get(DELAY);}
    int span(){return entityData.get(SPAN);}
    float radius(){return entityData.get(R);}
    Vec3 vector(){return new Vec3(entityData.get(DX),entityData.get(DY),entityData.get(DZ));}
    Vec3 end(){return position().add(vector());}
    Vec3 travel(float age){return position().add(vector().scale(Math.clamp(age/activeLength(),0,1)));}
    int activeLength(){return Math.max(1,span()-waitTicks());}
    double waveWidth(float age){return .27+radius()*Math.clamp(age/activeLength(),0,1);}
    boolean canCut(Player p,Vec3 a,Vec3 b){
        if(!p.swinging || p.swingTime>3 || !p.getMainHandItem().is(net.minecraft.tags.ItemTags.SWORDS))return false;
        Vec3 eye=p.getEyePosition();double reach=Math.clamp(p.entityInteractionRange(),1,5);
        Vec3 ray=p.getLookAngle();
        for(double t=.3;t<reach+.1;t+=.135){
            Vec3 v=eye.add(ray.scale(t));Vec3 close=Combat.nearest(a,b,v);
            if(v.distanceToSqr(close)<.105&&Combat.clear(this,eye,close))return true;
        }
        return false;
    }
    boolean sever(){
        Vec3 a=position(),b=end();
        for(var p:owner.realm().players()){
            if(!Combat.valid(p)||p.distanceToSqr(a)>90||!canCut(p,a,b))continue;
            Vec3 cut=Combat.nearest(a,b,p.getEyePosition());
            Flake.THREAD.emit(owner.realm(),cut,12,.19,.09);
            owner.play("tumble");owner.brain.rest=owner.life+44;
            discard();return true;
        }
        return false;
    }
    void trip(Player p){
        Vec3 point=Combat.intersect(p.getBoundingBox(),position(),end(),.045);
        if(point==null){
            Vec3 last=new Vec3(p.xo,p.yo,p.zo);
            Vec3 a=Combat.nearest(position(),end(),last),b=Combat.nearest(position(),end(),p.position());
            if(p.position().distanceToSqr(last)>6 ||last.subtract(a).dot(p.position().subtract(b))>=0
                ||Math.abs(b.y-p.getY()-.39)>.4||b.distanceToSqr(p.position())>1.3)return;
            point=b;
        }
        if(!Combat.clear(this,position(),point))return;
        if(Combat.hit(owner,p,damage,position(),point,0,ledger)){
            snare(p,17,1);
            Vec3 pull=Combat.flat(owner.position().subtract(p.position())).normalize().scale(.34);
            p.push(pull.x,.075,pull.z);p.hurtMarked=true;
        }
    }
    void snare(Player p,int ticks,int degree){
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,ticks,degree,false,false,true),owner);
    }
    void pulse(Player p,int since){
        Vec3 a=travel(since-1),b=travel(since);
        Vec3 contact=Combat.intersect(p.getBoundingBox(),a,b,waveWidth(since));
        if(contact==null||!Combat.clear(this,position(),Combat.chest(p)))return;
        if(Combat.hit(owner,p,damage,position(),Combat.chest(p),style()==Kind.GUST?1.34:.37,ledger)&&style()==Kind.NOTE)
            snare(p,21,0);
    }
    @Override public void tick(){
        super.tick();if(level().isClientSide)return;
        if(owner==null||owner.isRemoved()||!owner.isAlive()||owner.level()!=level()||t()>span()){discard();return;}
        Kind type=style();int k=t()-waitTicks();
        if(k<0 && (owner.stamp()!=epoch||!owner.on(action))&&type!=Kind.QUAKE){discard();return;}
        if(type==Kind.TRIP){
            if(t()>=span()-4)return; // the last four ticks are visual decay only
            if(sever())return;
        }
        if(k<0)return;
        if(type==Kind.SILENCE||type==Kind.CALL||type==Kind.FOOT||type==Kind.ICE||type==Kind.TRANSIT||type==Kind.CROWN||type==Kind.POUND||damage<=0)return;
        if((type==Kind.BRIAR||type==Kind.KNOT||type==Kind.QUAKE)&&k>3)return;
        for(var p:owner.realm().players()){
            if(!Combat.valid(p)||ledger.contains(p.getUUID()))continue;
            if(type==Kind.TRIP&&p.distanceToSqr(position())>39)continue;
            switch(type){
                case TRIP -> trip(p);
                case NOTE,GUST -> pulse(p,k);
                case BRIAR,KNOT,QUAKE -> {
                    double y=p.getY()-getY();
                    if(y<-.43||y>(type==Kind.QUAKE?.66:1.04)||Combat.flat(p.position().subtract(position())).length()>radius()+.19)continue;
                    Vec3 origin=position().add(0,.21,0);
                    if(!Combat.clear(this,owner.start.add(0,1,0),origin)&&type!=Kind.QUAKE)continue;
                    if(Combat.hit(owner,p,damage,origin,Combat.chest(p),type==Kind.QUAKE?.59:.1,ledger)&&type!=Kind.QUAKE)
                        snare(p,type==Kind.KNOT?24:16,type==Kind.KNOT?2:1);
                }
                default -> {}
            }
        }
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        b.define(STYLE,0);b.define(START,0);b.define(DELAY,0);b.define(SPAN,1);b.define(USER,0);
        b.define(DX,0f);b.define(DY,0f);b.define(DZ,0f);b.define(R,1f);
    }
    @Override protected void addAdditionalSaveData(CompoundTag t){}
    @Override protected void readAdditionalSaveData(CompoundTag t){}
}
