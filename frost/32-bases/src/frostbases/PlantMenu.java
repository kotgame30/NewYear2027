package frostbases;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import static frostbases.PowerType.*;

public final class PlantMenu extends AbstractContainerMenu {
    public static final int TEND=10, EJECT=11, PORTS=12, DESTROY=13, SELECT=20;
    public final PowerType type;
    public final EquipmentSeries series;
    private final Plant machine;
    private final SimpleContainerData dial=new SimpleContainerData(11);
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
    }
    public Pattern plan(){return Pattern.values()[Math.clamp(dial.get(0),0,Pattern.values().length-1)];}
    public int current(){return dial.get(1)&65535 | dial.get(2)<<16;}
    public int max(){return dial.get(3)&65535 | dial.get(4)<<16;}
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
        if(type!=SHREDDER && stillValid(p))super.clicked(id,key,k,p);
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
    @Override public boolean clickMenuButton(Player player,int key){
        if(!(player instanceof ServerPlayer p) || machine==null || p.containerMenu!=this || !stillValid(p) || !getCarried().isEmpty())return false;
        if(type==SHREDDER){
            if(key==DESTROY){
                if(!machine.shred(p,chosen,book))return false;
                done=true;chosen=-1;book=ItemStack.EMPTY;
            }else if(key>=SELECT && canCut(key-SELECT))select(key-SELECT);
            else return false;
        }else if(type==FABRICATOR){
            if(key==PORTS){
                machine.automate=!machine.automate;machine.n.persist();machine.n.sound(EquipmentSeries.Signal.LATCH);
            }else if(key==EJECT){
                for(int i=bins-1;i>=0;i--)quickMoveStack(p,i);
                machine.reset();
            }else if(key==TEND){
                // Only load one batch. Never move an output back into the ingredient tray.
                for(int i=0;i<3;i++)if(machine.slots.getItem(i).isEmpty()){
                    for(int j=0;j<36;j++)if(machine.valid(i,inv.getItem(j))){
                        machine.slots.setItem(i,inv.removeItem(j,1));break;
                    }
                }
            }else if(!machine.choose(key))return false;
        }else return false;
        broadcastChanges();return true;
    }
}
