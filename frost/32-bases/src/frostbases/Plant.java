package frostbases;

import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import static frostbases.PowerType.*;
import static frostbases.EquipmentSeries.Signal.*;

/** A workshop is a load, not a second network. A brownout slows a job down.
 * Its only durable work credit is attached to one jig. The actual parts stay
 * in removable slots until the entire batch can be delivered in one step. */
final class Plant implements IEnergyStorage {
    final PowerNode n;
    final PowerType type;
    final SimpleContainer slots;
    private static final int BUFFER=320;
    private int buffer,work;
    Pattern plan=Pattern.LOGIC;
    boolean automate,protectReserve;
    WorkshopEvents.Setting tuning;
    private boolean releasing;
    private long rotorUntil;
    // The head travels a six-tick stroke. Only its origin on the common
    // animation clock is visible, never the job or its remaining time.
    static final int STROKE=6, PATH=STROKE*8;
    private long paidAt=Long.MIN_VALUE,clickAt;
    int start;
    private int asked=-1;
    private long askedAt,deliveryUntil;
    private java.util.UUID customer;
    private boolean answered;
    int filled(){
        if(type==CHARGER)return slots.getItem(0).isEmpty()?0:1;
        if(type!=FABRICATOR)return 0;
        int mask=0;
        for(int i=0;i<3;i++)if(valid(i,slots.getItem(i)))mask|=1<<i;
        return mask;
    }
    void requestPart(ServerPlayer p){
        if(type!=FABRICATOR || !open() || stopped || !space() || !slots.getItem(3).isEmpty())return;
        int mask=filled();
        if(Integer.bitCount(mask)!=2 || mask==asked)return;
        asked=mask;askedAt=p.level().getGameTime();
        WorkshopBeat.tell(n,p,WorkshopBeat.Moment.NEED_ONE);
    }
    // Both the physical tray and the menu pass through these edges.
    // Hoppers cannot hold a conversation or summon a remote player.
    void handled(ServerPlayer p,int before){
        int after=filled();
        if(before==after)return;
        if(type==CHARGER && before==0 && n.series()==EquipmentSeries.DESPICABLE)
            WorkshopBeat.tell(n,p,WorkshopBeat.Moment.DOCKED);
        if(type!=FABRICATOR)return;
        long t=p.level().getGameTime();
        boolean finish=after==7 && ready();
        tuning=finish?WorkshopEvents.tune(this,p):null;
        answered=finish && asked==before && t-askedAt<420;
        asked=-1;
        customer=finish?p.getUUID():null;
        deliveryUntil=finish?t+400:0;
        if(answered)WorkshopBeat.tell(n,p,WorkshopBeat.Moment.THANKS);
        else if(before==0 && Integer.bitCount(after)==1)
            WorkshopBeat.tell(n,p,WorkshopBeat.Moment.LOADING);
    }
    void takeCharge(ServerPlayer p,boolean full){
        if(full && slots.getItem(0).isEmpty())WorkshopBeat.tell(n,p,WorkshopBeat.Moment.RECEIVED);
    }
    boolean fullTool(){
        return type==CHARGER && !slots.isEmpty() && goal()>0 && progress()>=goal();
    }
    private void contact(long t){
        if(paidAt!=t-1)start=Math.floorMod(t,PATH);
        paidAt=t;
        if(t>=clickAt && Math.floorMod(t-start,STROKE)==STROKE/2){
            n.sound(SOLDER);
            clickAt=t+3*STROKE;
        }
    }
    private void delivered(long t){
        if(!answered && customer!=null && t<=deliveryUntil &&
           n.getLevel() instanceof ServerLevel level && level.getPlayerByUUID(customer) instanceof ServerPlayer p &&
           n.permitted(p))WorkshopBeat.tell(n,p,WorkshopBeat.Moment.ASSEMBLED);
        customer=null;answered=false;asked=-1;
    }
    private int image;
    int want,used;
    boolean stopped;

    Plant(PowerNode n){
        this.n=n;type=n.type();
        slots=new SimpleContainer(type==FABRICATOR?4:type==CHARGER?1:0);
        slots.addListener(unused->{
            tuning=null;
            if(type==FABRICATOR && slots.isEmpty())work=0;
            n.persist();
        });
    }
    boolean open(){
        return !releasing && n.active && n.livePort() && !ShelterService.forLevel(n.getLevel()).reserved(n.getBlockPos());
    }
    // A workpiece can go straight into an empty or matching gully. No
    // click on the physical machine can silently change jigs, take from
    // another inventory or spend a named stack. A miss shows the recipe.
    private boolean input(ServerPlayer p,ItemStack hand){
        for(int i=0;i<3;i++)if(valid(i,hand)){
            var stack=slots.getItem(i);
            if(!stack.isEmpty() && (!ItemStack.isSameItemSameComponents(hand,stack) || stack.getCount()>=stack.getMaxStackSize()))return false;
            if(PhysicalPanel.repeating(n,p,72+i))return true;
            int before=filled();
            slots.setItem(i,hand.copyWithCount(stack.getCount()+1));
            hand.consume(1,p);p.getInventory().setChanged();
            p.inventoryMenu.broadcastChanges();n.sound(CONTACT);handled(p,before);return true;
        }
        return false;
    }
    void use(ServerPlayer p,ItemStack held){use(p,held,null);}
    void use(ServerPlayer p,ItemStack held,net.minecraft.world.phys.BlockHitResult hit){
        if(!n.permitted(p) || p.containerMenu!=p.inventoryMenu || !p.containerMenu.getCarried().isEmpty() || releasing){
            ShelterService.hint(p,"Пульт закрыт");return;
        }
        if(type==FABRICATOR && hit!=null && !p.isShiftKeyDown() && held==p.getMainHandItem() && open()){
            if(!held.isEmpty() && input(p,held))return;
            boolean tray=held.isEmpty() && ControlFace.pick(n,p.getEyePosition(),hit)!=null;
            if(tray && slots.getItem(3).isEmpty())requestPart(p);
            if(tray && !slots.getItem(3).isEmpty()){
                p.setItemInHand(InteractionHand.MAIN_HAND,slots.removeItem(3,64));
                p.inventoryMenu.broadcastChanges();n.sound(LATCH);return;
            }
        }
        if(type==CHARGER && !p.isShiftKeyDown() && held==p.getMainHandItem() && open()){
            if(Part.Charge.accepts(held) && slots.isEmpty() && (!p.isCreative() || held.getComponentsPatch().isEmpty())){
                slots.setItem(0,p.isCreative()?held.copy():held.split(1));n.sound(CONTACT);p.inventoryMenu.broadcastChanges();
                handled(p,0);return;
            }
            if(held.isEmpty() && !slots.isEmpty() && p.getMainHandItem().isEmpty()){
                boolean full=fullTool();
                p.setItemInHand(InteractionHand.MAIN_HAND,slots.removeItem(0,1));n.sound(LATCH);takeCharge(p,full);
                p.inventoryMenu.broadcastChanges();return;
            }
        }
        p.openMenu(new SimpleMenuProvider((id,inv,who)->new PlantMenu(id,inv,this),n.kit(false).getHoverName()),b->{
            b.writeEnum(type);b.writeEnum(n.series());
        });
    }
    boolean valid(int i,ItemStack s){
        return type==CHARGER?i==0 && Part.Charge.accepts(s):type==FABRICATOR && plan.accepts(i,s);
    }
    boolean ready(){
        if(type!=FABRICATOR)return false;
        for(int i=0;i<3;i++)if(!valid(i,slots.getItem(i)))return false;
        return space();
    }
    boolean space(){
        if(type!=FABRICATOR)return false;
        ItemStack out=slots.getItem(3);
        return out.isEmpty() || ItemStack.isSameItemSameComponents(out,plan.result()) && out.getCount()+plan.batch<=out.getMaxStackSize();
    }
    boolean choose(int value){
        if(type!=FABRICATOR || value<0 || value>=Pattern.values().length || plan.ordinal()==value)return false;
        if(!slots.isEmpty() || work!=0)return false;
        asked=-1;customer=null;answered=false;
        plan=Pattern.values()[value];n.persist();n.sound(CONTACT);return true;
    }
    void reset(){if(type==FABRICATOR && slots.isEmpty()){work=0;n.persist();}}
    int goal(){
        if(type==FABRICATOR)return plan.work;
        if(type==CHARGER)return new Part.Charge(slots.getItem(0)).getMaxEnergyStored();
        return BUFFER;
    }
    int progress(){
        if(type==FABRICATOR)return work;
        if(type==CHARGER)return new Part.Charge(slots.getItem(0)).getEnergyStored();
        return buffer;
    }
    int gauge(){return PowerCircuit.fillScale(progress(),goal());}
    private int order(){
        if(stopped)return 0;
        if(type==FABRICATOR)return ready()?Math.min(Rules.SOLDER_RATE.get(),plan.work-work):0;
        if(type==CHARGER)return Math.min(Rules.DOCK_RATE.get(),goal()-progress());
        return type==SHREDDER?Math.min(16,BUFFER-buffer):0;
    }
    int demand(){
        // A redstone stop is a safety contact. The shredder cannot be activated by it.
        stopped=type!=SHREDDER && n.getLevel().hasNeighborSignal(n.getBlockPos());
        want=order();
        if(tuning!=null){
            if(!tuning.valid(this))tuning=null;
            else want=tuning.order(want);
        }
        return Math.max(0,want-(type==SHREDDER?0:buffer));
    }
    boolean moving(long now){return now<rotorUntil;}
    int image(){return image;}
    void image(int component){image=Math.clamp(component,0,type==CHARGER?3:15);}
    void step(long now){
        int direct=type==SHREDDER?0:Math.min(want,buffer);
        int delivered=direct+n.allocated;
        used=delivered;
        boolean completed=false;
        if(delivered>0){
            buffer-=direct;
            if(type==FABRICATOR){
                contact(now);
                // The grant only reduces a full, paid stroke. Never credit the FE port,
                // speed up the head, or advance work on an unpaid/stalled tick.
                int saved=tuning==null?0:tuning.apply(delivered,want);
                work+=delivered+saved;
                if(work>=plan.work){
                    for(int i=0;i<3;i++)slots.removeItem(i,1);
                    var out=slots.getItem(3);
                    if(out.isEmpty())slots.setItem(3,plan.result());
                    else out.grow(plan.batch);
                    tuning=null;
                    work=0;delivered(now);completed=true;
                }
                rotorUntil=now+3;
            }else if(type==CHARGER){
                var port=new Part.Charge(slots.getItem(0));
                if(port.receiveEnergy(delivered,false)>0 && port.getEnergyStored()==port.getMaxEnergyStored())n.sound(CHARGED);
                rotorUntil=now+3;
            }else if(type==SHREDDER)buffer+=delivered;
            n.persist();
            if(completed)WorkshopEvents.finished(this);
        }
        if(type==CHARGER || type==FABRICATOR){
            if(asked>=0 && asked!=filled())asked=-1;
            if(customer!=null && filled()!=7){customer=null;answered=false;}
            int kind=0;
            if(type==CHARGER){
                var tool=slots.getItem(0);
                kind=tool.isEmpty()?0:Part.PACK.is(tool)?1:tool.is(FrostBases.DRILL.get())?2:3;
            }else{
                // The four visible flags are presence bits, never item data,
                // product, recipe index, counts or public production progress.
                for(int i=0;i<4;i++)if(!slots.getItem(i).isEmpty())kind|=1<<i;
            }
            if(kind!=image){
                image=kind;
                n.getLevel().sendBlockUpdated(n.getBlockPos(),n.getBlockState(),n.getBlockState(),2);
            }
        }
    }

    /** No escrow, no action by a hopper, and no trigger on first use. Check the
     * exact original in its selected inventory cell again at the moment of cutting. */
    static boolean signed(ItemStack book,String name){
        if(!book.is(Items.WRITTEN_BOOK) || book.getCount()!=1)return false;
        for(var e:book.getComponentsPatch().entrySet())if(e.getKey()!=DataComponents.WRITTEN_BOOK_CONTENT)return false;
        var signature=book.get(DataComponents.WRITTEN_BOOK_CONTENT);
        return signature!=null && signature.generation()==0 && signature.author().equals(name);
    }
    boolean shred(ServerPlayer p,int slot,ItemStack expected){
        if(type!=SHREDDER || slot<0 || slot>=36 || buffer<BUFFER || !open() || !n.permitted(p))return false;
        ItemStack book=p.getInventory().getItem(slot);
        if(!ItemStack.matches(book,expected) || !signed(book,p.getGameProfile().getName()))return false;
        buffer=0;rotorUntil=p.level().getGameTime()+20;
        p.getInventory().removeItem(slot,1);n.sound(PAPER_CUT);
        var at=n.getBlockPos().getCenter().add(net.minecraft.world.phys.Vec3.atLowerCornerOf(n.front().getNormal()).scale(.42));
        p.serverLevel().sendParticles(new net.minecraft.core.particles.ItemParticleOption(
            net.minecraft.core.particles.ParticleTypes.ITEM,new ItemStack(Items.PAPER)),at.x,at.y+.22,at.z,18,.15,.13,.15,.035);
        n.persist();return true;
    }

    void release(){
        if(releasing)return;
        releasing=true;
        for(int i=0;i<slots.getContainerSize();i++){
            var stack=slots.removeItemNoUpdate(i);
            if(!stack.isEmpty())net.minecraft.world.level.block.Block.popResource(n.getLevel(),n.getBlockPos(),stack);
        }
    }
    void save(CompoundTag t,HolderLookup.Provider lookup){
        var m=new CompoundTag();
        m.putString("jig",plan.name());m.putInt("work",work);m.putInt("input",buffer);m.putBoolean("auto",automate);
        if(protectReserve)m.putBoolean("keepReserve",true);
        for(int i=0;i<slots.getContainerSize();i++)if(!slots.getItem(i).isEmpty())
            m.put("bin"+i,slots.getItem(i).save(lookup));
        t.put("workshop",m);
    }
    void load(CompoundTag t,HolderLookup.Provider lookup){
        var m=t.getCompound("workshop");
        try{plan=Pattern.valueOf(m.getString("jig"));}catch(IllegalArgumentException ex){plan=Pattern.LOGIC;}
        buffer=Math.clamp(m.getInt("input"),0,BUFFER);
        automate=m.getBoolean("auto");
        protectReserve=type!=SHREDDER && m.getBoolean("keepReserve");
        for(int i=0;i<slots.getContainerSize();i++)
            slots.setItem(i,ItemStack.parseOptional(lookup,m.getCompound("bin"+i)));
        work=slots.isEmpty()?0:Math.clamp(m.getInt("work"),0,plan.work-1);
    }

    // Only the assembly bench has an item capability. Opt-in hoppers and belts
    // see new ingredients from above and completed batches below. No internal slot
    // references escape even to a caller that caches the port after removal.
    interface Feed extends IItemHandler {}
    IItemHandler items(Direction side){
        if(type!=FABRICATOR || side!=Direction.UP && side!=Direction.DOWN)return null;
        final boolean input=side==Direction.UP;
        return new Feed(){
            private boolean allowed(int index){return index>=0 && index<getSlots() && automate && open();}
            @Override public int getSlots(){return input?3:1;}
            @Override public ItemStack getStackInSlot(int i){return allowed(i)?slots.getItem(input?i:3).copy():ItemStack.EMPTY;}
            @Override public int getSlotLimit(int i){return 64;}
            @Override public boolean isItemValid(int i,ItemStack stack){return input && allowed(i) && valid(i,stack);}
            @Override public ItemStack insertItem(int i,ItemStack s,boolean simulate){
                if(!isItemValid(i,s))return s;
                ItemStack old=slots.getItem(i);
                if(!old.isEmpty() && !ItemStack.isSameItemSameComponents(s,old))return s;
                int put=Math.min(s.getCount(),s.getMaxStackSize()-old.getCount());
                if(put<=0)return s;
                if(!simulate)slots.setItem(i,s.copyWithCount(old.getCount()+put));
                return s.copyWithCount(s.getCount()-put);
            }
            @Override public ItemStack extractItem(int i,int amount,boolean simulate){
                if(input || !allowed(i) || amount<=0)return ItemStack.EMPTY;
                ItemStack out=slots.getItem(3);
                return simulate?out.copyWithCount(Math.min(amount,out.getCount())):slots.removeItem(3,amount);
            }
        };
    }
    @Override public int getEnergyStored(){return open()?buffer:0;}
    @Override public int getMaxEnergyStored(){return BUFFER;}
    @Override public boolean canReceive(){return open();}
    @Override public boolean canExtract(){return false;}
    @Override public int extractEnergy(int amount,boolean simulate){return 0;}
    @Override public int receiveEnergy(int amount,boolean simulate){
        if(amount<=0 || !canReceive())return 0;
        int put=Math.min(amount,BUFFER-buffer);
        if(put>0 && !simulate){buffer+=put;n.persist();}
        return put;
    }
}
