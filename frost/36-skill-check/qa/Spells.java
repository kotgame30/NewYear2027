package qa.skills;

import static qa.skills.Probe.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import java.util.ArrayList;
import java.util.List;
import net.neoforged.neoforge.common.NeoForge;
import com.hollingsworth.arsnouveau.api.spell.*;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.PlayerCaster;
import com.hollingsworth.arsnouveau.api.event.*;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.hollingsworth.arsnouveau.common.spell.effect.*;
import com.hollingsworth.arsnouveau.common.spell.method.*;

final class Spells implements Trial.Extra {
    int casts,hits,damage;
    boolean testing;
    List<String> hitNames=new ArrayList<>(),positive=new ArrayList<>();
    String identify(net.minecraft.world.entity.Entity e){
        return e==trial.c?"target":e==trial.b?"interceptor":e.getType().toString();
    }
    void veto(LivingIncomingDamageEvent e){
        if(testing&&"veto".equals(kind)&&e.getEntity()==trial.c&&e.getSource().getEntity()==trial.a)
            e.setCanceled(true);
    }
    void record(LivingDamageEvent.Post e){
        if(testing&&e.getSource().getEntity()==trial.a&&e.getNewDamage()>0)
            positive.add(identify(e.getEntity()));
    }
    void barrier(Trial t,int distance,boolean on){
        for(int i=0;i<3;i++)
            t.w.setBlock(Trial.SITE.south(distance).above(i),(on?Blocks.STONE:Blocks.AIR).defaultBlockState(),3);
    }
    boolean cancel;
    Trial trial;
    String kind;
    double initial;
    boolean ok;
    int nominal;

    void cast(SpellCastEvent e) {
        if(e.getEntity()!=trial.a)return;
        casts++;
        if(cancel)e.setCanceled(true);
    }
    void before(SpellDamageEvent.Pre e) {
        if(e.caster==trial.a)hits++;
    }
    void after(SpellDamageEvent.Post e) {
        if(testing&&e.caster==trial.a){
            hitNames.add(identify(e.target));
            damage++;
        }
    }
    public boolean run(Trial t,int tick)throws Exception{
        var a=t.a;var b=t.b;var c=t.c;
        if(tick==0){
            trial=t;
            barrier(t,7,true);
            NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH,this::veto);
            NeoForge.EVENT_BUS.addListener(this::record);
            NeoForge.EVENT_BUS.addListener(this::cast);
            NeoForge.EVENT_BUS.addListener(this::before);
            NeoForge.EVENT_BUS.addListener(this::after);
            var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse("ars_nouveau:novice_spell_book"));
            if(item==Items.AIR)throw new IllegalStateException("Missing book");
            a.held(item);
            a.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
            a.setPos(Trial.SITE.getBottomCenter());
            a.setXRot(0);
            a.setYRot(0);
            b.setPos(a.position().add(7,0,0));
            t.max(a);
        }
        var mana=CapabilityRegistry.getMana(a);
        if(tick%22==0){
            t.clearDeck();
            int index=tick/22;
            kind=switch(index){
                case 0->"touch";
                case 1->"empty";
                case 2->"cancel";
                case 3->"control";
                case 4->"projectile";
                case 5->"miss";
                case 6->"intercept";
                case 7->"veto";
                default->"wall";
            };
            testing=true;
            positive.clear();
            hitNames.clear();
            barrier(t,2,index==8);
            b.setPos(a.position().add(index==6?0:7,0,index==6?3:0));
            cancel=index==2;
            casts=hits=damage=0;
            a.ready();b.ready();c.ready();
            c.removeAllEffects();
            c.setPos(a.position().add(index==5?4:0,0,index<4?1.7:5));
            mana.setMaxMana(200);
            mana.setMana(index==1?0:200);
            initial=mana.getCurrentMana();
            var hand=a.getMainHandItem();
            var spell=new Spell(index<4?MethodTouch.INSTANCE:MethodProjectile.INSTANCE,
                    index==3?EffectSnare.INSTANCE:EffectHarm.INSTANCE);
            var context=new SpellContext(t.w,spell,a,new PlayerCaster(a),hand);
            var resolver=new SpellResolver(context).withSilent(true);
            nominal=resolver.getResolveCost();
            t.begin("ars-"+kind);
            ok=index<4?resolver.onCastOnEntity(hand,c,InteractionHand.MAIN_HAND):resolver.onCast(hand,t.w);
        }
        if(tick%22==17){
            testing=false;
            t.trace();
            row("ars","kind",kind,"success",ok,"initial",initial,"cost",nominal,
                    "spent",initial-mana.getCurrentMana(),"casts",casts,"pre",hits,"post",damage,
                    "target",20-c.getHealth(),"other",20-b.getHealth(),"spellTargets",hitNames,
                    "damaged",positive,"effects",c.getActiveEffects().stream()
                        .map(f->f.getEffect().getRegisteredName()).toList());
        }
        if(tick<22*9-1)return false;
        barrier(t,2,false);
        barrier(t,7,false);
        return true;
    }
}
