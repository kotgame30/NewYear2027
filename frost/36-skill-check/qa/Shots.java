package qa.skills;

import static qa.skills.Probe.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.common.NeoForge;
import com.tacz.guns.api.entity.*;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.*;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.api.event.common.*;

final class Shots implements Trial.Extra {
    Trial t;
    IGunOperator op;
    ItemStack gun, reserve;
    IGun api;
    int starts, fires, hurt, hits, reloads;
    boolean cancel, head;
    String kind, result, repeat;
    int initial;
    record Contact(java.util.UUID bullet,java.util.UUID victim) {}
    final java.util.Set<Contact> observed=new java.util.HashSet<>(), applied=new java.util.HashSet<>();
    int components;
    net.minecraft.world.entity.LivingEntity interceptor;
    boolean blockContact;

    void vanilla(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e) {
        if(e.getNewDamage()<=0||e.getSource().getEntity()!=t.a||e.getEntity()!=subject)return;
        if(e.getSource().getDirectEntity() instanceof com.tacz.guns.entity.EntityKineticBullet projectile){
            components++;
            applied.add(new Contact(projectile.getUUID(),subject.getUUID()));
        }
    }
    void veto(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent e) {
        if(blockContact && e.getEntity()==subject && e.getSource().getEntity()==t.a)e.setCanceled(true);
    }
    net.minecraft.world.entity.LivingEntity subject;
    void spawned(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e) {
        if(e.getEntity() instanceof com.tacz.guns.entity.EntityKineticBullet bullet
                &&bullet.getOwner()==t.a){
            var v=bullet.getDeltaMovement();
            var d=subject.position().subtract(bullet.position());
            row("trajectory","kind",kind,"vx",v.x,"vy",v.y,"vz",v.z,
                    "x",d.x,"y",d.y,"z",d.z,"height",subject.getBbHeight());
        }
    }
    String bullet="-", contact="-";

    void start(GunShootEvent e) {
        if(e.getShooter()!=t.a)return;
        starts++;
        if(cancel)e.setCanceled(true);
    }
    void fire(GunFireEvent e) {if(e.getShooter()==t.a)fires++;}
    void pre(EntityHurtByGunEvent.Pre e) {
        if(e.getAttacker()!=t.a)return;
        contact=e.getHurtEntity()==subject?"target":e.getHurtEntity().getType().toString();
        hurt++;head=e.isHeadShot();
        bullet=e.getBullet().getClass().getSimpleName();
    }
    void post(EntityHurtByGunEvent.Post e) {
        if(e.getAttacker()!=t.a)return;
        hits++;
        if(e.getHurtEntity()==subject&&e.getBullet()!=null)
            observed.add(new Contact(e.getBullet().getUUID(),subject.getUUID()));
    }
    void reload(GunReloadEvent e) {if(e.getEntity()==t.a)reloads++;}
    int rounds() {return api.getCurrentAmmoCount(gun)+(api.hasBulletInBarrel(gun)?1:0);}
    ShootResult shoot(){return op.shoot(()->pitch(),()->0f);}
    float pitch(){return "first".equals(kind)||"after".equals(kind)?3f:13f;}
    void act(String action){
        t.clearDeck();
        kind=action;
        interceptor=null;
        var a=t.a;var c=t.c;
        a.ready();c.ready();
        a.setPos(Trial.SITE.getBottomCenter());
        a.setYRot(0);a.setXRot(pitch());
        observed.clear();applied.clear();components=0;
        c.stopUsingItem();
        c.held(Items.AIR);
        c.armor(kind.equals("diamond"));
        if(kind.equals("shield"))c.faceShield();
        blockContact=kind.equals("denied");
        if(kind.equals("wall"))for(int i=0;i<3;i++)t.w.setBlock(Trial.SITE.south(2).above(i),
            net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),3);
        c.setPos(a.position().add("miss".equals(kind)||"after".equals(kind)?6:0,0,3));
        subject=c;
        if ("after".equals(kind)) {
            var mob=net.minecraft.world.entity.EntityType.IRON_GOLEM.create(t.w);
            mob.setPos(a.position().add(0,0,4));
            mob.setNoAi(true);
            t.w.addFreshEntity(mob);
            subject=mob;
        }
        if ("intercept".equals(kind)) {
            var mob=net.minecraft.world.entity.EntityType.IRON_GOLEM.create(t.w);
            mob.setPos(a.position().add(0,0,1.8));
            mob.setNoAi(true);
            t.w.addFreshEntity(mob);
            interceptor=mob;
        }
        cancel="cancel".equals(kind);
        starts=fires=hurt=hits=0;head=false;bullet="-";
        contact="-";
        initial=rounds();
        t.begin("tacz-"+kind);
        result=shoot().name();
        repeat=kind.equals("first")?shoot().name():"-";
    }
    void finish(){
        t.trace();
        var match=new java.util.HashSet<>(observed);
        match.retainAll(applied);
        row("confirm","kind",kind,"taCZ",observed.size(),"damageParts",components,"dedup",applied.size(),
            "credits",match.size(),"armor",subject.getArmorValue(),"shield",subject.isBlocking());
        if(kind.equals("wall"))for(int i=0;i<3;i++)t.w.removeBlock(Trial.SITE.south(2).above(i),false);
        blockContact=false;
        row("tacz","kind",kind,"result",result,"repeat",repeat,"initial",initial,"remaining",rounds(),
                "shoot",starts,"fire",fires,"pre",hurt,"post",hits,"projectile",bullet,"head",head,
                "contact",contact,"target",subject.getMaxHealth()-subject.getHealth(),"body",subject.getType().toString());
        if(interceptor!=null){
            row("bulletIntercept","other",interceptor.getMaxHealth()-interceptor.getHealth(),
                "target",subject.getMaxHealth()-subject.getHealth(),"targetCredits",match.size());
            interceptor.discard();
        }
        if(subject!=t.c)subject.discard();
    }
    public boolean run(Trial trial,int tick) throws Exception {
        t=trial;
        var a=t.a;
        if(tick==0) {
            var bus=NeoForge.EVENT_BUS;
            bus.addListener(this::vanilla);
            bus.addListener(net.neoforged.bus.api.EventPriority.HIGH,this::veto);
            bus.addListener(this::spawned);
            bus.addListener(this::start);
            bus.addListener(this::fire);
            bus.addListener(this::pre);
            bus.addListener(this::post);
            bus.addListener(this::reload);
            a.ready();
            t.max(a);
            t.b.setPos(Trial.SITE.getBottomCenter().add(-4,0,0));
            a.setPos(Trial.SITE.getBottomCenter());
            a.getInventory().clearContent();
            gun=GunItemBuilder.create().setId(ResourceLocation.parse("tacz:glock_17"))
                    .setAmmoCount(1).setAmmoInBarrel(true).setFireMode(FireMode.SEMI).build(t.w.registryAccess());
            reserve=AmmoItemBuilder.create().setId(ResourceLocation.parse("tacz:9mm")).setCount(12).build();
            a.setItemInHand(InteractionHand.MAIN_HAND,gun);
            a.getInventory().setItem(10,reserve);
            api=(IGun)gun.getItem();
            op=IGunOperator.fromLivingEntity(a);
            op.initialData();
            op.draw(a::getMainHandItem);
            row("gun","id",api.getGunId(gun).toString(),"loaded",rounds(),"ammo",reserve.getCount(),
                    "charge",net.neoforged.neoforge.event.EventHooks.onArrowLoose(gun,t.w,a,10,true));
        }
        // FakePlayer.tick is empty. Run ServerPlayer.doTick to exercise the mod's reload state.
        a.doTick();
        if(tick>0){
            a.setPos(Trial.SITE.getBottomCenter());
            a.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            t.c.setPos(a.position().add(tick>=55&&tick<=180?6:0,0,3));
            t.c.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            // Prime the mod's normal server-side position history for this target.
            com.tacz.guns.util.HitboxHelper.onPlayerTick(t.c);
        }
        switch(tick){
            case 30->act("first");
            case 50->act("cancel");
            case 70->act("miss");
            case 90->act("empty");
            case 42,62,82,102,180,203,223,243,263,283,303->finish();
            case 191->act("body");
            case 211->act("diamond");
            case 231->act("shield");
            case 251->act("wall");
            case 271->act("denied");
            case 291->act("intercept");
            case 109->{
                op.reload();
                row("reload","phase","start","loaded",rounds(),"reserve",reserve.getCount(),"calls",reloads);
            }
            case 114->row("reload","phase","during","result",shoot().name(),"loaded",rounds());
            case 167->{
                row("reload","phase","finish","loaded",rounds(),"reserve",reserve.getCount(),"calls",reloads);
                act("after");
            }
        }
        return tick>=304;
    }
}
