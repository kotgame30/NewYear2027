package qa.skills;

import static qa.skills.Probe.*;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.bettercombat.logic.PlayerAttackHelper;
import net.bettercombat.logic.WeaponRegistry;
import net.bettercombat.network.Packets;
import net.bettercombat.network.ServerNetwork;

final class Melee implements Trial.Extra {
    CompoundTag root, original;
    boolean existed;
    double initial;
    String condition;
    net.minecraft.server.network.ServerGamePacketListenerImpl receiver;
    void examine(Trial t,String item) {
        var i=BuiltInRegistries.ITEM.get(ResourceLocation.parse(item));
        if(i==Items.AIR) return;
        var a=t.a;
        a.held(i);
        a.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(i));
        var attr=WeaponRegistry.getAttributes(a.getMainHandItem());
        var hands=new ArrayList<String>();
        for(int step=0;step<4;step++) {
            var next=PlayerAttackHelper.getCurrentAttack(a,step);
            hands.add(next==null?"-":next.isOffHand()?"off":"main");
        }
        row("weapon","item",item,"profile",attr!=null,"heavy",attr!=null&&attr.isTwoHanded(),
            "dual",PlayerAttackHelper.isDualWielding(a),"sequence",hands,
            "cooldown",PlayerAttackHelper.getAttackCooldownTicksCapped(a));
    }

    public boolean run(Trial t,int tick)throws Exception{
        var a=t.a;var b=t.b;var c=t.c;
        if(tick==0){
            for(String key:List.of("minecraft:diamond_sword","minecraft:diamond_axe","minecraft:trident",
                    "minecraft:bow","minecraft:shield","simplyswords:diamond_claymore",
                    "simplyswords:diamond_greathammer","simplyswords:diamond_rapier","tacz:modern_kinetic_gun",
                    "ars_nouveau:novice_spell_book")) examine(t,key);
            // NeoForge's FakePlayer listener intentionally discards interact packets.
            // Use the ordinary server dispatch method on an unconnected local test object.
            var sink=a.connection;
            receiver=new net.minecraft.server.network.ServerGamePacketListenerImpl(t.w.getServer(),
                new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND),a,
                net.minecraft.server.network.CommonListenerCookie.createInitial(a.getGameProfile(),false));
            a.connection=sink;
            t.setSword(a,Items.DIAMOND_SWORD);
            a.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.IRON_SWORD));
            var store=field(field("groundwork.Integrated","current"),"store");
            root=(CompoundTag)call(store,"view",Trial.NONE);
            existed=root.contains("pacts");
            var list=root.getCompound("pacts");
            original=list.copy();
            var bond=new CompoundTag();
            bond.putString("a",a.getStringUUID());
            bond.putString("b",b.getStringUUID());
            bond.putLong("until",Long.MAX_VALUE);
            list.put("qa-only",bond);
            root.put("pacts",list);
        }
        if(tick==80){
            if(existed)root.put("pacts",original);else root.remove("pacts");
            a.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
            return true;
        }
        if(tick%20==1){
            int combo=tick/20;
            int rank=combo>=2?1:0;
            t.ranks(a)[11]=rank;
            a.ready();b.ready();c.ready();
            a.setPos(Trial.SITE.getBottomCenter());
            c.setPos(a.position().add(0,0,1.8));
            b.setPos(a.position().add(.75,0,1.8));
            a.setXRot(0);
            a.setYRot(0);
            var hand=PlayerAttackHelper.getCurrentAttack(a,combo);
            condition="dual-"+combo;
            initial=c.getHealth();
            t.begin(condition);
            // Dispatch the same server handler the mod uses for its own combo packets.
            var request=new Packets.C2S_AttackRequest(combo,false,a.getInventory().selected,c,List.of(c,b));
            row("combo","step",combo,"ally",groundwork.SkillBridge.paired(a,b),"rank",rank,
                    "off",hand!=null&&hand.isOffHand(),"viaVanilla",Packets.C2S_AttackRequest.UseVanillaPacket);
            ServerNetwork.handleAttackRequest(request,t.w.getServer(),a,receiver);
        }else if(tick%20==5){
            t.trace();
            row("dual","action",condition,"target",initial-c.getHealth(),"ally",20-b.getHealth(),
                "mainDurability",a.getMainHandItem().getDamageValue(),"offDurability",a.getOffhandItem().getDamageValue());
        }
        return false;
    }
}
