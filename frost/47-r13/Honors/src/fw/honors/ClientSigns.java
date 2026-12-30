package fw.honors;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class ClientSigns {
    static final Honors.Snapshot EMPTY=new Honors.Snapshot(new int[Goal.ALL.length],0,0,0,0,false,false);
    private static Honors.Snapshot current=EMPTY;
    private static int pending;
    private static int lastRank;
    private static final Map<ResourceLocation,ItemStack> icons=new HashMap<>();
    public static Honors.Snapshot snapshot(){return current;}
    public static int rank(int total){return Math.min(Goal.RANK.length-1,total/5);}
    public static ItemStack icon(ResourceLocation rl){
        return icons.computeIfAbsent(rl,id->{
            if(id.equals(Goal.GUN.icon)){
                var level=Minecraft.getInstance().level;
                var model=ResourceLocation.parse("tacz:ak47");
                if(level!=null&&com.tacz.guns.api.TimelessAPI.getCommonGunIndex(model).isPresent()){
                    var weapon=com.tacz.guns.api.item.builder.GunItemBuilder.create().setId(model).setCount(1).build(level.registryAccess());
                    if(!weapon.isEmpty())return weapon;
                }
                return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("tacz:gun_smith_table")));
            }
            return new ItemStack(BuiltInRegistries.ITEM.get(id));
        });
    }
    static void bind(){
        Honors.receive=ClientSigns::accept;
        NeoForge.EVENT_BUS.addListener(ClientSigns::left);
        NeoForge.EVENT_BUS.addListener(ClientSigns::tick);
    }
    private static void left(ClientPlayerNetworkEvent.LoggingOut event){
        current=EMPTY;pending=0;lastRank=0;icons.clear();
    }
    private static void accept(Honors.Snapshot s){
        if(!Minecraft.getInstance().isSameThread()){
            Minecraft.getInstance().execute(()->accept(s));
            return;
        }
        if(current==EMPTY)lastRank=rank(s.count(-1));
        current=s;
        pending|=s.fresh();
        if(s.ordinary()&&s.openBook()){
            Minecraft mc=Minecraft.getInstance();
            if(mc.player!=null&&mc.player.isAlive()&&mc.screen==null)mc.setScreen(new PersonalScreen());
        }
    }
    private static void tick(ClientTickEvent.Post event){
        Minecraft mc=Minecraft.getInstance();
        if(pending==0 || mc.player==null || mc.screen!=null || mc.getOverlay()!=null)return;
        int total=current.count(-1);
        int next=rank(total);
        Goal first=Goal.ALL[Integer.numberOfTrailingZeros(pending)];
        mc.getToasts().addToast(new Award(first,Integer.bitCount(pending),total,next>lastRank,current.ordinary()));
        pending=0;lastRank=next;
    }
    private record Award(Goal first, int added, int total, boolean promotion,boolean ordinary) implements Toast {
        @Override public int width(){return 177;}
        @Override public Visibility render(GuiGraphics g,ToastComponent component,long ms){
            var font=component.getMinecraft().font;
            int w=width();
            MedalArt.frame(g,0,0,w,32,0xff142035,0xffC1914B,0xff121423);
            g.fill(2,2,4,30,0xff66C2B3);
            g.fill(8,6,28,26,0xff35505A);
            g.renderItem(icon(first.symbol(ordinary)),10,8);
            String top=promotion?"Новое звание":(added>1?"Новых знаков  "+added:"Знак Севера");
            String title=promotion?Goal.RANK[rank(total)]:first.heading(ordinary)+(added>1?"  +"+(added-1):"");
            g.drawString(font,top,33,6,0xffF9CE77,false);
            var n=total+"/"+Goal.ALL.length;
            g.drawString(font,n,w-6-font.width(n),6,0xff9EE1D4,false);
            g.drawString(font,font.plainSubstrByWidth(title,w-38),33,18,0xffFFF8DC,false);
            return ms<3800*component.getNotificationDisplayTimeMultiplier()?Visibility.SHOW:Visibility.HIDE;
        }
    }
}
