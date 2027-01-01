package fw.market;

import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A physical call box. The player supplies neither a location nor an itinerary.
 * Opening a sign is free to inspect; only pressing the brass button places a call. */
final class Dispatch {
    private Dispatch(){}
    private static BlockPos bell(Parking.Site site){return site.at(4,4).above();}
    private static boolean handle(Parking.Site s,BlockPos p,BlockState b){
        var ring=bell(s);
        if(b.is(Blocks.BELL))return p.equals(ring);
        if(b.is(Blocks.SMOOTH_STONE))return p.equals(ring.below());
        return b.is(Blocks.SPRUCE_WALL_SIGN)&&(p.equals(ring.above())||p.equals(s.at(6,4).above(2))||
            p.equals(s.at(3,0).above(3))||p.equals(s.at(8,0).above()));
    }
    static boolean protectedStop(BlockPos pos){
        if(!Journey.linked())return false;
        for(int i=0;i<=RoadLine.LAST;i++){
            var s=Journey.bay(i);
            int dx=pos.getX()-s.pos().getX(),dz=pos.getZ()-s.pos().getZ(),dy=pos.getY()-s.pos().getY();
            if(Math.abs(dx)>8||Math.abs(dz)>8||dy< -2||dy>6)continue;
            int side=switch(s.turn()){case 1->-dz;case 2->-dx;case 3->dz;default->dx;};
            int rear=switch(s.turn()){case 1->dx;case 2->-dz;case 3->-dx;default->dz;};
            // Leave all the open road outside the parking bay buildable.
            if(side>=-2&&side<=2&&rear>=-3&&rear<=4&&dy<=2||
                side>=3&&side<=8&&rear>=-4&&rear<=4)return true;
        }
        return false;
    }
    private static boolean allowed(ServerPlayer p,int n,Parking.Site s,BlockPos hit){
        var w=p.serverLevel();
        if(!Market.ready(p)||p.isPassenger()||p.isSleeping()||p.isSpectator()||
            !s.equals(Journey.bay(n))||SiteBook.current==null||w!=SiteBook.current.level||
            p.containerMenu!=p.inventoryMenu||!p.containerMenu.getCarried().isEmpty()||
            !hit.closerToCenterThan(p.getEyePosition(),4.95)||!w.getBlockState(bell(s)).is(Blocks.BELL))return false;
        var state=w.getBlockState(hit);
        if(!handle(s,hit,state))return false;
        var shape=state.getShape(w,hit);
        if(shape.isEmpty())return false;
        var center=shape.bounds().getCenter().add(Vec3.atLowerCornerOf(hit));
        var ray=w.clip(new ClipContext(p.getEyePosition(),center,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        return ray.getType()==HitResult.Type.BLOCK&&handle(s,ray.getBlockPos(),w.getBlockState(ray.getBlockPos()));
    }
    static boolean click(ServerPlayer p,BlockPos pos){
        var w=p.serverLevel();
        if(!Journey.linked()||SiteBook.current==null||w!=SiteBook.current.level)return false;
        var state=w.getBlockState(pos);
        if(!state.is(Blocks.BELL)&&!state.is(Blocks.SMOOTH_STONE)&&!state.is(Blocks.SPRUCE_WALL_SIGN))return false;
        for(int i=0;i<=RoadLine.LAST;i++){
            int n=i;
            var s=Journey.bay(n);
            if(!handle(s,pos,state))continue;
            if(!Page.busy(p))Page.open(p,()->allowed(p,n,s,pos),false,
                ()->show(p,n));
            return true;
        }
        return false;
    }
    private static boolean permitted(ServerPlayer p){
        return MarketEvents.service(p,"foma.route.ride")&&!Dispute.suspended(p)&&
            (Foma.live==null||!Foma.live.life.restricted(p));
    }
    private static JsonObject status(ServerPlayer p,int n,boolean push){
        boolean permitted=permitted(p);
        var call=Journey.request(p.serverLevel(),n,push&&permitted);
        var data=new JsonObject();
        data.addProperty("stop",n);
        data.addProperty("allowed",permitted);
        data.addProperty("waiting",call.waiting());
        data.addProperty("here",call.here());
        data.addProperty("closing",call.boarding());
        data.addProperty("trade",call.trade());
        data.addProperty("riders",call.riders());
        data.addProperty("delay",call.delay());
        data.addProperty("danger",call.danger());
        data.addProperty("seats",call.here()||call.boarding()?call.seats():-1);
        // No remote location, occupancy count, passenger names or next stop.
        data.addProperty("next",call.here()||call.boarding()?call.next():-1);
        data.addProperty("seconds",call.seconds());
        data.addProperty("snow",Life.atFront(p.serverLevel(),p.position()));
        return data;
    }
    private static void show(ServerPlayer p,int n){
        String section=RoadLine.IDS.get(Math.min(n,RoadLine.LAST-1));
        Page.locate(p,section);
        var page=new Page(section,RoadLine.NAMES.get(n),"Вызов Фомы");
        page.skin("dispatch");
        var form=page.form();
        status(p,n,false).entrySet().forEach(e->form.add(e.getKey(),e.getValue()));
        page.pulse(()->status(p,n,false));
        page.primary(93,187,214,24,"Вызвать сюда",()->{
            var info=Journey.request(p.serverLevel(),n,false);
            if(info==null||!permitted(p)||info.waiting()||(info.here()||info.boarding())&&info.seats()>0){
                Page.close(p);return;
            }
            page.refresh(status(p,n,true));
        });
        page.show(p);
    }
    static void answered(ServerLevel w,int n){
        var b=bell(Journey.bay(n));
        w.playSound(null,b,SoundEvents.BELL_BLOCK,SoundSource.BLOCKS,.58f,1.18f);
        w.playSound(null,b,SoundEvents.LEVER_CLICK,SoundSource.BLOCKS,.48f,.78f);
    }
    static void docked(ServerLevel w,int n){
        var b=bell(Journey.bay(n));
        if(w.hasChunkAt(b))w.playSound(null,b,SoundEvents.NOTE_BLOCK_CHIME.value(),SoundSource.BLOCKS,.83f,1.33f);
    }
}
