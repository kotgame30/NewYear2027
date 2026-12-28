package frostbases;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.*;
import static frostbases.PowerType.*;
import static frostbases.Still.*;

/** Transient room field, scoped to a single PowerGrid. Duct pressure and room
 * volume are separate. One shared front is rebuilt through live geometry each
 * stroke. An isolated pocket keeps its own expiry, never a path through a wall. */
final class AirWorks {
    private record Cell(AirUnit origin,int kind,long born,long until,UUID owner,UUID home){}
    private final Map<BlockPos,Cell> room=new LinkedHashMap<>();
    private final Map<BlockPos,AirUnit> channels=new HashMap<>();
    private final Set<AirUnit> devices=new LinkedHashSet<>(),blowers=new LinkedHashSet<>(),sleeves=new LinkedHashSet<>();
    private final Map<AirUnit,Integer> counts=new IdentityHashMap<>();
    private PowerGrid grid;
    private int white,remaining;
    void attach(AirUnit unit){
        grid=unit.f.n.grid;
        if(unit.f.type.airway()){sleeves.add(unit);channels.put(unit.f.at,unit);}
        if(unit.f.type==BLOWER)blowers.add(unit);
        else if(unit.f.type==DAMPER || unit.f.type==GRILLE)devices.add(unit);
    }
    void detach(AirUnit unit){
        devices.remove(unit);blowers.remove(unit);sleeves.remove(unit);channels.remove(unit.f.at,unit);
        if(counts.containsKey(unit))room.entrySet().removeIf(e->{
            if(e.getValue().origin()!=unit)return false;
            remove(e.getValue());return true;
        });
    }
    void clear(){room.clear();counts.clear();white=0;}
    int count(AirUnit unit){return counts.getOrDefault(unit,0);}
    boolean haze(){return white>0;}
    boolean dirty(){return !room.isEmpty() || grid!=null && !grid.clouds.isEmpty();}
    private static UUID home(Station f){
        var b=f.service().store.at(f.at);
        return b==null?null:b.id();
    }
    boolean dirty(Station f){
        if(!dirty())return false;
        for(var unit:counts.keySet())if(Objects.equals(f.n.owner(),unit.f.n.owner()) && Objects.equals(home(f),home(unit.f)))return true;
        for(var cloud:grid.clouds)if(cloud.reachable(f))return true;
        return false;
    }
    boolean veil(BlockPos pos){
        if(white==0)return false;
        var cell=room.get(pos);
        return cell!=null && cell.kind()==WHITE && valid(cell,pos);
    }
    private static boolean valid(Cell c,BlockPos pos){
        Station f=c.origin().f;
        return f.n.active && !f.n.isRemoved() && f.n.grid!=null && Objects.equals(f.n.owner(),c.owner()) &&
            f.service()!=null && Objects.equals(home(f),c.home()) && AirRoute.same(f,pos) &&
            AirRoute.permeable(f.level(),pos);
    }
    private void remove(Cell cell){
        if(cell.kind()==WHITE)white--;
        counts.computeIfPresent(cell.origin(),(key,n)->n<=1?null:n-1);
    }
    private record Front(BlockPos pos,int port,AirUnit tube){}
    /** The outer slot beside a freestanding tube and its bore are different
     * paths. Both cost a search step. Neither is a room cell. Enter the bore
     * only at a matching open end and leave only through another real end. */
    private final class Search {
        final ArrayDeque<Front> queue=new ArrayDeque<>();
        final Set<BlockPos> seen=new HashSet<>();
        final Set<AirUnit> inside=new HashSet<>();
        boolean truncated;
        void room(BlockPos pos,int index){
            if(seen.add(pos))queue.addLast(new Front(pos,index,null));
        }
        void spread(Front cur,Direction side){
            BlockPos pos=cur.pos().relative(side);
            var next=channels.get(pos);
            if(cur.tube()==null || next==null)room(pos,cur.port());
            if(next==null || inside.contains(next) || next.breach!=null || !next.f.n.active ||
                !AirBlock.gasPort(next.f.n.getBlockState(),side.getOpposite()))return;
            if(inside.size()>=Rules.AIR_DUCT.get()){truncated=true;return;}
            inside.add(next);
            queue.addLast(new Front(pos,cur.port(),next));
        }
        void through(Station source,Front cur){
            var n=cur.tube().f.n;
            if(n.grid!=source.n.grid || !Objects.equals(n.owner(),source.n.owner()) || !n.livePort())return;
            var state=n.getBlockState();
            for(var side:PowerGrid.SIDES)if(AirBlock.gasPort(state,side))spread(cur,side);
        }
    }
    private static boolean matches(Cell cell,Station f){
        return cell!=null && Objects.equals(cell.owner(),f.n.owner()) && Objects.equals(cell.home(),home(f));
    }
    private int legacy(Station f,BlockPos pos,boolean checkOnly){
        if(grid.clouds.isEmpty())return EMPTY;
        for(var c:grid.clouds)if(c.draw(f,pos,checkOnly))return -1;
        return EMPTY;
    }
    int exchange(AirUnit unit,AirRoute route,boolean supply,int kind,int rate,int offset,boolean checkOnly){
        if(rate<=0 || route.ports.isEmpty())return 0;
        var f=unit.f;long now=f.clock();
        var area=AirRoute.Area.begin(f);
        var front=new Search();
        var queue=front.queue;
        int n=route.ports.size();
        var used=new int[n];
        for(int i=0;i<n;i++){
            int index=Math.floorMod(i+offset,n);
            var pos=route.ports.get(index).mouth();
            front.room(pos,index);
        }
        int budget=Math.min(remaining,Rules.AIR_SEARCH.get()),done=0,composition=EMPTY;
        boolean cap=false;
        while(!queue.isEmpty() && budget>0 && done<rate){
            var visit=queue.removeFirst();
            BlockPos pos=visit.pos();
            budget--;remaining--;
            if(!area.contains(pos))continue;
            if(visit.tube()!=null){front.through(f,visit);continue;}
            if(!AirRoute.permeable(f.level(),pos)){
                // A free tube leaves a path around the skin. No gas cell is
                // stored in its bore, no dose charged and no occupant hit
                // there. A real four-sided wall ferrule closes this path.
                if(AirBlock.outsideGap(f.level(),pos))for(var side:PowerGrid.SIDES)
                    front.room(pos.relative(side),visit.port());
                continue;
            }
            var cell=room.get(pos);
            if(supply && cell==null){
                if(room.size()>=Rules.AIR_LIMIT.get()){cap=true;break;}
                int lifetime=Rules.AIR_LIFE.get();
                if(f.level().dimensionType().hasSkyLight() && f.level().canSeeSky(pos) &&
                    f.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING,
                        pos.getX(),pos.getZ())<=pos.getY())lifetime=Math.max(40,lifetime/4);
                room.put(pos,new Cell(unit,kind,now,now+lifetime,f.n.owner(),area.id()));
                if(kind==WHITE)white++;
                counts.merge(unit,1,Integer::sum);
                used[visit.port()]++;done++;
            }else if(!supply){
                int caught=EMPTY;
                if(matches(cell,f)){
                    if(checkOnly && cell.until()>now)return 1;
                    room.remove(pos);remove(cell);
                    if(cell.until()>now)caught=cell.kind();
                }else if(cell==null)caught=legacy(f,pos,checkOnly);
                if(caught!=EMPTY){
                    if(checkOnly)return 1;
                    if(composition==EMPTY)composition=caught;
                    else if(composition!=caught)composition=-1;
                    used[visit.port()]++;done++;
                }
            }
            if(done==rate)break;
            for(var side:PowerGrid.SIDES)front.spread(visit,side);
        }
        if(!supply && done>0)unit.capture(done,composition);
        for(int i=0;i<n;i++)if(used[i]>0){
            var port=route.ports.get(i);
            route.flow(port,now,supply?1:-1,supply?kind:Math.max(EMPTY,composition));
            stream(f,port,supply,kind,used[i]);
        }
        if(done>0)return done;
        if(cap)return -2;
        return front.truncated || !queue.isEmpty() && budget==0?-1:0;
    }
    private static void stream(Station f,AirRoute.Port port,boolean supply,int kind,int used){
        Vec3 mouth=port.centre(),dir=Vec3.atLowerCornerOf(port.side().getNormal());
        var w=f.level();
        for(int k=0;k<Math.min(3,used);k++){
            Vec3 from=mouth.add(dir.scale(supply?.09:.74));
            var speed=dir.scale(supply?.075:-.062);
            var particle=supply && kind==SNOW?ParticleTypes.SNOWFLAKE:ParticleTypes.WHITE_SMOKE;
            w.sendParticles(particle,from.x,from.y,from.z,0,speed.x,speed.y,speed.z,1);
        }
    }
    boolean hostile(Station f,AirRoute route){
        for(var port:route.ports){
            var list=new ArrayList<LivingEntity>(1);
            f.level().getEntities(EntityTypeTest.forClass(LivingEntity.class),new AABB(port.mouth()).inflate(Rules.MIST_RADIUS.get()),
                e->AirContact.allowed(f,e,false) && AirRoute.clear(f,port.centre(),e.getBoundingBox().getCenter()) && Sensors.open(f,port.centre(),e.getBoundingBox().getCenter(),
                    net.minecraft.world.level.ClipContext.Fluid.ANY),list,1);
            if(!list.isEmpty())return true;
        }
        return false;
    }
    /** A local blast only operates on the unobstructed segment. No removal in
     * neighbour shelters, behind doors or through unloaded chunk corners. */
    void gust(Station f,Vec3 start,Vec3 unit,double length){
        if(f.n.grid!=grid || !dirty() || !Double.isFinite(length) || length<=0 || !f.n.livePort())return;
        var seen=new HashSet<BlockPos>();
        var sector=AirRoute.Area.begin(f);
        // The muzzle can still be within the 7/16 rim of this one machine.
        // Traverse the exact crossed voxels, never sampling through a corner.
        net.minecraft.world.level.BlockGetter.traverseBlocks(start,start.add(unit.scale(Math.min(length,32))),sector,(area,p)->{
            if(p.equals(f.at))return null;
            if(!area.contains(p) || !AirRoute.permeable(f.level(),p))return Boolean.FALSE;
            for(int i=-1;i<6;i++){
                var pos=i<0?p.immutable():p.relative(PowerGrid.SIDES[i]);
                if(!seen.add(pos) || !area.contains(pos) || !AirRoute.permeable(f.level(),pos))continue;
                var cell=room.get(pos);
                if(matches(cell,f)){room.remove(pos);remove(cell);}
                for(var cloud:grid.clouds)cloud.draw(f,pos,false);
            }
            return null;
        },area->Boolean.TRUE);
    }
    private static boolean contact(Station f,LivingEntity entity,BlockPos pos,int kind){
        var box=entity.getBoundingBox();
        if(kind==SNOW || kind==AMBER)
            return entity.onGround() && box.intersects(new AABB(pos).setMaxY(pos.getY()+.36));
        return BlockPos.containing(entity.getEyePosition()).equals(pos);
    }
    private void touch(LivingEntity e){
        BlockPos head=BlockPos.containing(e.getEyePosition()),feet=e.blockPosition();
        for(int i=0;i<2;i++){
            var pos=i==0?head:feet;
            if(i==1 && head.equals(feet))continue;
            var c=room.get(pos);
            if(c==null || !valid(c,pos))continue;
            var f=c.origin().f;
            if(!contact(f,e,pos,c.kind()))continue;
            AirContact.apply(f,e,c.kind(),false,()->room.get(pos)==c && valid(c,pos) && contact(f,e,pos,c.kind()));
        }
    }
    private record Batch(int x,int y,int z,int kind){}
    private void field(ServerLevel level,long now){
        if(room.isEmpty())return;
        var batches=new LinkedHashMap<Batch,MistPuffs.Drops>();
        var sectors=new IdentityHashMap<AirUnit,AirRoute.Area>();
        var areas=new LinkedHashSet<BlockPos>();
        int phase=(int)Math.floorMod(now/5,3);
        for(var it=room.entrySet().iterator();it.hasNext();){
            var e=it.next();
            var pos=e.getKey();var c=e.getValue();
            var source=c.origin().f;
            var sector=sectors.computeIfAbsent(c.origin(),unit->AirRoute.Area.begin(unit.f));
            if(c.until()<=now || !source.n.active || source.n.isRemoved() || source.n.grid!=grid ||
                !Objects.equals(c.owner(),source.n.owner()) || !Objects.equals(c.home(),sector.id()) ||
                !sector.contains(pos) || !AirRoute.permeable(level,pos)){remove(c);it.remove();continue;}
            if(c.kind()!=WHITE && areas.size()<128)
                areas.add(new BlockPos(pos.getX()>>3,pos.getY()>>3,pos.getZ()>>3));
            if(c.born()+5<now && Math.floorMod(pos.hashCode(),3)!=phase)continue;
            var key=new Batch(pos.getX()>>2,pos.getY()>>2,pos.getZ()>>2,c.kind());
            var drops=batches.computeIfAbsent(key,k->new MistPuffs.Drops(k.kind()));
            var rng=level.random;
            var point=pos.getCenter().add((rng.nextDouble()-.5)*.49,
                c.kind()==SNOW || c.kind()==AMBER?-.34:(rng.nextDouble()-.5)*.46,(rng.nextDouble()-.5)*.49);
            if(drops.samples().size()<MistPuffs.LIMIT)drops.samples().add(point);
        }
        for(var p:level.players()){
            boolean live=!p.isSpectator() && p.isAlive();
            MistPuffs.settled(p,batches.values(),live && veil(BlockPos.containing(p.getEyePosition())));
            if(!live)continue;
            touch(p);
        }
        var enemies=new ArrayList<LivingEntity>(24);
        for(var region:areas){
            var area=new AABB(region.getX()*8,region.getY()*8,region.getZ()*8,region.getX()*8+8,region.getY()*8+8,region.getZ()*8+8);
            level.getEntities(EntityTypeTest.forClass(LivingEntity.class),area,e->e instanceof Enemy,enemies,24);
            if(enemies.size()>=24)break;
        }
        for(var e:enemies)touch(e);
    }
    void step(ServerLevel level,ShelterService service,long t){
        for(int i=0;i<32 && !sleeves.isEmpty();i++){
            var it=sleeves.iterator();
            var unit=it.next();it.remove();
            AirBlock.refresh(unit.f);
        }
        if(blowers.isEmpty() && devices.isEmpty() && room.isEmpty())return;
        remaining=Math.max(4096,Rules.AIR_SEARCH.get()*6);
        for(var unit:devices)if(unit.f.n.active){
            unit.serviceOverride();
            if(Math.floorMod(t+unit.f.at.hashCode(),unit.f.type==DAMPER || unit.f.damaged?3:12)==0)unit.moveGate();
            unit.settle();
        }
        // Rotate once per complete stroke, so a busy cluster cannot always
        // take the shared search budget before the farthest machine runs.
        if(t%5==0 && blowers.size()>1){
            var it=blowers.iterator();var first=it.next();it.remove();blowers.add(first);
        }
        for(var unit:blowers)if(unit.f.n.active){
            unit.serviceOverride();
            unit.stroke(this,t);
        }
        if(!room.isEmpty() && t%5==0)field(level,service.store.now);
    }
}
