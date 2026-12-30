package fw.aware;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ArrowNockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import static northatlas.ArcherySkills.RAIN;

/** A visible, stationary target area. No target is acquired again after
 * release, and no damage is applied by the telegraph itself. */
@EventBusSubscriber(modid="frosteye")
final class ArrowRain {
    static final int WIND=9, FALL=8, WARN=15, DURATION=60;
    static final Map<ServerPlayer,Volley> volleys=new IdentityHashMap<>();
    private record Drop(long due,Vec3 start,Vec3 speed,int id){}
    static final class Volley {
        final ServerPlayer p;
        final ServerLevel level;
        final long start;
        final Vec3 centre;
        final int seed,duration;
        final boolean narrow,icy;
        final Vec3 run,wind;
        final Set<UUID> hit=new HashSet<>();
        final List<Drop> drops=new ArrayList<>();
        Volley(ServerPlayer p,Vec3 at){this(p,at,Vec3.ZERO);}
        Volley(ServerPlayer p,Vec3 at,Vec3 delta){
            run=delta;
            wind=run.lengthSqr()<.01&&NightGear.has(p,39)&&p.isShiftKeyDown()?Steel.face(p):null;
            narrow=wind==null&&run.lengthSqr()<.01&&p.isShiftKeyDown()&&Chapters.has(p,Chapters.NARROW);
            duration=narrow?40:DURATION;icy=narrow&&Chapters.has(p,Chapters.FROST);
            this.p=p;this.level=p.serverLevel();this.start=Melee.now(p);centre=at;seed=p.getRandom().nextInt(65536);
        }
        void plan(int wave,int lane){
            // Interleaved golden-angle spokes keep each wave legible and avoid
            // stacking a full volley on the crosshair. Centre fire is intermittent.
            int id=wave*6+lane;
            double theta=seed*.018+id*2.39996323;
            double r=lane==0?(wave%3==0?.12:1.04):Math.sqrt((lane-.70+(wave*7%10)*.084)/5.2)*4.91;
            if(narrow)r*=.6;
            Vec3 spot=centre.add(Math.cos(theta)*r,0,Math.sin(theta)*r);
            if(run.lengthSqr()>.01){
                Vec3 flank=run.normalize().cross(NorthernBow.Y);
                spot=centre.add(run.scale((id+.5)/60.)).add(flank.scale((lane-2.5)*.686+.22*Math.sin(theta)));
            }
            double x=spot.x,z=spot.z;
            if(wind!=null){
                double length=-5+(id+.5)/6.,lateral=(((lane*5+wave*3)%6)+.5)/2.-1.5;
                x=centre.x+wind.x*length+wind.z*lateral;z=centre.z+wind.z*length-wind.x*lateral;
            }
            BlockPos foot=BlockPos.containing(x,centre.y,z);
            if(!level.hasChunkAt(foot)||!level.getWorldBorder().isWithinBounds(foot))return;
            int roof=level.getHeight(Heightmap.Types.MOTION_BLOCKING,xFloor(x),xFloor(z));
            if(roof>centre.y+11.5)return;
            var top=new Vec3(x,centre.y+11.5,z);
            var ray=level.clip(new ClipContext(top,top.add(0,-16,0),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
            if(ray.getType()==HitResult.Type.MISS||ray.getDirection()!=Direction.UP)return;
            var at=ray.getLocation();
            // A high roof cancels that drop. Never retarget someone on a different floor.
            if(Math.abs(at.y-centre.y)>3.5||at.y+10.8>=level.getMaxBuildHeight())return;
            // Invert the vanilla discrete recurrence v'=0.99 v - g, pos'=pos + v.
            double drift=wind==null?1.28+.58*Math.sin(id*4.072):0;
            Vec3 from=at.add(Math.cos(theta+.8)*drift,10.8,Math.sin(theta+.8)*drift);
            double distance=0,gravity=0,multiplier=1,vy=0;
            for(int i=0;i<FALL;i++){distance+=multiplier;gravity+=vy;multiplier*=.99f;vy=vy*.99f-.05;}
            Vec3 speed=at.subtract(from).subtract(0,gravity,0).scale(1/distance);
            drops.add(new Drop(Melee.now(p)+WARN-FALL,from,speed,id));
            BowSignal.fx(level,BowSignal.SHADOW,p.getId(),RAIN,WARN,at.add(0,.026,0),speed);
        }
        boolean tick(){
            if(p.level()!=level||!Defense.valid(p))return false;
            long time=Melee.now(p)-start;
            if(time==WIND)Defense.sound(p,SoundEvents.ARROW_SHOOT,.95f,1.35f);
            if(time==WIND+5){
                if(run.lengthSqr()>.01)ChapterFX.send(p,Chapters.AURORA,ChapterFX.SKY,null,duration+WARN,2,centre,centre.add(run));
                else if(wind!=null)NightSignal.fx(p,null,39,0,duration+WARN,centre.add(wind.scale(-5)),centre.add(wind.scale(5)));
                else BowSignal.fx(level,BowSignal.WEATHER,p.getId(),RAIN,duration+WARN,centre,Vec3.ZERO);
                level.playSound(null,BlockPos.containing(centre),SoundEvents.TRIDENT_RETURN,SoundSource.PLAYERS,.83f,.68f);
            }
            int u=(int)time-WIND-5;
            // Phase the six lanes one tick apart. The three-second shower
            // stays continuous even on a client drawing only a few frames per tick.
            if(u>=0&&u<duration)for(int i=60*u/duration;i<60*(u+1)/duration;i++)plan(i/6,i%6);
            for(var it=drops.iterator();it.hasNext();){
                var d=it.next();if(d.due>Melee.now(p))continue;it.remove();
                if(!level.hasChunkAt(BlockPos.containing(d.start)))continue;
                // Plain, nonrecoverable arrows: no cloning tipped ammo, bow
                // enchantments, passives, or ordinary looting opportunities.
                var a=new Arrow(level,d.start.x,d.start.y,d.start.z,new ItemStack(Items.ARROW),null);
                a.setOwner(p);a.pickup=AbstractArrow.Pickup.DISALLOWED;a.setBaseDamage(2.4);
                a.shoot(d.speed.x,d.speed.y,d.speed.z,(float)d.speed.length(),0);
                if(level.addFreshEntity(a)){
                    var shot=new ArrowFlight.Shot(p,0,RAIN,d.start,false);shot.rain=this;
                    ArrowFlight.attach(p,shot,a,d.id);
                    if(d.id%8==0)level.playSound(null,BlockPos.containing(d.start.add(0,-6,0)),
                        SoundEvents.ARROW_SHOOT,SoundSource.PLAYERS,.58f,1.29f+.07f*((d.id/8)%4));
                }
            }
            return u<duration+WARN;
        }
    }
    static int xFloor(double v){return net.minecraft.util.Mth.floor(v);}
    // The impact check is deliberately independent of the warning. A player can
    // duck under a one-block awning while an oblique drop is already in flight.
    static boolean sheltered(LivingEntity x){
        var level=x.level();var box=x.getBoundingBox();
        Vec3 head=new Vec3(x.getX(),box.maxY-.001,x.getZ());
        if(!level.hasChunkAt(BlockPos.containing(head)))return true;
        int top=level.getHeight(Heightmap.Types.MOTION_BLOCKING,xFloor(head.x),xFloor(head.z));
        if(top<=head.y)return false;
        Vec3 sky=new Vec3(head.x,Math.min(top+.04,level.getMaxBuildHeight()),head.z);
        return level.clip(new ClipContext(head,sky,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,x)).getType()!=HitResult.Type.MISS;
    }
    static boolean raising(ServerPlayer p){
        var v=volleys.get(p);return v!=null&&Melee.now(p)-v.start<=WIND;
    }
    @SubscribeEvent public static void lock(ArrowNockEvent event){
        if(event.getEntity() instanceof ServerPlayer p&&raising(p))event.setCanceled(true);
    }
    static Vec3 target(ServerPlayer p){
        Vec3 eye=p.getEyePosition(),end=eye.add(p.getLookAngle().scale(36+3*Chapters.rankOf(p,Chapters.WATCH)));
        var block=p.level().clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        var entity=ProjectileUtil.getEntityHitResult(p,eye,block.getLocation(),new AABB(eye,block.getLocation()).inflate(1),
                x->x instanceof LivingEntity living&&Aim.enemy(p,living),eye.distanceToSqr(block.getLocation()));
        Vec3 at=entity!=null?Aim.floor(p,entity.getEntity().position(),.55,3):
            block.getType()==HitResult.Type.BLOCK&&block.getDirection()==Direction.UP?block.getLocation().add(0,.016,0):null;
        if(at==null)return null;
        double max=36+(NorthernBow.high(p,at)?3*Chapters.rankOf(p,Chapters.WATCH):0);
        return at.distanceToSqr(eye)<=(max+.5)*(max+.5)?at:null;
    }
    static boolean cast(ServerPlayer p,InteractionHand hand,ItemStack bow){
        return launch(p,hand,bow,target(p),Vec3.ZERO);
    }
    static boolean launch(ServerPlayer p,InteractionHand hand,ItemStack bow,Vec3 centre,Vec3 vector){
        Vec3 eye=p.getEyePosition();
        int max=36+(centre!=null&&NorthernBow.high(p,centre)?3*Chapters.rankOf(p,Chapters.WATCH):0);
        if(centre==null||centre.distanceToSqr(eye)>(max+.5)*(max+.5)
            ||!p.level().getWorldBorder().isWithinBounds(BlockPos.containing(centre))){
            Cloak.msg(p,"Укажите место на земле · до "+max+" блоков");return false;
        }
        if(!p.level().canSeeSky(BlockPos.containing(eye))||!Hunt.clear(p,eye,eye.add(0,9,0))){Cloak.msg(p,"Для выстрела нужно открытое небо");return false;}
        var ammo=p.getProjectile(bow);
        if(!(ammo.getItem() instanceof ArrowItem item))return false;
        if(!p.hasInfiniteMaterials()&&!item.isInfinite(ammo,bow,p))ammo.shrink(1);
        Archery.pay(p,RAIN);
        volleys.put(p,new Volley(p,centre,vector));
        SteelShot.salvo(p,bow,volleys.get(p));
        BowSignal.fx(p.serverLevel(),BowSignal.SALUTE,p.getId(),RAIN,hand.ordinal(),eye,p.getLookAngle());
        Defense.sound(p,SoundEvents.CROSSBOW_LOADING_MIDDLE.value(),.57f,1.11f);
        bow.hurtAndBreak(1,p,LivingEntity.getSlotForHand(hand));
        p.awardStat(net.minecraft.stats.Stats.ITEM_USED.get(Items.BOW));
        return true;
    }
    static void forget(ServerPlayer p){NorthernBow.stop(p);volleys.remove(p);}
    static void reset(){NorthernBow.reset();volleys.clear();}
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){NorthernBow.tick();volleys.values().removeIf(v->!v.tick());}
}
