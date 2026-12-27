package fw.lynxlab;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.PathfinderMob;

/** W11 writes the current HP, but normally omits the unmodified maximum.
 * Vanilla already clamps the current HP against the new, smaller default
 * during readAdditionalSaveData. Use the original number in the input tag
 * for the first load. The officer promotion then preserves that fraction. */
final class PostVitals {
    private static final String VERSION="DistantLightVitals";
    private PostVitals(){}

    static void save(PathfinderMob body,CompoundTag tag){
        if(body.getPersistentData().contains("spot",Tag.TAG_STRING))tag.putInt(VERSION,1);
    }

    static void restore(PathfinderMob body,CompoundTag tag,String type){
        if(tag.contains(VERSION)||!tag.contains("Health",Tag.TAG_ANY_NUMERIC))return;
        var post=tag.getCompound("NeoForgeData");
        if(!post.contains("spot",Tag.TAG_STRING)||!post.contains("post",Tag.TAG_LONG)
                ||post.getBoolean(LeadPatrol.ROLE))return;
        // An explicitly saved max_health belongs to the source entity.
        // Leave any override and its modifiers to the vanilla loader.
        for(var item:tag.getList("attributes",Tag.TAG_COMPOUND))
            if("minecraft:generic.max_health".equals(((CompoundTag)item).getString("id")))return;
        float old=switch(type){
            case "watchman"->25;
            case "toad"->23;
            case "ice"->18;
            case "moth"->12;
            case "snow_hound"->15;
            default->0;
        };
        float value=tag.getFloat("Health");
        if(old>0&&value>0&&value<old&&Float.isFinite(value))
            body.setHealth(body.getMaxHealth()*(value/old));
    }
}
