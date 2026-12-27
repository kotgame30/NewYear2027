package qa.skills;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.world.item.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleMenuProvider;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import com.tiviacz.travelersbackpack.capability.AttachmentUtils;
import com.tacz.guns.inventory.GunSmithTableMenu;
import static qa.skills.Probe.*;
import static qa.skills.ArmoryView.*;

final class Controls {
    static final int[] CODES={71,89,77};
    static KeyMapping[] slots=new KeyMapping[3];
    static void register(RegisterKeyMappingsEvent e){
        for(int i=0;i<3;i++){
            slots[i]=new KeyMapping("qa.press."+(i+1),CODES[i],"qa.temporary");
            e.register(slots[i]);
        }
    }
    static void screen(Minecraft m,String title)throws Exception{
        row("openGui","title",title,"screen",m.screen==null?"-":m.screen.getClass().getName(),
            "width",m.getWindow().getGuiScaledWidth(),"height",m.getWindow().getGuiScaledHeight(),
            "stack",m.player.getMainHandItem().getHoverName().getString(),
            "off",m.player.getOffhandItem().getHoverName().getString(),
            "wearing",AttachmentUtils.isWearingBackpack(m.player));
        Display.shot(m,title);
    }
    static void clear(Minecraft m){
        if(m.screen!=null){m.screen.onClose();m.setScreen(null);}
        if(m.player.containerMenu!=m.player.inventoryMenu)m.player.closeContainer();
    }
    static void setup(ServerPlayer p)throws Exception{
        setUp(p);
        var inv=p.getInventory();
        inv.setItem(3,new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("frostwar:northern_atlas"))));
        inv.setItem(4,(ItemStack)call("privateatlas.FolioService","fresh",new Class[]{ServerPlayer.class,int.class},p,7101));
        var pack=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("travelersbackpack:standard")));
        if(!AttachmentUtils.isWearingBackpack(p))AttachmentUtils.equipBackpack(p,pack);
        AttachmentUtils.synchronise(p);
        inv.setItem(5,new ItemStack(Items.DIAMOND_PICKAXE));inv.setItem(6,new ItemStack(Items.DIAMOND_SWORD));
        inv.setItem(7,new ItemStack(Items.SHIELD));
        inv.setChanged();p.inventoryMenu.broadcastChanges();
        row("srvGear","worn",AttachmentUtils.isWearingBackpack(p),"north",inv.getItem(3).toString(),"survey",inv.getItem(4).toString());
    }
    static void bench(ServerPlayer p,String id){
        var name=ResourceLocation.parse("tacz:"+id);
        p.openMenu(new SimpleMenuProvider((i,bag,player)->new GunSmithTableMenu(i,bag,name),Component.literal(id)),
             buf->buf.writeResourceLocation(name));
    }
    static void step(Display d,Minecraft m,int t)throws Exception{
        if(d.broken!=null)throw new IllegalStateException(d.broken);
        frame=t;
        var s=m.getSingleplayerServer();
        if(t==18){
            m.setScreen(null);
            m.options.guiScale().set(name.contains("small")?3:2);m.resizeDisplay();
            s.execute(()->{
                try{setup(s.getPlayerList().getPlayers().getFirst());d.equipped=true;}
                catch(Throwable a){d.broken=a;}
            });
        }
        if(t==24&&!d.equipped){d.t--;return;}
        if(t==37){
            clear(m);m.setWindowActive(true);
            d.keys(m);m.gui.getChat().clearMessages(false);
        }
        if(t>=55&&t<=75&&(t-55)%10==0){
            int id=(t-55)/10;
            press(m,-CODES[id],1);
            int[] n=new int[3];
            for(int i=0;i<3;i++)while(slots[i].consumeClick())n[i]++;
            press(m,-CODES[id],0);
            row("testSlot","slot",id+1,"actions",n);
        }
        if(t==85)press(m,-66,1);
        if(t==86)press(m,-66,0);
        if(t==105)screen(m,"backpack");
        if(t==114||t==181||t==243||t==305||t==363||t==414)clear(m);
        if(t==120)select(m,3);
        if(t==188)select(m,4);
        if(t==141||t==208)press(m,1,1);
        if(t==142||t==209)press(m,1,0);
        if(t==169)screen(m,"northern");
        if(t==233)screen(m,"survey");
        if(t==252||t==316)s.execute(()->{
            try{bench(s.getPlayerList().getPlayers().getFirst(),t==252?"gun_smith_table":"ammo_workbench");}
            catch(Throwable a){d.broken=a;}
        });
        if(t==291||t==353)screen(m,t<305?"weapons":"cartridges");
        if(t==368)select(m,0);
        if(t==388)press(m,-78,1);
        if(t==389)press(m,-78,0);
        if(t==407)screen(m,"options");
        if(t==427){
            select(m,5);
            s.execute(()->s.overworld().setBlock(SITE.offset(0,1,2),Blocks.STONE.defaultBlockState(),3));
        }
        if(t==455){m.player.setXRot(5);m.player.setYRot(0);press(m,0,1);}
        if(t==471)press(m,0,0);
        if(t==480){
            row("mine","air",m.level.getBlockState(SITE.offset(0,1,2)).isAir(),"wear",m.player.getMainHandItem().getDamageValue());
            select(m,7);
        }
        if(t==495||t==542)press(m,-70,1);
        if(t==496||t==543)press(m,-70,0);
        if(t==513||t==557)screen(m,t<520?"swap":"unswap");
        if(t==575)select(m,6);
        if(t==604)press(m,0,1);
        if(t==605){press(m,0,0);select(m,0);}
        if(t==625)describe(m,"sword-to-gun");
        if(t==637){end();m.stop();}
    }
}
