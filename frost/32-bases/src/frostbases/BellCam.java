package frostbases;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import static frostbases.PowerType.*;
import static frostbases.EquipmentSeries.Signal.*;

/** A replaceable striker for the existing mechanical bell. It has no signal
 * output or detector and cannot generate an incident, even when hand-pulled. */
final class BellCam {
    private BellCam(){}
    static boolean use(Station f,ServerPlayer p,ItemStack held,BlockHitResult h){
        if(h==null || !p.containerMenu.getCarried().isEmpty() || p.isShiftKeyDown())return false;
        if(Part.ESCAPEMENT.is(held)){
            if(!f.owner(p) || f.service().reserved(f.at) || !f.n.livePort() ||
                !Part.ESCAPEMENT.clean(held) || held!=p.getMainHandItem())return true;
            if(f.cam){f.hint(p,"Кулачок уже на оси. Снять его можно на панели звонка.");return true;}
            if(PhysicalPanel.repeating(f.n,p,83))return true;
            f.cam=true;f.tipped=false;
            if(!p.isCreative())held.shrink(1);
            f.n.persist();f.n.sound(LATCH);
            f.hint(p,"Вместо звона слышны шаги. Для пробы потяни нижнее кольцо.");
            return true;
        }
        if(!f.cam || !held.isEmpty() || h.getDirection()!=f.n.front())return false;
        var pt=ControlFace.project(f.at,f.n.front(),p.getEyePosition(),h.getLocation(),7.4-(f.n.lined()?f.type.insetShift():0));
        if(!pt.disc(3.4,3.8,2.7))return false;
        boolean owner=f.owner(p);
        if(!owner && !f.n.maySabotage(p) || !f.n.livePort() || !f.live ||
            f.service().reserved(f.at) || f.service().paused())return true;
        var eye=p.getEyePosition();
        var ray=h.getLocation().subtract(eye);
        if(ray.lengthSqr()>Math.pow(p.blockInteractionRange()+.14,2))return true;
        var test=f.level().clip(new ClipContext(eye,h.getLocation().add(ray.normalize().scale(.08)),
            ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        if(test.getType()!=HitResult.Type.BLOCK || !test.getBlockPos().equals(f.at) || test.getLocation().distanceToSqr(h.getLocation())>.02)return true;
        long time=f.level().getGameTime();
        if(time<f.lastRing || PhysicalPanel.repeating(f.n,p,84))return true;
        if(f.tipped){
            if(owner){
                f.tipped=false;f.n.persist();f.n.sound(LATCH);
                f.hint(p,"Пружина взведена. Кольцо вернулось на место.");
            }else f.hint(p,"Кольцо провисло. Пружина спущена.");
        }else{
            f.strike(time);
            f.tipped=true;f.n.persist();
        }
        return true;
    }
    static boolean eject(Station f,ServerPlayer p){
        if(!f.cam || !f.owner(p) || !f.n.livePort() || f.service().reserved(f.at) ||
            f.level().getGameTime()<f.lastRing)return false;
        f.cam=false;f.tipped=false;
        f.n.persist();f.n.sound(LATCH);
        Fittings.give(p,Part.ESCAPEMENT.stack());
        return true;
    }
    static void pack(Station f,ItemStack kit){
        if(f.cam)CustomData.update(DataComponents.CUSTOM_DATA,kit,t->{
            t.putBoolean("striker",true);
            if(f.tipped)t.putBoolean("looseRing",true);
        });
    }
    static void unpack(Station f,ItemStack kit){
        var bag=kit.get(DataComponents.CUSTOM_DATA);
        if(bag==null)return;
        var t=bag.copyTag();
        f.cam=t.getBoolean("striker");f.tipped=f.cam && t.getBoolean("looseRing");
    }

    /** Test one real, live contact and its wired receivers. Never synthesize a
     * detector edge, redstone level, radio message, journal entry or raid. */
    static boolean continuity(Station f,ServerPlayer p){
        if(f.type!=TRIP || !f.owner(p) || !f.n.livePort() || f.service().reserved(f.at) ||
            f.service().paused() || f.clock()<f.nextProbe)return false;
        f.nextProbe=f.clock()+32;
        Sensors.survey(f,p);
        long now=f.level().getGameTime();
        int linked=0,rang=0;
        if(f.live && !f.fault() && f.contactDoor!=null && f.group!=null){
            for(var bell:f.group.posts)if(bell.type==BELL && bell.linked(f)){
                linked++;
                if(!bell.live || bell.fault() || !bell.n.livePort() || now<bell.lastRing || now<bell.nextChime)continue;
                // Separate debounce. A real alarm always has priority.
                bell.nextChime=now+28;
                bell.n.ringBell(true);
                rang++;
            }
        }
        f.probeText=!f.live?"Включи концевик и проверь крепление.":
            f.contactDoor==null || f.fault()?"Язычок не видит створку. Освободи место под ним.":
            linked==0?"Створка найдена. Проверь кабель сзади и номер линии звонка.":
            rang==0?"Связь есть. Звонок занят или отключён.":
            "Цепь исправна. Отозвались звонки · "+rang+" из "+linked+".";
        f.probeUntil=f.clock()+140;
        f.hint(p,f.probeText);return true;
    }
}
