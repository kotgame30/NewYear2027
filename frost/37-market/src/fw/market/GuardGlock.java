package fw.market;

import com.tacz.guns.api.GunProperties;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.event.common.GunFirePostEvent;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.resource.index.CommonGunIndex;
import com.tacz.guns.resource.modifier.AttachmentCacheProperty;
import com.tacz.guns.resource.pojo.data.gun.ExplosionData;
import com.tacz.guns.resource.pojo.data.gun.Ignite;
import com.tacz.guns.sound.SoundManager;
import com.tacz.guns.util.TacHitResult;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;

/** All links to the optional gun mod are kept on this side of the adapter. */
final class GuardGlock {
    private static final ResourceLocation GLOCK=ResourceLocation.fromNamespaceAndPath("tacz","glock_17");
    private static boolean listening;
    static void listen(){
        if(!listening){
            NeoForge.EVENT_BUS.addListener(GuardGlock::report);
            listening=true;
        }
    }
    private static void report(GunFirePostEvent event){
        if(event.getShooter() instanceof ServerPlayer p){
            p.server.execute(()->{
                Foma f=Foma.live;
                if(f!=null)f.guard.alert(p,"shot");
            });
        }
    }
    static boolean armed(ServerPlayer p){return IGun.mainHandHoldGun(p);}
    static boolean aiming(ServerPlayer p){return IGunOperator.fromLivingEntity(p).getSynIsAiming();}
    static void draw(Foma f,int rounds){
        CommonGunIndex index=TimelessAPI.getCommonGunIndex(GLOCK).orElseThrow();
        ItemStack pistol=GunItemBuilder.create().setId(GLOCK).setFireMode(FireMode.SEMI)
            .setAmmoCount(Math.max(0,rounds-1)).setAmmoInBarrel(rounds>0).build(f.registryAccess());
        if(IGun.getIGunOrNull(pistol)==null)throw new IllegalStateException("Missing Glock 17");
        f.setDropChance(EquipmentSlot.MAINHAND,0);
        f.setItemSlot(EquipmentSlot.MAINHAND,pistol);
        IGunOperator.fromLivingEntity(f).draw(f::getMainHandItem);
        prepare(f,index);
        sound(f,SoundManager.DRAW_SOUND,10);
    }
    private static void prepare(Foma f,CommonGunIndex index){
        var cache=new AttachmentCacheProperty();
        cache.eval(f.getMainHandItem(),index.getGunData());
        // Never inherit an incendiary or explosive payload from a replacement data pack.
        cache.setCache(GunProperties.EXPLOSION,new ExplosionData(false,0,0,false,0,false));
        cache.setCache(GunProperties.IGNITE,new Ignite(false,false));
        IGunOperator.fromLivingEntity(f).updateCacheProperty(cache);
    }
    static void setAmmo(Foma f,int rounds){
        ItemStack pistol=f.getMainHandItem();
        IGun gun=IGun.getIGunOrNull(pistol);
        gun.setCurrentAmmoCount(pistol,Math.max(0,rounds-1));
        gun.setBulletInBarrel(pistol,rounds>0);
    }
    private static void sound(Foma f,String key,int distance){
        var stack=f.getMainHandItem();
        var display=IGun.getIGunOrNull(stack).getGunDisplayId(stack);
        SoundManager.sendSoundToNearby(f,distance,GLOCK,display,key,1f,1f);
    }
    static void reload(Foma f){sound(f,SoundManager.RELOAD_EMPTY_SOUND,12);}
    static void shot(Foma f){sound(f,SoundManager.SHOOT_3P_SOUND,36);}
    static void shoot(Foma f,Mob target,Vec3 from,Vec3 to){
        var index=TimelessAPI.getCommonGunIndex(GLOCK).orElseThrow();
        prepare(f,index);
        var stack=f.getMainHandItem();
        var display=IGun.getIGunOrNull(stack).getGunDisplayId(stack);
        var bullet=new Round(f,target,stack,display,index);
        bullet.setPos(from);
        double speed=Math.clamp(index.getBulletData().getSpeed()/20d,4,8);
        bullet.setDeltaMovement(to.subtract(from).normalize().scale(speed));
        f.level().addFreshEntity(bullet);
    }

    /** Native 9 mm flight, damage, armour and networking. Only the server hit test differs.
     * A blocked shot or a miss stops here. The projectile cannot retarget, break glass,
     * penetrate cover, hit a customer or travel into another encounter. */
    private static final class Round extends EntityKineticBullet {
        private final Foma owner;
        private final Mob target;
        Round(Foma f,Mob target,ItemStack stack,ResourceLocation display,CommonGunIndex index){
            super(f.level(),f,stack,index.getGunData().getAmmoId(),GLOCK,display,false,
                  index.getGunData(),index.getBulletData());
            owner=f;this.target=target;
        }
        @Override public boolean shouldBeSaved(){return false;}
        @Override public float getDamage(Vec3 at){return Math.min(super.getDamage(at),7f);}
        @Override protected void onBulletTick(){
            var a=position();
            var b=a.add(getDeltaMovement());
            if(tickCount>4||!owner.guard.permitted(target)||getOwner()!=owner){
                discard();return;
            }
            var hit=target.getBoundingBox().clip(a,b);
            var end=hit.orElse(b);
            if(!owner.guard.clear(a,end,target)){discard();return;}
            if(hit.isPresent()){
                try{
                    var result=new EntityResult(target,end,false);
                    super.onHitEntity(new TacHitResult(result),a,end);
                }finally{discard();}
            }else if(target.position().subtract(b).dot(getDeltaMovement())<=0)discard();
        }
    }
}
