package fw.market.client;

import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiGraphics;
import static fw.market.client.MarketScreen.Part;

/** Authored work surfaces share the market's navigation, font scale, escape
 * and action ids. Geometry never invents an extra server-side control. */
abstract class ServicePanel {
    String hover="";
    abstract void render(GuiGraphics g,int x,int y,boolean close);
    boolean hit(Part p,int x,int y){return false;}
    abstract void button(GuiGraphics g,Part part,boolean hot,boolean disabled);

    static ServicePanel make(String skin,String caption,String subtitle,JsonObject data){
        if(!data.has("form"))return null;
        var form=data.getAsJsonObject("form");
        return switch(skin){
            case "winch"->new WinchPanel(caption,subtitle,form);
            case "stationery","ribbon"->new PostPanel(skin,caption,subtitle,form);
            case "freight"->new FreightPanel(form);
            case "dispatch"->new DispatchPanel(form);
            case "semaphore"->new CrossingPanel(form);
            case "bearings"->new BearingPanel(caption,form);
            case "steam"->new StovePanel(caption,subtitle,form);
            case "diving"->new DivingPanel(caption,subtitle,form);
            case "press"->new PressPanel(caption,subtitle,form);
            case "fitter"->new FittingPanel(caption,subtitle,form);
            default->null;
        };
    }
}
