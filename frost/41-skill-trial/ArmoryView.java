package qa.skills;
import java.util.*;
import static qa.skills.Probe.*;
import static qa.skills.Display.shot;
import net.minecraft.client.*;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.GameRules;
import net.minecraft.server.level.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.NeoForge;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.*;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.event.common.GunFireEvent;
import com.mojang.blaze3d.platform.InputConstants;

/** Runs only through the inherited local demo guard. No external keyboard or mouse events. */
final class ArmoryView {
    static final boolean CENTER=name.startsWith("turn-")||name.startsWith("view-");
    static final BlockPos SITE=CENTER?new BlockPos(1704,244,-1564):new BlockPos(1696,244,-1568);
    static final String[] G={"glock_17","sks_tactical","m870"}, A={"9mm","762x39","12g"};
    static final int[] COUNT={17,10,5};
    static volatile LivingEntity target;
    static volatile int frame;
    static void fired(GunFireEvent e){
        row("clientFire","client",e.getShooter().level().isClientSide(),"tick",frame);
    }
    static void reload(com.tacz.guns.api.event.common.GunReloadEvent e){
        row("clientReload","client",e.getEntity().level().isClientSide(),"tick",frame);
    }
    static void damaged(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e){
        if(e.getEntity()==target)row("clientHit","hp",e.getNewDamage(),"tick",frame,"source",e.getSource().typeHolder().getRegisteredName());
    }
    static void setUp(ServerPlayer p){
        var w=p.serverLevel();
        var server=w.getServer();
        server.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,server);
        w.setDayTime(4200);w.setWeatherParameters(12000,0,false,false);
        for(int x=-5;x<=5;x++)for(int z=-4;z<=13;z++)for(int y=-1;y<6;y++){
            var mat=Blocks.AIR;
            if(y==-1)mat=(z%5==0||Math.abs(x)==5)?Blocks.STRIPPED_DARK_OAK_LOG:Blocks.SPRUCE_PLANKS;
            if(y>=0&&(Math.abs(x)==5||z==13||z==-4)){
                if(y<=1)mat=Blocks.DEEPSLATE_BRICKS;
                if(z==13||z==-4)mat=y==1||y==5?Blocks.POLISHED_DEEPSLATE:Blocks.DEEPSLATE_BRICKS;
                if((Math.abs(x)==5&&z%4==0)||(z==13&&x%3==0))mat=y==2?Blocks.WEATHERED_CUT_COPPER:Blocks.SPRUCE_LOG;
                if(Math.abs(x)==5&&y==5)mat=Blocks.DARK_OAK_PLANKS;
                if(Math.abs(x)==5&&y==2&&Math.abs(z%4)==2)mat=Blocks.LANTERN;
            }
            if(z==12&&y>=1&&y<5)mat=(Math.abs(x)==2?Blocks.BLUE_WOOL:Math.abs(x)==1?Blocks.SHROOMLIGHT:Blocks.DARK_OAK_LOG);
            if(y==5&&z>=10)mat=Blocks.SPRUCE_PLANKS;
            if(y==0&&z==10&&Math.abs(x)==3)mat=Blocks.BARREL;
            if(y==1&&z==10&&Math.abs(x)==3)mat=Blocks.LANTERN;
            if(CENTER){
                if(z==-4 && y>=0){
                    if(Math.abs(x)==3)mat=y==2?Blocks.WEATHERED_CUT_COPPER:Blocks.SPRUCE_LOG;
                    if(Math.abs(x)<=2&&y>=1&&y<5)mat=Math.abs(x)==2?Blocks.SHROOMLIGHT:Blocks.BLUE_WOOL;
                }
                if(y==5&&(z<=-2||z==0))mat=Blocks.DARK_OAK_PLANKS;
                if(Math.abs(x)==5&&y==4)mat=Blocks.SPRUCE_PLANKS;
                if(Math.abs(x)==5&&y>1&&y<4&&mat==Blocks.AIR)mat=Blocks.LIGHT_BLUE_STAINED_GLASS;
                if(z==-2&&Math.abs(x)==3&&(y==0||y==1))mat=y==0?Blocks.BARREL:Blocks.LANTERN;
            }
            w.setBlock(SITE.offset(x,y,z),mat.defaultBlockState(),2);
        }
        var center=SITE.getBottomCenter();
        p.teleportTo(w,center.x,center.y,center.z,0,4);
        if(CENTER)w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
           new net.minecraft.world.phys.AABB(SITE.south(6)).inflate(9,4,10)).forEach(Entity::discard);
        w.getEntitiesOfClass(Mob.class,new net.minecraft.world.phys.AABB(SITE.south(6)).inflate(9,4,10)).forEach(Entity::discard);
        var dummy=EntityType.HUSK.create(w);
        dummy.setNoAi(true);dummy.setPersistenceRequired();dummy.setSilent(true);
        dummy.setPos(SITE.south(8).getBottomCenter());
        dummy.setYRot(180);dummy.setYHeadRot(180);dummy.setYBodyRot(180);
        dummy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(160);dummy.setHealth(160);
        dummy.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        target=dummy;
        w.addFreshEntity(dummy);
        var inv=p.getInventory();inv.clearContent();
        for(int i=0;i<3;i++){
            inv.setItem(i,GunItemBuilder.create().setId(ResourceLocation.parse("tacz:"+G[i])).setAmmoCount(COUNT[i]-1)
                    .setAmmoInBarrel(true).setFireMode(FireMode.SEMI).build(w.registryAccess()));
            inv.setItem(i+9,AmmoItemBuilder.create().setId(ResourceLocation.parse("tacz:"+A[i])).setCount(24).build());
        }
        inv.setItem(3,new ItemStack(Items.IRON_SWORD));inv.setItem(4,new ItemStack(Items.BOW));
        inv.setItem(5,new ItemStack(Items.CROSSBOW));inv.setItem(6,new ItemStack(Items.BREAD,3));
        inv.setItem(7,new ItemStack(Items.SHIELD));inv.setItem(8,new ItemStack(Items.ARROW,16));
        p.getFoodData().setFoodLevel(13);inv.setChanged();p.inventoryMenu.broadcastChanges();
    }
    static void select(Minecraft m,int index){
        m.player.getInventory().selected=index;
        m.gameMode.tick();
    }
    static void describe(Minecraft m,String stage){
        var in=m.player.getMainHandItem();
        var op=IClientPlayerGunOperator.fromLocalPlayer(m.player);
        var held=in.getItem() instanceof IGun g?g:null;
        row("handView","stage",stage,"tick",frame,"held",in.getHoverName().getString(),
          "spare",held!=null&&m.player.getInventory().selected<3?m.player.getInventory().getItem(9+m.player.getInventory().selected).getCount():-1,
          "aim",op.getClientAimingProgress(1),"blind",!com.tacz.guns.util.InputExtraCheck.isInGame(),
          "current",held==null?-1:held.getCurrentAmmoCount(in)+(held.hasBulletInBarrel(in)?1:0),
          "display",held!=null&&TimelessAPI.getGunDisplay(in).isPresent(),
          "screen",m.screen==null?"-":m.screen.getClass().getName(),"using",m.player.isUsingItem(),
          "food",m.player.getFoodData().getFoodLevel(),"arrows",m.player.getInventory().getItem(8).getCount());
    }
    static void press(Minecraft m,int key,int code)throws Exception{
        // Invoke the game's own input handlers on the *demo* window.
        if(!m.isWindowActive())m.setWindowActive(true);
        if(key>=0){
            call(m.mouseHandler,"onPress",new Class[]{long.class,int.class,int.class,int.class},
               m.getWindow().getWindow(),key,code,0);
        }else{
            m.keyboardHandler.keyPress(m.getWindow().getWindow(),-key,0,code,0);
        }
    }
    static void step(Display d,Minecraft m,int t)throws Exception{
        if(d.broken!=null)throw new IllegalStateException("Integrated server setup failed",d.broken);
        frame=t;
        var s=m.getSingleplayerServer();
        if(t==18){
            m.setScreen(null);m.options.guiScale().set(2);m.resizeDisplay();
            NeoForge.EVENT_BUS.addListener(ArmoryView::fired);
            NeoForge.EVENT_BUS.addListener(ArmoryView::damaged);
            NeoForge.EVENT_BUS.addListener(ArmoryView::reload);
            d.keys(m);
            row("zones","registered",List.of("fwnocturne:ink","fwnocturne:bird","frostlynxlab:ice","rimewild:rustle")
               .stream().filter(k->com.tacz.guns.config.util.HeadShotAABBConfigRead.getAABB(net.minecraft.resources.ResourceLocation.parse(k))!=null).toList());
            row("i18n","keys",List.of("tacz.gun.glock_17.desc","tacz.gun.m870.desc","tacz.gun.sks_tactical.desc",
                "text.autoconfig.bettercombat.option.client.isShowingWeaponTrails","text.cloth-config.search").stream().map(I18n::get).toList(),
                "packs",m.getResourcePackRepository().getSelectedIds(),"guns",
                TimelessAPI.getAllClientGunIndex().stream().map(e->e.getKey().toString()).sorted().toList());
            s.execute(()->{
                try{setUp(s.getPlayerList().getPlayers().getFirst());d.equipped=true;}
                catch(Throwable e){d.broken=e;}
            });
        }
        if(t==24&&!d.equipped){d.t--;return;}
        if(t==35){select(m,3);m.setScreen(null);}
        if(t<64)return;
        if(t==64)m.gui.getChat().clearMessages(false);
        if(t<64+3*224){
            int slot=(t-64)/224, q=(t-64)%224;
            String id=G[slot];
            switch(q){
                case 0->{select(m,slot);m.player.setXRot(4);m.player.setYRot(0);}
                case 36->{describe(m,id);shot(m,id);}
                case 39->press(m,1,1);
                case 52->{describe(m,id+"-ads");shot(m,id+"-ads");}
                case 54->press(m,0,1);
                case 55->press(m,0,0);
                case 59->{describe(m,id+"-shot");shot(m,id+"-shot");}
                case 60->press(m,1,0);
                case 107->press(m,-82,1);
                case 108->press(m,-82,0);
                case 123->describe(m,id+"-reloading");
                case 198->describe(m,id+"-rest");
                case 203->press(m,-74,1);
                case 204->press(m,-74,0);
                case 218->describe(m,id+"-unload");
            }
        }
        t-=318;
        if(t==420){select(m,3);}
        if(t==433){press(m,0,1);}
        if(t==434){press(m,0,0);}
        if(t==438){describe(m,"sword");shot(m,"sword");}
        if(t==457)select(m,4);
        if(t==465||t==508||t==549||t==573||t==620)press(m,1,1);
        if(t==483||t==534||t==552||t==596||t==642)describe(m,"use");
        if(t==490||t==540||t==554||t==608||t==649)press(m,1,0);
        if(t==500)select(m,5);
        if(t==560)select(m,6);
        if(t==612)select(m,7);
        if(t==665){describe(m,"final");end();m.stop();}
    }
}
