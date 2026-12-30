package frostdeath;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Plan first, transfer second. No fallback is allowed to steal somebody else's home slot. */
final class ReturnPlan {
    record Move(int key,Outfit.Place origin,int qty,int home,int loose,boolean selected){
        int count(){return home+loose;}
        int left(){return qty-count();}
        boolean conflict(){return home<qty&&(origin.extra()||origin.simple());}
        String destination(){
            if(left()==qty)return "Останется здесь · места нет";
            if(left()>0)return "Поместится "+count()+" из "+qty;
            if(home>0&&loose>0)return "На место и в инвентарь";
            if(home>0){
                if(origin.equals(Outfit.BACK))return "Надеть за спину";
                if(origin.extra())return "Надеть · "+origin.label();
                if(origin.index()>=36&&origin.index()<=39)return "Надеть "+origin.label().toLowerCase(Locale.ROOT);
                if(origin.index()==40)return "Во вторую руку";
                return selected?"Пояс "+(origin.index()+1)+" · в руку":origin.label();
            }
            return conflict()?"В инвентарь · место занято":"В инвентарь";
        }
    }
    final Packing packing;
    final Map<Integer,Move> moves=new LinkedHashMap<>();
    final boolean restore;
    int given,placed,loose,pending;
    ReturnPlan(ServerPlayer player,Lot lot,boolean restore,int pick,int qty){
        packing=new Packing(player);this.restore=restore;
        var sealed=Dispatch.locked(lot);
        int selected=Outfit.selected(lot);
        for(int i=0;i<lot.size();i++){
            if(sealed.contains(i)||pick>=0&&pick!=i)continue;
            var s=lot.item(i);if(s.isEmpty())continue;
            int n=pick<0?s.getCount():qty;
            if(n<1||n>s.getCount())continue;
            var place=Outfit.origin(lot,i);
            boolean activate=restore&&pick<0&&place.simple()&&place.index()==selected&&selected<9;
            int home=restore?packing.home(place,s,n,activate):0;
            moves.put(i,new Move(i,place,n,home,0,activate&&home>0));
        }
        for(var e:moves.entrySet()){
            var m=e.getValue();
            int spare=m.left()==0?0:packing.insert(lot.item(m.key),m.left(),-1);
            if(spare>0){
                m=new Move(m.key,m.origin,m.qty,m.home,spare,m.selected);
                e.setValue(m);
            }
            if(m.left()>0)pending++;
            if(m.loose>0)loose++;
            if(m.home>0)placed++;
            given+=m.count();
        }
    }
    void apply(Lot target){
        for(var move:moves.values())if(move.count()>0)target.remove(move.key,move.count());
    }
    // The bill can list a bonus and a purchased stack separately. Count
    // extra cells using the actual components, after filling existing stacks.
    String available(Lot lot){
        if(pending==0)return "Всё поместится";
        int cells=0;
        var spare=new ArrayList<ItemStack>();
        for(var part:moves.values()){
            int left=part.left();
            if(left==0)continue;
            var item=lot.item(part.key());
            int limit=Math.max(1,packing.ceiling(item));
            for(var stack:spare){
                if(!ItemStack.isSameItemSameComponents(item,stack))continue;
                int fill=Math.min(left,limit-stack.getCount());
                stack.grow(fill);left-=fill;
                if(left==0)break;
            }
            cells+=left/limit;
            if(left%limit!=0){cells++;spare.add(item.copyWithCount(left%limit));}
        }
        int last=cells%10;
        String unit=cells%100>=11&&cells%100<=14?"ячеек":last==1?"ячейка":last>=2&&last<=4?"ячейки":"ячеек";
        return (unit.equals("ячейка")?"Нужна ":unit.equals("ячейки")?"Нужны ":"Нужно ")+cells+" "+unit;
    }
    String summary(){
        List<String> bits=new ArrayList<>();
        if(restore&&placed>0)bits.add("На места · "+placed);
        if(loose>0)bits.add("В инвентарь · "+loose);
        if(pending>0)bits.add("Останется · "+pending);
        if(bits.isEmpty())return "Доступных вещей нет";
        return String.join("     ",bits);
    }
}
