package frostbases.client;

import com.mojang.blaze3d.vertex.*;
import frostbases.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import static frostbases.PowerType.*;

/** Short-lived chalk on the intended footprint. Only ordinary depth-tested
 * lines over already visible hardware, never a query about a concealed wall. */
final class WorkSketch {
    private static PowerKit.Fitting last;
    private static long first;
    private static final Direction[] SIDES=Direction.values();

    static void draw(Minecraft mc,RenderLevelStageEvent evt,MultiBufferSource.BufferSource ink){
        var player=mc.player;
        var hand=player.getMainHandItem();
        if(!(hand.getItem() instanceof PowerKit) || !(mc.hitResult instanceof BlockHitResult hit)
                || hit.getType()!=HitResult.Type.BLOCK){last=null;return;}
        var kit=PowerKit.fitting(new BlockPlaceContext(player,InteractionHand.MAIN_HAND,hand,hit));
        if(kit==null){last=null;return;}
        long tick=mc.level.getGameTime();
        if(!kit.equals(last) || tick<first){first=tick;last=kit;}
        var type=kit.type();
        boolean wire=type==CABLE || type==METER || type==LAMP;
        var target=ControlFace.root(mc.level,hit.getBlockPos());
        boolean contact=wire && target!=null && target.type()!=SECRET && target.type()!=CABLE;
        boolean fits=contact && target.getBlockPos().equals(hit.getBlockPos()) && target.socket(hit.getDirection()) &&
            type.socket(kit.facing(),hit.getDirection().getOpposite());
        if(type==CABLE && !contact)return;
        if(!contact && !type.station() && kit.cells().size()==1 && (type==CALL || type==LAMP))return;
        if(contact && (target.type()==HATCH || target.type()==MOTH || target.type()==NOTICES))return;
        boolean okay=kit.clear() && (!contact || fits);
        var pose=evt.getPoseStack();
        var eye=evt.getCamera().getPosition();
        var buf=ink.getBuffer(RenderType.lines());
        pose.pushPose();
        pose.translate(-eye.x,-eye.y,-eye.z);
        var root=kit.cells().getFirst();
        if(!wire || !contact){
            for(var cell:kit.cells()) {
                var outline=new AABB(cell).deflate(.046);
                if(type==SNARE)outline=outline.contract(0,.78,0);
                box(pose,buf,outline,okay,.52f);
            }
            if(type!=SNARE) {
                var center=Vec3.atCenterOf(root);
                var dir=Vec3.atLowerCornerOf(kit.facing().getNormal());
                var side=Vec3.atLowerCornerOf((kit.facing().getAxis().isVertical()?Direction.EAST:kit.facing().getClockWise()).getNormal());
                // Arrow points out of the working side, not at the supply side.
                double len=type==BEAM || type.camera() || type==SLUICE || type==DIFFUSER || type==SENTRY || type==WATCH?1.26:.73;
                var end=center.add(dir.scale(len));
                var v=end.subtract(dir.scale(.21));
                stroke(pose,buf,center.add(dir.scale(.24)),end);
                stroke(pose,buf,end,v.add(side.scale(.115)));
                stroke(pose,buf,end,v.add(side.scale(-.115)));
            }
        }
        // A wrong face remains marked even when the real sockets are on the far side.
        if(contact) {
            for(var side:SIDES)if(target.socket(side))port(pose,buf,target.getBlockPos(),side,true);
            if(!fits)port(pose,buf,hit.getBlockPos(),hit.getDirection(),false);
        } else if(type!=CABLE) {
            for(var side:SIDES)if(type.socket(kit.facing(),side))port(pose,buf,root,side,true);
        }
        pose.popPose();
        ink.endBatch();
        if(tick-first<5 || tick-first>64)return;
        Component line;
        if(!kit.clear())line=kit.cells().size()>1?Component.translatable("power.frostbases.space."+type.id()):
            Component.literal("Освободи сухое место");
        else if(contact && !fits)line=Component.translatable("power.frostbases.port."+target.type().id());
        else if(contact)line=Component.literal("Гнездо подходит");
        else if(type==BEAM)line=Component.literal("Направь луч на аметист");
        else if(type==TRIP)line=Component.literal("Язычок должен смотреть на дверь");
        else if(type==SLUICE)line=Component.literal("У пола · вентиль внутрь сухой комнаты");
        else if(type==DIFFUSER)line=Component.literal("Здесь пройдёт облако · берегись сам");
        else if(type==SENTRY || type==WATCH || type.camera())line=Component.literal("Стрелка показывает направление обзора");
        else if(type==SNARE)line=Component.literal("На пол поперёк прохода · затем нить");
        else if(type==MOTH || type==NOTICES)return;
        else line=Component.translatable("power.frostbases.port."+type.id());
        WorkshopAim.legend(mc,evt,hit.getLocation().subtract(eye),line,okay?0xffabfddd:0xffffac83);
        ink.endBatch();
    }

    private static void box(PoseStack pose,VertexConsumer buf,AABB bounds,boolean good,float a){
        LevelRenderer.renderLineBox(pose,buf,bounds,good?.46f:1,good?.97f:.33f,good?.87f:.21f,a);
    }
    private static void port(PoseStack pose,VertexConsumer buf,BlockPos at,Direction dir,boolean good){
        var center=Vec3.atCenterOf(at).relative(dir,.524);
        box(pose,buf,AABB.ofSize(center,dir.getStepX()!=0?.047:.29,dir.getStepY()!=0?.047:.29,
            dir.getStepZ()!=0?.047:.29),good,.98f);
    }
    private static void stroke(PoseStack pose,VertexConsumer pen,Vec3 a,Vec3 b){
        var n=b.subtract(a).normalize();
        for(var p:new Vec3[]{a,b})pen.addVertex(pose.last(),(float)p.x,(float)p.y,(float)p.z)
            .setColor(0xffffd16b).setNormal(pose.last(),(float)n.x,(float)n.y,(float)n.z);
    }
}
