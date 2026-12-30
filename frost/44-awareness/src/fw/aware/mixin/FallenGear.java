package fw.aware.mixin;
import fw.aware.Gear11;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=Mob.class,remap=false)
abstract class FallenGear {
    @Shadow protected abstract float getEquipmentDropChance(EquipmentSlot slot);
    @Inject(method="dropCustomDeathLoot",at=@At("HEAD"))
    private void frosteye$trophy(ServerLevel level,DamageSource cause,boolean hit,CallbackInfo ci){
        Mob mob=(Mob)(Object)this;
        if(!hit||!(mob instanceof Enemy))return;
        // Player-made gear picked up by a mob gets a guaranteed (>1) drop chance.
        for(var slot:EquipmentSlot.values())if(getEquipmentDropChance(slot)>0&&getEquipmentDropChance(slot)<=1)
            Gear11.dropped(mob.getItemBySlot(slot));
    }
}
