package frostdeath;

import java.util.*;
import java.util.function.*;
import net.minecraft.nbt.*;
import net.minecraft.world.item.ItemStack;

/** Price snapshot. The ledger or the vault is the only holder of physical stacks. */
record Terms(int version,int cap,int assets,int supplies,Map<Integer,Assay> rows) {
    Terms {rows=Collections.unmodifiableMap(new LinkedHashMap<>(rows));}
    Terms withCap(int points){return new Terms(version,points,assets,supplies,rows);}
    Terms withRows(Map<Integer,Assay> kept){return new Terms(version,cap,assets,supplies,kept);}
    static int baseCap(Rates table,Terms original){return table.limit(false).budget(original.assets,original.supplies);}
    static Terms quote(Rates table,boolean vault,int count,IntFunction<ItemStack> stock,IntPredicate allowed) {
        Map<Assay,Integer> amounts=new LinkedHashMap<>();
        Map<Integer,Assay> rows=new LinkedHashMap<>();
        var books=new HashMap<UUID,List<Integer>>();
        // Reserve room for every physical item should the shell leave its contents behind.
        int additional=Math.max(0,count-41);
        for(int i=0;i<count;i++){
            ItemStack s=stock.apply(i);
            if(s.isEmpty()||!allowed.test(i))continue;
            // The RC9 safe never accepts a wearable container. A sale by slot there cannot split it.
            boolean bag=Pockets.backpack(s);
            if(bag&&vault)continue;
            var q=Assay.assess(s,table);
            if(!q.trade()&&(!bag||!TravelBags.readable(s,table)))continue;
            if(q.trade()&&!vault)q=q.series(table.route);
            if(bag){
                int occupied=0;
                for(boolean tools:new boolean[]{false,true})
                    for(var child:TravelBags.contents(s,tools))if(!child.isEmpty())occupied++;
                if(additional+occupied>240)continue;
                additional+=occupied;
            }
            if(q.trade()){
                if(q.volume())books.computeIfAbsent(SpecialStock.carrier(s),k->new ArrayList<>()).add(i);
                else amounts.merge(q,s.getCount(),Integer::sum);
                rows.put(i,q);
            }
            if(!bag)continue;
            for(boolean tool:new boolean[]{false,true}){
                var slots=TravelBags.contents(s,tool);
                for(int pos=0;pos<slots.size();pos++){
                    var nested=slots.get(pos);
                    if(nested.isEmpty()||Pockets.backpack(nested))continue;
                    var child=Assay.assess(nested,table).series(table.route);
                    if(!child.trade()||child.special())continue;
                    rows.put(Pockets.key(i,tool,pos),child);
                    if(child.volume())books.computeIfAbsent(SpecialStock.carrier(nested),k->new ArrayList<>()).add(Pockets.key(i,tool,pos));
                    else amounts.merge(child,nested.getCount(),Integer::sum);
                }
            }
        }
        // Genuine copies have distinct keys. Two pointers to the same pages must never be split
        // between a raider and the original owner, or count twice towards the loot allowance.
        for(var group:books.values()){
            if(group.size()==1)amounts.merge(rows.get(group.getFirst()),1,Integer::sum);
            else group.forEach(rows::remove);
        }
        int assets=0,supplies=0;
        for(var e:amounts.entrySet()){
            if(!vault&&e.getKey().money()||e.getKey().special())continue;
            int cost=e.getKey().price(e.getValue());
            if(e.getKey().supply())supplies=Math.addExact(supplies,cost);
            else assets=Math.addExact(assets,cost);
        }
        int limit=table.limit(vault).budget(assets,supplies);
        if(rows.values().stream().anyMatch(Assay::special))limit=Math.max(1,limit);
        // Keep RC9's hard bound even when the safe is in uncapped comparison mode.
        return new Terms(table.version(),vault?Math.min(limit,8):limit,assets,supplies,rows);
    }
    static Terms forLot(Rates table,Lot lot){
        return quote(table,false,lot.size(),lot::item,i->SafeTerms.ownerCanStore(lot.item(i),lot.owner));
    }
    Terms exclude(int slot){
        if(!rows.containsKey(slot))return this;
        var copy=new LinkedHashMap<>(rows);copy.remove(slot);
        return new Terms(version,cap,assets,supplies,copy);
    }
    boolean affordable(int budget){
        return rows.values().stream().anyMatch(a->a.money()||a.special()||a.cost()<=budget);
    }
    int total(Map<Integer,Integer> basket,IntFunction<ItemStack> stock){
        if(basket.isEmpty()||basket.size()>rows.size())return -1;
        Map<Assay,Integer> amounts=new LinkedHashMap<>();
        for(var e:basket.entrySet()){
            var q=rows.get(e.getKey());
            if(q==null||e.getValue()<1)return -1;
            var stack=stock.apply(e.getKey());
            if(e.getValue()>stack.getCount()||!q.icon().equals(Service.icon(stack)))return -1;
            amounts.merge(q,e.getValue(),Integer::sum);
        }
        int value=0;
        for(var e:amounts.entrySet())value=Math.addExact(value,e.getKey().price(e.getValue()));
        return value;
    }
    Set<Integer> roots(){
        var set=new LinkedHashSet<Integer>();
        rows.forEach((key,q)->{if(q.money()||q.special()||q.cost()<=cap)set.add(Pockets.root(key));});
        return set;
    }
    // A row belongs to exactly one physical source. Identical units still use one price family.
    private record Row(Assay assay,int parent,boolean cargo,boolean tool,int unique){}
    private Map<Row,List<Integer>> groups(Lot lot){
        Map<Row,List<Integer>> result=new LinkedHashMap<>();
        rows.forEach((slot,q)->{
            int parent=Pockets.root(slot);
            int bag=Pockets.inside(slot)||Pockets.backpack(lot.item(parent))?parent:-1;
            // Different enchantments, actual guns and uniquely bound books must not collapse into one choice.
            int unit=lot.stock(slot).getMaxStackSize()==1||lot.stock(slot).has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)||q.special()?slot:-1;
            var bucket=new Row(q,bag,Pockets.inside(slot),Pockets.tool(slot),unit);
            result.computeIfAbsent(bucket,k->new ArrayList<>()).add(slot);
        });
        return result;
    }
    Terms live(Lot l){
        Map<Integer,Assay> kept=new LinkedHashMap<>();
        rows.forEach((slot,q)->{if(!l.stock(slot).isEmpty())kept.put(slot,q);});
        return withRows(kept);
    }
    List<Wire.Line> options(Lot lot){
        List<Wire.Line> result=new ArrayList<>();
        var families=new LinkedHashMap<Assay,Integer>();
        var packs=new TreeSet<Integer>();
        var groups=groups(lot);
        for(var row:groups.keySet())if(row.parent>=0)packs.add(row.parent);
        groups.forEach((row,slots)->{
            int available=slots.stream().mapToInt(i->lot.stock(i).getCount()).sum();
            var q=row.assay;
            int family=families.computeIfAbsent(q,k->families.size());
            boolean bag=row.parent>=0;
            String from=bag?"Рюкзак "+(packs.headSet(row.parent).size()+1)+
                (!row.cargo?" · без вещей":row.tool?" · инструмент":" · внутри"):"Снаряжение";
            int flags=row.cargo?Wire.INSIDE:bag?Wire.PACK:0;
            if(q.cost()>cap)flags|=Wire.CLOSED_ROW;
            result.add(q.line(result.size(),available).layout(-1,flags,from,
                q.cost()>cap?"Нужно "+q.cost()+", доступно "+cap:row.cargo?"Отдельно, без рюкзака":bag?"Только рюкзак с улучшениями":"В инвентарь",family));
        });
        return result;
    }
    Map<Integer,Integer> expand(Lot lot,Map<Integer,Integer> choices){
        var rows=List.copyOf(groups(lot).values());
        Map<Integer,Integer> result=new LinkedHashMap<>();
        for(var select:new TreeMap<>(choices).entrySet()){
            int key=select.getKey(),n=select.getValue();
            if(n<=0||key<0||key>=rows.size())return Map.of();
            for(int index:rows.get(key)){
                int move=Math.min(lot.stock(index).getCount(),n);
                if(move<=0)return Map.of();
                result.put(index,move);
                n-=move;
                if(n==0)break;
            }
            if(n!=0)return Map.of();
        }
        return result;
    }
    CompoundTag save(){
        var v=new CompoundTag();
        v.putInt("format",1);v.putInt("table",version);v.putInt("cap",cap);
        v.putInt("assets",assets);v.putInt("supplies",supplies);
        var list=new ListTag();
        rows.forEach((i,q)->{var tag=q.save();tag.putInt("slot",i);list.add(tag);});
        v.put("prices",list);
        return v;
    }
    static Terms read(CompoundTag v){
        int cap=v.getInt("cap");
        if(v.getInt("format")!=1||v.getInt("table")<1||cap<0)throw new IllegalStateException("Bad tariff");
        Map<Integer,Assay> rows=new LinkedHashMap<>();
        for(var tag:v.getList("prices",Tag.TAG_COMPOUND)){
            var line=(CompoundTag)tag;
            int slot=line.getInt("slot");
            if(slot<0||rows.putIfAbsent(slot,Assay.read(line))!=null)throw new IllegalStateException("Bad price index");
        }
        return new Terms(v.getInt("table"),cap,v.getInt("assets"),v.getInt("supplies"),rows);
    }
}
