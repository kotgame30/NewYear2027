package qa.skills;
import static qa.skills.Probe.*;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.item.trading.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.block.entity.*;

final class Displays implements Trial.Extra {
    int offers,merchants;
    final TreeSet<String> found=new TreeSet<>();
    void check(AbstractVillager seller){
        var trades=seller.getOffers();
        merchants++;
        for(var trade:trades){
            offers++;
            var out=trade.getResult();
            String id=BuiltInRegistries.ITEM.getKey(out.getItem()).toString();
            if(id.startsWith("tacz:"))found.add(id);
        }
        seller.discard();
    }
    boolean put(GunDisplayBlockEntity m,int i,ItemStack g){
        if(m instanceof GunDisplayCaseBlockEntity display)return display.setItem(i,g);
        return ((GunPegboardBlockEntity)m).setItem(i,g);
    }
    public boolean run(Trial t,int tick)throws Exception{
        if(tick<20)return false;
        int n=tick-20;
        var level=t.w;
        if(n<15){
            for(var p:BuiltInRegistries.VILLAGER_PROFESSION){
                if(p==VillagerProfession.NONE||p==VillagerProfession.NITWIT)continue;
                var seller=EntityType.VILLAGER.create(level);
                seller.setVillagerData(seller.getVillagerData().setProfession(p).setLevel(1+n%5));
                check(seller);
            }
            check(EntityType.WANDERING_TRADER.create(level));
            return false;
        }
        row("trade","merchants",merchants,"offers",offers,"tacz",found);
        int k=0;
        for(String kind:List.of("gun_display_case","gun_pegboard","glow_gun_pegboard")){
            var pos=Trial.SITE.offset(7+k++,0,0);
            var state=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("tacz:"+kind)).defaultBlockState();
            level.setBlock(pos,state,2);
            var stand=(GunDisplayBlockEntity)level.getBlockEntity(pos);
            for(String key:List.of("glock_17","sks_tactical","m870","taurus943","ak47","rpg7")){
                var id=ResourceLocation.parse("tacz:"+key);
                var gun=GunItemBuilder.create().setId(ResourceLocation.parse("tacz:glock_17")).setAmmoCount(2)
                      .setAmmoInBarrel(true).setFireMode(FireMode.SEMI).build(level.registryAccess());
                ((IGun)gun.getItem()).setGunId(gun,id);
                int size=stand instanceof GunDisplayCaseBlockEntity?GunDisplayCaseBlockEntity.SLOT_COUNT:GunPegboardBlockEntity.SLOT_COUNT;
                int slot=0;
                while(slot<size&&!put(stand,slot,gun))slot++;
                if(slot==size)throw new IllegalStateException("Inactive slots "+kind);
                boolean overwrite=put(stand,slot,gun);
                var data=stand.getBlockEntity().saveWithFullMetadata(level.registryAccess());
                var restored=(GunDisplayBlockEntity)BlockEntity.loadStatic(pos,state,data,level.registryAccess());
                ItemStack returned=restored.getItem(slot);
                var api=(IGun)returned.getItem();
                int count=0;
                for(int s=0;s<size;s++)count+=restored.getItem(s).getCount();
                row("display","block",kind,"key",key,"overwrite",overwrite,"count",count,
                    "same",ItemStack.isSameItemSameComponents(gun,returned),
                    "usable",TimelessAPI.getCommonGunIndex(api.getGunId(returned)).isPresent());
                if(stand instanceof GunDisplayCaseBlockEntity display)display.removeItem(slot);
                else ((GunPegboardBlockEntity)stand).removeItem(slot);
            }
            level.removeBlock(pos,false);
        }
        return true;
    }
}
