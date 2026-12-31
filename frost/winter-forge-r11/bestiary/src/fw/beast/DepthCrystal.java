package fw.beast;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.monster.CaveSpider;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

final class DepthCrystal extends Depth.Attack<CaveSpider> {
    private int stage,nextSearch;
    DepthCrystal(CaveSpider actor){super(actor,"crystal");}

    private boolean vein(){
        BlockPos at=actor.blockPosition();
        if(world().getMaxLocalRawBrightness(at)<=7)return true;
        // Limit the search to loaded blocks immediately around the ledge.
        for(BlockPos b:BlockPos.betweenClosed(at.offset(-2,-1,-2),at.offset(2,1,2))){
            if(world().getChunkSource().getChunkNow(b.getX()>>4,b.getZ()>>4)==null)continue;
            var block=world().getBlockState(b);
            if(block.is(Blocks.AMETHYST_BLOCK) || block.is(Blocks.BUDDING_AMETHYST)
                    || block.is(Blocks.AMETHYST_CLUSTER) || block.is(Blocks.LARGE_AMETHYST_BUD))return true;
        }
        return false;
    }

    @Override public boolean canUse(){
        if(!ready() || !actor.onGround() || actor.isInWater())return false;
        victim=target(5.4);
        if(victim!=null)return true;
        if(actor.tickCount<nextSearch || actor.getTarget()!=null)return false;
        nextSearch=actor.tickCount+55;
        return vein();
    }
    private void transition(int phase,String clip,int duration){
        age=0;
        stage=phase;
        play(clip,duration);
    }
    @Override public void start(){
        super.start();
        if(victim!=null)warnTarget();
        else transition(0,"fold",25);
    }
    private void warnTarget(){
        transition(2,"flare",17);
        Depth.sound(actor,SoundEvents.AMETHYST_BLOCK_CHIME,.83f,1.42f);
        world().sendParticles(ParticleTypes.WAX_ON,actor.getX(),actor.getEyeY(),actor.getZ(),5,.18,.12,.19,.015);
    }
    private void finish(){
        finished=true;
        rest=actor.tickCount+64;
        Bestiary.stop(actor);
    }
    @Override public void tick(){
        int t=age++;
        if(stage<2){
            if(actor.isInWater() || !actor.onGround()){finish();return;}
            if((t&3)==0){
                victim=target(5.4);
                if(victim!=null){warnTarget();return;}
                if(actor.hurtTime>0 || actor.getTarget()!=null){
                    finish();
                    return;
                }
            }
            if((stage==0 && t>=24) || (stage==1 && t>=45))transition(1,"sleep",46);
            return;
        }
        if(!valid(victim,8.5)){finish();return;}
        if(stage==2 || stage==4 || stage==5)face();
        if(stage==2){
            if(!actor.hasLineOfSight(victim) || actor.isInWater()){finish();return;}
            if(t>=16)transition(3,"pounce",17);
        } else if(stage==3){
            if(t==3){
                if(!actor.onGround() || !actor.hasLineOfSight(victim)){finish();return;}
                Vec3 toward=victim.position().subtract(actor.position()).multiply(1,0,1);
                double force=Math.min(.666,toward.length()*.147);
                actor.setDeltaMovement(toward.normalize().scale(force).add(0,.448,0));
                actor.hasImpulse=true;
                Depth.sound(actor,SoundEvents.AMETHYST_CLUSTER_BREAK,.5f,1.62f);
                world().sendParticles(ParticleTypes.END_ROD,actor.getX(),actor.getY()+.31,actor.getZ(),6,.27,.11,.27,.035);
            }
            if(t>=6 && (actor.onGround() || t>=27)){
                if(!actor.onGround()){finish();return;}
                transition(4,"land",8);
                world().sendParticles(ParticleTypes.SNOWFLAKE,actor.getX(),actor.getY()+.09,actor.getZ(),9,.34,.06,.34,.025);
            }
        } else if(stage==4 && t>=7) {
            transition(5,"bite",18);
        } else if(stage==5){
            if(t==8 && actor.isWithinMeleeAttackRange(victim) && actor.hasLineOfSight(victim)){
                // CaveSpider handles its own poison, difficulty and enchantment effects.
                actor.doHurtTarget(victim);
                Depth.sound(actor,SoundEvents.AMETHYST_BLOCK_HIT,.8f,.94f);
            }
            if(t>=17)transition(6,"recoil",11);
        } else if(stage==6 && t>=10)finish();
    }
}
