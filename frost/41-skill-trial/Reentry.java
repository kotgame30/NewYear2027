package qa.skills;
import static qa.skills.Probe.*;
import static qa.skills.ArmoryView.*;
import net.minecraft.client.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import com.tacz.guns.api.item.IGun;
import com.tiviacz.travelersbackpack.capability.AttachmentUtils;

/** Consecutive real demo restarts after view-final, without giving or moving items on login. */
final class Reentry {
    static boolean again=name.startsWith("carry-read");
    static void state(Player p,String stage){
        var bag=p.getInventory();
        for(int i=0;i<3;i++){
            var stack=bag.getItem(i);
            if(!(stack.getItem() instanceof IGun gun))throw new IllegalStateException("Absent weapon "+i);
            var ammo=bag.getItem(i+9);
            row("carry","stage",stage,"client",p.level().isClientSide(),"slot",i,
                "id",gun.getGunId(stack).toString(),"loaded",gun.getCurrentAmmoCount(stack),
                "chamber",gun.hasBulletInBarrel(stack),"spare",ammo.getCount(),
                "pack",AttachmentUtils.isWearingBackpack(p),"shield",bag.getItem(7).is(Items.SHIELD),
                "arrows",bag.getItem(8).getCount(),"blade",bag.getItem(3).is(Items.IRON_SWORD));
        }
    }
    static void snapshot(Display d,Minecraft m,String tag){
        state(m.player,tag);
        var s=m.getSingleplayerServer();
        s.execute(()->{
            try{state(s.getPlayerList().getPlayers().getFirst(),tag);}
            catch(Throwable failure){d.broken=failure;}
        });
    }
    static void step(Display d,Minecraft m,int t)throws Exception{
        if(d.broken!=null)throw new IllegalStateException(d.broken);
        frame=t;
        if(t==30){m.setScreen(null);m.setWindowActive(true);m.options.setCameraType(CameraType.FIRST_PERSON);}
        // A hidden demo window does not consume keyboard actions until the first
        // mouse click. Deliver one ordinary aim click inside this demo on entry.
        if(t==38)press(m,1,1);
        if(t==39)press(m,1,0);
        if(t==48){
            if(!com.tacz.guns.util.InputExtraCheck.isInGame())throw new IllegalStateException("Start in active demo");
            snapshot(d,m,"login");
        }
        if(t<61)return;
        int span=again?74:184;
        int i=(t-61)/span,q=(t-61)%span;
        if(i==3){
            if(q==2)snapshot(d,m,"finish");
            if(q==12){end();m.stop();}
            return;
        }
        if(q==0){select(m,i);m.player.setXRot(4);m.player.setYRot(0);}
        if(q==33)describe(m,G[i]+"-return");
        if(q==39)press(m,again?0:-82,1);
        if(q==40)press(m,again?0:-82,0);
        if(q==span-5)describe(m,G[i]+"-after");
    }
}
