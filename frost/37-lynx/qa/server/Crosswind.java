package lynx.qa;

import java.util.UUID;
import com.mojang.authlib.GameProfile;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Attribute and lifecycle fixture on the D5 deck. The control is a fixed
 * FakePlayer. The other body is a normal ServerPlayer raising its own shield.
 * Neither body represents a pathfinding or movement benchmark. */
final class Crosswind {
    final FjordTest r;
    final Party party;
    final ServerPlayer p,control;
    long sent=-1;
    static final ResourceLocation GUST=ResourceLocation.fromNamespaceAndPath("bluetrace","crosswind");
    int hits,frames,shield,crouch,other;

    Crosswind(FjordTest test) throws Exception{
        r=test;
        party=r.party=new Party(test);
        control=party.a;
        p=new ServerPlayer(r.w.getServer(),r.w,
            new GameProfile(new UUID(159311L,137),"ShieldTest"),ClientInformation.createDefault());
        p.connection=new Duet.Sink(p);
        p.setGameMode(GameType.SURVIVAL);
        p.addTag("aurora_init");
        r.move(p,3865.5,114,22.5);
        p.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.SHIELD));
        r.w.addNewPlayer(p);r.actors.add(p);party.directory.put(p.getUUID(),p);
        r.check(!r.flags().containsKey("dl_calm")&&p.isAlive()&&!p.isInvulnerable(),"gust enabled on fresh D5");
    }
    void tick(){
        long now=r.w.getGameTime();
        if(sent<0&&now%120!=100)return;
        if(sent>=0){
            if(now!=sent+1)throw new AssertionError("Skipped tick");
            int cycle=(int)(sent%120);
            boolean wind=cycle<41;
            boolean blocking=cycle<10;
            boolean bent=cycle>=20&&cycle<26;
            if(wind!=party.wind(control))throw new AssertionError("D5 timing at "+cycle);
            if(wind)hits++;
            if(wind&&(blocking!=p.isBlocking()||bent!=p.isShiftKeyDown()))throw new AssertionError("Input at "+cycle);
            if(wind&&blocking)shield++;
            if(wind&&bent)crouch++;
            boolean applied=wind&&!blocking&&!bent;
            if(applied!=party.wind(p))throw new AssertionError("D5 wind protection at "+cycle+" blocked="+p.isBlocking());
            var attr=p.getAttribute(Attributes.MOVEMENT_SPEED);
            // A live patrol can also apply pollen on this same bridge.
            // Compare against a copy with just the gust removed, never
            // strip other status effects off either participant.
            var calm=new AttributeInstance(Attributes.MOVEMENT_SPEED,x->{});
            calm.replaceFrom(attr);
            var active=attr.getModifier(GUST);
            if(applied&&(active==null||active.operation()!=AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
                       ||Math.abs(active.amount()+.18)>1.e-6))throw new AssertionError("wrong gust "+active);
            if(calm.removeModifier(GUST)!=applied)throw new AssertionError("copy "+cycle);
            if(!(calm.getValue()>0)||Math.abs(attr.getValue()/calm.getValue()-(applied?.82:1))>1.e-6)
                throw new AssertionError("D5 strength at "+cycle+" speed="+attr.getValue()+" "+attr.getModifiers());
            if(!calm.getModifiers().isEmpty()&&other++==0)
                System.out.println("LYS D5 OTHER "+cycle+" "+calm.getModifiers());
            if(cycle==15){
                r.check(!p.getAttributes().save().toString().contains("bluetrace:crosswind"),"gust is transient in attribute NBT");
                NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(p));
                r.check(!party.wind(p)&&party.wind(control),"logout event releases just one body");
            }
            if(cycle==16)r.check(party.wind(p),"one modifier restored on following tick");
            if(++frames==120){
                r.check(hits==41&&shield==10&&crouch==6&&!party.wind(p)&&!party.wind(control),
                    "D5 120 ticks wind="+hits+" shield="+shield+" crouch="+crouch+" clear="+(120-hits)+" other="+other);
                party.close();r.done();return;
            }
        }
        // ServerTickEvent.Pre reads this clock value on the next step.
        sent=now;
        int phase=(int)(now%120);
        r.move(p,4048.5,102,-243.5);
        r.move(control,4046.5,102,-243.5);
        if(phase==100)p.gameMode.useItem(p,r.w,p.getOffhandItem(),InteractionHand.OFF_HAND);
        if(phase==10)p.releaseUsingItem();
        p.setShiftKeyDown(phase>=20&&phase<26);
        p.doTick();
    }
}
