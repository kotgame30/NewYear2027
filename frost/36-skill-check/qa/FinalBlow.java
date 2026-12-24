package qa.skills;

import static qa.skills.Probe.*;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import com.hollingsworth.arsnouveau.api.spell.*;
import com.hollingsworth.arsnouveau.api.spell.wrapped_caster.PlayerCaster;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import com.hollingsworth.arsnouveau.common.spell.effect.EffectHarm;
import com.hollingsworth.arsnouveau.common.spell.method.MethodProjectile;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import net.bettercombat.network.Packets;
import net.bettercombat.network.ServerNetwork;

/** Last-hit delivery with actual projectiles. Own deck, no campaign actors. */
final class FinalBlow implements Trial.Extra {
    static final String[] ROUTES={"bow","glock","harm","sword"};
    static final Vec3 ORIGIN=Trial.SITE.getBottomCenter();
    final AABB bounds=new AABB(Trial.SITE).inflate(9);
    net.minecraft.server.network.ServerGamePacketListenerImpl receiver;
    Zombie zombie;
    IGunOperator operator;
    String result;
    int points;
    int orbTick;

    public boolean run(Trial t,int tick)throws Exception{
        var a=t.a;
        var w=t.w;
        int phase=tick%53;
        int attempt=tick/53;
        String way=ROUTES[attempt%4];
        var spawn=attempt>=8?MobSpawnType.SPAWNER:MobSpawnType.COMMAND;
        boolean ranked=attempt>=4;
        if(tick==0){
            var sink=a.connection;
            receiver=new net.minecraft.server.network.ServerGamePacketListenerImpl(w.getServer(),
                new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND),a,
                net.minecraft.server.network.CommonListenerCookie.createInitial(a.getGameProfile(),false));
            a.connection=sink;
            operator=IGunOperator.fromLivingEntity(a);
            t.b.setPos(ORIGIN.add(6,0,0));t.c.setPos(ORIGIN.add(7,0,0));
        }
        // Avoid collecting orbs before the server-side sample.
        if(phase<=30)a.doTick();
        a.setPos(ORIGIN);
        a.setDeltaMovement(Vec3.ZERO);
        a.setYRot(0);
        a.setXRot(way.equals("sword")?0:8);
        if(phase==0){
            t.clearDeck();
            w.getEntitiesOfClass(ExperienceOrb.class,bounds).forEach(Entity::discard);
            a.ready();
            a.getInventory().clearContent();
            t.clear(a);
            if(ranked)t.ranks(a)[13]=3;
            result="none";
            points=0;orbTick=-1;
            switch(way) {
                case "bow" -> {
                    a.held(Items.BOW);
                    a.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.ARROW,2));
                }
                case "glock" -> {
                    var gun=GunItemBuilder.create().setId(ResourceLocation.parse("tacz:glock_17"))
                            .setAmmoCount(1).setAmmoInBarrel(true).setFireMode(FireMode.SEMI).build(w.registryAccess());
                    a.setItemInHand(InteractionHand.MAIN_HAND,gun);
                    operator.initialData();
                    operator.draw(a::getMainHandItem);
                }
                case "harm" -> {
                    a.held(BuiltInRegistries.ITEM.get(ResourceLocation.parse("ars_nouveau:novice_spell_book")));
                    var mana=CapabilityRegistry.getMana(a);
                    mana.setMaxMana(200);
                    mana.setMana(200);
                }
                case "sword" -> {
                    t.setSword(a,Items.DIAMOND_SWORD);
                    a.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.IRON_SWORD));
                }
            }
        }
        if(phase==29){
            var pos=Trial.SITE.offset(0,0,way.equals("sword")?2:4);
            zombie=EntityType.ZOMBIE.create(w);
            zombie.setPos(pos.getBottomCenter());
            EventHooks.finalizeMobSpawn(zombie,w,w.getCurrentDifficultyAt(pos),spawn,null);
            zombie.setBaby(false);zombie.setNoAi(true);zombie.setHealth(1);
            for(var slot:EquipmentSlot.values())if(slot!=EquipmentSlot.BODY)zombie.setItemSlot(slot,ItemStack.EMPTY);
            if(!w.addFreshEntity(zombie))throw new IllegalStateException("Missing target");
            t.exitTarget=zombie;t.dropCount=0;t.firstDrop=t.finalDrop=-1;t.lastSource="missing";
        }
        if(phase==30){
            var stack=a.getMainHandItem();
            switch(way){
                case "bow"->{
                    Items.BOW.releaseUsing(stack,w,a,stack.getUseDuration(a)-20);
                    result=a.getOffhandItem().getCount()==1?"fired":"empty";
                }
                case "glock"->result=operator.shoot(()->8f,()->0f).name();
                case "harm"->{
                    var spell=new Spell(MethodProjectile.INSTANCE,EffectHarm.INSTANCE);
                    var ctx=new SpellContext(w,spell,a,new PlayerCaster(a),stack);
                    result=new SpellResolver(ctx).withSilent(true).onCast(stack,w)?"cast":"no spell";
                }
                case "sword"->{
                    var request=new Packets.C2S_AttackRequest(0,false,a.getInventory().selected,zombie,List.of(zombie));
                    ServerNetwork.handleAttackRequest(request,w.getServer(),a,receiver);
                    result="swing";
                }
            }
        }
        if(phase>=30 && phase<=45 && t.dropCount>0 && orbTick<0){
            orbTick=phase-30;
            for(var orb:w.getEntitiesOfClass(ExperienceOrb.class,bounds)){
                points+=orb.getValue()*(int)field(orb,"count");
                orb.discard();
            }
        }
        if(phase==45){
            row("liveXp","reason",spawn.name(),"ranked",ranked,"route",way,"use",result,"orbTick",orbTick,
                "dead",zombie.isDeadOrDying(),"events",t.dropCount,"original",t.firstDrop,
                "drop",t.finalDrop,"orbs",points,"previous",t.lastSource);
            t.exitTarget=null;
            zombie.discard();
        }
        return tick>=53*12-1;
    }
}
