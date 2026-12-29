package frostdeath;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/** Only origins go to disk. Never store a second copy of an inventory in the policy. */
final class Outfit {
    static final String MC="minecraft:inventory", FREE="frostdeath:loose";
    record Place(String type,String group,String slot,int index,int ordinal) {
        static Place vanilla(int i){
            if(i<0||i>40)return loose();
            String group=i<9?"hotbar":i<36?"main":i==40?"hand":"armor";
            String slot=switch(i){case 36->"feet";case 37->"legs";case 38->"chest";case 39->"head";case 40->"offhand";default->group;};
            return new Place(MC,group,slot,i,i<9?i:i<36?i-9:i<40?i-36:0);
        }
        static Place loose(){return new Place(FREE,"","",-1,-1);}
        boolean simple(){return type.equals(MC)&&index>=0&&index<=40;}
        boolean extra(){return !simple()&&!type.equals(FREE);}
        String label(){
            if(simple())return switch(index){
                case 36->"Ботинки";case 37->"Поножи";case 38->"Нагрудник";case 39->"Шлем";case 40->"Вторая рука";
                default->index<9?"Пояс "+(index+1):"Ячейка "+(index-8);
            };
            return switch(group){
                case "neck"->"Шея";case "finger"->"Кольцо "+(ordinal+1);
                case "back"->type.equals(TRAVEL)?"За спиной":"Спина "+(ordinal+1);
                case "cargo"->"Из рюкзака";case "tools"->"Инструменты";case "craft"->"Верстак";
                case "cursor"->"В руке меню";default->extra()?"Аксессуар":"Без места";
            };
        }
        CompoundTag tag(){
            var t=new CompoundTag();t.putString("type",type);t.putString("group",group);t.putString("slot",slot);
            t.putInt("index",index);t.putInt("ordinal",ordinal);return t;
        }
        static Place read(CompoundTag t){
            if(t.isEmpty())return loose();
            return new Place(t.getString("type"),t.getString("group"),t.getString("slot"),t.getInt("index"),t.getInt("ordinal"));
        }
    }
    static final String TRAVEL="travelersbackpack:travelers_backpack";
    static final Place BACK=new Place(TRAVEL,"back","backpack",0,0);
    static boolean travel(){return ModList.get().isLoaded("travelersbackpack");}
    interface Port {
        String type();
        List<Place> slots(ServerPlayer p);
        ItemStack worn(ServerPlayer p,Place place);
        boolean accepts(ServerPlayer p,Place place,ItemStack stack);
        void stage(ServerPlayer p,Place place,ItemStack stack,CompoundTag snapshot);
        void install(ServerPlayer p,Place place,ItemStack stack);
    }
    private static final Map<String,Port> PORTS=new LinkedHashMap<>();
    static void register(Port port){
        if(PORTS.putIfAbsent(port.type(),port)!=null)throw new IllegalArgumentException("Slot port already registered");
    }
    static {
        if(travel())register(new TravelPort());
        if(ModList.get().isLoaded("unionlib"))register(new UnionPort());
    }
    static Port provider(Place place){return PORTS.get(place.type);}
    static boolean available(ServerPlayer p,Place place,ItemStack stack){
        var port=provider(place);
        return port!=null&&port.slots(p).contains(place)&&port.worn(p,place).isEmpty()
            &&stack.getCount()==1&&port.accepts(p,place,stack);
    }

    private record Entry(Place place,ItemStack item){}
    private final List<Entry> sources=new ArrayList<>();
    private final int active;
    Outfit(ServerPlayer p){
        var inv=p.getInventory();active=inv.selected;
        for(int i=0;i<41;i++)save(Place.vanilla(i),inv.getItem(i));
        for(var port:PORTS.values())for(var slot:port.slots(p))save(slot,port.worn(p,slot));
    }
    private void save(Place slot,ItemStack s){if(!s.isEmpty())sources.add(new Entry(slot,s.copy()));}
    /** Match actual, post-filter stacks. A vanishing, borrowed or retained item is never re-created. */
    void annotate(ServerPlayer p,Lot lot,int dropEnd){
        var origins=new CompoundTag();
        var rows=new ArrayList<Integer>();
        for(int i=0;i<dropEnd;i++)if(!lot.item(i).isEmpty())rows.add(i);
        // Bind native positions first, even when two identical backpacks exist.
        for(int pass=0;pass<2;pass++){
            for(var it=rows.iterator();it.hasNext();){
                int i=it.next();
                var stack=lot.item(i);
                for(var entry=sources.listIterator();entry.hasNext();){
                    var e=entry.next();
                    if(pass==0&&(!e.place.simple()||e.place.index!=i))continue;
                    if(!ItemStack.matches(e.item,stack))continue;
                    if(e.place.extra()&&!provider(e.place).worn(p,e.place).isEmpty())continue;
                    origins.put(String.valueOf(i),e.place.tag());
                    entry.remove();it.remove();break;
                }
            }
        }
        lot.policy.put("origins",origins);
        lot.policy.putInt("selected",active);
    }
    static void mark(Lot l,int i,Place place){
        var all=l.policy.getCompound("origins");
        all.put(String.valueOf(i),place.tag());
        l.policy.put("origins",all);
    }
    static Place origin(Lot l,int i){return Place.read(l.policy.getCompound("origins").getCompound(String.valueOf(i)));}
    static int selected(Lot l){return l.policy.contains("selected")?l.policy.getInt("selected"):-1;}
    static void compact(Lot l){
        if(!l.policy.contains("origins"))return;
        var copy=new CompoundTag();int removed=0;
        var old=l.policy.getCompound("origins");
        for(int i=0;i<l.size();i++){
            if(l.item(i).isEmpty()){if(i>=41)removed++;continue;}
            if(old.contains(String.valueOf(i)))copy.put(String.valueOf(i-removed),old.getCompound(String.valueOf(i)));
        }
        l.policy.put("origins",copy);
    }
}
