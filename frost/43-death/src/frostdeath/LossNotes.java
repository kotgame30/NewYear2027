package frostdeath;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;

/** A private itemised stub. No inventory NBT, customer, map or prices. It cannot grant an item. */
final class LossNotes {
    private static final String KEY="removed28";
    static void record(Lot dest,Lot source,Map<Integer,Integer> items,String reason){
        if(items.isEmpty()||!source.policy.contains("terms")||source.policy.contains("training_owner"))return;
        var terms=Dispatch.terms(source);
        var list=dest.policy.getList(KEY,Tag.TAG_COMPOUND);
        var byType=new LinkedHashMap<Assay,Integer>();
        items.forEach((slot,n)->{
            var q=terms.rows().get(slot);
            if(q!=null&&!q.free()&&!q.special()&&n>0)byType.merge(q,n,Math::addExact);
        });
        byType.forEach((q,n)->{
            var row=new CompoundTag();
            row.putString("icon",q.displayIcon());row.putString("name",q.name());row.putInt("count",n);
            row.putString("what",reason);list.add(row);
        });
        dest.policy.put(KEY,list);
    }
    static int count(Lot l){
        int n=0;
        for(var t:l.policy.getList(KEY,Tag.TAG_COMPOUND))n+=((CompoundTag)t).getInt("count");
        return n;
    }
    static void show(Service service,ServerPlayer p){show(service,p,false);}
    static void show(Service service,ServerPlayer p,boolean atCounter){
        var rows=new ArrayList<Wire.Line>();
        var id=p.getUUID();
        var last=java.util.stream.Stream.concat(service.ledger.all().stream(),service.ledger.closed().stream())
            .filter(l->id.equals(l.owner)&&l.policy.contains(KEY)&&count(l)>0)
            .sorted(Comparator.comparingInt((Lot l)->l.number).reversed()).limit(12).toList();
        outer:for(var l:last){
            var list=l.policy.getList(KEY,Tag.TAG_COMPOUND);
            for(int i=list.size()-1;i>=0;i--){
                if(rows.size()>=Wire.MAX)break outer;
                var r=list.getCompound(i);
                String reason=switch(r.getString("what")){
                    case "quick"->"Взяли у огня";
                    case "sold"->"Продали на стойке";
                    case "raid"->"Довезли из сейфа";
                    default->"Забрали у стойки";
                };
                var note="След "+l.number+" · "+reason.toLowerCase(Locale.ROOT);
                rows.add(new Wire.Line(rows.size(),r.getString("icon"),r.getString("name"),note,
                    "Уже забрали ×"+r.getInt("count")+". За эту часть платить не нужно. Доступный остаток указан в твоих следах.",
                    r.getInt("count"),0,1,1));
            }
        }
        int mode=atCounter?Wire.STUB:Wire.LOSSES;
        var session=service.issue(p,mode,null,List.of());
        Wire.send(p,new Wire.Page(session.nonce(),mode,"Уже забрали",
            rows.isEmpty()?"Здесь будут трофеи, которые забрали из твоих вещей.":"Из последних 12 партий. За забранные трофеи платить не нужно.",atCounter?"К стойке":"К следам",0,rows));
    }
}
