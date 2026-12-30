package frostdeath;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/** A kill assist, trap, ambiguous last attacker or a delayed fall creates no loot right. */
record Incident(String reason,UUID victor) {
    private static final Set<String> BULLETS=Set.of("tacz:bullet","tacz:bullet_ignore_armor","tacz:bullet_void","tacz:bullet_void_ignore_armor");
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
    }
    static boolean cold(DamageSource source){
        return source.is(DamageTypes.FREEZE)||source.is(net.minecraft.tags.DamageTypeTags.IS_FREEZING);
    }
    static String direct(ServerPlayer a,DamageSource source){
        var direct=source.getDirectEntity();
        if(source.getEntity()!=a)return null;
        if(direct==a&&source.is(DamageTypes.PLAYER_ATTACK))return "Ближний бой";
        if(direct instanceof Projectile shot&&shot.getOwner()==a){
            if(BULLETS.contains(key(source))&&shot.getClass().getName().equals("com.tacz.guns.entity.EntityKineticBullet"))
                return "Выстрел";
            if(source.is(DamageTypes.ARROW)||source.is(DamageTypes.TRIDENT))return "Попадание снаряда";
        }
        return null;
    }
    private static String key(DamageSource source){
        return source.typeHolder().unwrapKey().map(k->k.location().toString()).orElse("");
    }
    static Incident resolve(ServerPlayer p,DamageSource source){
        var actor=source.getEntity();
        String key=key(source);
        var gunner=gunner(p,source);
        if(gunner!=null)return new Incident("Огонь турели",gunner);
        if(actor instanceof ServerPlayer a&&a!=p) {
            if(!Campaign.present(a))return disputed("Источник не подтверждён",key);
            String kind=direct(a,source);
            return kind!=null?new Incident(kind,a.getUUID()):disputed("Косвенный урон",key);
        }
        // Only a tagged environmental freeze can finish a confirmed, still active hit.
        // Vanilla kill messages, natural hazards and outgoing aggression grant no rights.
        var by=FrostDeath.current.shipping.clock.assailant(p.getUUID());
        if(actor==null&&cold(source)){
            var attacker=by==null?null:p.server.getPlayerList().getPlayer(by);
            if(attacker!=null&&attacker!=p&&Campaign.present(attacker))return new Incident("Холод после ранения",by);
            return new Incident("Холод",null);
        }
        if(by!=null)return disputed(source.is(DamageTypes.FALL)?"Падение после удара":"После боя",key);
        if(key.startsWith("frostbases:")||key.isEmpty()||key.startsWith("tacz:")||actor==p)
            return disputed("Неясный источник",key);
        return new Incident(switch(key){
            case "minecraft:fall" -> "Падение";
            case "minecraft:lava","minecraft:in_fire","minecraft:on_fire" -> "Огонь";
            case "minecraft:drown" -> "Под водой";
            case "minecraft:out_of_world","minecraft:outside_border" -> "Край мира";
            default -> actor instanceof net.minecraft.world.entity.Mob?"Нападение моба":"В пути";
        },null);
    }
    private static Incident disputed(String reason,String key) {
        System.out.println("[FrostDeath] owner only · "+reason+" · "+key);
        return new Incident(reason,null);
    }
}
