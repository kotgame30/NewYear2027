package groundwork;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;

/** Client-visible props without item entities, collisions, loot, saving or artificial players. */
final class FieldAct {
    static final class Puppet extends Display.ItemDisplay {
        Puppet(ServerLevel level,Item item,Vec3 at){
            super(EntityType.ITEM_DISPLAY,level);
            var n=new CompoundTag();
            n.put("item",new ItemStack(item).save(level.registryAccess()));
            n.putString("item_display","fixed");n.putFloat("shadow_radius",.17f);
            n.putFloat("view_range",.65f);n.putInt("teleport_duration",2);
            readAdditionalSaveData(n);
            moveTo(at.x,at.y,at.z,0,0);
            setNoGravity(true);setInvulnerable(true);addTag("fw_luck");
        }
        @Override public boolean shouldBeSaved(){return false;}
    }
    record Cue(String caption,SoundEvent sound){}
    final BlockPos entry;
    final Vec3 center;
    final boolean lunch;
    final Cue cue;
    private final List<Puppet> cast=new ArrayList<>(4);
    int age;
    FieldAct(ServerLevel w,BlockPos pos,boolean food,Cue tag){
        entry=pos;center=Vec3.atBottomCenterOf(pos);lunch=food;cue=tag;
        var items=food?List.of(Items.BREAD,Items.COOKED_CHICKEN,Items.POTATO,Items.CAKE)
            :List.of(Items.LEATHER_BOOTS,Items.GOLDEN_BOOTS,Items.CHAINMAIL_BOOTS,Items.DIAMOND_BOOTS);
        for(Item item:items){
            var obj=new Puppet(w,item,center.add(0,.35,0));
            if(w.addFreshEntity(obj))cast.add(obj);
        }
    }
    boolean step(ServerLevel w){
        if(age>84||cast.size()!=4||!w.getChunkSource().hasChunk(entry.getX()>>4,entry.getZ()>>4)||
            cast.stream().anyMatch(x->!x.isAlive())||
            w.players().stream().noneMatch(p->Integrated.survival(p)&&p.distanceToSqr(center)<26*26)){
            clear();return true;
        }
        if(age%2==0){
            for(int i=0;i<cast.size();i++){
                Puppet item=cast.get(i);
                double t=Math.min(1,Math.min(age,84-age)/12d);
                double a=(i*Math.PI/2)+(lunch?.12:.082)*Math.min(age,64);
                double reach=t*(lunch?.78:1.55);
                double bounce=lunch?Math.abs(Math.sin(age*.12+i*.86)):Math.max(0,Math.sin(age*.52-i*Math.PI/2))*.41;
                double h=.39+t*(lunch?.55+.55*i:.06)+t*bounce;
                double dx=Math.cos(a)*reach,dz=Math.sin(a)*reach;
                var point=center.add(dx,h,dz);
                if(!w.getChunkSource().hasChunk(((int)Math.floor(point.x))>>4,((int)Math.floor(point.z))>>4))continue;
                item.moveTo(point.x,point.y,point.z,(float)Math.toDegrees(a)+(lunch?90:0),
                    (float)(lunch?age*9:bounce*-60));
                if(!lunch&&bounce==0&&age%6==0)
                    w.sendParticles(ParticleTypes.CLOUD,point.x,point.y-.31,point.z,1,.05,.01,.05,.006);
            }
        }
        if(age<64&&age%12==0)
            w.playSound(null,entry,lunch?SoundEvents.CHICKEN_STEP:SoundEvents.SNOW_STEP,
                SoundSource.BLOCKS,.65f,.91f+age/110f);
        if(age==68){
            w.playSound(null,entry,cue.sound,SoundSource.BLOCKS,.87f,lunch?1.06f:.81f);
            if(!cue.caption.isBlank())for(var player:w.players())
                if(Integrated.survival(player)&&player.distanceToSqr(center)<=10*10)
                    player.displayClientMessage(Component.literal(cue.caption),true);
        }
        if(age==82)w.sendParticles(lunch?ParticleTypes.HAPPY_VILLAGER:ParticleTypes.SNOWFLAKE,
            center.x,center.y+1,center.z,22,.55,.72,.55,.02);
        age++;return false;
    }
    void clear(){for(var p:cast)p.discard();cast.clear();}
}
