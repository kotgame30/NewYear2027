package bench;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerPlayer;
import java.util.Arrays;

/**
 * Two controlled survival profiles after puzzle staging. Uses player movement
 * collision, the equipment tick, sword reach/cooldown and normal item use.
 * No direct damage calls, no encounter state writes after the start line.
 */
final class Duet {
    int born=-1,won=-1,turn;
    int[] hits={0,0},attempts={0,0},guards={0,0},wait={0,0};
    float[] low={20,20};
    void setup(GlassBench b)throws Exception{
        // Unlike a connected ServerPlayer, FakePlayer.tick never exhausts its spawn grace.
        var grace=ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");grace.setAccessible(true);
        for(int i=0;i<2;i++){
            var p=(GlassBench.Defender)b.players.get(i);
            p.setInvulnerable(false);p.vulnerable=true;grace.setInt(p,0);
            p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.DIAMOND_HELMET));
            p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.DIAMOND_CHESTPLATE));
            p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.DIAMOND_LEGGINGS));
            p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.DIAMOND_BOOTS));
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.DIAMOND_SWORD));
            if(i==0||!b.mode.equals("mixed"))p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.SHIELD));
            p.getInventory().items.set(1,new ItemStack(Items.GOLDEN_APPLE,4));
            p.setPos(2204.2,65,-2831.5+(i==0?-.7:.7));
            p.setDeltaMovement(Vec3.ZERO);
            p.setOnGround(true);p.addTag("aurora_init");
            wait[i]=b.tick+16+6*i;
        }
        b.check(b.w.getEntity(GlassBench.boss)==null,"no active boss before the crossing");
    }
    void advance(ServerPlayer p,Vec3 to,double speed){
        Vec3 delta=to.subtract(p.position()).multiply(1,0,1);
        p.move(MoverType.PLAYER,delta.normalize().scale(Math.min(speed,delta.length())));
    }
    void tick(GlassBench b)throws Exception{
        if(b.tick==90){setup(b);return;}
        LivingEntity boss=b.w.getEntity(GlassBench.boss) instanceof LivingEntity a?a:null;
        if(b.tick>1460)throw new AssertionError("duet timeout");
        if(won>0){
            if(b.tick==won+22){
                var p=b.players.get(0);var q=b.players.get(1);
                System.out.println("BENCH DUET ticks="+(won-born)+" landed="+Arrays.toString(hits)+" attempts="+Arrays.toString(attempts)
                    +" min="+Arrays.toString(low)+" guards="+Arrays.toString(guards)+" applesLeft="+b.count(p,Items.GOLDEN_APPLE)+","+b.count(q,Items.GOLDEN_APPLE));
                for(var guest:b.players.subList(0,2)){
                    var s=(GlassBench.Defender)guest;
                    System.out.println("BENCH DEFENCE "+s.getName().getString()+" blocks="+s.blocked+" hurt="+s.taken);
                }
                b.check(b.players.subList(0,2).stream().anyMatch(g->((GlassBench.Defender)g).blocked+((GlassBench.Defender)g).taken>0),"a real shield block or incoming wound");
                b.check(Arrays.stream(hits).min().orElse(0)>4,"both allies struck the boss with ordinary attacks");
                b.check(p.isAlive()&&q.isAlive(),"duo survived");
                b.check(b.count(p,Items.POTION)==1&&b.count(q,Items.POTION)==1&&b.players.get(2).getInventory().isEmpty(),"group credit for two combatants");
                b.check(b.count(p,Items.SPYGLASS)+b.count(q,Items.SPYGLASS)==1,"one trophy for the duo");
                b.stores();b.end();
            }
            return;
        }
        if(b.value("llposts","cleared")==1){won=b.tick;return;}
        if(boss!=null&&born<0){
            born=b.tick;
            b.check(boss.getHealth()==320,"unmodified initial health");
        }
        if(b.tick==131){
            b.check(b.players.subList(0,2).stream().allMatch(p->p.getTags().contains("aurora_arena")&&p.getArmorValue()==20&&!p.isInvulnerable()&&p.getActiveEffects().isEmpty()),"two equipped, vulnerable visitors crossed on foot");
        }
        for(int i=0;i<2;i++){
            var p=b.players.get(i);
            // FakePlayer.tick is empty. Run the server's ordinary Player.tick via doTick.
            p.doTick();
            low[i]=Math.min(low[i],p.getHealth());
            if(!p.isAlive())throw new AssertionError("participant died "+i);
            if(b.tick%80==0)System.out.println("BENCH SIDE "+i+" t="+b.tick+" hp="+p.getHealth()+" pos="+p.position()+" guard="+p.isBlocking()+
                    " boss="+(boss==null?"-":boss.getHealth()+" "+boss.position()));
            if(b.tick<98)continue;
            if(boss==null){
                advance(p,new Vec3(2189,65,-2831.5+(i==0?-.74:.74)),.206);
                continue;
            }
            p.lookAt(EntityAnchorArgument.Anchor.EYES,boss.getBoundingBox().getCenter());
            if(p.isUsingItem()&&p.getUsedItemHand()==InteractionHand.MAIN_HAND)continue;
            if(p.getHealth()<10f&&p.getInventory().items.get(1).is(Items.GOLDEN_APPLE)){
                p.stopUsingItem();p.getInventory().selected=1;
                p.getMainHandItem().use(b.w,p,InteractionHand.MAIN_HAND);
                continue;
            }
            p.getInventory().selected=0;
            Vec3 eye=p.getEyePosition();
            boolean reach=boss.getBoundingBox().distanceToSqr(eye)<=8.8&&p.hasLineOfSight(boss);
            if(reach&&p.getAttackStrengthScale(0)>.95&&b.tick>=wait[i]&&(turn==i||b.tick-wait[i]>16)){
                if(p.isUsingItem())p.releaseUsingItem();
                float before=boss.getHealth();
                p.attack(boss);attempts[i]++;
                if(boss.getHealth()<before)hits[i]++;
                turn=1-i;
                wait[i]=b.tick+17;
                wait[turn]=Math.max(wait[turn],b.tick+10);
            }else if(!p.isUsingItem()&&p.getOffhandItem().is(Items.SHIELD)&&!p.getCooldowns().isOnCooldown(Items.SHIELD)){
                p.getOffhandItem().use(b.w,p,InteractionHand.OFF_HAND);guards[i]++;
            }
            if(!reach||p.distanceTo(boss)>2.58){
                var target=boss.position();
                var line=target.subtract(p.position()).multiply(1,0,1).normalize();
                advance(p,target.add(line.z*(i==0?-.792:.792),0,line.x*(i==0?.792:-.792)),p.isUsingItem()?.112:.211);
            }
        }
    }
}
