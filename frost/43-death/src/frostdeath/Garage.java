package frostdeath;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.*;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.entity.living.*;
import static frostdeath.Contraband.*;

/** One zone adapter. No global PvP switch, no chest or base protections changed. */
final class Garage {
    private final Service game;
    private final Shipping road;
    private final Map<UUID,Vec3> approaches=new HashMap<>();
    private final Map<Entity,Vec3> shots=new WeakHashMap<>();
    private final Map<UUID,Integer> notice=new HashMap<>();
    Garage(Service service,Shipping road){game=service;this.road=road;}
    void relocate(){approaches.clear();notice.clear();}
    boolean online(){
        try{return road.enabled&&road.partner!=null&&road.site!=null&&road.partner.available(game.server)
                &&road.site.equals(road.partner.site());}
        catch(RuntimeException e){return false;}
    }
    BlockPos desk(){return road.site==null?Counter.SITE:road.site.desk();}
    boolean near(ServerPlayer p){return road.site!=null&&Sites.near(p,desk());}
    long remaining(ServerPlayer p){
        if(road.partner==null)return 0;
        try{return Math.max(road.clock.fight(p.getUUID()),road.partner.combatTicks(p));}
        catch(RuntimeException ex){return Integer.MAX_VALUE;}
    }
    static String deny(long v){return "Идёт бой · до входа ещё "+((v+19)/20)+" с";}
    Access access(ServerPlayer p){
        if(p==null||p.server!=game.server||!game.ledger.ready()||!Campaign.present(p))
            return new Access(false,"Вернись в основное выживание.",0);
        if(road.site==null||!online()||!road.site.dimension().equals(p.level().dimension().location()))
            return new Access(false,"Приёмка недоступна. Права сохранены.",0);
        long left=remaining(p);
        if(left>0)return new Access(false,deny(left),(int)Math.min(left,Integer.MAX_VALUE));
        if(!near(p)||!Sites.sight(p,desk())||!inside(p.position()))
            return new Access(false,"Подойди к приёмщику со свободной стороны.",0);
        if(road.partner instanceof Reception&&!road.move.intact())
            return new Access(false,"Приёмка закрыта на ремонт. Твои вещи сохранены.",0);
        return new Access(true,"Приёмка открыта",0);
    }
    private boolean inside(Vec3 pos){return road.site!=null&&road.site.safe().contains(pos);}
    void shot(Entity e){
        if(road.enabled&&e instanceof Projectile&&e.level()==game.server.overworld())shots.put(e,e.position());
    }
    private static ServerPlayer rider(Entity e){
        if(e instanceof ServerPlayer p)return p;
        return e!=null&&e.getControllingPassenger() instanceof ServerPlayer p?p:null;
    }
    void protect(LivingIncomingDamageEvent e){
        if(!road.enabled||road.site==null||e.getEntity().level()!=game.server.overworld())return;
        var source=e.getSource();
        var from=rider(source.getEntity());var to=rider(e.getEntity());
        if(from!=null&&!road.desk.contest.canWield(from,from.getMainHandItem())){
            e.setCanceled(true);hint(from,"Этот образец не подтверждён. Применить его нельзя.");return;
        }
        if(from==null&&to==null)return;
        var direct=source.getDirectEntity();
        Vec3 start=shots.get(direct);
        if(start==null)start=from!=null?from.getEyePosition():source.getSourcePosition();
        Vec3 end=e.getEntity().getEyePosition();
        if(from!=null&&Campaign.eligible(from)&&inside(from.position())||
            to!=null&&Campaign.eligible(to)&&inside(to.position())&&remaining(to)==0||
            start!=null&&(inside(start)||road.site.safe().clip(start,end).isPresent())&&
                (to==null||!inside(to.position())||remaining(to)==0||inside(start))){
            e.setCanceled(true);
            if(from!=null)hint(from,"Вход под защитой. Стрелять через приёмку нельзя.");
        }
    }
    private void hint(ServerPlayer p,String line){
        int tick=game.server.getTickCount();
        if(notice.getOrDefault(p.getUUID(),-20)>tick-16)return;
        notice.put(p.getUUID(),tick);p.displayClientMessage(Component.literal(line),true);
    }
    void landed(LivingDamageEvent.Post e){
        if(!road.enabled||e.getEntity().level()!=game.server.overworld())return;
        var to=rider(e.getEntity());
        if(to==null||!Campaign.eligible(to))return;
        var a=rider(e.getSource().getEntity());
        UUID from=a!=null&&Campaign.eligible(a)?a.getUUID():Incident.gunner(to,e.getSource());
        if(from==null||from.equals(to.getUUID()))return;
        int ticks=game.rates.route.combat();
        var source=e.getSource();
        boolean direct=to==e.getEntity()&&(Incident.gunner(to,source)!=null||
            a!=null&&Campaign.present(a)&&Incident.direct(a,source)!=null);
        road.clock.landed(to.getUUID(),from,ticks,direct,a!=null);
    }
    void leave(ServerPlayer p){approaches.remove(p.getUUID());notice.remove(p.getUUID());}
    void check(ServerPlayer p){
        if(!road.enabled||road.site==null||!Campaign.present(p))return;
        var root=p.getRootVehicle();
        var zone=road.site.safe();
        if(!zone.intersects(root.getBoundingBox())&&!zone.contains(p.position())){
            if(Sites.ground(p.serverLevel(),root.blockPosition()))approaches.put(p.getUUID(),root.position());
            return;
        }
        long left=remaining(p);
        if(left<=0)return;
        Vec3 back=approaches.get(p.getUUID());
        if(back==null||back.distanceToSqr(root.position())>1024||!valid(root,zone,back))back=outside(root,zone);
        if(back!=null){
            root.setDeltaMovement(Vec3.ZERO);
            if(root!=p){
                root.moveTo(back.x,back.y,back.z,root.getYRot(),root.getXRot());
                root.positionRider(p);
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket(root));
            }else p.connection.teleport(back.x,back.y,back.z,p.getYRot(),p.getXRot());
        }
        hint(p,deny(left));
    }
    private static boolean valid(Entity root,AABB zone,Vec3 point){
        var world=(net.minecraft.server.level.ServerLevel)root.level();
        var box=root.getBoundingBox().move(point.subtract(root.position()));
        return !zone.intersects(box)&&Sites.ground(world,BlockPos.containing(point))&&world.noCollision(root,box);
    }
    private static Vec3 outside(Entity e,AABB a){
        var origin=e.blockPosition();
        var points=new ArrayList<Vec3>();
        for(int i=0;i<4;i++)for(int x=0;x<3;x++)for(int d=-4;d<=4;d++){
            double dx=switch(i){case 0->a.minX-1.6-x;case 1->a.maxX+1.6+x;default->origin.getX()+.5+d;};
            double dz=switch(i){case 2->a.minZ-1.6-x;case 3->a.maxZ+1.6+x;default->origin.getZ()+.5+d;};
            for(int y:new int[]{0,1,-1,2,-2}){
                var pos=new Vec3(dx,origin.getY()+y,dz);
                if(valid(e,a,pos)){points.add(pos);break;}
            }
        }
        return points.stream().min(Comparator.comparingDouble(e::distanceToSqr)).orElse(null);
    }
}
