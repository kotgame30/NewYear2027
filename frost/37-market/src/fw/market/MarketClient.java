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
        if(state.is(Blocks.BELL)||state.is(Blocks.SMOOTH_STONE)){
            var b=state.is(Blocks.BELL)?pos:pos.above();
            if(level.getBlockState(b).is(Blocks.BELL)&&level.getBlockState(b.below()).is(Blocks.SMOOTH_STONE)&&
                level.getBlockState(b.above()).is(Blocks.SPRUCE_WALL_SIGN))return true;
        }
        for(String id:SiteSync.ORDER){
            var frame=SiteView.place(id);
            var point=ServicePoint.at(frame,pos,state);
            if(point!=ServicePoint.NONE)
                return point!=ServicePoint.SIGNAL||fw.market.client.CrossingDisplay.active(frame,level.getGameTime());
        }
        return state.is(Blocks.STRIPPED_SPRUCE_LOG)&&SiteView.place("beaver")==null&&
            SiteView.legacyDrive()&&pos.equals(SiteView.legacyMineDrive());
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
            else if(view.has("instrument")){
                if(mc.screen instanceof MarketScreen open)open.instrument(view);
            }else if(view.has("notice")){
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
