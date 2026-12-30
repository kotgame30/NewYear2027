package fw.legends;

import com.mojang.logging.LogUtils;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.common.Mod;

/** One world item per accepted encounter, independent of the number of participants. */
@Mod("frostlegendbooks")
public final class LegendBooks {
    static final List<ResourceLocation> BOOKS=List.of(
        book("frost_lord"),book("spirit_lord"),book("pyromancer"),book("necromancer"),book("light_archon"));
    private static ResourceLocation book(String key){
        return ResourceLocation.fromNamespaceAndPath("frosteye","codex_"+key);
    }
    static ItemStack roll(RandomSource rng){
        var id=BOOKS.get(rng.nextInt(BOOKS.size()));
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(id).orElseThrow(),1);
    }
    // The existing victory routine only passes the finisher. Look up the actor while
    // its defeat animation is still playing. This search never decides eligibility.
    public static void victory(ServerPlayer p,String actor){
        ServerLevel level=p.serverLevel();
        var type=BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(actor)).orElseThrow();
        Vec3 at=level.getEntities((Entity)null,p.getBoundingBox().inflate(96),e->e.getType()==type)
            .stream().min(Comparator.comparingDouble(e->e.distanceToSqr(p)))
            .map(Entity::position).orElse(p.position());
        drop(level,at,p);
    }
    public static void drop(ServerLevel level,Vec3 at,Entity fallback){
        if(!level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT))return;
        ItemStack book=roll(level.random);
        ItemEntity item=new ItemEntity(level,at.x,at.y+.38,at.z,book);
        // Keep the drop close to the boss, even on ice. Don't bury it in scenery.
        // The Lynx is still solid during the defeat animation. Try the floor by
        // its paws, starting on the side facing the player, before using their feet.
        if(!level.noCollision(item,item.getBoundingBox())){
            boolean nearby=fallback!=null&&fallback.level()==level&&fallback.distanceToSqr(at)<96*96;
            double start=nearby?Math.atan2(fallback.getZ()-at.z,fallback.getX()-at.x):0;
            boolean found=false;
            for(int i=0;i<8;i++){
                double angle=start+i*Math.PI/4;
                item.setPos(at.add(1.65*Math.cos(angle),.38,1.65*Math.sin(angle)));
                var box=item.getBoundingBox();
                if(level.noCollision(item,box)&&level.getBlockCollisions(item,box.expandTowards(0,-1.2,0)).iterator().hasNext()){
                    found=true;
                    break;
                }
            }
            if(!found)item.setPos(nearby?fallback.position().add(0,.35,0):at.add(0,1,0));
        }
        item.setDeltaMovement(0,.17,0);
        item.setDefaultPickUpDelay();
        item.setGlowingTag(true);
        if(!level.addFreshEntity(item)){
            LogUtils.getLogger().error("Could not place legendary codex {} at {}",book,at);
            return;
        }
        Vec3 here=item.position();
        level.sendParticles(ParticleTypes.END_ROD,here.x,here.y+.38,here.z,15,.31,.34,.31,.018);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING,here.x,here.y+.14,here.z,18,.24,.14,.24,.09);
        level.playSound(null,here.x,here.y,here.z,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,1.3f,.82f);
    }
}
