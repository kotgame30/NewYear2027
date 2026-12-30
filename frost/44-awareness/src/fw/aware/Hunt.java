package fw.aware;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import static northatlas.ArcherySkills.*;

/** Short-lived, dimension-local encounters. Trails never enter saved Atlas data. */
@EventBusSubscriber(modid="frosteye")
final class Hunt {
    static final ResourceLocation SNARE=ResourceLocation.fromNamespaceAndPath("frosteye","tripwire");
    static final ResourceLocation NAIL=ResourceLocation.fromNamespaceAndPath("frosteye","pinned");
    private record Hold(ServerPlayer archer,long end,Vec3 at,BlockPos block){}
    private record Push(ServerPlayer archer,long start,Vec3 motion){}
    private record Bleed(ServerPlayer archer,long end,Vec3 last){}
    private record Call(ServerPlayer archer,long end,Vec3 goal,Path path){}
    record Post(BlockPos block,Direction face,Vec3 at,AbstractArrow arrow){}
    static final Map<LivingEntity,Hold> pins=new IdentityHashMap<>(),slowed=new IdentityHashMap<>();
    static final Map<LivingEntity,Push> pushes=new IdentityHashMap<>();
    static final Map<LivingEntity,Bleed> tracks=new IdentityHashMap<>();
    static final Map<Mob,Call> calls=new IdentityHashMap<>();
    static final List<Wire> wires=new ArrayList<>();

    static final class Wire {
        final ServerPlayer p;
        final ServerLevel level;
        final Post a,b;
        final long end;
        final Set<ServerPlayer> viewers=Collections.newSetFromMap(new IdentityHashMap<>());
        final AABB area;
        Wire(ServerPlayer p,Post a,Post b){
            this.p=p;this.level=p.serverLevel();this.a=a;this.b=b;
            end=Melee.now(p)+600;area=new AABB(a.at,b.at).inflate(3.2);
        }
        void hide(ServerPlayer viewer){
            // Expire the visual outside tracking range. A cut made while the
            // observer is away must never leave a phantom wire on their return.
            if(viewers.remove(viewer)&&viewer.level()==level&&!viewer.isRemoved())
                new BowSignal(BowSignal.STRING,a.arrow.getId(),WIRE,0,a.at,Vec3.ZERO).to(viewer);
        }
        void show(){
            for(var viewer:level.players()){
                if(viewer.distanceToSqr(a.at)>64*64){hide(viewer);continue;}
                if(viewers.add(viewer))
                    new BowSignal(BowSignal.STRING,a.arrow.getId(),WIRE,(int)(end-Melee.now(p)),a.at,b.at.subtract(a.at)).to(viewer);
            }
        }
        void breakAt(boolean caught){breakAt(caught,.5);}
        void breakAt(boolean caught,double f){
            for(var viewer:level.players())if(viewer.distanceToSqr(a.at)>=64*64)hide(viewer);
            viewers.clear();
            BowSignal.fx(level,caught?BowSignal.CAUGHT:BowSignal.CUT,a.arrow.getId(),WIRE,(int)(10000*Math.clamp(f,.005,.995)),a.at,b.at.subtract(a.at));
            level.playSound(null,BlockPos.containing(a.at.lerp(b.at,.5)),SoundEvents.TRIPWIRE_DETACH,SoundSource.BLOCKS,.74f,caught?.75f:1.35f);
        }
        boolean intersects(LivingEntity x){
            var box=x.getBoundingBox().inflate(.03125);
            if(box.contains(a.at)||box.contains(b.at)||box.clip(a.at,b.at).isPresent())return true;
            Vec3 delta=x.position().subtract(x.xo,x.yo,x.zo);
            double distance=delta.length();
            if(distance<.22||distance>6)return false;
            // Relative sweep catches a dash across the cord without expanding the
            // entire diagonal swept AABB into a false rectangular trip zone.
            int slices=(int)Math.ceil(distance/Math.max(.12,x.getBbWidth()*.48));
            for(int i=1;i<=slices;i++){
                var test=box.move(delta.scale(-(double)i/slices));
                if(test.contains(a.at)||test.contains(b.at)||test.clip(a.at,b.at).isPresent())return true;
            }
            return false;
        }
        boolean tick(){
            if(!Defense.valid(p)||p.level()!=level||Melee.now(p)>=end||!supported(level,a)||!supported(level,b)
                ||!clear(p,a.at,b.at)){breakAt(false);return false;}
            if((end-Melee.now(p))%10==0)show();
            for(var viewer:level.players()){
                if(viewer.isSpectator()||!viewer.swinging||viewer.swingTime!=1||viewer.swingingArm==null||!tool(viewer.getItemInHand(viewer.swingingArm)))continue;
                if(canCut(viewer)){breakAt(false);return false;}
            }
            for(var x:level.getEntitiesOfClass(LivingEntity.class,area,v->DefenseTargets.enemy(p,v))){
                if(!intersects(x))continue;
                var speed=x.getAttribute(Attributes.MOVEMENT_SPEED);if(speed==null)continue;
                speed.addOrUpdateTransientModifier(new AttributeModifier(SNARE,-.60,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                slowed.put(x,new Hold(p,Melee.now(p)+40,x.position(),null));
                Vec3 span=b.at.subtract(a.at);
                breakAt(true,x.getBoundingBox().getCenter().subtract(a.at).dot(span)/span.lengthSqr());return false;
            }
            return true;
        }
        boolean canCut(ServerPlayer cutter){
            if(cutter.level()!=level||!area.inflate(2).contains(cutter.getEyePosition()))return false;
            Vec3 start=cutter.getEyePosition(),look=cutter.getLookAngle(),ab=b.at.subtract(a.at),offset=a.at.subtract(start);
            double along=look.dot(ab),d=ab.lengthSqr()-along*along;
            double u=d<1.e-6?0:Math.clamp((along*look.dot(offset)-ab.dot(offset))/d,0,1);
            Vec3 point=a.at.add(ab.scale(u));double len=point.subtract(start).dot(look);
            return len>=0&&len<=cutter.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE)+.18
                &&start.add(look.scale(len)).distanceToSqr(point)<.0484&&clear(cutter,start,point);
        }
    }
    static boolean tool(ItemStack s){return s.is(Items.SHEARS)||s.getItem() instanceof SwordItem;}
    @SubscribeEvent public static void shear(PlayerInteractEvent.RightClickItem e){
        if(wires.isEmpty()||!e.getItemStack().is(Items.SHEARS)||!(e.getEntity() instanceof ServerPlayer p)||p.isSpectator())return;
        for(var it=wires.iterator();it.hasNext();){
            var wire=it.next();if(!wire.canCut(p))continue;
            it.remove();wire.breakAt(false);e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);return;
        }
    }
    static boolean clear(ServerPlayer p,Vec3 a,Vec3 b){
        return p.level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS;
    }
    static boolean supported(ServerLevel l,Post post){
        var a=post.arrow;
        return post.face.getAxis().isHorizontal()&&l==a.level()&&!a.isRemoved()&&l.hasChunkAt(post.block)
                &&l.getBlockState(post.block).isFaceSturdy(l,post.block,post.face)
                &&a.position().distanceToSqr(post.at)<.36;
    }
    static void drop(ServerPlayer p,Post first){
        new BowSignal(BowSignal.CUT,first.arrow.getId(),WIRE,1,first.at,Vec3.ZERO).to(p);
    }
    static void wall(ServerPlayer p,Archery.State s,AbstractArrow arrow,BlockHitResult block){
        var face=block.getDirection();var pos=block.getBlockPos().immutable();
        Vec3 at=block.getLocation().add(Vec3.atLowerCornerOf(face.getNormal()).scale(.095));
        if(!face.getAxis().isHorizontal()||!p.level().getBlockState(pos).isFaceSturdy(p.level(),pos,face)
                ||!Aim.permitted(p,pos)){
            Cloak.msg(p,"Нужна боковая грань прочной стены");s.clear(p);return;
        }
        var post=new Post(pos,face,at,arrow);
        if(s.first==null){
            s.first=post;s.left=1;s.expires=Melee.now(p)+300;s.sync(p);
            new BowSignal(BowSignal.FIRST,arrow.getId(),WIRE,300,at,Vec3.atLowerCornerOf(face.getNormal())).to(p);
            p.playNotifySound(SoundEvents.TRIPWIRE_ATTACH,SoundSource.BLOCKS,.6f,1.3f);
            Cloak.msg(p,"Вторая стена · до 8 блоков");return;
        }
        var first=s.first;
        double dist=first.at.distanceTo(at);Vec3 line=at.subtract(first.at).normalize();
        if(!supported(p.serverLevel(),first)||dist>.0001+8||dist<.62||!clear(p,first.at,at)
                ||line.dot(Vec3.atLowerCornerOf(first.face.getNormal()))<.2
                ||line.dot(Vec3.atLowerCornerOf(face.getNormal()))>-.2){
            s.left=1;s.sync(p);Cloak.msg(p,"Нужен свободный отрезок до 8 блоков между стенами");return;
        }
        Wire wire=new Wire(p,first,post);wires.add(wire);s.first=null;s.clear(p);wire.show();
        Defense.sound(p,SoundEvents.TRIPWIRE_CLICK_ON,.74f,1.25f);
    }
    static boolean idle(ServerPlayer p,Mob m){
        return m.isAlive()&&m.level()==p.level()&&!m.isNoAi()&&!m.isInvulnerable()
                &&!(m instanceof net.minecraft.world.item.trading.Merchant)&&!m.getTags().contains("fw_no_lure")&&!m.isVehicle()&&!m.isAggressive()&&!m.isPassenger()&&!m.isLeashed()
                &&!DefenseTargets.boss(m)&&!DefenseTargets.ambient(m)&&!(m instanceof Eidolon)
                &&!(m instanceof OwnableEntity pet&&pet.getOwner()!=null)&&!Aim.allied(p,m)
                &&DefenseTargets.focus(m)==null&&m.getTarget()==null&&!DefenseTargets.calls.containsKey(m)
                &&Awareness.alert.getOrDefault(m,0L)<=Melee.now(p)
                &&(!(m instanceof DefenseTargets.Scripted ai)||ai.frosteye$canHear(p));
    }
    static void whistle(ServerPlayer p,Vec3 at,int rank){
        if(rank<1)return;
        int radius=rank==2?14:10;
        BowSignal.fx(p.serverLevel(),BowSignal.WHISTLE,p.getId(),LURE,radius,at,Vec3.ZERO);
        p.level().playSound(null,BlockPos.containing(at),SoundEvents.NOTE_BLOCK_FLUTE.value(),SoundSource.PLAYERS,1.1f,1.55f);
        p.level().playSound(null,BlockPos.containing(at),SoundEvents.TRIPWIRE_CLICK_ON,SoundSource.PLAYERS,.57f,1.45f);
        for(var m:p.level().getEntitiesOfClass(Mob.class,new AABB(at,at).inflate(radius),m->m.distanceToSqr(at)<=radius*radius&&idle(p,m))){
            var goal=Aim.floor(p,at.add(m.position().subtract(at).multiply(1,0,1).normalize().scale(.6)),.8,4);
            if(goal==null)goal=at;
            var path=m.getNavigation().createPath(BlockPos.containing(goal),1);
            if(path!=null&&m.getNavigation().moveTo(path,1.05))calls.put(m,new Call(p,Melee.now(p)+100,goal,path));
        }
    }
    static void endCall(Mob m,Call c){
        if(m.getNavigation().getPath()==c.path)m.getNavigation().stop();
    }
    static void tickCalls(){
        for(var it=calls.entrySet().iterator();it.hasNext();){
            var pair=it.next();var m=pair.getKey();var c=pair.getValue();var p=c.archer;
            if(!idle(p,m)||!p.isAlive()||Melee.now(p)>=c.end||m.distanceToSqr(c.goal)<1.7){
                endCall(m,c);it.remove();continue;
            }
            m.getLookControl().setLookAt(c.goal.x,c.goal.y+.4,c.goal.z,25,20);
            if((c.end-Melee.now(p))%12==0&&(m.getNavigation().isDone()||m.getNavigation().getPath()!=c.path)){
                var route=m.getNavigation().createPath(BlockPos.containing(c.goal),1);
                if(route!=null&&m.getNavigation().moveTo(route,1.05))pair.setValue(new Call(p,c.end,c.goal,route));
            }
        }
    }
    static BlockHitResult wallBehind(LivingEntity x,Vec3 v){
        Vec3 axis=v.multiply(1,0,1).normalize();if(axis.lengthSqr()<.9)return null;
        double half=x.getBbWidth()*.5/Math.max(Math.abs(axis.x),Math.abs(axis.z));
        var pos=x.getBoundingBox().getCenter();
        var hit=x.level().clip(new ClipContext(pos,pos.add(axis.scale(half+1.0001)),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,x));
        if(hit.getType()==HitResult.Type.MISS||!hit.getDirection().getAxis().isHorizontal()
            ||!x.level().getBlockState(hit.getBlockPos()).isFaceSturdy(x.level(),hit.getBlockPos(),hit.getDirection()))return null;
        return hit;
    }
    static boolean validHold(LivingEntity x,Hold h){
        return h.end>Melee.now(h.archer)&&Aim.live(h.archer,x)&&h.archer.isAlive()&&!DefenseTargets.boss(x);
    }
    static void lock(LivingEntity x){
        if(x instanceof Mob m)m.getNavigation().stop();
        var v=x.getDeltaMovement();
        x.setDeltaMovement(0,Math.min(v.y,0),0);
        if(Math.abs(v.x)+Math.abs(v.z)>.002||v.y>0)x.hurtMarked=true;
    }
    static void remove(LivingEntity x,ResourceLocation id){
        var speed=x.getAttribute(Attributes.MOVEMENT_SPEED);
        if(speed!=null)speed.removeModifier(id);
        if(id.equals(NAIL)&&x.getAttribute(Attributes.JUMP_STRENGTH)!=null)x.getAttribute(Attributes.JUMP_STRENGTH).removeModifier(NAIL);
    }
    static void blood(LivingEntity x,Bleed b){
        Vec3 ground=Aim.floor(b.archer,x.position(),.45,1.1);
        if(ground==null||x.isInWaterOrBubble()||x.isInLava())return;
        Vec3 delta=x.position().subtract(b.last);
        if(delta.horizontalDistanceSqr()<.002)delta=x.getLookAngle();
        Tracker11.blood(b.archer,x,ground,b.end,delta.multiply(1,0,1));
        BowSignal.fx(b.archer.serverLevel(),BowSignal.BLOOD,x.getId(),TRAIL,(int)(b.end-Melee.now(b.archer)),ground,delta.multiply(1,0,1).normalize());
    }
    static void wound(ArrowFlight.Shot s,LivingEntity x,Vec3 velocity,Vec3 at){
        var p=s.p;long t=Melee.now(p);
        int trail=decode(s.ranks,TRAIL),pin=decode(s.ranks,PIN),push=decode(s.ranks,POINT_BLANK);
        int scent=Chapters.rankOf(p,Chapters.SCENT);
        if(trail>0||scent>0){
            var b=new Bleed(p,t+(trail>=2?200:120)+(scent==2?100:scent==1?60:0),x.position());
            tracks.put(x,b);blood(x,b);
        }
        if(DefenseTargets.boss(x)||x.isPassenger()||!DefenseTargets.enemy(p,x))return;
        if(pin>0&&Archery.until(p,PIN)<=t&&!pins.containsKey(x)){
            var wall=wallBehind(x,velocity);
            if(wall!=null&&x.getAttribute(Attributes.MOVEMENT_SPEED)!=null){
                int duration=pin==1?20:30;
                x.getAttribute(Attributes.MOVEMENT_SPEED).addOrUpdateTransientModifier(new AttributeModifier(NAIL,-1,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                var jump=x.getAttribute(Attributes.JUMP_STRENGTH);
                if(jump!=null)jump.addOrUpdateTransientModifier(new AttributeModifier(NAIL,-1,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                pins.put(x,new Hold(p,t+duration,x.position(),wall.getBlockPos()));pushes.remove(x);
                lock(x);Archery.start(p,PIN);
                BowSignal.fx(p.serverLevel(),BowSignal.PINNED,x.getId(),PIN,duration,wall.getLocation(),x.getBoundingBox().getCenter().subtract(wall.getLocation()));
                p.level().playSound(null,x.blockPosition(),SoundEvents.TRIDENT_HIT_GROUND,SoundSource.PLAYERS,.65f,.91f);return;
            }
        }
        if(push==0||pins.containsKey(x)||s.origin.distanceToSqr(at)>16||Archery.until(p,POINT_BLANK)>t||Crush.fixed(x))return;
        Vec3 axis=velocity.multiply(1,0,1).normalize();if(axis.lengthSqr()<.9)return;
        double range=push*(1-Math.clamp(x.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE),0,1));
        if(range<=.001)return;
        if(x instanceof ServerPlayer){
            x.setDeltaMovement(x.getDeltaMovement().add(axis.scale(.445*range)));x.hurtMarked=true;
        }else pushes.put(x,new Push(p,t,axis.scale(range)));
        Archery.start(p,POINT_BLANK);
        BowSignal.fx(p.serverLevel(),BowSignal.PUSH,x.getId(),POINT_BLANK,push,at,axis);
    }
    @SubscribeEvent public static void tick(ServerTickEvent.Post e){
        tickCalls();
        tracks.entrySet().removeIf(pair->{
            var b=pair.getValue();var x=pair.getKey();long remain=b.end-Melee.now(b.archer);
            if(remain<=0||!Aim.live(b.archer,x)||!b.archer.isAlive()||x.isInWaterOrBubble()||x.isInLava())return true;
            if(remain%3==0&&x.position().distanceToSqr(b.last)>.46){
                blood(x,b);pair.setValue(new Bleed(b.archer,b.end,x.position()));
            }
            return false;
        });
        pins.entrySet().removeIf(pair->{
            var h=pair.getValue();var x=pair.getKey();
            if(!validHold(x,h)||!x.level().hasChunkAt(h.block)||
               x.level().getBlockState(h.block).getCollisionShape(x.level(),h.block).isEmpty()
               ||x.position().distanceToSqr(h.at)>4){
                remove(x,NAIL);return true;
            }
            lock(x);return false;
        });
        slowed.entrySet().removeIf(pair->{
            if(validHold(pair.getKey(),pair.getValue()))return false;
            remove(pair.getKey(),SNARE);return true;
        });
        pushes.entrySet().removeIf(pair->{
            var q=pair.getValue();var x=pair.getKey();long age=Melee.now(q.archer)-q.start;
            if(age>=6||!Aim.live(q.archer,x)||DefenseTargets.boss(x)||pins.containsKey(x))return true;
            double a=1-age/6.,b=a-1/6.;
            Vec3 step=q.motion.scale(a*a*a-b*b*b),before=x.position();
            x.move(MoverType.SELF,step);
            return x.position().subtract(before).dot(step)<step.lengthSqr()*.45;
        });
        wires.removeIf(wire->!wire.tick());
    }
    static void forget(ServerPlayer p){
        wires.removeIf(w->{if(w.p!=p){w.viewers.remove(p);return false;}w.breakAt(false);return true;});
        calls.entrySet().removeIf(pair->{if(pair.getValue().archer!=p)return false;endCall(pair.getKey(),pair.getValue());return true;});
        tracks.entrySet().removeIf(pair->pair.getValue().archer==p);
        pushes.entrySet().removeIf(pair->pair.getValue().archer==p||pair.getKey()==p);
        pins.entrySet().removeIf(pair->{if(pair.getValue().archer!=p&&pair.getKey()!=p)return false;remove(pair.getKey(),NAIL);return true;});
        slowed.entrySet().removeIf(pair->{if(pair.getValue().archer!=p&&pair.getKey()!=p)return false;remove(pair.getKey(),SNARE);return true;});
    }
    static void reset(){tracks.clear();pins.clear();slowed.clear();pushes.clear();calls.clear();wires.clear();}
}
