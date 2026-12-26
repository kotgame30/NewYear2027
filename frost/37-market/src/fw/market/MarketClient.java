package fw.market;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import fw.market.client.MarketScreen;
final class MarketClient {
    static void open(String data){
        Minecraft mc=Minecraft.getInstance();
        if(data.isEmpty()){if(mc.screen instanceof MarketScreen)mc.setScreen(null);}
        else mc.setScreen(new MarketScreen(JsonParser.parseString(data).getAsJsonObject()));
    }
}
