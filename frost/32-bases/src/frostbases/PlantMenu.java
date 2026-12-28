package frostbases;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import static frostbases.PowerType.*;

public final class PlantMenu extends AbstractContainerMenu {
    public static final int TEND=10, EJECT=11, PORTS=12, DESTROY=13, KEEP=14, SELECT=20, ORDER=64, BULK=80;
    public final PowerType type;
    public final EquipmentSeries series;
    private final Plant machine;
    private final SimpleContainerData dial=new SimpleContainerData(13);
    private final Inventory inv;
    public final int bins;
    private int chosen=-1;
    private ItemStack book=ItemStack.EMPTY;
    private boolean done;

    public PlantMenu(int id,Inventory owner,RegistryFriendlyByteBuf b){this(id,owner,null,b.readEnum(PowerType.class),b.readEnum(EquipmentSeries.class));}
    PlantMenu(int id,Inventory owner,Plant block){this(id,owner,block,block.type,block.n.series());}
    private PlantMenu(int id,Inventory owner,Plant block,PowerType type,EquipmentSeries finish){
        super(FrostBases.PLANT.get(),id);
        machine=block;inv=owner;this.type=type;series=finish;
        bins=type==FABRICATOR?4:type==CHARGER?1:0;
        var body=block==null?new SimpleContainer(bins):block.slots;
        for(int i=0;i<bins;i++){
            int socket=i;
            int x=type==CHARGER?25:i==3?202:21+28*i;
            addSlot(new Slot(body,i,x,type==CHARGER?47:54){
                @Override public boolean mayPlace(ItemStack s){
                    return type==CHARGER?Part.Charge.accepts(s):plan().accepts(socket,s);
                }
            });
        }
        for(int row=0;row<4;row++)for(int x=0;x<9;x++){
            int slot=row==3?x:9+row*9+x;
            addSlot(new Slot(owner,slot,41+18*x,121+18*row+(row==3?4:0)));
            if(machine!=null && type==SHREDDER && owner.selected==slot &&
                Plant.signed(owner.getItem(slot),owner.player.getGameProfile().getName()))select(slot);
        }
        update();
        addDataSlots(dial);
    }
    private void select(int slot){
        done=false;chosen=slot;book=inv.getItem(slot).copy();
    }
    private void update(){
        if(machine==null)return;
        if(chosen>=0 && !ItemStack.matches(book,inv.getItem(chosen))){chosen=-1;book=ItemStack.EMPTY;}
        dial.set(0,machine.plan.ordinal());
        dial.set(1,machine.progress()&65535);dial.set(2,machine.progress()>>>16);
        dial.set(3,machine.goal()&65535);dial.set(4,machine.goal()>>>16);
        dial.set(5,machine.want);dial.set(6,machine.n.localRate());dial.set(7,machine.automate?1:0);
        dial.set(8,machine.stopped?1:0);dial.set(9,chosen+1);dial.set(10,done?1:0);
        dial.set(11,machine.protectReserve?1:0);
        var n=machine.n;
        boolean privateLine=n.circuit!=null && !n.circuit.readable(n);
        dial.set(12,(privateLine?PowerNode.State.IDLE:n.status()).ordinal());
    }
    public Pattern plan(){return Pattern.values()[Math.clamp(dial.get(0),0,Pattern.values().length-1)];}
    public int current(){return dial.get(1)&65535 | dial.get(2)<<16;}
    public int max(){return dial.get(3)&65535 | dial.get(4)<<16;}
    public boolean saving(){return dial.get(11)!=0;}
    public String interruption(){
        var status=PowerNode.State.values()[Math.clamp(dial.get(12),0,PowerNode.State.values().length-1)];
        return switch(status){
            case UNPLUGGED->"Подключи ток сзади или снизу";
            case NO_FUEL->"Загрузи топливо в генератор";
            case NO_SOURCE->"В этой ветке нет источника";
            case ISOLATED,CLOSED->"Проверь стык или рычаг щитка";
            case OVERSIZE->"Слишком длинная сеть";
            case SOURCE_OFF->"Включи источник питания";
            case EMPTY->"Резерв пуст · включи генератор";
            default->saving()?"Ждёт генерации · резерв закрыт":"Тока не хватает · проверь нагрузку";
        };
    }
    public boolean starved(){return dial.get(5)>0 && dial.get(6)==0;}
    public int rate(){return dial.get(6);}
    public boolean automated(){return dial.get(7)>0;}
    public boolean stopped(){return dial.get(8)>0;}
    public int selected(){return dial.get(9)-1;}
    public boolean finished(){return dial.get(10)>0;}
    public boolean canCut(int slot){
        return slot>=0 && slot<36 && Plant.signed(inv.getItem(slot),inv.player.getGameProfile().getName());
    }
    public boolean empty(){
        for(int i=0;i<bins;i++)if(slots.get(i).hasItem())return false;
        return true;
    }
    @Override public void broadcastChanges(){update();super.broadcastChanges();}
    @Override public boolean stillValid(Player p){
        return inv.player==p && p.isAlive() && (machine==null || p instanceof ServerPlayer sp && machine.n.permitted(sp));
    }
    @Override public void clicked(int id,int key,ClickType k,Player p){
        if(type==SHREDDER || !stillValid(p))return;
        int before=machine==null?0:machine.filled();
        boolean full=machine!=null && machine.fullTool();
        super.clicked(id,key,k,p);
        if(machine!=null && p instanceof ServerPlayer player){
            machine.handled(player,before);
            machine.takeCharge(player,full);
        }
    }
    @Override public ItemStack quickMoveStack(Player p,int index){
        if(index<0 || index>=slots.size() || bins==0 || !stillValid(p))return ItemStack.EMPTY;
        var slot=slots.get(index);
        if(!slot.hasItem())return ItemStack.EMPTY;
        var s=slot.getItem();ItemStack old=s.copy();
        if(index<bins){
            if(!moveItemStackTo(s,bins,slots.size(),true))return ItemStack.EMPTY;
        }else{
            int target=-1;
            for(int i=0;i<bins;i++)if(slots.get(i).mayPlace(s)){target=i;break;}
            if(target<0 || !moveItemStackTo(s,target,target+1,false))return ItemStack.EMPTY;
        }
        if(s.isEmpty())slot.set(ItemStack.EMPTY);else slot.setChanged();
        slot.onTake(p,s);return old;
    }
    // Each pattern has three distinct inputs. Plan the entire transfer on the
    // authoritative inventory before taking anything. The client only sends
    // the jig and quantity preference, never a stack, count or slot mapping.
    private String transfer(Pattern jig,boolean many,boolean commit){
        if(type!=FABRICATOR || !getCarried().isEmpty())return "Освободи руки";
        Pattern active=machine==null?plan():machine.plan;
        boolean change=active!=jig;
        if(change && (!empty() || (machine==null?current():machine.progress())>0))return "Сначала освободи станок";
        var out=getSlot(3).getItem();
        var result=jig.result();
        int cap=(result.getMaxStackSize()-out.getCount())/jig.batch;
        if(cap<=0 || !out.isEmpty() && !ItemStack.isSameItemSameComponents(out,result))return "Забери готовые узлы";
        int batches=many?cap:1;
        for(int i=0;i<3;i++){
            int old=getSlot(i).getItem().getCount();
            int amount=old;
            for(int j=0;j<36 && amount<batches;j++){
                ItemStack s=inv.getItem(j);
                if(jig.accepts(i,s))amount+=s.getCount();
            }
            if(amount==0)return "Нужен компонент · "+jig.ingredient(i).getDescription().getString();
            batches=Math.min(batches,Math.min(amount,jig.ingredient(i).getDefaultInstance().getMaxStackSize()));
        }
        // Reject accidental shared ingredient definitions even if a future
        // pattern puts the same required part in more than one gully.
        for(int i=0;i<3;i++)for(int k=0;k<i;k++)if(jig.ingredient(i)==jig.ingredient(k))return "Проверь схему";
        boolean move=false;
        for(int i=0;i<3;i++)if(getSlot(i).getItem().getCount()<batches)move=true;
        if(!move)return "Детали уже на месте";
        if(!commit)return "";
        if(change && !machine.choose(jig.ordinal()))return "Освободи станок";
        for(int i=0;i<3;i++){
            var stack=machine.slots.getItem(i);
            int need=batches-stack.getCount();
            for(int j=0;j<36 && need>0;j++){
                if(!jig.accepts(i,inv.getItem(j)))continue;
                var part=inv.removeItem(j,need);
                need-=part.getCount();
                if(stack.isEmpty()){stack=part;machine.slots.setItem(i,part);}
                else stack.grow(part.getCount());
            }
        }
        machine.slots.setChanged();inv.setChanged();machine.n.sound(EquipmentSeries.Signal.LATCH);
        return "";
    }
    public String shortage(Pattern jig,boolean many){return transfer(jig,many,false);}
    public static int request(Pattern jig,boolean many){return (many?BULK:ORDER)+jig.ordinal();}
    @Override public boolean clickMenuButton(Player player,int key){
        if(!(player instanceof ServerPlayer p) || machine==null || p.containerMenu!=this || !stillValid(p) || !getCarried().isEmpty())return false;
        if(key==KEEP && type!=SHREDDER){
            machine.protectReserve=!machine.protectReserve;machine.n.persist();
            machine.n.sound(EquipmentSeries.Signal.CONTACT);
        }else if(type==SHREDDER){
            if(key==DESTROY){
                if(!machine.shred(p,chosen,book))return false;
                done=true;chosen=-1;book=ItemStack.EMPTY;
            }else if(key>=SELECT && canCut(key-SELECT))select(key-SELECT);
            else return false;
        }else if(type==FABRICATOR){
            if(key==PORTS){
                machine.tuning=null;
                machine.automate=!machine.automate;machine.n.persist();machine.n.sound(EquipmentSeries.Signal.LATCH);
                WorkshopBeat.tell(machine.n,p,WorkshopBeat.Moment.CHANGED);
            }else if(key==EJECT){
                for(int i=bins-1;i>=0;i--)quickMoveStack(p,i);
                machine.reset();
            }else if(key==TEND || key>=ORDER && key<ORDER+Pattern.values().length || key>=BULK && key<BULK+Pattern.values().length){
                Pattern jig=key==TEND?machine.plan:Pattern.values()[key-(key>=BULK?BULK:ORDER)];
                int before=machine.filled();
                String error=transfer(jig,key>=BULK,true);
                if(!error.isEmpty()){
                    if(jig==machine.plan)machine.requestPart(p);
                    ShelterService.hint(p,error);return false;
                }
                machine.handled(p,before);
            }else if(!machine.choose(key))return false;
        }else return false;
        broadcastChanges();return true;
    }
}
