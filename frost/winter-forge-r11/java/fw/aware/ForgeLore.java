package fw.aware;

import static fw.aware.NorthArms.*;
import static fw.aware.Chapters.*;
import static fw.aware.Signatures.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import northatlas.AtlasPoints;

/** The elemental weapons spend R11 resources at the moment of a valid cast. */
@EventBusSubscriber(modid="frosteye")
public final class ForgeLore {
    static final class Field{
        List<Vec3> ridge;
        Vec3 sun,ring;int strength;boolean wake;
        long expires,after;
        Eidolon fed;int debt;
        final Set<UUID> crossed=new HashSet<>();
    }
    static int value(State s,int i){
        var m=Magic.active.get(s.p);if(m==null)return 0;
        if(i==19)return m.starUntil>m.now()&&m.star!=null?Integer.bitCount(m.light.feathers):0;
        if(Aim.live(s.p,m.wolf)&&m.wolf.remaining()>0)return 1;
        if(!Aim.live(s.p,m.keeper)||m.keeper.remaining()<=0)return 0;
        return m.keeper.kind()==Eidolon.CROW?2:3;
    }
    static boolean path(ServerPlayer p,Vec3 from,Vec3 to){
        return Melee.clear(p,from,to)&&Fields.wall(p.level(),from,to)==null;
    }
    static Vec3 floor(Magic m,Vec3 pos){
        var p=m.p;
        Vec3 floor=Aim.floor(p,pos,.85,1.22);
        if(floor==null)for(var bridge:m.bridge)
            if(bridge.owner==p&&!bridge.isRemoved()&&bridge.remaining()>0&&bridge.distanceToSqr(pos)<1.17){
                floor=bridge.position().add(0,.18,0);break;
            }
        if(!room(p,floor)||!Aim.dry(p,floor,.44,1.67)||!path(p,p.getEyePosition(),floor.add(0,.63,0)))return null;
        return floor;
    }
    static boolean rise(State s,boolean plus){
        var p=s.p;var f=s.field;
        if(f.ridge!=null)return crack(s);
        if(!p.onGround()||!room(p,p.position()))return reject(p,"Лёд должен вырасти на открытой земле");
        var m=Magic.of(p);var v=face(p);var side=new Vec3(v.z,0,-v.x);
        var cells=new ArrayList<Vec3>();
        for(int k=0;k<6;k++){
            var at=floor(m,p.position().add(v.scale(1.37+k*1.12)));
            if(at==null)break;cells.add(at);
        }
        if(cells.size()<2)return reject(p,"Путь для гряды слишком короткий");
        if(plus){
            Vec3 tip=cells.getLast();
            for(int j=1;j<=2;j++)for(int k:new int[]{-1,1}){
                var b=floor(m,tip.add(side.scale(j*k*1.16)).add(v.scale(j*.37)));
                if(b!=null)cells.add(b);
            }
        }
        f.ridge=cells;s.until[15]=now(p)+102;s.count[15]=cells.size();delay(p,15,320);
        var seen=new HashSet<UUID>();
        for(int j=0;j<cells.size();j++){
            int k=j;
            s.later(1+j,()->{
                if(f.ridge!=cells)return;
                var at=cells.get(k);if(!room(p,at))return;
                scene(p,null,15,FIELD_FX,k,101-k,at,at.add(v));
                for(var foe:Aim.around(p,at,1.13,7,null))if(seen.add(foe.getUUID())){
                    if(harm(p,foe,3)>0){slow(p,foe,40);Weave.crack(m,foe);}
                }
            });
        }
        scene(p,null,15,CAST,cells.size(),15,p.position(),cells.getLast());
        chime(p,SoundEvents.GLASS_PLACE,.62f);return true;
    }
    static void shatter(Magic m,Vec3 pos){
        var p=m.p;
        for(var it=m.bridge.iterator();it.hasNext();){
            var bridge=it.next();
            if(bridge.owner==p&&!bridge.isRemoved()&&bridge.distanceToSqr(pos)<2.57){
                it.remove();scene(p,null,15,REPEAT,1,16,bridge.position(),bridge.position().add(0,1,0));bridge.discard();
            }
        }
        if(m.field!=null&&m.field.at.distanceToSqr(pos)<6.26&&Melee.clear(p,pos.add(0,.34,0),m.field.at.add(0,.34,0))){
            var at=m.field.at;m.field.clear(m);m.field=null;Omen.stop(p,null,154);
            ChapterFX.at(p,POWDER,ChapterFX.END,at,1,0);
            scene(p,null,15,REPEAT,2,18,at,at.add(0,2,0));
            for(var x:Aim.around(p,at,2.4,8,null))harm(p,x,2.4);
        }
        var ice=NorthIce.records.get(p);
        if(ice!=null&&ice.crest!=null&&ice.crest.at.distanceToSqr(pos)<4.03){
            ChapterFX.at(p,CITADEL,ChapterFX.BREAK,ice.crest.at,12,0);ice.crest=null;
        }
    }
    static boolean crack(State s){
        var p=s.p;var f=s.field;var r=f.ridge;
        if(r==null||s.until[15]<=now(p))return false;
        if(s.until[15]-now(p)>90)return reject(p,"Дай пикам подняться");
        var m=Magic.of(p);
        s.until[15]=0;s.count[15]=0;f.ridge=null;
        var seen=new HashSet<UUID>();int k=0;
        for(Vec3 at:r){
            int n=k++;
            s.later(1+n*2,()->{
                if(!room(p,at))return;
                scene(p,null,15,END,n,17,at,at.add(0,2,0));
                shatter(m,at);
                for(var x:Aim.around(p,at,1.93,8,null))if(seen.add(x.getUUID())){
                    boolean chilled=m.crack(x)>now(p);
                    if(chilled)Weave.shatter(m,x);
                    harm(p,x,chilled?5.5:3.75);shove(p,x,x.position().subtract(at),.28,.25);
                }
                if(n%2==0)p.level().playSound(null,BlockPos.containing(at),SoundEvents.GLASS_BREAK,SoundSource.PLAYERS,.48f,.78f+n*.094f);
            });
        }
        return true;
    }
    static boolean command(State s,boolean plus){
        var p=s.p;var m=Magic.of(p);var a=Summons.state(p);
        int form=value(s,16);
        if(form==0)return reject(p,"Нужен Призрачный волк, ворон или медведь");
        var spirit=form==1?m.wolf:m.keeper;
        if(a.command!=0||a.morph>m.now()||!Summons.possible(m,spirit)||spirit.remaining()<10)
            return reject(p,"Проверь расстояние, ману и оставшиеся приказы духа");
        LivingEntity x=form==1?spirit.chosen:form==2?Aim.pick(p,14,false,.31):null;
        if(form==1&&(!Aim.enemy(p,x)||spirit.distanceToSqr(x)>64||!spirit.hasLineOfSight(x)))
            return reject(p,"Волку нужен свободный путь к своей добыче");
        if(form==2&&(x==null||!spirit.hasLineOfSight(x)))return reject(p,"Укажи ворону видимого врага");
        boolean strong=plus&&spirit.orders==2;
        long t=m.now();
        spirit.order=t+(form==1?34:160);spirit.orders++;spirit.energy-=15;spirit.motion(14);
        if(form!=1)spirit.imbue(spirit.orders);
        m.spend(Magic.cost(p,10));
        delay(p,16,form==1?32:100);
        if(strong)protection(p,80);
        if(form==1){
            Vec3 from=spirit.position(),goal=x.position();
            Vec3 v=goal.subtract(from).multiply(1,0,1).normalize();
            spirit.getNavigation().stop();
            spirit.setDeltaMovement(v.scale(Math.min(.97,Math.sqrt(from.distanceToSqr(goal))*.38)).add(0,.31,0));
            spirit.hurtMarked=true;
            scene(p,spirit,16,CAST,1,14,from,goal);
            s.later(6,()->{
                if(Aim.live(p,spirit)&&spirit.reach(x,3.2)){
                    harm(p,x,strong?6:3.65);slow(p,x,25);Summons.wolf(spirit,x);
                }
            });
            chime(p,SoundEvents.WOLF_GROWL,1.33f);
        }else if(form==2){
            for(int j=0;j<3;j++){
                int k=j;
                s.later(j*3+1,()->{
                    if(!Aim.live(p,spirit)||!Aim.enemy(p,x))return;
                    Vec3 from=spirit.getEyePosition();
                    var tip=line(p,from,Omen.middle(x));
                    scene(p,spirit,16,k==0?CAST:TRACE,20+k,9,from,tip);
                    if(path(p,from,Omen.middle(x))&&spirit.distanceToSqr(x)<289){
                        harm(p,x,strong?2.45:1.55);if(k==2)slow(p,x,35);
                    }
                });
            }
            chime(p,SoundEvents.PARROT_FLY,1.32f);
        }else{
            Vec3 at=spirit.position();
            scene(p,spirit,16,CAST,3,18,at,at.add(0,2,0));
            for(var foe:Aim.around(p,at,strong?4.1:3.36,8,null)){
                harm(p,foe,strong?6.74:4.36);shove(p,foe,foe.position().subtract(at),.61,.26);
            }
            chime(p,SoundEvents.POLAR_BEAR_WARNING,.84f);
        }
        return true;
    }
    static void fire(ServerPlayer p,LivingEntity x){
        if(!user(p)||wield(p)!=17||x.fireImmune()||x.hasEffect(MobEffects.FIRE_RESISTANCE))return;
        var s=state(p);long t=now(p);
        if(s.field.sun==null&&s.last[17]!=t){s.last[17]=t;ForgeMelee.charge(s,17,3);}
    }
    @SubscribeEvent public static void flame(LivingDamageEvent.Post e){
        if(e.getNewDamage()<=0||!(e.getSource().getEntity() instanceof ServerPlayer p))return;
        if(e.getSource() instanceof Runes.SpellHit h&&!h.residue&&
          (h.spell==58||h.spell==59||h.spell==60||h.spell==62||h.spell==63||h.spell==156))fire(p,e.getEntity());
    }
    static void merge(State s){
        var p=s.p;var f=s.field;var m=Magic.active.get(p);
        if(f.sun==null||m==null||m.sun==null||m.sun.at().distanceToSqr(f.sun)>8.41||
            !Melee.clear(p,f.sun,m.sun.at().add(0,.62,0)))return;
        var old=m.sun;f.strength=Math.min(3,f.strength+old.strength());
        m.sun=null;Omen.stop(p,null,SUN);
        scene(p,null,17,ALTER,f.strength,12,old.at(),f.sun);
        chime(p,SoundEvents.BLAZE_SHOOT,1.36f);
    }
    static boolean launch(State s,boolean plus){
        var p=s.p;var f=s.field;
        if(f.sun!=null){merge(s);explode(s);return true;}
        if(s.count[17]<3)return reject(p,"Огненные попадания • "+s.count[17]+"/3");
        var a=p.getEyePosition();var foe=Aim.pick(p,13,false,.33);
        var b=line(p,a,foe==null?a.add(p.getLookAngle().scale(12)):Omen.middle(foe));
        if(!room(p,b)||a.distanceToSqr(b)<.45)return reject(p,"Освободи путь для сферы");
        f.sun=b;f.expires=now(p)+60;s.until[17]=f.expires;f.wake=plus;f.strength=0;s.count[17]=0;
        delay(p,17,300);scene(p,null,17,CAST,0,60,a,b);chime(p,SoundEvents.FIRECHARGE_USE,.72f);merge(s);
        return true;
    }
    static void explode(State s){
        var p=s.p;var f=s.field;if(f.sun==null)return;
        var at=f.sun;f.sun=null;
        s.until[17]=0;s.aux[17]=0;
        scene(p,null,17,END,f.strength,21,at,at.add(0,3,0));
        if(!room(p,at))return;
        for(var foe:Aim.around(p,at.add(0,-.55,0),3.23+.21*f.strength,10,null)){
            if(!foe.fireImmune()&&!foe.hasEffect(MobEffects.FIRE_RESISTANCE)){
                harm(p,foe,6.25+f.strength);foe.igniteForSeconds(2);
            }
        }
        if(f.wake){
            f.ring=Aim.floor(p,at,.17,3.56);
            if(f.ring!=null){
                f.crossed.clear();f.after=now(p)+60;scene(p,null,17,FIELD_FX,1,60,f.ring,at);
            }
        }
        p.level().playSound(null,BlockPos.containing(at),SoundEvents.GENERIC_EXPLODE.value(),SoundSource.PLAYERS,.73f,1.23f);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void collect(LivingDeathEvent e){
        if(!e.getSource().is(DamageTypes.PLAYER_ATTACK)||!(e.getSource().getDirectEntity() instanceof ServerPlayer p)||
          wield(p)!=18||!user(p)||!Melee.opponent(e.getEntity())||Aim.allied(p,e.getEntity())||e.getEntity() instanceof Eidolon)return;
        var s=state(p);
        if(s.count[18]<3){
            ForgeMelee.charge(s,18,3);
            scene(p,e.getEntity(),18,ALTER,s.count[18],23,Omen.middle(e.getEntity()),Omen.middle(p));
        }
    }
    static void cut(ServerPlayer p,Vec3 source,Vec3 tip,boolean back,int k,Set<UUID> reached){
        var b=line(p,source,tip);
        var ice=Fields.wall(p.level(),source,b);if(ice!=null)b=ice.at();
        scene(p,null,18,back?REPEAT:CAST,k,13,source,b);
        for(var x:sweep(p,source,b,.97,7)){
            if(!reached.add(x.getUUID()))continue;
            harm(p,x,back?2.16:4.71);
            if(!back)slow(p,x,18);
        }
    }
    static boolean release(State s,boolean plus,boolean alternate){
        var p=s.p;var f=s.field;int count=s.count[18];
        if(count<1)return reject(p,"Убей врага косой, чтобы собрать душу");
        if(alternate){
            var g=Magic.of(p).guard;
            if(!Aim.live(p,g)||g.m.p!=p||g.kind()!=157||g.remaining()<4||g.swing>0||p.distanceToSqr(g)>81||!p.hasLineOfSight(g))
                return reject(p,"Призови костяного стража и подойди к нему");
            if(f.fed==g)return reject(p,"Страж уже получил душу");
            g.heal(4);f.fed=g;f.debt=3;s.count[18]--;
            scene(p,g,18,FIELD_FX,1,25,Omen.middle(p),Omen.middle(g));
            delay(p,18,40);chime(p,SoundEvents.SOUL_ESCAPE.value(),.94f);return true;
        }
        var a=p.getEyePosition().add(0,-.52,0);var dir=p.getLookAngle();
        var out=new HashSet<UUID>();var returns=new HashSet<UUID>();
        for(int j=0;j<count;j++){
            double angle=(j-(count-1)*.5)*.319;
            var b=line(p,a,a.add(dir.yRot((float)angle).scale(8.7)));
            var block=Fields.wall(p.level(),a,b);if(block!=null)b=block.at();
            Vec3 tip=b;int k=j;
            cut(p,a,tip,false,k,out);
            if(plus)s.later(13,()->cut(p,tip,a,true,k,returns));
        }
        s.count[18]=0;delay(p,18,175);chime(p,SoundEvents.PLAYER_ATTACK_SWEEP,.59f);return true;
    }
    static int gift(Eidolon g){
        if(g==null||g.m==null)return 0;
        var s=records.get(g.m.p);
        if(s==null||s.field.fed!=g)return 0;
        int n=s.field.debt;s.field.fed=null;s.field.debt=0;
        return n;
    }
    // The archon is launched by Minecraft's regular motion packet. No flight flag, no
    // teleport through a closed door, and no invulnerability during the wind-up.
    static boolean arc(ServerPlayer p,Vec3 at){
        Vec3 start=p.position();
        if(p.isPassenger()||p.isFallFlying()||p.isInWaterOrBubble()||p.isSleeping()||
           Math.abs(at.y-start.y)>1.35||start.distanceToSqr(at)>144.01||!room(p,start)||
           (!p.onGround()&&p.level().noCollision(p,p.getBoundingBox().move(0,-.08,0))))return false;
        int n=(int)Math.max(19,Math.ceil(start.distanceTo(at)*3.2));
        for(int j=0;j<=n;j++){
            double t=j/(double)n;
            var point=start.lerp(at,t).add(0,10.36*t*(1-t),0);
            if(!room(p,point)||!Aim.dry(p,point,p.getBbWidth(),p.getBbHeight()))return false;
        }
        return true;
    }
    static void leap(ServerPlayer p,Vec3 at){
        Vec3 d=at.subtract(p.position());double dist=d.horizontalDistance();
        Vec3 planar=d.multiply(1,0,1).normalize();
        double v=Math.max(0,dist-.83)*.09/(1-Math.pow(.91,18));
        p.setDeltaMovement(planar.scale(v).add(0,.737+d.y*.061,0));p.hurtMarked=true;
        p.setOnGround(false);
    }
    static boolean heavens(State s,boolean plus){
        var p=s.p;var m=Magic.of(p);
        if(value(s,19)<3)return reject(p,"Пометь врага Утренней звездой. Зажги перья клинком, выстрелом и чарами");
        Vec3 at=ground(p,12);
        if(at==null||!path(p,p.getEyePosition(),at.add(0,.29,0))||!Melee.clear(p,at.add(0,.26,0),at.add(0,4.52,0)))return reject(p,"Укажи открытую площадку");
        if(!arc(p,at))return reject(p,"Встань на землю. Для прыжка нужен открытый путь до 12 блоков");
        NightSignal.stop(p,STAR);m.star=null;m.light.feathers=0;
        scene(p,null,19,CAST,3,28,p.position(),at);
        leap(p,at);
        s.later(12,()->{
            if(!room(p,at)||!path(p,p.getEyePosition(),at.add(0,.27,0)))return;
            p.swing(InteractionHand.MAIN_HAND,true);
            scene(p,null,19,TRAIL,0,12,at.add(0,4.24,0),at);
        });
        delay(p,19,260);chime(p,SoundEvents.BEACON_ACTIVATE,1.58f);
        s.later(19,()->{
            if(!room(p,at)||!Melee.clear(p,at.add(0,.26,0),at.add(0,4.52,0))||
               !path(p,p.getEyePosition(),at.add(0,.28,0))||p.position().distanceToSqr(at)>25)return;
            int hit=0;
            for(var x:Aim.around(p,at,3.54,10,null))
                if(harm(p,x,8)>0){shove(p,x,x.position().subtract(at),.24,.13);hit++;}
            if(hit>0&&plus)protection(p,80);
            scene(p,null,19,END,hit,21,at,at.add(0,5,0));
            p.level().playSound(null,BlockPos.containing(at),SoundEvents.BEACON_POWER_SELECT,SoundSource.PLAYERS,.91f,.8f);
        });
        return true;
    }
    static boolean action(State s,int i,boolean plus,boolean alternate){
        if(Oaths.silenced(s.p))return reject(s.p,"Действует Молчание");
        return switch(i){
            case 15->rise(s,plus);case 16->command(s,plus);case 17->launch(s,plus);
            case 18->release(s,plus,alternate);case 19->heavens(s,plus);default->false;
        };
    }
    static void step(State s,long t){
        Field f=s.field;var p=s.p;
        if(s.main==16){
            var m=Magic.active.get(p);int form=value(s,16);
            var spirit=m==null?null:form==1?m.wolf:m.keeper;
            s.aux[16]=form==0||spirit==null?0:Math.max(0,3-spirit.orders);
            if(spirit!=null&&form!=0)s.until[16]=spirit.order;
        }
        if(f.ridge!=null&&s.until[15]<=t){f.ridge=null;s.count[15]=0;}
        if(f.sun!=null){
            s.aux[17]=1+f.strength;
            if(t>=f.expires)explode(s);
            else if(t%3==0&&t>=f.expires-53){
                merge(s);
                var m=Magic.active.get(p);
                for(var foe:Aim.around(p,f.sun.add(0,-.51,0),4.6,8,null))if(foe.isOnFire()||m!=null&&m.embers(foe)>0){
                    var v=f.sun.subtract(foe.position());
                    if(v.horizontalDistanceSqr()>.36)shove(p,foe,v,.115,0);
                }
            }
        }
        if(f.ring!=null){
            if(t>=f.after){f.ring=null;f.crossed.clear();}
            else if(t%4==0)for(var x:Aim.around(p,f.ring,3.95,10,null))
                if(Melee.floorGap(f.ring,x)>4&&f.crossed.size()<32&&f.crossed.add(x.getUUID())&&!x.fireImmune()&&!x.hasEffect(MobEffects.FIRE_RESISTANCE)){
                    harm(p,x,2.1);x.igniteForSeconds(2);
                }
        }
        if(f.fed!=null&&(f.fed.isRemoved()||!f.fed.isAlive()))f.fed=null;
    }
}
