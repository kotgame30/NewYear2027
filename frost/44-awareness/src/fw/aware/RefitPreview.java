package fw.aware;

import com.tacz.guns.api.*;
import com.tacz.guns.api.item.*;
import com.tacz.guns.resource.modifier.AttachmentCacheProperty;
import com.tacz.guns.resource.pojo.data.gun.*;
import com.tacz.guns.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import java.util.*;
import static northatlas.FirearmSkills.*;

/** Preview two private, disposable copies. No change event, server packet or
 * inventory write. Equipment is only installed by the normal TaCZ screen. */
public final class RefitPreview {
    private static ItemStack cachedGun=ItemStack.EMPTY,cachedPart=ItemStack.EMPTY;
    private static int skills=-1;
    private static List<Component> cached=List.of();
    static void clear(){cachedGun=cachedPart=ItemStack.EMPTY;skills=-1;cached=List.of();}
    static String number(double value){
        return String.format(Locale.ROOT,"%.3f",value).replaceAll("\\.?0+$","").replace('.',',');
    }
    static void delta(List<Component> out,String label,double before,double after,String unit,boolean higher){
        if(!Double.isFinite(before+after)||Math.abs(after-before)<.0005)return;
        boolean good=(after>before)==higher;
        out.add(Component.literal(label+"  ").withColor(0xe4d3b1)
            .append(Component.literal(number(before)+unit+" → ").withColor(0xbcc9da))
            .append(Component.literal(number(after)+unit).withColor(good?0x70e2ae:0xff9a73)));
    }
    static final class Stats{
        final AttachmentCacheProperty values=new AttachmentCacheProperty();
        final int rounds;
        final double aim,horiz,vert,zoom;
        Stats(ItemStack item,GunData data,IGun gun){
            values.eval(item,data);
            rounds=AttachmentDataUtils.getAmmoCountWithAttachment(item,data);
            aim=Math.round(values.getCache(GunProperties.ADS_TIME)*1000*Firearms.aimFactor(FirearmView.rank(AIM)));
            var rec=values.getCache(GunProperties.RECOIL);
            double fit=Firearms.fitted(item)?1-.1*FirearmView.rank(FIT):1;
            horiz=100*rec.right().eval(1)*fit;vert=100*rec.left().eval(1);
            zoom=gun.getAimingZoom(item);
        }
        double spread(InaccuracyType type){return values.getCache(GunProperties.INACCURACY).getOrDefault(type,0f);}
    }
    static List<Component> lines(ItemStack held,ItemStack part){
        var mc=Minecraft.getInstance();
        if(!(part.getItem() instanceof IAttachment selected)||!(held.getItem() instanceof IGun gun)||mc.player==null)return List.of();
        var index=TimelessAPI.getCommonGunIndex(gun.getGunId(held)).orElse(null);
        if(index==null)return List.of();
        var registry=mc.player.registryAccess();
        var slot=selected.getType(part);
        var current=gun.getAttachment(registry,held,slot);
        boolean oem=VirtualOemAttachment.isBuiltinAttachment(selected.getAttachmentId(part));
        if(!oem&&!gun.allowAttachment(held,part))return List.of();
        ItemStack before=held.copy(),after=held.copy();
        gun.unloadAttachment(registry,after,slot);
        if(!oem)gun.installAttachment(registry,after,part.copy());
        if(!oem&&!gun.getAttachmentId(after,slot).equals(selected.getAttachmentId(part)))return List.of();
        var a=new Stats(before,index.getGunData(),gun);
        var b=new Stats(after,index.getGunData(),gun);
        List<Component> out=new ArrayList<>();
        out.add(Component.literal("Оружейник").withColor(0xffc666));
        out.add(Component.literal("Сейчас  ").withColor(0x9caec8).append(current.isEmpty()?Component.literal("Штатная комплектация"):current.getHoverName().copy()));
        out.add(Component.literal("Замена  ").withColor(0xffffff).append(part.getHoverName().copy()));
        delta(out,"Магазин",a.rounds,b.rounds,"",true);
        delta(out,"Прицеливание",a.aim,b.aim," мс",false);
        delta(out,"Увеличение",a.zoom,b.zoom,"×",true);
        delta(out,"Отдача вверх",a.vert,b.vert,"%",false);
        delta(out,"В сторону",a.horiz,b.horiz,"%",false);
        delta(out,"Разброс",a.spread(InaccuracyType.STAND),b.spread(InaccuracyType.STAND),"°",false);
        delta(out,"В прицеле",a.spread(InaccuracyType.AIM),b.spread(InaccuracyType.AIM),"°",false);
        delta(out,"Дальность",a.values.getCache(GunProperties.EFFECTIVE_RANGE),b.values.getCache(GunProperties.EFFECTIVE_RANGE)," бл.",true);
        delta(out,"Вес",a.values.getCache(GunProperties.WEIGHT),b.values.getCache(GunProperties.WEIGHT),"",false);
        delta(out,"Слышимость",a.values.getCache(GunProperties.SILENCE).left(),b.values.getCache(GunProperties.SILENCE).left()," бл.",false);
        if(out.size()==3)out.add(Component.literal("Характеристики не изменятся").withColor(0xb7c5d5));
        out.add(Component.literal("Shift · описание детали").withColor(0x9caec8));
        return out;
    }
    public static boolean draw(GuiGraphics g,ItemStack part,int x,int y){
        if(FirearmView.rank(REFIT)==0||Screen.hasShiftDown()||!FirearmView.holding())return false;
        ItemStack gun=FirearmView.held();
        if(skills!=FirearmView.ranks||!ItemStack.matches(cachedGun,gun)||!ItemStack.matches(cachedPart,part)){
            cachedGun=gun.copy();cachedPart=part.copy();skills=FirearmView.ranks;cached=lines(gun,part);
        }
        if(cached.isEmpty())return false;
        g.renderComponentTooltip(Minecraft.getInstance().font,cached,x,y);
        return true;
    }
}
