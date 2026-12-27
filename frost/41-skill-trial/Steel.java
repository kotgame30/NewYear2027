package qa.skills;
import java.util.*;
import static qa.skills.Probe.*;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.bettercombat.network.Packets;
import net.bettercombat.network.ServerNetwork;

/** Dedicated reach, shield and recovery with a normal Better Combat handler. */
final class Steel implements Trial.Extra {
    record Sample(double dist,boolean off,String style){}
    static final List<Sample> PLAN=new ArrayList<>();
    static {
        for(boolean off:new boolean[]{false,true}){
            for(double d:new double[]{1.9,2.7,3.3,4.,5.,8.,12.})PLAN.add(new Sample(d,off,"open"));
            PLAN.add(new Sample(2.5,off,"front"));PLAN.add(new Sample(2.5,off,"back"));
        }
    }
    net.minecraft.server.network.ServerGamePacketListenerImpl receiver;
    int a0,b0;
    @Override public boolean run(Trial t,int tick)throws Exception{
        var a=t.a;var c=t.c;
        if(tick==0){
            var sink=a.connection;
            receiver=new net.minecraft.server.network.ServerGamePacketListenerImpl(t.w.getServer(),
                new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND),a,
                net.minecraft.server.network.CommonListenerCookie.createInitial(a.getGameProfile(),false));
            a.connection=sink;t.clear(a);t.clear(c);t.clearDeck();t.setSword(a,Items.DIAMOND_SWORD);
            a.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.IRON_SWORD));
            t.b.setPos(Trial.SITE.offset(-5,0,0).getBottomCenter());
        }
        if(tick<33)return false;
        int n=(tick-33)/19,local=(tick-33)%19;
        if(n==PLAN.size())return true;
        var x=PLAN.get(n);
        if(local==0){
            a.ready();c.ready();a.stopUsingItem();c.stopUsingItem();c.held(Items.AIR);
            a.setPos(Trial.SITE.getBottomCenter());c.setPos(a.position().add(0,0,x.dist));
            a.setYRot(0);a.setXRot(0);
            if(!x.style.equals("open"))c.faceShield();
            if(x.style.equals("back")){c.setYRot(0);c.setYHeadRot(0);c.setYBodyRot(0);}
            a0=a.getMainHandItem().getDamageValue();b0=a.getOffhandItem().getDamageValue();
            var req=new Packets.C2S_AttackRequest(x.off?1:0,false,a.getInventory().selected,c,List.of(c));
            ServerNetwork.handleAttackRequest(req,t.w.getServer(),a,receiver);
        }
        if(local==7)row("steel","d",x.dist,"off",x.off,"style",x.style,"blocked",c.isBlocking(),
            "viewZ",c.getViewVector(1).z,"damage",20-c.getHealth(),"main",a.getMainHandItem().getDamageValue()-a0,
            "left",a.getOffhandItem().getDamageValue()-b0);
        return false;
    }
}
