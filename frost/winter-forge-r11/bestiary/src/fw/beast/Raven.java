package fw.beast;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.MobDespawnEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** The real item is held in the bat's synced, saved equipment. No inventory copies in AI state. */
final class Raven {
    static boolean loose(ItemEntity i) {
        if(!i.isAlive()||i.getTarget()!=null||i.hasPickUpDelay()||i.getAge()<10||
           i.getPersistentData().getBoolean("frostbestiary.returned"))return false;
        ItemStack v=i.getItem();
        return v.is(Items.DIAMOND)||v.is(Items.EMERALD)||v.is(Items.AMETHYST_SHARD)||
            v.is(Items.GOLD_INGOT)||v.is(Items.GOLD_NUGGET)||v.is(Items.IRON_INGOT);
    }
    static boolean safe(ServerLevel l,Bat b,ItemEntity i){
        return loose(i)&&b.distanceToSqr(i)<100&&b.hasLineOfSight(i)&&
            !Wilds.reserved(l,i.blockPosition())&&!Wilds.reserved(l,b.blockPosition())&&
            l.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)&&EventHooks.canEntityGrief(l,b);
    }
    static BlockPos perch(ServerLevel l,Bat b){
        BlockPos at=b.blockPosition(),best=at;
        double score=-100;
        for(int j=0;j<20;j++){
            double a=6.283*j/20;int r=4+b.getRandom().nextInt(5);
            BlockPos p=at.offset((int)(Math.cos(a)*r),5,(int)(Math.sin(a)*r));
            if(!Wilds.loaded(l,p))continue;
            for(int y=0;y<10;y++,p=p.below()){
                var ground=l.getBlockState(p.below());
                boolean tree=ground.is(BlockTags.LEAVES)||ground.is(BlockTags.LOGS);
                if(!tree&&!ground.isFaceSturdy(l,p.below(),net.minecraft.core.Direction.UP))continue;
                if(!l.isEmptyBlock(p)||!l.isEmptyBlock(p.above())||ground.is(Blocks.MAGMA_BLOCK)||
                    ground.is(Blocks.CACTUS)||ground.is(Blocks.CAMPFIRE)||ground.is(Blocks.SOUL_CAMPFIRE))continue;
                Vec3 dest=Vec3.atCenterOf(p);
                if(!Wilds.clear(l,b,b.getEyePosition(),dest)||Wilds.reserved(l,p))break;
                double n=(tree?30:0)+2*(p.getY()-at.getY())+r;
                if(n>score){best=p;score=n;}
                break;
            }
        }
        return best;
    }
    static void keep(MobDespawnEvent e){
        if(e.getEntity() instanceof Bat b&&b.getPersistentData().getCompound(Bestiary.STATE).getBoolean("cargo"))
            e.setResult(MobDespawnEvent.Result.DENY);
    }
    static void fly(Bat b,CompoundTag d,Vec3 at){
        b.setResting(false);
        var v=at.subtract(b.position());
        if(v.length()>.28)v=v.normalize().scale(.28);
        d.putDouble("vx",v.x);d.putDouble("vy",v.y);d.putDouble("vz",v.z);
        d.putLong("flight",b.level().getGameTime());
    }
    static void carry(EntityTickEvent.Post e){
        if(!(e.getEntity() instanceof Bat b)||b.level().isClientSide||!b.isAlive())return;
        var d=b.getPersistentData().getCompound(Bestiary.STATE);
        if(!d.contains("flight")||d.getLong("flight")!=b.level().getGameTime())return;
        b.setResting(false);
        var v=new Vec3(d.getDouble("vx"),d.getDouble("vy"),d.getDouble("vz"));
        b.setDeltaMovement(v);
        if(v.horizontalDistanceSqr()>.002){
            float yaw=(float)Math.toDegrees(Math.atan2(-v.x,v.z));
            b.setYRot(yaw);b.setYHeadRot(yaw);b.setYBodyRot(yaw);
        }
    }
    static void tick(ServerLevel l,Bat b,CompoundTag d){
        long now=l.getGameTime();
        if(d.getBoolean("cargo")){
            if(b.getMainHandItem().isEmpty()){d.remove("cargo");return;}
            var to=Vec3.atCenterOf(BlockPos.of(d.getLong("nest")));
            if(now-d.getLong("took")<125&&b.distanceToSqr(to)>.28&&Wilds.loaded(l,BlockPos.containing(to))){
                fly(b,d,to);
                return;
            }
            fly(b,d,b.position());
            if(!d.contains("lay")){
                d.putLong("lay",now);Bestiary.play(b,"stash",34);
            }
            long t=now-d.getLong("lay");
            if(t%2==0){
                double a=t*.82;
                l.sendParticles(ParticleTypes.WAX_ON,b.getX()+.44*Math.cos(a),b.getY(),b.getZ()+.44*Math.sin(a),1,.02,.02,.02,0);
            }
            if(t<20)return;
            var drop=new ItemEntity(l,b.getX(),b.getY(),b.getZ(),b.getMainHandItem().copy());
            drop.getPersistentData().putBoolean("frostbestiary.returned",true);
            drop.setDeltaMovement(Vec3.ZERO);drop.setNoPickUpDelay();
            if(!l.addFreshEntity(drop))return;
            b.setItemSlot(EquipmentSlot.MAINHAND,ItemStack.EMPTY);
            b.setDropChance(EquipmentSlot.MAINHAND,.085f);
            d.remove("cargo");d.remove("lay");d.putLong("rest",now+500);
            Voices.cue(b,SoundEvents.ALLAY_ITEM_GIVEN,.5f,.85f);
            Bestiary.play(b,"launch",28);
            return;
        }
        if(!b.getMainHandItem().isEmpty()||d.getLong("rest")>now)return;
        if(!d.hasUUID("gem")){
            if(b.tickCount%8!=0||Bestiary.nearest(b,30)==null)return;
            double near=64;ItemEntity best=null;
            for(ItemEntity i:l.getEntitiesOfClass(ItemEntity.class,b.getBoundingBox().inflate(8),Raven::loose)){
                double r=b.distanceToSqr(i);
                if(r<near&&safe(l,b,i)){near=r;best=i;}
            }
            if(best==null)return;
            d.putUUID("gem",best.getUUID());d.putLong("seek",now);
            Bestiary.play(b,"glide",30);
        }
        if(!(l.getEntity(d.getUUID("gem")) instanceof ItemEntity i)||!safe(l,b,i)||now-d.getLong("seek")>85){
            d.remove("gem");d.remove("grab");d.putLong("rest",now+30);return;
        }
        fly(b,d,i.position().add(0,.37,0));
        if(b.distanceToSqr(i)>1.65){d.remove("grab");return;}
        if(!d.contains("grab")){
            d.putLong("grab",now);Bestiary.play(b,"steal",27);
        }
        if(now-d.getLong("grab")<13)return;
        var rest=i.getItem().copy();
        b.setItemSlot(EquipmentSlot.MAINHAND,rest.split(1));
        b.setDropChance(EquipmentSlot.MAINHAND,2f);
        if(rest.isEmpty())i.discard();else i.setItem(rest);
        d.remove("gem");d.remove("grab");d.putBoolean("cargo",true);
        d.putLong("nest",perch(l,b).asLong());d.putLong("took",now);
        Voices.cue(b,SoundEvents.PARROT_AMBIENT,.76f,.58f);
        l.sendParticles(ParticleTypes.CRIT,b.getX(),b.getY()+.2,b.getZ(),7,.18,.13,.18,.024);
        Bestiary.play(b,"flee",35);
    }
}
