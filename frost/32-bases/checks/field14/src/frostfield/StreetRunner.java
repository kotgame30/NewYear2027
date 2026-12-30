package frostfield;

import frostbases.PracticeBench;
import java.util.Locale;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Pillager;

/** One runner in one lane. Its start, pace and direction are controlled
 * by the range. Acquisition, projectiles, cover, armour, fire, restraints
 * and death belong to vanilla and the mounted equipment. */
final class StreetRunner {
    static final String TAG="street16_target", REDRAW="s16_range_";
    final Street.Bay bay;
    final boolean across,iron;
    private final double gun,center;
    private int age=-16,atEnd,tail;
    private Pillager actor;
    private PracticeBench.Run meter;
    private float lost;
    private double progress;
    private boolean slowed;
    String score;

    StreetRunner(Street.Bay b,boolean across,boolean iron){
        this.bay=b;this.across=across;this.iron=iron;
        gun=b.depth(b.device().getX()+.5);
        center=b.z()+.5;
        score=(across?"Поперёк":"По прямой")+(iron?" · в железе":" · без брони");
    }
    private boolean create(ServerPlayer p){
        actor=RangeRun.runner(p,iron);
        if(actor==null)return false;
        actor.addTag(TAG);
        // Keep the gunner audible on the combined decoy / live lane.
        // He is shooting a practice target, not a chorus of raiders.
        if(bay.key().equals("dummy"))actor.setSilent(true);
        // Keep the crossing clear of pillars and the deep end of the water tray.
        double u=across?switch(bay.key()){
            case "railgun","lancer"->7;
            case "ambuscade"->8;
            case "torchjet"->6;
            case "dummy"->3;
            default->5;
        }:1.25;
        actor.moveTo(bay.x()+.5+bay.side()*u,61,across?center-4.9:center,across?0:bay.yaw(),0);
        if(!p.serverLevel().noCollision(actor) || !p.serverLevel().addFreshEntity(actor))return false;
        meter=PracticeBench.observe(p,bay.device(),actor);
        return meter!=null || bay.key().equals("sentry");
    }
    boolean step(ServerPlayer p){
        if(tail>0)return --tail==0;
        if(++age<0)return false;
        if(age==0 && !create(p)){
            score="Не удалось поставить цель. Освободи полосу.";
            release();
            return true;
        }
        var e=actor;
        if(e==null)return true;
        var slow=e.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        slowed|=slow!=null;
        // The dry demonstration and the live sample share stand 29.
        // On the short live lane the runner walks into the paired barrels,
        // or sprints across a one-block gap between two solid shields.
        double pace=bay.key().equals("dummy")?(across?.34:.145):(across?.216:.28);
        if(slow!=null)pace*=Math.max(.15,1-.15*(1+slow.getAmplifier()));
        progress=Math.max(progress,across?e.getZ()-center+4.9:bay.depth(e.getX())-1.25);
        boolean arrived=across?e.getZ()>=center+4.55:bay.depth(e.getX())>=gun-1.25;
        var v=e.getDeltaMovement();
        if(e.isAlive() && !arrived){
            double vx=v.x*bay.side();
            if(vx<-.045)vx*=.86;
            else vx=across?0:pace;
            e.setDeltaMovement(vx*bay.side(),v.y,across?pace:v.z);
        }else if(e.isAlive())e.setDeltaMovement(0,v.y,0);
        if(arrived)atEnd++;
        lost=Math.max(lost,Math.max(0,20-e.getHealth()));
        boolean end=!e.isAlive() || age>=155 || atEnd>(across?8:25) ||
            !Plots.get(bay.sheet()).volume().inflate(.5).contains(e.position());
        if(age%4==0 || end){
            String state=!e.isAlive()?"Сбит":arrived?"Финиш":end?"Задержан":"Бежит";
            String impact=meter!=null?meter.hits()+" поп.":slowed?"Замедлен":"Без замедления";
            if(progress<.23 && age>35)state="Упёрся";
            if(bay.key().equals("dummy") && meter!=null){
                String mark=meter.shots()>0?"Выстрелов "+meter.shots():meter.seen()>=0?"Был захват":"Вне прицела";
                score=mark+" · "+(meter.shots()>0?"попаданий "+meter.hits():end?"без выстрела":state);
            }else score=state+" · "+impact+" · −"+String.format(Locale.ROOT,"%.1f",lost/2).replace('.',',')+" ♥";
        }
        if(end){
            release();
            tail=bay.key().equals("dummy")?32:15;
        }
        return false;
    }
    void release(){
        if(actor!=null && !actor.isRemoved())actor.discard();
        actor=null;meter=null;
    }
}
