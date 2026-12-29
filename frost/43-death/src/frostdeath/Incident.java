package frostdeath;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** A kill assist, trap, ambiguous last attacker or a delayed fall creates no loot right. */
record Incident(String reason,UUID victor) {
    private static final Set<String> BULLETS=Set.of("tacz:bullet","tacz:bullet_ignore_armor","tacz:bullet_void","tacz:bullet_void_ignore_armor");
    private static final Map<ServerPlayer,Map<UUID,Long>> hits=new WeakHashMap<>();
    private record Shot(ServerPlayer victim,UUID owner,DamageSource source){}
    // Only the server's validated final turret collision installs this short-lived frame.
    private static final ThreadLocal<Shot> turret=new ThreadLocal<>();
    static boolean sentry(ServerPlayer victim,UUID owner,DamageSource source,float n){
        if(!victim.server.isSameThread())throw new IllegalStateException("Off-thread projectile");
        var old=turret.get();
        turret.set(new Shot(victim,owner,source));
        try{return victim.hurt(source,n);}finally{if(old==null)turret.remove();else turret.set(old);}
    }
    static UUID gunner(ServerPlayer victim,DamageSource source){
        var shot=turret.get();
        return shot==null||shot.victim!=victim||shot.source!=source||shot.owner.equals(victim.getUUID())?null:shot.owner;
    }
    static void hurt(LivingDamageEvent.Post e){
        if(e.getNewDamage()>0&&FrostDeath.current!=null)FrostDeath.current.shipping.garage.landed(e);
        if(e.getNewDamage()<=0||!(e.getEntity() instanceof ServerPlayer p)
            ||!(e.getSource().getEntity() instanceof ServerPlayer a)||p==a||!Campaign.drops(p))return;
        hits.computeIfAbsent(p,k->new HashMap<>()).put(a.getUUID(),p.level().getGameTime());
    }
    static void forget(ServerPlayer p){hits.remove(p);}
    static Incident resolve(ServerPlayer p,DamageSource source){
        var ids=hits.remove(p);
        if(ids==null)ids=new HashMap<>();
        long now=p.level().getGameTime();
        ids.values().removeIf(t->now-t>200);
        var actor=source.getEntity();
        var direct=source.getDirectEntity();
        String key=source.typeHolder().unwrapKey().map(k->k.location().toString()).orElse("");
        var gunner=gunner(p,source);
        if(gunner!=null)return new Incident("Огонь турели",gunner);
        if(actor instanceof ServerPlayer a&&a!=p) {
            ids.put(a.getUUID(),now);
            // Several recent hits do not override the server's actual lethal player or projectile.
            if(!Campaign.present(a))return disputed("Источник не подтверждён",key);
            if(direct==a&&source.is(DamageTypes.PLAYER_ATTACK))return new Incident("Ближний бой",a.getUUID());
            if(direct instanceof Projectile shot&&shot.getOwner()==a) {
                if(BULLETS.contains(key)&&shot.getClass().getName().equals("com.tacz.guns.entity.EntityKineticBullet"))
                    return new Incident("Выстрел",a.getUUID());
                if(source.is(DamageTypes.ARROW)||source.is(DamageTypes.TRIDENT))
                    return new Incident("Попадание снаряда",a.getUUID());
            }
            return disputed("Косвенный урон",key);
        }
        if(!ids.isEmpty())return disputed(source.is(DamageTypes.FALL)?"Падение после удара":"После боя",key);
        if(key.startsWith("frostbases:")||key.isEmpty()||key.startsWith("tacz:")||actor==p)
            return disputed("Неясный источник",key);
        return new Incident(switch(key){
            case "minecraft:fall" -> "Падение";
            case "minecraft:lava","minecraft:in_fire","minecraft:on_fire" -> "Огонь";
            case "minecraft:drown" -> "Под водой";
            case "minecraft:out_of_world","minecraft:outside_border" -> "Край мира";
            case "minecraft:freeze" -> "Холод";
            default -> actor instanceof net.minecraft.world.entity.Mob?"Нападение моба":"В пути";
        },null);
    }
    private static Incident disputed(String reason,String key) {
        System.out.println("[FrostDeath] owner only · "+reason+" · "+key);
        return new Incident(reason,null);
    }
}
