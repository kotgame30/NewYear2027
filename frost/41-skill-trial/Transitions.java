package qa.skills;
import static qa.skills.Probe.*;
import static qa.skills.ArmoryView.*;
import net.minecraft.client.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.common.NeoForge;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tiviacz.travelersbackpack.capability.AttachmentUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

/** Local demo, genuine input / third person. Inspect both hands before, during and after a cast. */
final class Transitions {
    static void info(Display d,Minecraft m,int slot,String key,boolean snap)throws Exception{
        int stamp=frame;
        var p=m.player;
        var op=IClientPlayerGunOperator.fromLocalPlayer(p);
        row("gearView","tick",stamp,"slug",key,"slot",slot,"view",m.options.getCameraType().name(),
            "hand",p.getMainHandItem().getItem().toString(),"off",p.getOffhandItem().getItem().toString(),
            "use",p.isUsingItem(),"shield",p.isBlocking(),"ads",op.getClientAimingProgress(1),
            "pack",AttachmentUtils.isWearingBackpack(p),"screen",m.screen==null?"-":m.screen.getClass().getName());
        var s=m.getSingleplayerServer();
        s.execute(()->{
            try{
                var a=s.getPlayerList().getPlayers().getFirst();
                var stack=a.getInventory().getItem(slot);
                var gun=(IGun)stack.getItem();
                int mag=gun.getCurrentAmmoCount(stack)+(gun.hasBulletInBarrel(stack)?1:0);
                var ammo=a.getInventory().getItem(9+slot);
                int spare=0;
                for(int i=0;i<36;i++){
                    var b=a.getInventory().getItem(i);
                    if(!b.isEmpty()&&ItemStack.isSameItemSameComponents(ammo,b))spare+=b.getCount();
                }
                row("gearServer","tick",stamp,"slug",key,"slot",slot,"mag",mag,"spare",spare,
                    "shield",a.isBlocking(),"hp",target.getHealth(),"survival",a.gameMode.isSurvival(),
                    "hand",a.getMainHandItem().getItem().toString(),"off",a.getOffhandItem().getItem().toString());
            }catch(Throwable failure){d.broken=failure;}
        });
        if(snap) Display.shot(m,G[slot]+"-"+key);
    }
    static void step(Display d,Minecraft m,int t)throws Exception{
        if(d.broken!=null)throw new IllegalStateException(d.broken);
        frame=t;
        var s=m.getSingleplayerServer();
        if(t==18){
            m.setScreen(null);m.options.guiScale().set(2);m.resizeDisplay();
            NeoForge.EVENT_BUS.addListener(ArmoryView::fired);
            NeoForge.EVENT_BUS.addListener(ArmoryView::reload);
            NeoForge.EVENT_BUS.addListener(ArmoryView::damaged);
            s.execute(()->{
                try{
                    ServerPlayer p=s.getPlayerList().getPlayers().getFirst();
                    p.setGameMode(GameType.SURVIVAL);
                    setUp(p);
                    p.setItemInHand(InteractionHand.OFF_HAND,p.getInventory().removeItemNoUpdate(7));
                    if(!AttachmentUtils.isWearingBackpack(p)){
                        var pack=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("travelersbackpack:standard")));
                        AttachmentUtils.equipBackpack(p,pack);
                    }
                    AttachmentUtils.synchronise(p);
                    p.getInventory().setChanged();p.inventoryMenu.broadcastChanges();
                    d.equipped=true;
                }catch(Throwable failure){d.broken=failure;}
            });
        }
        if(t==24&&!d.equipped){d.t--;return;}
        if(t==49){
            m.setScreen(null);m.setWindowActive(true);
            m.gui.getChat().clearMessages(false);select(m,3);
        }
        if(t<64)return;
        int idx=(t-64)/177, q=(t-64)%177;
        if(idx==3){
            if(q==2){select(m,3);m.options.setCameraType(CameraType.THIRD_PERSON_FRONT);}
            if(q==24)press(m,0,1);
            if(q==25)press(m,0,0);
            if(q==28||q==31||q==39)info(d,m,2,"slash-"+q,true);
            if(q==50){m.options.setCameraType(CameraType.FIRST_PERSON);end();m.stop();}
            return;
        }
        switch(q){
            case 0->{
                m.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                select(m,idx);m.player.setXRot(4);m.player.setYRot(0);
            }
            case 29->info(d,m,idx,"ready",true);
            case 31->press(m,1,1);
            case 46->info(d,m,idx,"aim",true);
            case 49,51,53->press(m,0,1);
            case 50,52,54->press(m,0,0);
            case 55->info(d,m,idx,"recoil",true);
            case 56->press(m,1,0);
            case 58->select(m,3);
            case 67->press(m,1,1);
            case 79->info(d,m,idx,"defend",true);
            case 83->press(m,1,0);
            case 90->{m.options.setCameraType(CameraType.THIRD_PERSON_BACK);select(m,idx);}
            case 122->press(m,-82,1);
            case 123->press(m,-82,0);
            case 132->info(d,m,idx,"rearm",true);
            case 133->select(m,3);
            case 165->info(d,m,idx,"after",true);
        }
    }
}
