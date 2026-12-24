package frostbases;

import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import static frostbases.EquipmentSeries.Signal.*;
import static frostbases.PowerType.*;

/** A pull is physically local and one-way. Returning the handle does not open a
 * gate or re-energise cut cables, even if a different device now occupies the space. */
final class Escape {
    static final String[] CUT={"","Левый","Верх","Правый","Не резать"};
    private final Station f;
    private boolean down,sampled;
    private long release,confirm,until;
    private ItemStack book=ItemStack.EMPTY;
    private int slot;
    private UUID writer;
    private String latch="",breaker="";
    private BlockPos thrown;
    Escape(Station f){this.f=f;}
    void idle(){
        sampled=false;release=0;thrown=null;
        clear();
    }
    void save(CompoundTag t){t.putBoolean("tripped",down);}
    void load(CompoundTag t){down=t.getBoolean("tripped");if(f.delay<1 || f.delay>4)f.delay=2;}
    void next(){
        f.delay=f.delay%4+1;
        f.n.sound(CONTACT);
    }
    private PowerNode side(Direction side,boolean door){
        BlockPos at=f.at.relative(side);
        if(!f.here(at) || f.service().reserved(at) || RaidPolicy.held(f.level(),at))return null;
        PowerNode n=door?GateBlock.root(f.level(),at):f.level().getBlockEntity(at) instanceof PowerNode x?x:null;
        if(n==null || (door?!n.type().door():n.type()!=DISTRIBUTOR) || f.n.owner()==null || !f.n.owner().equals(n.owner()) ||
            !f.here(n.getBlockPos()) || f.service().store.at(n.getBlockPos())!=f.service().store.at(f.at) ||
            !n.active || !n.complete(f.level()) || !n.livePort())return null;
        return n;
    }
    private PowerNode adjacent(boolean door){
        var a=side(f.n.front().getClockWise(),door);
        var b=side(f.n.front().getCounterClockWise(),door);
        // Never guess if the installation is ambiguous.
        return a==null?b:b==null?a:null;
    }
    String checkDoor(){
        if(down)return "Верни рычаг вверх";
        var n=adjacent(true);
        if(n==null)return "Сбоку нужна одна дверь";
        if(!n.access.powered())return "Подай ток на дверь";
        return "";
    }
    String status(){return down?"Рычаг внизу":writer!=null?"Вал вращается":"Готов к сбросу";}
    String display(){
        if(down)return breaker.isEmpty()?"Проверьте щиток вручную":breaker+" · "+latch;
        String cut=f.delay==4?"Без отсечки":adjacent(false)==null?"Проверьте щиток":"Щиток · "+CUT[f.delay];
        return cut+(adjacent(true)==null?" / дверь не найдена":" / есть дверь");
    }
    void pull(ServerPlayer actor){
        if(!f.enabled || !f.live || !f.n.livePort() || f.group==null || f.service().reserved(f.at)){
            if(actor!=null)f.hint(actor,"Нет связи с рычагом");
            return;
        }
        if(down){
            if(actor==null)return;
            if(f.clock()<release){f.hint(actor,"Дождитесь конца импульса");return;}
            down=false;f.lit=false;f.previous=true;f.output(0);thrown=null;
            f.hint(actor,"Рычаг взведён · питание верните на щитке");
            f.n.sound(CONTACT);f.n.persist();return;
        }
        clear();
        down=true;f.lit=true;release=f.service().store.until(Rules.TRIP_TICKS.get());
        f.output(15);f.n.sound(ESCAPE_TRIP);
        PowerNode door=adjacent(true);
        latch="Нет двери";
        if(door!=null){
            if(!door.access.powered())latch="Замок без тока";
            else if(!door.access.isOpen())latch="Закрыто";
            else if(door.access.closing() || door.access.set(false,false)){
                thrown=door.getBlockPos();latch="Закрывается";
            } else latch="Проход занят";
        }
        PowerNode cutoff=adjacent(false);
        if(f.delay==4)breaker="Без отсечки";
        else if(cutoff==null)breaker="Нет щитка";
        else {
            if((cutoff.switches()&(1<<(f.delay-1)))!=0)cutoff.toggle(f.delay);
            breaker=CUT[f.delay]+" снят";
        }
        if(actor!=null)f.hint(actor,display());
        SignalLine.report(f,display());f.n.persist();
    }
    private void clear(){writer=null;book=ItemStack.EMPTY;confirm=until=0;}
    private boolean endorsed(ItemStack held,ServerPlayer p){
        if(!held.is(Items.WRITTEN_BOOK) || held.getCount()!=1)return false;
        for(var e:held.getComponentsPatch().entrySet())if(e.getKey()!=DataComponents.WRITTEN_BOOK_CONTENT)return false;
        var signature=held.get(DataComponents.WRITTEN_BOOK_CONTENT);
        return signature!=null && signature.generation()==0 && signature.author().equals(p.getGameProfile().getName());
    }
    private boolean local(ServerPlayer p){
        return p!=null && p.isAlive() && p.level()==f.level() && f.owner(p) && f.n.livePort() &&
            !f.service().reserved(f.at) && !p.isCreative() && p.containerMenu==p.inventoryMenu &&
            p.getOffhandItem().is(Items.AMETHYST_SHARD) && VaultActions.depositable(p.getOffhandItem());
    }
    /** Only the signed original in the owner's main hand, never copies, atlas, custom data or a container.
     * Nothing is escrowed. Losing reach, changing hands or a pause discards the preparation. */
    void shred(ServerPlayer p,ItemStack held){
        if(!f.live || down || held!=p.getMainHandItem() || !local(p) || !endorsed(held,p)){
            f.hint(p,"Нужны свой подписанный оригинал и осколок аметиста во второй руке");return;
        }
        if(!p.getUUID().equals(writer) || !ItemStack.matches(held,book) || p.getInventory().selected!=slot){
            slot=p.getInventory().selected;writer=p.getUUID();book=held.copy();confirm=f.service().store.until(Rules.SHRED.get()*20L);until=confirm+140;
            f.n.sound(ROTOR);f.hint(p,"Уничтожить эту книгу? Снова ПКМ через "+Rules.SHRED.get()+" с · отойти для отмены");return;
        }
        if(f.clock()<confirm){f.hint(p,"Стирание · подождите "+((confirm-f.clock()+19)/20)+" с");return;}
        if(f.clock()>until){clear();return;}
        clear();
        held.shrink(1);p.getOffhandItem().shrink(1);p.inventoryMenu.broadcastChanges();
        f.n.sound(SPLIT);f.hint(p,"Оригинал уничтожен · копии остались");
        var point=Sensors.origin(f);
        f.level().sendParticles(ParticleTypes.ENCHANT,point.x,point.y,point.z,18,.12,.17,.13,.45);
    }
    void step(long t){
        if(writer!=null){
            ServerPlayer p=f.level().getServer().getPlayerList().getPlayer(writer);
            if(f.clock()>until || !local(p) || p.getInventory().selected!=slot || !ItemStack.matches(book,p.getMainHandItem()))clear();
            else if(t%20==0){
                f.n.sound(CONTACT);
                f.hint(p,f.clock()<confirm?"Пресс · "+((confirm-f.clock()+19)/20)+" с":"ПКМ · уничтожить эту книгу   /   отойти · отмена");
            }
        }
        if(down && thrown!=null){
            var n=adjacent(true);
            if(n==null || !n.getBlockPos().equals(thrown)){latch="Нет двери";thrown=null;}
            else if(!n.access.isOpen()){latch="Закрыто";thrown=null;}
            else if(!n.access.closing()){latch="Проход занят";thrown=null;}
        }
        f.lit=down;
        f.severity=writer!=null?1:down?2:0;
        f.output(down && f.clock()<release?15:0);
        if(f.mode==0)return;
        boolean hit=f.mode==1?SignalLine.request(f):SignalLine.hits(f)>=2;
        var desk=f.group.desk(f);
        if(desk!=null && (!desk.live || desk.mode==3 || desk.mode==2))hit=false;
        if(hit && sampled && !f.previous && !down)pull(null);
        f.previous=hit;sampled=true;
    }
}
