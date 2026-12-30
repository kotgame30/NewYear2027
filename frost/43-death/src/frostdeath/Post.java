package frostdeath;

import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Owner-only delivery notes. Keep the latest right per record, including an exhausted one.
 * The notice travels in the same journal write as that right. It can never grant property. */
final class Post {
    private static final String READ="frostdeath_read";
    private record Letter(UUID lot,long sequence,int number,boolean finalNotice,String detail){}
    private final Map<UUID,NavigableMap<Long,Letter>> recent=new HashMap<>();
    private long sequence;
    private final Set<UUID> joined=new HashSet<>();
    void leave(ServerPlayer p){joined.remove(p.getUUID());}
    void prepare(Lot old,Lot next){
        if(old==null){
            next.policy.remove("note_id");next.policy.remove("owner_note");next.policy.remove("note_final");
        }
        if(next.policy.contains("training_owner"))return;
        int now=Dispatch.phase(next),was=old==null?Dispatch.PERSONAL:Dispatch.phase(old);
        if(was==now)return;
        String reason=next.policy.getString("last_event");
        // A purchase has its own durable receipt. Do not send an extra
        // "closed" notice for the now empty source alongside the new right.
        if(was==Dispatch.BUYBACK&&now==Dispatch.RETURN&&next.empty()&&reason.equals("purchased"))return;
        String line=switch(now){
            case Dispatch.READY -> "Груз у огня.";
            case Dispatch.CARRIED -> "Груз унесли. Можно отбить мешок до сдачи или договориться с перевозчиком.";
            case Dispatch.GROUND -> next.owner.equals(Dispatch.uid(next,"challenger"))?
                "Твой мешок на земле. Нажми по нему ПКМ, пока его не унесли.":
                "Мешок оставили. Найдёшь его первым — вернёшь своё бесплатно.";
            case Dispatch.RETURN -> next.empty()?(reason.equals("bound")?"Перепривязка завершена.":"Эта партия закрыта."):
                switch(reason){
                    case "timeout" -> "Время доставки вышло. Забери остаток бесплатно на приёмке.";
                    case "destroyed" -> "Мешок уничтожен. Остаток ждёт тебя бесплатно на приёмке.";
                    case "bind_expired","interrupted" -> "Привязка сохранена. Получи оружие бесплатно на приёмке.";
                    default -> "На приёмке ждут твои вещи. Возврат бесплатный и бессрочный.";
                };
            case Dispatch.BUYBACK -> "Приёмка открыла выкуп. Можно отработать без монет.";
            case Dispatch.PUBLIC -> "Личный срок закончился. Невыкупленные вещи поступили в открытую продажу.";
            case Dispatch.PAID -> "Заказ готов. Забери на приёмке без доплаты.";
            case Dispatch.BIND -> "Подана заявка на твоё оружие. Прерви её у мачты за воротами. Ориентир в списке следов.";
            case Dispatch.VAULT_PENDING -> "";
            default -> switch(reason){
                case "intercept","handed_back" -> "Мешок снова твой. Забери вещи у огня на месте возврата.";
                case "counter_unavailable" -> "Приёмка закрыта. Остаток перенесён к огню.";
                case "training_left" -> "Курьер ушёл без добычи. Вещи снова у огня.";
                case "quick_empty" -> "Последние припасы забраны. Других вещей нет.";
                default -> "Печать снята. Твои вещи ждут у огня.";
            };
        };
        if(line.isEmpty())return;
        next.policy.putBoolean("note_final",next.empty());
        next.policy.putLong("note_id",++sequence);
        next.policy.putString("owner_note",line);
    }
    void install(Lot next){
        long id=next.policy.getLong("note_id");
        if(id<=0)return;
        sequence=Math.max(sequence,id);
        var box=recent.computeIfAbsent(next.owner,k->new TreeMap<>());
        box.values().removeIf(x->x.lot.equals(next.id));
        box.put(id,new Letter(next.id,id,next.number,next.policy.getBoolean("note_final"),next.policy.getString("owner_note")));
        while(box.size()>6)box.pollFirstEntry();
    }
    private static String detail(Service g,Lot lot,String original){
        // A stored notification is not a clock. Read the actual remaining time on login.
        if(lot==null||lot.empty())return original;
        var clock=g.shipping.clock;
        return switch(Dispatch.phase(lot)){
            case Dispatch.READY -> {
                long first=Dispatch.priority(lot)-clock.now();
                String open=first>0&&!Dispatch.holder(lot,lot.owner)?"Откроется для тебя через "+Shipping.format(first)+".":
                    "Можно забрать бесплатно, пока кто-то не опередил.";
                yield "Груз у огня. "+open+(Dispatch.personal(lot)?" Личное доступно сразу.":"");
            }
            case Dispatch.BUYBACK -> "Личный выкуп на приёмке. Можно отработать без монет. До открытой продажи "+
                Shipping.format(lot.policy.getLong("buy_until")-clock.personal(lot.owner))+" твоего времени.";
            case Dispatch.BIND -> "Заявка на оружие. Прерви у мачты за воротами. Ориентир в списке следов. Осталось "+
                Shipping.format(lot.policy.getLong("contest_until")-clock.personal(lot.owner))+".";
            default -> original;
        };
    }
    private static void send(ServerPlayer p,int n,String text){
        var line=Component.literal("§6След "+n+"  §f"+text);
        if(!text.isEmpty())p.sendSystemMessage(line);
    }
    void deliver(ServerPlayer p){
        var box=recent.get(p.getUUID());
        var g=FrostDeath.current;
        if(box==null||g==null||!Campaign.present(p))return;
        var persist=p.getPersistentData();
        var data=persist.getCompound("PlayerPersisted");
        long seen=data.getLong(READ);
        if(joined.add(p.getUUID())){
            for(var lot:g.ledger.all())if(lot.owner.equals(p.getUUID())&&
                    (lot.policy.getLong("note_id")<=seen||!box.containsKey(lot.policy.getLong("note_id")))){
                if(Dispatch.phase(lot)==Dispatch.BUYBACK||Dispatch.phase(lot)==Dispatch.BIND)
                    send(p,lot.number,detail(g,lot,""));
                else if(Dispatch.free(lot))send(p,lot.number,"Бесплатная выдача на приёмке.");
            }
        }
        if(seen>=box.lastKey())return;
        for(var msg:box.tailMap(seen,false).values()){
            var lot=g.ledger.get(msg.lot);
            if(lot==null&&!msg.finalNotice)continue;
            send(p,msg.number,detail(g,lot,msg.detail));
        }
        data.putLong(READ,box.lastKey());
        persist.put("PlayerPersisted",data);
    }
}
