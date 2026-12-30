package frostdeath;

import java.util.*;
import java.util.function.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Server bridge for FrostBases. The lock owns permissions, sampling, stock and
 * the shared window. Its durable intent encloses a single atomic ledger write. */
public final class SafeTerms {
    private final Terms terms;
    private SafeTerms(Terms t){terms=t;}
    public static boolean enabled(){
        var v=FrostDeath.current;
        return v!=null&&(v.rates.points()||v.shipping.enabled);
    }
    public static SafeTerms quote(List<ItemStack> slots,Predicate<ItemStack> allowed){
        var game=Objects.requireNonNull(FrostDeath.current);
        return new SafeTerms(Terms.quote(game.rates,true,slots.size(),slots::get,i->allowed.test(slots.get(i))));
    }
    public int cap(){return terms.cap();}
    public int cost(int index,int amount) {
        var q=terms.rows().get(index);
        return q==null||amount<=0||amount>99?-1:q.special()?(amount==1?terms.cap():-1):q.price(amount);
    }
    public static boolean route(){return FrostDeath.current!=null&&FrostDeath.current.shipping.enabled;}
    public static boolean volume(ItemStack s){return SpecialStock.atlas(s)||Legend.sample(s);}
    public static boolean ownerCanStore(ItemStack s,UUID owner){
        if(!Legend.sample(s))return true;
        var game=FrostDeath.current;
        return game!=null&&game.shipping.desk.contest.valid(s,owner);
    }
    public static String refusal(ServerPlayer raider){
        var game=FrostDeath.current;
        if(!route())return "Приёмка не подключена. Вещи остаются в сейфе.";
        if(!game.ledger.ready()||!Campaign.present(raider))return "Сейчас нельзя начать доставку.";
        if(game.shipping.bags(raider.getUUID()).size()>=game.shipping.rules.bags())
            return "Все крепления заняты. Передай или положи один из мешков.";
        return "";
    }
    /** The caller has persisted the exact post-image of its vault under op, but has not released
     * stock or fired a callback. False means no row was ever written. An exception stops recovery. */
    public boolean seal(ServerPlayer p,UUID owner,UUID vault,UUID op,int index,ItemStack take,int left){
        var game=FrostDeath.current;
        var q=terms.rows().get(index);
        if(!refusal(p).isEmpty()||game.server!=p.server||p.getUUID().equals(owner)||op.equals(Wire.NONE)||
            game.ledger.recorded(op)||take.isEmpty()||q==null||!Service.icon(take).equals(q.icon())||
            !ownerCanStore(take,owner)||q.volume()&&!SpecialStock.recorded(take)||q.special()&&left!=cap())return false;
        int points=cost(index,take.getCount());
        if(points<1||points>left||left>cap())return false;
        var who=game.server.getPlayerList().getPlayer(owner);
        var label=who==null?"Владелец сейфа":who.getGameProfile().getName();
        var road=game.shipping;
        long now=road.clock.now();
        var l=Lot.empty(game.server,op,owner,label,p.blockPosition(),game.ledger.next(owner),"Рейд сейфа");
        int slot=l.append(take,Outfit.Place.loose());
        l.policy.putBoolean("vault",true);
        l.policy.putUUID("vault_id",vault);
        l.policy.putUUID("raider",p.getUUID());
        l.policy.putInt("raid_cost",points);
        l.policy.putInt("raid_before",left);
        l.policy.putInt("raid_cap",cap());
        Dispatch.freeze(l,new Terms(terms.version(),points,points,0,Map.of(slot,q)));
        Dispatch.schedule(l,road.rules,now,game.rates.hold(),true);
        Dispatch.setCarrier(l,p.getUUID(),now,"vault_take");
        road.clock.save();
        // One non-player lot -> Integrity.atomic. There is no multi-file redo crossing the two mods.
        game.ledger.commit(null,null,l);
        return true;
    }
    /** May run before the service starts. Never accept a malformed receipt as an absent withdrawal. */
    public static boolean sealed(net.minecraft.server.MinecraftServer server,UUID op,UUID owner,UUID vault,UUID actor)
            throws java.io.IOException{
        var file=server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
            .resolve("frost-death/grave-"+op+".nbt");
        if(java.nio.file.Files.notExists(file))return false;
        var l=Lot.fromDisk(server.registryAccess(),Integrity.read(file));
        if(!op.equals(l.id)||!l.owner.equals(owner)||!Dispatch.raid(l)||
                !vault.equals(Dispatch.uid(l,"vault_id"))||!actor.equals(Dispatch.uid(l,"raider")))
            throw new java.io.IOException("Contradictory vault withdrawal. Keep both ledgers together.");
        return true;
    }
    public static void dispatched(ServerPlayer raider,UUID id){
        var game=Objects.requireNonNull(FrostDeath.current);
        var l=game.ledger.get(id);
        if(l!=null&&Dispatch.sameCourier(l,raider.getUUID())){
            game.follow(raider,id);
            game.shipping.refreshLoads();
            raider.playNotifySound(net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER.value(),
                net.minecraft.sounds.SoundSource.PLAYERS,.8f,1f);
        }
    }
    public SafeTerms exclude(int slot){return new SafeTerms(terms.exclude(slot));}
    public void save(CompoundTag vault){vault.put("D03",terms.save());}
    public static SafeTerms load(CompoundTag vault){
        if(!vault.contains("D03"))return null;
        Terms t=Terms.read(vault.getCompound("D03"));
        if(t.cap()>8)throw new IllegalStateException("Invalid vault window");
        return new SafeTerms(t);
    }
    public static void inspect(ServerPlayer owner,List<ItemStack> slots,SafeTerms frozen,int left,boolean points){
        var game=FrostDeath.current;
        if(game==null||!Campaign.present(owner))return;
        List<Wire.Line> lines=new ArrayList<>();
        for(int i=0;i<slots.size();i++){
            var stack=slots.get(i);
            if(stack.isEmpty())continue;
            var q=frozen==null?null:frozen.terms.rows().get(i);
            boolean excluded=q==null&&frozen!=null;
            if(q==null)q=Assay.assess(stack,game.rates);
            boolean blocked=excluded||!q.trade()||q.special()&&(frozen==null||left!=frozen.cap());
            int cost=blocked?0:!points?1:q.special()?left:q.cost();
            String why=!q.trade()?q.why():excluded?"Эта ячейка под защитой. Её нет в текущем выборе для взломщика.":
                blocked?"Первую вещь уже взяли. Особый предмет остаётся здесь.":cost>left?"Оставшейся доли не хватит даже на одну вещь.":
                q.special()?"Один предмет занимает всю долю.":q.volume()?"Читать книгу можно только после выдачи в гараже.":
                "Взломщик увидит только часть ячеек. У всех одна общая доля.";
            int flags=(blocked?Wire.CLOSED_ROW:0)|(q.special()?Wire.SPECIAL:0);
            lines.add(new Wire.Line(i,q.trade()?q.displayIcon():Service.icon(stack),q.name(),q.grade(),why,
                stack.getCount(),cost,points?q.portion():1,q.tone()).layout(i,flags,"","",i));
        }
        String info=points?"Показана возможная потеря по каждой ячейке отдельно. Эти числа не складываются.":"При вскрытии можно взять "+left+" шт. на всех.";
        if(lines.isEmpty())info="Сейф пуст. Положи вещь обычным нажатием по сейфу и вернись за оценкой.";
        else if(!points)info+=" Вещи останутся здесь.";
        game.inspect(owner,info,lines,left);
    }
    public void show(ServerPlayer raider,List<ItemStack> slots,List<Integer> sample,int left,int ticks,String note,
                     BiConsumer<Integer,Integer> action){
        var game=FrostDeath.current;
        if(game==null||!Campaign.present(raider))return;
        List<Wire.Line> lines=new ArrayList<>();
        for(int i:sample){
            var v=slots.get(i);
            var q=terms.rows().get(i);
            if(v.isEmpty()||q==null||!q.icon().equals(Service.icon(v)))continue;
            if(q.special()){
                if(left!=cap())continue;
                String why="Вся доля. После доставки нужна матрица и заявка.";
                lines.add(new Wire.Line(i,q.icon(),q.name(),q.grade(),why,1,cap(),1,q.tone()).layout(
                    i,Wire.SPECIAL,"Сейф","Под печатью",i));
            }else{
                int capacity=Math.min(v.getCount(),left/q.cost()*q.portion());
                if(capacity<1)continue;
                String detail=q.volume()?"Книга откроется после выдачи в гараже.":q.portion()>1?
                    "Удобнее брать по "+q.portion()+" шт. Неполная связка занимает столько же места.":
                    "Выбранное уйдёт под печать. Забрать можно будет у Доминика.";
                lines.add(new Wire.Line(i,q.displayIcon(),q.name(),q.grade(),detail,capacity,q.cost(),q.portion(),q.tone())
                    .layout(i,0,"","",i));
            }
        }
        if(lines.isEmpty()){game.endVault(raider,"Оставшейся доли не хватит на эти вещи.");return;}
        boolean choice=left==cap()&&lines.stream().anyMatch(x->(x.flags()&Wire.SPECIAL)!=0);
        game.vault(raider,note.isBlank()?(choice?"Обычная добыча закроет заявку на особый предмет.":"Доля общая. Одно нажатие — один мешок. Выдача в гараже."):note,
            lines,left,ticks,action);
    }
    public static void finish(ServerPlayer p,String note){
        if(FrostDeath.current!=null)FrostDeath.current.endVault(p,note);
    }
}
