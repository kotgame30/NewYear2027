package fw.aware;

import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.event.common.GunDrawEvent;
import com.tacz.guns.api.event.common.GunFirePostEvent;
import com.tacz.guns.api.event.common.GunReloadEvent;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.event.level.LevelEvent;
import static northatlas.FirearmSkills.*;

/** Tiny brass and ice sight marks; these only report the local player's state.
 * All ballistics, costs, contacts and movement envelopes are set on the server. */
@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class FirearmView {
    private FirearmView(){}
    private record Tempo(double until,float scale){}
    private static final java.util.WeakHashMap<net.minecraft.world.entity.LivingEntity,Tempo> remote=new java.util.WeakHashMap<>();
    static int ranks,flags,drawRank;
    static int reloadRounds;
    static ResourceLocation reloadModel;
    static double feed=-100;
    static double focus=-100,ready=-100,planted=-100,salvo=-100,volleySpan,empty=-100,draw=-100;
    static double flash=-100,contact=-100,loaded=-100,collected=-100,lastRound=-100;
    static int flashColor;
    static ResourceLocation drawModel;
    static final int GOLD=0xffbd56,ICE=0x9fe5ff,WHITE=0xfff0cc,COPPER=0xf48e52;
    static int rank(int id){return decode(ranks,id);}
    static double now(){return SteelHud.clock();}
    static LocalPlayer player(){return Minecraft.getInstance().player;}
    static ItemStack held(){var p=player();return p==null?ItemStack.EMPTY:p.getMainHandItem();}
    static boolean has(int bit){return (flags&bit)!=0;}
    static boolean holding(){return ranks!=0&&Firearms.model(held())!=null;}
    static void clear(){
        ranks=flags=drawRank=0;drawModel=reloadModel=null;feed=-100;focus=ready=planted=salvo=empty=draw=flash=contact=loaded=collected=lastRound=-100;
        RefitPreview.clear();
    }
    @SubscribeEvent public static void leave(LevelEvent.Unload e){if(e.getLevel().isClientSide()){clear();remote.clear();}}
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){clear();}
    static void receive(Firearms.Signal msg){
        var mc=Minecraft.getInstance();var p=mc.player;if(p==null||mc.level==null)return;
        double t=now();
        switch(msg.kind()){
            case Firearms.STATUS -> {
                if(msg.a()==0){clear();return;}
                ranks=msg.a();
                int rising=msg.b()&~flags;flags=msg.b();
                if((rising&Firearms.READY_STANCE)!=0)planted=t;
                if((rising&Firearms.FOCUSING)!=0)focus=t;
                if((rising&Firearms.READY_RANGE)!=0){
                    ready=t;
                    p.playSound(SoundEvents.TRIPWIRE_CLICK_ON,.17f,1.58f);
                }
            }
            case Firearms.SALVO -> {salvo=t;volleySpan=msg.a();}
            case Firearms.RELOAD_CUE -> {
                if(mc.level.getEntity(msg.a()) instanceof net.minecraft.world.entity.LivingEntity who&&who!=p)
                    remote.put(who,new Tempo(t+6,Firearms.reloadFactor(Math.clamp(msg.b(),0,3))));
            }
            case Firearms.EMPTY -> empty=t;
            case Firearms.SWAP_DRAW -> {
                if(drawModel==null||t-draw>9)draw=t;
                empty=-100;drawRank=msg.a();drawModel=Firearms.model(held());
            }
            case Firearms.DISTANT,Firearms.STOP -> {
                flash=t;flashColor=msg.kind()==Firearms.DISTANT?ICE:COPPER;
            }
            case Firearms.LOOT -> collected=t;
            case Firearms.IMPACT -> {
                contact=t;
                var x=mc.level.getEntity(msg.a());
                if(x==null||x.isInvisibleTo(p)||!p.hasLineOfSight(x)||p.distanceToSqr(x)>64*64)return;
                for(int i=0;i<12;i++){
                    double a=Math.PI*i/6,dx=Math.sin(a),dz=Math.cos(a),r=x.getBbWidth()*.52;
                    var spark=mc.particleEngine.createParticle(ParticleTypes.CRIT,x.getX()+dx*r,x.getY()+.14,x.getZ()+dz*r,0,.03,0);
                    if(spark!=null){
                        spark.setColor(1f,.68f,.27f);spark.setLifetime(5+i%4);spark.setParticleSpeed(dx*.055,.034+.025*(i%3),dz*.055);
                    }
                }
            }
        }
    }
    @SubscribeEvent public static void fire(GunFirePostEvent e){
        if(!e.getLogicalSide().isClient()||e.getShooter()!=player()||!holding())return;
        lastRound=now();
    }
    public static float reloadScale(net.minecraft.world.entity.LivingEntity entity){
        if(entity==player())return duration("reload");
        Tempo tempo=remote.get(entity);
        return (tempo!=null&&tempo.until>=now()?tempo.scale:1f)*ChapterView.feed(entity);
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.HIGH)
    public static void beforeReload(GunReloadEvent e){
        if(!e.getLogicalSide().isClient()||reloadScale(e.getEntity())>=1)return;
        GunPlayback.start(e);
    }
    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void startReload(GunReloadEvent e){
        if(!e.getLogicalSide().isClient())return;
        float scale=reloadScale(e.getEntity());
        GunPlayback.finish(e,scale);
        if(e.getEntity()==player()&&scale<1){
            loaded=now();reloadModel=Firearms.model(held());reloadRounds=Firearms.rounds(held());
        }
    }
    @SubscribeEvent public static void finishReload(com.tacz.guns.api.event.common.GunFinishReloadEvent e){
        if(e.getLogicalSide().isClient())GunPlayback.end(e);
    }
    @SubscribeEvent public static void ammo(ClientTickEvent.Post e){
        if(reloadModel==null)return;
        var stack=held();
        if(!reloadModel.equals(Firearms.model(stack))||now()-loaded>200){
            reloadModel=null;return;
        }
        int count=Firearms.rounds(stack);
        // Follow actual cartridge transfers, including single-shell loading
        // and cancellation. Never animate a round solely because R was pressed.
        if(count>reloadRounds)feed=now();
        if(count<reloadRounds)reloadModel=null;
        reloadRounds=count;
    }
    @SubscribeEvent public static void startDraw(GunDrawEvent e){
        if(!e.getLogicalSide().isClient()||e.getEntity()!=player())return;
        drawRank=0;drawModel=reloadModel=null;feed=-100;
        if(rank(SWAP)>0&&now()-empty<40&&Firearms.rounds(e.getCurrentGunItem())>0){
            draw=now();drawRank=rank(SWAP);drawModel=Firearms.model(e.getCurrentGunItem());
        }
        empty=-100;
    }
    public static float aimTime(float base){return holding()?base*Firearms.aimFactor(rank(AIM)):base;}
    public static float kick(float original,boolean vertical){
        ItemStack stack=held();var gun=Firearms.model(stack);
        if(gun==null)return original;
        float multiplier=has(Firearms.VOLLEY_LIVE)?.70f:vertical&&ChapterView.live(Chapters.ADVANCE)?.80f:1f;
        if(vertical&&Firearms.LONG.contains(gun.getPath())&&rank(FEEL)>0){
            var operator=IClientPlayerGunOperator.fromLocalPlayer(player());
            if(operator.getClientAimingProgress(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false))>=.99f)
                multiplier*=rank(FEEL)==2?.85f:.90f;
        }
        if(!vertical&&Gear11.tuned(stack)&&IClientPlayerGunOperator.fromLocalPlayer(player()).getClientAimingProgress(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false))>=.99f)multiplier*=.88f;
        if(!vertical&&rank(FIT)>0&&Firearms.fitted(stack))multiplier*=1f-.10f*rank(FIT);
        return original*multiplier*AuroraArms.kick(stack);
    }
    public static float duration(String name){
        if(name==null)return 1f;
        if(name.startsWith("reload")&&NorthArms.id(held())==2)return Firearms.reloadFactor(rank(RELOAD))*ChapterView.feed(player())*SteelShot.reload(held());
        if(ranks==0)return 1f;
        if(name.startsWith("reload")&&holding())return Firearms.reloadFactor(rank(RELOAD))*ChapterView.feed(player());
        if(name.startsWith("draw")&&drawRank>0&&drawModel!=null&&now()-draw<28&&drawModel.equals(Firearms.model(held())))
            return Firearms.swapFactor(drawRank);
        return 1f;
    }
    static double sat(double x){return Math.clamp(x,0.,1.);}
    static double envelope(double age,double lift,double fade){
        if(age<0||age>=fade)return 0;
        double x=age<lift?age/lift:(fade-age)/(fade-lift);return x*x*(3-2*x);
    }
    /** A short settling arc in the TaCZ item render. Never change aim rotation. */
    public static void pose(LocalPlayer p,PoseStack pose,float partial){
        if(p!=player()||!holding())return;
        var step=StepView.steps.get(p.getId());
        double t=now(),load=envelope(t-salvo,2,9),snap=envelope(t-draw,2,7);
        float ads=IClientPlayerGunOperator.fromLocalPlayer(p).getClientAimingProgress(partial);
        float side=0,w=0;
        if(step!=null&&step.style==STEP){
            side=(float)step.dir.dot(net.minecraft.world.phys.Vec3.directionFromRotation(0,p.getYRot()-90));
            float u=(float)sat(step.age()/step.length);
            w=step.weight();
            side*=w*(float)Math.sin(u*Math.PI*1.25);
        }
        if(load+snap+w<.0001)return;
        float free=1-Math.clamp(ads,0f,1f);
        pose.translate(-side*.087*free,-(.079*w+.037*load+.024*snap)*free,(.069*w+.028*load)*free);
        pose.mulPose(Axis.ZP.rotationDegrees((float)((side*8.5+load*3.2-snap*2.7)*free)));
        pose.mulPose(Axis.XP.rotationDegrees((float)((w*4.5+load*1.8)*free)));
    }
    static int ink(int color,double opacity){return ((int)(sat(opacity)*255)<<24)|color;}
    static void line(GuiGraphics g,int x,int y,int w,int h,int color,double a){
        if(a<=.01||w<=0||h<=0)return;
        g.fill(x,y+1,x+w,y+h+1,ink(0x100f19,.73*a));
        g.fill(x,y,x+w,y+h,ink(color,a));
    }
    static void ticks(GuiGraphics g,int cx,int cy,int d,int n,int color,double a){
        for(int dir:new int[]{-1,1}){
            int x=cx+dir*d;
            line(g,x-(dir<0?n-1:0),cy,n,1,color,a);
            line(g,x,cy-1,1,3,color,a*.78);
        }
    }
    /** Put the stock counter above the life / resource bars only if they would overlap. */
    public static int lift(GuiGraphics g){
        return g.guiWidth()<442&&holding()?42:0;
    }
    public static void readout(GuiGraphics g){
        if(!holding())return;
        int r=g.guiWidth(),h=g.guiHeight()-lift(g),x=r-122,y=h-48;
        // Stepped glass with a thin brass seam. Leave a pixel between it and cooldowns.
        g.fill(x+2,y,r-5,y+1,0x97262b3e);
        g.fill(x+1,y+1,r-4,y+2,0xbc182237);
        g.fill(x,y+2,r-3,h-25,0xd913192a);
        g.fill(x+1,h-25,r-4,h-24,0xbc171e2e);
        g.fill(x+2,h-24,r-5,h-23,0xa5141826);
        g.fill(x,y+5,x+1,h-28,0xcac99555);
        double t=now(),window=t-empty,grab=envelope(t-collected,1.8,11);
        int start=x+6,base=h-27;
        double seat=envelope(t-feed,1.2,6);
        if(window>=0&&window<40){
            int span=(int)Math.ceil(37*(1-window/40));
            line(g,start,base,37,1,0x4c3a31,.8);
            line(g,start,base,span,1,COPPER,Math.min(1,(40-window)/4));
        }else if(grab>0||seat>0){
            double u=Math.max(grab,seat);
            for(int i=0;i<3;i++){
                int dx=(int)Math.round((1-u)*3*(i-1));
                line(g,start+11+6*i+dx,base,4,1,grab>0?GOLD:ICE,u);
            }
        }
    }
    @SubscribeEvent public static void hud(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();
        if(mc.options.hideGui||mc.screen!=null||mc.level==null||ranks==0||mc.getCameraEntity()!=player()||!mc.options.getCameraType().isFirstPerson())return;
        var g=event.getGuiGraphics();int x=g.guiWidth()/2,y=g.guiHeight()/2;
        double t=now(),f=envelope(t-flash,1,8),hit=envelope(t-contact,1,7);
        double grab=envelope(t-collected,1.5,10);
        if(!holding()){
            if(grab>0)cartridges(g,x+8,y+19,grab);
            return;
        }
        if(has(Firearms.FOCUSING)){
            double u=sat((t-focus)/16);
            double pull=u*u*(3-2*u);
            int d=(int)Math.round(24-11*pull);
            ticks(g,x,y,d,2,ICE,.24+.4*pull);
        }else if(has(Firearms.READY_RANGE)){
            double rise=envelope(t-ready,1.7,9);
            ticks(g,x,y,13-(int)(rise*2),4,ICE,.81+.19*rise);
            for(int dir:new int[]{-1,1})line(g,x+dir*11,y,1,1,WHITE,.76);
        }else if(has(Firearms.READY_CHECK)){
            for(int i=-1;i<=1;i+=2){
                int dx=x+i*12;
                line(g,dx,y+4,1,3,COPPER,.83);
                line(g,dx+(i==1?-2:0),y+6,3,1,COPPER,.83);
            }
        }
        if(has(Firearms.READY_STANCE)){
            int length=3+(int)(envelope(t-planted,1,6)*2);
            for(int dir:new int[]{-1,1})line(g,x+dir*6-length/2,y+11,length,1,WHITE,.72);
        }
        if(f>0){
            int d=14+(int)((t-flash)*1.65);
            ticks(g,x,y,d,4,flashColor,f);
            for(int dir:new int[]{-1,1}){
                line(g,x+dir*(d-3),y,1,1,WHITE,f);
                line(g,x+dir*(d+4),y-2,1,1,flashColor,.72*f);
            }
        }
        double seat=envelope(t-feed,1.25,5.5);
        if(seat>0){
            int h=(int)Math.round(4*seat),sy=y+(has(Firearms.VOLLEY_LIVE)?22:17);
            for(int dir:new int[]{-1,1})line(g,x+dir*(6-h)-1,sy,3,1,GOLD,seat);
            line(g,x,sy,1,1,WHITE,seat);
        }
        if(hit>0)for(int a=-1;a<=1;a+=2)for(int b=-1;b<=1;b+=2)for(int k=0;k<3;k++){
            int d=(int)(7+3*(1-hit))+k;line(g,x+a*d,y+b*d,1,1,WHITE,hit);
        }
        if(has(Firearms.VOLLEY_LIVE)&&volleySpan>0){
            double age=t-salvo,u=sat(age/volleySpan),alpha=sat((1-u)*10);
            int spread=(int)(8*(1-sat(age/5)));
            for(int k=0;k<3;k++){
                double amount=sat(3*(1-u)-k);int left=x-14+10*k+(k-1)*spread;
                line(g,left,y+17,8,2,0x513627,alpha*.8);
                line(g,left,y+17,(int)Math.ceil(amount*8),2,amount>.5?GOLD:COPPER,alpha);
                if(amount>0)line(g,left,y+17,(int)Math.ceil(amount*8),1,WHITE,.65*alpha);
            }
            double flare=envelope(t-lastRound,1,4);
            if(flare>0)ticks(g,x,y,20+(int)(4*flare),2,GOLD,.77*flare);
        }
    }
    static void cartridges(GuiGraphics g,int right,int base,double grab){
        double a=grab;
        for(int i=0;i<3;i++){
            int top=base-(int)(grab*(i==1?7:4));
            int left=right-14+5*i;
            line(g,left,top,3,4,GOLD,a);
            line(g,left,top+3,3,1,WHITE,.88*a);
            line(g,left+1,top-2,1,2,WHITE,a);
            line(g,left,top,1,2,WHITE,.67*a);
        }
    }
}
