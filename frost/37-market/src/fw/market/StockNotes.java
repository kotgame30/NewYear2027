package fw.market;

import com.google.gson.JsonObject;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Public availability never enumerates event gates, test-only inventory or personal conditions. */
final class StockNotes {
    private StockNotes(){}
    record Entry(String id,String seller,String label,String resource,String reason,boolean visible){}
    static boolean knownVariant(String icon){
        if(!icon.startsWith("tacz:ammo#"))return true;
        var variant=ResourceLocation.tryParse(icon.substring(icon.indexOf('#')+1));
        if(variant==null)return false;
        try{
            var api=Class.forName("com.tacz.guns.api.TimelessAPI");
            var value=api.getMethod("getCommonAmmoIndex",ResourceLocation.class).invoke(null,variant);
            return value instanceof Optional<?> index&&index.isPresent();
        }catch(ReflectiveOperationException|LinkageError|RuntimeException offline){return false;}
    }
    private static String value(JsonObject row,String field,String fallback){
        if(!row.has(field)||!row.get(field).isJsonPrimitive())return fallback;
        var raw=row.get(field).getAsString().strip();
        if(raw.isBlank()||raw.length()>96||raw.codePoints().anyMatch(c->c==167||Character.isISOControl(c)||Character.getType(c)==Character.FORMAT))return fallback;
        return raw;
    }
    static void skip(List<Entry> notes,ShopRole role,JsonObject row,int line,String why,boolean publicReason){
        String key=value(row,"id","row_"+line),name=value(row,"name","Строка "+line);
        var r=row.has("receive")&&row.get("receive").isJsonObject()?row.getAsJsonObject("receive"):row;
        if(r!=row)name=value(r,"name",name);
        String variant=value(r,"variant","");
        String resource=value(r,"item","")+(variant.isEmpty()?"":"#"+variant);
        boolean visible=publicReason&&Collections.disjoint(row.keySet(),Set.of("access","phase","flag","clock","testOnly","after","before"));
        notes.add(new Entry(role.face+"."+key,role.name,name,resource,why,visible));
    }
    static void supply(List<Entry> notes,Map<ShopRole,List<ShopCatalog.Offer>> result,Set<Supply> enabled){
        for(var s:Supply.values()){
            String id=s.face+".w07_"+s.name().toLowerCase(Locale.ROOT);
            var who=result.keySet().stream().filter(role->role.face.equals(s.face)).findFirst();
            if(who.isEmpty()||result.get(who.get()).stream().anyMatch(o->o.id().equals(id)))continue;
            String reason=enabled.contains(s)?"нет предмета или конфликт обмена":"отключено в настройках поставок";
            notes.add(new Entry(id,who.get().name,s.outputName(),s.prize(),reason,true));
        }
    }
    private static List<Entry> audience(boolean car){
        return Shops.catalog.disabled().stream().filter(Entry::visible).filter(x->!car||x.id.startsWith("foma.")).distinct().toList();
    }
    static boolean any(boolean car){return !audience(car).isEmpty();}
    static void open(ServerPlayer p,boolean car,Runnable back){
        var rows=audience(car);
        var u=new Page(car?"foma":"board","Нет в продаже","Технические ограничения");
        var lines=new StringJoiner("\n\n");
        for(var r:rows)lines.add((car?"":r.seller+" · ")+r.label+"\n"+r.reason);
        if(car){
            u.skin("waybill");
            u.text(41,17,121,"Нет в продаже",0xffdf8f);
            u.read(14,35,166,16,lines.toString());
            u.button(13,211,167,20,"Назад",back);
        }else{
            u.read(17,45,366,14,lines.toString());
            u.button(16,190,114,22,"Назад",back);
        }
        u.hint("Здесь видны отключённые товары. Обычная смена их не вернёт.");
        u.show(p);
    }
}
