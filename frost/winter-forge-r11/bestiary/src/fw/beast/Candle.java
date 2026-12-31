package fw.beast;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.Vec3;

public final class Candle extends PathfinderMob {
    public Candle(EntityType<? extends Candle> type,Level world){
        super(type,world);setNoGravity(true);xpReward=3;
    }
    static AttributeSupplier attributes(){
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,8).add(Attributes.MOVEMENT_SPEED,.23)
            .add(Attributes.FOLLOW_RANGE,16).build();
    }
    @Override public boolean isNoGravity(){return true;}
    @Override public boolean causeFallDamage(float h,float m,net.minecraft.world.damagesource.DamageSource source){return false;}
    @Override protected SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source){return Voices.sound("candle","hurt");}
    @Override protected SoundEvent getDeathSound(){return Voices.sound("candle","death");}
    private void cue(String name,int ticks,SoundEvent sound){
        Bestiary.play(this,name,ticks);Voices.emit(this,"candle",switch(name){case "fade"->"death";case "beckon"->"alert";case "ambush"->"attack";case "look"->"idle";default->"special";},.75f,1);
    }
    private void rest(){
        setDeltaMovement(getDeltaMovement().scale(.47).add(0,Math.sin(tickCount*.087)*.0043,0));
    }
    private Vec3 waypoint(ServerLevel l,ServerPlayer p){
        double dir=Math.atan2(getZ()-p.getZ(),getX()-p.getX());
        for(int i=0;i<12;i++){
            double a=dir+((i%2==0?1:-1)*(.18+.21*i));
            int r=4+random.nextInt(3);
            var ground=Wilds.surface(l,blockPosition().offset((int)Math.round(Math.cos(a)*r),0,(int)Math.round(Math.sin(a)*r)));
            if(ground==null||Math.abs(ground.getY()-getY())>3||Wilds.reserved(l,ground))continue;
            Vec3 v=Vec3.atBottomCenterOf(ground).add(0,.95,0);
            if(!l.noCollision(this,getBoundingBox().move(v.subtract(position())))||!Wilds.clear(l,this,position(),v))continue;
            return v;
        }
        return null;
    }
    @Override protected void customServerAiStep(){
        if(!(level() instanceof ServerLevel l))return;
        var state=Bestiary.memory(this);
        long now=l.getGameTime();
        if(tickCount%4==0)l.sendParticles(ParticleTypes.SMALL_FLAME,getX(),getY()+.68,getZ(),1,.048,.095,.048,.002);
        if(state.getBoolean("spent")){
            rest();
            if(now>=state.getLong("vanish"))discard();
            return;
        }
        if(state.getBoolean("ending")){
            rest();
            if(now<state.getLong("pay"))return;
            boolean trap=state.getBoolean("trap");
            if(trap&&Wilds.allowed(l)&&!Wilds.reserved(l,blockPosition())){
                var raider=EntityType.ZOMBIE.create(l);
                if(raider!=null){
                    raider.moveTo(getX(),getY(),getZ(),getYRot(),0);
                    if(l.noCollision(raider)&&!l.containsAnyLiquid(raider.getBoundingBox())){
                        raider.finalizeSpawn(l,l.getCurrentDifficultyAt(blockPosition()),MobSpawnType.EVENT,null);
                        if(l.addFreshEntity(raider))raider.setTarget(Bestiary.nearest(this,14));
                    }
                }
            }else if(!trap&&l.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)){
                spawnAtLocation(new ItemStack(random.nextBoolean()?Items.EMERALD:Items.GOLD_INGOT,1+random.nextInt(3)));
                spawnAtLocation(new ItemStack(Bestiary.EMBER.get()));
            }
            l.sendParticles(trap?ParticleTypes.SNOWFLAKE:ParticleTypes.END_ROD,getX(),getY(),getZ(),24,.48,.43,.48,.082);
            cue("fade",31,SoundEvents.CANDLE_EXTINGUISH);
            state.putBoolean("spent",true);state.putLong("vanish",now+31);
            return;
        }
        ServerPlayer p=state.hasUUID("guide")&&l.getEntity(state.getUUID("guide"))instanceof ServerPlayer who?who:null;
        if(!Bestiary.valid(p)||distanceToSqr(p)>24*24){
            p=Bestiary.nearest(this,13);
            state.remove("guide");state.remove("to");state.putInt("steps",0);
            rest();
            if(p!=null&&hasLineOfSight(p)&&!Wilds.reserved(l,blockPosition())){
                state.putUUID("guide",p.getUUID());state.putLong("wait",now+38);
                cue("beckon",38,SoundEvents.AMETHYST_BLOCK_CHIME);
            }
            return;
        }
        getLookControl().setLookAt(p,21,19);
        if(hurtTime>0){state.remove("to");rest();return;}
        if(state.contains("to")){
            Vec3 goal=Vec3.atBottomCenterOf(BlockPos.of(state.getLong("to"))).add(0,.95,0);
            Vec3 delta=goal.subtract(position());
            if(delta.length()<.38){
                state.putInt("steps",1+state.getInt("steps"));state.remove("to");
                cue("look",21,SoundEvents.AMETHYST_BLOCK_STEP);state.putLong("wait",now+22);
                rest();
            }else if(now>state.getLong("timeout")||!Wilds.loaded(l,BlockPos.containing(goal))||horizontalCollision){
                state.remove("to");state.putLong("wait",now+11);rest();
            }else{
                setDeltaMovement(getDeltaMovement().lerp(delta.normalize().scale(.159),.46));
                if(tickCount%3==0)l.sendParticles(ParticleTypes.WAX_ON,getX(),getY()+.39,getZ(),2,.077,.124,.077,.016);
            }
            return;
        }
        rest();
        if(state.getLong("wait")>now)return;
        if(distanceToSqr(p)>32||!hasLineOfSight(p)){
            if(tickCount%65==0)Bestiary.play(this,"lure",54);
            return;
        }
        if(state.getInt("steps")>=3){
            boolean trap=Wilds.allowed(l)&&random.nextInt(3)==0;
            state.putBoolean("ending",true);state.putBoolean("trap",trap);state.putLong("pay",now+(trap?32:48));
            cue(trap?"ambush":"treasure",trap?32:48,trap?SoundEvents.FIRECHARGE_USE:SoundEvents.AMETHYST_BLOCK_RESONATE);
            return;
        }
        Vec3 next=waypoint(l,p);
        if(next==null){state.putLong("wait",now+42);Bestiary.play(this,"listen",42);return;}
        state.putLong("to",BlockPos.containing(next).asLong());state.putLong("timeout",now+88);
        Bestiary.play(this,"guide",45);
    }
    @Override protected boolean shouldDropLoot(){
        return !Bestiary.memory(this).getBoolean("spent")&&super.shouldDropLoot();
    }
    static final class Ember extends Item {
        Ember(){super(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));}
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
            ItemStack stack=player.getItemInHand(hand);
            if(!level.isClientSide){
                if(!player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,2400,0,false,false,true)))
                    return InteractionResultHolder.fail(stack);
                if(!player.getAbilities().instabuild)stack.shrink(1);
                player.getCooldowns().addCooldown(this,20);
                level.playSound(null,player.blockPosition(),SoundEvents.FLINTANDSTEEL_USE,SoundSource.PLAYERS,.8f,1.24f);
            }
            return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
        }
        @Override public void appendHoverText(ItemStack s,TooltipContext c,List<Component> lines,TooltipFlag flags){
            lines.add(Component.translatable("item.frostbestiary.ember.hint"));
        }
    }
}
