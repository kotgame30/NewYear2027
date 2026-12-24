package qa.skills;

import static qa.skills.Probe.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Blocks;
import com.tacz.guns.api.entity.*;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import com.hollingsworth.arsnouveau.api.spell.*;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.PlayerCaster;
import com.hollingsworth.arsnouveau.common.spell.effect.*;
import com.hollingsworth.arsnouveau.common.spell.method.*;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;

/**
 * Compatibility drill only. Preset intent and speed, real server collision, ability,
 * costs, projectile, health, shield, range and sword calls. No live client or player AI.
 */
final class Pairs implements Trial.Extra {
    static final List<String> CASES=List.of("open","shield","diamond","cover","sorcery","snare","milk","hybrid","gap");
    double range(){
        // Two launch phases against a moving target, held fixed in each role.
        return magic&&!kind.equals("gap")?10.5:10;
    }
    static final int WINDOW=126;
    static final BlockPos MARK=Trial.SITE.offset(6,0,1);
    static final double STEP=0.28;
    Trial.Guest caster,runner;
    IGunOperator op;
    ItemStack gun,book;
    boolean magic,blocked,reverse;
    int close,death,milkUsed,calls,shots,spent;
    String kind;
    double contact,lowest,initial;
    List<String> results=new ArrayList<>();
    List<Float> hp=new ArrayList<>();
    int phase;
    void spawned(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e) {
        if(e.getEntity() instanceof net.minecraft.world.entity.projectile.Projectile projectile
                &&caster!=null&&runner!=null&&projectile.getOwner()==caster) {
            var v=projectile.getDeltaMovement();
            var d=runner.getBoundingBox().getCenter().subtract(projectile.position());
            row("flight","kind",kind,"flip",reverse,"tick",phase,"vx",v.x,"vy",v.y,"vz",v.z,
                    "x",d.x,"y",d.y,"z",d.z,"type",projectile.getType().toString());
        }
    }
    void hit(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event) {
        if(event.getEntity()==runner || event.getEntity()==caster)
            row("pairedHit","kind",kind,"flip",reverse,"tick",phase,"toRunner",event.getEntity()==runner,
                "amount",event.getNewDamage(),"source",event.getSource().typeHolder().getRegisteredName());
    }
    void wall(Trial t,boolean on){
        for(int i=0;i<3;i++)t.w.setBlock(MARK.south(5).above(i),(on?Blocks.STONE:Blocks.AIR).defaultBlockState(),3);
    }
    void ready(Trial t,int id)throws Exception{
        t.clearDeck();
        reverse=id%2==1;
        kind=CASES.get(id/2);
        magic=List.of("sorcery","snare","milk","hybrid","gap").contains(kind);
        caster=reverse?t.c:t.a;
        runner=reverse?t.a:t.c;
        t.b.setPos(MARK.getBottomCenter().add(-4,0,1));
        for(var p:List.of(caster,runner)){
            p.stopUsingItem();p.armor(false);p.getInventory().clearContent();
            p.removeAllEffects();p.ready();t.clear(p);
            if(!p.isAlive())throw new IllegalStateException("Expired fixture");
        }
        caster.setPos(MARK.getBottomCenter());
        runner.setPos(MARK.getBottomCenter().add(0,0,range()));
        caster.setYRot(0);caster.setYHeadRot(0);runner.setYRot(180);
        caster.setXRot(4);runner.setXRot(0);
        runner.setYHeadRot(180);
        caster.setOldPosAndRot();
        runner.setOldPosAndRot();
        runner.armor(kind.equals("diamond"));
        t.setSword(runner,Items.DIAMOND_SWORD);
        op=IGunOperator.fromLivingEntity(caster);
        op.initialData();
        if(magic){
            book=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("ars_nouveau:novice_spell_book")));
            caster.setItemInHand(InteractionHand.MAIN_HAND,book);
            var mana=CapabilityRegistry.getMana(caster);
            mana.setMaxMana(200);mana.setMana(200);
        }else{
            gun=GunItemBuilder.create().setId(ResourceLocation.parse("tacz:glock_17"))
                    .setAmmoCount(2).setAmmoInBarrel(true).setFireMode(FireMode.SEMI).build(t.w.registryAccess());
            caster.setItemInHand(InteractionHand.MAIN_HAND,gun);
            op.draw(caster::getMainHandItem);
        }
        wall(t,kind.equals("cover"));
        close=death=-1;contact=0;calls=shots=spent=milkUsed=0;
        hp.clear();results.clear();
        initial=lowest=runner.getHealth();
        if(kind.equals("shield"))runner.faceShield();
        blocked=false;
    }

    void cast(Trial t,boolean snare){
        var mana=CapabilityRegistry.getMana(caster);
        double before=mana.getCurrentMana();
        var spell=new Spell(MethodProjectile.INSTANCE,snare?EffectSnare.INSTANCE:EffectHarm.INSTANCE);
        var context=new SpellContext(t.w,spell,caster,new PlayerCaster(caster),book);
        boolean ok=new SpellResolver(context).withSilent(true).onCast(book,t.w);
        results.add(ok?(snare?"SNARE":"HARM"):"REJECTED");
        if(ok)casts++;
        spent+=(int)Math.round(before-mana.getCurrentMana());
    }
    int casts;

    void strike(Trial t,int frame){
        double dist=runner.getZ()-caster.getZ();
        float pitch=(float)Math.toDegrees(Math.atan2(.70,Math.max(1,dist)));
        caster.setXRot(pitch);
        if(!magic){
            if(frame==0||frame==4||frame==8){
                calls++;
                var r=op.shoot(()->pitch,()->0f);
                if(r==ShootResult.SUCCESS)shots++;
                results.add(r.name());
            }
        }else if(frame==0||frame==14||frame==28){
            if(frame>0&&!kind.equals("sorcery"))return;
            cast(t,kind.equals("snare")||kind.equals("milk")||kind.equals("gap"));
        }
    }

    void move(Trial t,int frame){
        if(frame<0||death>=0||close>=0)return;
        if(!runner.isAlive()){
            death=frame;lowest=0;return;
        }
        double step=STEP;
        if(kind.equals("shield")&&frame<13)step=.043;
        if(kind.equals("cover")){
            if(frame<13)return;
            if(frame<18){
                runner.move(MoverType.SELF,new Vec3(STEP,0,0));
                return;
            }
        }
        if(frame==13){
            if(kind.equals("shield")){
                runner.stopUsingItem();t.setSword(runner,Items.DIAMOND_SWORD);
            }
        }
        boolean held=runner.getActiveEffects().stream().anyMatch(x->x.getEffect().getRegisteredName().equals("ars_nouveau:snared"));
        if(held)blocked=true;
        if(held&&kind.equals("milk")&&frame>=36&&milkUsed==0){
            Items.MILK_BUCKET.finishUsingItem(new ItemStack(Items.MILK_BUCKET),t.w,runner);
            milkUsed=1;
            return;
        }
        if(held)return;
        runner.move(MoverType.SELF,new Vec3(0,0,-step));
        if(runner.distanceTo(caster)<=2.8 && runner.canInteractWithEntity(caster,0) && runner.hasLineOfSight(caster)){
            close=frame;
            runner.readyForAttack();
            double before=caster.getHealth();
            runner.attack(caster);
            contact=before-caster.getHealth();
            if(kind.equals("hybrid")){
                t.setSword(caster,Items.DIAMOND_SWORD);
                caster.readyForAttack();
                caster.attack(runner);
            }
        }
    }
    public boolean run(Trial t,int tick)throws Exception{
        if(tick==0){
            for(var p:BlockPos.betweenClosed(MARK.offset(-2,-1,-1),MARK.offset(2,3,11)))
                t.w.setBlock(p,(p.getY()<MARK.getY()?Blocks.SEA_LANTERN:Blocks.AIR).defaultBlockState(),2);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(this::spawned);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(this::hit);
        }
        tick-=100; // Load entity tracking before the first shot.
        if(tick<0)return false;
        int id=tick/WINDOW, elapsed=tick%WINDOW;
        if (id==CASES.size()*2)return true;
        if(elapsed==0){casts=0;ready(t,id);}
        int frame=elapsed-32;
        phase=frame;
        // The target has no vanilla player loop. Advance only the clocks relevant to this fixture.
        if(runner.invulnerableTime>0)runner.invulnerableTime--;
        if(runner.hurtTime>0)runner.hurtTime--;
        if(runner.isAlive())runner.updateEffects();
        if(frame<0)runner.setPos(MARK.getBottomCenter().add(0,0,range()));
        // Hold the marks fixed before the cue; the approach itself uses normal block collision.
        if(!magic && frame<=12)caster.doTick();
        caster.setPos(MARK.getBottomCenter());
        caster.setDeltaMovement(Vec3.ZERO);
        com.tacz.guns.util.HitboxHelper.onPlayerTick(runner);
        if (frame>=0){
            if(frame==0||frame==8){
                row("atCue","kind",kind,"flip",reverse,"tick",frame,
                    "pvp",caster.canHarmPlayer(runner),"alive",runner.isAlive(),"seen",caster.hasLineOfSight(runner),
                    "hittable",runner.canBeHitByProjectile(),"blocking",runner.isBlocking(),
                    "entities", t.w.getEntities(caster,caster.getBoundingBox().expandTowards(0,0,11))
                    .stream().map(p->p.getType().toString()).toList());
            }
            if (death<0 && close<0)strike(t,frame);
            if(magic&&frame<=16)for(var p:t.w.getEntities(caster,caster.getBoundingBox().inflate(2,3,2).expandTowards(0,0,11))){
                if(p instanceof net.minecraft.world.entity.projectile.Projectile)
                    row("path","kind",kind,"flip",reverse,"tick",frame,"z",runner.getZ()-p.getZ(),
                    "y",p.getY()-runner.getY(),"x",runner.getX()-p.getX());
            }
            move(t,frame);
            if(magic&&frame<=16)for(var p:t.w.getEntities(caster,caster.getBoundingBox().inflate(2,3,2).expandTowards(0,0,11))){
                if(p instanceof net.minecraft.world.entity.projectile.Projectile projectile){
                    var box=runner.getBoundingBox().inflate(0.3f);
                    var start=p.position();
                    var end=start.add(p.getDeltaMovement());
                    row("next","kind",kind,"flip",reverse,"tick",frame,
                            "originInside",box.contains(start),"clip",box.clip(start,end).isPresent(),
                            "hittable",runner.canBeHitByProjectile());
                }
            }
            lowest=Math.min(lowest,runner.getHealth());
            if(frame==3||frame==7||frame==12||frame==23||frame==36||frame==72)hp.add(runner.getHealth());
        }
        if(elapsed==WINDOW-1){
            row("pair","kind",kind,"flip",reverse,"range",range(),"healthStart",initial,"hp",hp,"minimum",lowest,
                "death",death,"close",close,"counter",contact,"snared",blocked,"mana",spent,
                "milk",milkUsed,"shots",shots,"casts",casts,"calls",calls,"outcomes",results,
                "armor",runner.getArmorValue(),"distance",runner.distanceTo(caster));
            wall(t,false);
        }
        return false;
    }
}
