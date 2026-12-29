package fw.market.client;

import fw.market.SiteFrame;
import fw.market.VoicePlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.phys.*;

/** Small mechanical events on the same clock as the moving parts. Each
 * installation moves as a unit. No chunk loads, world mutation or sound loop. */
final class StreetSounds {
    private static final Minecraft mc=Minecraft.getInstance();
    private static long next=-1,previousDay=Long.MIN_VALUE,previousTick=Long.MIN_VALUE;
    private static Source last;
    private StreetSounds(){}
    static void clear(){
        if(last!=null)last.finish();
        next=-1;previousDay=previousTick=Long.MIN_VALUE;
    }
    static void pulse(ClientLevel level,boolean enabled){
        if(level.dimension()!=Level.OVERWORLD||mc.player==null){
            clear();
            return;
        }
        long now=level.getGameTime(),day=level.getDayTime();
        if(now==previousTick)return;
        if(now<previousTick||last!=null&&last.world!=level)clear();
        // Correction packets, time commands and a frozen day cannot produce extra strikes.
        boolean bell=previousDay!=Long.MIN_VALUE&&day>previousDay&&day-previousDay<=4&&
            Math.floorDiv(day,1000)!=Math.floorDiv(previousDay,1000);
        previousDay=day;previousTick=now;
        if(!enabled&&last!=null)last.finish();
        long steam=(now+131)%659;
        if(!bell&&steam>38&&now%475!=0&&(now+31)%537!=0&&(now+168)%627!=0&&
            (now+115)%865!=104&&(now+115)%865!=431)return;
        var ear=mc.gameRenderer.getMainCamera().getPosition();
        for(SiteFrame s:SiteView.frames()){
            String id=s.id();
            if(!Workshop.dressed(id)||!s.design().startsWith("north")||!SiteView.loaded(level,s.anchor()))continue;
            if(ear.distanceToSqr(Vec3.atCenterOf(s.anchor()))>55*55)continue;
            if(id.equals("yeti")&&steam<=38){
                var pos=s.local(-2,0,-2);
                if(!SiteView.loaded(level,pos))continue;
                var state=level.getBlockState(pos);
                if(state.is(Blocks.CAMPFIRE)&&state.getValue(CampfireBlock.LIT)){
                    Vec3 tip=s.local(1.8125,3.54,5.63);
                    if(!SiteView.loaded(level,BlockPos.containing(tip)))continue;
                    if(steam%4==0&&ear.distanceToSqr(tip)<28*28){
                        double speed=.018+.035*Math.sin(Math.PI*steam/40.);
                        level.addParticle(ParticleTypes.CLOUD,tip.x,tip.y,tip.z,.003,speed,-.001);
                    }
                    if(steam==0&&enabled)play(level,s,tip,ear,31,.54f);
                }
            }
            if(!enabled||now<next)continue;
            switch(id){
                case "crow" -> {if(bell)play(level,s,s.local(.5,6.51,8.17),ear,43,.53f);}
                case "beaver" -> {
                    if(now%475==0&&s.design().equals("north-hoist"))
                        play(level,s,s.local(-2.5,9.47,5.42),ear,34,.54f);
                }
                case "sable" -> {if((now+31)%537==0)play(level,s,s.local(1,2.91,7.36),ear,22,level.isRaining()?.51f:.40f);}
                case "walrus" -> {if((now+168)%627==0)play(level,s,s.local(-3.77,3.79,2.32),ear,28,.56f);}
                case "grinch" -> {
                    long bin=(now+115)%865;
                    if(bin==104||bin==431)play(level,s,s.local(bin==104?-2.:3.94,4.04,3.14),ear,27,.56f);
                }
            }
        }
    }
    private static void play(ClientLevel level,SiteFrame f,Vec3 at,Vec3 ear,int reach,float gain){
        long now=level.getGameTime();
        if(now<next||ear.distanceToSqr(at)>reach*reach||!SiteView.loaded(level,BlockPos.containing(at)))return;
        if(last!=null)last.finish();
        last=new Source(level,f,at,gain);
        next=now+104;
        mc.getSoundManager().play(last);
    }
    private static final class Source extends AbstractTickableSoundInstance {
        final ClientLevel world;
        final SiteFrame site;
        final Vec3 at;
        final float amount;
        int age;
        float gain;
        Source(ClientLevel level,SiteFrame f,Vec3 pos,float amplitude){
            super(SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(
                "frostmarket","street."+f.id())),SoundSource.BLOCKS,RandomSource.create());
            world=level;site=f;at=pos;amount=amplitude;
            x=pos.x;y=pos.y;z=pos.z;
            pitch=f.id().equals("crow")?1:.969f+random.nextFloat()*.062f;
            acoustics();
            volume=gain;
        }
        void finish(){
            stop();
            if(last==this)last=null;
        }
        void acoustics(){
            var ear=mc.gameRenderer.getMainCamera().getPosition();
            var hit=world.clip(new ClipContext(ear,at,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,mc.player));
            boolean wall=hit.getType()!=HitResult.Type.MISS&&!hit.getBlockPos().equals(BlockPos.containing(at));
            float duck=VoicePlayer.speaking()||Workshop.foreground()? .23f:1;
            gain=amount*(wall?.28f:1)*duck;
        }
        @Override public void tick(){
            if(mc.level!=world||mc.player==null||++age>82||!Workshop.dressed(site.id())||
                    !site.equals(SiteView.place(site.id()))||!SiteView.loaded(world,site.anchor())||
                    !SiteView.loaded(world,BlockPos.containing(at))){finish();return;}
            if(age%3==0)acoustics();
            volume=Mth.lerp(gain<volume?.51f:.23f,volume,gain);
        }
    }
}
