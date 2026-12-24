package qa.skills;

import static qa.skills.Probe.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.EventHooks;
import northatlas.SkillEffects;

/** Additional isolated tests of the shipped mods. No admin commands or actual player sessions. */
final class Interactions {
    static final Class<?>[] UUID_ARG = { UUID.class };
    static final String SERVICE = "privateatlas.FolioService";
    static final String PRIVATE = "privateatlas.PrivateAtlas";
    static final InteractionHand MAIN = InteractionHand.MAIN_HAND, OFF = InteractionHand.OFF_HAND;
    static final Set<String> ACTORS = Set.of("frosttheatre","frostlynx","frostlynxlab","fwnocturne","stitch",
            "naturalist","windswept","bluetrace","fwlastlightdecor","fwnorth","entracte");
    static final Class<?>[] LOCATE = {ServerPlayer.class,UUID.class};
    static final Class<?>[] STACK = {ItemStack.class};

    static void book(Trial t) throws Exception {
        var a=t.a;
        var b=t.b;
        var x=(ItemStack)call(SERVICE,"fresh",new Class[]{ServerPlayer.class,int.class},a,7101);
        var y=(ItemStack)call(SERVICE,"fresh",new Class[]{ServerPlayer.class,int.class},b,7102);
        var first=(UUID)call(PRIVATE,"key",STACK,x);
        var second=(UUID)call(PRIVATE,"key",STACK,y);
        a.setItemInHand(OFF,x);
        b.setItemInHand(MAIN,y);
        var own=call(SERVICE,"locate",LOCATE,a,first);
        var other=call(SERVICE,"locate",LOCATE,b,first);
        a.setItemInHand(MAIN,x.copy());
        var clash=call(SERVICE,"locate",LOCATE,a,first);
        a.setItemInHand(MAIN,ItemStack.EMPTY);
        a.setItemInHand(OFF,ItemStack.EMPTY);
        b.setItemInHand(OFF,x);
        row("folio","item",BuiltInRegistries.ITEM.getKey(x.getItem()).toString(),
                "distinct",!first.equals(second),"own",own,"other",other,"duplicate",clash,
                "afterGive",call(SERVICE,"locate",LOCATE,a,first),
                "afterTake",call(SERVICE,"locate",LOCATE,b,first),
                "second",call(SERVICE,"locate",LOCATE,b,second),
                "rankSender",SkillEffects.level(a,0),"rankReceiver",SkillEffects.level(b,0));
        b.setItemInHand(MAIN,ItemStack.EMPTY);
        b.setItemInHand(OFF,ItemStack.EMPTY);
        a.setItemInHand(OFF,x);
    }

    static void pitch(Trial t) throws Exception {
        var actor=t.a;
        var w=t.w;
        var center=Trial.SITE.offset(3,0,-3);
        actor.setPos(Trial.SITE.offset(3,0,0).getBottomCenter());
        actor.setYRot(180);
        actor.setXRot(28);
        actor.setOnGround(true);
        var ledger=call("fw.entracte.CaseLedger","of",new Class[]{ServerLevel.class},w);
        boolean fresh=(boolean)call(ledger,"reward",Trial.SP,actor);
        boolean repeat=(boolean)call(ledger,"reward",Trial.SP,actor);
        Item bag=(Item)call("fw.entracte.Tent","item",Trial.NONE);
        for(int i=0;i<9;i++) if(actor.getInventory().getItem(i).is(bag))actor.getInventory().selected=i;
        var pos=center.below();
        var hit=new BlockHitResult(center.getBottomCenter(),Direction.UP,pos,false);
        var before=actor.getMainHandItem().is(bag);
        var off=actor.getOffhandItem().copy();
        var result=actor.gameMode.useItemOn(actor,w,actor.getMainHandItem(),MAIN,hit);
        var block=BuiltInRegistries.BLOCK.getKey(w.getBlockState(center).getBlock()).toString();
        int cells=0;
        for(var p:BlockPos.betweenClosed(center.offset(-1,0,-1),center.offset(1,2,1))){
            var key=BuiltInRegistries.BLOCK.getKey(w.getBlockState(p).getBlock());
            if(key.getNamespace().equals("entracte"))cells++;
        }
        row("camp","fresh",fresh,"repeat",repeat,"bag",before,
                "result",result.name(),"block",block,"cells",cells,
                "pitched",call(ledger,"pitched",UUID_ARG,actor.getUUID()),
                "left",actor.getInventory().countItem(bag),"sameBook",ItemStack.matches(actor.getOffhandItem(),off),
                "rank",SkillEffects.level(actor,0));
    }

    static void enemies(Trial t) throws Exception {
        var w=t.w;
        var a=t.a;
        var b=t.b;
        var pos=Trial.SITE.offset(3,0,2);
        a.setItemInHand(MAIN,ItemStack.EMPTY);
        for(var key:BuiltInRegistries.ENTITY_TYPE.keySet().stream().sorted().toList()){
            if(!ACTORS.contains(key.getNamespace())&&!key.toString().equals("minecraft:zombie"))continue;
            var type=BuiltInRegistries.ENTITY_TYPE.get(key);
            var thing=type.create(w);
            if(!(thing instanceof Mob mob)){
                row("nonmob","key",key.toString());
                if(thing!=null)thing.discard();
                continue;
            }
            for(var reason:List.of(MobSpawnType.COMMAND,MobSpawnType.SPAWNER,MobSpawnType.NATURAL)){
                if(reason==MobSpawnType.NATURAL && !Set.of("minecraft","naturalist","windswept").contains(key.getNamespace()))continue;
                if(reason!=MobSpawnType.COMMAND)mob=(Mob)type.create(w);
                try {
                    mob.setPos(pos.getBottomCenter());
                    EventHooks.finalizeMobSpawn(mob,w,w.getCurrentDifficultyAt(pos),reason,null);
                    boolean added=w.addFreshEntity(mob);
                    float hp=mob.getHealth();
                    boolean hit=added&&mob.hurt(w.damageSources().playerAttack(a),1);
                    boolean credited=mob.getLastDamageSource()!=null&&mob.getLastDamageSource().getEntity()==a;
                    int nativeXp=mob.getExperienceReward(w,a);
                    int bonus=EventHooks.getExperienceDrop(mob,a,10);
                    int neutral=EventHooks.getExperienceDrop(mob,b,10);
                    int empty=EventHooks.getExperienceDrop(mob,a,0);
                    row("actor","key",key.toString(),"reason",reason.name(),"added",added,"hit",hit,
                            "credited",credited,"changed",mob.getHealth()<hp,
                            "native",nativeXp,"tagged",mob.getPersistentData().getBoolean("frost_skill_spawner"),
                            "seed10",bonus,"other",neutral,"seed0",empty);
                } finally {
                    mob.discard();
                }
            }
        }
    }

    static void death(Trial t, MobSpawnType reason, boolean ranked, String test) throws Exception {
        var w=t.w;
        var a=t.a;
        t.clear(a);
        if(ranked)t.ranks(a)[13]=3;
        var pos=Trial.SITE.offset(3,0,2);
        var bounds=new AABB(pos).inflate(4);
        w.getEntitiesOfClass(ExperienceOrb.class,bounds).forEach(Entity::discard);
        Zombie target=EntityType.ZOMBIE.create(w);
        target.setPos(pos.getBottomCenter());
        EventHooks.finalizeMobSpawn(target,w,w.getCurrentDifficultyAt(pos),reason,null);
        target.setBaby(false);
        for(var slot:EquipmentSlot.values())if(slot!=EquipmentSlot.BODY)target.setItemSlot(slot,ItemStack.EMPTY);
        boolean added=w.addFreshEntity(target);
        target.setHealth(8);
        var source=w.damageSources();
        if(test.equals("assist")||test.equals("repeat")||test.equals("fall")){
            target.hurt(source.playerAttack(test.equals("assist")?t.b:a),2);
            target.invulnerableTime=0;
        }
        var arrow=new net.minecraft.world.entity.projectile.Arrow(w,a,new ItemStack(Items.ARROW),null);
        var lethal=switch(test) {
            case "fall" -> source.fall();
            case "arrow" -> source.arrow(arrow,a);
            case "indirect" -> source.indirectMagic(arrow,a);
            default -> source.playerAttack(a);
        };
        t.exitTarget=target;
        t.dropCount=0;
        t.firstDrop=-1;
        t.finalDrop=-1;
        t.lastSource="missing";
        boolean hit=added&&target.hurt(lethal,40);
        arrow.discard();
        t.exitTarget=null;
        int points=0;
        for(var orb:w.getEntitiesOfClass(ExperienceOrb.class,bounds)){
            points+=orb.getValue()*(int)field(orb,"count");
            orb.discard();
        }
        row("deathXp","reason",reason.name(),"ranked",ranked,"hit",hit,"dead",target.isDeadOrDying(),
            "case",test,"previous",t.lastSource,
            "events",t.dropCount,"original",t.firstDrop,"drop",t.finalDrop,"orbs",points);
        target.discard();
    }

    static void finishes(Trial t) throws Exception {
        t.clear(t.a);t.clear(t.b);
        for(String route:List.of("first","repeat","assist","arrow","indirect","fall")){
            for(var source:List.of(MobSpawnType.COMMAND,MobSpawnType.SPAWNER,MobSpawnType.TRIAL_SPAWNER)){
                death(t,source,false,route);
                death(t,source,true,route);
            }
        }
        t.clear(t.a);
    }

    static void run(Trial t) throws Exception {
        t.clear(t.a);t.clear(t.b);t.clear(t.c);
        t.max(t.a);
        book(t);
        pitch(t);
        enemies(t);
        row("afterActors","owner",Arrays.equals(t.ranks(t.a),t.caps),"other",Arrays.stream(t.ranks(t.b)).sum());
        for(var source:List.of(MobSpawnType.COMMAND,MobSpawnType.SPAWNER,MobSpawnType.TRIAL_SPAWNER)){
            death(t,source,false,"first");death(t,source,true,"first");
        }
        t.clear(t.a);
    }
}
