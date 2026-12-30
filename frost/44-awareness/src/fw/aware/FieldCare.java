package fw.aware;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.entity.living.*;
import northatlas.AtlasPoints;
import static fw.aware.Chapters.*;
import static fw.aware.Mastery.*;
import static fw.aware.Alchemy.*;
import java.util.*;

@EventBusSubscriber(modid="frosteye")
public final class FieldCare {
    record Exam(LivingEntity x,long end){}
    record Wounded(Vec3 at,long end,DamageSource cause){}
    record Cast(LivingEntity x,long start,int id,int mask){}
    record Course(ServerPlayer healer,long start,int ticks,float hp,boolean wrap){}
    static final Map<ServerPlayer,Exam> exams=new IdentityHashMap<>();
    static final Map<ServerPlayer,Wounded> wounded=new IdentityHashMap<>();
    static final Map<ServerPlayer,Cast> helping=new IdentityHashMap<>();
    static final Map<LivingEntity,Course> courses=new IdentityHashMap<>();
    static boolean down(ServerPlayer p){return wounded.containsKey(p);}
    static boolean helping(ServerPlayer p){return helping.containsKey(p);}
    static void stopBleed(LivingEntity x){
        x.getPersistentData().remove("fwBleed");x.getPersistentData().remove("fwBleedAt");
    }
    static boolean accessible(ServerPlayer p,LivingEntity x){
        return x!=p&&ally(p,x)&&x.distanceToSqr(p)<=9.01&&p.hasLineOfSight(x)&&!Smoke.blocked(p,x);
    }
    static boolean kit(ServerPlayer p,ItemStack kit){
        long t=now(p);
        if(Alchemy.state(p).getLong("medKit")>t)return reject(p,"Аптечка ещё не готова");
        if(kit.is(Supplies.BALM.get())){
            if(courses.containsKey(p)||p.getHealth()>=p.getMaxHealth())return reject(p,"Лечение не требуется");
            courses.put(p,new Course(p,t,80,4,false));
        }else if(!kit.is(Supplies.ANTIDOTE.get())||!p.removeEffect(MobEffects.POISON))return reject(p,"Нет отравления");
        kit.shrink(1);Alchemy.state(p).putLong("medKit",t+400);
        Reactions.flash(p,3,false);ChapterFX.at(p,SATCHEL,ChapterFX.AURA,p.position(),23,0);
        return true;
    }
    static boolean hasKit(ServerPlayer p,boolean consume){
        int i=find(p,Supplies::kit);
        if(i>=0){if(consume)p.getInventory().getItem(i).shrink(1);return true;}
        var inventory=Alchemy.state(p);
        for(int k=0;k<9*Alchemy.r(p,7);k++){
            String key="bag"+k;if(!inventory.contains(key))continue;
            var s=ItemStack.parseOptional(p.registryAccess(),inventory.getCompound(key));
            if(!Supplies.kit(s))continue;
            if(consume){
                s.shrink(1);if(s.isEmpty())inventory.remove(key);else inventory.put(key,s.save(p.registryAccess()));
            }
            return true;
        }
        return false;
    }
    static void examine(ServerPlayer p,LivingEntity x){
        exams.put(p,new Exam(x,now(p)+120));
        ChapterFX.mark(p,CHECK,ChapterFX.SIGHT,x,120,0,p.getEyePosition(),x.getEyePosition());report(p,x);
    }
    static void report(ServerPlayer p,LivingEntity x){
        Cloak.msg(p,"Не хватает "+(int)Math.ceil(x.getMaxHealth()-x.getHealth())+" HP"+
           (x.getPersistentData().getLong("fwBleed")>now(p)?" · кровь":"")+(x.hasEffect(MobEffects.POISON)?" · яд":"")+
           (x.hasEffect(MobEffects.WEAKNESS)?" · слабость":""));
    }
    static boolean treat(ServerPlayer p,LivingEntity x,ItemStack item){
        if(!accessible(p,x)||!free(p)||x instanceof ServerPlayer sp&&down(sp))return false;
        int kind=Alchemy.id(item);
        if(kind==3||kind==7){
            if(data(item).getInt("second")!=0||r(p,kind==3?6:3)<1)return false;
            if(kind==3){
                if(x instanceof ServerPlayer q)return Elixir.help(p,q,item,false);
                if(x.getHealth()>=x.getMaxHealth())return false;
                x.heal(r(p,6)==1?4:6);stopBleed(x);
            }else if(!x.removeEffect(MobEffects.POISON))return false;
            Trials11.medic(p,x,kind);Elixir.consume(p,item,true);ChapterFX.hit(p,CHECK,x);return true;
        }
        if(item.isEmpty()&&p.isShiftKeyDown()&&has(p,CHECK)){examine(p,x);return true;}
        if(!item.is(Supplies.BANDAGE.get())||!has(p,WRAP))return false;
        var exam=exams.get(p);
        if(exam==null||exam.x!=x||exam.end<=now(p))return reject(p,"Сначала осмотрите союзника пустой рукой в приседе");
        if(courses.containsKey(x)||x.getHealth()>=x.getMaxHealth()&&x.getPersistentData().getLong("fwBleed")<=now(p))return false;
        helping.put(p,new Cast(x,now(p),WRAP,2));
        ChapterFX.send(p,WRAP,ChapterFX.LINK,x,12,0,p.getEyePosition(),x.getBoundingBox().getCenter());
        return true;
    }
    public static boolean medicalGesture(PlayerInteractEvent e,Entity target){
        if(!(e.getEntity() instanceof ServerPlayer p)||!(target instanceof ServerPlayer q)||!p.isShiftKeyDown()||
            e.getHand()!=InteractionHand.MAIN_HAND||p==q)return false;
        if(!down(p)&&!down(q)){
            ItemStack hand=p.getMainHandItem();
            boolean check=hand.isEmpty()&&has(p,CHECK);
            if(!check&&!(hand.is(Supplies.BANDAGE.get())&&has(p,WRAP)))return false;
            if(!Aim.allied(p,q)||!AtlasPoints.canUse(p))return false;
            if(accessible(p,q))treat(p,q,hand);
            else Cloak.msg(p,"Для помощи подойдите к союзнику на 3 блока");
        }
        if(e instanceof PlayerInteractEvent.EntityInteract a){a.setCanceled(true);a.setCancellationResult(InteractionResult.SUCCESS);}
        else if(e instanceof PlayerInteractEvent.EntityInteractSpecific a){a.setCanceled(true);a.setCancellationResult(InteractionResult.SUCCESS);}
        return true;
    }
    @SubscribeEvent(priority=EventPriority.HIGH) public static void interact(PlayerInteractEvent.EntityInteract e){
        if(!(e.getEntity() instanceof ServerPlayer p)||e.getHand()!=InteractionHand.MAIN_HAND||!(e.getTarget() instanceof LivingEntity x))return;
        if(treat(p,x,e.getItemStack())){
            e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);
        }
    }
    static boolean prevent(ServerPlayer p,DamageSource src){
        if(src.is(DamageTypes.FELL_OUT_OF_WORLD)||src.is(DamageTypes.GENERIC_KILL)||down(p)||!canFall(p)||
            Alchemy.state(p).getLong("fallenUntil")>now(p))return false;
        var medics=p.serverLevel().players().stream().filter(m->m!=p&&p.distanceToSqr(m)<=36&&Aim.allied(m,p)&&
            !down(m)&&AtlasPoints.canUse(m)&&assigned(m,RESCUE)&&left(m,RESCUE)<=0&&m.hasLineOfSight(p)).toList();
        if(medics.isEmpty())return false;
        p.setHealth(1);p.stopUsingItem();p.closeContainer();p.stopRiding();p.setSprinting(false);p.setDeltaMovement(Vec3.ZERO);
        Alchemy.state(p).putLong("fallenUntil",now(p)+3600);
        Alchemy.state(p).putLong("rescuePending",now(p)+100);
        wounded.put(p,new Wounded(p.position(),now(p)+100,src));
        for(var m:medics){
            Cloak.msg(m,"Союзник ранен · подойдите и удерживайте навык");
            ChapterFX.mark(m,RESCUE,ChapterFX.SIGHT,p,100,1,m.position(),p.position());
        }
        ChapterFX.at(p,RESCUE,ChapterFX.AURA,p.position(),100,1);
        return true;
    }
    @SubscribeEvent(priority=EventPriority.LOW) public static void fatal(LivingDeathEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||down(p))return;
        // The game has already tried the off-hand totem before dispatching LivingDeathEvent.
        if(Blades11.last(p,e.getSource())||prevent(p,e.getSource()))e.setCanceled(true);
    }
    static boolean rescue(ServerPlayer p){
        ServerPlayer best=null;
        for(var x:wounded.keySet())if(accessible(p,x)&&(best==null||p.distanceToSqr(x)<p.distanceToSqr(best)))best=x;
        if(best==null)return reject(p,"Подойдите к раненому союзнику на 3 блока");
        if(!hasKit(p,false))return reject(p,"Нужна аптечка в сумке или инвентаре");
        for(int slot=0;slot<3;slot++)if(Loadout.get(p,slot)==RESCUE){
            helping.put(p,new Cast(best,now(p),RESCUE,4<<slot));
            ChapterFX.send(p,RESCUE,ChapterFX.LINK,best,40,0,p.getEyePosition(),best.getBoundingBox().getCenter());
            return true;
        }
        return false;
    }
    static void interrupt(ServerPlayer p){
        var c=helping.remove(p);if(c!=null){Cloak.msg(p,"Помощь прервана");ChapterFX.at(p,c.id,ChapterFX.END,p.position(),1,0);}
    }
    @SubscribeEvent public static void hit(LivingDamageEvent.Post e){
        if(e.getNewDamage()<=0)return;
        LivingEntity x=e.getEntity();
        if(x instanceof ServerPlayer p)interrupt(p);
        var c=courses.get(x);if(c!=null&&c.wrap)courses.remove(x);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void restrict(LivingIncomingDamageEvent e){
        if(e.getSource().getEntity() instanceof ServerPlayer q&&down(q))e.setCanceled(true);
        if(e.getEntity() instanceof ServerPlayer p&&down(p)&&!e.getSource().is(DamageTypes.FELL_OUT_OF_WORLD)&&!e.getSource().is(DamageTypes.GENERIC_KILL))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void attack(AttackEntityEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&down(p))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void block(PlayerInteractEvent.RightClickBlock e){if(e.getEntity() instanceof ServerPlayer p&&down(p))e.setCanceled(true);}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void item(PlayerInteractEvent.RightClickItem e){if(e.getEntity() instanceof ServerPlayer p&&down(p))e.setCanceled(true);}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void touch(PlayerInteractEvent.EntityInteract e){if(e.getEntity() instanceof ServerPlayer p&&down(p))e.setCanceled(true);}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void mine(PlayerInteractEvent.LeftClickBlock e){if(e.getEntity() instanceof ServerPlayer p&&down(p))e.setCanceled(true);}
    static void tick(ServerPlayer p,long t){
        if(!down(p)&&Alchemy.state(p).contains("rescuePending")){
            Alchemy.state(p).remove("rescuePending");p.hurt(p.damageSources().genericKill(),Float.MAX_VALUE);return;
        }
        var w=wounded.get(p);
        if(w!=null){
            p.stopUsingItem();p.setHealth(1);p.setDeltaMovement(Vec3.ZERO);
            if(p.position().distanceToSqr(w.at)>.016)p.connection.teleport(w.at.x,w.at.y,w.at.z,p.getYRot(),p.getXRot());
            if(p.containerMenu!=p.inventoryMenu)p.closeContainer();
            if(t%5==0)Cloak.msg(p,"Ждите медика · "+(w.end-t+19)/20+" с");
            if(t>=w.end){wounded.remove(p);Alchemy.state(p).remove("rescuePending");p.invulnerableTime=0;p.hurt(w.cause,Float.MAX_VALUE);}
            return;
        }
        var exam=exams.get(p);
        if(exam!=null){
            if(t>=exam.end||!accessible(p,exam.x))exams.remove(p);
            else if(t%10==0&&!helping(p))report(p,exam.x);
        }
        var a=helping.get(p);
        if(a!=null){
            int span=a.id==RESCUE?40:10;
            if(!accessible(p,a.x)||t>a.start+4&&!held(p,a.mask)||p.containerMenu!=p.inventoryMenu||
               a.id==WRAP&&(!p.getMainHandItem().is(Supplies.BANDAGE.get())||courses.containsKey(a.x))||
               a.id==RESCUE&&(!wounded.containsKey(a.x)||!assigned(p,RESCUE)||!hasKit(p,false))){
                interrupt(p);return;
            }
            if(t>=a.start+span){
                helping.remove(p);
                if(a.id==WRAP){
                    p.getMainHandItem().shrink(1);stopBleed(a.x);exams.remove(p);
                    courses.put(a.x,new Course(p,t,120,rankOf(p,WRAP)==2?6:4,true));
                    ChapterFX.hit(p,WRAP,a.x);
                }else if(a.x instanceof ServerPlayer q&&hasKit(p,true)){
                    wounded.remove(q);Alchemy.state(q).remove("rescuePending");q.setHealth(Math.min(4,q.getMaxHealth()));
                    ChapterFX.at(q,RESCUE,ChapterFX.END,q.position(),1,0);
                    stopBleed(q);start(p,RESCUE);ChapterFX.hit(p,RESCUE,q);sound(p,RESCUE);
                }
            }
        }
        if(!courses.isEmpty())courses.entrySet().removeIf(entry->{
            var c=entry.getValue();var x=entry.getKey();
            if(c.healer!=p)return false;
            if(!x.isAlive()||x.level()!=p.level()||wounded.containsKey(x))return true;
            if(t>c.start&&(t-c.start)%20==0){
                x.heal(c.hp*20/c.ticks);ChapterFX.hit(p,c.wrap?WRAP:SATCHEL,x);
            }
            return t>=c.start+c.ticks;
        });
    }
    static void forget(ServerPlayer p){
        exams.remove(p);wounded.remove(p);helping.remove(p);
        courses.entrySet().removeIf(e->e.getKey()==p||e.getValue().healer==p);
        if(!p.isAlive())Alchemy.state(p).remove("rescuePending");
    }
}
