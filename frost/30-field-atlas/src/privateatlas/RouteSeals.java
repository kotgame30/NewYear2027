package privateatlas;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.saveddata.SavedData;

public final class RouteSeals {
    public static final int MAX=12, MAX_LABEL=42;
    private static final String KEY="frost_sealed_route";
    public record Stop(int x,int z,String label){
        public boolean valid(){
            return x>=-29_999_984&&x<=29_999_984&&z>=-29_999_984&&z<=29_999_984
                &&label!=null&&!label.isBlank()&&label.length()<=MAX_LABEL
                &&label.codePoints().noneMatch(c->Character.isISOControl(c)||Character.getType(c)==Character.FORMAT
                     || Character.getType(c)==Character.SURROGATE||c==167);
        }
        public boolean reached(int px,int pz){return Math.floorDiv(x,16)==Math.floorDiv(px,16)
                                            && Math.floorDiv(z,16)==Math.floorDiv(pz,16);}
        public CompoundTag tag(){var t=new CompoundTag();t.putInt("x",x);t.putInt("z",z);t.putString("label",label);return t;}
        public static Stop from(CompoundTag t){
            if(!t.contains("x",Tag.TAG_INT)||!t.contains("z",Tag.TAG_INT))return null;
            var p=new Stop(t.getInt("x"),t.getInt("z"),t.getString("label"));return p.valid()?p:null;
        }
    }
    public static boolean valid(List<Stop> stops,int minimum){
        if(stops.size()<minimum||stops.size()>MAX)return false;
        Stop old=null;
        for(var s:stops){
            if(s==null||!s.valid()||(old!=null&&old.reached(s.x,s.z)))return false;
            old=s;
        }
        return true;
    }
    public record View(ResourceLocation dimension,int stage,int total,Stop stop){}
    private record Route(ResourceLocation dimension,List<Stop> stops,int stage){
        View view(){return new View(dimension,stage,stops.size(),stage<stops.size()?stops.get(stage):null);}
    }
    public static boolean isSheet(ItemStack stack){
        var cd=stack.get(DataComponents.CUSTOM_DATA);
        return stack.is(Items.PAPER)&&cd!=null&&cd.contains(KEY);
    }
    private static CompoundTag data(ItemStack stack){
        return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getCompound(KEY);
    }
    public static View read(ItemStack stack){
        if(!isSheet(stack))return null;
        var tag=data(stack);
        var dim=ResourceLocation.tryParse(tag.getString("dim"));int stage=tag.getInt("stage"),total=tag.getInt("total");
        if(dim==null||stage<0||stage>total||total<2||total>MAX)return null;
        var stop=stage<total?Stop.from(tag.getCompound("next")):null;
        if(stage<total&&stop==null)return null;
        return new View(dim,stage,total,stop);
    }

    static Folio.Route legacy(ServerPlayer player,ItemStack stack){
        if(!isSheet(stack))return null;
        var tag=data(stack);if(!tag.hasUUID("id"))return null;
        var id=tag.getUUID("id");var route=Ledger.get(player).routes.get(id);
        if(route==null||!route.dimension.equals(player.level().dimension().location()))return null;
        var points=route.stops.stream().map(s->new Folio.Stop(s.x,s.z,s.label)).toList();
        return new Folio.Route(id,"Старый путь",points,route.stage,points.size());
    }
    static final class Ledger extends SavedData{
        private static final SavedData.Factory<Ledger> FACTORY=new SavedData.Factory<>(Ledger::new,Ledger::load,null);
        final Map<UUID,Route> routes=new LinkedHashMap<>();
        static Ledger get(ServerPlayer p){
            return p.serverLevel().getServer().overworld().getDataStorage().computeIfAbsent(FACTORY,"frost_sealed_routes");
        }
        private static Ledger load(CompoundTag root,HolderLookup.Provider ignored){
            var res=new Ledger();var rows=root.getList("routes",Tag.TAG_COMPOUND);
            for(int i=0;i<Math.min(rows.size(),1024);i++){
                var row=rows.getCompound(i);if(!row.hasUUID("id"))continue;
                var dim=ResourceLocation.tryParse(row.getString("dim"));int stage=row.getInt("stage");
                var items=row.getList("stops",Tag.TAG_COMPOUND);if(dim==null||items.size()>MAX)continue;
                var stops=new ArrayList<Stop>();
                for(int s=0;s<items.size();s++)stops.add(Stop.from(items.getCompound(s)));
                if(!valid(stops,2)||stage<0||stage>stops.size())continue;
                res.routes.put(row.getUUID("id"),new Route(dim,List.copyOf(stops),stage));
            }
            return res;
        }
        @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider ignored){
            var rows=new ListTag();
            for(var it:routes.entrySet()){
                var row=new CompoundTag();row.putUUID("id",it.getKey());
                var r=it.getValue();row.putString("dim",r.dimension.toString());row.putInt("stage",r.stage);
                var l=new ListTag();for(var s:r.stops)l.add(s.tag());row.put("stops",l);rows.add(row);
            }
            root.put("routes",rows);return root;
        }
    }
    private RouteSeals(){}
}
