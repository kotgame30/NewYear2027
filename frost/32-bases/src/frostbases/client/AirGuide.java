package frostbases.client;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import frostbases.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import static frostbases.PowerType.*;

/** Only what is visible on the local skin. No private routes, fuel or grants. */
@EventBusSubscriber(modid=FrostBases.ID,value=Dist.CLIENT)
public final class AirGuide {
    private static double since;
    private static long block=Long.MIN_VALUE;
    private static String last="";
    private AirGuide(){}
    @SubscribeEvent public static void outline(RenderHighlightEvent.Block e){
        var mc=Minecraft.getInstance();
        if(mc.level!=null && mc.player!=null && !mc.options.hideGui && mc.screen==null &&
            !(mc.player.getMainHandItem().getItem() instanceof BlockItem) &&
            mc.hitResult instanceof BlockHitResult hit && hit.getType()==HitResult.Type.BLOCK &&
            mc.level.getBlockEntity(hit.getBlockPos()) instanceof PowerNode n && n.type().air() &&
            AirControls.handle(n,hit))e.setCanceled(true);
    }
    static boolean draw(Minecraft mc,RenderLevelStageEvent e,MultiBufferSource.BufferSource ink){
        if(mc.options.hideGui || mc.isPaused() || !(mc.hitResult instanceof BlockHitResult hit) ||
            hit.getType()!=HitResult.Type.BLOCK || !(mc.level.getBlockEntity(hit.getBlockPos()) instanceof PowerNode n) ||
            !n.type().air())return false;
        var stack=mc.player.getMainHandItem();
        if(stack.getItem() instanceof BlockItem || mc.player.isShiftKeyDown() && Part.wrench(stack))return false;
        boolean hot=AirControls.handle(n,hit);
        var type=n.type();int bits=n.dial();
        String action;
        if(SabotageMenu.tool(stack) && type.sabotageable())action=hot?"Установить перемычку":"Ищи клеммы на рычаге";
        else if(Part.CUTTERS.is(stack) && (type==GRILLE || type==DUCT))
            action=hot?"Удерживай · снять скобу":"Кусачки · наведи на крепёж";
        else if(Part.TESTER.is(stack))action="Проверить тягу";
        else if(type==DUCT)action=(bits&(1<<18))!=0?"Затяни шов ключом":
            (bits>>20&7)!=0?"Утечка · поставь решётку":(bits&4)==0?"Воздух стоит":(bits&(1<<11))!=0?"Подача":"Вытяжка";
        else action=switch(AirControls.touch(type,stack,hot,mc.player.isShiftKeyDown())){
            case FILTER->"Вставить фильтр";
            case DOSE->"Загрузить порцию";
            case POTION->"Залить зелье";
            case INVALID->"Флакон не подходит";
            case GRIP->type==BLOWER?(bits&1)==0?"Включить тягу":"Остановить":
                n.getBlockState().getValue(BlockStateProperties.OPEN)?"Закрыть":"Открыть";
            case PANEL->{
                if(type==GRILLE && !hot && n.getBlockState().getValue(BlockStateProperties.OPEN))yield "Присядь и ползи вперёд";
                if(type!=BLOWER)yield "Корпус · настройки";
                if(!hot && !mc.player.isShiftKeyDown()){
                    var grip=AirControls.touch(type,stack,true,false);
                    if(grip==AirControls.Touch.INVALID)yield "Для этого бака флакон не подходит";
                    if(grip!=AirControls.Touch.PANEL && grip!=AirControls.Touch.GRIP)yield "Загрузка у боковой рукояти";
                }
                yield "Корпус · режимы и лимит";
            }
        };
        double now=mc.level.getGameTime()+e.getPartialTick().getGameTimeDeltaPartialTick(true);
        if(now<since || block!=hit.getBlockPos().asLong() || !last.equals(action)){
            block=hit.getBlockPos().asLong();last=action;since=now;
        }
        Vec3 eye=e.getCamera().getPosition();
        if(hot && !mc.options.keyUse.isDown())corners(n,hit,e.getPoseStack(),eye,ink);
        if(now-since>=5 && now-since<68 && !mc.options.keyUse.isDown()){
            var key=mc.options.keyUse.isDefault()?Component.translatable("power.frostbases.aim.rmb"):
                mc.options.keyUse.getTranslatedKeyMessage();
            var text=hot?key.copy().append(" · ").append(action):Component.literal(action);
            WorkshopAim.legend(mc,e,hit.getLocation().subtract(eye),text,hot?0xffffda8f:0xffe6f4f3);
        }
        return true;
    }
    private static void corners(PowerNode n,BlockHitResult hit,PoseStack pose,Vec3 eye,MultiBufferSource.BufferSource ink){
        boolean rim=n.type()==GRILLE || n.type()==DAMPER && hit.getDirection().getAxis()==n.front().getAxis();
        var face=rim?n.front():hit.getDirection();
        var point=n.getBlockPos().getCenter().subtract(eye);
        boolean inside=point.dot(Vec3.atLowerCornerOf(face.getNormal()))>0;
        pose.pushPose();pose.translate(point.x,point.y,point.z);
        if(face.getAxis().isVertical())pose.mulPose(Axis.XP.rotationDegrees(90*face.getStepY()));
        else pose.mulPose(Axis.YP.rotationDegrees(180-face.toYRot()));
        pose.translate(0,rim?.405:0,inside?-.393:-.516);
        float h=rim?.09f:.25f;
        var lines=ink.getBuffer(RenderType.lines());
        for(int x=-1;x<=1;x+=2)for(int y=-1;y<=1;y+=2){
            segment(pose.last(),lines,x*.25f,y*h,-.066f*x,0);
            segment(pose.last(),lines,x*.25f,y*h,0,-.053f*y);
        }
        pose.popPose();
    }
    private static void segment(PoseStack.Pose pose,VertexConsumer lines,float x,float y,float a,float b){
        lines.addVertex(pose,x,y,0).setColor(0xfff9d697).setNormal(pose,Math.signum(a),Math.signum(b),0);
        lines.addVertex(pose,x+a,y+b,0).setColor(0xfff9d697).setNormal(pose,Math.signum(a),Math.signum(b),0);
    }
}
