package fw.aware;

import com.tacz.guns.api.event.common.GunReloadEvent;
import com.tacz.guns.api.event.common.GunFinishReloadEvent;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.compat.playeranimator.animation.AnimationManager;
import net.minecraft.world.entity.Pose;
import com.tacz.guns.compat.playeranimator.PlayerAnimatorCompat;
import com.tacz.guns.compat.playeranimator.animation.PlayerAnimationLayer;
import dev.kosmx.playerAnim.api.layered.*;
import dev.kosmx.playerAnim.api.layered.modifier.SpeedModifier;
import dev.kosmx.playerAnim.minecraftApi.PlayerAnimationAccess;
import net.minecraft.client.player.AbstractClientPlayer;
import java.util.WeakHashMap;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.api.entity.IGunOperator;
import dev.kosmx.playerAnim.api.TransformType;
import dev.kosmx.playerAnim.core.util.Vec3f;

/** The TaCZ animation manager owns the actor and both arms. Retime only a
 * newly created, single-use reload clip. No modifier on the locomotion layer,
 * and no persistent speed left over for the next shot, crawl or sword swing. */
final class GunPlayback {
    private static final WeakHashMap<GunReloadEvent,IAnimation> before=new WeakHashMap<>();
    private static PlayerAnimationLayer layer(net.minecraft.world.entity.LivingEntity entity){
        if(!PlayerAnimatorCompat.isInstalled()||!(entity instanceof AbstractClientPlayer p))return null;
        var data=PlayerAnimationAccess.getPlayerAssociatedData(p);
        return data.get(PlayerAnimatorCompat.ONCE_UPPER_ANIMATION) instanceof PlayerAnimationLayer l?l:null;
    }
    static void start(GunReloadEvent event){
        var layer=layer(event.getEntity());if(layer!=null)before.put(event,layer.getAnimation());
    }
    static void finish(GunReloadEvent event,float scale){
        if(!before.containsKey(event))return;
        var old=before.remove(event);var layer=layer(event.getEntity());
        if(layer==null||scale>=1||event.isCanceled())return;
        var stack=event.getGunItemStack();
        var id=Firearms.model(stack);
        if(id==null)return;
        var player=(AbstractClientPlayer)event.getEntity();
        if(old==layer.getAnimation()){
            // A short fire pose can still occupy the layer when R is pressed.
            // Transfer control only if TaCZ actually accepted this reload.
            var display=TimelessAPI.getGunDisplay(stack).orElse(null);
            if(display==null||!AnimationManager.hasPlayerAnimator3rd(display))return;
            boolean prone=!player.isSwimming()&&player.getPose()==Pose.SWIMMING;
            layer.clearAnimation();
            AnimationManager.playOnceAnimation(player,display,PlayerAnimatorCompat.ONCE_UPPER_ANIMATION,prone?"lie_reload":"reload_upper");
        }
        if(!(layer.getAnimation() instanceof KeyframeAnimationPlayer clip))return;
        float speed=1f/scale;
        // The shared TaCZ biped clip has a fixed length. Fit the actor to this
        // gun's actual tactical or empty finish time, excluding scripted feeds.
        var index=TimelessAPI.getCommonGunIndex(id).orElse(null);
        boolean prone=!player.isSwimming()&&player.getPose()==Pose.SWIMMING;
        boolean stripper=id.getPath().equals("kar98")&&Firearms.rounds(stack)==0&&
            com.tacz.guns.api.DefaultAssets.isEmptyAttachmentId(((IGun)stack.getItem()).getAttachmentId(stack,AttachmentType.SCOPE));
        if(index!=null&&scripted(id.getPath())&&!stripper&&!prone&&index.getGunData().getScriptParam()!=null){
            layer.setAnimation(new ManualFeed(player,id,scale,index.getGunData().getScriptParam()));
            return;
        }
        if(index!=null&&!scripted(id.getPath())){
            var time=index.getGunData().getReloadData().getCooldown();
            float seconds=Firearms.rounds(stack)==0?time.getEmptyTime():time.getTacticalTime();
            if(seconds>.5f)speed=Math.clamp(clip.getStopTick()/(20f*seconds*scale),.4f,2.4f);
        }
        layer.setAnimation(new ReloadClip(clip,speed));
    }
    static boolean scripted(String name){
        return name.equals("m1014")||name.equals("m870")||name.equals("kar98");
    }
    static final class ReloadClip extends ModifierLayer<IAnimation>{
        final KeyframeAnimationPlayer keys;
        ReloadClip(KeyframeAnimationPlayer clip,float rate){
            // Player Animator 2.0.4 stores constructor arguments without
            // linking them. These operations actually wire the modifier chain.
            keys=clip;setAnimation(clip);
            addModifierLast(new SpeedModifier(rate));
        }
    }
    /** The generic third-person rifle clip swaps a box magazine exactly once.
     * For the tubular magazines and scoped Kar98k, cycle the free hand instead.
     * The script provides the cadence. Only a real ammo increase gets a seat pulse.
     * No loop can insert a cartridge, extend the server timer or interrupt a shot. */
    static final class ManualFeed implements IAnimation {
        final AbstractClientPlayer owner;
        final net.minecraft.resources.ResourceLocation model;
        final float pace,intro,first,loop,contact;
        final boolean empty,rifle;
        final int capacity;
        int age,rounds,seat=-100,closing=-1;
        boolean active=true;
        static float time(java.util.Map<String,Object> params,String name,float fallback){
            return params.get(name) instanceof Number n ? n.floatValue() : fallback;
        }
        ManualFeed(AbstractClientPlayer who,net.minecraft.resources.ResourceLocation model,float factor,java.util.Map<String,Object> params){
            this.owner=who;this.model=model;pace=20*factor;
            var gun=who.getMainHandItem();
            capacity=TimelessAPI.getCommonGunIndex(model).map(index->
                com.tacz.guns.util.AttachmentDataUtils.getAmmoCountWithAttachment(gun,index.getGunData())).orElse(Integer.MAX_VALUE);
            rounds=Firearms.rounds(gun);
            empty=rounds==0;rifle=model.getPath().equals("kar98");
            boolean pair=model.getPath().equals("m1014");
            intro=time(params,empty?"intro_empty":"intro",.5f);
            first=time(params,"intro_empty_feed",intro*.58f);
            loop=Math.max(.15f,time(params,pair?"loop_2":"loop",.67f));
            contact=time(params,pair?"loop_feed_2":"loop_feed",.3f);
        }
        @Override public boolean isActive(){return active;}
        @Override public void tick(){
            if(!active)return;
            age++;
            var item=owner.getMainHandItem();
            var state=IGunOperator.fromLivingEntity(owner).getSynReloadState().getStateType();
            if(age>280||!model.equals(Firearms.model(item))||!owner.isAlive()||age>14&&!state.isReloading()){
                active=false;return;
            }
            int n=Firearms.rounds(item);
            if(n>rounds)seat=age;
            if(closing<0&&(state.isReloadFinishing()||seat>0&&((IGun)item.getItem()).getCurrentAmmoCount(item)>=capacity))closing=age;
            rounds=n;
        }
        @Override public void setupAnim(float delta){}
        static float ease(float x){x=Math.clamp(x,0f,1f);return x*x*(3-2*x);}
        @Override public Vec3f get3DTransform(String name,TransformType type,float delta,Vec3f in){
            if(!active||type!=TransformType.ROTATION)return in;
            float seconds=(age+delta)/pace;
            float lean=ease(seconds/.25f),load=seconds-intro;
            // The first round in an empty shotgun goes through the ejection
            // port. Then continue the under-barrel loop until TaCZ finishes.
            float travel;
            if(empty&&!rifle&&seconds<first)travel=first-seconds;
            else{
                float phase=(load-contact)/loop;
                travel=(float)(Math.ceil(phase)-phase)*loop;
                if(load<contact)travel=contact-load;
            }
            float reach=ease(travel/(loop*.40f))*ease((loop-travel)/(loop*.52f));
            if(closing>=0){
                float release=age+delta-closing;
                reach*=1-ease(release/2.5f);
                lean*=1-ease(release/6f);
            }
            float seatIn=(age+delta-seat)/pace;
            float push=seatIn>=0?1-ease(seatIn/.18f):0;
            float lift=lean*(1-.18f*reach);
            float bank=rifle?.12f:-.19f;
            return switch(name){
                case "leftArm" -> in.add(new Vec3f(lean*(.20f+.70f*reach-.15f*push-(rifle?.33f:0)),
                    lean*(.13f-.29f*reach),lean*(.21f+.15f*reach-.12f*push)));
                case "rightArm" -> in.add(new Vec3f(-.19f*lift-.055f*push,-.11f*lean,bank*lift));
                case "head" -> in.add(new Vec3f(.17f*lean+.05f*reach*lean,-.075f*lean,.055f*lift));
                case "torso" -> in.add(new Vec3f(.05f*lift,-.13f*lean,.036f*reach*lean));
                default -> in;
            };
        }
    }
    static void end(GunFinishReloadEvent event){
        var layer=layer(event.getEntity());
        if(layer!=null&&(layer.getAnimation() instanceof ReloadClip||layer.getAnimation() instanceof ManualFeed)&&layer.getAnimation().isActive()){
            layer.replaceAnimationWithFade(dev.kosmx.playerAnim.api.layered.modifier.AbstractFadeModifier.standardFadeIn(
                    3,dev.kosmx.playerAnim.core.util.Ease.INOUTSINE),null,true);
        }
    }
}
