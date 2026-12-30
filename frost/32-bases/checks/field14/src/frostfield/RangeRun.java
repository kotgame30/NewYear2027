package frostfield;

import frostbases.PracticeBench;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;

/** Walk a real, ordinary-sized monster through the real hazard. No spoofed
 * hits, health changes, aim assistance, invulnerability resets or teleports
 * while it runs. The observer remains behind a physical wall. */
final class RangeRun {
    private RangeRun(){}
    private static Pillager subject;
    private static PracticeBench.Run meter;
    private static boolean crossing,iron;
    private static int wait,age,tail;
    private static long start;
    private static double distance;
    private static String score="",kind="";
    static void purge(ServerPlayer p){
        for(var e:p.serverLevel().getEntitiesOfClass(Pillager.class,Plots.get("lane").volume()))
            if(e.getTags().contains("field15_target"))e.discard();
    }
    static void start(ServerPlayer p,String id,boolean cross,boolean armour){
        kind=id;crossing=cross;iron=armour;
        wait=22;age=0;tail=0;score="Подготовка забега…";
    }
    static String score(){return score;}
    static void clear(){
        subject=null;meter=null;wait=age=tail=0;score="";
    }
    static void stop(ServerPlayer p){
        if(subject!=null)subject.discard();
        if(meter!=null)PracticeBench.measure(p,null);
        clear();
    }
    static Pillager runner(ServerPlayer p,boolean iron){
        var level=p.serverLevel();
        var e=EntityType.PILLAGER.create(level);
        if(e==null)return null;
        // NoAI also suppresses vanilla travel(). Suppress decision making
        // only, so speed, collisions, knockback and the armour calculation
        // are all the ordinary server's, and the subject actually runs.
        e.removeAllGoals(g->true);
        e.targetSelector.removeAllGoals(g->true);
        e.setPersistenceRequired();e.setCanJoinRaid(false);
        e.addTag("field15_target");
        var max=e.getAttribute(Attributes.MAX_HEALTH);
        if(max!=null)max.setBaseValue(20);
        e.setHealth(e.getMaxHealth());
        if(iron){
            e.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
            e.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
            e.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));
            e.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));
        }
        for(var slot:EquipmentSlot.values())e.setDropChance(slot,0f);
        return e;
    }
    private static void create(ServerPlayer p){
        var level=p.serverLevel();
        var e=runner(p,iron);
        if(e==null){score="Не удалось поставить цель";return;}
        int offset=switch(kind){
            case "gun_railgun"->18;
            case "gun_lancer"->9;
            case "gun_torchjet"->4;
            default->5;
        };
        e.moveTo(crossing?156.5-offset:128.8,61,crossing?13.38:17.5,crossing?0:-90,0);
        if(!level.addFreshEntity(e)){score="Цель недоступна на этой сложности";return;}
        subject=e;distance=0;start=level.getGameTime();meter=PracticeBench.measure(p,e);
        if(meter==null){e.discard();subject=null;score="Проверь установку. Сбрось участок в F6.";}
    }
    static void tick(ServerPlayer p){
        if(wait>0){if(--wait==0)create(p);return;}
        if(subject==null || meter==null)return;
        age++;
        var v=subject.getDeltaMovement();
        distance=Math.max(distance,crossing?subject.getZ()-13.38:subject.getX()-128.8);
        boolean finish=crossing?subject.getZ()>=22.5:subject.getX()>=154;
        if(!finish && subject.isAlive()){
            // Keep the intended running pace. Preserve knockback and the
            // vertical component from actual collision / recoil physics.
            double pace=crossing?.216:.255;
            double vx=crossing?Math.min(v.x,0):v.x<-.04?v.x*.83:pace;
            double vz=crossing?pace:v.z;
            subject.setDeltaMovement(vx,v.y,vz);
        }else if(subject.isAlive())subject.setDeltaMovement(0,v.y,0);
        if(finish)tail++;
        // Allow a moment at the lever. A lateral dash leaves the sector sooner.
        boolean end=!subject.isAlive() || tail>(crossing?8:28) || age>162;
        if(end || age%5==1){
            float taken=Math.max(0,20-subject.getHealth());
            String seen=meter.seen()<0?"—":String.format(Locale.ROOT,"%.2f с",Math.max(0,meter.seen()-start)/20.);
            score=(age>45 && distance<.1)?"Проход перекрыт · сбрось участок в F6":(iron?"Железо":"Без брони")+" · захват "+seen+" · "+meter.shots()+" выстр. · "+meter.hits()+
                " поп. · −"+String.format(Locale.ROOT,"%.1f",taken)+" из 20";
            p.displayClientMessage(Component.literal(score),true);
        }
        if(end){
            System.out.println("FIELD15 RANGE "+kind+" "+(crossing?"cross":"approach")+" "+score+
                " iron="+iron+" blocks="+String.format(Locale.ROOT,"%.2f",distance)+" direct="+meter.loss()+" ticks="+age+" end="+(subject.isAlive()?(finish?"goal":"stopped"):"down"));
            PracticeBench.measure(p,null);
            subject.discard();subject=null;meter=null;
        }
    }
}
