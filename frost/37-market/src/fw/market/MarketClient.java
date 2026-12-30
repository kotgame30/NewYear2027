package fw.market;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import fw.market.client.MarketScreen;
import fw.market.client.SiteView;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
@net.neoforged.fml.common.EventBusSubscriber(value=net.neoforged.api.distmarker.Dist.CLIENT,modid="frostmarket")
final class MarketClient {
    static void guide(net.minecraft.network.Connection source,GuidePacket packet){
        var client=Minecraft.getInstance();
        var live=client.getConnection();
        if(live==null||live.getConnection()!=source||!source.isConnected())return;
        fw.market.guide.GuideCache.accept(packet.revision(),packet.rows(),packet.removed());
    }
    @net.neoforged.bus.api.SubscribeEvent
    public static void leave(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event){
        fw.market.guide.GuideCache.disconnect();
        fw.market.client.Workshop.steam(0);
        fw.market.client.CrossingDisplay.clear();
    }
    @net.neoforged.bus.api.SubscribeEvent
    public static void item(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent e){
        fw.market.client.SlipHint.show(e);
    }
    // Consume only an actual button in the current overworld. Prediction
    // never opens a shop or changes an inventory. The server decides that.
    static boolean surface(Level level,BlockPos pos){
        if(level.dimension()!=Level.OVERWORLD)return false;
        var state=level.getBlockState(pos);
        for(String name:fw.market.client.CrossingDisplay.ENTRANCES){
            var near=SiteView.place(name);
            if(Semaphore.handle(near,pos,state)&&fw.market.client.CrossingDisplay.active(near,level.getGameTime()))return true;
        }
        if(Lifeline.hit(SiteView.place("walrus"),pos,state))return true;
        if(state.is(Blocks.CAMPFIRE)&&Banya.grate(SiteView.place("yeti"),pos))return true;
        if(state.is(Blocks.STRIPPED_SPRUCE_LOG)){
            var mine=SiteView.place("beaver");
            return mine!=null?pos.equals(mine.local(5,0,5)):
                SiteView.legacyDrive()&&pos.equals(SitePlan.HOME_MINE.offset(5,0,5));
        }
        if(!state.is(Blocks.BARRIER)&&!state.is(Blocks.DARK_OAK_PLANKS)&&!state.is(Blocks.POLISHED_DEEPSLATE))return false;
        for(String id:SiteSync.ORDER)if(BenchService.surface(SiteView.place(id),pos,state))return true;
        return false;
    }
    static void open(String data){
        Minecraft mc=Minecraft.getInstance();
        if(data.isEmpty()){if(mc.screen instanceof MarketScreen)mc.setScreen(null);}
        else {
            var view=JsonParser.parseString(data).getAsJsonObject();
            if(view.has("flag"))fw.market.client.CrossingDisplay.relay(view);
            else if(view.has("steam"))fw.market.client.Workshop.steam(view.get("steam").getAsInt());
            else if(view.has("performance"))fw.market.client.Workshop.receive(view);
            else if(view.has("stamp"))fw.market.client.Inspection.apply(view);
            else if(view.has("places")||view.has("closeDesk"))fw.market.client.SiteView.accept(view);
            else if(view.has("notice")){
                if(mc.screen instanceof MarketScreen open)open.notice(view);
            }else if(view.has("receipt")){
                fw.market.client.TradeReceipt.show(view);
            }else{
                var old=mc.screen;
                var screen=new MarketScreen(view);
                mc.setScreen(screen);
                if(old instanceof MarketScreen prior)screen.restore(prior);
            }
        }
    }
}
