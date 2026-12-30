package frostbases;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import static frostbases.PowerType.DUMMY;

/** A visitor can be ignored on one line only while standing inside this
 * particular floor sector. No controller, access token or camera permission
 * is inferred. A permit never travels in a salvaged chassis. */
final class WhitePass {
    // The usual no-visitor path is O(1), including presence detectors.
    // Never scan an entire circuit for each passing player or item.
    private static final Set<WhitePass> ACTIVE=Collections.newSetFromMap(new WeakHashMap<>());
    private record Exit(UUID home,UUID source,int line,BlockPos origin,Vec3 axis,int arc,int range,long until){}
    private static final WeakHashMap<ServerPlayer,Exit> EXITS=new WeakHashMap<>();
    private final Combat mount;
    private final Station f;
    private UUID home;
    private int line;
    private boolean wasInside, warned;
    private long nextMark;
    WhitePass(Combat mount,Station post){this.mount=mount;f=post;}

    boolean available(){
        if(f.type==DUMMY || f.service()==null || f.n.owner()==null || !f.n.livePort() || f.service().reserved(f.at))return false;
        Base b=f.service().store.at(f.at);
        return b!=null && !b.detached() && b.owner().equals(f.n.owner()) && f.service().online(b);
    }
    void grant(ServerPlayer p){
        if(!available() || f.guestRole!=GuestRole.PASS || !p.getUUID().equals(f.guest)){
            f.revoke();
            return;
        }
        home=f.service().store.at(f.at).id();
        line=f.channel;
        ACTIVE.add(this);
        warned=wasInside=false;
        nextMark=f.clock()+8;
        mount.survey(p,true);
    }
    void save(CompoundTag t){
        if(home!=null && f.guestRole==GuestRole.PASS)t.putUUID("walkHome",home);
    }
    void load(CompoundTag t){
        if(f.guestRole!=GuestRole.PASS)return;
        if(!t.hasUUID("walkHome") || f.type==DUMMY){f.revoke();return;}
        home=t.getUUID("walkHome");
        line=f.channel;
        // Chunk deserialisation may run off the server thread. A detached
        // block never participates in the live permit index.
        if(f.n.grid!=null)attach();
    }
    void attach(){if(home!=null && f.guestRole==GuestRole.PASS)ACTIVE.add(this);}
    void detach(){ACTIVE.remove(this);}
    void revoke(){
        if(f.n.grid!=null)detach();
        if(home!=null && f.guest!=null && f.n.getLevel() instanceof net.minecraft.server.level.ServerLevel w){
            var p=w.getServer().getPlayerList().getPlayer(f.guest);
            if(p!=null && p.level()==w && f.service()!=null && within(p)){
                f.hint(p,"Проход закрыт · отойди за границу сектора");
                EXITS.put(p,new Exit(home,f.serial,line,f.at,Sensors.front(f),mount.arc(),mount.range(),f.clock()+30));
            }
        }
        home=null;
        wasInside=warned=false;
    }

    private boolean within(ServerPlayer p){
        if(home==null || p.level()!=f.n.getLevel() || !p.isAlive() || p.isRemoved())return false;
        var b=f.service().store.at(f.at);
        if(b==null || b.detached() || !b.id().equals(home) || !b.owner().equals(f.n.owner()) ||
            !b.contains(p.blockPosition()))return false;
        return f.channel==line && inside(p,f.at,Sensors.front(f),mount.arc(),mount.range()) &&
            CombatRay.scan(f,b,CombatRay.pivot(f),p.getBoundingBox().getCenter(),false,false).clear();
    }
    private static boolean inside(ServerPlayer p,BlockPos at,Vec3 axis,int arc,int range){
        Vec3 aim=p.getBoundingBox().getCenter().subtract(Vec3.atBottomCenterOf(at).add(0,10/16.,0));
        // Extend the same sector to the foot of the machine. A trap there
        // must not catch the guest just because a gun has a dead distance.
        return aim.lengthSqr()<=range*range &&
            Math.abs(Math.toDegrees(Math.atan2(aim.dot(CombatRay.right(axis)),aim.dot(axis))))<=arc &&
            Math.abs(aim.y)<=Math.max(1.05,aim.horizontalDistance()*.49);
    }

    static boolean allows(Station source,UUID id){
        if(id==null || ACTIVE.isEmpty() && EXITS.isEmpty() || source.group==null || source.service()==null || source.n.owner()==null ||
            source.group.posts.isEmpty() || source.n.owner().equals(id))return false;
        var p=source.level().getServer().getPlayerList().getPlayer(id);
        if(p==null || p.level()!=source.n.getLevel())return false;
        Exit old=EXITS.get(p);
        if(old!=null){
            var b=source.service().store.at(source.at);
            if(old.until<=source.clock())EXITS.remove(p);
            else if(b!=null && old.line==source.channel && b.id().equals(old.home) && b.owner().equals(source.n.owner()) && b.contains(p.blockPosition())
                && inside(p,old.origin,old.axis,old.arc,old.range))
                for(var peer:source.group.posts)if(peer.serial.equals(old.source) && (peer==source || source.linked(peer)))return true;
        }
        for(var permit:ACTIVE){
            var peer=permit.f;
            if(peer.group!=source.group)continue;
            if(peer.guestRole!=GuestRole.PASS || !id.equals(peer.guest) || peer.combat==null ||
                // Sensors can run before the issuer's expiry callback in
                // this tick. Cover that boundary until it issues the exit.
                peer.guestEnd<source.clock() || peer.n.isRemoved() || !peer.n.active ||
                peer!=source && !source.linked(peer))continue;
            var b=source.service().store.at(source.at);
            if(b==null || !b.contains(peer.at) || !b.owner().equals(source.n.owner()))continue;
            if(permit.within(p))return true;
        }
        return false;
    }

    void step(){
        if(home==null || f.guestRole!=GuestRole.PASS || f.guest==null)return;
        long now=f.clock();
        if(now>=f.guestEnd){f.revoke();f.n.persist();return;}
        if(now<nextMark)return;
        nextMark=now+12;
        var p=f.level().getServer().getPlayerList().getPlayer(f.guest);
        if(p==null || p.level()!=f.level() || !p.isAlive() || p.isRemoved() ||
            p.distanceToSqr(f.at.getCenter())>Math.pow(mount.range()+3,2))return;
        if(!available() || !home.equals(f.service().store.at(f.at).id())){f.revoke();f.n.persist();return;}
        boolean inside=within(p);
        if(inside!=wasInside){
            f.hint(p,inside?"Белый проход · держись между метками":"Конец прохода · дальше действует охрана");
            wasInside=inside;
        }
        if(!inside)return;
        if(!warned && f.guestEnd-now<=200){
            warned=true;
            f.hint(p,"Проход скоро закроется · отойди назад");
        }
        mount.mark(p,true,(int)((now/12)%3));
    }
}
