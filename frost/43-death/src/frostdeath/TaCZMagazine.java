package frostdeath;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

final class TaCZMagazine {
    private TaCZMagazine(){}
    static AmmoEscrow.Split split(ItemStack source){
        var model=ResourceLocation.parse("tacz:sks_tactical");
        var caliber=ResourceLocation.parse("tacz:762x39");
        var gun=IGun.getIGunOrNull(source);
        if(gun==null||source.getCount()!=1||!model.equals(gun.getGunId(source))||
            gun.useDummyAmmo(source)||gun.useInventoryAmmo(source)||gun.hasMaxDummyAmmo(source)||
            gun.getCurrentAmmoCount(source)!=7||!gun.hasBulletInBarrel(source))return null;
        var index=TimelessAPI.getCommonGunIndex(model).orElse(null);
        if(index==null||index.getGunData().getAmmoAmount()!=10||index.getGunData().getReloadData().isInfinite()||
            index.getGunData().getBolt()==com.tacz.guns.resource.pojo.data.gun.Bolt.OPEN_BOLT||!caliber.equals(index.getGunData().getAmmoId()))return null;
        var actual=source.copy();
        gun.setCurrentAmmoCount(actual,0);
        if(gun.getCurrentAmmoCount(actual)!=0||!gun.hasBulletInBarrel(actual))return null;
        var back=actual.copy();gun.setCurrentAmmoCount(back,7);
        if(!ItemStack.matches(source,back))return null;
        var rounds=AmmoItemBuilder.create().setId(caliber).setCount(7).build();
        var ammo=IAmmo.getIAmmoOrNull(rounds);
        if(ammo==null||!ammo.isAmmoOfGun(actual,rounds)||!caliber.equals(ammo.getAmmoId(rounds)))return null;
        return new AmmoEscrow.Split(actual,rounds);
    }
}
