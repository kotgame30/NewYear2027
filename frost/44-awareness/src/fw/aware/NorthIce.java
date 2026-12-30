package fw.aware;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import static fw.aware.Chapters.*;

@EventBusSubscriber(modid="frosteye")
final class NorthIce {
    static final Vec3 Y=new Vec3(0,1,0);
    static boolean powder(ServerPlayer p,Vec3 at,Vec3 n){
        if(!p.isShiftKeyDown()||!has(p,POWDER)||p.isInWaterOrBubble()||!p.onGround())return false;
        Vec3 tangent=n.cross(Y);
        for(int i=-1;i<=1;i++){
            var point=at.add(tangent.scale(i));var b=BlockPos.containing(point.add(0,-.1,0));
            var state=p.level().getBlockState(b);
            if(!Aim.permitted(p,b)||!Aim.permitted(p,b.above())||!Aim.dry(p,point,.8,.2)||
                !(state.is(BlockTags.DIRT)||state.is(BlockTags.BASE_STONE_OVERWORLD)||state.is(Blocks.STONE)))return false;
        }
        return true;
    }
    static boolean spanValid(Magic m,Aim a){
        if(a.water!=null)return !m.p.isInWaterOrBubble()&&!a.water.isEmpty()&&a.water.equals(IceSpan.route(m.p));
        return a.at!=null&&Aim.permitted(m.p,BlockPos.containing(a.at))&&
            Melee.clear(m.p,m.p.getEyePosition(),a.at.add(0,.15,0))&&(Fields.snow(m.p,a.at)||a.powder&&powder(m.p,a.at,a.face));
    }
    static final class State{
        Fields.Field field;
        Vec3 point,normal;
        Fields.Wall crest;
        long shatter,rise;
        boolean lamp;
    }
    static final Map<ServerPlayer,State> records=new IdentityHashMap<>();
    static State state(ServerPlayer p){return records.computeIfAbsent(p,k->new State());}
    static void launch(Magic m,Aim a){
        var s=state(m.p);s.lamp=false;
        if(a.water!=null){IceSpan.create(m,a.water);Omen.pulse(m.p,154,1,a.at);return;}
        m.field=new Fields.Field(m,a);
        if(a.powder)ChapterFX.send(m.p,POWDER,ChapterFX.PLACE,null,160,1,a.at,a.at.add(a.face));
    }
    @SubscribeEvent public static void lamp(PlayerInteractEvent.RightClickBlock e){
        if(!(e.getEntity() instanceof ServerPlayer p)||e.getHand()!=InteractionHand.MAIN_HAND||!e.getItemStack().isEmpty()
            ||!has(p,LANTERN)||!Mastery.free(p))return;
        var m=Magic.active.get(p);if(m==null||m.bridge.isEmpty())return;
        var first=m.bridge.getFirst();
        if(first.isRemoved()||first.remaining()<1||first.distanceToSqr(p)>20)return;
        var eye=p.getEyePosition();
        var point=first.getBoundingBox().inflate(.06).clip(eye,eye.add(p.getLookAngle().scale(5)));
        if(point.isEmpty()||!Melee.clear(p,eye,point.get()))return;
        light(m);
        e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
    }
    // A non-pickable ice span usually produces a use-in-air packet over deep water.
    @SubscribeEvent public static void empty(PlayerInteractEvent.RightClickEmpty e){
        if(!e.getLevel().isClientSide()||e.getHand()!=InteractionHand.MAIN_HAND||!e.getItemStack().isEmpty())return;
        var p=e.getEntity();var eye=p.getEyePosition();
        for(var s:e.getLevel().getEntitiesOfClass(IceSpan.class,p.getBoundingBox().inflate(5)))
            if(s.getBoundingBox().inflate(.06).clip(eye,eye.add(p.getLookAngle().scale(5))).isPresent()){
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Loadout.Request(-4,LANTERN,0,0));break;
            }
    }
    static void light(Magic m){
        var p=m.p;
        if(!has(p,LANTERN)||!Mastery.free(p)||m.bridge.isEmpty()||state(p).lamp||!p.getMainHandItem().isEmpty())return;
        var first=m.bridge.getFirst();var eye=p.getEyePosition();
        var point=first.getBoundingBox().inflate(.06).clip(eye,eye.add(p.getLookAngle().scale(5)));
        if(first.isRemoved()||first.remaining()<1||first.distanceToSqr(p)>20||point.isEmpty()||!Melee.clear(p,eye,point.get()))return;
        if(m.mana()<6){Cloak.msg(p,"Нужно 6 маны");return;}
        state(p).lamp=true;m.spend(6);
        for(var span:m.bridge)span.getEntityData().set(IceSpan.UNTIL,span.getEntityData().get(IceSpan.UNTIL)+120);
        var x=m.bridge.getLast();Mastery.sound(p,LANTERN);
        ChapterFX.send(p,LANTERN,ChapterFX.LIGHT,x,x.remaining(),0,x.position().add(0,.34,0),x.position().add(Y));
    }
    static boolean room(ServerPlayer p,Vec3 centre,Vec3 normal){
        Vec3 side=normal.cross(Y);
        for(int i=-1;i<=1;i++){
            Vec3 v=centre.add(side.scale(i));
            var floor=Aim.floor(p,v,.55,.55);
            if(floor==null||Math.abs(floor.y-v.y)>.26||!Aim.dry(p,floor,.82,2.25)||!Aim.permitted(p,BlockPos.containing(v))||
                Aim.door(p,v)||!p.level().getEntitiesOfClass(LivingEntity.class,new AABB(v.add(-.45,0,-.45),v.add(.45,2.32,.45)),x->x.isAlive()&&!x.isSpectator()).isEmpty())return false;
        }
        return true;
    }
    static boolean cast(Magic m,int id){
        var p=m.p;var s=state(p);
        if(id==SPLINTER){
            if(m.field==null||m.field.end<=m.now()||s.shatter!=0)return Mastery.reject(p,"Нужно собственное ледяное поле");
            s.field=m.field;s.shatter=m.now()+12;m.field=null;s.field.clear(m);Omen.stop(p,null,154);
            ChapterFX.at(p,POWDER,ChapterFX.END,s.field.at,1,0);
            ChapterFX.send(p,id,ChapterFX.BUILD,null,12,0,s.field.at,s.field.at.add(s.field.n));return true;
        }
        var ray=p.pick(7,1,false);
        if(!(ray instanceof BlockHitResult bh)||bh.getType()!=HitResult.Type.BLOCK||bh.getDirection()!=Direction.UP)return Mastery.reject(p,"Наведитесь на землю у края поля или переправы");
        Vec3 at=bh.getLocation().add(0,.01,0),normal=Steel.face(p);
        boolean edge=m.field!=null&&at.distanceToSqr(m.field.at)>=.3&&at.distanceToSqr(m.field.at)<5;
        if(!edge&&!m.bridge.isEmpty())edge=at.distanceToSqr(m.bridge.getFirst().position())<6||at.distanceToSqr(m.bridge.getLast().position())<6;
        if(!edge||!room(p,at,normal))return Mastery.reject(p,"Освободите три блока на краю поля или на берегу");
        s.rise=m.now()+16;s.point=at;s.normal=normal;
        ChapterFX.send(p,CITADEL,ChapterFX.BUILD,null,16,0,at,at.add(normal));return true;
    }
    static void tick(Magic m,long t){
        ServerPlayer p=m.p;var s=records.get(p);if(s==null)return;
        if(s.shatter>0&&t>=s.shatter){
            var field=s.field;s.shatter=0;s.field=null;
            ChapterFX.send(p,SPLINTER,ChapterFX.BREAK,null,16,3,field.at,field.at.add(field.n));
            int n=0;
            for(var x:Aim.around(p,field.at,2.35,24,null))if(field.inside(x)&&Runes.damage(m,x,154,3)>0){
                ChapterFX.hit(p,SPLINTER,x);if(++n==4)break;
            }
        }
        if(s.rise>0&&t>=s.rise){
            s.rise=0;
            if(room(p,s.point,s.normal)){
                s.crest=new Fields.Wall(m,s.point,s.normal);
                ChapterFX.send(p,CITADEL,ChapterFX.PLACE,null,100,0,s.point,s.point.add(s.normal));
            }else Cloak.msg(p,"Место занято · гребень не вырос");
        }
        if(s.crest!=null&&s.crest.end<=t)s.crest=null;
    }
}
