package qa.skills;
import java.util.*;
import static qa.skills.Probe.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import com.tacz.guns.api.entity.*;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.util.HitboxHelper;
import com.tacz.guns.api.event.common.GunFireEvent;

/** Reproduce the 10 block P01 fixture and model continuous trigger requests.
 * Scripts movement and input only. Movement stops at real contact or death.
 * Separate frame-0/4/8 series uses P01 hip fire without continuous requests. */
final class Approach implements Trial.Extra {
    record C(String gun,String mode,int run) {}
    ArrayDeque<C> jobs=new ArrayDeque<>();
    Trial t;
    Trial.Guest user,other;
    C c;
    IGunOperator op;
    ItemStack gun; IGun api;
    int frame,shots,down,close,attempt,slot;
    float dealt,returned;
    Vec3 origin=Trial.SITE.offset(6,0,1).getBottomCenter();
    final List<Integer> timings=new ArrayList<>(),when=new ArrayList<>();
    final List<Float> hits=new ArrayList<>();
    final Set<String> results=new LinkedHashSet<>();
    void fired(GunFireEvent e){if(c!=null&&e.getShooter()==user){timings.add(frame);shots++;}}
    void damage(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e){
        if(c==null||e.getEntity()!=other||e.getSource().getEntity()!=user||e.getNewDamage()<=0)return;
        dealt+=e.getNewDamage();hits.add(e.getNewDamage());when.add(frame);
    }
    void cover(boolean yes){
        if(!c.mode.equals("cover"))return;
        for(int y=0;y<3;y++)t.w.setBlock(Trial.SITE.offset(6,y,6),(yes?Blocks.STONE:Blocks.AIR).defaultBlockState(),3);
    }
    void reset()throws Exception{
        c=jobs.remove();
        boolean flip=c.run%2==0;
        user=flip?t.c:t.a;other=flip?t.a:t.c;
        t.clearDeck();
        t.b.setPos(origin.add(-4,0,1));
        frame=-32;shots=attempt=0;down=close=-1;dealt=returned=0;
        timings.clear();hits.clear();when.clear();results.clear();
        for(var p:List.of(user,other)){
            p.stopUsingItem();p.armor(false);p.getInventory().clearContent();
            p.removeAllEffects();p.ready();t.clear(p);
            if(!p.isAlive())throw new IllegalStateException("Expired fixture");
            p.getFoodData().setFoodLevel(13);p.setXRot(0);
        }
        user.setPos(origin);other.setPos(origin.add(0,0,10));
        user.setYRot(0);user.setYHeadRot(0);
        other.setYRot(180);other.setYHeadRot(180);
        user.setOldPosAndRot();other.setOldPosAndRot();
        other.armor(c.mode.equals("diamond"));
        if(c.mode.equals("iron")){
            other.wear(EquipmentSlot.HEAD,Items.IRON_HELMET);other.wear(EquipmentSlot.CHEST,Items.IRON_CHESTPLATE);
            other.wear(EquipmentSlot.LEGS,Items.IRON_LEGGINGS);other.wear(EquipmentSlot.FEET,Items.IRON_BOOTS);
        }
        t.setSword(other,Items.DIAMOND_SWORD);
        if(c.mode.equals("shield"))other.faceShield();
        cover(true);
        slot=switch(c.gun){case "glock_17"->17;case "sks_tactical"->10;default->5;};
        gun=GunItemBuilder.create().setId(ResourceLocation.parse("tacz:"+c.gun)).setAmmoCount(slot-1)
            .setAmmoInBarrel(true).setFireMode(FireMode.SEMI).build(t.w.registryAccess());
        user.setItemInHand(InteractionHand.MAIN_HAND,gun);api=(IGun)gun.getItem();
        op=IGunOperator.fromLivingEntity(user);op.initialData();op.draw(user::getMainHandItem);
    }
    void step(){
        if(!other.isAlive()){down=frame;return;}
        boolean fixed=c.mode.equals("p01");
        if((!fixed||frame==0||frame==4||frame==8)&&(!c.mode.equals("late")||frame>=8)){
            double dz=other.getZ()-user.getZ(),dx=other.getX()-user.getX();
            float pitch=(float)Math.toDegrees(Math.atan2(.70,Math.max(1,Math.hypot(dx,dz))));
            float yaw=-(float)Math.toDegrees(Math.atan2(dx,dz));
            user.setXRot(pitch);user.setYRot(yaw);
            if(c.gun.equals("m870")&&!api.hasBulletInBarrel(gun)&&!op.getSynIsBolting())op.bolt();
            results.add(op.shoot(()->pitch,()->yaw).name());attempt++;
        }
        double step=c.mode.equals("walk")?.215:.28;
        if(c.mode.equals("shield")){
            if(frame<13)step=.043;
            if(frame==13){other.stopUsingItem();t.setSword(other,Items.DIAMOND_SWORD);}
        }
        if(c.mode.equals("cover")){
            if(frame<13)return;
            if(frame<18){other.move(MoverType.SELF,new Vec3(step,0,0));return;}
        }
        other.move(MoverType.SELF,new Vec3(0,0,-step));
        if(other.distanceTo(user)<=2.8 && other.canInteractWithEntity(user,0)&&other.hasLineOfSight(user)){
            close=frame;other.readyForAttack();
            float before=user.getHealth();other.attack(user);returned=before-user.getHealth();
        }
    }
    public boolean run(Trial trial,int tick)throws Exception{
        if(tick==0){
            t=trial;
            var mark=Trial.SITE.offset(6,0,1);
            for(var p:net.minecraft.core.BlockPos.betweenClosed(mark.offset(-2,-1,-1),mark.offset(2,3,11)))
                t.w.setBlock(p,(p.getY()<mark.getY()?Blocks.SEA_LANTERN:Blocks.AIR).defaultBlockState(),2);
            var bus=NeoForge.EVENT_BUS;bus.addListener(this::fired);bus.addListener(this::damage);
            for(int i=1;i<=8;i++)jobs.add(new C("glock_17","p01",i));
            for(String m:List.of("open","iron","shield","diamond","cover","late","walk"))
                for(int i=1;i<=(m.equals("open")?8:2);i++)
                    for(String id:List.of("glock_17","sks_tactical","m870"))jobs.add(new C(id,m,i));
        }
        if(tick<64)return false;
        if(c==null)reset();
        if(other.invulnerableTime>0)other.invulnerableTime--;
        if(other.hurtTime>0)other.hurtTime--;
        if(other.isAlive())other.updateEffects();
        if(frame<0)other.setPos(origin.add(0,0,10));
        user.doTick();user.setPos(origin);user.setDeltaMovement(Vec3.ZERO);
        HitboxHelper.onPlayerTick(other);
        if(frame==-18&&!c.mode.equals("p01"))op.aim(true);
        if(frame>=0&&down==-1&&close==-1)step();
        if(down<0&&close<0&&frame<85 || (close>=0&&frame<close+4)){frame++;return false;}
        row("approach","gun",c.gun,"mode",c.mode,"run",c.run,"death",down,"close",close,
            "counter",returned,"shots",shots,"attempts",attempt,"hp",other.getHealth(),"hits",hits,"total",dealt,
            "times",timings,"contacts",when,"outcomes",results,"armor",other.getArmorValue(),
            "ammo",slot-api.getCurrentAmmoCount(gun)-(api.hasBulletInBarrel(gun)?1:0));
        cover(false);op.aim(false);c=null;
        return jobs.isEmpty();
    }
}
