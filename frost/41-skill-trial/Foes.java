package qa.skills;
import static qa.skills.Probe.*;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.InteractionHand;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.commands.arguments.item.*;
import com.mojang.brigadier.StringReader;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.builder.*;
import com.tacz.guns.api.item.gun.FireMode;
import net.neoforged.neoforge.event.EventHooks;

/** First contact, not a boss or movement simulation. All mobs are disposable
 * instances on a lit test deck outside active rooms, with AI disabled. */
final class Foes implements Trial.Extra {
    final boolean shortTest=name.startsWith("hitbox-");
    final List<String> mobs=new ArrayList<>();
    final String[] guns={"glock_17","sks_tactical","m870","bow"};
    final String[] ammo={"9mm","762x39","12g"};
    final int[] full={17,10,5},batch={50,35,18};
    IGunOperator op;
    Mob victim;
    String result;
    float before,pitch;
    boolean added;
    int fired;
    void add(String ns,String ids){
        for(String id:ids.split(" "))mobs.add(ns+":"+id);
    }
    ItemStack roundTrip(Trial t,ItemStack wanted,String id,int count)throws Exception{
        var reg=t.w.registryAccess();
        String item=new ItemInput(wanted.getItemHolder(),wanted.getComponentsPatch()).serialize(reg);
        var r=new StringReader(item);
        var parsed=new ItemParser(reg).parse(r);
        var raw=new ItemInput(parsed.item(),parsed.components()).createItemStack(count,true);
        if(r.canRead()||!ItemStack.isSameItemSameComponents(raw,wanted))throw new IllegalStateException(id);
        row("giveItem","id",id,"item",item,"count",count);
        return raw;
    }
    ItemStack fresh(Trial t,int i){
        return GunItemBuilder.create().setId(ResourceLocation.parse("tacz:"+guns[i]))
            .setAmmoCount(full[i]-1).setAmmoInBarrel(true).setFireMode(FireMode.SEMI).build(t.w.registryAccess());
    }
    ItemStack[] weapons=new ItemStack[3];
    public boolean run(Trial t,int tick)throws Exception{
        var w=t.w;var a=t.a;
        if(tick==0){
            add("minecraft","husk");
            add("frostlynxlab","snow_hound watchman toad ice moth");
            add("fwnocturne","snap pot bird ink prism");
            add("rimewild","hushbell inverse pupil rustle spinner whitehart windfall snowhare snowowl");
            add("frosttheatre","curtain_trial jumper knot prompter_trial ragling_trial threader_trial warden");
            if(shortTest){
                mobs.clear();
                add("fwnocturne","ink bird");
                add("frostlynxlab","ice");
                add("rimewild","rustle");
                mobs.addAll(List.copyOf(mobs));
            }
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(this::critical);
            for(int i=0;i<3;i++){
                weapons[i]=roundTrip(t,fresh(t,i),guns[i],1);
                roundTrip(t,AmmoItemBuilder.create().setId(ResourceLocation.parse("tacz:"+ammo[i])).setCount(batch[i]).build(),ammo[i],batch[i]);
            }
            op=IGunOperator.fromLivingEntity(a);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(this::launch);
            t.b.setPos(Trial.SITE.offset(7,0,1).getBottomCenter());
            t.c.setPos(Trial.SITE.offset(9,0,1).getBottomCenter());
            shooter=a;
        }
        if(tick<45)return false;
        int n=(tick-45)/36,frame=(tick-45)%36,id=n%4;
        String key=mobs.get(n/4);
        boolean high=shortTest&&n/4>=4;
        var lane=Trial.SITE.offset(0,0,4);
        if(frame==0){
            fired=0;hits=heads=0;t.clearDeck();a.getInventory().clearContent();t.clear(a);a.ready();
            a.setItemInHand(InteractionHand.MAIN_HAND,id<3?weapons[id].copy():new ItemStack(Items.BOW));
            if(id<3){op.initialData();op.draw(a::getMainHandItem);}
            else a.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.ARROW,2));
        }
        a.doTick();a.setPos(Trial.SITE.getBottomCenter());a.setDeltaMovement(0,0,0);a.setYRot(0);
        if(frame==12&&id<3)op.aim(true);
        if(frame==27){
            victim=(Mob)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(key)).create(w);
            victim.setPos(lane.getBottomCenter());
            EventHooks.finalizeMobSpawn(victim,w,w.getCurrentDifficultyAt(lane),MobSpawnType.COMMAND,null);
            victim.setNoAi(true);victim.setNoGravity(true);
            victim.setYRot(180);
            added=w.addFreshEntity(victim);
            double targetY=high?victim.getY()+victim.getBbHeight()*.84:victim.getBoundingBox().getCenter().y;
            pitch=(float)Math.toDegrees(Math.atan2(a.getEyeY()-targetY,4));
            a.setXRot(pitch);before=victim.getHealth();
            if(id<3)result=op.shoot(()->pitch,()->0f).name();
            else{
                var stack=a.getMainHandItem();
                Items.BOW.releaseUsing(stack,w,a,stack.getUseDuration(a)-20);
                result=a.getOffhandItem().getCount()==1?"fired":"empty";
            }
        }
        if(frame!=35)return false;
        var source=victim.getLastDamageSource();
        row("foe","key",key,"gun",guns[id],"added",added,"shot",result,"fired",fired,
            "before",before,"after",victim.getHealth(),"loss",before-victim.getHealth(),
            "high",high,"heads",heads,"hits",hits,"height",victim.getBbHeight(),"width",victim.getBbWidth(),"eye",victim.getEyeHeight(),
            "custom",com.tacz.guns.config.util.HeadShotAABBConfigRead.getAABB(ResourceLocation.parse(key))!=null,
            "gone",victim.isRemoved(),"owned",source!=null&&source.getEntity()==a);
        if(id<3)op.aim(false);
        victim.discard();
        w.getEntitiesOfClass(net.minecraft.world.entity.projectile.Projectile.class,new AABB(lane).inflate(9))
                .stream().filter(x->x.getOwner()==a).forEach(Entity::discard);
        return n==mobs.size()*4-1;
    }
    int hits,heads;
    void critical(com.tacz.guns.api.event.common.EntityHurtByGunEvent.Post e){
        if(e.getAttacker()==shooter&&e.getHurtEntity()==victim){hits++;if(e.isHeadShot())heads++;}
    }
    LivingEntity shooter;
    void launch(com.tacz.guns.api.event.common.GunFireEvent e){if(e.getShooter()==shooter)fired++;}
}
