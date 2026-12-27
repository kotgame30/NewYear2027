package lynx.qa;

import java.util.*;
import com.mojang.authlib.GameProfile;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.*;
import net.minecraft.server.level.*;
import net.minecraft.server.network.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import fw.lynx.Lynx;

/**
 * Headless arena comparison. Enter after the existing scripted cooperative
 * fixture opens the five controls and resets the arena. From the first E1
 * step each body is a normal ServerPlayer except for a local packet sink.
 * A local input driver calls doTick in lieu of a network connection. No
 * movement packets, scripted damage, position corrections or healing.
 */
final class Duet {
    static final class Sink extends ServerGamePacketListenerImpl {
        Sink(ServerPlayer p) {
            super(p.serverLevel().getServer(),new Connection(PacketFlow.SERVERBOUND),p,
                  CommonListenerCookie.createInitial(p.getGameProfile(),false));
        }
        @Override public void send(Packet<?> packet){}
        @Override public void send(Packet<?> packet,PacketSendListener callback){}
    }
    private final class Walker {
        final ServerPlayer p;
        final double side;
        int strikes,hits,blocking;
        float minimum=20;
        double maxStep;
        boolean admitted;
        Walker(int i,double shift){
            side=shift;
            p=new ServerPlayer(r.w.getServer(),r.w,
                new GameProfile(new UUID(159311L,i),"LynxFoot"+i),ClientInformation.createDefault());
            p.connection=new Sink(p);
            p.setGameMode(GameType.SURVIVAL);
            p.addTag("aurora_init");
            p.moveTo(4105.5+shift,72,-118.5,0,0);
            p.setOnGround(true);
            p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
            p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
            p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));
            p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));
            p.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_SWORD));
            if(!raw)p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.SHIELD));
            r.w.addNewPlayer(p);
            r.actors.add(p);
            party.directory.put(p.getUUID(),p);
            if(p.isCreative()||p.isInvulnerable()||p.isSpectator())
                throw new AssertionError("Invalid arena player");
        }
        void act(Lynx l,int age){
            Vec3 from=p.position();
            Vec3 aim=l!=null?l.getBoundingBox().getCenter():new Vec3(4105.5+side,73.41,-96.5);
            Vec3 d=aim.subtract(p.getEyePosition());
            float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
            p.setYRot(yaw);
            p.setYHeadRot(yaw);
            p.setYBodyRot(yaw);
            p.setXRot((float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance())));
            boolean active=l!=null&&!l.clip().equals("defeat");
            int t=active?l.clipTicks():0;
            String c=active?l.clip():"";
            boolean defend=!raw&&switch(c){
                case "rush","retrace"->t>=4&&t<27||c.equals("retrace")&&t>=34&&t<=45;
                case "arc","pendulum"->t>=2&&t<=16;
                case "riposte"->t<=15;
                case "vault"->t>=16&&t<=31;
                case "bell"->t>=14&&t<43;
                case "volley","draw_ice"->t<=14;
                case "plunge","flurry"->t>=16&&t<=35;
                case "pounce","stalk"->true;
                default->false;
            };
            boolean parry=!raw&&c.equals("brace")&&t<19;
            if(defend){
                if(!p.isUsingItem()&&!p.getOffhandItem().isEmpty())
                    p.gameMode.useItem(p,r.w,p.getOffhandItem(),InteractionHand.OFF_HAND);
            }else if(p.isUsingItem())p.releaseUsingItem();
            if(p.isBlocking())blocking++;
            boolean jump=false;
            if(c.equals("toll")&&!raw){
                double travel=p.position().subtract(l.attackOrigin()).horizontalDistance()/1.12;
                for(int i=0;i<3;i++)if(Math.abs(t+5-22-i*28-travel)<2)jump=true;
            }
            boolean approach=won<0&&!defend&&!parry&&d.horizontalDistance()>2.28&&d.y<3;
            p.setJumping(jump||approach&&p.horizontalCollision);
            p.zza=approach?.98f:0;
            p.xxa=0;
            // The first synchronous W11 run lost every second actor's swing
            // to vanilla hurt resistance. Partners now wait out that same
            // interval in both builds. A solo actor uses ordinary cooldown.
            if(active&&(team.size()==1||l.invulnerableTime<=10)&&
                    !parry&&!defend&&!p.isUsingItem()&&p.canInteractWithEntity(l,0)
                    &&p.hasLineOfSight(l)&&p.getAttackStrengthScale(.25f)>.97){
                float old=l.getHealth();
                p.attack(l);p.swing(InteractionHand.MAIN_HAND);strikes++;
                if(l.getHealth()<old||l.clip().equals("defeat"))hits++;
            }
            p.doTick();
            maxStep=Math.max(maxStep,p.position().distanceTo(from));
            minimum=Math.min(minimum,p.getHealth());
            admitted|=party.admitted(p);
            if(age%100==0||age==5)r.say("WALKER "+p.getScoreboardName()+" "+p.position()+" hp="+p.getHealth()+" hits="+hits+" block="+blocking);
        }
        void report(){
            r.say("WALKER_RESULT "+p.getScoreboardName()+" counted="+p.getTags().contains("trace_lynx_won")+
                  " hp="+p.getHealth()+" min="+minimum+" hits="+hits+" swings="+strikes+" block="+blocking+
                  " durability="+p.getOffhandItem().getDamageValue()+" peak="+maxStep);
        }
    }
    private final FjordTest r;
    private final Party party;
    private final List<Walker> team=new ArrayList<>();
    private final boolean raw;
    private int start=-1,won=-1;
    Duet(Party party) {
        this.party=party;
        r=party.r;
        raw=r.mode.equals("trade");
        party.remove(party.a);party.remove(party.b);
        if(r.mode.equals("duet")){
            team.add(new Walker(1,-.38));team.add(new Walker(2,.38));
        }else team.add(new Walker(1,0));
    }
    void play(int age) {
        Lynx l=party.boss();
        if(l!=null&&start<0){
            start=age;
            r.check(l.getHealth()==210,"real start at 210");
        }
        if(l!=null&&age%80==0)r.say("DUET action="+l.clip()+" hp="+l.getHealth()+" tick="+l.clipTicks());
        for(var a:team)a.act(l,age);
        if(knownDeath()){
            r.check(start>=0,"died in combat");
            for(var a:team)a.report();
            r.say("ARENA_RESULT "+r.mode+" loss ticks="+(age-start));
            party.close();r.done();return;
        }
        if(age>190&&start<0)throw new AssertionError("No entry");
        if(start>=0&&won<0){
            if(l==null)throw new AssertionError("boss gone during benchmark");
            if(l.clip().equals("defeat"))won=age;
        }
        if(won>0&&age-won>62){
            for(var a:team){
                a.report();
                r.check(a.admitted&&a.hits>=2&&a.maxStep<3,"admitted player had legal melee hits");
                r.check(a.p.getTags().contains("trace_lynx_won"),"W11 counted "+a.p.getScoreboardName());
            }
            r.check(l==null,"no respawn after team win");
            r.say("ARENA_RESULT "+r.mode+" won ticks="+(won-start));
            party.close();r.done();
        }
    }
    private boolean knownDeath(){return team.stream().anyMatch(a->!a.p.isAlive());}
}
